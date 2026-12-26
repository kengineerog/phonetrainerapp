package com.iqmax.ima

import android.content.Context
import org.json.JSONObject

/**
 * Shared helpers of the saved screen forms (v1.30.1): [TrainingForm], [TrainingExtras],
 * [ExperimentForm] and [VocabularyForm] all store one JSON object under a prefs key
 * (`Storage.prefs(ctx)`) and parse string fields the same way. [str] is pure Kotlin (no Android
 * call) so the form tests cover it through the forms.
 */
internal object PrefsJson {
    /** Stored JSON text for prefs [key], or "" when unset. */
    fun load(ctx: Context, key: String): String = Storage.prefs(ctx).getString(key, "") ?: ""

    /** Saves [json] text asynchronously under prefs [key]. */
    fun save(ctx: Context, key: String, json: String) {
        Storage.prefs(ctx).edit().putString(key, json).apply()
    }

    /** A JSON string value of [o], trimmed and cut to [maxLen]; "" for a missing or non-string value. */
    fun str(o: JSONObject, key: String, maxLen: Int): String {
        val v = o.opt(key)
        return if (v is String) v.trim().take(maxLen) else ""
    }
}
