package com.iqmax.ima

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Text and saved-file layer of the automatic prototype: it turns the saved result, the run
 * history and the last manual check into the Dashboard card state, the plain-text report and
 * the history lines, and owns the history and manual-check files. Inputs are saved files
 * (`AutoPrototype.load(ctx)`, the history and manual-check files), the live run state
 * (`AutoPrototype.running`, `step`, `progress`, `progressPm`), `Engine.refreshStatus()` during
 * a run, and runtime info (`Native.specJson()`, package and device data); nothing is pre-filled.
 * The pipeline that produces the result is in [AutoPrototype].
 */
object PrototypeReport {
    /** Uniform-guess cross-entropy over the 256,000 output ids: ln(256,000). */
    val UNIFORM_NLL = Math.log(256000.0)
    /** Finished runs kept in the history file, and entries shown on the Dashboard card. */
    private const val HISTORY_MAX = 12
    private const val HISTORY_SHOWN = 6

    /** One sample completion in the Dashboard sample box. */
    data class SampleRow(val prompt: String, val text: String, val meta: String, val best: Boolean)
    /** One automatic check result in the Dashboard card. */
    data class CheckRow(val name: String, val ok: Boolean, val detail: String)

    /** What the Dashboard card shows: state badge, progress, loss curve, detail, checks, run history and samples (best first). */
    data class CardState(
        val state: String,
        val badge: String,
        val progressPm: Int,
        val series: List<Float>,
        val detail: String,
        val samples: List<SampleRow> = emptyList(),
        val sampleSummary: String = "",
        val checks: List<CheckRow> = emptyList(),
        val history: List<String> = emptyList()
    )

    /** File with the last manual check result. */
    fun manualCheckFile(ctx: Context): File = File(Engine.logsDir(), "manual_check.json")

    fun loadManualCheck(ctx: Context): JSONObject? = runCatching {
        val f = manualCheckFile(ctx)
        if (f.exists()) JSONObject(f.readText()) else null
    }.getOrNull()

    @Volatile private var cardCacheFor: JSONObject? = null
    @Volatile private var cardCacheValue: CardState? = null

    /** State, badge, progress, loss curve, detail text and sample for the Dashboard card. [live] is an optional fresh status JSON while running. */
    fun cardState(ctx: Context, live: JSONObject? = null): CardState {
        if (AutoPrototype.running) {
            val st = live ?: runCatching { Engine.refreshStatus() }.getOrNull()
            val series = floats(st?.optJSONArray("lossNextSeries"))
            return CardState("running", "RUNNING", AutoPrototype.progressPm, series, "step: ${AutoPrototype.step}\n${AutoPrototype.progress}")
        }
        val r = AutoPrototype.load(ctx) ?: return CardState("none", "NOT RUN YET", 0, emptyList(),
            "No prototype run yet.\nPick a budget, then press Start.")
        // The ticker calls this every 1.5 s; build the card once per saved result object.
        cardCacheValue?.let { if (cardCacheFor === r) return it }
        val series = floats(r.optJSONArray("lossNextSeries") ?: r.optJSONArray("lossSeries"))
        val history = historyLines(ctx)
        val st = r.optString("status")
        val cs = if (st == "ready") {
            CardState("ready", "READY", 1000, series, readyDetail(r), sampleRows(r), sampleSummary(r), checkRows(r), history)
        } else when (st) {
            "error" -> CardState("error", "ERROR", 0, series, otherDetail(r), history = history)
            "stopped" -> CardState("stopped", "STOPPED", 0, series, otherDetail(r), history = history)
            "interrupted" -> CardState("interrupted", "INTERRUPTED", 0, emptyList(), otherDetail(r), history = history)
            else -> CardState("none", "NOT RUN YET", 0, emptyList(), otherDetail(r), history = history)
        }
        cardCacheFor = r
        cardCacheValue = cs
        return cs
    }

