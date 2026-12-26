package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class DatasetSummaryTest {
    @Test fun treeTotalsAndRoundTrip() {
        val tree = JSONArray()
            .put(JSONObject().put("path", "a").put("size", 8))
            .put(JSONObject().put("path", "b").put("size", 1200000))
            .put(JSONObject().put("path", "c"))
        val s = DatasetSummary.fromTree(" Trelis/tiny-shakespeare ", "false", tree, 123L)
        assertEquals(DatasetSummary.Summary("Trelis/tiny-shakespeare", 3, 1200008L, "false", 123L), s)
        assertEquals(s, DatasetSummary.fromJson(DatasetSummary.toJson(s)))
        assertEquals("", DatasetSummary.fromJson("").id)
        assertEquals("", DatasetSummary.fromJson("garbage").id)
        assertEquals("", DatasetSummary.fromJson("""{"id": 5}""").id)
        val clamped = DatasetSummary.fromJson("""{"id":"x","files":-3,"bytes":-9,"gated":7,"savedAt":-1}""")
        assertEquals(DatasetSummary.Summary("x", 0, 0L, "", 0L), clamped)
        val empty = DatasetSummary.fromTree("", "", JSONArray(), -5L)
        assertEquals(DatasetSummary.Summary("", 0, 0L, "", 0L), empty)
    }

    @Test fun verifiedManifestBytes() {
        val files = JSONArray()
            .put(JSONObject().put("id", "a/b").put("size", 10).put("status", "verified"))
            .put(JSONObject().put("id", "a/b").put("size", 20).put("status", "sha-mismatch"))
            .put(JSONObject().put("id", "c/d").put("size", 30).put("status", "verified"))
            .put(JSONObject().put("id", "a/b").put("size", 5).put("status", "verified"))
            .put(JSONObject().put("id", "a/b").put("size", -4).put("status", "verified"))
        assertEquals(Pair(3, 15L), DatasetSummary.verifiedIn(files, "a/b"))
        assertEquals(Pair(0, 0L), DatasetSummary.verifiedIn(files, "none"))
        assertEquals(Pair(4, 45L), DatasetSummary.allVerified(files))
        assertEquals(Pair(0, 0L), DatasetSummary.allVerified(JSONArray()))
    }
}
