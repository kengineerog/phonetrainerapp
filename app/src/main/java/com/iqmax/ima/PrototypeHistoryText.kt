package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Pure history and comparison text of the automatic prototype (split out of `PrototypeReport` in
 * v1.49.33): the Dashboard history heading and redraw key ([historyHeading], [historyViewKey]),
 * the three-line history rows ([formatHistory]), the repeated-result check ([repeatOfNewest],
 * [sameResult]) and the "vs previous run" line ([previousLine]). Inputs are saved history entries
 * and result objects; the output is text. No files, no state, no Android calls, so host JVM tests
 * can call every helper directly. The card state is in [PrototypeCard], the report in
 * [PrototypeReport].
 */
internal object PrototypeHistoryText {
    // One owner for budget names since v1.28.0: PrototypeFormat.AUTO_BUDGETS.
    private fun budgetName(chunks: Int): String = PrototypeFormat.autoBudgetName(chunks)

    /** `Quick (32 chunks)`, or `64 chunks` for a count without a preset name. */
    internal fun budgetLabel(chunks: Int): String {
        val n = budgetName(chunks)
        return if (n.isEmpty()) "$chunks chunks" else "$n ($chunks chunks)"
    }

    /** Output ids a run's loss covers, for the comparison line: all 256,000 or the masked vocabulary. */
    private fun lossRange(mask: Int): String =
        if (PrototypeFormat.normalizeMask(mask) > 0) fmtUs("%,d vocabulary ids", mask)
        else "all " + PrototypeFormat.VOCAB_LABEL + " ids"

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
     * CSV text of the run-history block for the Dashboard "Export history (CSV)" button
     * (v1.49.41): the core `CoreNative.historyCsv` text of [arr] (header line plus one row per
     * object entry, newest first, 17 columns), or "" when [arr] is empty or the text holds no
     * row (header line only: no object entry or a failed native call). Pure pass-through plus
     * the empty rule.
     */
    internal fun csvText(arr: JSONArray): String {
        if (arr.length() == 0) return ""
        val csv = CoreNative.historyCsv(arr.toString())
        val first = csv.indexOf('\n')
        return if (first < 0 || first == csv.length - 1) "" else csv
    }

    /**
     * Result of [importCsv] (v1.49.43): [history] is the imported run-history array (newest
     * first, 1..32 entries, 17 keys each) and [error] is ""; on a bad file [history] is null and
     * [error] is the reason text from the core. Never both and never neither.
     */
    internal class ImportedHistory(val history: JSONArray?, val error: String)

    /**
     * Import a run-history CSV text (v1.49.43): the core `protohistory::import_csv` rules via
     * `CoreNative.historyImportCsv`. Accepts the text of the "Export history (CSV)" dialog or
     * the saved `.csv` file; entries keep the file order (newest first). A bad file gives the
     * core's reason text (`Run 2: loss "x" is not a number`, `The first row is not the
     * run-history CSV header (17 columns, time_ms first)`, `The file holds 33 runs; the run
     * history keeps at most 32`, ...); a failed native call gives "the core did not answer";
     * an `ok` answer without a usable history array gives "the core returned an unreadable
     * history" (v1.49.44; the audit of v1.49.43 noted that "the core did not answer" was
     * misleading there). Pure text in, JSON array out.
     */
    internal fun importCsv(text: String): ImportedHistory {
        val r = CoreNative.historyImportCsv(text)
        if (r == null || r.size != 2) return ImportedHistory(null, "the core did not answer")
        if (r[0] != "ok") return ImportedHistory(null, r[1].ifEmpty { "the file is not a run-history CSV" })
        val arr = runCatching { JSONArray(r[1]) }.getOrNull()
        if (arr == null || arr.length() == 0) return ImportedHistory(null, "the core returned an unreadable history")
        return ImportedHistory(arr, "")
    }

    /**
     * Result of [merge] (v1.50.0): [history] is the merged run-history array (newest first, at
     * most 32 entries, stored entries kept, an imported entry equal to a kept entry skipped) and
     * [added] is the number of imported entries in it. [history] is null when the native call
     * failed or returned unusable text.
     */
    internal class MergedHistory(val history: JSONArray?, val added: Int)

    /**
     * Merge an imported run-history array into the stored one (v1.50.0): the core
     * `protohistory::merge_json` via `CoreNative.historyMerge`. The stored entries stay, an
     * imported entry equal to a kept entry (a stored entry or an earlier imported one) is
     * skipped, the result is ordered newest first by `time` (an equal time keeps the stored
     * entry first) and holds at most 32 entries, so merging the same CSV file twice adds
     * nothing. Pure JSON in, JSON array out.
     */
    internal fun merge(stored: JSONArray, imported: JSONArray): MergedHistory {
        val r = CoreNative.historyMerge(stored.toString(), imported.toString())
        if (r == null || r.size != 2) return MergedHistory(null, 0)
        val arr = runCatching { JSONArray(r[0]) }.getOrNull() ?: return MergedHistory(null, 0)
        val added = r[1].toIntOrNull() ?: return MergedHistory(null, 0)
        return MergedHistory(arr, added)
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
                "checkpoint" -> "from ${h.optString("resumedFrom")} (" + fmtUs("%,d", h.optLong("resumedTokens", 0)) + " tokens before)"
                else -> "start not recorded"
            }
            val top1 = h.optDouble("top1Acc", -1.0)
            val sb = StringBuilder()
            sb.append("#").append(i + 1).append("  ").append(date.format(java.util.Date(h.optLong("time", 0L))))
                .append(" · ").append(budgetText).append(" · ").append(start).append("\n")
            sb.append("    ").append(fmtUs("%,d", h.optLong("trainedTokens", 0))).append(" tokens · EMA ")
                .append(PrototypeFormat.f3(h.optDouble("loss", -1.0))).append(" · next ").append(PrototypeFormat.f3(h.optDouble("lossNext", -1.0)))
                .append(" · top-1 ").append(if (top1 >= 0) PrototypeFormat.pct(top1) else "–")
                .append(" · eval ").append(PrototypeFormat.f3(h.optDouble("evalNll", -1.0))).append("\n")
            sb.append("    ").append(fmtUs("%.2f tok/s", h.optDouble("tokensPerSec", 0.0)))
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
            delta("next-token loss", "lossNext") { fmtUs("%.3f", it) }
            delta("loss EMA", "loss") { fmtUs("%.3f", it) }
            delta("top-1 accuracy", "top1Acc") { fmtUs("%.1f%%", it * 100.0) }
            delta("unseen NLL", "evalNll") { fmtUs("%.3f", it) }
            // v1.49.25: probe gain (before − after: how much training lowered the probe NLL on
            // the same tokens) of this run minus the previous run's; left out when either run
            // has no valid probe (older results, a probe that was not measured).
            val g = PrototypeFormat.probeGain(r); val pg = PrototypeFormat.probeGain(p)
            if (g != null && pg != null) {
                parts.add("probe gain " + (if (g - pg >= 0) "+" else "\u2212") + fmtUs("%.3f", Math.abs(g - pg)))
            }
        } else {
            parts.add("loss not compared (previous run scored " + lossRange(prevMask) + ", this run scored " + lossRange(curMask) + ")")
        }
        delta("speed", "tokensPerSec") { fmtUs("%.2f tok/s", it) }
        if (parts.isEmpty()) return ""
        val chunks = p.optInt("budgetChunks", 0)
        val n = budgetName(chunks)
        return "vs previous " + (if (n.isEmpty()) "run" else "$n run") + " ($chunks chunks): " + parts.joinToString(" · ")
    }
}
