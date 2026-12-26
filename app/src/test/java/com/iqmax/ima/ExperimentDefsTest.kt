package com.iqmax.ima

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host JVM tests for [ExperimentDefs] (v1.29.0): the pure catalog of the 13 controlled
 * experiments, their configs, the two-file rule and the description text. No Android calls.
 */
class ExperimentDefsTest {
    @Test fun catalogHasThirteenOrderedExperimentsWithExpectedArms() {
        assertEquals((1..13).toList(), ExperimentDefs.DEFS.map { it.id })
        assertTrue(ExperimentDefs.DEFS.all { it.title.isNotEmpty() && it.question.isNotEmpty() })
        assertEquals(listOf(2, 2, 2, 2, 2, 2, 0, 2, 2, 2, 2, 3, 3), ExperimentDefs.DEFS.map { it.arms.size })
        assertEquals(ExperimentDefs.DEFS[6], ExperimentDefs.def(7))
        assertNull(ExperimentDefs.def(14))
        assertNull(ExperimentDefs.def(0))
        assertEquals("12. IMA-Diode vs IMA-PBF vs IMA-SGDAT", ExperimentDefs.label(ExperimentDefs.def(12)!!))
        assertEquals("1. Recurrent vs non-recurrent", ExperimentDefs.label(ExperimentDefs.DEFS[0]))
        assertEquals(13, ExperimentDefs.DEFS.map { ExperimentDefs.label(it) }.toSet().size)
        // Experiment 7 is recorded as not-run: it has no arms and a note that says why.
        assertTrue(ExperimentDefs.DEFS[6].arms.isEmpty())
        assertTrue(ExperimentDefs.DEFS[6].note.contains("Not run in-app"))
        // Every experiment except 7 has a non-empty note or none; experiments 8, 9, 13 have notes.
        assertTrue(ExperimentDefs.def(8)!!.note.isNotEmpty())
        assertTrue(ExperimentDefs.def(9)!!.note.isNotEmpty())
        assertTrue(ExperimentDefs.def(13)!!.note.isNotEmpty())
    }

    @Test fun defaultConfigCarriesEveryDeclaredFeatureAndArmsOverrideOneField() {
        val base = JSONObject(ExperimentDefs.def(1)!!.arms[0].configJson)
        assertEquals("diode", base.getString("optimizer"))
        assertEquals(true, base.getBoolean("engramEnabled"))
        assertEquals(true, base.getBoolean("engramNgramEnabled"))
        assertEquals(true, base.getBoolean("engramAssocEnabled"))
        assertEquals(true, base.getBoolean("recurrentEnabled"))
        assertEquals(true, base.getBoolean("adaptiveDepth"))
        assertEquals(2, base.getInt("fixedCycles"))
        assertEquals(4, base.getInt("maxCycles"))
        assertEquals(true, base.getBoolean("mtpEnabled"))
        assertEquals(true, base.getBoolean("aclEnabled"))
        assertEquals(true, base.getBoolean("binaryKvCache"))
        assertFalse(base.has("flipScale"))
        val off = JSONObject(ExperimentDefs.def(1)!!.arms[1].configJson)
        assertEquals(false, off.getBoolean("recurrentEnabled"))
        val fixed = JSONObject(ExperimentDefs.def(4)!!.arms[1].configJson)
        assertEquals(false, fixed.getBoolean("adaptiveDepth"))
        assertEquals(4, fixed.getInt("fixedCycles"))
        // Experiment 10 sets the context per arm; the other arms use the tab's spinner value.
        assertEquals(listOf(16, 64), ExperimentDefs.def(10)!!.arms.map { it.chunkTokens })
        assertTrue(ExperimentDefs.def(10)!!.arms.all { !it.useB && !it.maskToStream })
        // Experiment 12: one arm per binary optimizer.
        assertEquals(listOf("diode", "pbf", "sgdat"), ExperimentDefs.def(12)!!.arms.map { JSONObject(it.configJson).getString("optimizer") })
        // Experiment 13: one arm per rate in PrototypeFormat.RATE_EXPERIMENT, masked to the stream.
        val rates = ExperimentDefs.def(13)!!
        assertEquals(PrototypeFormat.RATE_EXPERIMENT, rates.arms.map { JSONObject(it.configJson).getDouble("flipScale") })
        assertTrue(rates.arms.all { it.maskToStream && !it.useB })
        assertTrue(rates.arms.all { !JSONObject(it.configJson).has("vocabMaskHi") })
    }

    @Test fun needsTwoFilesOnlyForComparisonsThatUseFileB() {
        assertEquals(listOf(8, 9), ExperimentDefs.DEFS.filter { ExperimentDefs.needsTwoFiles(it) }.map { it.id })
        assertTrue(ExperimentDefs.needsTwoFiles(ExperimentDefs.def(8)!!))
        assertTrue(ExperimentDefs.needsTwoFiles(ExperimentDefs.def(9)!!))
        assertFalse(ExperimentDefs.needsTwoFiles(ExperimentDefs.def(1)!!))
        assertFalse(ExperimentDefs.needsTwoFiles(ExperimentDefs.def(7)!!))   // no arms, no file B
        assertFalse(ExperimentDefs.needsTwoFiles(ExperimentDefs.def(13)!!))
    }

    @Test fun descriptionNamesQuestionArmsAndNote() {
        val d1 = ExperimentDefs.describe(ExperimentDefs.def(1)!!)
        assertTrue(d1.startsWith("Q: Does shared recurrent depth improve loss per token?\n"))
        assertTrue(d1.contains("Arms:\n• Recurrent: {"))
        assertTrue(d1.contains("\n• Non-recurrent: {"))
        assertFalse(d1.contains("Note:"))
        val d7 = ExperimentDefs.describe(ExperimentDefs.def(7)!!)
        assertTrue(d7.startsWith("Q: Requires an external FP reference implementation.\n"))
        assertFalse(d7.contains("Arms:"))
        assertTrue(d7.contains("Note: Not run in-app"))
        val d8 = ExperimentDefs.describe(ExperimentDefs.def(8)!!)
        assertTrue(d8.contains("• Code file (B): {"))
        assertTrue(d8.contains("Note: Provide token file A"))
        // The description carries the arm config JSON, which parses as JSON objects.
        val line = d1.lines().first { it.startsWith("• Recurrent: ") }.removePrefix("• Recurrent: ")
        assertEquals("diode", JSONObject(line).getString("optimizer"))
    }

    @Test fun chunkChoicesAndIndexFallback() {
        assertEquals(listOf(8, 16, 24, 32), ExperimentDefs.CHUNK_TOKENS)
        assertEquals(4, ExperimentDefs.DEFAULT_CHUNKS)
        assertEquals(16, ExperimentDefs.DEFAULT_CHUNK_TOKENS)
        assertEquals(256, ExperimentDefs.MAX_CHUNKS)
        assertEquals(1, ExperimentDefs.DEFAULT_EXP_ID)
        assertEquals(listOf(0, 1, 2, 3), ExperimentDefs.CHUNK_TOKENS.map { ExperimentDefs.chunkTokensIndex(it) })
        assertEquals(1, ExperimentDefs.chunkTokensIndex(33))    // unknown -> default 16
        assertEquals(1, ExperimentDefs.chunkTokensIndex(0))
        assertNotNull(ExperimentDefs.def(ExperimentDefs.DEFAULT_EXP_ID))
    }
}
