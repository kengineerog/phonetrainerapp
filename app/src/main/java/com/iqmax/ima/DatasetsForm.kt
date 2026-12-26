package com.iqmax.ima

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Remembered Datasets-tab inputs (v1.31.0), saved in the app settings (`ima_settings`, key
 * `datasets_form_json`): the search query, the inspected dataset id and the selected file paths
 * of that dataset. `DatasetsScreen` restores them in `build()` (it inspects the saved dataset
 * again and checks the saved files when its file list arrives) and saves them on every change:
 * a query edit, a fresh inspection (which clears the selection) and a checkbox or `Clear`
 * change. Missing or invalid fields fall back to the defaults: empty query, no dataset, no
 * files. Stored values over the limits clamp: query and dataset id are cut to 200 characters,
 * each path to 512, at most 200 paths are kept, and a repeated path keeps its first place.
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
    fun clamped(f: Form): Form = f.copy(
        query = f.query.trim().take(MAX_QUERY_LEN),
        datasetId = f.datasetId.trim().take(MAX_ID_LEN),
        selected = f.selected.map { it.trim().take(MAX_PATH_LEN) }.filter { it.isNotEmpty() }.distinct().take(MAX_SELECTED)
    )

    fun toJson(f: Form): String {
        val c = clamped(f)
        return JSONObject()
            .put("query", c.query)
            .put("datasetId", c.datasetId)
            .put("selected", JSONArray(c.selected))
            .toString()
    }

    /** Parse [toJson] output; a missing or invalid field keeps its default (a non-string path is dropped). */
    fun fromJson(json: String?): Form {
        val d = Form()
        if (json.isNullOrEmpty()) return d
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return d
        val list = ArrayList<String>()
        val arr = o.optJSONArray("selected")
        if (arr != null) for (i in 0 until arr.length()) {
            val v = arr.opt(i)
            if (v is String) list.add(v)
        }
        return clamped(Form(
            query = PrefsJson.str(o, "query", MAX_QUERY_LEN),
            datasetId = PrefsJson.str(o, "datasetId", MAX_ID_LEN),
            selected = list
        ))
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
