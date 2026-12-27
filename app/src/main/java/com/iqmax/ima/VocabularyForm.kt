package com.iqmax.ima

import android.content.Context

/**
 * Remembered Vocabulary-tab inputs (v1.30.0), saved in the app settings (`ima_settings`, key
 * `vocab_form_json`): the chosen raw text source key and the sample-budget spinner position.
 * `VocabularyScreen` restores them in `build()` and saves them on every change. A stored source
 * key that is still listed wins; a key that is no longer listed falls back to the previous
 * position clamped (`restoreIndex`, the first source after a rebuild). Missing or invalid fields
 * fall back to the defaults: no stored source, 32 MB (index 1).
 *
 * Since v1.40.0 (migration step 3d) the clamp and the JSON text live in the Rust core
 * (`appcore/src/forms.rs`); [clamped] is the stored-form round trip.
 */
object VocabularyForm {
    const val KEY = "vocab_form_json"
    const val MAX_KEY_LEN = 1024
    /** Sample-budget choices in MB, in spinner order. */
    val SAMPLE_MB = listOf(8, 32, 64, 128)
    const val DEFAULT_SAMPLE_INDEX = 1

    data class Form(val sourceKey: String = "", val sampleIndex: Int = DEFAULT_SAMPLE_INDEX)

    /** Live clamp: the sample index stays a valid spinner position; the key is trimmed and bounded. */
    fun clamped(f: Form): Form = fromJson(toJson(f))

    fun toJson(f: Form): String = CoreNative.vocabularyFormJson(arrayOf(f.sourceKey, f.sampleIndex.toString()))

    /** Parse [toJson] output; a missing or invalid field keeps its default (an index out of range -> 1 = 32 MB). */
    fun fromJson(json: String?): Form {
        val a = CoreNative.vocabularyFormFromJson(json ?: "")
        if (a.size < 2) return Form()
        val d = Form()
        return Form(sourceKey = a[0], sampleIndex = a[1].toIntOrNull() ?: d.sampleIndex)
    }

    fun load(ctx: Context): Form = fromJson(PrefsJson.load(ctx, KEY))
    fun save(ctx: Context, f: Form) { PrefsJson.save(ctx, KEY, toJson(f)) }
}
