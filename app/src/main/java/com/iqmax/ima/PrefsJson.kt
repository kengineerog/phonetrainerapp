package com.iqmax.ima

import android.content.Context

/**
 * Prefs glue of the saved screen screens (v1.30.1): [TrainingForm], [TrainingExtras],
 * [ExperimentForm], [VocabularyForm], [DatasetsForm] and [DatasetsResults] each store one JSON
 * object under a prefs key (`Storage.prefs(ctx)`). Since v1.40.0 (migration step 3d) the form
 * JSON text is read and written by the Rust core (`appcore/src/forms.rs`); the old string-field
 * helper `str` is gone with it.
 */
internal object PrefsJson {
    /** Stored JSON text for prefs [key], or "" when unset. */
    fun load(ctx: Context, key: String): String = Storage.prefs(ctx).getString(key, "") ?: ""

    /** Saves [json] text asynchronously under prefs [key]. */
    fun save(ctx: Context, key: String, json: String) {
        Storage.prefs(ctx).edit().putString(key, json).apply()
    }
}
