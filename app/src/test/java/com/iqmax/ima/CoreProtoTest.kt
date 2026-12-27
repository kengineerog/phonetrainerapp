package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Test
import java.math.BigDecimal
import java.util.Locale

/**
 * Host JNI tests of the v1.49.12 rate, budget and label rules in the Rust core
 * (`appcore/src/protoformat.rs`; the arm mask note is in `protoeval.rs`) through [CoreNative].
 * The Kotlin tables (`RATE_CHOICES`, `AUTO_BUDGETS`, the Custom budget limits,
 * `AUTO_BUDGET_PREF_KEYS`) are locked to the core rules here. The parity cases of the replaced
 * Kotlin rules live in `PrototypeTextTest`, which now calls the core through `PrototypeFormat`.
 */
class CoreProtoTest {
    /** The replaced Kotlin normalize rule (`SCALE_MIN` 0.0625, `SCALE_MAX` 16). */
    private fun oldNormalizeScale(scale: Double): Double =
        if (!scale.isFinite() || scale <= 0.0) 1.0 else scale.coerceIn(0.0625, 16.0)

    @Test fun specTablesMatchTheCoreRules() {
        assertEquals(listOf(1.0, 0.5, 0.25, 0.125, 2.0, 4.0), PrototypeFormat.RATE_CHOICES)
        PrototypeFormat.RATE_CHOICES.forEachIndexed { i, v -> assertEquals("choice $v", i, CoreNative.protoRateChoiceIndex(v)) }
        // A custom rate maps to the nearest offer; a tie keeps the earlier offer.
        assertEquals(2, CoreNative.protoRateChoiceIndex(0.3))
        assertEquals(4, CoreNative.protoRateChoiceIndex(3.0))
        assertEquals(1, CoreNative.protoRateChoiceIndex(0.375))
        assertEquals(0, CoreNative.protoRateChoiceIndex(0.0))
        assertEquals(0, CoreNative.protoRateChoiceIndex(Double.NaN))
        assertEquals(3, CoreNative.protoRateChoiceIndex(0.0625))
        assertEquals(5, CoreNative.protoRateChoiceIndex(16.0))
        assertEquals(PrototypeFormat.RATE_CHOICES, PrototypeFormat.RATE_CHOICES.map { CoreNative.protoRateScale(it) })
        assertEquals(listOf("Quick", "Standard", "Long"), PrototypeFormat.AUTO_BUDGETS.map { CoreNative.protoBudgetName(it.chunks) })
        PrototypeFormat.AUTO_BUDGETS.forEach { b ->
            assertEquals(b.name, CoreNative.protoBudgetName(b.chunks))
            assertEquals(b.rate, CoreNative.protoBudgetScale(b.chunks), 0.0)
            assertEquals(
                b.name + ": " + b.chunks + " chunks × 16 tokens (" +
                    String.format(Locale.US, "%,d", b.chunks * 16) + " tokens)",
                CoreNative.protoBudgetLabel(b.name, b.chunks, 16))
        }
        assertEquals(1.0, CoreNative.protoBudgetScale(127), 0.0)
        assertEquals(0.5, CoreNative.protoBudgetScale(128), 0.0)
        assertEquals(listOf("quick", "standard", "long", "custom"), PrototypeFormat.AUTO_BUDGET_PREF_KEYS)
        assertEquals(PrototypeFormat.AUTO_BUDGETS.size + 1, PrototypeFormat.AUTO_BUDGET_PREF_KEYS.size)
        for (i in 0..PrototypeFormat.AUTO_BUDGETS.size) {
            assertEquals("key $i", i, CoreNative.protoBudgetPrefIndex(CoreNative.protoBudgetPrefKey(i)))
            assertEquals("key text $i", PrototypeFormat.AUTO_BUDGET_PREF_KEYS[i], CoreNative.protoBudgetPrefKey(i))
        }
        assertEquals(-1, CoreNative.protoBudgetPrefIndex("unknown"))
        // The Custom budget limits of the Kotlin constants are the limits of the core rule.
        assertEquals(PrototypeFormat.CUSTOM_CHUNKS_MIN, CoreNative.protoClampCustomChunks(0))
        assertEquals(PrototypeFormat.CUSTOM_CHUNKS_MIN, CoreNative.protoClampCustomChunks(PrototypeFormat.CUSTOM_CHUNKS_MIN - 1))
        assertEquals(PrototypeFormat.CUSTOM_CHUNKS_MAX, CoreNative.protoClampCustomChunks(4097))
        assertEquals(PrototypeFormat.CUSTOM_CHUNKS_MAX, CoreNative.protoClampCustomChunks(PrototypeFormat.CUSTOM_CHUNKS_MAX + 1))
        // The engine range 0.0625..16: both limits are fixed points and the next value outside clamps.
        assertEquals(0.0625, CoreNative.protoRateScale(0.0625), 0.0)
        assertEquals(16.0, CoreNative.protoRateScale(16.0), 0.0)
        assertEquals(0.0625, CoreNative.protoRateScale(0.0624), 0.0)
        assertEquals(16.0, CoreNative.protoRateScale(16.001), 0.0)
        assertEquals(1.0, CoreNative.protoRateScale(-1.0), 0.0)
        assertEquals(1.0, CoreNative.protoRateScale(Double.NaN), 0.0)
    }

