package com.iqmax.ima

import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import org.json.JSONObject
import java.util.Locale
import kotlin.concurrent.thread

class ExperimentsScreen(act: MainActivity) : Screen(act) {
    override val title = "Experiments"
    private lateinit var expSpinner: Spinner
    private lateinit var descText: TextView
    private lateinit var fileASpinner: Spinner
    private lateinit var fileBSpinner: Spinner
    private lateinit var chunksEdit: android.widget.EditText
    private lateinit var chunkSpinner: Spinner
    private lateinit var progressText: TextView
    private lateinit var resultsBox: LinearLayout
    private lateinit var chart: LineChartView
    private var tokenPicks: List<TokenSrc> = emptyList()
    private var tokenNames: List<String> = emptyList()
    private var lastFileScan = 0L
    /** Keys of the token files chosen for A and B; kept while those files still exist. */
    private var selectedAKey: String? = null
    private var selectedBKey: String? = null
    /** Last valid chunks value shown or typed in the field (v1.29.0): an empty field keeps it. */
    private var lastValidChunks = ExperimentDefs.DEFAULT_CHUNKS
    /** True while the saved setup or the file list is put into the widgets: listeners do not save then. */
    private var loadingForm = false
    @Volatile private var running = false
    private val main = Handler(Looper.getMainLooper())

