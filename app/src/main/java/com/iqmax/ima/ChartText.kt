package com.iqmax.ima

/**
 * Screen-reader text for the chart views [LineChartView] and [BarHistView] (v1.49.35): the
 * views set it as their `contentDescription` from the same fields they draw, so TalkBack can
 * read the loss curves and the depth/scope histograms. Before, both views drew their text on a
 * canvas and no view in the app had a content description: TalkBack read nothing for the six
 * charts (Dashboard 1, Training 4, Experiments 1).
 *
 * Numbers use [fmtUs] (`Locale.US`), like the rest of the screen text since v1.49.34.
 *
 * - [line]: `<title>: no data yet`, `<title>: 1 point, 9.081`, or
 *   `<title>: 32 points, last 9.081, min 8.950, max 9.512` (the point count, the last value and
 *   the minimum and maximum of the series, 3 decimals like the drawn axis labels of
 *   [LineChartView]; the drawing pads a flat series by ±0.5 for the plot, the description names
 *   the data values). A NaN or infinite value anywhere in the series reads
 *   `<title>: N points, not a finite value` (since v1.49.36): the text gives no number for it.
 *   An empty title reads `Line chart: …`.
 *
 * Since v1.49.37 the drawing uses the same rules: [LineChartView.onDraw] draws [NO_DATA] for an
 * empty series and [NOT_FINITE] when [allFinite] is false (before, a NaN series got NaN axis
 * labels); [BarHistView.onDraw] draws [NO_DATA] when [hasBars] is false (before, ten `0 (0%)`
 * rows). [LOSS_NEXT_TITLE] is the one name of the next-token loss series on the Dashboard, the
 * Training tab and the Experiments tab.
 * - [bars]: `<title>: fixed/0: 0 (0%), 1 cycle: 512 (100%), …` — each row is [row] (label,
 *   colon, [rowValue]). [BarHistView] draws the same [rowLabel] and [rowValue] text in two
 *   columns (one owner of the row text since v1.49.36). An empty array, or a total of 0 (the
 *   five zeros every histogram holds before a run), reads `<title>: no data yet` (since
 *   v1.49.36; before, ten `0 (0%)` rows). An empty title reads `Histogram: …`.
 *
 * Pure functions (no Android types), so `ChartTextTest` runs them on the host JVM.
 */
object ChartText {
    /** Words for a chart with nothing to show: spoken and drawn (v1.49.36 text, v1.49.37 drawing). */
    const val NO_DATA = "no data yet"

    /** Words for a line series with a NaN or infinite value: spoken and drawn (v1.49.37 drawing). */
    const val NOT_FINITE = "not a finite value"

    /** The one name of the next-token loss series: Dashboard, Training and Experiments (v1.49.37). */
    const val LOSS_NEXT_TITLE = "next-token loss per chunk"

    /** True when every value of [series] is finite; true for an empty list (check emptiness first).
     * [line] and [LineChartView.onDraw] both use this rule. */
    fun allFinite(series: List<Float>): Boolean = series.all { it.isFinite() }

    /** True when a histogram has rows to draw: values are present and their total is above 0.
     * [bars] and [BarHistView.onDraw] both use this rule; anything else reads [NO_DATA]. */
    fun hasBars(values: IntArray): Boolean = values.isNotEmpty() && values.sum() > 0

    /** Screen-reader text of a line chart: [name], then the series summary or `no data yet`. */
    fun line(name: String, series: List<Float>): String {
        val title = name.ifEmpty { "Line chart" }
        if (series.isEmpty()) return "$title: $NO_DATA"
        val n = series.size
        if (!allFinite(series)) return "$title: $n ${if (n == 1) "point" else "points"}, $NOT_FINITE"
        if (n == 1) return "$title: 1 point, " + fmtUs("%.3f", series[0])
        val mn = series.min()
        val mx = series.max()
        return "$title: $n points, last ${fmtUs("%.3f", series.last())}, " +
            "min ${fmtUs("%.3f", mn)}, max ${fmtUs("%.3f", mx)}"
    }

    /** Screen-reader text of a bar histogram: [name], then `label: count (share%)` per row. */
    fun bars(name: String, labels: List<String>, values: IntArray): String {
        val title = name.ifEmpty { "Histogram" }
        if (!hasBars(values)) return "$title: $NO_DATA"
        val total = values.sum()
        val rows = (0 until values.size).joinToString(", ") { i -> row(labels, i, values[i], total) }
        return "$title: $rows"
    }

    /** Label of histogram row [i]: its entry in [labels], or the index as text, like the drawing. */
    fun rowLabel(labels: List<String>, i: Int): String = labels.getOrElse(i) { "$i" }

    /** Text of histogram row [i]: `label: count (share%)`, built from [rowLabel] and [rowValue]. */
    fun row(labels: List<String>, i: Int, count: Int, total: Int): String =
        rowLabel(labels, i) + ": " + rowValue(count, total)

    /** Value text of a histogram row: `count (share%)`, the drawn `%d (%.0f%%)` in `Locale.US`.
     * A total of 0 is treated as 1, like the drawing ([BarHistView] divides by `coerceAtLeast(1)`). */
    fun rowValue(count: Int, total: Int): String =
        fmtUs("%d (%.0f%%)", count, count.toFloat() / total.coerceAtLeast(1) * 100)
}
