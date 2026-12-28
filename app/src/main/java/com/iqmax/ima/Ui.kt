package com.iqmax.ima

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import java.util.Locale

object Palette {
    val bg = Color.parseColor("#0B0F14")
    val card = Color.parseColor("#121821")
    val cardStroke = Color.parseColor("#1F2A37")
    val text = Color.parseColor("#E6EDF3")
    val dim = Color.parseColor("#8B98A9")
    val accent = Color.parseColor("#34D399")
    val accentDim = Color.parseColor("#1E3A34")
    val warn = Color.parseColor("#F59E0B")
    val danger = Color.parseColor("#EF4444")
    val blue = Color.parseColor("#60A5FA")
    val blueDim = Color.parseColor("#1E2A3D")
    val purple = Color.parseColor("#A78BFA")
    val warnDim = Color.parseColor("#3A2E12")
    val dangerDim = Color.parseColor("#3A1A1A")
    val chip = Color.parseColor("#1B2430")
    val sampleBg = Color.parseColor("#0E1A16")
}

fun Context.dp(v: Float): Int = (v * resources.displayMetrics.density + 0.5f).toInt()

fun Context.panel(stroke: Int = Palette.cardStroke, fill: Int = Palette.card, radius: Float = 10f): GradientDrawable =
    GradientDrawable().apply {
        cornerRadius = dp(radius).toFloat()
        setColor(fill)
        setStroke(dp(1f), stroke)
    }

/** Rounded status chip (colored label on a tinted pill). */
fun Context.chip(text: String, fg: Int, bg: Int): TextView =
    label(text, 10.5f, fg, bold = true).apply {
        letterSpacing = 0.08f
        setPadding(dp(9f), dp(3f), dp(9f), dp(3f))
        background = GradientDrawable().apply {
            cornerRadius = dp(10f).toFloat()
            setColor(bg)
        }
    }

fun setChip(tv: TextView, text: String, fg: Int, bg: Int) {
    tv.text = text
    tv.setTextColor(fg)
    tv.background = GradientDrawable().apply {
        cornerRadius = tv.context.dp(10f).toFloat()
        setColor(bg)
    }
}

fun Context.progressBar(color: Int = Palette.accent): android.widget.ProgressBar =
    android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 1000
        progressTintList = android.content.res.ColorStateList.valueOf(color)
        progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Palette.cardStroke)
    }

fun Context.label(text: String, size: Float = 13f, color: Int = Palette.text, mono: Boolean = false, bold: Boolean = false): TextView =
    TextView(this).apply {
        this.text = text
        textSize = size
        setTextColor(color)
        typeface = if (mono) Typeface.MONOSPACE else if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        setLineSpacing(0f, 1.15f)
    }

fun Context.button(text: String, primary: Boolean = false, onClick: () -> Unit): Button =
    Button(this).apply {
        this.text = text
        isAllCaps = false
        textSize = 13f
        setTextColor(if (primary) Color.parseColor("#052E22") else Palette.text)
        background = GradientDrawable().apply {
            cornerRadius = dp(8f).toFloat()
            setColor(if (primary) Palette.accent else Color.parseColor("#1B2430"))
            setStroke(dp(1f), if (primary) Palette.accent else Palette.cardStroke)
        }
        setPadding(dp(12f), dp(6f), dp(12f), dp(6f))
        minHeight = dp(38f)
        minimumHeight = dp(38f)
        setOnClickListener { onClick() }
    }

fun Context.edit(text: String = "", hintText: String = "", numeric: Boolean = false, mono: Boolean = true): EditText =
    EditText(this).apply {
        this.setText(text)
        this.hint = hintText
        textSize = 13f
        setTextColor(Palette.text)
        setHintTextColor(Palette.dim)
        typeface = if (mono) Typeface.MONOSPACE else Typeface.DEFAULT
        background = panel()
        setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
        if (numeric) inputType = InputType.TYPE_CLASS_NUMBER
    }

fun Context.row(vararg views: View): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        for (v in views) {
            addView(v, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6f)
            })
        }
    }

fun Context.vbox(): LinearLayout = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
}

fun Context.card(title: String, subtitle: String? = null): LinearLayout {
    val box = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = panel()
        setPadding(dp(12f), dp(10f), dp(12f), dp(10f))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            bottomMargin = dp(10f)
        }
    }
    box.addView(label(title.uppercase(), 11f, Palette.accent, bold = true))
    if (subtitle != null) {
        box.addView(label(subtitle, 11f, Palette.dim).apply { setPadding(0, dp(2f), 0, dp(4f)) })
    }
    return box
}

