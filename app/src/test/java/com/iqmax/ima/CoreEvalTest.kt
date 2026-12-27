package com.iqmax.ima

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/**
 * Host JNI tests of the v1.49.10 mask and evaluation rules in the Rust core (`protoeval.rs`)
 * through [CoreNative]. The replaced Kotlin rules are kept here as the parity oracle: the mask
 * rule, the uniform-reference label parsing (`idsFromLabel`), the org.json mask reads and the
 * reference choice of the held-out line (`unseenSummary`). The number text of that line stays
 * Kotlin `String.format`, so it is not part of the core. Since v1.49.11 `evalReference` returns
 * the value as a JNI `double`; the spec constants are locked to the core rules and the `ln`
 * text is compared with `Math.log` for every id from 2 to 256,000.
 */
class CoreEvalTest {
    private fun oldNormalizeMask(mask: Int): Int = if (mask in 2..256000) mask else 0

    private fun oldIdsFromLabel(label: String): Int {
        val digits = label.replace(",", "").replace(" ", "").trim()
        if (digits.isEmpty() || !digits.all { it.isDigit() }) return 0
        val n = digits.toIntOrNull() ?: return 0
        return oldNormalizeMask(n)
    }

    private fun oldReference(r: JSONObject): Pair<Double, String> {
        val label = r.optString("evalUniformLabel", "")
        val ids = oldIdsFromLabel(label)
        val stored = if (r.has("evalUniformNll")) r.optDouble("evalUniformNll", -1.0) else -1.0
        return when {
            ids > 0 -> Math.log(ids.toDouble()) to label
            stored > 0.0 && Math.abs(stored - PrototypeFormat.UNIFORM_NLL) < 5e-4 -> PrototypeFormat.UNIFORM_NLL to "256,000"
            stored > 0.0 -> stored to ""
            else -> PrototypeFormat.UNIFORM_NLL to "256,000"
        }
    }

    @Test fun maskRulesMatchTheReplacedKotlinRule() {
        for (m in listOf(Int.MIN_VALUE, -300000, -4, -1, 0, 1, 2, 3, 11262, 255999, 256000, 256001, Int.MAX_VALUE)) {
            assertEquals("mask $m", oldNormalizeMask(m), CoreNative.evalNormalizeMask(m))
        }
        assertEquals(11262, CoreNative.evalVocabMask(11262, 16))
        assertEquals(17, CoreNative.evalVocabMask(17, 16))
        assertEquals(0, CoreNative.evalVocabMask(16, 16))
        assertEquals(0, CoreNative.evalVocabMask(0, 16))
        assertEquals(0, CoreNative.evalVocabMask(256000, 16))
        assertEquals(0, CoreNative.evalVocabMask(300000, 16))
        assertEquals(255999, CoreNative.evalVocabMask(255999, 16))
    }

    @Test fun labelsFollowTheReplacedKotlinRule() {
        for (m in listOf(Int.MIN_VALUE, -1, 0, 1, 2, 999, 1000, 11262, 99999, 100000, 255999, 256000, 300000, Int.MAX_VALUE)) {
            val want = if (oldNormalizeMask(m) > 0) String.format(Locale.US, "%,d", m) else "256,000"
            assertEquals("label $m", want, CoreNative.evalVocabLabel(m))
            assertEquals("ids ${CoreNative.evalVocabLabel(m)}", oldIdsFromLabel(CoreNative.evalVocabLabel(m)), CoreNative.evalIdsFromLabel(CoreNative.evalVocabLabel(m)))
        }
        assertEquals("11,262", CoreNative.evalVocabLabel(11262))
        assertEquals("256,000", CoreNative.evalVocabLabel(0))
        assertEquals("2", CoreNative.evalVocabLabel(2))
    }

    @Test fun idsFromLabelMatchesKotlinForEveryBmpCharacter() {
        for (c in 0..0xFFFF) {
            val label = "1" + c.toChar() + "2"
            assertEquals("U+" + Integer.toHexString(c), oldIdsFromLabel(label), CoreNative.evalIdsFromLabel(label))
        }
        val labels = listOf("", " ", ",", "11,262", "11 262", " 11,262 ", "\u00A011,262\t", "\u200711,262\u202F",
            "\u008511,262", "011262", "2", "1", "0", "256,000", "256000", "300,000", "255,999",
            "2147483647", "2147483648", "99999999999999999999", "-11262", "+11262", "11.262", "n/a",
            "\u0661\u0661\u0662\u0666\u0662", "\uFF11\uFF11\uFF12\uFF16\uFF12", "\u0967\u0968",
            "\uD835\uDFCF", "\u00B2", "\u06F1\u06F2", "12,34", "1,2,3,4")
        for (l in labels) assertEquals("label '$l'", oldIdsFromLabel(l), CoreNative.evalIdsFromLabel(l))
    }

    @Test fun jsonMasksFollowOrgJsonReaders() {
        val lossJson = listOf("""{"vocabLossMask":11262}""", """{"vocabLossMask":2}""", """{"vocabLossMask":256000}""",
            """{"vocabLossMask":1}""", """{"vocabLossMask":-4}""", """{"vocabLossMask":300000}""",
            """{"vocabLossMask":"11262"}""", """{"vocabLossMask":11262.9}""", """{"vocabLossMask":true}""",
            """{"vocabLossMask":null}""", "{}", "not json", "[1]", "")
        for (j in lossJson) {
            val want = runCatching { oldNormalizeMask(JSONObject(j).optInt("vocabLossMask", 0)) }.getOrDefault(0)
            assertEquals(j, want, CoreNative.evalLossMask(j))
        }
        val evalJson = listOf("""{"ok":true,"vocabMaskHi":11262}""", """{"ok":"TRUE","vocabMaskHi":"11262"}""",
            """{"ok":"true","vocabMaskHi":300000}""", """{"ok":false,"vocabMaskHi":11262}""",
            """{"vocabMaskHi":11262}""", """{"ok":"yes","vocabMaskHi":11262}""", """{"ok":true}""",
            """{"ok":true,"vocabMaskHi":1}""", "not json", "[]")
        for (j in evalJson) {
            val want = runCatching {
                val e = JSONObject(j)
                if (e.optBoolean("ok")) oldNormalizeMask(e.optInt("vocabMaskHi", 0)) else 0
            }.getOrDefault(0)
            assertEquals(j, want, CoreNative.evalMask(j))
        }
    }

