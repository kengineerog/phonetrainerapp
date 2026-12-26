package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Pure text helpers of the automatic prototype, shared by the pipeline ([AutoPrototype]), the
 * Dashboard and the result text ([PrototypeReport]): the uniform reference NLL, the `unseen:`
 * summary, the number formatters, the continued-run offset rules and the Continue hint. They take
 * JSON values or plain fields and return strings; no files, no state, no Android calls, so host
 * JVM tests can call them.
 */
object PrototypeFormat {
    /** Number of output ids of the model head. */
    const val VOCAB_SIZE = 256000

    /** Uniform-guess cross-entropy over the 256,000 output ids: ln(256,000). */
    val UNIFORM_NLL = Math.log(VOCAB_SIZE.toDouble())

    /** Label of the full output head: 256,000 ids. */
    const val VOCAB_LABEL = "256,000"

    /** Smallest id count the engine treats as a vocabulary mask (0 = off; 1 is normalized to off). */
    const val MASK_MIN = 2

    /**
     * Normalized mask count, the same rule the engine uses in `Model::setConfig`: a value in
     * `[MASK_MIN, VOCAB_SIZE]` is a mask, anything else (0, 1, negative, above the head) is 0 = off.
     */
    fun normalizeMask(mask: Int): Int = if (mask in MASK_MIN..VOCAB_SIZE) mask else 0

    /**
     * Normalized loss mask of a result: 0 = the loss covers all 256,000 output ids (older results
     * have no `vocabLossMask`), otherwise the scored id count (since v1.22.0). One owner for the
     * mask rule in the report, history, comparison line and detail text.
     */
    fun lossMask(r: JSONObject): Int = normalizeMask(r.optInt("vocabLossMask", 0))

    /**
     * Mask an automatic run uses for a vocabulary of [vocabSize] ids: the vocabulary size when it is
     * larger than [minVocab] (the smallest vocabulary that supports masked sampling) and inside the
     * output head, else 0 (the engine then scores the full 256,000 output ids).
     */
    fun vocabMask(vocabSize: Int, minVocab: Int): Int =
        if (vocabSize > minVocab) normalizeMask(vocabSize) else 0

    /**
     * Normalized mask an evaluator result scored with: reads `vocabMaskHi` (0 = the full 256,000
     * ids or no result; other out-of-range values are normalized to 0, as the engine does).
     */
    fun evalMask(e: JSONObject): Int =
        if (e.optBoolean("ok")) normalizeMask(e.optInt("vocabMaskHi", 0)) else 0

    /** Id-count label for a uniform reference: `256,000` for mask 0, `11,262` for a masked run. */
    fun vocabLabel(mask: Int): String =
        if (normalizeMask(mask) > 0) String.format(Locale.US, "%,d", mask) else VOCAB_LABEL

    /**
     * One line for the held-out evaluation: NLL, bits/token, token count and the uniform reference
     * ln(256,000) — or ln of the scored vocabulary when the run used the vocabulary-masked loss
     * (since v1.22.0: evalUniformNll + evalUniformLabel in the result; old results have no label
     * and print ln 256,000 as before). Shared by the `unseen` check and the `unseen:` line of the
     * card detail and report.
     */
    fun unseenSummary(r: JSONObject): String {
        val nll = r.optDouble("evalNll", -1.0)
        val label = r.optString("evalUniformLabel", "").ifEmpty { VOCAB_LABEL }
        return String.format(Locale.US, "NLL %.3f (%.2f bits/token) on %,d tokens after the trained part · uniform reference %.3f (ln %s)",
            nll, nll / Math.log(2.0), r.optInt("evalTokens", 0), r.optDouble("evalUniformNll", UNIFORM_NLL), label)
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
     * Error text when a continued run would train on a token stream that is not the stream the
     * checkpoint trained on: the checkpoint's processed-token count is a position in its own
     * stream only, so a different stream is refused before the checkpoint is loaded. Null when
     * the SHA-256 values match (the same stream bytes, also under another name) or when either
     * side is unknown (empty SHA-256: an older, imported or manually saved checkpoint). Called by
     * [AutoPrototype] before training starts.
     */
    fun streamMismatchError(checkpoint: String, savedStream: String, savedSha: String, streamName: String, streamSha: String): String? {
        if (savedSha.isEmpty() || streamSha.isEmpty() || savedSha == streamSha) return null
        return "The checkpoint $checkpoint was trained on the token stream $savedStream (fingerprint " +
            "${savedSha.take(12)}…); the selected token stream $streamName is a different stream " +
            "(fingerprint ${streamSha.take(12)}…). Its processed-token count belongs to the stream it " +
            "trained on. Pick another checkpoint or use fresh weights."
    }

    /**
     * Hint under the Dashboard start-mode spinners. [loadName] is the checkpoint Continue will
     * load and [processedTokens] its processed-token count (null when its summary has none).
     * Since v1.17.0 a continued run trains the next part of the token stream from that count, so
     * the hint names the start token and says that a stream too short from there is refused
     * before training. Since v1.19.1 it says that a different stream is also refused, but only
     * when [streamRecorded] is true (the checkpoint has a stream.json identity); a checkpoint
     * without one is accepted on any stream. Shared by the Dashboard and the host tests.
     */
    fun continueHint(loadName: String, processedTokens: Long?, chosen: Boolean, streamRecorded: Boolean): String {
        val which = if (chosen) "chosen checkpoint" else "latest valid checkpoint"
        val n = processedTokens?.let { String.format(Locale.US, "%,d", it) }
        val count = if (n == null) "trained token count unknown" else "$n tokens trained"
        val start = if (n == null) "from the checkpoint's processed-token count" else "from token $n"
        return "Fresh: reset the session to the same deterministic weights before training. " +
            "Continue ($which): load $loadName ($count) first, then train the selected budget on the next part " +
            "of the token stream, $start. A stream that cannot fill the budget from there" +
            (if (streamRecorded) ", or is not the stream the checkpoint trained on," else "") +
            " is refused before training."
    }
}
