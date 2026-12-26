package com.iqmax.ima

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host JVM tests for [ExperimentForm] (v1.29.0): the remembered Experiments-tab setup
 * (experiment id, chunks, tokens per chunk, token-file keys A/B), its JSON round trip, the field
 * clamps and the per-field fallback for bad stored values. No Android calls.
 */
class ExperimentFormTest {
    @Test fun defaultsMatchTheOldExperimentsTabValues() {
        val d = ExperimentForm.Form()
        assertEquals(1, d.expId)
        assertEquals(4, d.chunks)
        assertEquals(16, d.chunkTokens)
        assertEquals("", d.fileA)
        assertEquals("", d.fileB)
        // No stored text, empty text, broken JSON, an empty object and an array give the defaults.
        assertEquals(d, ExperimentForm.fromJson(null))
        assertEquals(d, ExperimentForm.fromJson(""))
        assertEquals(d, ExperimentForm.fromJson("{not json"))
        assertEquals(d, ExperimentForm.fromJson("{}"))
        assertEquals(d, ExperimentForm.fromJson("[1,2,3]"))
        assertEquals(d, ExperimentForm.fromJson("null"))
    }

    @Test fun customSetupRoundTrips() {
        val f = ExperimentForm.Form(expId = 12, chunks = 8, chunkTokens = 24,
            fileA = "/data/user/0/com.iqmax.ima/files/tokenized/test.csv_95402.tokens",
            fileB = "content://com.android.externalstorage.documents/tree/primary%3AIMA/document/primary%3AIMA%2Ftest.csv_9331.tokens")
        val json = ExperimentForm.toJson(f)
        val o = JSONObject(json)
        assertEquals(12, o.getInt("expId"))
        assertEquals(8, o.getInt("chunks"))
        assertEquals(24, o.getInt("chunkTokens"))
        assertEquals(f.fileA, o.getString("fileA"))
        assertEquals(f.fileB, o.getString("fileB"))
        assertEquals(f, ExperimentForm.fromJson(json))
        // A setup without stored files (the default) round trips with empty keys.
        val g = ExperimentForm.Form(expId = 13, chunks = 128, chunkTokens = 32)
        assertEquals(g, ExperimentForm.fromJson(ExperimentForm.toJson(g)))
    }

    @Test fun outOfRangeValuesFallBackOrClampPerField() {
        val c = ExperimentForm.clamped(ExperimentForm.Form(expId = 99, chunks = 999, chunkTokens = 33, fileA = "  a.tokens  ", fileB = ""))
        assertEquals(1, c.expId)
        assertEquals(256, c.chunks)
        assertEquals(16, c.chunkTokens)
        assertEquals("a.tokens", c.fileA)
        assertEquals("", c.fileB)
        val c2 = ExperimentForm.clamped(ExperimentForm.Form(chunks = 0, chunkTokens = 8))
        assertEquals(1, c2.chunks)
        assertEquals(8, c2.chunkTokens)
        // A stored JSON with bad fields keeps the default for those fields only.
        val mixed = JSONObject()
            .put("expId", 14).put("chunks", 0).put("chunkTokens", 20)
            .put("fileA", "keep.tokens").put("fileB", "  ").toString()
        val f = ExperimentForm.fromJson(mixed)
        assertEquals(1, f.expId)          // unknown experiment -> 1
        assertEquals(4, f.chunks)         // 0 chunks is not valid -> default 4
        assertEquals(16, f.chunkTokens)   // 20 is not an offered chunk size -> 16
        assertEquals("keep.tokens", f.fileA)
        assertEquals("", f.fileB)
        // A stored value over the limit clamps to 256; a negative count falls back to 4.
        assertEquals(256, ExperimentForm.fromJson(JSONObject().put("chunks", 5000).toString()).chunks)
        assertEquals(4, ExperimentForm.fromJson(JSONObject().put("chunks", -3).toString()).chunks)
        // Over-long file keys are cut to the stored limit; spaces are trimmed.
        val long = "x".repeat(ExperimentForm.MAX_KEY_LEN + 50)
        val g = ExperimentForm.fromJson(JSONObject().put("fileA", "  $long  ").toString())
        assertEquals(ExperimentForm.MAX_KEY_LEN, g.fileA.length)
        assertEquals("x", g.fileA.take(1))
        // A file value that is not a JSON string (null, number, boolean) falls back to the empty key.
        for (bad in listOf(JSONObject.NULL, 7, true)) {
            assertEquals("", ExperimentForm.fromJson(JSONObject().put("fileA", bad).toString()).fileA)
        }
    }

    @Test fun storedIdsMatchTheCatalog() {
        // Every experiment id in the catalog is accepted by the form; experiment 13 is the rate one.
        for (d in ExperimentDefs.DEFS) {
            val f = ExperimentForm.Form(expId = d.id)
            assertEquals(d.id, ExperimentForm.clamped(f).expId)
            assertEquals(d.id, ExperimentForm.fromJson(ExperimentForm.toJson(f)).expId)
        }
        val rate = ExperimentForm.clamped(ExperimentForm.Form(expId = 13, chunks = 128, chunkTokens = 32))
        assertEquals(13, rate.expId)
        assertEquals(128, rate.chunks)
        assertEquals(32, rate.chunkTokens)
    }
}