    /** Detail text for a saved non-ready result (error, stopped, interrupted); shared by cardState and report. */
    private fun otherDetail(r: JSONObject): String = when (r.optString("status")) {
        "error" -> "Last automatic run failed: ${r.optString("error")}\nPress Start to try again."
        "stopped" -> "Last automatic run stopped: ${r.optString("note").ifEmpty { "stopped by user" }}\nPress Start to run again." +
            stoppedDetail(r)
        "interrupted" -> "The last automatic run was interrupted (the app closed during the run).\nPress Start to run again."
        else -> "No prototype run yet.\nPick a budget, then press Start."
    }

    /**
     * Component totals and shape summary of a `Native.specJson()` object, one line per component.
     * Shared by the Dashboard spec card and `report` so both format the spec the same way.
     */
    fun specSummary(spec: JSONObject): String {
        val sb = StringBuilder()
        val comps = spec.optJSONArray("components")
        if (comps != null) for (i in 0 until comps.length()) {
            val o = comps.getJSONObject(i)
            sb.append(String.format(Locale.US, "%-16s %,12d / %,12d  %s\n", o.optString("name"), o.optLong("actual"),
                o.optLong("target"), if (o.optLong("actual") == o.optLong("target")) "ok" else "MISMATCH"))
        }
        sb.append("vocab ${spec.optInt("vocab")} · hidden ${spec.optInt("hidden")} · heads ${spec.optInt("heads")}×${spec.optInt("headDim")}")
        return sb.toString()
    }

