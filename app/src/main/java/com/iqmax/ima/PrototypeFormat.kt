package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Pure text helpers of the automatic prototype, shared by the pipeline ([AutoPrototype]) and
 * the result text ([PrototypeReport]): the uniform reference NLL, the `unseen:` summary, the
 * number formatters, the continued-run offset rules and the Dashboard Continue hint. They take
 * JSON values and return strings;
 * no files, no state, no Android calls, so host JVM tests can call them.
 */
object PrototypeFormat {
    /** Uniform-guess cross-entropy over the 256,000 output ids: ln(256,000). */
    val UNIFORM_NLL = Math.log(256000.0)

    /**
     * One line for the held-out evaluation: NLL, bits/token, token count and the uniform reference
     * ln(256,000). Shared by the `unseen` check and the `unseen:` line of the card detail and report.
     */
    fun unseenSummary(r: JSONObject): String {
        val nll = r.optDouble("evalNll", -1.0)
        return String.format(Locale.US, "NLL %.3f (%.2f bits/token) on %,d tokens after the trained part · uniform reference %.3f (ln 256,000)",
            nll, nll / Math.log(2.0), r.optInt("evalTokens", 0), r.optDouble("evalUniformNll", UNIFORM_NLL))
    }

    /** Three-decimal number, or "–" for a missing negative value. */
    fun f3(v: Double): String = if (v < 0) "–" else String.format(Locale.US, "%.3f", v)

    /** Percent with one decimal. */
    fun pct(v: Double): String = String.format(Locale.US, "%.1f%%", v * 100.0)

    /** Time left as m:ss or h:mm:ss. */
    fun fmtEta(sec: Long): String =
        if (sec >= 3600) String.format(Locale.US, "%d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
        else String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)

    /** Values of a JSON number array as floats; empty for null or empty input. */
    fun floats(a: JSONArray?): List<Float> =
        if (a == null || a.length() == 0) emptyList() else List(a.length()) { a.optDouble(it, 0.0).toFloat() }

    /**
     * Error text when a continued run cannot start at the stream token index [processedTokens]
     * because the token stream ends there or earlier; null when the offset is usable or the
     * stream length is unknown (0). Called by [AutoPrototype] before training starts.
     */
    fun offsetError(checkpoint: String, processedTokens: Long, streamTokens: Long, streamName: String): String? {
        if (streamTokens <= 0 || processedTokens < streamTokens) return null
        return "The checkpoint $checkpoint has processed " + String.format(Locale.US, "%,d", processedTokens) +
            " tokens, but the token stream $streamName has only " + String.format(Locale.US, "%,d", streamTokens) +
            " tokens. Pick another checkpoint or token stream, or use fresh weights."
    }

    /**
     * Error text when fewer than `(budgetChunks − 1) × chunkTokens + 2` tokens are left in the
     * stream from token [startToken]: the native trainer consumes at most [chunkTokens] tokens per
     * chunk (less when a chunk stops at EOS), so a full budget needs at least that many. This is
     * the smallest remaining count that can always fill [budgetChunks] chunks. Null when the
     * budget fits or the stream length is unknown (0). Called by [AutoPrototype] before training.
     */
    fun shortStreamError(streamName: String, startToken: Long, streamTokens: Long, budgetChunks: Int, chunkTokens: Int): String? {
        if (streamTokens <= 0 || budgetChunks <= 0 || chunkTokens <= 0) return null
        val minTokens = (budgetChunks - 1).toLong() * chunkTokens + 2
        val remaining = streamTokens - startToken
        if (remaining >= minTokens) return null
        return "The token stream $streamName has only " + String.format(Locale.US, "%,d", remaining.coerceAtLeast(0)) +
            " tokens left from token " + String.format(Locale.US, "%,d", startToken) +
            "; the $budgetChunks-chunk budget needs at least " + String.format(Locale.US, "%,d", minTokens) +
            " tokens. Pick another token stream or checkpoint, or use a larger dataset."
    }

    /**
     * Hint under the Dashboard start-mode spinners. [loadName] is the checkpoint Continue will
     * load and [processedTokens] its processed-token count (null when its summary has none).
     * Since v1.17.0 a continued run trains the next part of the token stream from that count, so
     * the hint names the start token and says that a stream too short from there is refused
     * before training. Shared by the Dashboard and the host tests.
     */
    fun continueHint(loadName: String, processedTokens: Long?, chosen: Boolean): String {
        val which = if (chosen) "chosen checkpoint" else "latest valid checkpoint"
        val count = if (processedTokens == null) "trained token count unknown"
            else String.format(Locale.US, "%,d", processedTokens) + " tokens trained"
        val start = if (processedTokens == null) "from the checkpoint's processed-token count"
            else "from token " + String.format(Locale.US, "%,d", processedTokens)
        return "Fresh: reset the session to the same deterministic weights before training. " +
            "Continue ($which): load $loadName ($count) first, then train the selected budget on the next part " +
            "of the token stream, $start. A stream that cannot fill the budget from there is refused before training."
    }
}
