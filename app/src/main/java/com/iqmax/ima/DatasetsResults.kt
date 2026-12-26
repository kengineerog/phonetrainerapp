package com.iqmax.ima

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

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
 */
object DatasetsResults {
    const val KEY = "datasets_results_json"
    const val MAX_QUERY_LEN = 200
    const val MAX_ID_LEN = 200
    const val MAX_ROWS = 20
    const val MAX_COUNT = 1_000_000_000

    data class Row(val id: String = "", val downloads: Int = 0, val likes: Int = 0)
    data class Results(val query: String = "", val savedAt: Long = 0L, val rows: List<Row> = emptyList())

    /** Live clamp: every field is trimmed and bounded; rows are de-duplicated by id in order. */
    fun clamped(r: Results): Results = r.copy(
        query = r.query.trim().take(MAX_QUERY_LEN),
        savedAt = r.savedAt.coerceAtLeast(0L),
        rows = r.rows.map {
            Row(it.id.trim().take(MAX_ID_LEN), it.downloads.coerceIn(0, MAX_COUNT), it.likes.coerceIn(0, MAX_COUNT))
        }.filter { it.id.isNotEmpty() }.distinctBy { it.id }.take(MAX_ROWS)
    )

    /** Rows of a search API array (`Datasets.search` output), mapped with the same clamps. */
    fun fromSearch(query: String, arr: JSONArray, savedAt: Long): Results {
        val list = ArrayList<Row>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            list.add(Row(o.optString("id", ""), intOf(o, "downloads"), intOf(o, "likes")))
        }
        return clamped(Results(query = query, savedAt = savedAt, rows = list))
    }

    fun toJson(r: Results): String {
        val c = clamped(r)
        val a = JSONArray()
        for (row in c.rows) a.put(JSONObject().put("id", row.id).put("downloads", row.downloads).put("likes", row.likes))
        return JSONObject().put("query", c.query).put("savedAt", c.savedAt).put("rows", a).toString()
    }

    /** Parse [toJson] output; missing or invalid fields keep their defaults. */
    fun fromJson(json: String?): Results {
        val d = Results()
        if (json.isNullOrEmpty()) return d
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return d
        val list = ArrayList<Row>()
        val arr = o.optJSONArray("rows")
        if (arr != null) for (i in 0 until arr.length()) {
            val ro = arr.optJSONObject(i) ?: continue
            val id = ro.opt("id")
            if (id !is String) continue
            list.add(Row(id, intOf(ro, "downloads"), intOf(ro, "likes")))
        }
        val savedAt = when (val v = o.opt("savedAt")) { is Long -> v; is Int -> v.toLong(); else -> 0L }
        return clamped(Results(
            query = PrefsJson.str(o, "query", MAX_QUERY_LEN),
            savedAt = savedAt,
            rows = list
        ))
    }

    /**
     * An int field clamped to `0..MAX_COUNT`; a missing or non-number value falls back to 0.
     * Any JSON number (Integer, Long, Double, BigDecimal) goes through Double first, so a count
     * above 1,000,000,000 clamps to MAX_COUNT instead of wrapping negative (v1.32.0).
     */
    private fun intOf(o: JSONObject, key: String): Int {
        val n = when (val v = o.opt(key)) {
            is Int -> v
            is Number -> {
                val d = v.toDouble()
                if (d.isFinite()) d.coerceIn(0.0, MAX_COUNT.toDouble()).toInt() else 0
            }
            else -> 0
        }
        return n.coerceIn(0, MAX_COUNT)
    }

    fun load(ctx: Context): Results = fromJson(PrefsJson.load(ctx, KEY))
    fun save(ctx: Context, r: Results) { PrefsJson.save(ctx, KEY, toJson(r)) }
}
