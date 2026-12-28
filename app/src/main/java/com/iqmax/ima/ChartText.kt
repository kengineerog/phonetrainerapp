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
 *   the data values). An empty title reads `Line chart: …`.
 * - [bars]: `<title>: fixed/0: 0 (0%), 1 cycle: 512 (100%), …` — each row as the view draws
 *   it: the label (the index when the label list is shorter), the count and the rounded share
 *   of the total (`%d (%.0f%%)` in [BarHistView]; a zero total counts as 1, so every share
 *   reads 0%). An empty title reads `Histogram: …`.
 *
 * Pure functions (no Android types), so `ChartTextTest` runs them on the host JVM.
 */
object ChartText {
    /** Screen-reader text of a line chart: [name], then the series summary or `no data yet`. */
    fun line(name: String, series: List<Float>): String {
        val title = name.ifEmpty { "Line chart" }
        if (series.isEmpty()) return "$title: no data yet"
        if (series.size == 1) return "$title: 1 point, " + fmtUs("%.3f", series[0])
        val mn = series.minOrNull() ?: series[0]
        val mx = series.maxOrNull() ?: series[0]
        return "$title: ${series.size} points, last ${fmtUs("%.3f", series.last())}, " +
            "min ${fmtUs("%.3f", mn)}, max ${fmtUs("%.3f", mx)}"
    }

    /** Screen-reader text of a bar histogram: [name], then `label: count (share%)` per row. */
    fun bars(name: String, labels: List<String>, values: IntArray): String {
        val title = name.ifEmpty { "Histogram" }
        if (values.isEmpty()) return "$title: no data yet"
        val total = values.sum().coerceAtLeast(1)
        val rows = (0 until values.size).joinToString(", ") { i ->
            labels.getOrElse(i) { "$i" } + ": " +
                fmtUs("%d (%.0f%%)", values[i], values[i].toFloat() / total * 100)
        }
        return "$title: $rows"
    }
}
