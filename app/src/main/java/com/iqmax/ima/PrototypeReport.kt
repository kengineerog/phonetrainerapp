package com.iqmax.ima

import android.content.Context
import org.json.JSONObject
import java.util.Locale

/**
 * Plain-text report of the automatic prototype: it turns the saved result, the last manual
 * check, the run history and the runtime model spec and device data into the shareable report
 * text ([report]) and formats the spec lines ([specSummary]). The Dashboard card state and its
 * cache moved to [PrototypeCard] in v1.49.33, the pure history and comparison text to
 * [PrototypeHistoryText]; the detail and sample builders stay in [PrototypeCard] and are shared
 * with the report. Inputs are saved data from [PrototypeStore], the live run state
 * (`AutoPrototype.step`, `progress`), runtime info (`Native.specJson()`, package and device data)
 * and the shared number helpers in [PrototypeFormat]; nothing is pre-filled. The pipeline is in
 * [AutoPrototype].
 */
object PrototypeReport {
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
                    sb.append(PrototypeCard.readyDetail(r)).append("\n")
                    val checks = PrototypeCard.checkRows(r)
                    if (checks.isNotEmpty()) {
                        val passed = checks.count { it.ok }
                        sb.append("\nAUTOMATIC CHECKS (").append(passed).append(" / ").append(checks.size).append(" passed)\n")
                        for (c in checks) sb.append(if (c.ok) "  ✓ " else "  ✗ ").append(c.name).append(": ").append(c.detail).append("\n")
                    }
                    val rows = PrototypeCard.sampleRows(r)
                    if (rows.isNotEmpty()) {
                        sb.append("\nSAMPLES (best first)\n")
                        val sum = PrototypeCard.sampleSummary(r)
                        if (sum.isNotEmpty()) sb.append(sum).append("\n")
                        for ((i, s) in rows.withIndex()) {
                            sb.append(i + 1).append(". prompt: \"").append(s.prompt.replace("\n", "\\n")).append("\"\n")
                            sb.append("   text: \"").append(s.text.replace("\n", "\\n")).append("\"\n")
                            sb.append("   ").append(s.meta).append("\n")
                        }
                    }
                    val longBlock = PrototypeCard.longSampleBlock(r)
                    if (longBlock.isNotEmpty()) sb.append(longBlock)
                }
                "stopped", "error", "interrupted" -> sb.append(PrototypeCard.otherDetail(r)).append("\n")
                // load() reports a "running" file from a closed process as "interrupted", so a running
                // record only exists while the run is active; print the live step and progress.
                "running" -> sb.append("Run in progress at step: ").append(AutoPrototype.step).append("\n").append(AutoPrototype.progress).append("\n")
                else -> sb.append("No result lines available for this saved status.\n")
            }
        }
        val manual = PrototypeStore.loadManualCheck(ctx)
        if (manual != null && manual.optBoolean("ok")) {
            sb.append("\nLAST MANUAL CHECK (not part of the automatic result)\n")
            sb.append(PrototypeCard.manualLine(manual)).append("\n")
        }
        val hist = runCatching { PrototypeStore.loadHistory(ctx) }.getOrNull()
        if (hist != null && hist.length() > 0) {
            val hn = hist.length()
            sb.append("\nRUN HISTORY (newest first, ").append(hn).append(if (hn == 1) " run)\n" else " runs)\n")
            // The report prints every saved run (the card shows only the newest HISTORY_SHOWN).
            for (l in PrototypeHistoryText.formatHistory(hist, hn)) sb.append(l).append("\n")
        }
        return sb.toString().trimEnd() + "\n"
    }

    /**
     * CSV text of the saved run history for the Dashboard "Export history (CSV)" button
     * (v1.49.41): the stored history array ([PrototypeStore.loadHistory]) turned into CSV by the
     * Rust core ([PrototypeHistoryText.csvText]): header line plus one row per stored run,
     * newest first, all stored runs (up to 32, like the report section). "" when no run is
     * stored or the native call fails.
     */
    fun historyCsv(ctx: Context): String {
        val hist = runCatching { PrototypeStore.loadHistory(ctx) }.getOrNull() ?: return ""
        return PrototypeHistoryText.csvText(hist)
    }
}
