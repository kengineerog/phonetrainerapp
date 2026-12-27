package com.iqmax.ima

import android.content.Context

/**
 * Remembered Datasets-tab inputs (v1.31.0), saved in the app settings (`ima_settings`, key
 * `datasets_form_json`): the search query, the inspected dataset id and the selected file paths
 * of that dataset. `DatasetsScreen` restores them in `build()` (it inspects the saved dataset
 * again and checks the saved files when its file list arrives) and saves them on every change:
 * a query edit, a fresh inspection (which clears the selection) and a checkbox or `Clear`
 * change. Missing or invalid fields fall back to the defaults: empty query, no dataset, no
 * files. Stored values over the limits clamp: query and dataset id are cut to 200 characters,
 * each path to 512, at most 200 paths are kept, and a repeated path keeps its first place.
 *
 * Since v1.40.0 (migration step 3d) the clamp and the JSON text live in the Rust core
 * (`appcore/src/forms.rs`); [clamped] is the stored-form round trip, so live and stored values
 * follow the same rules.
 */
object DatasetsForm {
    const val KEY = "datasets_form_json"
    const val MAX_QUERY_LEN = 200
    const val MAX_ID_LEN = 200
    const val MAX_PATH_LEN = 512
    const val MAX_SELECTED = 200

    data class Form(
        val query: String = "",
        val datasetId: String = "",
        val selected: List<String> = emptyList()
    )

    /** Live clamp: every field is trimmed and bounded; the selection is de-duplicated in order. */
    fun clamped(f: Form): Form = fromJson(toJson(f))

    fun toJson(f: Form): String =
        CoreNative.datasetsFormJson(arrayOf(f.query, f.datasetId, *f.selected.toTypedArray()))

    /** Parse [toJson] output; a missing or invalid field keeps its default (a non-string path is dropped). */
    fun fromJson(json: String?): Form {
        val a = CoreNative.datasetsFormFromJson(json ?: "")
        if (a.size < 2) return Form()
        return Form(query = a[0], datasetId = a[1], selected = a.subList(2, a.size).toList())
    }

    /**
     * The saved paths that are still listed (v1.31.1), in their saved order. [saved] goes through
     * the same clamp rules as a stored form (trim, drop empty, de-duplicate, bounds), then only
     * paths in [listed] stay. `DatasetsScreen` calls it with the 60 file rows it shows, so a
     * restore drops paths that are no longer listed.
     */
    fun keepListed(saved: List<String>, listed: Collection<String>): List<String> {
        val shown = listed.toHashSet()
        return clamped(Form(selected = saved)).selected.filter { it in shown }
    }

    fun load(ctx: Context): Form = fromJson(PrefsJson.load(ctx, KEY))
    fun save(ctx: Context, f: Form) { PrefsJson.save(ctx, KEY, toJson(f)) }
}
