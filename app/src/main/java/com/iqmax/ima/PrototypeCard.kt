package com.iqmax.ima

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.Locale

/**
 * Dashboard card state, its cache and the detail/sample text of the automatic prototype (split
 * out of `PrototypeReport` in v1.49.33): [cardState] turns the saved result (or the live run
 * state), the run history and the last manual check into a [CardState]; [cardFresh] and
 * [CardCache] hold the one cached card; the detail builders ([readyDetail], [otherDetail],
 * [stoppedDetail], [sampleRows], [checkRows], [longSampleRow], …) are shared with
 * [PrototypeReport.report]. Inputs are saved data from [PrototypeStore], the live run state
 * (`AutoPrototype.running`, `step`, `progress`, `progressPm`), `Engine.refreshStatus()` during a
 * run, runtime info (`Native.specJson()`) and the shared number helpers in [PrototypeFormat];
 * nothing is pre-filled. The pipeline is in [AutoPrototype], the pure history lines in
 * [PrototypeHistoryText], the report in [PrototypeReport].
 */
object PrototypeCard {
    /** Entries shown on the Dashboard card (the history file keeps more; see [PrototypeStore]). */
    private const val HISTORY_SHOWN = 6

    /** Detail text of the no-result card (no saved result yet); one owner since v1.49.33. */
    internal const val NO_RESULT_DETAIL = "No prototype run yet.\nPick a budget, then press Start."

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
         * this count with [PrototypeHistoryText.historyHeading].
         */
        val historyTotal: Int = 0
    )

    /**
     * Cached Dashboard card with the inputs it was built from (v1.49.29; directory-aware since
     * v1.49.30); [forResult] is null for the no-result card (v1.49.32). The entry is immutable
     * and published as one value; internal since v1.49.31 so [cardFresh] takes the entry itself.
     */
    internal class CardEntry(val dir: String, val forResult: JSONObject?, val stamp: String, val value: CardState)

    /**
     * Holder of the one cached card (v1.49.33): a small object of its own, so the swap and the
     * reset ([clear]) are explicit. The `@Volatile` field gives visibility between the 1.5 s
     * Dashboard ticker and a writer; the entry is immutable, so a reader never sees a torn
     * result/stamp pair.
     */
    internal object CardCache {
        @Volatile var entry: CardEntry? = null
        fun clear() { entry = null }
    }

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
    internal fun clearCardCache() { CardCache.clear() }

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
        // path since v1.49.32, so the NOT RUN YET state skips the history read and the card
        // build while the directory, result and stamp stay the same (the result file and the
        // stamp are still loaded on each tick). The holder is [CardCache] since v1.49.33.
        val stamp = runCatching { PrototypeStore.historyStamp(dir) }.getOrDefault("")
        CardCache.entry?.let { if (cardFresh(it, r, dir.path, stamp)) return it.value }
        val history = runCatching { PrototypeStore.loadHistory(dir) }.getOrNull()
        val rows = if (history == null) emptyList() else PrototypeHistoryText.formatHistory(history, HISTORY_SHOWN)
        val histTotal = history?.length() ?: 0
        val cs = if (r == null) {
            // No saved result. Stored history rows, if any (a deleted prototype.json with the
            // history file still present), stay visible on the card (v1.49.31), so the card lists
            // the same stored runs as the report.
            noneCard(NO_RESULT_DETAIL, rows, histTotal)
        } else {
            val series = PrototypeFormat.floats(r.optJSONArray("lossNextSeries") ?: r.optJSONArray("lossSeries"))
            val st = r.optString("status")
            if (st == "ready") {
                CardState("ready", "READY", 1000, series, readyDetail(r), sampleRows(r), sampleSummary(r), checkRows(r), rows, longSampleRow(r), histTotal)
            } else when (st) {
                "error" -> CardState("error", "ERROR", 0, series, otherDetail(r), history = rows, historyTotal = histTotal)
                "stopped" -> CardState("stopped", "STOPPED", 0, series, otherDetail(r), history = rows, historyTotal = histTotal)
                "interrupted" -> CardState("interrupted", "INTERRUPTED", 0, emptyList(), otherDetail(r), history = rows, historyTotal = histTotal)
                else -> noneCard(otherDetail(r), rows, histTotal)
            }
        }
        CardCache.entry = CardEntry(dir.path, r, stamp, cs)
        return cs
    }

    /** One owner for the `NOT RUN YET` card (v1.49.33): the no saved result branch and the fallback status branch. */
    private fun noneCard(detail: String, rows: List<String>, total: Int): CardState =
        CardState("none", "NOT RUN YET", 0, emptyList(), detail, history = rows, historyTotal = total)

    /** Detail text for a saved non-ready result (error, stopped, interrupted); shared by cardState and report. */
    internal fun otherDetail(r: JSONObject): String = when (r.optString("status")) {
        "error" -> "Last automatic run failed: ${r.optString("error")}\nPress Start to try again."
        "stopped" -> "Last automatic run stopped: ${r.optString("note").ifEmpty { "stopped by user" }}\nPress Start to run again." +
            stoppedDetail(r)
        "interrupted" -> "The last automatic run was interrupted (the app closed during the run).\nPress Start to run again."
        else -> NO_RESULT_DETAIL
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

    /** How the run started: fresh deterministic weights or a continued checkpoint. Empty for older saved results; built in the core since v1.49.14. */
    internal fun startLine(r: JSONObject): String = CoreNative.protoReportStartLine(r.toString())

    internal fun readyDetail(r: JSONObject): String {
        val ds = r.optString("dataset")
        val sb = StringBuilder()
        sb.append("budget: ").append(PrototypeHistoryText.budgetLabel(r.optInt("budgetChunks", 0))).append("\n")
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
        val prev = PrototypeHistoryText.previousLine(r)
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
