package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/**
 * Pure text helpers of the automatic prototype, shared by the pipeline ([AutoPrototype]), the
 * Dashboard and the result text ([PrototypeCard], [PrototypeHistoryText], [PrototypeReport]): the uniform reference NLL, the `unseen:`
 * summary, the number formatters, the continued-run offset rules and the Continue hint. They take
 * JSON values or plain fields and return strings; no files, no state, no Android calls, so host
 * JVM tests can call them.
 *
 * Since v1.49.12 (Rust core migration step 4j) the engine learning-rate rule and its texts, the
 * budget table rules and labels, the Custom budget rules, the stable budget settings keys and
 * the ETA text run in the Rust core (`appcore/src/protoformat.rs`; `CoreNative.proto*`), and
 * the arm mask note runs in `protoeval.rs` (`CoreNative.evalArmMaskNote`); this object keeps
 * the UI tables (locked to the core rules by `CoreProtoTest`) and the delegates. `f3` and `pct`
 * stay Kotlin (`String.format(Locale.US, ...)`; the tie rounding belongs to the platform
 * Formatter) and `floats` stays Kotlin (a `JSONArray` accessor of a chart series).
 *
 * Since v1.49.13 (step 4k) the stream-choice rules and refusal texts (from `offsetError` to
 * `continueHint`) run in the Rust core (`appcore/src/protostream.rs`; `CoreNative.proto*`).
 * Since v1.49.24 this object also holds the held-out probe rules and texts ([probeLine],
 * [probeHistoryNote], [probeGain], [probeWindowStart], [probeReuseWindow]).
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
     * Since v1.49.10 the rule runs in the Rust core (`CoreNative.evalNormalizeMask`).
     */
    fun normalizeMask(mask: Int): Int = CoreNative.evalNormalizeMask(mask)

    /**
     * Learning-rate multiplier rule, the same one `Model::setConfig` uses: non-finite or <= 0 is
     * 1.0 (the original bases), everything else is clamped to 0.0625..16. Since v1.49.12 the
     * rule runs in the Rust core (`CoreNative.protoRateScale`; `appcore/src/protoformat.rs` owns
     * the limits `SCALE_MIN` and `SCALE_MAX`).
     */
    fun normalizeScale(scale: Double): Double = CoreNative.protoRateScale(scale)

    /**
     * Normalized loss mask of a result: 0 = the loss covers all 256,000 output ids (older results
     * have no `vocabLossMask`), otherwise the scored id count (since v1.22.0). One owner for the
     * mask rule in the report, history, comparison line and detail text. Since v1.49.10 the read
     * and the rule run in the Rust core (`CoreNative.evalLossMask`).
     */
    fun lossMask(r: JSONObject): Int = CoreNative.evalLossMask(r.toString())

    /**
     * Mask an automatic run uses for a vocabulary of [vocabSize] ids: the vocabulary size when it is
     * larger than [minVocab] (the smallest vocabulary that supports masked sampling) and smaller than
     * the full head, else 0. A vocabulary of exactly 256,000 ids is the full head already (the
     * engine's unmasked path), so it is not recorded as a mask (v1.23.0). Since v1.49.10 the rule
     * runs in the Rust core (`CoreNative.evalVocabMask`).
     */
    fun vocabMask(vocabSize: Int, minVocab: Int): Int = CoreNative.evalVocabMask(vocabSize, minVocab)

    /**
     * Normalized mask an evaluator result scored with: reads `vocabMaskHi` (0 = the full 256,000
     * ids or no result; other out-of-range values are normalized to 0, as the engine does).
     * Since v1.49.10 the read and the rule run in the Rust core (`CoreNative.evalMask`).
     */
    fun evalMask(e: JSONObject): Int = CoreNative.evalMask(e.toString())

    /**
     * Id-count label for a uniform reference: `256,000` for mask 0, `11,262` for a masked run.
     * Since v1.49.10 the text is built in the Rust core (`CoreNative.evalVocabLabel`, Java `%,d`
     * grouping).
     */
    fun vocabLabel(mask: Int): String = CoreNative.evalVocabLabel(mask)

    /**
     * Id count parsed from a uniform-reference label such as "11,262" or "256,000"; 0 when the
     * label is empty, not a number or outside the valid mask range. Since v1.49.10 the rule runs
     * in the Rust core (`CoreNative.evalIdsFromLabel`: commas and spaces removed, Kotlin
     * `String.trim()` set, Unicode `Nd` digits, `Int` range, then the mask rule).
     */
    fun idsFromLabel(label: String): Int = CoreNative.evalIdsFromLabel(label)

    /**
     * One line for the held-out evaluation: NLL, bits/token, token count and the uniform reference
     * ln of the scored ids. Since v1.23.0 `evalUniformLabel` is the single stored source for the
     * reference ("11,262" -> ln 11,262 = 9.329; "256,000" -> ln 256,000 = 12.453) and the NLL is
     * derived from it, so label and value cannot disagree. Results saved before v1.23.0 carry
     * `evalUniformNll` (and a label since v1.22.0): the label wins when present, otherwise the
     * stored NLL is used, otherwise ln 256,000 as before v1.22.0. Since v1.24.0 the value and its
     * label always come from the same source: a stored NLL that is not ln 256,000 and has no valid
     * label is printed without an "(ln …)" suffix (no guessed id count). Shared by the `unseen`
     * check and the `unseen:` line of the card detail and report. Since v1.49.10 the reference
     * choice (label → ln ids, stored NLL fallbacks) runs in the Rust core
     * (`CoreNative.evalReference`; since v1.49.11 the value arrives as a JNI `double` and the
     * label as text); this function formats the numbers with `String.format(Locale.US, ...)`,
     * because the rounding of `%.3f` / `%.2f` at a tie belongs to the platform `Formatter`.
     */
    fun unseenSummary(r: JSONObject): String {
        val nll = r.optDouble("evalNll", -1.0)
        // Reference value and label from one source (see above); a missing reference falls back
        // to the full head.
        val (uniform, ln) = CoreNative.evalReference(r.toString()) ?: (UNIFORM_NLL to VOCAB_LABEL)
        val ref = String.format(Locale.US, "uniform reference %.3f", uniform) + (if (ln.isEmpty()) "" else " (ln $ln)")
        return String.format(Locale.US, "NLL %.3f (%.2f bits/token) on %,d tokens after the trained part · %s",
            nll, nll / Math.log(2.0), r.optInt("evalTokens", 0), ref)
    }

    /**
     * Validated held-out probe numbers of a result or history entry (v1.49.25): the window
     * start token, the scored token count and the two NLL values. [gain] is `before - after`:
     * how much training lowered the probe NLL on the same tokens (positive = lower; it can be
     * negative when the after score is higher).
     */
    internal class Probe(val start: Long, val tokens: Int, val before: Double, val after: Double) {
        val gain: Double get() = before - after
    }

    /** `probe: not measured: <why>` text when the run recorded `probeError`, else null (`no probe result` when it is empty). */
    private fun probeNotMeasured(r: JSONObject): String? =
        if (r.has("probeError")) r.optString("probeError").ifEmpty { "no probe result" } else null

    /**
     * The one probe validity rule (v1.49.25): a result or history entry has a valid probe when it
     * recorded no `probeError` ([probeNotMeasured]), both NLL values are >= 0, `probeStartToken`
     * >= 0 and `probeTokens` > 0; then [Probe] holds its numbers, else null (results saved before
     * v1.49.24, entries without the probe fields, corrupt values). Every probe text and number
     * reads the probe through this function, so the result line, the history row and the
     * comparison line agree on which records carry a probe.
     */
    internal fun probe(r: JSONObject): Probe? {
        if (probeNotMeasured(r) != null) return null
        val before = r.optDouble("probeBeforeNll", -1.0)
        val after = r.optDouble("probeAfterNll", -1.0)
        if (!(before >= 0.0) || !(after >= 0.0)) return null
        val start = r.optLong("probeStartToken", -1L)
        val tokens = r.optInt("probeTokens", 0)
        if (start < 0 || tokens <= 0) return null
        return Probe(start, tokens, before, after)
    }

    /**
     * v1.49.24: the probe line of an automatic run — the same stream tokens (the window right
     * after the planned trained part) scored on the starting weights before training and on the
     * trained session after the run: `probe: same 128 tokens at token 512: NLL 16.204 before
     * training → 9.015 after (7.189 lower)`. `lower`, `higher` or `no change` compare the after
     * score with the before score (a difference below 0.0005 is `no change`).
     * `probe: not measured: <why>` when the run recorded `probeError`; "" when the record is not
     * a valid probe ([probe]). Pure JSON-to-text; the caller adds the `\n`.
     */
    internal fun probeLine(r: JSONObject): String {
        probeNotMeasured(r)?.let { return "probe: not measured: $it" }
        val p = probe(r) ?: return ""
        val d = p.gain
        val change = when {
            Math.abs(d) < 0.0005 -> "no change"
            d > 0 -> String.format(Locale.US, "%.3f lower", d)
            else -> String.format(Locale.US, "%.3f higher", -d)
        }
        return "probe: same " + String.format(Locale.US, "%,d", p.tokens) + " tokens at token " +
            String.format(Locale.US, "%,d", p.start) + ": NLL " + f3(p.before) + " before training → " + f3(p.after) +
            " after (" + change + ")"
    }

    /**
     * History-row suffix of one saved run (v1.49.25): " · probe 10.039→9.015" — the same probe
     * tokens before → after training; "" when the record is not a valid probe ([probe]).
     */
    internal fun probeHistoryNote(r: JSONObject): String {
        val p = probe(r) ?: return ""
        return " · probe " + f3(p.before) + "→" + f3(p.after)
    }

    /**
     * Probe gain of a result or history entry (v1.49.25) for the comparison line: `before − after`
     * (how much training lowered the probe NLL on the same tokens), or null when the record is
     * not a valid probe ([probe]).
     */
    internal fun probeGain(r: JSONObject): Double? = probe(r)?.gain

    /**
     * Start token of the held-out probe window (v1.49.24; named rule since v1.49.25): the token
     * index of the planned trained end, `streamOffset + chunks × chunkTokens`. The probe scores
     * the 128-token window from there on the starting weights before training and on the trained
     * session at the end of the run.
     */
    internal fun probeWindowStart(streamOffset: Long, chunks: Int, chunkTokens: Int): Long =
        streamOffset + chunks.toLong() * chunkTokens

    /**
     * True when the unseen evaluation [ev] already scored the probe window (named rule since
     * v1.49.25): the evaluation succeeded, scored tokens and started at [probeStart]. Then its
     * result is the probe's after score and no second forward pass runs; otherwise the probe
     * window is scored once more. [ev] is an evaluation result with `ok`, `tokens` and
     * `startToken`.
     */
    internal fun probeReuseWindow(ev: JSONObject, probeStart: Long): Boolean =
        ev.optBoolean("ok", false) && ev.optInt("tokens", 0) > 0 && ev.optLong("startToken", -1L) == probeStart

    /**
     * Learning-rate multiplier label (engine flipScale) after the engine rule: 0.5 -> "0.5",
     * 0.25 -> "0.25", 2 -> "2"; out-of-range values show the rate the engine would use
     * (0.01 -> "0.0625", 100 -> "16"). Since v1.49.12 the text is built in the Rust core
     * (`CoreNative.protoRateLabel`): the shortest decimal text of the normalized scale without
     * trailing zeros, like `BigDecimal.valueOf(s).stripTrailingZeros().toPlainString()` in the
     * engine range 0.0625..16.
     */
    fun rateLabel(scale: Double): String = CoreNative.protoRateLabel(scale)

    /**
     * Learning-rate note shown after a result detail or a budget label (v1.27.1; one owner for
     * the text): "" for 1.0 (also for 0 and NaN, which the engine rule normalizes to 1.0), else
     * " · learning rate ×<rateLabel>" (for example " · learning rate ×0.5"). Since v1.49.12 in
     * the Rust core (`CoreNative.protoRateNote`).
     */
    fun rateNote(scale: Double): String = CoreNative.protoRateNote(scale)

    /**
     * Learning-rate choices offered by the Training tab and experiment 13 (v1.25.0): one list for
     * both surfaces. Engine range 0.0625..16; the engine clamps. Experiment 13 compares
     * [RATE_EXPERIMENT], a subset of this list.
     */
    val RATE_CHOICES: List<Double> = listOf(1.0, 0.5, 0.25, 0.125, 2.0, 4.0)

    /** Rates compared by experiment 13: a subset of [RATE_CHOICES]. */
    val RATE_EXPERIMENT: List<Double> = RATE_CHOICES.filter { it == 1.0 || it == 0.5 || it == 0.25 }

    /** Training-tab spinner label of one offered rate: "1.0× (default)", "0.5×", "0.125×", "2×". Since v1.49.12 in the Rust core (`CoreNative.protoRateChoiceLabel`). */
    fun rateChoiceLabel(scale: Double): String = CoreNative.protoRateChoiceLabel(scale)

    /** Experiment-arm label of one offered rate: "×1.0 (default)", "×0.5", "×0.25". Since v1.49.12 in the Rust core (`CoreNative.protoRateArmLabel`). */
    fun rateArmLabel(scale: Double): String = CoreNative.protoRateArmLabel(scale)

    /** Spinner labels of [RATE_CHOICES]. */
    val RATE_CHOICE_LABELS: List<String> = RATE_CHOICES.map { rateChoiceLabel(it) }

    /**
     * Spinner index in [RATE_CHOICES] for an engine-reported flipScale, so the Training tab shows
     * the rate the native session holds after a tab switch. Returns the choice closest to
     * [normalizeScale] of the value (a custom rate such as 0.3 or 3 maps to the nearest offer; a
     * tie keeps the earlier offer in [RATE_CHOICES] order). Since v1.49.12 the rule runs in the
     * Rust core (`CoreNative.protoRateChoiceIndex`; its choice table mirrors [RATE_CHOICES],
     * locked by `CoreProtoTest`).
     */
    fun rateChoiceIndex(scale: Double): Int = CoreNative.protoRateChoiceIndex(scale)

    /** One automatic-prototype budget (v1.28.0, the single owner): its name, chunk count (16 tokens per chunk) and learning-rate scale. */
    data class AutoBudget(val name: String, val chunks: Int, val rate: Double)

    /**
     * Automatic-prototype budgets: Quick 32 chunks (512 tokens, rate 1.0), Standard 128 chunks
     * (2,048 tokens, 0.5) and Long 512 chunks (8,192 tokens, 0.5). Quick keeps 1.0 because the
     * v1.23.0 fresh Quick probe at 0.5 had no next-token gain (9.081 -> 9.084), lower top-1 (2.3%
     * vs 3.7%) and a higher unseen NLL (9.183 vs 9.051); Standard and Long use 0.5 after
     * experiment 13 at 2,048 tokens per arm (0.5 next 8.8233 vs 9.0803 at 1.0, 0.257 below; the
     * Dashboard Standard run at 0.5x gave next 8.933 and unseen 9.016 vs 9.329). Long is the same
     * longer-budget setting and is not measured on a device yet. The Dashboard budget labels, the
     * run's `flipScale`, the rate rule and the report's budget name all read this table; since
     * v1.49.12 the rules and labels run in the Rust core (`appcore/src/protoformat.rs` mirrors
     * the names, chunk counts and rates; `CoreProtoTest` locks the copies).
     */
    val AUTO_BUDGETS: List<AutoBudget> = listOf(
        AutoBudget("Quick", 32, 1.0),
        AutoBudget("Standard", 128, 0.5),
        AutoBudget("Long", 512, 0.5)
    )

    /**
     * Spinner label of one budget: "Standard: 128 chunks × 16 tokens (2,048 tokens)" (v1.28.0; token
     * total with `Locale.US` grouping, so a comma-decimal locale cannot change it).
     */
    fun autoBudgetLabel(b: AutoBudget, chunkTokens: Int): String =
        CoreNative.protoBudgetLabel(b.name, b.chunks, chunkTokens)

    /** Budget entry of a run with [chunks] chunks, or null for another chunk count (for example older 16-chunk runs). */
    fun autoBudget(chunks: Int): AutoBudget? = AUTO_BUDGETS.firstOrNull { it.chunks == chunks }

    /** Budget name of a run with [chunks] chunks ("Quick", "Standard", "Long"), or "" when no budget has that chunk count. Since v1.49.12 in the Rust core (`CoreNative.protoBudgetName`). */
    fun autoBudgetName(chunks: Int): String = CoreNative.protoBudgetName(chunks)

    /**
     * Learning-rate scale of the automatic prototype for a run of [budgetChunks] chunks: the rate
     * of the largest budget whose chunk count is at most [budgetChunks], or the first budget's
     * rate below that (Quick 1.0 for 32..127 chunks, Standard/Long 0.5 from 128 chunks up).
     * Since v1.49.12 the rule runs in the Rust core (`CoreNative.protoBudgetScale`).
     */
    fun autoLearnScale(budgetChunks: Int): Double = CoreNative.protoBudgetScale(budgetChunks)

    /**
     * Custom budget limits of the Automatic prototype (v1.47.0): 1..4,096 chunks of 16 tokens
     * (16..65,536 tokens), the bounds of the chunk field on the Dashboard. 4,096 chunks take
     * about six hours at 3 tokens per second, a practical ceiling for one phone run.
     */
    const val CUSTOM_CHUNKS_MIN = 1
    const val CUSTOM_CHUNKS_MAX = 4096

    /** Chunk count shown in the Custom budget field when none was typed yet (1,024 chunks = 16,384 tokens). */
    const val CUSTOM_CHUNKS_DEFAULT = 1024

    /** Clamps a Custom budget chunk count to [CUSTOM_CHUNKS_MIN]..[CUSTOM_CHUNKS_MAX]. Since v1.49.12 in the Rust core (`CoreNative.protoClampCustomChunks`; the limits are mirrored there, locked by `CoreProtoTest`). */
    fun clampCustomChunks(chunks: Int): Int = CoreNative.protoClampCustomChunks(chunks)

    /**
     * Label of the Custom budget for [chunks] chunks with [chunkTokens] tokens per chunk (v1.47.0):
     * "Custom: 1024 chunks × 16 tokens (16,384 tokens)" (chunk counts are not grouped, only the
     * token total is) plus the rate note of [autoLearnScale]
     * (" · learning rate ×0.5" from 128 chunks up, no note at 1.0). The value is clamped with
     * [clampCustomChunks]. A custom chunk count has no preset name, so saved results, history and
     * the report show it as "N chunks". Since v1.49.12 the text is built in the Rust core
     * (`CoreNative.protoCustomLabel`).
     */
    fun autoCustomLabel(chunks: Int, chunkTokens: Int): String = CoreNative.protoCustomLabel(chunks, chunkTokens)

    /**
     * Stable settings keys of the Automatic budget spinner (v1.49.0), in [AUTO_BUDGETS] order
     * followed by Custom: "quick", "standard", "long", "custom". The Dashboard saves the key
     * next to the old spinner index, so inserting a preset cannot turn a saved Custom choice into
     * the new preset; the index key stays for older versions.
     */
    val AUTO_BUDGET_PREF_KEYS: List<String> = (0..AUTO_BUDGETS.size).map { budgetPrefKey(it) }

    /** Settings key of budget spinner [index] (0..AUTO_BUDGETS.size, clamped); an out-of-range index gives the last key (Custom). Since v1.49.12 in the Rust core (`CoreNative.protoBudgetPrefKey`; the key table lives in `protoformat.rs`). */
    fun budgetPrefKey(index: Int): String = CoreNative.protoBudgetPrefKey(index)

    /** Budget spinner index of a saved settings key; -1 when the key is null or unknown, so the caller falls back to the old index key (v1.49.1). Since v1.49.12 in the Rust core (`CoreNative.protoBudgetPrefIndex`). */
    fun budgetPrefIndex(key: String?): Int = CoreNative.protoBudgetPrefIndex(key)

    /**
     * Custom budget chunk count after editing ends (v1.49.0): the typed number clamped to
     * [CUSTOM_CHUNKS_MIN]..[CUSTOM_CHUNKS_MAX], with any Long value safe (a very long digit string
     * gives the limit, not an overflow); text that is empty or not a number gives [lastValid]
     * (clamped). The Dashboard writes the result into the field when the field loses focus or
     * the edit is confirmed, so out-of-range typed text does not stay visible. Since v1.49.12
     * the rule runs in the Rust core (`CoreNative.protoCustomChunksFromTyped`: Kotlin `trim()`
     * set, `toLongOrNull()` sign and Unicode-digit rules, `Long` range, then the clamp).
     */
    fun customChunksFromTyped(typed: String?, lastValid: Int): Int = CoreNative.protoCustomChunksFromTyped(typed, lastValid)

    /**
     * Label of the Dashboard "Train more" button for the current budget (v1.49.0):
     * "Train more (continue, 16 chunks)" or "Train more (continue, 1 chunk)"; the count is clamped
     * with [clampCustomChunks] and grouped with `Locale.US` (for example 4,096 chunks). Since
     * v1.49.12 in the Rust core (`CoreNative.protoTrainMoreLabel`).
     */
    fun trainMoreLabel(chunks: Int): String = CoreNative.protoTrainMoreLabel(chunks)

    /**
     * Mask note of one experiment arm result (v1.26.0; one owner, shared with the arm row):
     * "" when the arm has no `vocabMaskHi` (experiments 1-12, and failed arms saved before
     * v1.25.0), " · loss masked to 11,259 ids" when the mask is applied (through [vocabLabel]),
     * and " · NOT masked (all 256,000 ids: <maskError>)" when the stored mask is 0, because the
     * stream could not be read or its id range was not maskable, so the loss covers all
     * 256,000 ids. A mask-0 arm without `maskError` prints without the reason. Since v1.49.12
     * the read and the text run in the Rust core (`CoreNative.evalArmMaskNote`;
     * `appcore/src/protoeval.rs`).
     */
    fun armMaskNote(o: JSONObject): String = CoreNative.evalArmMaskNote(o.toString())

    /** Three-decimal number, or "–" for a missing negative value. */
    fun f3(v: Double): String = if (v < 0) "–" else String.format(Locale.US, "%.3f", v)

    /** Percent with one decimal. */
    fun pct(v: Double): String = String.format(Locale.US, "%.1f%%", v * 100.0)

    /** Time left as m:ss or h:mm:ss. Since v1.49.12 in the Rust core (`CoreNative.protoFmtEta`; `protoformat.rs`, integer arithmetic only). */
    fun fmtEta(sec: Long): String = CoreNative.protoFmtEta(sec)

    /** Values of a JSON number array as floats; empty for null or empty input. */
    fun floats(a: JSONArray?): List<Float> =
        if (a == null || a.length() == 0) emptyList() else List(a.length()) { a.optDouble(it, 0.0).toFloat() }

    /**
     * Error text when a continued run cannot start at the stream token index [processedTokens]
     * because the token stream ends there or earlier; null when the offset is usable or the
     * stream length is unknown (0). Called by [AutoPrototype] before training starts. Since
     * v1.49.13 the rule and text run in the Rust core (`CoreNative.protoOffsetError`;
     * `appcore/src/protostream.rs`); an empty core text gives null.
     */
    fun offsetError(checkpoint: String, processedTokens: Long, streamTokens: Long, streamName: String): String? =
        CoreNative.protoOffsetError(checkpoint, processedTokens, streamTokens, streamName).ifEmpty { null }

    /**
     * Smallest token count that can fill a budget of [chunks] chunks with [chunkTokens] tokens
     * each, for the short-stream check and the automatic stream choice (v1.47.1; one owner):
     * (chunks − 1) × chunkTokens + 2, for example 498 for 32 chunks of 16 and 2,162 for 136 chunks.
     * The native trainer consumes at most [chunkTokens] tokens per chunk (less when a chunk stops
     * at EOS). The product is computed in Long (v1.47.2), so any Int [chunks] value is safe; a
     * value of 1 or less gives 2. Since v1.49.13 the rule runs in the Rust core
     * (`CoreNative.protoMinStreamTokens`).
     */
    fun minStreamTokens(chunks: Int, chunkTokens: Int): Long = CoreNative.protoMinStreamTokens(chunks, chunkTokens)

    /**
     * Chooses the token stream for an automatic run from stream token counts listed newest first:
     * the first (newest) stream with at least [need] tokens ([minStreamTokens]); -1 when no
     * stream has enough, or for an empty list. Since v1.48.0 -1 means "no fit": the caller falls
     * back to a raw file (or reuses the newest stream for the short-stream refusal); before, the
     * newest stream was returned as that fallback. Since v1.49.13 the rule runs in the Rust core
     * (`CoreNative.protoPickStream`). Kept for tests; the fresh-run choice calls [pickReadableStream].
     */
    fun pickStream(tokens: List<Long>, need: Long): Int = CoreNative.protoPickStream(tokens.toLongArray(), need)

    /**
     * Chooses the token stream for a fresh automatic run when a stream may be unreadable
     * (v1.49.4): [tokens] and [readable] are parallel lists in candidate order (newest first);
     * returns the index of the first candidate that is readable and has at least [need] tokens
     * ([minStreamTokens]), or -1 when none qualifies or the lists differ in length. It extends
     * [pickStream]: a readable stream that is too short is skipped as before, and a stream that
     * cannot be opened for reading is skipped too, so the run can take an older readable stream,
     * a raw file, or the default dataset instead of stopping on the unreadable one. Since
     * v1.49.13 the rule runs in the Rust core (`CoreNative.protoPickReadableStream`).
     */
    fun pickReadableStream(tokens: List<Long>, readable: List<Boolean>, need: Long): Int =
        CoreNative.protoPickReadableStream(tokens.toLongArray(), readable.toBooleanArray(), need)

    /**
     * Index of the token stream a continued run must take when the checkpoint records a stream
     * (v1.49.5): [names] and [shas] are parallel candidate lists (newest first). A candidate with
     * the recorded [savedSha] wins ([isCheckpointStream]: the same bytes, also under another
     * name). When none has the recorded SHA-256, a candidate with the recorded [savedName] whose
     * SHA-256 is empty (it cannot be read) is the checkpoint's own stream, so the run stops with
     * the unreadable-stream error that names it; with only a recorded name the first candidate
     * with that name wins. -1 when no candidate is the recorded stream, or when the lists differ
     * in length. Since v1.49.13 the rule runs in the Rust core
     * (`CoreNative.protoSavedStreamIndex`).
     */
    fun savedStreamIndex(names: List<String>, shas: List<String>, savedSha: String, savedName: String): Int =
        CoreNative.protoSavedStreamIndex(names.toTypedArray(), shas.toTypedArray(), savedSha, savedName)

    /**
     * Indices of the token streams a fresh run skipped because they cannot be read (v1.49.5):
     * [tokens] and [readable] are parallel candidate lists (newest first); returns the indices
     * before [chosen] (all candidates when [chosen] is negative) of candidates that are not
     * readable and would have filled the budget ([need] tokens or more). A readable stream that
     * is too short was not skipped for being unreadable and is not listed. Since v1.49.13 the
     * rule runs in the Rust core (`CoreNative.protoSkippedUnreadable`).
     */
    fun skippedUnreadable(tokens: List<Long>, readable: List<Boolean>, need: Long, chosen: Int): List<Int> =
        CoreNative.protoSkippedUnreadable(tokens.toLongArray(), readable.toBooleanArray(), need, chosen).toList()

    /** Run-card data-line suffix for streams skipped because they cannot be read (v1.49.5): "" when none. Since v1.49.13 in the Rust core (`CoreNative.protoSkippedUnreadableNote`). */
    fun skippedUnreadableNote(names: List<String>): String = CoreNative.protoSkippedUnreadableNote(names.toTypedArray())

    /**
     * True when a stream candidate is the stream recorded by a checkpoint (v1.48.0): the same
     * SHA-256 when the checkpoint records one (the same bytes, also under another name), else the
     * same name when the checkpoint has no SHA-256; false when the checkpoint has neither. Since
     * v1.49.13 the rule runs in the Rust core (`CoreNative.protoIsCheckpointStream`).
     */
    fun isCheckpointStream(candSha: String, candName: String, savedSha: String, savedName: String): Boolean =
        CoreNative.protoIsCheckpointStream(candSha, candName, savedSha, savedName)

    /**
     * Error text when a token stream is too short for the budget from [startToken] on: null when
     * the budget fits, else the exact remaining and needed token counts. Called by [AutoPrototype]
     * before training starts. Since v1.49.13 the rule and text run in the Rust core
     * (`CoreNative.protoShortStreamError`); an empty core text gives null.
     */
    fun shortStreamError(streamName: String, startToken: Long, streamTokens: Long, budgetChunks: Int, chunkTokens: Int): String? =
        CoreNative.protoShortStreamError(streamName, startToken, streamTokens, budgetChunks, chunkTokens).ifEmpty { null }

    /**
     * Error text when a continued run would train on a token stream that is not the stream the
     * checkpoint trained on: the checkpoint's processed-token count is a position in its own
     * stream only, so a different stream is refused before the checkpoint is loaded. Null when
     * the SHA-256 values match (the same stream bytes, also under another name) or when either
     * side is unknown (empty SHA-256: an older, imported or manually saved checkpoint). Called by
     * [AutoPrototype] before training starts. Since v1.49.13 the rule and text run in the Rust
     * core (`CoreNative.protoStreamMismatchError`); an empty core text gives null.
     */
    fun streamMismatchError(checkpoint: String, savedStream: String, savedSha: String, streamName: String, streamSha: String): String? =
        CoreNative.protoStreamMismatchError(checkpoint, savedStream, savedSha, streamName, streamSha).ifEmpty { null }

    /**
     * Error text when the selected token stream cannot be read (v1.49.2): its identity is unknown
     * and training cannot read it either, so the run stops before a checkpoint is loaded. Names
     * the stream and the likely causes; a blank name gives "The selected token stream". Since
     * v1.49.13 the text is built in the Rust core (`CoreNative.protoUnreadableStreamError`).
     */
    fun unreadableStreamError(streamName: String): String = CoreNative.protoUnreadableStreamError(streamName)

    /**
     * Hint under the Dashboard start-mode spinners. [loadName] is the checkpoint Continue will
     * load and [processedTokens] its processed-token count (null when its summary has none).
     * Since v1.17.0 a continued run trains the next part of the token stream from that count, so
     * the hint names the start token and says that a stream too short from there is refused
     * before training. Since v1.19.1 it says that a different stream is also refused, but only
     * when [streamRecorded] is true (the checkpoint has a stream.json identity); a checkpoint
     * without one is accepted on any stream. Shared by the Dashboard and the host tests. Since
     * v1.49.13 the text is built in the Rust core (`CoreNative.protoContinueHint`).
     */
    fun continueHint(loadName: String, processedTokens: Long?, chosen: Boolean, streamRecorded: Boolean): String =
        CoreNative.protoContinueHint(loadName, processedTokens, chosen, streamRecorded)
}
