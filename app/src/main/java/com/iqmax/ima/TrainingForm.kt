package com.iqmax.ima

import android.content.Context
import org.json.JSONObject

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
    fun clamped(f: Form): Form = f.copy(
        optimizer = if (f.optimizer in OPTIMIZERS) f.optimizer else DEFAULT_OPTIMIZER,
        chunkTokens = if (f.chunkTokens in CHUNK_TOKENS) f.chunkTokens else DEFAULT_CHUNK_TOKENS,
        maxChunks = f.maxChunks.coerceIn(0, MAX_CHUNKS_LIMIT),
        fixedCycles = if (f.fixedCycles in CYCLES) f.fixedCycles else DEFAULT_CYCLES,
        ckptEvery = if (f.ckptEvery in CKPT_EVERY) f.ckptEvery else DEFAULT_CKPT_EVERY
    )

    /** Spinner positions of the form values (0 for an unknown value; [clamped] prevents that). */
    fun optimizerIndex(name: String): Int = OPTIMIZERS.indexOf(name).coerceAtLeast(0)
    fun chunkTokensIndex(v: Int): Int = CHUNK_TOKENS.indexOf(v).coerceAtLeast(0)
    fun cyclesIndex(v: Int): Int = CYCLES.indexOf(v).coerceAtLeast(0)
    fun ckptEveryIndex(v: Int): Int = CKPT_EVERY.indexOf(v).coerceAtLeast(0)

    /** Saved form JSON: domain values with the raw switch states (keys `recurrent`, `adaptive` ...). */
    fun toJson(f: Form): String {
        val c = clamped(f)
        return JSONObject()
            .put("optimizer", c.optimizer)
            .put("chunkTokens", c.chunkTokens)
            .put("maxChunks", c.maxChunks)
            .put("fixedCycles", c.fixedCycles)
            .put("checkpointEvery", c.ckptEvery)
            .put("recurrent", c.recurrent)
            .put("adaptive", c.adaptive)
            .put("engram", c.engram)
            .put("ngram", c.ngram)
            .put("assoc", c.assoc)
            .put("mtp", c.mtp)
            .put("acl", c.acl)
            .put("binaryKv", c.binKv)
            .toString()
    }

    /** Engine config JSON for `Apply config` and `Start training`: one owner of the engine keys. */
    fun configJson(f: Form, flipScale: Double): String {
        val c = clamped(f)
        return JSONObject()
            .put("optimizer", c.optimizer)
            .put("flipScale", flipScale)
            .put("recurrentEnabled", c.recurrent)
            .put("adaptiveDepth", c.adaptive)
            .put("fixedCycles", c.fixedCycles)
            .put("maxCycles", 4)
            .put("engramEnabled", c.engram)
            .put("engramNgramEnabled", c.engram && c.ngram)
            .put("engramAssocEnabled", c.engram && c.ngram && c.assoc)
            .put("mtpEnabled", c.mtp)
            .put("aclEnabled", c.acl)
            .put("binaryKvCache", c.binKv)
            .toString()
    }

    /** Parse [toJson] output; a missing, invalid or out-of-range field keeps its default. */
    fun fromJson(json: String?): Form {
        val d = Form()
        if (json.isNullOrEmpty()) return d
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return d
        val optimizer = o.optString("optimizer", "").let { if (it in OPTIMIZERS) it else d.optimizer }
        fun pick(key: String, list: List<Int>, def: Int): Int =
            if (!o.has(key)) def else o.optInt(key, Int.MIN_VALUE).let { if (it in list) it else def }
        // 0 = all available chips is a valid stored value; a negative count is corrupt and
        // falls back to the default (not to 0, which would start the longest run).
        val maxChunks = if (o.has("maxChunks")) o.optInt("maxChunks", d.maxChunks).let {
            if (it < 0) d.maxChunks else it.coerceAtMost(MAX_CHUNKS_LIMIT)
        } else d.maxChunks
        // Switch keys: v1.28.1 names first, v1.28.0 engine-like names as the fallback.
        fun sw(key: String, oldKey: String, def: Boolean): Boolean =
            if (o.has(key)) o.optBoolean(key, def) else o.optBoolean(oldKey, def)
        return Form(
            optimizer = optimizer,
            chunkTokens = pick("chunkTokens", CHUNK_TOKENS, d.chunkTokens),
            maxChunks = maxChunks,
            fixedCycles = pick("fixedCycles", CYCLES, d.fixedCycles),
            ckptEvery = pick("checkpointEvery", CKPT_EVERY, d.ckptEvery),
            recurrent = sw("recurrent", "recurrentEnabled", d.recurrent),
            adaptive = sw("adaptive", "adaptiveDepth", d.adaptive),
            engram = sw("engram", "engramEnabled", d.engram),
            ngram = sw("ngram", "engramNgramEnabled", d.ngram),
            assoc = sw("assoc", "engramAssocEnabled", d.assoc),
            mtp = sw("mtp", "mtpEnabled", d.mtp),
            acl = sw("acl", "aclEnabled", d.acl),
            binKv = sw("binaryKv", "binaryKvCache", d.binKv)
        )
    }

    fun load(ctx: Context): Form = fromJson(Storage.prefs(ctx).getString(KEY, ""))
    fun save(ctx: Context, f: Form) {
        Storage.prefs(ctx).edit().putString(KEY, toJson(f)).apply()
    }
}
