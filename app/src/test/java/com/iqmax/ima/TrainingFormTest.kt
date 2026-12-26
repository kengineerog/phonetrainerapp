package com.iqmax.ima

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host JVM tests for [TrainingForm] (v1.28.0): the Training-tab form defaults, JSON round trip,
 * the engine config keys, index/bound clamps and the per-field fallback for bad stored values.
 * Uses the real org.json classes and no Android calls.
 */
class TrainingFormTest {
    @Test fun defaultsMatchTheOldTrainingTabValues() {
        val d = TrainingForm.Form()
        assertEquals(0, d.optimizer); assertEquals("diode", TrainingForm.OPTIMIZERS[d.optimizer])
        assertEquals(1, d.chunkTokens); assertEquals(16, TrainingForm.CHUNK_TOKENS[d.chunkTokens])
        assertEquals(4, d.maxChunks)
        assertEquals(1, d.cycles); assertEquals(2, TrainingForm.CYCLES[d.cycles])
        assertEquals(1, d.ckptEvery); assertEquals(2, TrainingForm.CKPT_EVERY[d.ckptEvery])
        assertTrue(d.recurrent && d.adaptive && d.engram && d.ngram && d.assoc && d.mtp && d.acl && d.binKv)
        assertEquals(listOf("diode", "pbf", "sgdat"), TrainingForm.OPTIMIZERS)
        assertEquals(listOf("IMA-Diode", "IMA-PBF", "IMA-SGDAT"), TrainingForm.OPTIMIZER_LABELS)
        assertEquals(listOf(8, 16, 24, 32, 48, 64), TrainingForm.CHUNK_TOKENS)
        assertEquals(listOf(1, 2, 3, 4), TrainingForm.CYCLES)
        assertEquals(listOf(1, 2, 4, 8, 0), TrainingForm.CKPT_EVERY)
        // No stored text, empty text, broken JSON and an empty object all give the defaults.
        assertEquals(d, TrainingForm.fromJson(null))
        assertEquals(d, TrainingForm.fromJson(""))
        assertEquals(d, TrainingForm.fromJson("{not json"))
        assertEquals(d, TrainingForm.fromJson("{}"))
        assertEquals(d, TrainingForm.fromJson("[1,2,3]"))
    }

    @Test fun customFormRoundTripsThroughTheEngineConfigKeys() {
        val f = TrainingForm.Form(optimizer = 2, chunkTokens = 3, maxChunks = 6, cycles = 2, ckptEvery = 3,
            recurrent = false, adaptive = true, engram = false, ngram = false, assoc = false,
            mtp = true, acl = false, binKv = false)
        val json = TrainingForm.toJson(f)
        val o = JSONObject(json)
        assertEquals("sgdat", o.getString("optimizer"))
        assertEquals(32, o.getInt("chunkTokens"))
        assertEquals(6, o.getInt("maxChunks"))
        assertEquals(3, o.getInt("fixedCycles"))
        assertEquals(8, o.getInt("checkpointEvery"))
        // The switch keys are the engine config keys, so the JSON reads like buildConfigJson().
        assertEquals(false, o.getBoolean("recurrentEnabled"))
        assertEquals(true, o.getBoolean("adaptiveDepth"))
        assertEquals(false, o.getBoolean("engramEnabled"))
        assertEquals(false, o.getBoolean("engramNgramEnabled"))
        assertEquals(false, o.getBoolean("engramAssocEnabled"))
        assertEquals(true, o.getBoolean("mtpEnabled"))
        assertEquals(false, o.getBoolean("aclEnabled"))
        assertEquals(false, o.getBoolean("binaryKvCache"))
        assertEquals(f, TrainingForm.fromJson(json))
    }

    @Test fun maxChunksZeroMeansAllAvailableAndRoundTrips() {
        val f = TrainingForm.Form(maxChunks = 0)
        assertEquals(0, TrainingForm.fromJson(TrainingForm.toJson(f)).maxChunks)
        assertEquals(512, TrainingForm.fromJson(TrainingForm.toJson(f.copy(maxChunks = 512))).maxChunks)
    }

    @Test fun outOfRangeValuesClampOrFallBackPerField() {
        // toJson clamps widget indices and the max-chunks bound.
        val c = TrainingForm.clamped(TrainingForm.Form(optimizer = 9, chunkTokens = -3, maxChunks = 5_000_000, cycles = 7, ckptEvery = -1))
        assertEquals(2, c.optimizer); assertEquals(0, c.chunkTokens); assertEquals(TrainingForm.MAX_CHUNKS_LIMIT, c.maxChunks)
        assertEquals(3, c.cycles); assertEquals(0, c.ckptEvery)
        // A stored JSON with bad fields keeps the default for those fields only.
        val mixed = JSONObject()
            .put("optimizer", "bogus").put("chunkTokens", 33).put("maxChunks", -5)
            .put("fixedCycles", 9).put("checkpointEvery", 3)
            .put("recurrentEnabled", false).put("mtpEnabled", "notabool")
            .toString()
        val f = TrainingForm.fromJson(mixed)
        assertEquals(0, f.optimizer)                     // bogus optimizer -> IMA-Diode
        assertEquals(1, f.chunkTokens)                   // 33 is not an offered chunk size -> 16
        assertEquals(0, f.maxChunks)                     // negative max chunks clamps to 0
        assertEquals(1, f.cycles)                        // 9 is not an offered cycle count -> 2
        assertEquals(1, f.ckptEvery)                     // 3 is not offered -> default index 1 (every 2 chunks)
        assertEquals(2, TrainingForm.CKPT_EVERY[f.ckptEvery])
        assertFalse(f.recurrent)                         // valid stored switch stays off
        assertTrue(f.mtp)                                // invalid value -> default on
        assertTrue(f.adaptive && f.engram && f.ngram && f.assoc && f.acl && f.binKv)
    }
}
