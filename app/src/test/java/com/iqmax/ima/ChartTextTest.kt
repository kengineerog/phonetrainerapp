package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host tests of the screen-reader text of the charts ([ChartText], v1.49.35): the
 * `contentDescription` that [LineChartView] and [BarHistView] set for TalkBack. The views draw
 * their numbers on a canvas, which a screen reader cannot read. The tests pin the words and the
 * numbers of both helpers: the line summary (points, last, min, max, 1 point, no data yet, the
 * `Line chart` fallback title), the bar rows (label, count, rounded share, the index fallback
 * label, a zero total), and the `Histogram` fallback title. `germanDefaultLocaleKeepsDotDecimals`
 * sets `Locale.GERMANY` (restored in `finally`) and checks that the text still uses the dot
 * decimal, like the other screen numbers since v1.49.34.
 */
class ChartTextTest {
    @Test
    fun lineWithDataNamesPointsLastMinMax() {
        assertEquals("loss next-token: 3 points, last 9.100, min 9.000, max 9.200",
            ChartText.line("loss next-token", listOf(9.2f, 9.0f, 9.1f)))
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
    fun barsRoundSharesUseTheIndexAsFallbackLabelAndHandleAZeroTotal() {
        assertEquals("ACL scope distribution: word: 1 (33%), 1: 2 (67%)",
            ChartText.bars("ACL scope distribution", listOf("word"), intArrayOf(1, 2)))
        assertEquals("ACL scope distribution: word: 0 (0%), 1: 0 (0%)",
            ChartText.bars("ACL scope distribution", listOf("word"), intArrayOf(0, 0)))
        assertEquals("Histogram: no data yet", ChartText.bars("", emptyList(), IntArray(0)))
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
