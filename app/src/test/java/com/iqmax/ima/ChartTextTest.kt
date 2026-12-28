package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host tests of the screen-reader text of the charts ([ChartText], v1.49.35): the
 * `contentDescription` that [LineChartView] and [BarHistView] set for TalkBack. The views draw
 * their numbers on a canvas, which a screen reader cannot read. The tests pin the words and the
 * numbers of both helpers: the line summary (points, last, min, max, 1 point, no data yet, the
 * `Line chart` fallback title), the bar rows (label, count, rounded share, the index fallback
 * label, the `Histogram` fallback title), and `germanDefaultLocaleKeepsDotDecimals` sets
 * `Locale.GERMANY` (restored in `finally`) and checks that the text still uses the dot decimal.
 * Since v1.49.36 (6th and 7th tests): `rowTextIsOneRuleForDrawingAndDescription` checks the
 * shared row text ([ChartText.rowLabel], [ChartText.rowValue] and [ChartText.row]) the view
 * draws with, and that `bars()` is the joined `row()` texts; the zero total reads `no data yet`
 * (the five zeros before a run); `lineWithNonFiniteValueSaysSo` checks the `not a finite value`
 * text for NaN and infinite values. Since v1.49.37 (8th and 9th tests):
 * `lineStateTellsEmptyNonFiniteAndData` and `zeroTotalHistogramHasNoBarsToDraw` pin the rules
 * the views draw with ([ChartText.lineState] since v1.49.38, [ChartText.total] /
 * [ChartText.hasBars]) and the shared words and title ([ChartText.NO_DATA],
 * [ChartText.NOT_FINITE], [ChartText.LOSS_NEXT_TITLE]). (The views themselves need the Android
 * canvas, so the host test pins the text and rules they call, not their drawing calls.)
 */
class ChartTextTest {
    @Test
    fun lineWithDataNamesPointsLastMinMax() {
        assertEquals("next-token loss per chunk: 3 points, last 9.100, min 9.000, max 9.200",
            ChartText.line(ChartText.LOSS_NEXT_TITLE, listOf(9.2f, 9.0f, 9.1f)))
    }

    @Test
    fun lineWithOnePointOrNoData() {
        assertEquals("loss EMA: 1 point, 15.412", ChartText.line("loss EMA", listOf(15.412f)))
        assertEquals("loss EMA: no data yet", ChartText.line("loss EMA", emptyList()))
        assertEquals("Line chart: no data yet", ChartText.line("", emptyList()))
    }

    @Test
    fun barsNameEveryRowWithCountAndShare() {
        assertEquals(
            "Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 512 (100%), 2 cycles: 0 (0%), " +
                "3 cycles: 0 (0%), 4 cycles: 0 (0%)",
            ChartText.bars("Recurrent depth distribution",
                listOf("fixed/0", "1 cycle", "2 cycles", "3 cycles", "4 cycles"), intArrayOf(0, 512, 0, 0, 0)))
    }

    @Test
    fun barsRoundSharesUseTheIndexAsFallbackLabelAndTreatAZeroTotalAsNoData() {
        assertEquals("ACL scope distribution: word: 1 (33%), 1: 2 (67%)",
            ChartText.bars("ACL scope distribution", listOf("word"), intArrayOf(1, 2)))
        assertEquals("ACL scope distribution: no data yet",
            ChartText.bars("ACL scope distribution", listOf("word"), intArrayOf(0, 0)))
        assertEquals("Histogram: no data yet", ChartText.bars("", emptyList(), IntArray(0)))
    }

    @Test
    fun rowTextIsOneRuleForDrawingAndDescription() {
        assertEquals("1 cycle", ChartText.rowLabel(listOf("fixed/0", "1 cycle"), 1))
        assertEquals("4", ChartText.rowLabel(listOf("fixed/0", "1 cycle"), 4))
        assertEquals("512 (100%)", ChartText.rowValue(512, 512))
        assertEquals("1 (33%)", ChartText.rowValue(1, 3))
        assertEquals("193 (39%)", ChartText.rowValue(193, 497))
        assertEquals("0 (0%)", ChartText.rowValue(0, 0))
        val labels = listOf("fixed/0", "1 cycle", "2 cycles")
        val values = intArrayOf(0, 512, 48)
        assertEquals("1 cycle: 512 (91%)", ChartText.row(labels, 1, 512, 560))
        assertEquals(ChartText.bars("Depth", labels, values),
            "Depth: " + (0 until values.size).joinToString(", ") { i -> ChartText.row(labels, i, values[i], 560) })
    }