    override fun build(): View {
        // build() makes new views on every tab switch: clear the cached token list so the first
        // refresh() rescans and refills the file selectors and the experiment description.
        tokenPicks = emptyList(); tokenNames = emptyList(); lastFileScan = 0L
        loadingForm = true
        val c = act.vbox()
        c.addView(act.card("Controlled experiments", "Each arm starts from a fresh deterministic model (same seed). Budget = chunks × chunk tokens. Results are stored in experiments/results.json and are real measurements from this device."))

        val setup = act.card("Run an experiment")
        // Remembered Experiments setup (v1.29.0): experiment, chunks, tokens per chunk, files A/B.
        val saved = ExperimentForm.clamped(ExperimentForm.load(act))
        expSpinner = act.darkSpinner(ExperimentDefs.DEFS.map { ExperimentDefs.label(it) })
        expSpinner.setSelection(ExperimentDefs.DEFS.indexOfFirst { it.id == saved.expId }.coerceAtLeast(0), false)
        setup.addV(expSpinner)
        descText = act.label("", 12f, Palette.text)
        setup.addV(descText)
        setup.addV(act.label("Token file A", 11f, Palette.dim))
        fileASpinner = act.darkSpinner(listOf("(none)"))
        setup.addV(fileASpinner)
        setup.addV(act.label("Token file B (for language/code and multi-line comparisons)", 11f, Palette.dim))
        fileBSpinner = act.darkSpinner(listOf("(none)"))
        setup.addV(fileBSpinner)
        setup.addV(act.label("Chunks per arm (1..256), then tokens per chunk", 11f, Palette.dim))
        chunksEdit = act.edit(saved.chunks.toString(), "1..256 chunks", numeric = true)
        lastValidChunks = saved.chunks
        chunkSpinner = act.darkSpinner(ExperimentDefs.CHUNK_TOKENS.map { it.toString() }, ExperimentDefs.chunkTokensIndex(saved.chunkTokens))
        setup.addRow(chunksEdit, chunkSpinner, act.button("Rescan") { refreshFiles() })
        setup.addRow(
            act.button("Run experiment", primary = true) { runExp() },
            act.button("Cancel (after arm)") { Experiments.cancelRequested = true; progressText.text = "Cancel requested: stopping after the current arm…" }
        )
        progressText = act.label("Idle.", 11f, Palette.text, mono = true)
        setup.addV(progressText)
        // Token-file keys of the remembered setup; refreshFiles() selects the listed file with
        // that key, else the previous position clamped (the first file after a rebuild).
        selectedAKey = saved.fileA.ifEmpty { null }
        selectedBKey = saved.fileB.ifEmpty { null }
        // Every change is saved at once (v1.29.0), like the Training-tab form.
        fun saveForm() { ExperimentForm.save(act, currentForm()) }
        expSpinner.onSelect { pos -> describe(pos); if (!loadingForm) saveForm() }
        chunkSpinner.onSelect { if (!loadingForm) saveForm() }
        fileASpinner.onSelect { pos ->
            tokenPicks.getOrNull(pos)?.let { selectedAKey = tokenKey(it) }
            if (!loadingForm) saveForm()
        }
        fileBSpinner.onSelect { pos ->
            tokenPicks.getOrNull(pos)?.let { selectedBKey = tokenKey(it) }
            if (!loadingForm) saveForm()
        }
        chunksEdit.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                // Like the Training-tab max-chunks field (v1.28.1): only a valid number is saved;
                // an empty or partial edit keeps the last valid count.
                val v = s?.toString()?.toIntOrNull() ?: return
                lastValidChunks = v.coerceIn(1, ExperimentDefs.MAX_CHUNKS)
                if (!loadingForm) saveForm()
            }
        })
        describe(expSpinner.selectedItemPosition)
        loadingForm = false
        c.addView(setup)

        val res = act.card("Latest result curves (loss next-token per chunk)")
        chart = LineChartView(act).apply { title = "arm A" }
        res.addV(chart, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(120f)))
        c.addView(res)

        val hist = act.card("Recorded results (newest first)")
        resultsBox = act.vbox()
        hist.addV(resultsBox)
        c.addView(hist)
        return act.screenScroll(c)
    }

    private fun describe(pos: Int) {
        if (!::descText.isInitialized) return
        val d = ExperimentDefs.DEFS.getOrNull(pos) ?: return
        descText.text = ExperimentDefs.describe(d)
    }

    /** Current setup as a form (domain values, v1.29.0); the saved prefs hold this directly. */
    private fun currentForm(): ExperimentForm.Form {
        val def = ExperimentDefs.DEFS.getOrNull(expSpinner.selectedItemPosition) ?: ExperimentDefs.DEFS[0]
        return ExperimentForm.Form(
            expId = def.id,
            chunks = lastValidChunks,
            chunkTokens = ExperimentDefs.CHUNK_TOKENS[chunkSpinner.selectedItemPosition.coerceIn(0, ExperimentDefs.CHUNK_TOKENS.size - 1)],
            fileA = tokenPicks.getOrNull(fileASpinner.selectedItemPosition)?.let { tokenKey(it) } ?: selectedAKey ?: "",
            fileB = tokenPicks.getOrNull(fileBSpinner.selectedItemPosition)?.let { tokenKey(it) } ?: selectedBKey ?: ""
        )
    }

    private fun tokenKey(t: TokenSrc) = t.file?.absolutePath ?: t.uri?.toString() ?: t.name

    private fun refreshFiles() {
        lastFileScan = android.os.SystemClock.elapsedRealtime()
        val wasLoading = loadingForm
        loadingForm = true
        val prevA = selectedAKey ?: tokenPicks.getOrNull(fileASpinner.selectedItemPosition)?.let { tokenKey(it) }
        val prevB = selectedBKey ?: tokenPicks.getOrNull(fileBSpinner.selectedItemPosition)?.let { tokenKey(it) }
        val prevPosA = fileASpinner.selectedItemPosition
        val prevPosB = fileBSpinner.selectedItemPosition
        val picks = ArrayList<TokenSrc>()
        val labels = ArrayList<String>()
        val files = Engine.tokenizedDir().listFiles()?.filter { it.name.endsWith(".tokens") }?.sortedByDescending { it.lastModified() } ?: emptyList()
        for (f in files) { picks.add(TokenSrc(f.name, f, null)); labels.add("[internal] ${f.name} (${f.length() / 4} tokens)") }
        val t = Storage.target(act)
        val tag = if (t.removable) "[microSD]" else "[SAF]"
        if (t.saf && t.ok) {
            for (d in Storage.safTokenDocs(act).sortedByDescending { it.lastModified() }) {
                val name = d.name ?: continue
                picks.add(TokenSrc(name, null, d.uri)); labels.add("$tag $name (${d.length() / 4} tokens)")
            }
        }
        tokenPicks = picks
        tokenNames = if (labels.isEmpty()) listOf("(no tokenized files yet)") else labels
        fun upd(sp: Spinner, prevKey: String?, prevPos: Int): Int {
            sp.adapter = android.widget.ArrayAdapter(act, android.R.layout.simple_spinner_item, tokenNames).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            val idx = restoreIndex(picks, { tokenKey(it) }, prevKey, prevPos)
            sp.select(idx)
            return idx
        }
        val ia = upd(fileASpinner, prevA, prevPosA)
        val ib = upd(fileBSpinner, prevB, prevPosB)
        selectedAKey = picks.getOrNull(ia)?.let { tokenKey(it) }
        selectedBKey = picks.getOrNull(ib)?.let { tokenKey(it) }
        loadingForm = wasLoading
    }

    private fun runExp() {
        if (running) { act.toast("Experiment already running"); return }
        refreshFiles()
        val def = ExperimentDefs.DEFS.getOrNull(expSpinner.selectedItemPosition) ?: return
        val fa = tokenPicks.getOrNull(fileASpinner.selectedItemPosition)
        val fb = tokenPicks.getOrNull(fileBSpinner.selectedItemPosition) ?: fa
        if (def.arms.isNotEmpty() && fa == null) { act.toast("No tokenized file: tokenize a raw dataset first"); return }
        if (ExperimentDefs.needsTwoFiles(def) && fb == null) { act.toast("Experiment ${def.id} needs token files A and B"); return }
        // Up to 256 chunks (since v1.26.0; was 64): 128x16 or 256x32 = 2,048 / 8,192 tokens per
        // arm, the Dashboard Standard and Long budgets, can be run as experiments. The clamped
        // setup is saved again (ExperimentForm, v1.29.0) and shown back in the chunks field.
        val form = ExperimentForm.clamped(currentForm())
        ExperimentForm.save(act, form)
        lastValidChunks = form.chunks
        if (chunksEdit.text.toString().toIntOrNull() != form.chunks) chunksEdit.setText(form.chunks.toString())
        val chunks = form.chunks
        val chunkTokens = form.chunkTokens
        val profile = ProfileStore.current(act)
        running = true; Experiments.cancelRequested = false
        progressText.text = "Starting ${def.title}…"
        thread {
            val r = try {
                Experiments.run(act, def, fa, fb, chunks, chunkTokens, profile) { msg -> main.post { progressText.text = msg } }
            } catch (t: Throwable) { JSONObject().put("status", "error").put("error", t.message ?: t.toString()) }
            main.post {
                running = false
                progressText.text = "Finished: ${r.optString("status")} · ${r.optString("title")}${if (r.optString("error").isNotEmpty()) " · ${r.optString("error")}" else ""}"
                showResults()
            }
        }
    }

    private fun armSummary(label: String, o: JSONObject): String {
        if (o.length() == 0) return "• $label: no data"
        if (o.optString("state") == "error") return "• $label: error ${o.optString("error")}"
        val maskNote = PrototypeFormat.armMaskNote(o)
        return String.format(Locale.US, "• %s: loss %.4f · next %.4f · mtp %.4f · cycles %.2f · %.3f tok/s · flips %.2e\n   top1 %.1f%% · mtp-top1 %.1f%% · scope %.1f%% · boundary %.1f%% · chunks %d×%d · file %s",
            label, o.optDouble("loss", -1.0), o.optDouble("lossNext", -1.0), o.optDouble("lossMtp", -1.0), o.optDouble("avgCycles", 0.0),
            o.optDouble("tokensPerSec", 0.0), o.optDouble("flipRate", 0.0), o.optDouble("top1Acc", 0.0) * 100, o.optDouble("mtpTop1Acc", 0.0) * 100,
            o.optDouble("scopeAcc", 0.0) * 100, o.optDouble("boundaryAcc", 0.0) * 100, o.optInt("chunksDone"), o.optInt("chunkTokens"), o.optString("tokenFile")) +
            maskNote
    }

    private fun showResults() {
        if (!::resultsBox.isInitialized) return
        resultsBox.removeAllViews()
        val arr = Experiments.loadResults(act)
        var shown = 0
        var firstSeries: List<Float>? = null
        for (i in arr.length() - 1 downTo 0) {
            if (shown >= 12) break
            shown++
            val r = arr.getJSONObject(i)
            val box = act.vbox()
            box.setBackground(act.panel())
            box.setPadding(act.dp(10f), act.dp(8f), act.dp(10f), act.dp(8f))
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = act.dp(8f) }
            box.layoutParams = lp
            box.addView(act.label("#${r.optInt("expId")} ${r.optString("title")} · ${CheckpointStore.fmtTime(r.optLong("time"))} · ${r.optString("status")}", 12f, Palette.accent, bold = true))
            val arms = r.optJSONObject("arms")
            if (arms != null) {
                val keys = arms.keys()
                val sb = StringBuilder()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val a = arms.optJSONObject(k) ?: continue
                    sb.append(armSummary(k, a)).append("\n")
                    if (firstSeries == null && i == arr.length() - 1) {
                        val s = a.optJSONArray("lossNextSeries")
                        if (s != null && s.length() > 0) {
                            val l = ArrayList<Float>()
                            for (x in 0 until s.length()) l.add(s.optDouble(x, 0.0).toFloat())
                            firstSeries = l
                        }
                    }
                }
                box.addView(act.label(sb.toString().trimEnd(), 11f, Palette.text, mono = true))
                if (r.optString("tokenA").isNotEmpty()) box.addView(act.label("files: A=${r.optString("tokenA")} B=${r.optString("tokenB")} · budget ${r.optInt("chunks")}×${r.optInt("chunkTokens")}", 10f, Palette.dim, mono = true))
            }
            if (r.optString("note").isNotEmpty()) box.addView(act.label("note: ${r.optString("note")}", 10f, Palette.dim))
            resultsBox.addView(box)
        }
        if (shown == 0) resultsBox.addView(act.label("No experiments recorded yet.", 12f, Palette.dim))
        if (firstSeries != null) chart.series = firstSeries!!
    }

    override fun refresh() {
        if (!::resultsBox.isInitialized) return
        if (tokenPicks.isEmpty() && (lastFileScan == 0L || android.os.SystemClock.elapsedRealtime() - lastFileScan > 5000)) { refreshFiles(); describe(expSpinner.selectedItemPosition) }
        if (!running) showResults()
    }
}
