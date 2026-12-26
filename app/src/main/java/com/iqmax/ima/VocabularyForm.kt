package com.iqmax.ima

import android.content.Context
import org.json.JSONObject

/**
 * Remembered Vocabulary-tab inputs (v1.30.0), saved in the app settings (`ima_settings`, key
 * `vocab_form_json`): the chosen raw text source key and the sample-budget spinner position.
 * `VocabularyScreen` restores them in `build()` and saves them on every change. A stored source
 * key that is still listed wins; a key that is no longer listed falls back to the previous
 * position clamped (`restoreIndex`, the first source after a rebuild). Missing or invalid fields
 * fall back to the defaults: no stored source, 32 MB (index 1).
 */
object VocabularyForm {
    const val KEY = "vocab_form_json"
    const val MAX_KEY_LEN = 1024
    /** Sample-budget choices in MB, in spinner order. */
    val SAMPLE_MB = listOf(8, 32, 64, 128)
    const val DEFAULT_SAMPLE_INDEX = 1

    data class Form(val sourceKey: String = "", val sampleIndex: Int = DEFAULT_SAMPLE_INDEX)

    /** Live clamp: the sample index stays a valid spinner position; the key is trimmed and bounded. */
    fun clamped(f: Form): Form = f.copy(
        sourceKey = f.sourceKey.trim().take(MAX_KEY_LEN),
        sampleIndex = f.sampleIndex.coerceIn(0, SAMPLE_MB.size - 1)
    )

    fun toJson(f: Form): String {
        val c = clamped(f)
        return JSONObject().put("sourceKey", c.sourceKey).put("sampleIndex", c.sampleIndex).toString()
    }

    /** Parse [toJson] output; a missing or invalid field keeps its default (an index out of range -> 1 = 32 MB). */
    fun fromJson(json: String?): Form {
        val d = Form()
        if (json.isNullOrEmpty()) return d
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return d
        val sourceKey = o.opt("sourceKey").let { if (it is String) it.trim().take(MAX_KEY_LEN) else "" }
        val sampleIndex = if (o.has("sampleIndex")) o.optInt("sampleIndex", -1).let { if (it in SAMPLE_MB.indices) it else d.sampleIndex } else d.sampleIndex
        return Form(sourceKey = sourceKey, sampleIndex = sampleIndex)
    }

    fun load(ctx: Context): Form = fromJson(Storage.prefs(ctx).getString(KEY, ""))
    fun save(ctx: Context, f: Form) {
        Storage.prefs(ctx).edit().putString(KEY, toJson(f)).apply()
    }
}
