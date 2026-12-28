package com.iqmax.ima

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Card state, report text and history lines of the automatic prototype: it turns the saved
 * result, the run history and the last manual check into the Dashboard card state and the
 * plain-text report. Inputs are saved data from [PrototypeStore], the live run state
 * (`AutoPrototype.running`, `step`, `progress`, `progressPm`), `Engine.refreshStatus()` during
 * a run, runtime info (`Native.specJson()`, package and device data) and the shared number
 * helpers in [PrototypeFormat]; nothing is pre-filled. The pipeline is in [AutoPrototype].
 */
object PrototypeReport {
    /** Entries shown on the Dashboard card (the history file keeps more; see [PrototypeStore]). */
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
        val history: List<String> = emptyList(),
        val longSample: SampleRow? = null,
        /**
         * Stored run count behind [history] (v1.49.27): `PrototypeStore.loadHistory(ctx).length()`, or
         * 0 when none is stored. The Dashboard builds the history heading from `history.size` and
         * this count with [historyHeading].
         */
        val historyTotal: Int = 0
    )

    /** Cached Dashboard card with the inputs it was built from (v1.49.29; directory-aware since v1.49.30); [forResult] is null for the no-result card (v1.49.32); published as one immutable entry; internal since v1.49.31 so [cardFresh] takes the entry itself. */
    internal class CardEntry(val dir: String, val forResult: JSONObject?, val stamp: String, val value: CardState)
    @Volatile private var cardCache: CardEntry? = null

    /**
     * True when the cached card can be reused (v1.49.28): the entry is from the same directory,
     * the saved result is the same object ([r] is null for the no-result card since v1.49.32) and
     * the history-file stamp is unchanged. A different stamp rebuilds the card, so an external
     * change of the history file (rows or stored count) reaches the card even when the saved
     * result stays the same object; an entry built for another directory is never reused
     * (v1.49.30). Takes the entry itself (v1.49.31), so the compared fields cannot be swapped at
     * the call site. Pure.
     */
    internal fun cardFresh(entry: CardEntry?, r: JSONObject?, dir: String, stamp: String): Boolean =
        entry != null && entry.forResult === r && entry.dir == dir && entry.stamp == stamp

    /** Drops the cached Dashboard card; host tests call it in teardown, so no temporary directory stays cached (v1.49.29). */
    internal fun clearCardCache() { cardCache = null }

    /** State, badge, progress, loss curve, detail text and sample for the Dashboard card. [live] is an optional fresh status JSON while running. */
    fun cardState(ctx: Context, live: JSONObject? = null): CardState = cardState(Engine.logsDir(), live)

    /** Directory form of [cardState] for host JVM tests (`PrototypeTextTest`): reads the saved files in [dir]. */
    internal fun cardState(dir: File, live: JSONObject? = null): CardState {
        if (AutoPrototype.running) {
            val st = live ?: runCatching { Engine.refreshStatus() }.getOrNull()
            val series = PrototypeFormat.floats(st?.optJSONArray("lossNextSeries"))
            return CardState("running", "RUNNING", AutoPrototype.progressPm, series, "step: ${AutoPrototype.step}\n${AutoPrototype.progress}")
        }
        val r = PrototypeStore.load(dir)
        // The ticker calls this every 1.5 s; build the card once per directory, saved result
        // object (null when none is saved) and history-file stamp (v1.49.28), so a history file
        // change alone rebuilds the card. The cache is one immutable entry (v1.49.29), never
        // reused across directories (v1.49.30): a reader never sees a torn result/stamp pair.
        // cardFresh takes the entry itself (v1.49.31); the no-result card is cached on the same
        // path since v1.49.32, so the NOT RUN YET state does not re-read the history file on
        // every tick.
        val stamp = runCatching { PrototypeStore.historyStamp(dir) }.getOrDefault("")
        cardCache?.let { if (cardFresh(it, r, dir.path, stamp)) return it.value }
        val history = runCatching { PrototypeStore.loadHistory(dir) }.getOrNull()
        val rows = if (history == null) emptyList() else formatHistory(history, HISTORY_SHOWN)
        val histTotal = history?.length() ?: 0
        val cs = if (r == null) {
            // No saved result. Stored history rows, if any (a deleted prototype.json with the
            // history file still present), stay visible on the card (v1.49.31), so the card lists
            // the same stored runs as the report.
            CardState("none", "NOT RUN YET", 0, emptyList(),
                "No prototype run yet.\nPick a budget, then press Start.", history = rows, historyTotal = histTotal)
        } else {
            val series = PrototypeFormat.floats(r.optJSONArray("lossNextSeries") ?: r.optJSONArray("lossSeries"))
            val st = r.optString("status")
            if (st == "ready") {
                CardState("ready", "READY", 1000, series, readyDetail(r), sampleRows(r), sampleSummary(r), checkRows(r), rows, longSampleRow(r), histTotal)
            } else when (st) {
                "error" -> CardState("error", "ERROR", 0, series, otherDetail(r), history = rows, historyTotal = histTotal)
                "stopped" -> CardState("stopped", "STOPPED", 0, series, otherDetail(r), history = rows, historyTotal = histTotal)
                "interrupted" -> CardState("interrupted", "INTERRUPTED", 0, emptyList(), otherDetail(r), history = rows, historyTotal = histTotal)
                else -> CardState("none", "NOT RUN YET", 0, emptyList(), otherDetail(r), history = rows, historyTotal = histTotal)
            }
        }
        cardCache = CardEntry(dir.path, r, stamp, cs)
        return cs
    }

    /** Detail text for a saved non-ready result (error, stopped, interrupted); shared by cardState and report. */
    internal fun otherDetail(r: JSONObject): String = when (r.optString("status")) {
        "error" -> "Last automatic run failed: ${r.optString("error")}\nPress Start to try again."
        "stopped" -> "Last automatic run stopped: ${r.optString("note").ifEmpty { "stopped by user" }}\nPress Start to run again." +
            stoppedDetail(r)
        "interrupted" -> "The last automatic run was interrupted (the app closed during the run).\nPress Start to run again."
        else -> "No prototype run yet.\nPick a budget, then press Start."
    }

    /**
     * Component totals and shape summary of a `Native.specJson()` object, one line per component.
     * Shared by the Dashboard spec card and `report` so both format the spec the same way.
     * Since v1.49.14 the formatting runs in the Rust core (`CoreNative.protoReportSpecSummary`);
     * a non-object component element is skipped there (the engine never emits one).
     */
    fun specSummary(spec: JSONObject): String = CoreNative.protoReportSpecSummary(spec.toString())

    /**
     * Plain-text report of the saved automatic prototype result (result lines, automatic checks,
     * samples best first), the last manual check, the run history, and the model spec and device
     * the engine/app report at runtime. Only saved or measured values are printed; a section says
     * so when nothing exists yet.
     */
    fun report(ctx: Context): String {
        val sb = StringBuilder()
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        sb.append("IMA Trainer — automatic prototype report\n")
        sb.append("app: ").append(ReportEnv.app(ctx)).append("\n")
        sb.append("device: ").append(ReportEnv.device()).append("\n")
        sb.append("generated: ").append(stamp.format(java.util.Date())).append("\n")
        val spec = runCatching { JSONObject(Native.specJson()) }.getOrNull()
        if (spec != null) {
            sb.append("\nMODEL SPEC (reported by the engine)\n")
            sb.append("parameters: ").append(spec.optLong("totalParams")).append(" · packed payload: ")
                .append(spec.optLong("payloadBytes")).append(" bytes · Engram: ").append(spec.optLong("engramParams"))
                .append(" · valid: ").append(spec.optBoolean("valid")).append("\n")
            sb.append(specSummary(spec)).append("\n")
        }
        val r = PrototypeStore.load(ctx)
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
                    val longBlock = longSampleBlock(r)
                    if (longBlock.isNotEmpty()) sb.append(longBlock)
                }
                "stopped", "error", "interrupted" -> sb.append(otherDetail(r)).append("\n")
                // load() reports a "running" file from a closed process as "interrupted", so a running
                // record only exists while the run is active; print the live step and progress.
                "running" -> sb.append("Run in progress at step: ").append(AutoPrototype.step).append("\n").append(AutoPrototype.progress).append("\n")
                else -> sb.append("No result lines available for this saved status.\n")
            }
        }
        val manual = PrototypeStore.loadManualCheck(ctx)
        if (manual != null && manual.optBoolean("ok")) {
            sb.append("\nLAST MANUAL CHECK (not part of the automatic result)\n")
            sb.append(manualLine(manual)).append("\n")
        }
        val hist = runCatching { PrototypeStore.loadHistory(ctx) }.getOrNull()
        if (hist != null && hist.length() > 0) {
            val hn = hist.length()
            sb.append("\nRUN HISTORY (newest first, ").append(hn).append(if (hn == 1) " run)\n" else " runs)\n")
            // The report prints every saved run (the card shows only the newest HISTORY_SHOWN).
            for (l in formatHistory(hist, hn)) sb.append(l).append("\n")
        }
        return sb.toString().trimEnd() + "\n"
    }

    // One owner for budget names since v1.28.0: PrototypeFormat.AUTO_BUDGETS.
    private fun budgetName(chunks: Int): String = PrototypeFormat.autoBudgetName(chunks)

    /**
     * Heading of the Dashboard run-history block (v1.49.26): names the shown rows and, when the
     * history file keeps more runs than the card shows, the stored count: "RUN HISTORY — newest
     * 6 of 13 runs"; "RUN HISTORY — newest first (4 runs)" when every stored run is shown;
     * "" when no run is stored. Pure text.
     */
    internal fun historyHeading(shown: Int, total: Int): String {
        if (total <= 0) return ""
        if (total > shown) return "RUN HISTORY — newest $shown of $total runs"
        return "RUN HISTORY — newest first ($total " + (if (total == 1) "run" else "runs") + ")"
    }

    /**
     * Redraw key of the Dashboard run-history block (v1.49.27): the heading and the shown rows,
     * so the block is rebuilt when the heading changes alone (a stored-count change with the same
     * rows), not only when a row changes. Pure text.
     */
    internal fun historyViewKey(heading: String, rows: List<String>): String = heading + "|" + rows.joinToString("|")

    /**
     * Three lines per saved history entry, newest first, at most [max] entries. Pure JSON-to-text.
     * Since v1.49.23 the newest row ends with ` · same numbers as #N` when it repeats an older run
     * ([repeatOfNewest]) that is shown in the same list. Since v1.49.25 a row whose entry carries
     * the held-out probe fields shows ` · probe <before>→<after>` after the mask note
     * ([PrototypeFormat.probeHistoryNote]); older entries have no probe fields and no note.
     */
    internal fun formatHistory(arr: JSONArray, max: Int): List<String> {
        val out = ArrayList<String>()
        val date = java.text.SimpleDateFormat("MM-dd HH:mm", Locale.US)
        for (i in 0 until minOf(arr.length(), max)) {
            val h = arr.optJSONObject(i) ?: continue
            val chunks = h.optInt("budgetChunks", 0)
            val name = budgetName(chunks)
            // "Quick 32 chunks", or "64 chunks" for a count without a preset name (custom or older runs).
            val budgetText = if (name.isEmpty()) "$chunks chunks" else "$name $chunks chunks"
            val start = when (h.optString("startWeights")) {
                "fresh" -> "fresh weights"
                "checkpoint" -> "from ${h.optString("resumedFrom")} (" + String.format(Locale.US, "%,d", h.optLong("resumedTokens", 0)) + " tokens before)"
                else -> "start not recorded"
            }
            val top1 = h.optDouble("top1Acc", -1.0)
            val sb = StringBuilder()
            sb.append("#").append(i + 1).append("  ").append(date.format(java.util.Date(h.optLong("time", 0L))))
                .append(" · ").append(budgetText).append(" · ").append(start).append("\n")
            sb.append("    ").append(String.format(Locale.US, "%,d", h.optLong("trainedTokens", 0))).append(" tokens · EMA ")
                .append(PrototypeFormat.f3(h.optDouble("loss", -1.0))).append(" · next ").append(PrototypeFormat.f3(h.optDouble("lossNext", -1.0)))
                .append(" · top-1 ").append(if (top1 >= 0) PrototypeFormat.pct(top1) else "–")
                .append(" · eval ").append(PrototypeFormat.f3(h.optDouble("evalNll", -1.0))).append("\n")
            sb.append("    ").append(String.format(Locale.US, "%.2f tok/s", h.optDouble("tokensPerSec", 0.0)))
                .append(" · ").append(h.optString("checkpoint").ifEmpty { "no checkpoint" })
            // Entries since v1.22.0 record vocabLossMask: their loss values cover the built
            // vocabulary, not the 256,000 output ids (older entries have no field and no marker).
            val hmask = PrototypeFormat.lossMask(h)
            if (hmask > 0) sb.append(" · loss masked to ").append(PrototypeFormat.vocabLabel(hmask)).append(" ids")
            // v1.49.25: the held-out probe of the run (same tokens before → after training);
            // entries saved before v1.49.25 have no probe fields and show no note.
            sb.append(PrototypeFormat.probeHistoryNote(h))
            // v1.49.23: a run that repeats an older run's numbers says so on the newest row, when
            // that older row is in the shown range (the report shows every stored run, up
            // to 32 since v1.49.26; the card 6).
            if (i == 0) {
                val j = repeatOfNewest(arr)
                if (j in 1 until minOf(arr.length(), max)) sb.append(" · same numbers as #").append(j + 1)
            }
            out.add(sb.toString())
        }
        return out
    }

    /**
     * v1.49.23: 0-based index of the first entry after the newest one (index 0) that holds the same
     * result as the newest entry, or -1 when none matches or the data is missing. The automatic
     * prototype is deterministic: every fresh run resets the session to the same weights and the
     * run reuses the newest stream that fits the budget, so a fresh Quick run on the same data gives
     * the same numbers every time (the device history held six such runs). Two entries are the same
     * result when `budgetChunks`, `startWeights`, `resumedFrom`, `resumedTokens`, `trainedTokens`,
     * `vocabLossMask`, `loss`, `lossNext`, `top1Acc` and `evalNll` are equal and the four measured
     * numbers exist on both sides; `time`, `tokensPerSec` and `checkpoint` differ between runs and
     * are left out. The probe fields (v1.49.25) are not compared: for the same start, window and
     * settings the probe is deterministic, so equal runs carry equal probes and an older entry
     * without probe fields still matches.
     */
    internal fun repeatOfNewest(arr: JSONArray): Int {
        val a = arr.optJSONObject(0) ?: return -1
        for (j in 1 until arr.length()) {
            if (sameResult(a, arr.optJSONObject(j))) return j
        }
        return -1
    }

    /** True when history entries [a] and [b] hold the same result (see [repeatOfNewest]). */
    internal fun sameResult(a: JSONObject?, b: JSONObject?): Boolean {
        if (a == null || b == null) return false
        if (a.optInt("budgetChunks", 0) != b.optInt("budgetChunks", 0)) return false
        if (a.optString("startWeights") != b.optString("startWeights")) return false
        if (a.optString("resumedFrom") != b.optString("resumedFrom")) return false
        if (a.optLong("resumedTokens", 0) != b.optLong("resumedTokens", 0)) return false
        val trained = a.optLong("trainedTokens", 0)
        if (trained <= 0 || trained != b.optLong("trainedTokens", 0)) return false
        if (a.optInt("vocabLossMask", 0) != b.optInt("vocabLossMask", 0)) return false
        for (k in arrayOf("loss", "lossNext", "top1Acc", "evalNll")) {
            val x = a.optDouble(k, -1.0); val y = b.optDouble(k, -1.0)
            // Missing (-1) or not a number on the left, or a different value: not the same result.
            if (!(x >= 0.0) || x != y) return false
        }
        return true
    }

    private fun budgetLabel(chunks: Int): String {
        val n = budgetName(chunks)
        return if (n.isEmpty()) "$chunks chunks" else "$n ($chunks chunks)"
    }

    internal fun sampleRows(r: JSONObject): List<SampleRow> {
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

    /** Sample summary line of a saved result; built in the core since v1.49.14 (`protoReportSampleSummary`). */
    internal fun sampleSummary(r: JSONObject): String = CoreNative.protoReportSampleSummary(r.toString())

    /** One line: after how many tokens the ACL boundary first fired (its step), or that it never fired; from the core since v1.49.14. */
    internal fun boundaryHit(step: Int): String = CoreNative.protoReportBoundaryHit(step)

    /** Meta line of the longer automatic sample (ACL boundary stop off); built in the core since v1.49.14. */
    internal fun longSampleMeta(c: JSONObject): String = CoreNative.protoReportLongSampleMeta(c.toString())

    /** The longer automatic sample as a Dashboard row, or null when the result has none (results before v1.20.0). */
    internal fun longSampleRow(r: JSONObject): SampleRow? {
        val c = r.optJSONObject("longSample") ?: return null
        if (c.length() == 0 || (c.optInt("tokens", 0) <= 0 && c.optString("text").isEmpty())) return null
        return SampleRow(c.optString("prompt"), c.optString("text"), longSampleMeta(c), false)
    }

    /** Report block of the longer automatic sample, or "" when the result has none; built in the core since v1.49.14. */
    internal fun longSampleBlock(r: JSONObject): String = CoreNative.protoReportLongSampleBlock(r.toString())

    /**
     * Text of the last manual check in the report; built in the core since v1.49.14. Old saved
     * checks (before v1.20.0) print without the boundary-stop fields.
     */
    internal fun manualLine(manual: JSONObject): String = CoreNative.protoReportManualLine(manual.toString())

    /** Check rows of a saved result; read in the core since v1.49.14 as flat name, "1"/"0", detail triples. */
    internal fun checkRows(r: JSONObject): List<CheckRow> {
        val f = CoreNative.protoReportCheckRows(r.toString())
        val out = ArrayList<CheckRow>(f.size / 3)
        var i = 0
        while (i + 2 < f.size) {
            out.add(CheckRow(f[i], f[i + 1] == "1", f[i + 2]))
            i += 3
        }
        return out
    }

    /** Output ids a run's loss covers, for the comparison line: all 256,000 or the masked vocabulary. */
    private fun lossRange(mask: Int): String =
        if (PrototypeFormat.normalizeMask(mask) > 0) String.format(Locale.US, "%,d vocabulary ids", mask)
        else "all " + PrototypeFormat.VOCAB_LABEL + " ids"

    /**
     * One line: how this run changed against the previous finished run. Empty when there is none.
     * Loss values (next-token, EMA, top-1, unseen NLL, and since v1.49.25 the probe gain
     * `before − after`) are compared only when both runs scored the
     * same output ids (vocabLossMask equal; 0 = all 256,000 ids, the value of older results). A run
     * with the vocabulary-masked loss (v1.22.0) compared with an older full-vocab run prints
     * `loss not compared (previous run scored …, this run scored …)` and only the speed delta.
     * The probe gain is left out when either run has no valid probe (results before v1.49.24,
     * a probe that was not measured).
     */
    internal fun previousLine(r: JSONObject): String {
        val p = r.optJSONObject("previous") ?: return ""
        val parts = ArrayList<String>()
        fun delta(label: String, key: String, fmt: (Double) -> String) {
            val a = r.optDouble(key, -1.0); val b = p.optDouble(key, -1.0)
            if (a >= 0 && b >= 0) parts.add(label + " " + (if (a - b >= 0) "+" else "\u2212") + fmt(Math.abs(a - b)))
        }
        val curMask = PrototypeFormat.lossMask(r)
        val prevMask = PrototypeFormat.lossMask(p)
        if (curMask == prevMask) {
            delta("next-token loss", "lossNext") { String.format(Locale.US, "%.3f", it) }
            delta("loss EMA", "loss") { String.format(Locale.US, "%.3f", it) }
            delta("top-1 accuracy", "top1Acc") { String.format(Locale.US, "%.1f%%", it * 100.0) }
            delta("unseen NLL", "evalNll") { String.format(Locale.US, "%.3f", it) }
            // v1.49.25: probe gain (before − after: how much training lowered the probe NLL on
            // the same tokens) of this run minus the previous run's; left out when either run
            // has no valid probe (older results, a probe that was not measured).
            val g = PrototypeFormat.probeGain(r); val pg = PrototypeFormat.probeGain(p)
            if (g != null && pg != null) {
                parts.add("probe gain " + (if (g - pg >= 0) "+" else "\u2212") + String.format(Locale.US, "%.3f", Math.abs(g - pg)))
            }
        } else {
            parts.add("loss not compared (previous run scored " + lossRange(prevMask) + ", this run scored " + lossRange(curMask) + ")")
        }
        delta("speed", "tokensPerSec") { String.format(Locale.US, "%.2f tok/s", it) }
        if (parts.isEmpty()) return ""
        val chunks = p.optInt("budgetChunks", 0)
        val n = budgetName(chunks)
        return "vs previous " + (if (n.isEmpty()) "run" else "$n run") + " ($chunks chunks): " + parts.joinToString(" · ")
    }

    /** How the run started: fresh deterministic weights or a continued checkpoint. Empty for older saved results; built in the core since v1.49.14. */
    internal fun startLine(r: JSONObject): String = CoreNative.protoReportStartLine(r.toString())

    internal fun readyDetail(r: JSONObject): String {
        val ds = r.optString("dataset")
        val sb = StringBuilder()
        sb.append("budget: ").append(budgetLabel(r.optInt("budgetChunks", 0))).append("\n")
        val start = startLine(r)
        if (start.isNotEmpty()) sb.append("start: ").append(start).append("\n")
        sb.append("data: ").append(r.optString("dataSource").ifEmpty { "token stream" }).append(if (ds.isNotEmpty()) " ($ds)" else "").append("\n")
        sb.append("vocabulary: ").append(String.format(Locale.US, "%,d", r.optInt("vocabSize"))).append(" tokens")
        if (r.optBoolean("vocabReused")) sb.append(" (reused existing)")
        else if (!r.optBoolean("vocabTargetReached", true)) sb.append(" (target 256,000 not reached: corpus exhausted)")
        val streamStorage = r.optString("tokenStreamStorage")
        sb.append("\ntoken stream: ").append(r.optString("tokenStream")).append(" (")
            .append(String.format(Locale.US, "%,d", r.optLong("streamTokens"))).append(" tokens, ")
            .append(if (streamStorage == "saf") "microSD" else if (streamStorage == "saf_folder") "SAF folder" else "internal").append(")\n")
        val chunksDone = r.optInt("chunksDone")
        val chunkSize = r.optInt("chunkTokens", AutoPrototype.CHUNK_TOKENS)
        val sessionMs = r.optDouble("sessionMs", 0.0)
        sb.append("training: ").append(chunksDone).append(" chunks · ")
            .append(String.format(Locale.US, "%,d", r.optLong("trainedTokens"))).append(" tokens of max ")
            .append(String.format(Locale.US, "%,d", chunksDone.toLong() * chunkSize)).append(" (chunks stop at EOS) · ")
            .append(String.format(Locale.US, "%.2f", r.optDouble("tokensPerSec", 0.0))).append(" tok/s")
        if (sessionMs > 0 && chunksDone > 0) sb.append(" · ").append(String.format(Locale.US, "%.0f", sessionMs / chunksDone)).append(" ms/chunk")
        // Continued runs since v1.17.0 record the stream token index where training read started in
        // `streamOffset`; older results also carry `resumedTokens`, but that was not a data offset.
        val streamOffset = r.optLong("streamOffset", 0)
        if (streamOffset > 0) sb.append(" · starts at token ").append(String.format(Locale.US, "%,d", streamOffset))
        // Since v1.22.0 the automatic run scores its loss over the built vocabulary; older results
        // have no vocabLossMask and print no note (their loss covers all 256,000 ids).
        val lossMask = PrototypeFormat.lossMask(r)
        if (lossMask > 0) sb.append(" · loss masked to ").append(PrototypeFormat.vocabLabel(lossMask))
            .append(" of ").append(PrototypeFormat.VOCAB_LABEL).append(" ids")
        // Since v1.23.0 the automatic run records its learning-rate multiplier (engine flipScale);
        // absent (older results, default) or 1.0 prints no note. Since v1.24.0 the stored value is
        // read through the engine rule (PrototypeFormat.rateNote -> normalizeScale, one owner for
        // the text since v1.27.1), so a corrupt out-of-range value shows the rate the engine would
        // use.
        sb.append(PrototypeFormat.rateNote(r.optDouble("flipScale", 1.0)))
        sb.append("\nloss: EMA ").append(PrototypeFormat.f3(r.optDouble("loss", -1.0))).append(" · next-token ").append(PrototypeFormat.f3(r.optDouble("lossNext", -1.0)))
            .append(" · MTP ").append(PrototypeFormat.f3(r.optDouble("lossMtp", -1.0)))
            .append("\n      ACL scope ").append(PrototypeFormat.f3(r.optDouble("lossScope", -1.0))).append(" · boundary ").append(PrototypeFormat.f3(r.optDouble("lossBoundary", -1.0)))
            .append(" · halt ").append(PrototypeFormat.f3(r.optDouble("lossHalt", -1.0))).append(" · ponder ").append(PrototypeFormat.f3(r.optDouble("lossPonder", -1.0)))
        if (r.has("top1Acc")) {
            sb.append("\naccuracy: top-1 ").append(PrototypeFormat.pct(r.optDouble("top1Acc", 0.0))).append(" · MTP top-1 ").append(PrototypeFormat.pct(r.optDouble("mtpTop1Acc", 0.0)))
                .append("\n          scope ").append(PrototypeFormat.pct(r.optDouble("scopeAcc", 0.0))).append(" · boundary ").append(PrototypeFormat.pct(r.optDouble("boundaryAcc", 0.0)))
                .append(" · engram hit ").append(PrototypeFormat.pct(r.optDouble("engramHitRate", 0.0)))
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
                sb.append(PrototypeFormat.unseenSummary(r))
            } else {
                sb.append("not measured: ").append(r.optString("evalError").ifEmpty { "no evaluation result" })
            }
        }
        // v1.49.24: the held-out probe (the same tokens scored before and after training).
        val probe = PrototypeFormat.probeLine(r)
        if (probe.isNotEmpty()) sb.append("\n").append(probe)
        val prev = previousLine(r)
        if (prev.isNotEmpty()) sb.append("\n").append(prev)
        return sb.toString()
    }

    internal fun stoppedDetail(r: JSONObject): String {
        if (!r.has("lossNext")) return ""
        val sb = StringBuilder()
        val start = startLine(r)
        if (start.isNotEmpty()) sb.append("\nstart: ").append(start)
        sb.append("\nprogress: ").append(r.optLong("chunksDone")).append(" chunks · ")
            .append(String.format(Locale.US, "%,d", r.optLong("trainedTokens"))).append(" tokens · loss EMA ")
            .append(PrototypeFormat.f3(r.optDouble("loss", -1.0))).append(" · next-token ").append(PrototypeFormat.f3(r.optDouble("lossNext", -1.0)))
        if (r.has("lossMtp")) sb.append("\n      MTP ").append(PrototypeFormat.f3(r.optDouble("lossMtp", -1.0))).append(" · ACL scope ")
            .append(PrototypeFormat.f3(r.optDouble("lossScope", -1.0))).append(" · boundary ").append(PrototypeFormat.f3(r.optDouble("lossBoundary", -1.0)))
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
}