    @Test
    fun lineWithNonFiniteValueSaysSo() {
        assertEquals("loss EMA: 3 points, not a finite value",
            ChartText.line("loss EMA", listOf(9.0f, Float.NaN, 9.2f)))
        assertEquals("loss EMA: 1 point, not a finite value", ChartText.line("loss EMA", listOf(Float.NaN)))
        assertEquals("loss EMA: 2 points, not a finite value",
            ChartText.line("loss EMA", listOf(9.0f, Float.POSITIVE_INFINITY)))
        assertEquals("Line chart: 2 points, not a finite value",
            ChartText.line("", listOf(Float.NEGATIVE_INFINITY, 9.0f)))
    }

    @Test
    fun lineStateTellsEmptyNonFiniteAndData() {
        assertEquals(ChartText.LineState.EMPTY, ChartText.lineState(emptyList()))
        assertEquals(ChartText.LineState.DATA, ChartText.lineState(listOf(9.0f, 9.2f)))
        assertEquals(ChartText.LineState.DATA, ChartText.lineState(listOf(9.0f)))
        assertEquals(ChartText.LineState.NOT_FINITE, ChartText.lineState(listOf(9.0f, Float.NaN)))
        assertEquals(ChartText.LineState.NOT_FINITE, ChartText.lineState(listOf(Float.NaN)))
        assertEquals(ChartText.LineState.NOT_FINITE, ChartText.lineState(listOf(9.0f, Float.POSITIVE_INFINITY)))
        assertEquals(ChartText.LineState.NOT_FINITE, ChartText.lineState(listOf(Float.NEGATIVE_INFINITY, 9.0f)))
        assertEquals(3, ChartText.LineState.values().size)
    }

    @Test
    fun zeroTotalHistogramHasNoBarsToDraw() {
        assertEquals(0, ChartText.total(IntArray(5)))
        assertEquals(0, ChartText.total(IntArray(0)))
        assertEquals(1, ChartText.total(intArrayOf(0, 1, 0)))
        assertFalse(ChartText.hasBars(ChartText.total(IntArray(5))))
        assertFalse(ChartText.hasBars(ChartText.total(IntArray(0))))
        assertFalse(ChartText.hasBars(0))
        assertTrue(ChartText.hasBars(ChartText.total(intArrayOf(0, 1, 0))))
        assertTrue(ChartText.hasBars(1))
        assertEquals("no data yet", ChartText.NO_DATA)
        assertEquals("not a finite value", ChartText.NOT_FINITE)
        assertEquals("next-token loss per chunk", ChartText.LOSS_NEXT_TITLE)
        assertEquals("Depth: no data yet", ChartText.bars("Depth", listOf("a", "b"), intArrayOf(0, 0)))
        assertEquals("next-token loss per chunk: no data yet", ChartText.line(ChartText.LOSS_NEXT_TITLE, emptyList()))
        assertEquals("next-token loss per chunk: 2 points, not a finite value",
            ChartText.line(ChartText.LOSS_NEXT_TITLE, listOf(9.0f, Float.NaN)))
    }

    @Test
    fun germanDefaultLocaleKeepsDotDecimals() {
        val old = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            assertEquals("loss EMA: 2 points, last 15.412, min 14.950, max 15.412",
                ChartText.line("loss EMA", listOf(14.95f, 15.412f)))
            assertEquals("ACL scope distribution: word: 1 (33%), 1: 2 (67%)",
                ChartText.bars("ACL scope distribution", listOf("word"), intArrayOf(1, 2)))
        } finally {
            java.util.Locale.setDefault(old)
        }
    }
}
