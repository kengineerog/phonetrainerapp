package com.iqmax.ima

import android.content.Intent
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.concurrent.thread

class TrainingScreen(act: MainActivity) : Screen(act) {
    override val title = "Training"
    private lateinit var tokenSpinner: Spinner
    private lateinit var optSpinner: Spinner
    private lateinit var scaleSpinner: Spinner
    private lateinit var chunkSpinner: Spinner
    private lateinit var cyclesSpinner: Spinner
    private lateinit var ckptSpinner: Spinner
    private lateinit var maxChunksEdit: EditText
    private lateinit var swRecurrent: SwitchCompat
    private lateinit var swAdaptive: SwitchCompat
    private lateinit var swEngram: SwitchCompat
    private lateinit var swNgram: SwitchCompat
    private lateinit var swAssoc: SwitchCompat
    private lateinit var swMtp: SwitchCompat
    private lateinit var swAcl: SwitchCompat
    private lateinit var swBinKv: SwitchCompat
    private lateinit var startBtn: android.widget.Button
    private lateinit var pauseBtn: android.widget.Button
    private lateinit var stateText: TextView
    private lateinit var chart: LineChartView
    private lateinit var chart2: LineChartView
    private lateinit var depthHist: BarHistView
    private lateinit var scopeHist: BarHistView
    private val kvs = LinkedHashMap<String, KV>()
    private lateinit var kvBox: LinearLayout
    private lateinit var genScope: Spinner
    private lateinit var genDomain: Spinner
    private lateinit var genMax: EditText
    private lateinit var genPrompt: EditText
    private lateinit var genOut: TextView
    private lateinit var tokenizeRawBtn: android.widget.Button
    private lateinit var deleteTokBtn: android.widget.Button
    private lateinit var cancelTokBtn: android.widget.Button
    private lateinit var tokenJobText: TextView
    private data class TokenPick(val label: String, val name: String, val size: Long, val file: File?, val uri: Uri?, val key: String)
    private var tokenFiles: List<TokenPick> = emptyList()
    private var lastTokenScan = 0L
    /** Key of the token stream chosen in the spinner (file path or SAF URI); kept while that file still exists. */
    private var selectedTokenKey: String? = null
    /** Last valid max-chunks count shown or typed in the field (v1.28.1): an empty field keeps it. */
    private var maxValidChunks = TrainingForm.DEFAULT_MAX_CHUNKS
    /** Last valid generation length shown or typed in the Generation-probe field (v1.30.0). */
    private var maxValidGenMax = TrainingExtras.DEFAULT_GEN_MAX
    /** True while the saved non-Configuration inputs are put into the widgets (v1.30.0): listeners do not save then. */
    private var loadingExtras = false

