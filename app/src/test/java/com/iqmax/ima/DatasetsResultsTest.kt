package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class DatasetsResultsTest {
    @Test fun fromSearchMapsRowsAndClamps() {
        // v1.32.0: a search API array becomes the saved result rows (trim, drop bad ids, de-duplicate, bounds).
        val arr = JSONArray()
            .put(JSONObject().put("id", "  HuggingFaceFW/fineweb  ").put("downloads", 123).put("likes", 4))
            .put(JSONObject().put("id", "HuggingFaceFW/fineweb").put("downloads", 9).put("likes", 9))
            .put(JSONObject().put("id", "   ").put("downloads", 5))
            .put(JSONObject().put("downloads", 7))
            .put(JSONObject().put("id", 5).put("downloads", 9))
            .put(JSONObject().put("id", "a/b").put("downloads", -3).put("likes", 2_500_000_000L))
        val r = DatasetsResults.fromSearch(" fineweb ", arr, 1_700_000_000_000L)
        assertEquals("fineweb", r.query)
        assertEquals(1_700_000_000_000L, r.savedAt)
        assertEquals(
            listOf(DatasetsResults.Row("HuggingFaceFW/fineweb", 123, 4), DatasetsResults.Row("a/b", 0, DatasetsResults.MAX_COUNT)),
            r.rows
        )
        assertEquals(DatasetsResults.Results(query = "x", savedAt = 5L, rows = emptyList()), DatasetsResults.fromSearch("x", JSONArray(), 5L))
    }

    @Test fun rowsAreCappedAtTwentyAndRoundTrip() {
        val arr = JSONArray()
        for (i in 0 until 25) arr.put(JSONObject().put("id", "org/ds-$i").put("downloads", i).put("likes", 25 - i))
        val r = DatasetsResults.fromSearch("q", arr, 42L)
        assertEquals(20, r.rows.size)
        assertEquals("org/ds-0", r.rows.first().id)
        assertEquals("org/ds-19", r.rows.last().id)
        val long = DatasetsResults.fromSearch("q", JSONArray().put(JSONObject().put("id", "x".repeat(260))), 0L)
        assertEquals(200, long.rows[0].id.length)
        val back = DatasetsResults.fromJson(DatasetsResults.toJson(r))
        assertEquals(r, back)
        assertEquals(DatasetsResults.Results(), DatasetsResults.fromJson(null))
        assertEquals(DatasetsResults.Results(), DatasetsResults.fromJson(""))
    }

    @Test fun badStoredValuesFallBack() {
        assertEquals(DatasetsResults.Results(), DatasetsResults.fromJson("not json"))
        assertEquals(DatasetsResults.Results(), DatasetsResults.fromJson("[1, 2]"))
        val r = DatasetsResults.fromJson("""{"query": 5, "savedAt": "x", "rows": [{"id": 7}, {"id": "ok", "downloads": "many", "likes": 3}, 42]}""")
        assertEquals(DatasetsResults.Results(rows = listOf(DatasetsResults.Row("ok", 0, 3))), r)
        val bad = DatasetsResults.fromJson("""{"query": "q", "savedAt": -5, "rows": [{"id": "  a  ", "downloads": 1.9, "likes": -2}]}""")
        assertEquals(0L, bad.savedAt)
        assertEquals(listOf(DatasetsResults.Row("a", 1, 0)), bad.rows)
        val big = DatasetsResults.fromJson("""{"rows": [{"id": "big", "downloads": 3000000000, "likes": 7}]}""")
        assertEquals(listOf(DatasetsResults.Row("big", DatasetsResults.MAX_COUNT, 7)), big.rows)
    }
}