fun LinearLayout.addV(v: View, lp: LinearLayout.LayoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)): View {
    addView(v, lp)
    return v
}

fun LinearLayout.addRow(vararg views: View): LinearLayout {
    val r = context.row(*views)
    addView(r, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        topMargin = context.dp(4f); bottomMargin = context.dp(4f)
    })
    return r
}

fun LinearLayout.spacer(h: Int = 6) {
    addView(View(context), LinearLayout.LayoutParams(1, context.dp(h.toFloat())))
}

/** Monospace key/value line whose value can be updated in place. */
class KV(ctx: Context, key: String, initial: String) {
    val value: TextView = ctx.label(initial, 12f, Palette.text, mono = true)
    private val keyView: TextView = ctx.label(key, 12f, Palette.dim)
    init {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, ctx.dp(2f), 0, ctx.dp(2f))
            addView(keyView, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.42f))
            addView(value, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.58f))
        }
    }
    fun addTo(parent: LinearLayout) { parent.addView(rowView) }
    val rowView: View get() = value.parent as View
    fun set(v: String) { value.text = v }
}

fun Context.darkSpinner(items: List<String>, selected: Int = 0): Spinner =
    Spinner(this).apply {
        adapter = object : ArrayAdapter<String>(this@darkSpinner, android.R.layout.simple_spinner_item, items) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = (super.getView(position, convertView, parent) as TextView)
                tv.setTextColor(Palette.text)
                tv.textSize = 13f
                tv.setPadding(dp(8f), dp(6f), dp(8f), dp(6f))
                tv.background = panel()
                return tv
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                val tv = (super.getDropDownView(position, convertView, parent) as TextView)
                tv.setTextColor(Palette.text)
                tv.textSize = 13f
                tv.setBackgroundColor(Palette.card)
                tv.setPadding(dp(10f), dp(8f), dp(10f), dp(8f))
                return tv
            }
        }
        setSelection(selected.coerceIn(0, (items.size - 1).coerceAtLeast(0)))
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {}
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

fun Context.screenScroll(content: LinearLayout): ScrollView =
    ScrollView(this).apply {
        setBackgroundColor(Palette.bg)
        isFillViewport = true
        setPadding(dp(12f), dp(10f), dp(12f), dp(24f))
        clipToPadding = false
        addView(content)
    }

/**
 * Binary byte unit and the two switch points of [fmtBytes] where one decimal would round to
 * 1024.0: `ceil(1023.95 × 1024) = 1_048_525` and `ceil(1023.95 × 1 MiB) = 1_073_689_396`. Named
 * constants since v1.49.19; `appcore/src/lib.rs` (`BYTES_KB`, `BYTES_MB_SWITCH`,
 * `BYTES_GB_SWITCH`) has the same three values.
 */
private const val BYTES_KB = 1024L
private const val BYTES_MB_SWITCH = 1_048_525L
private const val BYTES_GB_SWITCH = 1_073_689_396L

/**
 * Screen number text with [Locale.US] (`.` decimal point, `,` thousands grouping): the same
 * format as the report, the Rust core and [fmtBytes], on every phone language (v1.49.34).
 * Before, the screen formats other than [fmtBytes] called `String.format` with the default
 * locale: on a decimal-comma phone (for example German) the Dashboard and Training cards
 * showed `0,00e+00` and `0,0 s` and the Checkpoints screen showed `5.483`, where the auto
 * card, the report and the core showed `0.00e+00`, `0.0 s` and `5,483` (emulator, app locale
 * de-DE). The pattern and arguments are those of `String.format`. Since v1.49.39 it is the
 * only direct `String.format` call in `app/src/main`: the 40 remaining
 * `String.format(Locale.US, ...)` calls (the pipeline detail lines, the automatic card, the
 * run history, the experiment result block, `f3` / `pct`) and the two `"%02x".format(it)`
 * hex fingerprints (`StreamIdentity`, `Update`) go through it, so every screen, card, report
 * and fingerprint number has one owner. `Locale.US` keeps `.` decimals, `,` grouping and
 * ASCII digits and hex on phones with other digits (for example `ar-EG`); stored values are
 * unchanged.
 */
fun fmtUs(pattern: String, vararg args: Any?): String = String.format(Locale.US, pattern, *args)

