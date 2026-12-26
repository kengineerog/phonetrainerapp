package com.iqmax.ima

import android.content.Context
import org.json.JSONObject

/**
 * Remembered Experiments-tab setup (v1.29.0), saved in the app settings (`ima_settings`, key
 * `exp_form_json`): the chosen experiment id, chunks per arm, tokens per chunk and the token-file
 * keys of file A and file B. `ExperimentsScreen` restores the setup in `build()` and saves it on
 * every change and before a run. A file key is the internal file path or the SAF URI string
 * (`ExperimentsScreen.tokenKey`); a key that no longer exists falls back to the first file.
 * Missing or invalid fields fall back to the defaults: experiment 1, 4 chunks, 16 tokens per
 * chunk, no stored files.
 */
object ExperimentForm {
    const val KEY = "exp_form_json"
    const val MAX_KEY_LEN = 1024
    data class Form(
        val expId: Int = ExperimentDefs.DEFAULT_EXP_ID,
        val chunks: Int = ExperimentDefs.DEFAULT_CHUNKS,
        val chunkTokens: Int = ExperimentDefs.DEFAULT_CHUNK_TOKENS,
        val fileA: String = "",
        val fileB: String = ""
    )

    /** Field clamps: an unknown experiment or chunk size falls back to the default, chunks stay 1..256. */
    fun clamped(f: Form): Form = f.copy(
        expId = if (ExperimentDefs.def(f.expId) != null) f.expId else ExperimentDefs.DEFAULT_EXP_ID,
        chunks = f.chunks.coerceIn(1, ExperimentDefs.MAX_CHUNKS),
        chunkTokens = if (f.chunkTokens in ExperimentDefs.CHUNK_TOKENS) f.chunkTokens else ExperimentDefs.DEFAULT_CHUNK_TOKENS,
        fileA = f.fileA.trim().take(MAX_KEY_LEN),
        fileB = f.fileB.trim().take(MAX_KEY_LEN)
    )

    fun toJson(f: Form): String {
        val c = clamped(f)
        return JSONObject()
            .put("expId", c.expId)
            .put("chunks", c.chunks)
            .put("chunkTokens", c.chunkTokens)
            .put("fileA", c.fileA)
            .put("fileB", c.fileB)
            .toString()
    }

    /** Parse [toJson] output; a missing, invalid or out-of-range field keeps its default. */
    fun fromJson(json: String?): Form {
        val d = Form()
        if (json.isNullOrEmpty()) return d
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return d
        // A stored id or chunk count outside the valid values falls back to the default.
        val expId = if (o.has("expId")) o.optInt("expId", d.expId).let { if (ExperimentDefs.def(it) != null) it else d.expId } else d.expId
        val chunks = if (o.has("chunks")) o.optInt("chunks", d.chunks).let { if (it < 1) d.chunks else it.coerceAtMost(ExperimentDefs.MAX_CHUNKS) } else d.chunks
        val chunkTokens = if (o.has("chunkTokens")) o.optInt("chunkTokens", d.chunkTokens).let { if (it in ExperimentDefs.CHUNK_TOKENS) it else d.chunkTokens } else d.chunkTokens
        return Form(
            expId = expId,
            chunks = chunks,
            chunkTokens = chunkTokens,
            fileA = fileKey(o, "fileA"),
            fileB = fileKey(o, "fileB")
        )
    }

    /** A stored file key: only a JSON string counts (a null or number gives ""), trimmed and bounded. */
    private fun fileKey(o: JSONObject, key: String): String {
        val v = o.opt(key)
        return if (v is String) v.trim().take(MAX_KEY_LEN) else ""
    }

    fun load(ctx: Context): Form = fromJson(Storage.prefs(ctx).getString(KEY, ""))
    fun save(ctx: Context, f: Form) {
        Storage.prefs(ctx).edit().putString(KEY, toJson(f)).apply()
    }
}