    /**
     * Plain-text report of the saved automatic prototype result (result lines, automatic checks,
     * samples best first), the last manual check, the run history, and the model spec and device
     * the engine/app report at runtime. Only saved or measured values are printed; a section says
     * so when nothing exists yet.
     */
    fun report(ctx: Context): String {
        val sb = StringBuilder()
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val pi = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }.getOrNull()
        val device = listOf(android.os.Build.MANUFACTURER, android.os.Build.MODEL)
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(" ")
        sb.append("IMA Trainer — automatic prototype report\n")
        sb.append("app: ").append(pi?.versionName ?: "?").append(" (versionCode ").append(pi?.longVersionCode ?: -1)
            .append(") · package ").append(ctx.packageName).append("\n")
        sb.append("device: ").append(device.ifEmpty { "unknown" }).append(" · Android ").append(android.os.Build.VERSION.RELEASE)
            .append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(") · ")
            .append(android.os.Build.SUPPORTED_ABIS.joinToString("+")).append("\n")
        sb.append("generated: ").append(stamp.format(java.util.Date())).append("\n")
        val spec = runCatching { JSONObject(Native.specJson()) }.getOrNull()
        if (spec != null) {
            sb.append("\nMODEL SPEC (reported by the engine)\n")
            sb.append("parameters: ").append(spec.optLong("totalParams")).append(" · packed payload: ")
                .append(spec.optLong("payloadBytes")).append(" bytes · Engram: ").append(spec.optLong("engramParams"))
                .append(" · valid: ").append(spec.optBoolean("valid")).append("\n")
            sb.append(specSummary(spec)).append("\n")
        }
        val r = AutoPrototype.load(ctx)
        if (r == null) {
            sb.append("\nRESULT\nNo automatic prototype result is saved yet. Press Start on the Dashboard to make one.\n")
        } else {
            val st = r.optString("status")
            sb.append("\nRESULT\nstatus: ").append(st.uppercase(Locale.US)).append("\n")
            val t = r.optLong("finishedAt", r.optLong("time", 0L))
            if (t > 0) sb.append("time: ").append(stamp.format(java.util.Date(t))).append("\n")
            when (st) {
                "ready" -> {
                    sb.append(readyDetail(r)).append("\n")
                    val checks = checkRows(r)
                    if (checks.isNotEmpty()) {
                        val passed = checks.count { it.ok }
                        sb.append("\nAUTOMATIC CHECKS (").append(passed).append(" / ").append(checks.size).append(" passed)\n")
                        for (c in checks) sb.append(if (c.ok) "  ✓ " else "  ✗ ").append(c.name).append(": ").append(c.detail).append("\n")
                    }
                    val rows = sampleRows(r)
                    if (rows.isNotEmpty()) {
                        sb.append("\nSAMPLES (best first)\n")
                        val sum = sampleSummary(r)
                        if (sum.isNotEmpty()) sb.append(sum).append("\n")
                        for ((i, s) in rows.withIndex()) {
                            sb.append(i + 1).append(". prompt: \"").append(s.prompt.replace("\n", "\\n")).append("\"\n")
                            sb.append("   text: \"").append(s.text.replace("\n", "\\n")).append("\"\n")
                            sb.append("   ").append(s.meta).append("\n")
                        }
                    }
                }
                "stopped", "error", "interrupted" -> sb.append(otherDetail(r)).append("\n")
                // load() reports a "running" file from a closed process as "interrupted", so a running
                // record only exists while the run is active; print the live step and progress.
                "running" -> sb.append("Run in progress at step: ").append(AutoPrototype.step).append("\n").append(AutoPrototype.progress).append("\n")
                else -> sb.append("No result lines available for this saved status.\n")
            }
        }
        val manual = loadManualCheck(ctx)
        if (manual != null && manual.optBoolean("ok")) {
            sb.append("\nLAST MANUAL CHECK (not part of the automatic result)\n")
            sb.append("prompt: \"").append(manual.optString("prompt").replace("\n", "\\n")).append("\" · session: ")
                .append(manual.optString("session")).append("\n")
            sb.append("text: \"").append(manual.optString("text").replace("\n", "\\n")).append("\" · ")
                .append(manual.optInt("tokens")).append(" tokens · readable ").append(manual.optInt("readable"))
                .append(" · all ids inside ").append(manual.optBoolean("inMask")).append(" · stopped by boundary ")
                .append(manual.optBoolean("stoppedByBoundary")).append("\n")
        }
        val hist = runCatching { loadHistory(ctx) }.getOrNull()
        val hn = hist?.length() ?: 0
        if (hn > 0) {
            sb.append("\nRUN HISTORY (newest first, ").append(hn).append(if (hn == 1) " run)\n" else " runs)\n")
            // The report prints every saved run (the card shows only the newest HISTORY_SHOWN).
            for (l in historyLines(ctx, hn, hist)) sb.append(l).append("\n")
        }
        return sb.toString().trimEnd() + "\n"
    }

    /**
     * One line for the held-out evaluation: NLL, bits/token, token count and the uniform reference
     * ln(256,000). Shared by the `unseen` check and the `unseen:` line of the card detail and report.
     */
    fun unseenSummary(r: JSONObject): String {
        val nll = r.optDouble("evalNll", -1.0)
        return String.format(Locale.US, "NLL %.3f (%.2f bits/token) on %,d tokens after the trained part · uniform reference %.3f (ln 256,000)",
            nll, nll / Math.log(2.0), r.optInt("evalTokens", 0), r.optDouble("evalUniformNll", UNIFORM_NLL))
    }

    private fun budgetName(chunks: Int): String = when (chunks) {
        32 -> "Quick"
        128 -> "Standard"
        512 -> "Long"
        else -> ""
    }

    /** File with finished automatic runs, newest first (a JSON array of summaries). */
    fun historyFile(ctx: Context): File = File(Engine.logsDir(), "prototype_history.json")

    private fun readHistoryFile(ctx: Context): JSONArray? = runCatching {
        val f = historyFile(ctx)
        if (f.exists()) JSONArray(f.readText()) else null
    }.getOrNull()

    /** Key numbers of one finished run, kept in the history file and shown in the RUN HISTORY list. */
    private fun historyEntry(r: JSONObject, finishedAt: Long): JSONObject = JSONObject()
        .put("time", finishedAt)
        .put("budgetChunks", r.optInt("budgetChunks", 0))
        .put("startWeights", r.optString("startWeights")).put("resumedFrom", r.optString("resumedFrom"))
        .put("resumedTokens", r.optLong("resumedTokens", 0))
        .put("trainedTokens", r.optLong("trainedTokens", 0))
        .put("loss", r.optDouble("loss", -1.0)).put("lossNext", r.optDouble("lossNext", -1.0))
        .put("top1Acc", r.optDouble("top1Acc", -1.0)).put("tokensPerSec", r.optDouble("tokensPerSec", 0.0))
        .put("evalNll", r.optDouble("evalNll", -1.0))
        .put("checkpoint", r.optString("checkpoint"))

    /**
     * Saved run history, newest first. On first use (no history file yet) it holds the saved finished
     * result, so an existing result is not lost; nothing is invented.
     */
    @Synchronized
    fun loadHistory(ctx: Context): JSONArray {
        readHistoryFile(ctx)?.let { return it }
        val r = AutoPrototype.load(ctx)
        if (r != null && r.optString("status") == "ready") {
            return JSONArray().put(historyEntry(r, r.optLong("finishedAt", r.optLong("time", 0L))))
        }
        return JSONArray()
    }

    /** Writes the full history array to the history file ([AutoPrototype.start] seeds it on first use). */
    @Synchronized
    fun saveHistory(ctx: Context, arr: JSONArray) {
        runCatching { historyFile(ctx).writeText(arr.toString(1)) }
    }

    /** Adds one ready run to the history (newest first, at most HISTORY_MAX); called by [AutoPrototype]. */
    @Synchronized
    fun appendHistory(ctx: Context, old: JSONArray, r: JSONObject) {
        val out = JSONArray()
        out.put(historyEntry(r, r.optLong("finishedAt", System.currentTimeMillis())))
        for (i in 0 until minOf(old.length(), HISTORY_MAX - 1)) out.put(old.get(i))
        saveHistory(ctx, out)
    }

    /** History lines for the Dashboard card: the newest [HISTORY_SHOWN] runs, three short lines each. */
    private fun historyLines(ctx: Context, max: Int = HISTORY_SHOWN, loaded: JSONArray? = null): List<String> {
        val arr = loaded ?: runCatching { loadHistory(ctx) }.getOrNull() ?: return emptyList()
        val out = ArrayList<String>()
        val date = java.text.SimpleDateFormat("MM-dd HH:mm", Locale.US)
        for (i in 0 until minOf(arr.length(), max)) {
            val h = arr.optJSONObject(i) ?: continue
            val chunks = h.optInt("budgetChunks", 0)
            val name = budgetName(chunks).ifEmpty { "$chunks chunks" }
            val start = when (h.optString("startWeights")) {
                "fresh" -> "fresh weights"
                "checkpoint" -> "from ${h.optString("resumedFrom")} (" + String.format(Locale.US, "%,d", h.optLong("resumedTokens", 0)) + " tokens before)"
                else -> "start not recorded"
            }
            val top1 = h.optDouble("top1Acc", -1.0)
            val sb = StringBuilder()
            sb.append("#").append(i + 1).append("  ").append(date.format(java.util.Date(h.optLong("time", 0L))))
                .append(" · ").append(name).append(" ").append(chunks).append(" chunks · ").append(start).append("\n")
            sb.append("    ").append(String.format(Locale.US, "%,d", h.optLong("trainedTokens", 0))).append(" tokens · EMA ")
                .append(f3(h.optDouble("loss", -1.0))).append(" · next ").append(f3(h.optDouble("lossNext", -1.0)))
                .append(" · top-1 ").append(if (top1 >= 0) pct(top1) else "–")
                .append(" · eval ").append(f3(h.optDouble("evalNll", -1.0))).append("\n")
            sb.append("    ").append(String.format(Locale.US, "%.2f tok/s", h.optDouble("tokensPerSec", 0.0)))
                .append(" · ").append(h.optString("checkpoint").ifEmpty { "no checkpoint" })
            out.add(sb.toString())
        }
        return out
    }

    private fun budgetLabel(chunks: Int): String {
        val n = budgetName(chunks)
        return if (n.isEmpty()) "$chunks chunks" else "$n ($chunks chunks)"
    }

    private fun sampleRows(r: JSONObject): List<SampleRow> {
        val arr = r.optJSONArray("sampleCandidates")
        if (arr != null && arr.length() > 0) {
            val items = ArrayList<JSONObject>()
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { items.add(it) }
            val verified = items.any { it.has("inMask") && it.has("readable") }
            if (verified) {
                val out = ArrayList<SampleRow>()
                for ((i, c) in items.withIndex()) {
                    val meta = "${c.optInt("tokens")} tokens · mask [${c.optInt("maskMin", AutoPrototype.SAMPLE_VOCAB_MIN)}, ${c.optInt("maskMax", 0)}): " +
                        (if (c.optBoolean("inMask", false)) "all ids inside" else "ids outside") +
                        " · readable chars: ${c.optInt("readable", 0)} · stopped by boundary: ${c.optBoolean("stoppedByBoundary", false)}"
                    out.add(SampleRow(c.optString("prompt"), c.optString("text"), meta, i == 0))
                }
                return out
            }
            // Results saved by v1.1.0 have no mask/readability fields. Rank them as v1.1.0 did
            // (longest text first) and count readable characters from the saved text.
            items.sortByDescending { it.optString("text").length }
            val out = ArrayList<SampleRow>()
            for ((i, c) in items.withIndex()) {
                val text = c.optString("text")
                val meta = "${c.optInt("tokens")} tokens · mask [${c.optInt("maskMin", AutoPrototype.SAMPLE_VOCAB_MIN)}, ${c.optInt("maskMax", 0)})" +
                    " · readable chars: ${text.count { it.isLetterOrDigit() }} · stopped by boundary: ${c.optBoolean("stoppedByBoundary", false)}" +
                    " · saved by v1.1.0, mask not re-checked"
                out.add(SampleRow(c.optString("prompt"), text, meta, i == 0))
            }
            return out
        }
        // Older saved results have one sample and no candidate list.
        val text = r.optString("sample")
        val meta = sampleMeta(r)
        if (text.isEmpty() && meta.isEmpty()) return emptyList()
        return listOf(SampleRow(r.optString("prompt"), text, meta, true))
    }

    private fun sampleSummary(r: JSONObject): String {
        val arr = r.optJSONArray("sampleCandidates") ?: return ""
        var inMask = 0; var readable = 0; var n = 0
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            if (!c.has("inMask")) return ""
            n++
            if (c.optBoolean("inMask", false)) inMask++
            if (c.optInt("readable", 0) > 0) readable++
        }
        if (n == 0) return ""
        val lo = r.optInt("sampleVocabMin", AutoPrototype.SAMPLE_VOCAB_MIN)
        val hi = r.optInt("sampleVocabMax", 0)
        return "$n prompts · all ids inside mask [$lo, $hi): $inMask/$n · with readable text: $readable/$n"
    }

    private fun checkRows(r: JSONObject): List<CheckRow> {
        val arr = r.optJSONArray("checks") ?: return emptyList()
        val out = ArrayList<CheckRow>()
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            out.add(CheckRow(c.optString("name"), c.optBoolean("ok", false), c.optString("detail")))
        }
        return out
    }

    /** One line: how this run changed against the previous finished run. Empty when there is none. */
    private fun previousLine(r: JSONObject): String {
        val p = r.optJSONObject("previous") ?: return ""
        val parts = ArrayList<String>()
        fun delta(label: String, key: String, fmt: (Double) -> String) {
            val a = r.optDouble(key, -1.0); val b = p.optDouble(key, -1.0)
            if (a >= 0 && b >= 0) parts.add(label + " " + (if (a - b >= 0) "+" else "\u2212") + fmt(Math.abs(a - b)))
        }
        delta("next-token loss", "lossNext") { String.format(Locale.US, "%.3f", it) }
        delta("loss EMA", "loss") { String.format(Locale.US, "%.3f", it) }
        delta("top-1 accuracy", "top1Acc") { String.format(Locale.US, "%.1f%%", it * 100.0) }
        delta("unseen NLL", "evalNll") { String.format(Locale.US, "%.3f", it) }
        delta("speed", "tokensPerSec") { String.format(Locale.US, "%.2f tok/s", it) }
        if (parts.isEmpty()) return ""
        val chunks = p.optInt("budgetChunks", 0)
        val n = budgetName(chunks)
        return "vs previous " + (if (n.isEmpty()) "run" else "$n run") + " ($chunks chunks): " + parts.joinToString(" · ")
    }

    /** How the run started: fresh deterministic weights or a continued checkpoint. Empty for older saved results. */
    private fun startLine(r: JSONObject): String = when (r.optString("startWeights")) {
        "fresh" -> "fresh weights (same deterministic start every run)"
        "checkpoint" -> "continued from ${r.optString("resumedFrom")} (" +
            String.format(Locale.US, "%,d", r.optLong("resumedTokens")) + " tokens trained before this run)"
        else -> ""
    }

    private fun readyDetail(r: JSONObject): String {
        val ds = r.optString("dataset")
        val sb = StringBuilder()
        sb.append("budget: ").append(budgetLabel(r.optInt("budgetChunks", 0))).append("\n")
        val start = startLine(r)
        if (start.isNotEmpty()) sb.append("start: ").append(start).append("\n")
        sb.append("data: ").append(r.optString("dataSource").ifEmpty { "token stream" }).append(if (ds.isNotEmpty()) " ($ds)" else "").append("\n")
        sb.append("vocabulary: ").append(String.format(Locale.US, "%,d", r.optInt("vocabSize"))).append(" tokens")
        if (r.optBoolean("vocabReused")) sb.append(" (reused existing)")
        else if (!r.optBoolean("vocabTargetReached", true)) sb.append(" (target 256,000 not reached: corpus exhausted)")
        sb.append("\ntoken stream: ").append(r.optString("tokenStream")).append(" (")
            .append(String.format(Locale.US, "%,d", r.optLong("streamTokens"))).append(" tokens, ")
            .append(if (r.optString("tokenStreamStorage") == "saf") "microSD" else "internal").append(")\n")
        val chunksDone = r.optInt("chunksDone")
        val chunkSize = r.optInt("chunkTokens", AutoPrototype.CHUNK_TOKENS)
        val sessionMs = r.optDouble("sessionMs", 0.0)
        sb.append("training: ").append(chunksDone).append(" chunks · ")
            .append(String.format(Locale.US, "%,d", r.optLong("trainedTokens"))).append(" tokens of max ")
            .append(String.format(Locale.US, "%,d", chunksDone.toLong() * chunkSize)).append(" (chunks stop at EOS) · ")
            .append(String.format(Locale.US, "%.2f", r.optDouble("tokensPerSec", 0.0))).append(" tok/s")
        if (sessionMs > 0 && chunksDone > 0) sb.append(" · ").append(String.format(Locale.US, "%.0f", sessionMs / chunksDone)).append(" ms/chunk")
        sb.append("\nloss: EMA ").append(f3(r.optDouble("loss", -1.0))).append(" · next-token ").append(f3(r.optDouble("lossNext", -1.0)))
            .append(" · MTP ").append(f3(r.optDouble("lossMtp", -1.0)))
            .append("\n      ACL scope ").append(f3(r.optDouble("lossScope", -1.0))).append(" · boundary ").append(f3(r.optDouble("lossBoundary", -1.0)))
            .append(" · halt ").append(f3(r.optDouble("lossHalt", -1.0))).append(" · ponder ").append(f3(r.optDouble("lossPonder", -1.0)))
        if (r.has("top1Acc")) {
            sb.append("\naccuracy: top-1 ").append(pct(r.optDouble("top1Acc", 0.0))).append(" · MTP top-1 ").append(pct(r.optDouble("mtpTop1Acc", 0.0)))
                .append("\n          scope ").append(pct(r.optDouble("scopeAcc", 0.0))).append(" · boundary ").append(pct(r.optDouble("boundaryAcc", 0.0)))
                .append(" · engram hit ").append(pct(r.optDouble("engramHitRate", 0.0)))
        }
        if (r.has("avgCycles")) {
            sb.append("\ndepth: ").append(String.format(Locale.US, "%.2f", r.optDouble("avgCycles", 0.0))).append(" cycles · flip rate ")
                .append(String.format(Locale.US, "%.2e", r.optDouble("flipRate", 0.0))).append(" · engram confidence ")
                .append(String.format(Locale.US, "%.3f", r.optDouble("engramConfidence", 0.0)))
        }
        sb.append("\ncheckpoint: ").append(r.optString("checkpoint")).append(" (see Checkpoints)")
        // Results saved since v1.14.0 carry evalNll, or evalError when no tokens remained after the
        // trained part. Results saved before v1.14.0 have neither field and show no unseen line.
        if (r.has("evalNll") || r.has("evalError")) {
            sb.append("\nunseen: ")
            if (r.has("evalNll")) {
                sb.append(unseenSummary(r))
            } else {
                sb.append("not measured: ").append(r.optString("evalError").ifEmpty { "no evaluation result" })
            }
        }
        val prev = previousLine(r)
        if (prev.isNotEmpty()) sb.append("\n").append(prev)
        return sb.toString()
    }

    private fun stoppedDetail(r: JSONObject): String {
        if (!r.has("lossNext")) return ""
        val sb = StringBuilder()
        val start = startLine(r)
        if (start.isNotEmpty()) sb.append("\nstart: ").append(start)
        sb.append("\nprogress: ").append(r.optLong("chunksDone")).append(" chunks · ")
            .append(String.format(Locale.US, "%,d", r.optLong("trainedTokens"))).append(" tokens · loss EMA ")
            .append(f3(r.optDouble("loss", -1.0))).append(" · next-token ").append(f3(r.optDouble("lossNext", -1.0)))
        if (r.has("lossMtp")) sb.append("\n      MTP ").append(f3(r.optDouble("lossMtp", -1.0))).append(" · ACL scope ")
            .append(f3(r.optDouble("lossScope", -1.0))).append(" · boundary ").append(f3(r.optDouble("lossBoundary", -1.0)))
        return sb.toString()
    }

    private fun sampleMeta(r: JSONObject): String {
        val tokens = r.optInt("sampleTokens")
        val boundary = r.optBoolean("sampleStoppedByBoundary", false)
        if (r.optString("sample").isEmpty()) {
            return "no printable text: tokens generated: $tokens, ids [${r.optString("sampleIds")}], stopped by boundary: $boundary\n" +
                "note: the model emitted only whitespace or control bytes at this small budget. Pick Standard or Long for more training tokens."
        }
        val vmax = r.optInt("sampleVocabMax", 0)
        val mask = if (vmax > 0) " · mask [${r.optInt("sampleVocabMin", AutoPrototype.SAMPLE_VOCAB_MIN)}, $vmax)" else ""
        return "$tokens tokens$mask · stopped by boundary: $boundary"
    }

    private fun floats(a: JSONArray?): List<Float> =
        if (a == null || a.length() == 0) emptyList() else List(a.length()) { a.optDouble(it, 0.0).toFloat() }

    /** Three-decimal number, or "–" for a missing negative value; also used by [AutoPrototype] train progress. */
    fun f3(v: Double): String = if (v < 0) "–" else String.format(Locale.US, "%.3f", v)

    private fun pct(v: Double): String = String.format(Locale.US, "%.1f%%", v * 100.0)

    /** Time left as m:ss or h:mm:ss; also used by [AutoPrototype] train progress. */
    fun fmtEta(sec: Long): String =
        if (sec >= 3600) String.format(Locale.US, "%d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
        else String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)
}
