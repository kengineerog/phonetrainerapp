package com.iqmax.ima

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host JVM tests for [TrainingForm] (v1.28.0, domain values and the engine config owner since
 * v1.28.1): the Training-tab form defaults, JSON round trip, the engine config JSON, the clamps
 * and the per-field fallback for bad stored values. Uses the real org.json classes and no Android
 * calls.
 */
class TrainingFormTest {
    @Test fun defaultsMatchTheOldTrainingTabValues() {
        val d = TrainingForm.Form()
        assertEquals("diode", d.optimizer)
        assertEquals(16, d.chunkTokens)
        assertEquals(4, d.maxChunks)
        assertEquals(2, d.fixedCycles)
        assertEquals(2, d.ckptEvery)
        assertTrue(d.recurrent && d.adaptive && d.engram && d.ngram && d.assoc && d.mtp && d.acl && d.binKv)
        assertEquals(listOf("diode", "pbf", "sgdat"), TrainingForm.OPTIMIZERS)
        assertEquals(listOf("IMA-Diode", "IMA-PBF", "IMA-SGDAT"), TrainingForm.OPTIMIZER_LABELS)
        assertEquals(listOf(8, 16, 24, 32, 48, 64), TrainingForm.CHUNK_TOKENS)
        assertEquals(listOf(1, 2, 3, 4), TrainingForm.CYCLES)
        assertEquals(listOf(1, 2, 4, 8, 0), TrainingForm.CKPT_EVERY)
        // Spinner positions of the defaults: IMA-Diode (0), 16 (1), 2 cycles (1), every 2 chunks (1).
        assertEquals(0, TrainingForm.optimizerIndex(d.optimizer))
        assertEquals(1, TrainingForm.chunkTokensIndex(d.chunkTokens))
        assertEquals(1, TrainingForm.cyclesIndex(d.fixedCycles))
        assertEquals(1, TrainingForm.ckptEveryIndex(d.ckptEvery))
        // Round trip of the lists through their indices gives the same values back.
        TrainingForm.CHUNK_TOKENS.forEach { assertEquals(it, TrainingForm.CHUNK_TOKENS[TrainingForm.chunkTokensIndex(it)]) }
        TrainingForm.CYCLES.forEach { assertEquals(it, TrainingForm.CYCLES[TrainingForm.cyclesIndex(it)]) }
        TrainingForm.CKPT_EVERY.forEach { assertEquals(it, TrainingForm.CKPT_EVERY[TrainingForm.ckptEveryIndex(it)]) }
        TrainingForm.OPTIMIZERS.forEach { assertEquals(it, TrainingForm.OPTIMIZERS[TrainingForm.optimizerIndex(it)]) }
        // No stored text, empty text, broken JSON and an empty object all give the defaults.
        assertEquals(d, TrainingForm.fromJson(null))
        assertEquals(d, TrainingForm.fromJson(""))
        assertEquals(d, TrainingForm.fromJson("{not json"))
        assertEquals(d, TrainingForm.fromJson("{}"))
        assertEquals(d, TrainingForm.fromJson("[1,2,3]"))
    }

    @Test fun customFormRoundTripsThroughTheStoredFormKeys() {
        val f = TrainingForm.Form(optimizer = "sgdat", chunkTokens = 32, maxChunks = 6, fixedCycles = 3, ckptEvery = 8,
            recurrent = false, adaptive = true, engram = false, ngram = false, assoc = false,
            mtp = true, acl = false, binKv = false)
        val json = TrainingForm.toJson(f)
        val o = JSONObject(json)
        // Stored form: domain values and the raw switch states.
        assertEquals("sgdat", o.getString("optimizer"))
        assertEquals(32, o.getInt("chunkTokens"))
        assertEquals(6, o.getInt("maxChunks"))
        assertEquals(3, o.getInt("fixedCycles"))
        assertEquals(8, o.getInt("checkpointEvery"))
        assertEquals(false, o.getBoolean("recurrent"))
        assertEquals(true, o.getBoolean("adaptive"))
        assertEquals(false, o.getBoolean("engram"))
        assertEquals(false, o.getBoolean("ngram"))
        assertEquals(false, o.getBoolean("assoc"))
        assertEquals(true, o.getBoolean("mtp"))
        assertEquals(false, o.getBoolean("acl"))
        assertEquals(false, o.getBoolean("binaryKv"))
        assertFalse(o.has("flipScale"))
        assertEquals(f, TrainingForm.fromJson(json))
    }