    @Test fun referenceChoiceMatchesTheReplacedKotlinRule() {
        val cases = listOf(
            JSONObject().put("evalUniformLabel", "11,262"),
            JSONObject().put("evalUniformLabel", "256,000"),
            JSONObject().put("evalUniformLabel", "n/a").put("evalUniformNll", PrototypeFormat.UNIFORM_NLL),
            JSONObject().put("evalUniformLabel", "n/a").put("evalUniformNll", 12.4529),
            JSONObject().put("evalUniformLabel", "n/a").put("evalUniformNll", 12.452),
            JSONObject().put("evalUniformNll", 9.5),
            JSONObject(),
            JSONObject().put("evalUniformLabel", "11 262"),
            JSONObject().put("evalUniformLabel", " 256,000 "),
            JSONObject().put("evalUniformLabel", "256000"),
            JSONObject().put("evalUniformLabel", 11262),
            JSONObject().put("evalUniformLabel", JSONObject.NULL).put("evalUniformNll", 12.4529),
            JSONObject().put("evalUniformLabel", JSONObject.NULL).put("evalUniformNll", 12.452),
            JSONObject().put("evalUniformNll", "1e400"),
            JSONObject().put("evalUniformNll", -3.0),
            JSONObject().put("evalUniformNll", 0.0),
            JSONObject().put("evalUniformLabel", "1").put("evalUniformNll", 0.0),
            JSONObject().put("evalUniformNll", true),
            JSONObject().put("evalUniformLabel", "٣٣٣٣"), // Arabic-Indic 3333
            JSONObject().put("evalUniformLabel", "2147483648"),
        )
        for (r in cases) {
            val want = oldReference(r)
            val got = CoreNative.evalReference(r.toString())!!
            assertEquals(r.toString(), want.second, got.second)
            assertEquals(r.toString(), want.first, got.first, 1e-9)
        }
        // An invalid result text counts as an empty result: the full-head reference.
        for (bad in listOf("not json", "[1]", "", "null")) {
            val got = CoreNative.evalReference(bad)!!
            assertEquals(PrototypeFormat.UNIFORM_NLL, got.first, 0.0)
            assertEquals("256,000", got.second)
        }
        // The uniform value travels as exact f64 bits: ln(11262) round-trips bit for bit.
        val a = CoreNative.evalReference("""{"evalUniformLabel":"11,262"}""")!!
        assertEquals(Math.log(11262.0).toBits(), a.first.toBits())
        // The held-out line still formats through the platform Formatter with the core reference.
        val r = JSONObject().put("evalNll", 9.051).put("evalTokens", 128).put("evalUniformLabel", "11,262")
        assertEquals("NLL 9.051 (13.06 bits/token) on 128 tokens after the trained part · " +
            "uniform reference 9.329 (ln 11,262)", PrototypeFormat.unseenSummary(r))
    }

    @Test fun specConstantsMatchTheCoreRules() {
        assertEquals(PrototypeFormat.VOCAB_SIZE, CoreNative.evalNormalizeMask(PrototypeFormat.VOCAB_SIZE))
        assertEquals(PrototypeFormat.MASK_MIN, CoreNative.evalNormalizeMask(PrototypeFormat.MASK_MIN))
        assertEquals(0, CoreNative.evalNormalizeMask(PrototypeFormat.MASK_MIN - 1))
        assertEquals(0, CoreNative.evalNormalizeMask(PrototypeFormat.VOCAB_SIZE + 1))
        assertEquals(PrototypeFormat.VOCAB_LABEL, CoreNative.evalVocabLabel(0))
        assertEquals(PrototypeFormat.VOCAB_SIZE, CoreNative.evalIdsFromLabel(PrototypeFormat.VOCAB_LABEL))
        assertEquals(PrototypeFormat.VOCAB_SIZE - 1, CoreNative.evalVocabMask(PrototypeFormat.VOCAB_SIZE - 1, 16))
        assertEquals(0, CoreNative.evalVocabMask(PrototypeFormat.VOCAB_SIZE, 16))
        val ref = CoreNative.evalReference("{}")!!
        assertEquals(PrototypeFormat.UNIFORM_NLL.toBits(), ref.first.toBits())
        assertEquals(Math.log(PrototypeFormat.VOCAB_SIZE.toDouble()).toBits(), ref.first.toBits())
        assertEquals(PrototypeFormat.VOCAB_LABEL, ref.second)
    }

    @Test fun uniformReferenceFormatsLikeMathLogForEveryId() {
        for (id in 2..256000) {
            val got = CoreNative.evalReference("""{"evalUniformLabel":"$id"}""")!!
            assertEquals("label $id", id.toString(), got.second)
            assertEquals("ln text $id", String.format(Locale.US, "%.3f", Math.log(id.toDouble())),
                String.format(Locale.US, "%.3f", got.first))
            if (id % 4096 == 0) assertEquals("ids $id", id, CoreNative.evalIdsFromLabel(got.second))
        }
    }
}