/**
 * Byte sizes as the UI shows them: `B`, `KB` (1 decimal), `MB` (1 decimal), `GB` (2 decimals),
 * binary units (1024). Formatted with [fmtUs] (`Locale.US` since v1.42.1): the `.` decimal
 * separator matches the Rust core `fmt_bytes` (manifest, dataset download status lines) on
 * decimal-comma locales too.
 * Since v1.49.18 the unit follows the rounded value, with the same thresholds as the Rust
 * `fmt_bytes`, so the text never reads `1024.0 KB` or `1024.0 MB`: a value that would round to
 * 1024.0 in one unit shows in the next unit (1 MiB − 51 B reads `1.0 MB`, 1 GiB − 52,428 B
 * reads `1.00 GB`). The switch points are [BYTES_MB_SWITCH] and [BYTES_GB_SWITCH].
 */
fun fmtBytes(b: Long): String = when {
    b >= BYTES_GB_SWITCH -> fmtUs("%.2f GB", b / 1073741824.0)
    b >= BYTES_MB_SWITCH -> fmtUs("%.1f MB", b / 1048576.0)
    b >= BYTES_KB -> fmtUs("%.1f KB", b / 1024.0)
    else -> "$b B"
}

/**
 * Compact line chart for loss curves. Since v1.49.35 the view sets its [contentDescription] to
 * the text summary of [ChartText.line] (title, points, last, min, max): the drawn canvas text
 * is not read by TalkBack, so the chart was silent for screen readers before. Since v1.49.37 the
 * drawing uses the same [ChartText] rules: an empty series draws [ChartText.NO_DATA] and a
 * series with a NaN or infinite value draws [ChartText.NOT_FINITE] instead of NaN axis labels.
 * Since v1.49.38 [ChartText.lineState] is the one state rule for the drawing and [ChartText.line],
 * and [title] is drawn in the corner in every state (before: only with a plot, so an empty chart
 * showed no series name); [title] is also spoken first.
 */
class LineChartView(private val ctx: Context) : View(ctx) {
    var series: List<Float> = emptyList()
        set(value) { field = value; refreshDescription(); invalidate() }
    var title: String = ""
        set(value) { field = value; refreshDescription() }
    var lineColor: Int = Palette.accent
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.dim; textSize = ctx.dp(10f).toFloat() }

    init { refreshDescription() }

    /** Screen-reader text: `no data yet` until a series is set; see [ChartText.line]. */
    private fun refreshDescription() { contentDescription = ChartText.line(title, series) }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = ctx.dp(1f).toFloat()
        paint.color = Palette.cardStroke
        val left = ctx.dp(4f).toFloat()
        val top = ctx.dp(14f).toFloat()
        val right = w - ctx.dp(4f)
        val bottom = h - ctx.dp(14f)
        canvas.drawRect(left, top, right, bottom, paint)
        // Quarter grid lines inside the plot area.
        paint.strokeWidth = ctx.dp(0.6f).toFloat()
        for (i in 1..3) {
            val gy = top + (bottom - top) * i / 4f
            canvas.drawLine(left, gy, right, gy, paint)
        }
        // v1.49.38: the title is drawn in every state, and ChartText.lineState is the one state
        // rule (the same one ChartText.line uses): empty -> NO_DATA, non-finite -> NOT_FINITE.
        textPaint.color = Palette.dim
        if (title.isNotEmpty()) canvas.drawText(title, w - textPaint.measureText(title) - 2, top - 2, textPaint)
        when (ChartText.lineState(series)) {
            ChartText.LineState.EMPTY -> {
                canvas.drawText(ChartText.NO_DATA, left + 6, (top + bottom) / 2, textPaint)
                return
            }
            ChartText.LineState.NOT_FINITE -> {
                canvas.drawText(ChartText.NOT_FINITE, left + 6, (top + bottom) / 2, textPaint)
                return
            }
            ChartText.LineState.DATA -> {}
        }
        var mn = series.minOrNull() ?: 0f
        var mx = series.maxOrNull() ?: 1f
        if (mx - mn < 1e-4f) { mx += 0.5f; mn -= 0.5f }
        val n = series.size
        paint.color = lineColor
        paint.strokeWidth = ctx.dp(1.6f).toFloat()
        paint.style = Paint.Style.STROKE
        var px = left
        var py = bottom
        for (i in 0 until n) {
            val x = left + (right - left) * (if (n == 1) 0.5f else i.toFloat() / (n - 1))
            val y = bottom - (bottom - top) * ((series[i] - mn) / (mx - mn))
            if (i > 0) canvas.drawLine(px, py, x, y, paint)
            px = x; py = y
        }
        paint.color = lineColor
        canvas.drawCircle(px, py, ctx.dp(2.5f).toFloat(), paint)
        textPaint.color = Palette.dim
        canvas.drawText(fmtUs("%.3f", mx), left + 2, top - 2, textPaint)
        canvas.drawText(fmtUs("%.3f", mn), left + 2, h - 2, textPaint)
    }
}

