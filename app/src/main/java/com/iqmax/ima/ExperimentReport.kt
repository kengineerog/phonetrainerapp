package com.iqmax.ima

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Plain-text report of the recorded experiments (Experiments tab → "Report (view, copy,
 * share)"). It reads the saved `experiments/results.json` rows through [Experiments.loadResults]
 * and prints the newest runs, newest first, with the same arm summary as the Experiments card
 * ([armSummary], one owner for both). Inputs are saved records only; nothing is pre-filled.
 * [header] and [body] take plain text and JSON, so host JVM tests (`ExperimentReportTest`) run
 * them without Android classes.
 */
object ExperimentReport {
    /** Recorded results printed in one report (the Experiments card lists the newest 12 too). */
    internal const val REPORT_MAX = 12

    /** Plain-text report: app/device header plus the newest recorded experiments. */
    fun report(ctx: Context): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val pi = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }.getOrNull()
        val device = listOf(android.os.Build.MANUFACTURER, android.os.Build.MODEL)
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(" ")
        val app = (pi?.versionName ?: "?") + " (versionCode " + (pi?.longVersionCode ?: -1) +
            ") · package " + ctx.packageName
        val dev = device.ifEmpty { "unknown" } + " · Android " + android.os.Build.VERSION.RELEASE +
            " (API " + android.os.Build.VERSION.SDK_INT + ") · " + android.os.Build.SUPPORTED_ABIS.joinToString("+")
        val results = runCatching { Experiments.loadResults(ctx) }.getOrElse { JSONArray() }
        return header(app, dev, stamp.format(Date())) + "\n" + body(results)
    }

    /** Report title and environment lines, the same header style as the automatic prototype report. */
    internal fun header(app: String, device: String, generated: String): String =
        "IMA Trainer — experiment report\n" +
            "app: $app\n" +
            "device: $device\n" +
            "generated: $generated\n"

    /**
     * Recorded results, newest first: at most the newest [REPORT_MAX] runs, each with its title
     * line, question, error, setup, arms and note. An empty list says so; when older runs exist
     * beyond the cap, the section title counts them ("newest 12 of 15 runs").
     */
    internal fun body(results: JSONArray): String {
        val n = results.length()
        val sb = StringBuilder()
        if (n == 0) {
            sb.append("RECORDED EXPERIMENTS\nNo recorded experiments. Run one on the Experiments tab first.\n")
            return sb.toString()
        }
        val shown = minOf(n, REPORT_MAX)
        sb.append("RECORDED EXPERIMENTS (newest first, ")
        if (shown < n) sb.append("newest ").append(shown).append(" of ").append(n).append(" runs)\n")
        else sb.append(shown).append(if (shown == 1) " run)\n" else " runs)\n")
        for (k in 0 until shown) {
            val r = results.optJSONObject(n - 1 - k) ?: continue
            sb.append("\n").append(runBlock(r))
        }
        return sb.toString()
    }

    /**
     * One recorded experiment: `#id title · time · status`, the question and error lines when
     * saved, the setup line (budget and files A/B), one [armSummary] per arm in saved order and
     * the note line when saved.
     */
    internal fun runBlock(r: JSONObject): String {
        val sb = StringBuilder()
        sb.append("#").append(r.optInt("expId", 0)).append(" ").append(r.optString("title"))
            .append(" · ").append(CheckpointStore.fmtTime(r.optLong("time", 0L)))
            .append(" · ").append(r.optString("status")).append("\n")
        val q = r.optString("question")
        if (q.isNotEmpty()) sb.append("question: ").append(q).append("\n")
        val err = r.optString("error")
        if (err.isNotEmpty()) sb.append("error: ").append(err).append("\n")
        sb.append("setup: ").append(r.optInt("chunks", 0)).append(" chunks × ")
            .append(r.optInt("chunkTokens", 0)).append(" tokens per chunk")
        val a = r.optString("tokenA")
        val b = r.optString("tokenB")
        if (a.isNotEmpty() || b.isNotEmpty()) {
            sb.append(" · files A=").append(a.ifEmpty { "–" }).append(" B=").append(b.ifEmpty { "–" })
        }
        sb.append("\n")
        val arms = r.optJSONObject("arms")
        if (arms != null) {
            val keys = arms.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val o = arms.optJSONObject(k) ?: continue
                sb.append(armSummary(k, o)).append("\n")
            }
        }
        val note = r.optString("note")
        if (note.isNotEmpty()) sb.append("note: ").append(note).append("\n")
        return sb.toString()
    }

    /**
     * One arm of a recorded experiment, shared by the Experiments card and the report: an empty
     * arm reads "no data", a failed arm reads "error <text>", else two lines with loss, next-token
     * and MTP losses, cycles, speed, flips, top-1, MTP top-1, scope and boundary accuracy, chunk
     * budget, token file and the mask note of [PrototypeFormat.armMaskNote].
     */
    internal fun armSummary(label: String, o: JSONObject): String {
        if (o.length() == 0) return "• $label: no data"
        if (o.optString("state") == "error") return "• $label: error ${o.optString("error")}"
        val maskNote = PrototypeFormat.armMaskNote(o)
        return String.format(Locale.US, "• %s: loss %.4f · next %.4f · mtp %.4f · cycles %.2f · %.3f tok/s · flips %.2e\n   top1 %.1f%% · mtp-top1 %.1f%% · scope %.1f%% · boundary %.1f%% · chunks %d×%d · file %s",
            label, o.optDouble("loss", -1.0), o.optDouble("lossNext", -1.0), o.optDouble("lossMtp", -1.0), o.optDouble("avgCycles", 0.0),
            o.optDouble("tokensPerSec", 0.0), o.optDouble("flipRate", 0.0), o.optDouble("top1Acc", 0.0) * 100, o.optDouble("mtpTop1Acc", 0.0) * 100,
            o.optDouble("scopeAcc", 0.0) * 100, o.optDouble("boundaryAcc", 0.0) * 100, o.optInt("chunksDone"), o.optInt("chunkTokens"), o.optString("tokenFile")) +
            maskNote
    }
}
