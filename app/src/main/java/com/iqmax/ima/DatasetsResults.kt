package com.iqmax.ima

import android.content.Context

/**
 * Remembered Datasets-tab search results (v1.32.0), saved in the app settings (`ima_settings`,
 * key `datasets_results_json`): the query of the last search that returned rows, when it ran
 * (epoch milliseconds) and up to 20 rows (id, downloads, likes). `DatasetsScreen` renders them
 * in `build()` so the last results stay visible after a tab switch, a relaunch or offline; a
 * new search that returns rows replaces them, a search with no rows (no hits or offline) leaves
 * them in place and shows its message instead.
 *
 * Limits: the query and each id are trimmed (query to 200 characters, id to 200); empty and
 * repeated ids are dropped (the first place is kept); downloads and likes are clamped to
 * `0..MAX_COUNT`; at most 20 rows are kept. Missing or invalid stored fields fall back to the
 * defaults (empty query, time 0, no rows) and a non-object row is skipped.
 *
 * Since v1.39.0 (Rust migration step 3c) the clamp rules, the saved-row mapping and the
 * stored JSON text live in the Rust core (`appcore/src/prefs.rs`, through `CoreNative`); since
 * v1.39.1 `results_from_search` reads a raw search body through the same parser as the
 * display rows (`hfmeta::search_rows`). This object keeps the data classes and the prefs glue.
 * The constants below match `prefs.rs` (pinned by `CoreSavedTest` and `DatasetsResultsTest`).
 */
object DatasetsResults {
    const val KEY = "datasets_results_json"
    const val MAX_QUERY_LEN = 200
    const val MAX_ID_LEN = 200
    const val MAX_ROWS = 20
    const val MAX_COUNT = 1_000_000_000

    data class Row(val id: String, val downloads: Int, val likes: Int)
    data class Results(val query: String = "", val savedAt: Long = 0L, val rows: List<Row> = emptyList())

    /** Reads the flat core answer (query, savedAt, row count, then id, downloads, likes per row). */
    private fun resultsOf(fields: List<String>): Results {
        if (fields.size < 3) return Results()
        val savedAt = fields[1].toLongOrNull() ?: 0L
        val n = fields[2].toIntOrNull() ?: 0
        val rows = ArrayList<Row>()
        var i = 3
        while (i + 2 < fields.size && rows.size < n) {
            rows.add(Row(fields[i], fields[i + 1].toIntOrNull() ?: 0, fields[i + 2].toIntOrNull() ?: 0))
            i += 3
        }
        return Results(fields[0], savedAt, rows)
    }

    /** Live clamp through the Rust core: every field is trimmed and bounded; rows are de-duplicated by id in order. */
    fun clamped(r: Results): Results = fromJson(toJson(r))

    /** Rows of a raw search API body (`Datasets.search` output) through the same parser as the display rows (`hfmeta::search_rows`), clamped by the Rust core. */
    fun fromSearch(query: String, body: String, savedAt: Long): Results = resultsOf(CoreNative.resultsFromSearch(query, body, savedAt))

    fun toJson(r: Results): String =
        CoreNative.resultsJson(r.query, r.savedAt, r.rows.flatMap { listOf(it.id, it.downloads.toString(), it.likes.toString()) }.toTypedArray())

    /** Parse [toJson] output; missing or invalid fields keep their defaults. */
    fun fromJson(json: String?): Results = resultsOf(CoreNative.resultsFromJson(json ?: ""))

    fun load(ctx: Context): Results = fromJson(PrefsJson.load(ctx, KEY))
    fun save(ctx: Context, r: Results) { PrefsJson.save(ctx, KEY, toJson(r)) }
}