/**
 * Horizontal bar histogram (recurrent depth / scope distributions). Since v1.49.35 the view
 * sets its [contentDescription] to the text summary of [ChartText.bars] ([title], row labels,
 * counts and shares): the drawn canvas text is not read by TalkBack. Since v1.49.36 the drawn
 * row text comes from [ChartText.rowLabel] and [ChartText.rowValue] too, the same helpers
 * [ChartText.bars] uses (one owner of the row text). Since v1.49.37 an empty array or a zero
 * total draws [ChartText.NO_DATA] instead of the zero rows, the same words as the description;
 * since v1.49.38 the total and the empty rule come from [ChartText.total] / [ChartText.hasBars]
 * (the same ones [ChartText.bars] uses); [title] stays text-only.
 */
class BarHistView(private val ctx: Context) : View(ctx) {
    var values: IntArray = IntArray(0)
        set(value) { field = value; refreshDescription(); invalidate() }
    var labels: List<String> = emptyList()
        set(value) { field = value; refreshDescription() }
    /** Name in the screen-reader text only; not drawn (the screen shows its own heading). */
    var title: String = ""
        set(value) { field = value; refreshDescription() }
    var barColor: Int = Palette.blue
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Palette.dim; textSize = ctx.dp(10f).toFloat() }

    init { refreshDescription() }

    /** Screen-reader text: `no data yet` until values are set; see [ChartText.bars]. */
    private fun refreshDescription() { contentDescription = ChartText.bars(title, labels, values) }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val n = values.size
        val total = ChartText.total(values)
        if (!ChartText.hasBars(total)) {
            canvas.drawText(ChartText.NO_DATA, 0f, height / 2f, textPaint)
            return
        }
        val rowH = height.toFloat() / n
        for (i in 0 until n) {
            val y = i * rowH + rowH * 0.2f
            val bh = rowH * 0.6f
            val labelW = ctx.dp(86f).toFloat()
            canvas.drawText(ChartText.rowLabel(labels, i), 0f, y + bh * 0.8f, textPaint)
            val barMax = width - labelW - ctx.dp(64f)
            paint.color = Palette.cardStroke
            canvas.drawRoundRect(RectF(labelW, y, labelW + barMax, y + bh), 4f, 4f, paint)
            paint.color = barColor
            val frac = values[i].toFloat() / total
            canvas.drawRoundRect(RectF(labelW, y, labelW + barMax * frac, y + bh), 4f, 4f, paint)
            textPaint.color = Palette.text
            canvas.drawText(ChartText.rowValue(values[i], total), labelW + barMax + 4f, y + bh * 0.85f, textPaint)
            textPaint.color = Palette.dim
        }
    }
}

// Spinner helpers shared by the screens.
fun Spinner.onSelect(f: (Int) -> Unit) {
    onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
        override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) { f(position) }
        override fun onNothingSelected(parent: AdapterView<*>?) {}
    }
}

fun Spinner.select(pos: Int) {
    setSelection(pos.coerceIn(0, (adapter?.count ?: 1) - 1))
}

/**
 * Plain-text report dialog shared by the dashboard and experiment reports: selectable mono text
 * with Copy (clipboard, labelled [subject]), Share (text intent, subject [subject]) and Close.
 */
fun MainActivity.textReportDialog(title: String, text: String, subject: String) {
    val tv = label(text, 10.5f, Palette.text, mono = true)
    tv.setTextIsSelectable(true)
    val scroll = ScrollView(this).apply {
        setPadding(dp(14f), dp(10f), dp(14f), dp(4f))
        addView(tv)
    }
    android.app.AlertDialog.Builder(this)
        .setTitle(title)
        .setView(scroll)
        .setPositiveButton("Copy") { _, _ ->
            val cm = getSystemService(ClipboardManager::class.java)
            cm?.setPrimaryClip(ClipData.newPlainText(subject, text))
            toast("Report copied to clipboard")
        }
        .setNeutralButton("Share") { _, _ ->
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, subject)
                putExtra(Intent.EXTRA_TEXT, text)
            }
            runCatching { startActivity(Intent.createChooser(send, "Share $subject")) }
                .onFailure { toast("No app available to share the report") }
        }
        .setNegativeButton("Close", null)
        .show()
}