    override fun build(): View {
        // build() makes new views on every tab switch: clear the token-file cache so the first
        // refresh() rescans and refills the spinner instead of "(no tokenized files yet)".
        tokenFiles = emptyList(); lastTokenScan = 0L
        loadingExtras = true
        // Saved non-Configuration inputs (v1.30.0: TrainingExtras, train_extras_json).
        val savedExtras = TrainingExtras.clamped(TrainingExtras.load(act))
        selectedTokenKey = savedExtras.tokenKey.ifEmpty { null }
        val c = act.vbox()
        c.addView(act.card("Training engine", "Pure 1-bit native engine (C++/JNI). Each step updates binary weights + binary momentum through the selected optimizer; checkpoints are written atomically with SHA-256 manifests."))

        val data = act.card("Token stream")
        data.addV(act.label("Tokenized file (.tokens, int32 LE):", 11f, Palette.dim))
        tokenSpinner = act.darkSpinner(listOf("(no tokenized files yet)"))
        // v1.30.0: the chosen stream is saved in TrainingExtras (train_extras_json) on every change.
        // refreshTokens() keeps loadingExtras true while it swaps the adapter and calls select(idx),
        // so a rebuild callback never saves a transient key (v1.30.1 position guard removed in v1.30.2).
        tokenSpinner.onSelect { pos ->
            tokenFiles.getOrNull(pos)?.let { selectedTokenKey = it.key }
            if (!loadingExtras) saveExtras()
        }
        data.addV(tokenSpinner)
        data.addRow(act.button("Rescan files") { refreshTokens() }, act.button("Go to Vocabulary") { act.selectTab(2) })
        // v1.49.20: disabled by refresh() while a raw-file tokenization job runs (one job at a time).
        tokenizeRawBtn = act.button("Tokenize raw file…") { tokenizeRaw() }
        data.addRow(act.button("Import .tokens via SAF") { importTokens() }, tokenizeRawBtn)
        // v1.49.22: removes the selected internal token stream (dialog confirms; microSD/SAF streams
        // are not touched and the screen says so). Disabled while a job or training can read it.
        deleteTokBtn = act.button("Delete stream…") { confirmDeleteStream() }
        data.addRow(deleteTokBtn)
        // v1.49.15: shown only while a raw-file tokenization job is running (TokenizeJob).
        cancelTokBtn = act.button("Cancel tokenization") {
            TokenizeJob.requestCancel(); cancelTokBtn.text = "Cancelling…"; cancelTokBtn.isEnabled = false
        }
        cancelTokBtn.visibility = View.GONE
        data.addV(cancelTokBtn)
        // v1.49.16: job status line of the tokenization job, right below the Cancel button (progress
        // while it runs, then tokenized / cancelled / failed). Written by refresh() from TokenizeJob.
        tokenJobText = act.label("", 11f, Palette.text, mono = true)
        tokenJobText.visibility = View.GONE
        data.addV(tokenJobText)
        c.addView(data)

        val cfg = act.card("Configuration")
        cfg.addV(act.label("Optimizer", 11f, Palette.dim))
        optSpinner = act.darkSpinner(TrainingForm.OPTIMIZER_LABELS)
        cfg.addV(optSpinner)
        cfg.addV(act.label("Learning-rate scale (flipScale; 1.0 = original bases)", 11f, Palette.dim))
        // Show the rate the native session holds (for example after Apply config and a tab switch),
        // from Engine's cache of the last accepted config: no JNI call on the UI thread (v1.27.0).
        scaleSpinner = act.darkSpinner(PrototypeFormat.RATE_CHOICE_LABELS,
            PrototypeFormat.rateChoiceIndex(Engine.liveFlipScale))
        cfg.addV(scaleSpinner)
        cfg.addV(act.label("Chunk tokens (context per chunk)", 11f, Palette.dim))
        chunkSpinner = act.darkSpinner(TrainingForm.CHUNK_TOKENS.map { it.toString() }, TrainingForm.chunkTokensIndex(TrainingForm.DEFAULT_CHUNK_TOKENS))
        cfg.addV(chunkSpinner)
        cfg.addV(act.label("Max chunks this run (0 = all available)", 11f, Palette.dim))
        maxChunksEdit = act.edit(TrainingForm.DEFAULT_MAX_CHUNKS.toString(), TrainingForm.DEFAULT_MAX_CHUNKS.toString(), numeric = true)
        cfg.addV(maxChunksEdit)
        cfg.addV(act.label("Fixed cycles (when adaptive depth is off)", 11f, Palette.dim))
        cyclesSpinner = act.darkSpinner(TrainingForm.CYCLES.map { it.toString() }, TrainingForm.cyclesIndex(TrainingForm.DEFAULT_CYCLES))
        cfg.addV(cyclesSpinner)
        cfg.addV(act.label("Checkpoint every N chunks (0 = only at end)", 11f, Palette.dim))
        ckptSpinner = act.darkSpinner(TrainingForm.CKPT_EVERY.map { it.toString() }, TrainingForm.ckptEveryIndex(TrainingForm.DEFAULT_CKPT_EVERY))
        cfg.addV(ckptSpinner)
        fun sw(label: String, on: Boolean): SwitchCompat = SwitchCompat(act).apply {
            text = label; textSize = 12f; setTextColor(Palette.text); isChecked = on
        }
        swRecurrent = sw("Recurrent depth (shared blocks)", true)
        swAdaptive = sw("Adaptive depth (learned controller)", true)
        swEngram = sw("Engram memory (64M)", true)
        swNgram = sw("Engram hashed n-grams (48M)", true)
        swAssoc = sw("Engram associative memory (16M)", true)
        swMtp = sw("Multi-token prediction (MTP 1–3)", true)
        swAcl = sw("ACL scope + boundary controllers", true)
        swBinKv = sw("Strict binary KV cache (off = FP reference)", true)
        for (s in listOf(swRecurrent, swAdaptive, swEngram, swNgram, swAssoc, swMtp, swAcl, swBinKv)) cfg.addV(s)
        // Restore the saved Training-tab form (v1.28.0) before the change listeners are attached, so
        // applied settings survive a tab switch, an activity recreation and a new app process. The
        // rate spinner above is not part of the form: it shows the rate of the live native session.
        val saved = TrainingForm.clamped(TrainingForm.load(act))
        // Show one form in the widgets (domain values -> spinner positions); used for the saved
        // form at build time and for "Reset defaults".
        fun showForm(f: TrainingForm.Form) {
            optSpinner.setSelection(TrainingForm.optimizerIndex(f.optimizer), false)
            chunkSpinner.setSelection(TrainingForm.chunkTokensIndex(f.chunkTokens), false)
            maxChunksEdit.setText(f.maxChunks.toString())
            maxValidChunks = f.maxChunks
            cyclesSpinner.setSelection(TrainingForm.cyclesIndex(f.fixedCycles), false)
            ckptSpinner.setSelection(TrainingForm.ckptEveryIndex(f.ckptEvery), false)
            swRecurrent.isChecked = f.recurrent
            swAdaptive.isChecked = f.adaptive
            swEngram.isChecked = f.engram
            swNgram.isChecked = f.ngram
            swAssoc.isChecked = f.assoc
            swMtp.isChecked = f.mtp
            swAcl.isChecked = f.acl
            swBinKv.isChecked = f.binKv
        }
        showForm(saved)
        cfg.addV(act.label("The configuration is remembered across tab switches and restarts; the rate spinner shows the rate applied to the live session.", 11f, Palette.dim))
        // Every change is saved at once, so no applied setting is lost.
        fun saveForm() { TrainingForm.save(act, TrainingForm.clamped(currentForm())) }
        optSpinner.onSelect { saveForm() }
        chunkSpinner.onSelect { saveForm() }
        cyclesSpinner.onSelect { saveForm() }
        ckptSpinner.onSelect { saveForm() }
        for (s in listOf(swRecurrent, swAdaptive, swEngram, swNgram, swAssoc, swMtp, swAcl, swBinKv))
            s.setOnCheckedChangeListener { _, _ -> saveForm() }
        maxChunksEdit.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                // Only a valid number is saved and shown to the engine; an empty or partial edit
                // (field cleared while typing) keeps the last valid count instead of the default.
                val v = s?.toString()?.toIntOrNull() ?: return
                maxValidChunks = v.coerceIn(0, TrainingForm.MAX_CHUNKS_LIMIT)
                saveForm()
            }
        })
        cfg.addRow(
            act.button("Apply config") { Engine.setConfig(configJson()); saveForm(); act.toast("Configuration applied") },
            act.button("Reset defaults", primary = false) { showForm(TrainingForm.Form()); saveForm(); act.toast("Defaults restored") }
        )
        c.addView(cfg)

        val ctl = act.card("Run control")
        startBtn = act.button("Start training", primary = true) { startTraining() }
        pauseBtn = act.button("Pause") { togglePause() }
        ctl.addRow(startBtn, pauseBtn, act.button("Stop") { Engine.stop(); act.toast("Stop requested") })
        ctl.addRow(act.button("Save checkpoint now") { saveNow() }, act.button("Load latest checkpoint") { loadLatest() })
        stateText = act.label("State: idle", 12f, Palette.text, mono = true)
        ctl.addV(stateText)
        c.addView(ctl)

        val live = act.card("Live metrics (measured on this device)")
        kvBox = act.vbox()
        for (key in listOf("State", "Chunks", "Tokens (run)", "Tokens/s", "Elapsed", "ETA", "Loss (EMA)", "Loss next-token", "Loss MTP", "Loss halt", "Loss ponder", "Loss scope", "Loss boundary", "Avg recurrent depth", "Flip rate", "Top-1 acc", "MTP top-1 acc", "Scope acc", "Boundary acc", "Engram hit rate", "Engram confidence")) {
            val kv = KV(act, key, "–"); kv.addTo(kvBox); kvs[key] = kv
        }
        live.addV(kvBox)
        // v1.49.37: the same name as the Dashboard and Experiments charts (ChartText.LOSS_NEXT_TITLE).
        chart = LineChartView(act).apply { title = ChartText.LOSS_NEXT_TITLE }
        live.addV(chart, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(110f)))
        live.addV(act.label("Loss EMA (total weighted objective)", 11f, Palette.dim))
        chart2 = LineChartView(act).apply { title = "loss EMA"; lineColor = Palette.purple }
        live.addV(chart2, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(96f)))
        live.addV(act.label("Loss covers all 256,000 output ids (uniform guess ln 256,000 = 12.453). " +
            "The automatic prototype on the Dashboard masks its loss to the built vocabulary.", 11f, Palette.dim))
        // v1.49.36: one literal per histogram heading, used by the visible label and the view title.
        val depthHeading = "Recurrent depth distribution"
        live.addV(act.label(depthHeading, 11f, Palette.dim))
        depthHist = BarHistView(act).apply { title = depthHeading; labels = listOf("fixed/0", "1 cycle", "2 cycles", "3 cycles", "4 cycles"); barColor = Palette.blue }
        live.addV(depthHist, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(92f)))
        val scopeHeading = "ACL scope distribution"
        live.addV(act.label(scopeHeading, 11f, Palette.dim))
        scopeHist = BarHistView(act).apply { title = scopeHeading; labels = listOf("word", "phrase", "sentence", "paragraph", "block"); barColor = Palette.purple }
        live.addV(scopeHist, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(92f)))
        c.addView(live)

        c.addView(act.card("Causal training and masked generation",
            "Each position sees only the past tokens: attention covers previous positions only, and the next-token target is the real next token in the stream. " +
                "The MTP heads predict the next 1–3 tokens as an auxiliary training task. After training, generation with a loaded vocabulary picks only ids in [16, vocab size): raw byte tokens and learned merges. " +
                "Ids above the built vocabulary and special ids 0–15 are never picked."))

        val gen = act.card("Autocomplete / generation probe", "Runs the current session model with ACL scope control, boundary stop and MTP draft verification.")
        // Saved Generation-probe inputs (v1.30.0: TrainingExtras, train_extras_json).
        genPrompt = act.edit(savedExtras.prompt)
        gen.addV(genPrompt)
        genScope = act.darkSpinner(TrainingExtras.SCOPE_LABELS, savedExtras.scope)
        genDomain = act.darkSpinner(TrainingExtras.DOMAIN_LABELS, savedExtras.domain)
        gen.addRow(genScope, genDomain)
        genMax = act.edit(savedExtras.maxTokens.toString(), "8", numeric = true)
        maxValidGenMax = savedExtras.maxTokens
        gen.addRow(genMax, act.button("Generate", primary = true) { runGenerate() })
        genScope.onSelect { if (!loadingExtras) saveExtras() }
        genDomain.onSelect { if (!loadingExtras) saveExtras() }
        genPrompt.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { if (!loadingExtras) saveExtras() }
        })
        genMax.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                // Like the max-chunks field: only a valid number is saved; an empty edit keeps the last one.
                val v = s?.toString()?.toIntOrNull() ?: return
                maxValidGenMax = v.coerceIn(1, TrainingExtras.GEN_MAX_LIMIT)
                if (!loadingExtras) saveExtras()
            }
        })
        genOut = act.label("", 12f, Palette.text, mono = true)
        gen.addV(genOut)
        c.addView(gen)
        loadingExtras = false
        return act.screenScroll(c)
    }

    private fun refreshTokens(preferKey: String? = null) {
        val wasLoading = loadingExtras
        loadingExtras = true
        val prevKey = selectedTokenKey ?: tokenFiles.getOrNull(tokenSpinner.selectedItemPosition)?.key
        val prevPos = tokenSpinner.selectedItemPosition
        val picks = ArrayList<TokenPick>()
        val files = Engine.tokenizedDir().listFiles()?.filter { it.name.endsWith(".tokens") }?.sortedByDescending { it.lastModified() } ?: emptyList()
        for (f in files) picks.add(TokenPick("[internal] ${f.name} (${fmtBytes(f.length())} · ~${f.length() / 4} tokens)", f.name, f.length(), f, null, f.absolutePath))
        val t = Storage.target(act)
        val tag = if (t.removable) "[microSD]" else "[SAF]"
        if (t.saf && t.ok) {
            for (d in Storage.safTokenDocs(act).sortedByDescending { it.lastModified() }) {
                val name = d.name ?: continue
                picks.add(TokenPick("$tag $name (${fmtBytes(d.length())} · ~${d.length() / 4} tokens)", name, d.length(), null, d.uri, d.uri.toString()))
            }
        }
        tokenFiles = picks
        lastTokenScan = android.os.SystemClock.elapsedRealtime()
        val names = if (picks.isEmpty()) listOf("(no tokenized files yet)") else picks.map { it.label }
        tokenSpinner.adapter = android.widget.ArrayAdapter(act, android.R.layout.simple_spinner_item, names).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        // preferKey is the key of the stream just tokenized (path or URI); it wins over the old key.
        val idx = restoreIndex(picks, { it.key }, preferKey ?: prevKey, prevPos)
        tokenSpinner.select(idx)
        selectedTokenKey = picks.getOrNull(idx)?.key
        loadingExtras = wasLoading
    }

    private fun importTokens() {
        act.pickOpenFile(this, PickAction.IMPORT_TOKENS)
    }

    /** Result of the token-stream import picker (also after an activity recreation). */
    override fun onPick(action: String, uri: Uri?, arg: String) {
        if (action != PickAction.IMPORT_TOKENS || uri == null) return
        thread {
            try {
                val dst = File(Engine.tokenizedDir(), "imported_" + System.currentTimeMillis() + ".tokens")
                act.contentResolver.openInputStream(uri)?.use { ins -> FileOutputStream(dst).use { ins.copyTo(it) } }
                // Select the imported stream by its key (v1.30.2), like a fresh tokenization.
                act.runOnUiThread { if (!::tokenSpinner.isInitialized) return@runOnUiThread; act.toast("Imported ${dst.name}"); refreshTokens(dst.absolutePath) }
            } catch (t: Throwable) { act.runOnUiThread { act.toast("Import failed: ${t.message}") } }
        }
    }

    /**
     * v1.49.22: confirmation dialog for the selected internal token stream. The confirm button
     * runs [deleteStream]; [TokenStreams] holds the rules (busy states, internal-only, next pick).
     */
    private fun confirmDeleteStream() {
        val pick = tokenFiles.getOrNull(tokenSpinner.selectedItemPosition)
        TokenStreams.disabledReason(TokenizeJob.isRunning(), Engine.training, pick != null)?.let { act.toast(it); return }
        val f = pick?.file
        TokenStreams.notDeletableReason(f != null)?.let { act.toast(it); return }
        if (f != null) showDeleteDialog(pick.key, f)
    }

    /** Shows the `Delete token stream` dialog for the internal stream [f] with spinner key [key] (v1.49.23). */
    private fun showDeleteDialog(key: String, f: File) {
        android.app.AlertDialog.Builder(act).setTitle("Delete token stream").setMessage(TokenStreams.deleteMessage(f.name, fmtBytes(f.length())))
            .setPositiveButton("Delete") { _, _ -> deleteStream(key, f) }
            .setNegativeButton("Cancel", null).show()
    }

    /**
     * Deletes the internal stream file and moves the spinner to the next stream (v1.49.22). Since
     * v1.49.23 the new selection is saved ([saveExtras] after [refreshTokens]), so a tab switch or a
     * restart keeps the stream shown after the delete instead of falling back to the newest one.
     */
    private fun deleteStream(key: String, f: File) {
        // Check again at the Delete tap: a job or a training run may have started while the dialog was open.
        TokenStreams.disabledReason(TokenizeJob.isRunning(), Engine.training, true)?.let { act.toast(it); return }
        if (!f.delete()) { act.toast("Delete failed: ${f.name}"); refreshTokens(); return }
        val keys = tokenFiles.map { it.key }
        // Index by key at Delete-tap time: a stream added while the dialog was open still gives the right neighbour.
        val next = TokenStreams.nextKeyAfterDelete(keys, keys.indexOf(key))
        act.toast(TokenStreams.deletedNote(f.name))
        refreshTokens(next)
        // refreshTokens() swaps the adapter with loadingExtras = true, so its select() does not save.
        saveExtras()
        refresh()
    }

    private fun tokenizeRaw() {
        if (TokenizeJob.active) { act.toast("Tokenization is already running"); return }
        if (Tokenizer.handle == 0L && !Tokenizer.load(act)) { act.toast("Build / load a vocabulary first (Vocabulary tab)"); return }
        val root = (act.getExternalFilesDir(null) ?: act.filesDir)
        val picks = ArrayList<Pair<String, Any>>()
        File(root, "raw").walkTopDown().filter { it.isFile && !it.name.endsWith(".part") && it.length() > 0 }.take(40).forEach {
            picks.add(Pair("[internal] ${it.name} (${fmtBytes(it.length())})", it))
        }
        val t = Storage.target(act)
        val tag = if (t.removable) "[microSD]" else "[SAF]"
        if (t.saf && t.ok) {
            for ((doc, _) in Storage.safRawDocs(act).take(40)) picks.add(Pair("$tag ${doc.name} (${fmtBytes(doc.length())})", doc))
        }
        if (picks.isEmpty()) { act.toast("No raw dataset files: download one in Datasets"); return }
        val names = picks.map { it.first }
        val dlg = android.app.AlertDialog.Builder(act).setTitle("Tokenize raw file").setItems(names.toTypedArray()) { _, which ->
            val obj = picks[which].second
            val srcFile: File? = obj as? File
            val srcDoc: DocumentFile? = obj as? DocumentFile
            // Never empty: TokenizeJob.begin() needs a file name ("raw" when a document has none; v1.49.18).
            val srcName = (srcFile?.name ?: srcDoc?.name ?: "").ifEmpty { "raw" }
            val manifest = Datasets.loadManifest(act)
            val arr = manifest.optJSONArray("files") ?: JSONArray()
            fun matchEntry(f: JSONObject): Boolean =
                (srcFile != null && f.optString("file") == srcFile.absolutePath) || (srcDoc != null && f.optString("uri") == srcDoc.uri.toString())
            var datasetId = ""
            for (i in 0 until arr.length()) {
                val f = arr.getJSONObject(i)
                if (matchEntry(f)) datasetId = f.optString("id")
            }
            // Code domain only for datasets/files whose id or name says so; everything else is treated as text.
            val codeDomain = Regex("(?i)code|commit|github|python|jupyter|program|math|search-net").containsMatchIn("$datasetId $srcName")
            // v1.49.15: one tokenization job at a time; its state lives in TokenizeJob (a tab switch keeps it).
            // v1.49.20: the source size goes with the job so the running line shows <read> / <size>.
            val srcTotal = (srcFile?.length() ?: srcDoc?.length() ?: 0L).coerceAtLeast(0L)
            if (!TokenizeJob.begin(srcName, srcTotal)) { act.toast("Tokenization is already running"); return@setItems }
            refresh() // show the Cancel button and the job line at once (v1.49.16)
            thread {
                try {
                    val outName = srcName.take(28).replace(Regex("[^A-Za-z0-9_.-]"), "_") + "_" + System.currentTimeMillis() % 100000 + ".tokens"
                    val safTarget = Storage.target(act)
                    val vocabPath = Tokenizer.vocabFile(act).absolutePath
                    val cancelled = { TokenizeJob.cancelRequested }
                    val progress = { r: Long, tk: Long -> TokenizeJob.progress(r, tk) }
                    val outFile: File?
                    val outDoc: DocumentFile?
                    val res: JSONObject
                    if (safTarget.saf) {
                        val dir = Storage.safTokenDir(act, true) ?: throw RuntimeException("cannot create ima/tokenized on the storage folder")
                        outDoc = dir.createFile("application/octet-stream", outName) ?: throw RuntimeException("cannot create $outName on the storage folder")
                        outFile = null
                        try {
                            val ins = (if (srcDoc != null) act.contentResolver.openInputStream(srcDoc.uri) else FileInputStream(srcFile!!))
                                ?: throw RuntimeException("cannot open $srcName")
                            res = ins.use { i -> Tokenizer.tokenizeStreamTo(i, { act.contentResolver.openOutputStream(outDoc.uri) }, vocabPath, codeDomain, progress, cancelled) }
                            if (!res.optBoolean("ok")) throw RuntimeException(res.optString("error"))
                        } catch (t: Throwable) {
                            // Do not leave an empty .tokens document on the card when reading or tokenizing fails.
                            runCatching { outDoc?.delete() }
                            throw t
                        }
                    } else {
                        val of = File(Engine.tokenizedDir(), outName)
                        outFile = of
                        outDoc = null
                        if (srcFile != null) {
                            // Parallel native encoder: internal raw file to internal .tokens file.
                            res = Tokenizer.encodeFileParallel(act, srcFile, of, codeDomain, progress, cancelled)
                        } else {
                            val ins = act.contentResolver.openInputStream(srcDoc!!.uri)
                                ?: throw RuntimeException("cannot open $srcName")
                            res = ins.use { i -> Tokenizer.tokenizeStream(i, of, vocabPath, codeDomain, progress, cancelled) }
                        }
                        if (!res.optBoolean("ok")) throw RuntimeException(res.optString("error"))
                    }
                    // Record token count and tokenized file location in the manifest for this raw file.
                    for (i in 0 until arr.length()) {
                        val f = arr.getJSONObject(i)
                        if (matchEntry(f)) {
                            f.put("tokens", res.optLong("tokens")).put("tokenName", outName)
                            if (outFile != null) f.put("tokenStorage", "app").put("tokenFile", outFile.absolutePath).put("tokenUri", "")
                            else f.put("tokenStorage", "saf").put("tokenFile", "saf:ima/tokenized/$outName").put("tokenUri", outDoc!!.uri.toString())
                        }
                    }
                    Datasets.saveManifest(act, manifest)
                    act.runOnUiThread {
                        val via = if (res.has("threads")) fmtUs(" · parallel, %d threads, %.0f ms", res.optInt("threads"), res.optDouble("ms", 0.0)) else ""
                        // v1.49.16: the job result goes to the Token stream card's job line (TokenizeJob).
                        // v1.49.17: the count is text tokens (the stream adds the markers).
                        // v1.49.18: one doneNote() text for the job line and the toast.
                        val note = TokenizeJob.doneNote(res.optLong("tokens"), outName, via)
                        TokenizeJob.end(TokenizeJob.Phase.DONE, note)
                        act.toast("Tokenized: $note" + (if (outDoc != null) " on " + safTarget.label else ""))
                        // Pass the key of the new stream itself (path or URI), not its name: an
                        // internal file and a microSD file can share a name (v1.30.1).
                        refreshTokens(if (outFile != null) outFile.absolutePath else outDoc!!.uri.toString())
                        refresh()
                    }
                } catch (t: Throwable) {
                    val msg = t.message ?: t.toString()
                    act.runOnUiThread {
                        if (msg == Tokenizer.CANCELLED) {
                            TokenizeJob.end(TokenizeJob.Phase.CANCELLED)
                            act.toast("Tokenization cancelled")
                        } else {
                            TokenizeJob.end(TokenizeJob.Phase.FAILED, msg)
                            act.toast("Tokenization failed: $msg")
                        }
                        refreshTokens()
                        refresh()
                    }
                }
            }
        }.setNegativeButton("Cancel", null)
        dlg.show()
    }

    /** Current Configuration form as domain values (without the rate, which belongs to the live session). */
    private fun currentForm(): TrainingForm.Form = TrainingForm.Form(
        optimizer = TrainingForm.OPTIMIZERS[optSpinner.selectedItemPosition.coerceIn(0, TrainingForm.OPTIMIZERS.size - 1)],
        chunkTokens = TrainingForm.CHUNK_TOKENS[chunkSpinner.selectedItemPosition.coerceIn(0, TrainingForm.CHUNK_TOKENS.size - 1)],
        maxChunks = maxValidChunks,
        fixedCycles = TrainingForm.CYCLES[cyclesSpinner.selectedItemPosition.coerceIn(0, TrainingForm.CYCLES.size - 1)],
        ckptEvery = TrainingForm.CKPT_EVERY[ckptSpinner.selectedItemPosition.coerceIn(0, TrainingForm.CKPT_EVERY.size - 1)],
        recurrent = swRecurrent.isChecked,
        adaptive = swAdaptive.isChecked,
        engram = swEngram.isChecked,
        ngram = swNgram.isChecked,
        assoc = swAssoc.isChecked,
        mtp = swMtp.isChecked,
        acl = swAcl.isChecked,
        binKv = swBinKv.isChecked
    )

    /** Engine config of the current widgets: the form (one owner: TrainingForm.configJson) plus the live rate. */
    private fun configJson(): String = TrainingForm.configJson(TrainingForm.clamped(currentForm()), liveRate())

    /** Non-Configuration Training-tab inputs as a form (v1.30.0); the saved prefs hold this directly. */
    private fun currentExtras(): TrainingExtras.Form = TrainingExtras.Form(
        tokenKey = selectedTokenKey ?: tokenFiles.getOrNull(tokenSpinner.selectedItemPosition)?.key ?: "",
        prompt = if (::genPrompt.isInitialized) genPrompt.text.toString() else TrainingExtras.DEFAULT_PROMPT,
        scope = if (::genScope.isInitialized) genScope.selectedItemPosition else TrainingExtras.DEFAULT_SCOPE,
        domain = if (::genDomain.isInitialized) genDomain.selectedItemPosition else TrainingExtras.DEFAULT_DOMAIN,
        maxTokens = maxValidGenMax
    )

    private fun saveExtras() { TrainingExtras.save(act, TrainingExtras.clamped(currentExtras())) }

    private fun liveRate(): Double =
        PrototypeFormat.RATE_CHOICES[scaleSpinner.selectedItemPosition.coerceIn(0, PrototypeFormat.RATE_CHOICES.size - 1)]

    private fun startTraining() {
        if (Engine.training) { act.toast("Training is already running"); return }
        if (tokenFiles.isEmpty() || tokenSpinner.selectedItemPosition >= tokenFiles.size) refreshTokens()
        if (tokenFiles.isEmpty() || tokenSpinner.selectedItemPosition >= tokenFiles.size) { act.toast("No tokenized file: tokenize a raw dataset first"); return }
        val tf = tokenFiles[tokenSpinner.selectedItemPosition]
        // Read the clamped form (the same owner as the saved settings and the engine config), save
        // it again and show the clamped max-chunks count in the field.
        val form = TrainingForm.clamped(currentForm())
        TrainingForm.save(act, form)
        maxValidChunks = form.maxChunks
        if (maxChunksEdit.text.toString().toIntOrNull() != form.maxChunks) maxChunksEdit.setText(form.maxChunks.toString())
        val maxChunks = form.maxChunks
        val chunk = form.chunkTokens
        val ckptEvery = form.ckptEvery
        val cfgOk = Engine.setConfig(TrainingForm.configJson(form, liveRate()))
        if (!cfgOk) { act.toast("Config rejected"); return }
        val name = "run_" + android.text.format.DateFormat.format("MMdd_HHmmss", System.currentTimeMillis()).toString()
        // Resume from previous checkpoint if one was loaded: store offset 0 (loaded checkpoint already has weights).
        val ed = Storage.prefs(act).edit()
            .putInt("train_max_chunks", maxChunks)
            .putInt("train_chunk_tokens", chunk)
            .putInt("train_ckpt_every", ckptEvery)
            .putLong("train_resume_tokens", 0L)
            .putString("train_ckpt_name", name)
        if (tf.file != null) ed.putString("train_token_file", tf.file.absolutePath).putString("train_token_uri", "")
        else ed.putString("train_token_file", "").putString("train_token_uri", tf.uri?.toString() ?: "")
        ed.apply()
        val i = Intent(act, TrainingService::class.java).setAction(TrainingService.ACTION_START)
        act.startForegroundService(i)
        act.toast("Training started in foreground service")
    }

    private fun togglePause() {
        val st = Engine.refreshStatus()
        val paused = st.optBoolean("paused", false)
        Engine.pause(!paused)
        pauseBtn.text = if (paused) "Pause" else "Resume"
        act.toast(if (paused) "Resumed" else "Paused")
    }

    private fun saveNow() {
        val name = "manual_" + android.text.format.DateFormat.format("MMdd_HHmmss", System.currentTimeMillis()).toString()
        thread {
            val r = Engine.saveCheckpoint(name)
            act.runOnUiThread { act.toast(if (r.optBoolean("ok")) "Checkpoint saved: $name" else "Save failed: ${r.optString("error")}") }
        }
    }

    private fun loadLatest() {
        val list = CheckpointStore.list(act).filter { it.valid }
        if (list.isEmpty()) { act.toast("No valid checkpoints found"); return }
        val latest = list.first()
        thread {
            val r = Engine.loadCheckpoint(latest.dir.absolutePath)
            act.runOnUiThread {
                act.toast(if (r.optBoolean("ok")) "Loaded ${latest.name}" else "Load failed: ${r.optString("error")}")
                pauseBtn.text = "Pause"
            }
        }
    }

    private fun runGenerate() {
        if (Engine.training) { act.toast("Stop training before generating"); return }
        // The clamped inputs are saved again and shown back, like the Configuration form on a run (v1.30.0).
        val ex = TrainingExtras.clamped(currentExtras())
        TrainingExtras.save(act, ex)
        maxValidGenMax = ex.maxTokens
        if (genMax.text.toString().toIntOrNull() != ex.maxTokens) genMax.setText(ex.maxTokens.toString())
        if (genPrompt.text.toString() != ex.prompt) genPrompt.setText(ex.prompt)
        val prompt = ex.prompt
        val scope = ex.scope // 0 auto, 1..5 explicit
        val domain = ex.domain
        val maxTok = ex.maxTokens
        genOut.text = "Generating…"
        thread {
            try {
                if (Tokenizer.handle == 0L) Tokenizer.load(act)
                val promptIds: IntArray = if (Tokenizer.handle != 0L) intArrayOf(1) + Tokenizer.encode(prompt) else IntArray(0) { (prompt.toByteArray().getOrNull(it)?.toInt()?.and(0xFF) ?: 0) + 16 }
                val vmax = if (Tokenizer.handle != 0L) Tokenizer.info(act).optInt("vocabSize", 0) else 0
                val vmin = if (vmax > 16) 16 else 0
                val c = AutoPrototype.maskedCompletion(promptIds, maxTok, vmin, vmax, scope, domain)
                val ids = c.optJSONArray("tokens") ?: JSONArray()
                val arr = IntArray(ids.length()) { ids.optInt(it) }
                val text = if (Tokenizer.handle != 0L) c.optString("text") else arr.joinToString(" ")
                val mlo = c.optInt("maskMin"); val mhi = c.optInt("maskMax")
                act.runOnUiThread {
                    genOut.text = "completion: $text\n" +
                        "tokens: ${arr.joinToString(" ")}\n" +
                        "vocab mask: [$mlo, $mhi) " + (if (mlo > 0 && mhi > mlo) "(byte tokens + merges)" else "(all 256,000 ids; no vocabulary loaded)") + "\n" +
                        "all ids inside mask: ${c.optBoolean("inMask")}\n" +
                        "scope: ${scopeName(c.optInt("scope"))} · boundary: ${boundaryName(c.optInt("boundary"))} · cycles: ${c.optInt("cycles")}\n" +
                        "draft checks: ${c.optInt("draftChecks")} · accepted: ${c.optInt("acceptedDrafts")} · acceptance: ${fmtUs("%.1f%%", c.optDouble("acceptanceRate", 0.0) * 100)}\n" +
                        "stopped by boundary: ${c.optBoolean("stoppedByBoundary")} · ${fmtUs("%.0f ms", c.optDouble("ms", 0.0))}"
                }
            } catch (t: Throwable) { act.runOnUiThread { genOut.text = "Generation error: ${t.message}" } }
        }
    }

    private fun scopeName(s: Int) = listOf("word", "phrase", "sentence", "paragraph", "structural block").getOrElse(s) { "?" }
    private fun boundaryName(b: Int) = listOf("word", "phrase", "sentence", "paragraph", "function", "class", "code block").getOrElse(b) { "none" }


    override fun refresh() {
        if (!::stateText.isInitialized) return
        if (tokenFiles.isEmpty() && (lastTokenScan == 0L || android.os.SystemClock.elapsedRealtime() - lastTokenScan > 5000)) refreshTokens()
        // v1.49.19: one TokenizeJob.state snapshot for the Cancel button and the job line, so both
        // describe the same job.
        val job = TokenizeJob.state
        // v1.49.21: one rule (TokenizeJob.isRunning) for the Cancel button and the Tokenize button.
        val running = TokenizeJob.isRunning(job)
        if (::cancelTokBtn.isInitialized) {
            cancelTokBtn.visibility = if (running) View.VISIBLE else View.GONE
            cancelTokBtn.isEnabled = running && !job.cancelRequested
            cancelTokBtn.text = if (job.cancelRequested) "Cancelling…" else "Cancel tokenization"
        }
        // v1.49.20: the Tokenize button looks inactive while a job runs (same snapshot, same
        // rule; tokenizeRaw() keeps its toast guard for a tap in the same frame).
        if (::tokenizeRawBtn.isInitialized) tokenizeRawBtn.isEnabled = !running
        // v1.49.22: Delete stream… is enabled only when a stream is selected and no job or training
        // run can read it (TokenStreams.disabledReason, the same rule as the tap guard).
        if (::deleteTokBtn.isInitialized) deleteTokBtn.isEnabled = TokenStreams.disabledReason(
            running, Engine.training, tokenFiles.getOrNull(tokenSpinner.selectedItemPosition) != null) == null
        // v1.49.16: the tokenization job has its own status line in the Token stream card (progress
        // while it runs, then the result); written only here from TokenizeJob. stateText below shows
        // the training state only.
        if (::tokenJobText.isInitialized) {
            val jobLine = TokenizeJob.statusLine(job)
            tokenJobText.text = jobLine
            tokenJobText.visibility = if (jobLine.isEmpty()) View.GONE else View.VISIBLE
        }
        val st = Engine.refreshStatus()
        val state = st.optString("state", "idle")
        val stateLine = "State: $state" + (if (st.optBoolean("paused")) " (paused)" else "") + (if (st.optString("error").isNotEmpty()) "\nerror: ${st.optString("error")}" else "")
        stateText.text = stateLine
        kvs["State"]?.set(state + (if (Engine.training) " · service active" else ""))
        kvs["Chunks"]?.set("${st.optLong("chunksDone")} / ${if (st.optLong("chunksTarget") > 0) st.optLong("chunksTarget") else "∞"} (total ${st.optLong("chunksTotal")})")
        kvs["Tokens (run)"]?.set("${st.optLong("tokensThisRun")} (model ${st.optLong("modelProcessedTokens")})")
        val tps = st.optDouble("tokensPerSec", 0.0)
        kvs["Tokens/s"]?.set(fmtUs("%.4f tok/s · %.1f ms/token", tps, if (tps > 0) 1000.0 / tps else 0.0))
        kvs["Elapsed"]?.set(fmtUs("%.2f s", st.optDouble("sessionMs", 0.0) / 1000.0))
        val cTarget = st.optLong("chunksTarget"); val cDone = st.optLong("chunksDone")
        val eta = if (cTarget > cDone && tps > 0 && cDone > 0) {
            val perChunk = st.optLong("tokensThisRun").toDouble() / cDone
            ((cTarget - cDone) * perChunk / tps).toLong()
        } else -1L
        kvs["ETA"]?.set(if (eta >= 0) fmtUs("%d:%02d", eta / 60, eta % 60) else "–")
        fun d(k: String) = st.optDouble(k, -1.0).let { if (it < 0) "–" else fmtUs("%.4f", it) }
        kvs["Loss (EMA)"]?.set(d("loss"))
        kvs["Loss next-token"]?.set(d("lossNext"))
        kvs["Loss MTP"]?.set(d("lossMtp"))
        kvs["Loss halt"]?.set(d("lossHalt"))
        kvs["Loss ponder"]?.set(d("lossPonder"))
        kvs["Loss scope"]?.set(d("lossScope"))
        kvs["Loss boundary"]?.set(d("lossBoundary"))
        kvs["Avg recurrent depth"]?.set(if (st.optLong("tokensThisRun") > 0) fmtUs("%.3f", st.optDouble("avgCycles", 0.0)) else "–")
        kvs["Flip rate"]?.set(fmtUs("%.3e · total flips %d", st.optDouble("flipRate", 0.0), st.optLong("flipsTotal")))
        kvs["Top-1 acc"]?.set(fmtUs("%.2f%%", st.optDouble("top1Acc", 0.0) * 100))
        kvs["MTP top-1 acc"]?.set(fmtUs("%.2f%%", st.optDouble("mtpTop1Acc", 0.0) * 100))
        kvs["Scope acc"]?.set(fmtUs("%.2f%%", st.optDouble("scopeAcc", 0.0) * 100))
        kvs["Boundary acc"]?.set(fmtUs("%.2f%%", st.optDouble("boundaryAcc", 0.0) * 100))
        kvs["Engram hit rate"]?.set(fmtUs("%.2f%%", st.optDouble("engramHitRate", 0.0) * 100))
        kvs["Engram confidence"]?.set(fmtUs("%.3f", st.optDouble("engramConfidence", 0.0)))
        val series = st.optJSONArray("lossNextSeries")
        if (series != null && series.length() > 0) {
            val list = ArrayList<Float>()
            for (i in 0 until series.length()) list.add(series.optDouble(i, 0.0).toFloat())
            chart.series = list
        }
        val series2 = st.optJSONArray("lossSeries")
        if (series2 != null && series2.length() > 0) {
            val list = ArrayList<Float>()
            for (i in 0 until series2.length()) list.add(series2.optDouble(i, 0.0).toFloat())
            chart2.series = list
        }
        val dh = st.optJSONArray("depthHist")
        depthHist.values = IntArray(5) { dh?.optInt(it, 0) ?: 0 }
        val sh = st.optJSONArray("scopeHist")
        scopeHist.values = IntArray(5) { sh?.optInt(it, 0) ?: 0 }
    }
}