    @Test fun configJsonOwnsTheEngineKeysAndGatingRules() {
        val base = TrainingForm.Form(optimizer = "sgdat", chunkTokens = 32, fixedCycles = 3)
        val o = JSONObject(TrainingForm.configJson(base, 0.5))
        assertEquals("sgdat", o.getString("optimizer"))
        assertEquals(0.5, o.getDouble("flipScale"), 0.0)
        assertEquals(true, o.getBoolean("recurrentEnabled"))
        assertEquals(true, o.getBoolean("adaptiveDepth"))
        assertEquals(3, o.getInt("fixedCycles"))
        assertEquals(4, o.getInt("maxCycles"))
        assertEquals(true, o.getBoolean("engramEnabled"))
        assertEquals(true, o.getBoolean("engramNgramEnabled"))
        assertEquals(true, o.getBoolean("engramAssocEnabled"))
        assertEquals(true, o.getBoolean("mtpEnabled"))
        assertEquals(true, o.getBoolean("aclEnabled"))
        assertEquals(true, o.getBoolean("binaryKvCache"))
        assertFalse(o.has("chunkTokens"))
        assertFalse(o.has("maxChunks"))
        // Engine gating: n-grams need the Engram memory, associative memory needs n-grams too.
        val noNgram = JSONObject(TrainingForm.configJson(TrainingForm.Form(engram = true, ngram = false, assoc = true), 1.0))
        assertEquals(true, noNgram.getBoolean("engramEnabled"))
        assertEquals(false, noNgram.getBoolean("engramNgramEnabled"))
        assertEquals(false, noNgram.getBoolean("engramAssocEnabled"))
        val noEngram = JSONObject(TrainingForm.configJson(TrainingForm.Form(engram = false, ngram = true, assoc = true), 1.0))
        assertEquals(false, noEngram.getBoolean("engramEnabled"))
        assertEquals(false, noEngram.getBoolean("engramNgramEnabled"))
        assertEquals(false, noEngram.getBoolean("engramAssocEnabled"))
        val noAssoc = JSONObject(TrainingForm.configJson(TrainingForm.Form(engram = true, ngram = true, assoc = false), 1.0))
        assertEquals(true, noAssoc.getBoolean("engramNgramEnabled"))
        assertEquals(false, noAssoc.getBoolean("engramAssocEnabled"))
        // An out-of-range form is clamped before it reaches the engine config.
        val bad = JSONObject(TrainingForm.configJson(TrainingForm.Form(optimizer = "bogus", fixedCycles = 9, maxChunks = -3), 1.0))
        assertEquals("diode", bad.getString("optimizer"))
        assertEquals(2, bad.getInt("fixedCycles"))
        assertEquals(1.0, bad.getDouble("flipScale"), 0.0)
    }

    @Test fun maxChunksZeroMeansAllAvailableAndRoundTrips() {
        val f = TrainingForm.Form(maxChunks = 0)
        assertEquals(0, TrainingForm.fromJson(TrainingForm.toJson(f)).maxChunks)
        assertEquals(512, TrainingForm.fromJson(TrainingForm.toJson(f.copy(maxChunks = 512))).maxChunks)
        assertEquals(TrainingForm.MAX_CHUNKS_LIMIT, TrainingForm.fromJson(TrainingForm.toJson(f.copy(maxChunks = 5_000_000))).maxChunks)
    }

    @Test fun outOfRangeValuesFallBackOrClampPerField() {
        // clamped() drops values the UI cannot show and bounds max chunks.
        val c = TrainingForm.clamped(TrainingForm.Form(optimizer = "bogus", chunkTokens = 33, maxChunks = 5_000_000, fixedCycles = 9, ckptEvery = 3))
        assertEquals("diode", c.optimizer)
        assertEquals(16, c.chunkTokens)
        assertEquals(TrainingForm.MAX_CHUNKS_LIMIT, c.maxChunks)
        assertEquals(2, c.fixedCycles)
        assertEquals(2, c.ckptEvery)
        // A stored JSON with bad fields keeps the default for those fields only.
        val mixed = JSONObject()
            .put("optimizer", "bogus").put("chunkTokens", 33).put("maxChunks", -5)
            .put("fixedCycles", 9).put("checkpointEvery", 3)
            .put("recurrent", false).put("mtp", "notabool")
            .toString()
        val f = TrainingForm.fromJson(mixed)
        assertEquals("diode", f.optimizer)               // bogus optimizer -> IMA-Diode
        assertEquals(16, f.chunkTokens)                  // 33 is not an offered chunk size -> 16
        assertEquals(4, f.maxChunks)                     // negative max chunks -> default 4, never 0 (= all available)
        assertEquals(2, f.fixedCycles)                   // 9 is not an offered cycle count -> 2
        assertEquals(2, f.ckptEvery)                     // 3 is not offered -> every 2 chunks
        assertFalse(f.recurrent)                         // valid stored switch stays off
        assertTrue(f.mtp)                                // invalid value -> default on
        assertTrue(f.adaptive && f.engram && f.ngram && f.assoc && f.acl && f.binKv)
        // A form saved by v1.28.0/v1.28.1 build 488/489 uses the switch keys recurrentEnabled ...:
        val old = JSONObject()
            .put("optimizer", "sgdat").put("chunkTokens", 32).put("maxChunks", 6)
            .put("fixedCycles", 2).put("checkpointEvery", 2)
            .put("recurrentEnabled", true).put("adaptiveDepth", true).put("engramEnabled", true)
            .put("engramNgramEnabled", false).put("engramAssocEnabled", true)
            .put("mtpEnabled", true).put("aclEnabled", true).put("binaryKvCache", false)
            .toString()
        val g = TrainingForm.fromJson(old)
        assertEquals("sgdat", g.optimizer)
        assertEquals(32, g.chunkTokens)
        assertEquals(6, g.maxChunks)
        assertTrue(g.recurrent && g.adaptive && g.engram)
        assertFalse(g.ngram)                             // raw switch from the old key
        assertTrue(g.assoc)
        assertTrue(g.mtp && g.acl)
        assertFalse(g.binKv)
        // New keys win over the old keys when both exist.
        val both = JSONObject().put("ngram", true).put("engramNgramEnabled", false).toString()
        assertTrue(TrainingForm.fromJson(both).ngram)
    }
}
