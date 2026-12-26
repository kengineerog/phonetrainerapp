package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host JVM tests for [DatasetsForm] (v1.31.0): the remembered Datasets-tab inputs (search query,
 * inspected dataset id, selected file paths), their JSON round trip, the live clamps and the
 * per-field fallback for bad stored values. No Android calls.
 */
class DatasetsFormTest {
    @Test fun defaultsAndFallback() {
        val d = DatasetsForm.Form()
        assertEquals("", d.query)
        assertEquals("", d.datasetId)
        assertEquals(emptyList<String>(), d.selected)
        assertEquals(d, DatasetsForm.fromJson(null))
        assertEquals(d, DatasetsForm.fromJson(""))
        assertEquals(d, DatasetsForm.fromJson("{not json"))
        assertEquals(d, DatasetsForm.fromJson("{}"))
        assertEquals(d, DatasetsForm.fromJson("[1,2,3]"))
        assertEquals(d, DatasetsForm.fromJson("null"))
        // Non-string values fall back: query and id to "", a non-array selection to no files.
        assertEquals(d, DatasetsForm.fromJson(JSONObject().put("query", 7).put("datasetId", true).put("selected", "a.txt").toString()))
        // Non-string paths inside the array are dropped; an empty array stays empty.
        assertEquals(d, DatasetsForm.fromJson(JSONObject().put("selected", JSONArray().put(3).put(JSONObject.NULL)).toString()))
    }

    @Test fun customInputsRoundTrip() {
        val f = DatasetsForm.Form(
            query = "fineweb",
            datasetId = "Trelis/tiny-shakespeare",
            selected = listOf("data/train-00000-of-00001.parquet", "data/validation.parquet")
        )
        val o = JSONObject(DatasetsForm.toJson(f))
        assertEquals("fineweb", o.getString("query"))
        assertEquals("Trelis/tiny-shakespeare", o.getString("datasetId"))
        assertEquals(2, o.getJSONArray("selected").length())
        assertEquals(f, DatasetsForm.fromJson(DatasetsForm.toJson(f)))
        val g = DatasetsForm.Form(query = "", datasetId = "a/b", selected = listOf("x"))
        assertEquals(g, DatasetsForm.fromJson(DatasetsForm.toJson(g)))
    }

    @Test fun liveClampsTrimDedupeAndBound() {
        val longQ = "  " + "q".repeat(DatasetsForm.MAX_QUERY_LEN + 10) + "  "
        val longId = "  " + "i".repeat(DatasetsForm.MAX_ID_LEN + 10) + "  "
        val longPath = "  " + "p".repeat(DatasetsForm.MAX_PATH_LEN + 10) + "  "
        val many = (0 until DatasetsForm.MAX_SELECTED + 20).map { "f$it.txt" }
        val c = DatasetsForm.clamped(DatasetsForm.Form(
            query = longQ, datasetId = longId,
            selected = listOf("  a.txt  ", "", "   ", "b.txt", "a.txt") + many
        ))
        assertEquals(DatasetsForm.MAX_QUERY_LEN, c.query.length)
        assertEquals(DatasetsForm.MAX_ID_LEN, c.datasetId.length)
        assertEquals(listOf("a.txt", "b.txt"), c.selected.take(2))
        assertEquals(DatasetsForm.MAX_SELECTED, c.selected.size)
        assertEquals("a.txt", c.selected[0])                  // first place kept, duplicate dropped
        assertEquals("f0.txt", c.selected[2])                 // order is kept
        assertEquals(DatasetsForm.MAX_PATH_LEN, DatasetsForm.clamped(DatasetsForm.Form(selected = listOf(longPath))).selected[0].length)
    }

    @Test fun storedBadValuesFallBackPerField() {
        val mixed = JSONObject()
            .put("query", "  code  ")
            .put("datasetId", 12)
            .put("selected", JSONArray().put("  data/a.parquet  ").put(9).put("data/a.parquet").put("").put("data/b.parquet"))
            .toString()
        val f = DatasetsForm.fromJson(mixed)
        assertEquals("code", f.query)
        assertEquals("", f.datasetId)                         // a number is not a dataset id -> none
        assertEquals(listOf("data/a.parquet", "data/b.parquet"), f.selected)
        // Stored values over the limits clamp: query to 200, at most 200 paths.
        val longQ = "x".repeat(DatasetsForm.MAX_QUERY_LEN + 50)
        val arr = JSONArray()
        for (i in 0 until DatasetsForm.MAX_SELECTED + 5) arr.put("p$i")
        val g = DatasetsForm.fromJson(JSONObject().put("query", longQ).put("selected", arr).toString())
        assertEquals(DatasetsForm.MAX_QUERY_LEN, g.query.length)
        assertEquals(DatasetsForm.MAX_SELECTED, g.selected.size)
    }

    @Test fun keepListedKeepsOnlyListedPathsInOrder() {
        // v1.31.1: loadTree() drops saved paths that are not among the listed rows.
        val saved = listOf("  data/b.parquet  ", "data/gone.parquet", "data/a.parquet", "data/b.parquet", "")
        assertEquals(listOf("data/b.parquet", "data/a.parquet"), DatasetsForm.keepListed(saved, listOf("data/a.parquet", "data/b.parquet", "data/c.parquet")))
        assertEquals(emptyList<String>(), DatasetsForm.keepListed(saved, emptyList()))
        assertEquals(emptyList<String>(), DatasetsForm.keepListed(emptyList(), listOf("data/a.parquet")))
    }
}
