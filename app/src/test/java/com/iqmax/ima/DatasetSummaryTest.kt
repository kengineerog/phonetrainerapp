package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

    @Test fun inspectedMetaRoundTrip() {
        val meta = Datasets.Meta(ok = true, gated = "manual", sha = "200748d9d3cd", license = "x")
        val m = DatasetSummary.metaOf(" lmsys/lmsys-chat-1m ", meta)
        assertEquals(DatasetSummary.Meta("lmsys/lmsys-chat-1m", "manual", "200748d9d3cd"), m)
        assertEquals(m, DatasetSummary.metaFromJson(DatasetSummary.metaToJson(m)))
        assertEquals(DatasetSummary.Meta("x", "false", ""), DatasetSummary.metaOf("x", Datasets.Meta(ok = true)))
        assertEquals("", DatasetSummary.metaFromJson("").id)
        assertEquals("", DatasetSummary.metaFromJson("garbage").id)
        assertEquals("", DatasetSummary.metaFromJson("""{"id": 7}""").id)
        assertEquals(DatasetSummary.Meta("y", "", ""), DatasetSummary.metaFromJson("""{"id":"y","gated":true,"sha":9}"""))
    }

    @Test fun verifiedManifestBytesAndStorage() {
        val files = JSONArray()
            .put(JSONObject().put("id", "a/b").put("size", 10).put("status", "verified").put("storage", "saf"))
            .put(JSONObject().put("id", "a/b").put("size", 20).put("status", "sha-mismatch").put("storage", "app"))
            .put(JSONObject().put("id", "c/d").put("size", 30).put("status", "verified").put("storage", "app"))
            .put(JSONObject().put("id", "a/b").put("size", 5).put("status", "verified"))
            .put(JSONObject().put("id", "a/b").put("size", -4).put("status", "verified").put("storage", "app"))
        assertEquals(DatasetSummary.Stored(3, 15L, 1, 0L), DatasetSummary.verifiedIn(files, "a/b"))
        assertEquals(DatasetSummary.Stored(0, 0L, 0, 0L), DatasetSummary.verifiedIn(files, "none"))
        assertEquals(DatasetSummary.Stored(4, 45L, 2, 30L), DatasetSummary.allVerified(files))
        assertEquals(DatasetSummary.Stored(0, 0L, 0, 0L), DatasetSummary.allVerified(JSONArray()))
        val all = DatasetSummary.Stored(4, 45L, 2, 30L)
        assertEquals(2, all.safFiles)
        assertEquals(15L, all.safBytes)
        assertFalse(all.allInApp)
        val appOnly = DatasetSummary.Stored(2, 7L, 2, 7L)
        assertTrue(appOnly.allInApp)
        assertEquals(0, appOnly.safFiles)
        assertFalse(DatasetSummary.Stored(0, 0L, 0, 0L).allInApp)
        // A manifest entry without a storage field counts with the SAF files.
        assertTrue(DatasetSummary.Stored(1, 5L, 0, 0L).safFiles == 1)
    }
}
