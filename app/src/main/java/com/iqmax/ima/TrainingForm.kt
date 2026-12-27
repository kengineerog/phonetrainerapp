package com.iqmax.ima

import android.content.Context

/**
 * Training-tab Configuration form values (v1.28.0, domain values since v1.28.1), saved in the
 * app settings (`ima_settings`, key `train_form_json`): optimizer engine name, chunk tokens, max
 * chunks, fixed cycles, checkpoint every N chunks and the eight feature switches. Every field
 * holds the value the engine/spinner uses (for example `chunkTokens = 16`, `fixedCycles = 2`,
 * `ckptEvery = 2`), never a spinner index. `TrainingScreen.build()` restores the form and every
 * change is saved at once, so the form survives a tab switch, an activity recreation and a new
 * app process. The learning-rate spinner is not part of the form: it shows the rate of the live
 * native session (`Engine.liveFlipScale`). Missing or invalid fields fall back to the old
 * defaults: IMA-Diode, 16 chunk tokens, 4 max chunks, 2 fixed cycles, checkpoint every 2 chunks,
 * all switches on.
 *
 * Two JSON shapes exist on purpose: [toJson] is the saved form (raw switch states, keys
 * `recurrent`, `adaptive`, `engram`, `ngram`, `assoc`, `mtp`, `acl`, `binaryKv`; it also reads
 * the v1.28.0 keys `recurrentEnabled` ... as a fallback), and [configJson] is the engine config of
 * a run or `Apply config` (engine keys, `flipScale`, `maxCycles`, and the engine's gating rules
 * `engramNgramEnabled = engram && ngram`, `engramAssocEnabled = engram && ngram && assoc`).
 *
 * Since v1.40.0 (migration step 3d) both JSON shapes, the clamps and the org.json field rules
 * live in the Rust core (`appcore/src/forms.rs`); this object keeps the choices, the spinner
 * helpers and the prefs glue. A non-finite `flipScale` is written as 1.0 by the core (the old
 * org.json call threw).
 */
object TrainingForm {
    const val KEY = "train_form_json"
    const val DEFAULT_MAX_CHUNKS = 4
    const val MAX_CHUNKS_LIMIT = 1_000_000
    /** Engine optimizer names, in spinner order. */
    val OPTIMIZERS = listOf("diode", "pbf", "sgdat")
    val OPTIMIZER_LABELS = listOf("IMA-Diode", "IMA-PBF", "IMA-SGDAT")
    /** Chunk tokens (context per chunk) choices, in spinner order. */
    val CHUNK_TOKENS = listOf(8, 16, 24, 32, 48, 64)
    /** Fixed cycles choices (when adaptive depth is off), in spinner order. */
    val CYCLES = listOf(1, 2, 3, 4)
    /** Checkpoint every N chunks choices (0 = only at end), in spinner order. */
    val CKPT_EVERY = listOf(1, 2, 4, 8, 0)
    const val DEFAULT_OPTIMIZER = "diode"
    const val DEFAULT_CHUNK_TOKENS = 16
    const val DEFAULT_CYCLES = 2
    const val DEFAULT_CKPT_EVERY = 2

    data class Form(
        val optimizer: String = DEFAULT_OPTIMIZER,
        val chunkTokens: Int = DEFAULT_CHUNK_TOKENS,
        val maxChunks: Int = DEFAULT_MAX_CHUNKS,
        val fixedCycles: Int = DEFAULT_CYCLES,
        val ckptEvery: Int = DEFAULT_CKPT_EVERY,
        val recurrent: Boolean = true,
        val adaptive: Boolean = true,
        val engram: Boolean = true,
        val ngram: Boolean = true,
        val assoc: Boolean = true,
        val mtp: Boolean = true,
        val acl: Boolean = true,
        val binKv: Boolean = true
    )

    /** Domain-value clamps: every field of a saved form is a value the UI and the engine accept. */
    fun clamped(f: Form): Form = fromJson(toJson(f))

    /** Spinner positions of the form values (0 for an unknown value; [clamped] prevents that). */
    fun optimizerIndex(name: String): Int = OPTIMIZERS.indexOf(name).coerceAtLeast(0)
    fun chunkTokensIndex(v: Int): Int = CHUNK_TOKENS.indexOf(v).coerceAtLeast(0)
    fun cyclesIndex(v: Int): Int = CYCLES.indexOf(v).coerceAtLeast(0)
    fun ckptEveryIndex(v: Int): Int = CKPT_EVERY.indexOf(v).coerceAtLeast(0)

    private fun flags(b: Boolean): String = if (b) "1" else "0"

    /** Flat core fields: optimizer, chunkTokens, maxChunks, fixedCycles, checkpointEvery, eight `1`/`0` flags. */
    private fun fields(f: Form): Array<String> = arrayOf(
        f.optimizer, f.chunkTokens.toString(), f.maxChunks.toString(), f.fixedCycles.toString(),
        f.ckptEvery.toString(), flags(f.recurrent), flags(f.adaptive), flags(f.engram), flags(f.ngram),
        flags(f.assoc), flags(f.mtp), flags(f.acl), flags(f.binKv)
    )

    /** Saved form JSON: domain values with the raw switch states (keys `recurrent`, `adaptive` ...). */
    fun toJson(f: Form): String = CoreNative.trainingFormJson(fields(f))

    /** Engine config JSON for `Apply config` and `Start training`: one owner of the engine keys. */
    fun configJson(f: Form, flipScale: Double): String = CoreNative.trainingConfigJson(fields(f), flipScale)

    /** Parse [toJson] output; a missing, invalid or out-of-range field keeps its default. */
    fun fromJson(json: String?): Form {
        val a = CoreNative.trainingFormFromJson(json ?: "")
        if (a.size < 13) return Form()
        val d = Form()
        return Form(
            optimizer = if (a[0] in OPTIMIZERS) a[0] else d.optimizer,
            chunkTokens = a[1].toIntOrNull() ?: d.chunkTokens,
            maxChunks = a[2].toIntOrNull() ?: d.maxChunks,
            fixedCycles = a[3].toIntOrNull() ?: d.fixedCycles,
            ckptEvery = a[4].toIntOrNull() ?: d.ckptEvery,
            recurrent = a[5] == "1",
            adaptive = a[6] == "1",
            engram = a[7] == "1",
            ngram = a[8] == "1",
            assoc = a[9] == "1",
            mtp = a[10] == "1",
            acl = a[11] == "1",
            binKv = a[12] == "1"
        )
    }

    fun load(ctx: Context): Form = fromJson(PrefsJson.load(ctx, KEY))
    fun save(ctx: Context, f: Form) { PrefsJson.save(ctx, KEY, toJson(f)) }
}
