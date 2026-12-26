package com.iqmax.ima

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host JVM tests for [VocabularyForm] (v1.30.0): the remembered Vocabulary-tab inputs (raw source
 * key and sample-budget spinner position), their JSON round trip, the clamp and the per-field
 * fallback for bad stored values. No Android calls.
 */
class VocabularyFormTest {
    @Test fun defaultsAndBadStoredValuesFallBackPerField() {
        val d = VocabularyForm.Form()
        assertEquals("", d.sourceKey)
        assertEquals(1, d.sampleIndex)
        assertEquals(d, VocabularyForm.fromJson(null))
        assertEquals(d, VocabularyForm.fromJson(""))
        assertEquals(d, VocabularyForm.fromJson("{not json"))
        assertEquals(d, VocabularyForm.fromJson("{}"))
        assertEquals(d, VocabularyForm.fromJson("[1,2,3]"))
        // Only a JSON string is a source key; an out-of-range or non-integer index gives 32 MB.
        assertEquals(d, VocabularyForm.fromJson(JSONObject().put("sourceKey", 5).toString()))
        assertEquals(1, VocabularyForm.fromJson(JSONObject().put("sampleIndex", -1).toString()).sampleIndex)
        assertEquals(1, VocabularyForm.fromJson(JSONObject().put("sampleIndex", 4).toString()).sampleIndex)
        assertEquals(1, VocabularyForm.fromJson(JSONObject().put("sampleIndex", "64 MB").toString()).sampleIndex)
        // Every offered index and a valid key are kept.
        val f = VocabularyForm.fromJson(JSONObject().put("sourceKey", "  /raw/a.txt  ").put("sampleIndex", 3).toString())
        assertEquals("/raw/a.txt", f.sourceKey)
        assertEquals(3, f.sampleIndex)
        assertEquals(0, VocabularyForm.fromJson(JSONObject().put("sampleIndex", 0).toString()).sampleIndex)
    }

    @Test fun customInputsRoundTrip() {
        val f = VocabularyForm.Form(sourceKey = "content://com.android.externalstorage.documents/tree/primary%3AIMA/document/primary%3AIMA%2Fraw%2Finput.txt", sampleIndex = 2)
        val o = JSONObject(VocabularyForm.toJson(f))
        assertEquals(f.sourceKey, o.getString("sourceKey"))
        assertEquals(2, o.getInt("sampleIndex"))
        assertEquals(f, VocabularyForm.fromJson(VocabularyForm.toJson(f)))
        val g = VocabularyForm.Form(sourceKey = "/storage/emulated/0/raw/input.txt", sampleIndex = 0)
        assertEquals(g, VocabularyForm.fromJson(VocabularyForm.toJson(g)))
    }

    @Test fun choicesAndLiveClamp() {
        assertEquals(listOf(8, 32, 64, 128), VocabularyForm.SAMPLE_MB)
        assertEquals(4, VocabularyForm.SAMPLE_MB.size)
        assertEquals(0, VocabularyForm.clamped(VocabularyForm.Form(sampleIndex = -5)).sampleIndex)
        assertEquals(3, VocabularyForm.clamped(VocabularyForm.Form(sampleIndex = 9)).sampleIndex)
        assertEquals(1, VocabularyForm.clamped(VocabularyForm.Form(sampleIndex = 1)).sampleIndex)
        val long = "y".repeat(VocabularyForm.MAX_KEY_LEN + 30)
        val c = VocabularyForm.clamped(VocabularyForm.Form(sourceKey = "  $long  ", sampleIndex = 2))
        assertEquals(VocabularyForm.MAX_KEY_LEN, c.sourceKey.length)
        assertEquals("y", c.sourceKey.take(1))
    }
}