    @Test fun rateLabelMatchesBigDecimalForTheEngineRange() {
        val rates = listOf(0.0625, 0.1 + 0.2, 0.07000000000000001, 0.125, 0.25, 0.3, 0.3333333333333333, 0.375, 0.5, 0.7,
            1.0, 1.0000000000000002, 1.1, 1.5, 2.0, 3.0, 4.0, 10.0, 15.999999999999998, 16.0,
            0.0, -1.0, Double.NaN, Double.POSITIVE_INFINITY, 0.01, 100.0, 0.0624999, 16.0001)
        for (v in rates) {
            val want = BigDecimal.valueOf(oldNormalizeScale(v)).stripTrailingZeros().toPlainString()
            assertEquals("rate $v", want, CoreNative.protoRateLabel(v))
            assertEquals("note $v", if (oldNormalizeScale(v) == 1.0) "" else " · learning rate ×" + want, CoreNative.protoRateNote(v))
            assertEquals("choice $v", if (v == 1.0) "1.0× (default)" else want + "×", CoreNative.protoRateChoiceLabel(v))
            assertEquals("arm $v", if (v == 1.0) "×1.0 (default)" else "×" + want, CoreNative.protoRateArmLabel(v))
        }
        assertEquals("0.0625", CoreNative.protoRateLabel(0.0625))
        assertEquals("1", CoreNative.protoRateLabel(0.0))
        assertEquals("16", CoreNative.protoRateLabel(16.0))
    }

    @Test fun customChunksFromTypedMatchesKotlinParsing() {
        // The oracle: the replaced Kotlin rule (trim, toLongOrNull, digit-string fallback, clamp).
        fun old(typed: String?, lastValid: Int): Int {
            fun clamp(v: Int) = v.coerceIn(PrototypeFormat.CUSTOM_CHUNKS_MIN, PrototypeFormat.CUSTOM_CHUNKS_MAX)
            val t = typed?.trim() ?: return clamp(lastValid)
            if (t.isEmpty()) return clamp(lastValid)
            val n = t.toLongOrNull() ?: run {
                val negative = t.startsWith("-")
                val digits = if (negative || t.startsWith("+")) t.substring(1) else t
                if (digits.isEmpty() || !digits.all { it.isDigit() }) return clamp(lastValid)
                return if (negative) PrototypeFormat.CUSTOM_CHUNKS_MIN else PrototypeFormat.CUSTOM_CHUNKS_MAX
            }
            return when {
                n < PrototypeFormat.CUSTOM_CHUNKS_MIN -> PrototypeFormat.CUSTOM_CHUNKS_MIN
                n > PrototypeFormat.CUSTOM_CHUNKS_MAX -> PrototypeFormat.CUSTOM_CHUNKS_MAX
                else -> n.toInt()
            }
        }
        val texts = listOf("16", " 24 ", "0042", "0", "4097", "99999", "99999999999", "9223372036854775807",
            "9223372036854775808", "+9223372036854775807", "-9223372036854775808", "-9223372036854775809",
            "99999999999999999999999999", "+99999999999999999999", "-99999999999999999999", "+16", "-5", "-0",
            "-12a", "+", "-", "++5", "0x10", "", "   ", "abc", "12.5", "16 ", "\u00A016\t", "\u008516", "١٢٣",
            "１６", "-١٢", "١٢a", "\uD835\uDFCF", "\u00B2", "1 6", "16,0", "1_6", "4,096", "4096", "1", "4095")
        val lasts = listOf(0, 1, 24, 1024, 4096, 4097, 99999)
        for (t in texts) for (l in lasts) {
            assertEquals("typed '$t' last $l", old(t, l), CoreNative.protoCustomChunksFromTyped(t, l))
        }
        assertEquals(24, CoreNative.protoCustomChunksFromTyped(null, 24))
        assertEquals(1, CoreNative.protoCustomChunksFromTyped(null, 0))
        assertEquals(123, CoreNative.protoCustomChunksFromTyped("١٢٣", 1024))
        assertEquals(16, CoreNative.protoCustomChunksFromTyped("１６", 1024))
        assertEquals(1, CoreNative.protoCustomChunksFromTyped("-١٢", 1024))
    }
}
