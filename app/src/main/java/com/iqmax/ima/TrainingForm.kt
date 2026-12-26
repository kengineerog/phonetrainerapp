package com.iqmax.ima

import android.content.Context
import org.json.JSONObject

/**
 * Training-tab Configuration form values (v1.28.0), saved in the app settings (`ima_settings`,
 * key `train_form_json`): optimizer, chunk tokens, max chunks, fixed cycles, checkpoint every N
 * chunks and the eight feature switches. `TrainingScreen.build()` restores the form and every
 * change is saved at once, so the form survives a tab switch, an activity recreation and a new
 * app process. The learning-rate spinner is not part of the form: it shows the rate of the live
 * native session (`Engine.liveFlipScale`). Missing or invalid fields fall back to the old
 * defaults: IMA-Diode, 16 chunk tokens, 4 max chunks, 2 fixed cycles, checkpoint every 2 chunks,
 * all switches on.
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
    const val DEFAULT_OPTIMIZER = 0
    const val DEFAULT_CHUNK_TOKENS = 1
    const val DEFAULT_CYCLES = 1
    const val DEFAULT_CKPT_EVERY = 1

    data class Form(
        val optimizer: Int = DEFAULT_OPTIMIZER,
        val chunkTokens: Int = DEFAULT_CHUNK_TOKENS,
        val maxChunks: Int = DEFAULT_MAX_CHUNKS,
        val cycles: Int = DEFAULT_CYCLES,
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

    /** Index and bound clamps of one form (out-of-range widget indices cannot reach the JSON). */
    fun clamped(f: Form): Form = f.copy(
        optimizer = f.optimizer.coerceIn(0, OPTIMIZERS.size - 1),
        chunkTokens = f.chunkTokens.coerceIn(0, CHUNK_TOKENS.size - 1),
        maxChunks = f.maxChunks.coerceIn(0, MAX_CHUNKS_LIMIT),
        cycles = f.cycles.coerceIn(0, CYCLES.size - 1),
        ckptEvery = f.ckptEvery.coerceIn(0, CKPT_EVERY.size - 1)
    )

    /** JSON with the engine config keys where they exist (`optimizer`, `fixedCycles`, switches). */
    fun toJson(f: Form): String {
        val c = clamped(f)
        return JSONObject()
            .put("optimizer", OPTIMIZERS[c.optimizer])
            .put("chunkTokens", CHUNK_TOKENS[c.chunkTokens])
            .put("maxChunks", c.maxChunks)
            .put("fixedCycles", CYCLES[c.cycles])
            .put("checkpointEvery", CKPT_EVERY[c.ckptEvery])
            .put("recurrentEnabled", c.recurrent)
            .put("adaptiveDepth", c.adaptive)
            .put("engramEnabled", c.engram)
            .put("engramNgramEnabled", c.ngram)
            .put("engramAssocEnabled", c.assoc)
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
        fun pick(key: String, list: List<Int>, def: Int): Int =
            if (!o.has(key)) def else list.indexOf(o.optInt(key, Int.MIN_VALUE)).let { if (it >= 0) it else def }
        val optimizer = OPTIMIZERS.indexOf(o.optString("optimizer", "")).let { if (it >= 0) it else d.optimizer }
        val maxChunks = if (o.has("maxChunks")) o.optInt("maxChunks", d.maxChunks).coerceIn(0, MAX_CHUNKS_LIMIT) else d.maxChunks
        return Form(
            optimizer = optimizer,
            chunkTokens = pick("chunkTokens", CHUNK_TOKENS, d.chunkTokens),
            maxChunks = maxChunks,
            cycles = pick("fixedCycles", CYCLES, d.cycles),
            ckptEvery = pick("checkpointEvery", CKPT_EVERY, d.ckptEvery),
            recurrent = o.optBoolean("recurrentEnabled", d.recurrent),
            adaptive = o.optBoolean("adaptiveDepth", d.adaptive),
            engram = o.optBoolean("engramEnabled", d.engram),
            ngram = o.optBoolean("engramNgramEnabled", d.ngram),
            assoc = o.optBoolean("engramAssocEnabled", d.assoc),
            mtp = o.optBoolean("mtpEnabled", d.mtp),
            acl = o.optBoolean("aclEnabled", d.acl),
            binKv = o.optBoolean("binaryKvCache", d.binKv)
        )
    }

    fun load(ctx: Context): Form = fromJson(Storage.prefs(ctx).getString(KEY, ""))
    fun save(ctx: Context, f: Form) {
        Storage.prefs(ctx).edit().putString(KEY, toJson(f)).apply()
    }
}
