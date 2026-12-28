package com.iqmax.ima

/**
 * Rules and text for the chart views [LineChartView] and [BarHistView]. Since v1.49.35 the views
 * set [LineChartView.contentDescription] to the text summary of [line] and [bars], so TalkBack
 * can read the loss curves and the depth/scope histograms. Since v1.49.37 the drawing and the
 * description use the same words and rules; since v1.49.38 the state decision is one owner too:
 * [lineState] tells an empty series, a non-finite series and a plot apart for both [line] and
 * `LineChartView.onDraw`, and [total] / [hasBars] tell a zero-total histogram from a real one
 * for both [bars] and `BarHistView.onDraw`.
 *
 * Numbers use [fmtUs] (`Locale.US`), like the rest of the screen text since v1.49.34.
 *
 * - [line]: `<title>: no data yet`, `<title>: 1 point, 9.081`, or
 *   `<title>: 32 points, last 9.081, min 8.950, max 9.512` (the point count, the last value and
 *   the minimum and maximum of the series, 3 decimals like the drawn axis labels of
 *   [LineChartView]; the drawing pads a flat series by ±0.5 for the plot, the description names
 *   the data values). A NaN or infinite value anywhere in the series reads
 *   `<title>: N points, not a finite value` (since v1.49.36): the text gives no number for it.
 *   An empty title reads `Line chart: …`. [LineChartView] draws `no data yet` or
 *   `not a finite value` in those two states and its [LineChartView.title] in the corner in
 *   every state (since v1.49.38; before, an empty or non-finite chart drew no title).
 * - [bars]: `<title>: fixed/0: 0 (0%), 1 cycle: 512 (100%), …` — each row is [row] (label,
 *   colon, [rowValue]). [BarHistView] draws the same [rowLabel] and [rowValue] text in two
 *   columns (one owner of the row text since v1.49.36). An empty array, or a total of 0 (the
 *   five zeros every histogram holds before a run), reads `<title>: no data yet` (since
 *   v1.49.36) and draws `no data yet` (since v1.49.37). An empty title reads `Histogram: …`.
 *
 * [LOSS_NEXT_TITLE] is the one name of the next-token loss series on the Dashboard, the Training
 * tab and the Experiments tab (since v1.49.37).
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

    /** What a line chart draws and says for a series (v1.49.38). */
    enum class LineState { EMPTY, NOT_FINITE, DATA }

    /** State of [series]: [LineState.EMPTY] when it is empty, [LineState.NOT_FINITE] when any value
     *  is NaN or infinite, else [LineState.DATA] (a plot). [line] and [LineChartView.onDraw] both
     *  use this rule. */
    fun lineState(series: List<Float>): LineState = when {
        series.isEmpty() -> LineState.EMPTY
        series.any { !it.isFinite() } -> LineState.NOT_FINITE
        else -> LineState.DATA
    }

    /** Sum of the histogram [values]: the total [bars] and [BarHistView.onDraw] use (v1.49.38). */
    fun total(values: IntArray): Int = values.sum()

    /** True when a histogram has rows to draw: its [total] is above 0 (an empty array totals 0).
     *  [bars] and [BarHistView.onDraw] both use this rule; anything else reads [NO_DATA]. */
    fun hasBars(total: Int): Boolean = total > 0

    /** Screen-reader text of a line chart: [name], then the series summary or `no data yet`. */
    fun line(name: String, series: List<Float>): String {
        val title = name.ifEmpty { "Line chart" }
        return when (lineState(series)) {
            LineState.EMPTY -> "$title: $NO_DATA"
            LineState.NOT_FINITE -> {
                val n = series.size
                "$title: $n ${if (n == 1) "point" else "points"}, $NOT_FINITE"
            }
            LineState.DATA ->
                if (series.size == 1) "$title: 1 point, " + fmtUs("%.3f", series[0])
                else "$title: ${series.size} points, last ${fmtUs("%.3f", series.last())}, " +
                    "min ${fmtUs("%.3f", series.min())}, max ${fmtUs("%.3f", series.max())}"
        }
    }

    /** Screen-reader text of a bar histogram: [name], then `label: count (share%)` per row. */
    fun bars(name: String, labels: List<String>, values: IntArray): String {
        val title = name.ifEmpty { "Histogram" }
        val total = total(values)
        if (!hasBars(total)) return "$title: $NO_DATA"
        val rows = (0 until values.size).joinToString(", ") { i -> row(labels, i, values[i], total) }
        return "$title: $rows"
    }

    /** Label of histogram row [i]: its entry in [labels], or the index as text, like the drawing. */
    fun rowLabel(labels: List<String>, i: Int): String = labels.getOrElse(i) { "$i" }

    /** Text of histogram row [i]: `label: count (share%)`, built from [rowLabel] and [rowValue]. */
    fun row(labels: List<String>, i: Int, count: Int, total: Int): String =
        rowLabel(labels, i) + ": " + rowValue(count, total)

    /** Value text of a histogram row: `count (share%)`, the drawn `%d (%.0f%%)` in `Locale.US`.
     * A total of 0 is treated as 1, so a direct call stays safe (the views only draw rows when
     * [hasBars] is true, where the total is above 0). */
    fun rowValue(count: Int, total: Int): String =
        fmtUs("%d (%.0f%%)", count, count.toFloat() / total.coerceAtLeast(1) * 100)
}
