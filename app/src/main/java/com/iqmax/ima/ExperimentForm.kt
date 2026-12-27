package com.iqmax.ima

import android.content.Context

/**
 * Remembered Experiments-tab setup (v1.29.0), saved in the app settings (`ima_settings`, key
 * `exp_form_json`): the chosen experiment id, chunks per arm, tokens per chunk and the token-file
 * keys of file A and file B. `ExperimentsScreen` restores the setup in `build()` and saves it on
 * every change and before a run. A file key is the internal file path or the SAF URI string
 * (`ExperimentsScreen.tokenKey`). The file pickers use `restoreIndex` (RestoreIndex.kt): a stored
 * key that is still listed wins; a key that is no longer listed falls back to the previous
 * position clamped (the first file after a rebuild).
 *
 * Two fallback rules (v1.29.1): a stored value that is missing or invalid falls back to the
 * default (experiment 1, 4 chunks, 16 tokens per chunk, no stored files; a stored chunks value
 * over 256 clamps to 256); the live form and a run clamp chunks to 1..256 (a chunks value below
 * 1 becomes 1), so a typed 0 is shown and run as 1.
 *
 * Since v1.40.0 (migration step 3d) the clamp and the JSON text live in the Rust core
 * (`appcore/src/forms.rs`); the valid experiment ids there mirror `ExperimentDefs.DEFS` (the
 * test `ExperimentFormTest.storedIdsMatchTheCatalog` fails if they drift apart).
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

    /**
     * Live-form clamp (a typed value or a run): an unknown experiment or chunk size falls back to
     * the default, chunks stay 1..256 (below 1 becomes 1). Stored JSON uses [fromJson] instead.
     */
    fun clamped(f: Form): Form = fromJson(toJson(f))

    fun toJson(f: Form): String =
        CoreNative.experimentFormJson(arrayOf(f.expId.toString(), f.chunks.toString(), f.chunkTokens.toString(), f.fileA, f.fileB))

    /**
     * Parse [toJson] output; a missing or invalid field keeps its default (chunks below 1 → 4,
     * above 256 → 256, unknown experiment → 1, a chunk size that is not offered → 16).
     */
    fun fromJson(json: String?): Form {
        val a = CoreNative.experimentFormFromJson(json ?: "")
        if (a.size < 5) return Form()
        val d = Form()
        return Form(
            expId = a[0].toIntOrNull() ?: d.expId,
            chunks = a[1].toIntOrNull() ?: d.chunks,
            chunkTokens = a[2].toIntOrNull() ?: d.chunkTokens,
            fileA = a[3],
            fileB = a[4]
        )
    }

    fun load(ctx: Context): Form = fromJson(PrefsJson.load(ctx, KEY))
    fun save(ctx: Context, f: Form) { PrefsJson.save(ctx, KEY, toJson(f)) }
}
