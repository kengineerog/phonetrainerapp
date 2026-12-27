package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Test

class DatasetsResultsTest {
    @Test fun fromSearchMapsRowsAndClamps() {
        // v1.32.0: a search API array becomes the saved result rows (trim, drop bad ids, de-duplicate, bounds).
        // Since v1.39.0 DatasetsResults.fromSearch takes the raw search body (Rust core); since
        // v1.39.1 it uses the display-row parser hfmeta::search_rows (a numeric id becomes "5",
        // numeric-string counts are read).
        val body = """
            [
              {"id":"  HuggingFaceFW/fineweb  ","downloads":123,"likes":4},
              {"id":"HuggingFaceFW/fineweb","downloads":9,"likes":9},
              {"id":"   ","downloads":5},
              {"downloads":7},
              {"id":5,"downloads":9},
              {"id":"a/b","downloads":-3,"likes":2500000000}
            ]
        """.trimIndent()
        val r = DatasetsResults.fromSearch(" fineweb ", body, 1_700_000_000_000L)
        assertEquals("fineweb", r.query)
        assertEquals(1_700_000_000_000L, r.savedAt)
        assertEquals(
            listOf(DatasetsResults.Row("HuggingFaceFW/fineweb", 123, 4), DatasetsResults.Row("5", 9, 0), DatasetsResults.Row("a/b", 0, DatasetsResults.MAX_COUNT)),
            r.rows
        )
        assertEquals(DatasetsResults.Results(query = "x", savedAt = 5L, rows = emptyList()), DatasetsResults.fromSearch("x", "[]", 5L))
        assertEquals(DatasetsResults.Results(query = "x", savedAt = 5L, rows = emptyList()), DatasetsResults.fromSearch("x", "garbage", 5L))
    }

    @Test fun rowsAreCappedAtTwentyAndRoundTrip() {
        val body = (0 until 25).joinToString(",", "[", "]") { """{"id":"org/ds-$it","downloads":$it,"likes":${25 - it}}""" }
        val r = DatasetsResults.fromSearch("q", body, 42L)
        assertEquals(20, r.rows.size)
        assertEquals("org/ds-0", r.rows.first().id)
        assertEquals("org/ds-19", r.rows.last().id)
        val long = DatasetsResults.fromSearch("q", """[{"id":"${"x".repeat(260)}"}]""", 0L)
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
        // clamped() goes through the Rust round trip: unclamped input comes back clamped.
        val c = DatasetsResults.clamped(
            DatasetsResults.Results("  q  ", -9L, listOf(DatasetsResults.Row(" a ", -1, 2_000_000_000), DatasetsResults.Row("a", 5, 5), DatasetsResults.Row("  ", 1, 1)))
        )
        assertEquals(DatasetsResults.Results("q", 0L, listOf(DatasetsResults.Row("a", 0, DatasetsResults.MAX_COUNT))), c)
    }
}
