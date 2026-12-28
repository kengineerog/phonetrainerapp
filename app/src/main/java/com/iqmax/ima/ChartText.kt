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
 * - [bars]: `<title>: fixed/0: 0 (0%), 1 cycle: 512 (100%), …` — each row is [rowLabel] and
 *   [rowValue], the same two helpers [BarHistView] draws with (one owner of the row text since
 *   v1.49.36). An empty array, or a total of 0 (the five zeros every histogram holds before a
 *   run), reads `<title>: no data yet` (since v1.49.36; before, ten `0 (0%)` rows). An empty
 *   title reads `Histogram: …`.
 *
 * Pure functions (no Android types), so `ChartTextTest` runs them on the host JVM.
 */
object ChartText {
    private const val NOT_FINITE = "not a finite value"

    /** Screen-reader text of a line chart: [name], then the series summary or `no data yet`. */
    fun line(name: String, series: List<Float>): String {
        val title = name.ifEmpty { "Line chart" }
        if (series.isEmpty()) return "$title: no data yet"
        val n = series.size
        if (series.any { !it.isFinite() }) return "$title: $n ${if (n == 1) "point" else "points"}, $NOT_FINITE"
        if (n == 1) return "$title: 1 point, " + fmtUs("%.3f", series[0])
        val mn = series.minOrNull()!!
        val mx = series.maxOrNull()!!
        return "$title: $n points, last ${fmtUs("%.3f", series.last())}, " +
            "min ${fmtUs("%.3f", mn)}, max ${fmtUs("%.3f", mx)}"
    }

    /** Screen-reader text of a bar histogram: [name], then `label: count (share%)` per row. */
    fun bars(name: String, labels: List<String>, values: IntArray): String {
        val title = name.ifEmpty { "Histogram" }
        val total = values.sum()
        if (total <= 0) return "$title: no data yet"
        val rows = (0 until values.size).joinToString(", ") { i ->
            rowLabel(labels, i) + ": " + rowValue(values[i], total)
        }
        return "$title: $rows"
    }

    /** Label of histogram row [i]: its entry in [labels], or the index as text, like the drawing. */
    fun rowLabel(labels: List<String>, i: Int): String = labels.getOrElse(i) { "$i" }

    /** Value text of a histogram row: `count (share%)`, the drawn `%d (%.0f%%)` in `Locale.US`. */
    fun rowValue(count: Int, total: Int): String =
        fmtUs("%d (%.0f%%)", count, count.toFloat() / total.coerceAtLeast(1) * 100)
}
