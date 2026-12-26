package com.iqmax.ima

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.concurrent.thread

class VocabularyScreen(act: MainActivity) : Screen(act) {
    override val title = "Vocabulary"
    private lateinit var infoText: TextView
    private lateinit var sourceSpinner: Spinner
    private lateinit var sampleSpinner: Spinner
    private lateinit var progressBar: ProgressBar
    private lateinit var progressText: TextView
    private lateinit var buildBtn: android.widget.Button
    private lateinit var testInput: EditText
    private lateinit var testOut: TextView
    private data class RawSource(val label: String, val size: Long, val name: String, val file: File?, val uri: Uri?, val datasetId: String)
    private var sources: List<RawSource> = emptyList()
    private var lastSourceScan = 0L
    /** Key of the raw source chosen in the spinner; kept while that source still exists. */
    private var selectedSourceKey: String? = null
    private var trainerHandle = 0L
    @Volatile private var building = false
    @Volatile private var cancelBuild = false
    private val main = Handler(Looper.getMainLooper())
    /** True while the saved inputs are put into the widgets (v1.30.0): listeners do not save then. */
    private var loadingForm = false

    override fun build(): View {
        // build() makes new views on every tab switch: clear the scanned-source cache so the first
        // refresh() rescans and refills the spinner instead of "(no raw text files found)".
        sources = emptyList(); lastSourceScan = 0L
        loadingForm = true
        // Saved Vocabulary-tab inputs (v1.30.0: VocabularyForm, vocab_form_json).
        val saved = VocabularyForm.clamped(VocabularyForm.load(act))
        selectedSourceKey = saved.sourceKey.ifEmpty { null }
        val c = act.vbox()
        val info = act.card("Tokenizer version lock", "IAM byte-level BPE (Rust, Android NDK). Token ids are frozen after construction: any change to the vocabulary file breaks the SHA-256 trailer.")
        infoText = act.label("", 12f, Palette.text, mono = true)
        info.addV(infoText)
        info.addRow(
            act.button("Load / reload") { Tokenizer.load(act); showInfo() },
            act.button("Export…") { exportVocab() }
        )
        c.addView(info)

        val build = act.card("Construct vocabulary (256,000 tokens)", "Target is fixed at 256,000 (16 special + 256 byte tokens + 255,728 merges). Training is incremental and bounded by the sample budget.")
        build.addV(act.label("Raw text source (from downloaded datasets or app files):", 11f, Palette.dim))
        sourceSpinner = act.darkSpinner(listOf("(no raw text files found)"))
        // refreshSources() keeps loadingForm true while it swaps the adapter and calls select(idx),
        // so a rebuild callback never saves a transient key (v1.30.1 position guard removed in v1.30.2).
        sourceSpinner.onSelect { pos ->
            sources.getOrNull(pos)?.let { selectedSourceKey = sourceKey(it) }
            if (!loadingForm) saveForm()
        }
        build.addV(sourceSpinner)
        build.addRow(
            act.button("Rescan sources") { refreshSources() },
            act.button("Import text via SAF") { importText() }
        )
        build.addV(act.label("Sample budget:", 11f, Palette.dim))
        sampleSpinner = act.darkSpinner(VocabularyForm.SAMPLE_MB.map { "$it MB" }, saved.sampleIndex)
        sampleSpinner.onSelect { if (!loadingForm) saveForm() }
        build.addV(sampleSpinner)
        progressBar = ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal).apply { max = 1000 }
        build.addV(progressBar)
        progressText = act.label(if (building) "Build in progress…" else "Idle.", 11f, Palette.text, mono = true)
        build.addV(progressText)
        buildBtn = act.button("Build vocabulary", primary = true) { startBuild() }
        build.addRow(
            buildBtn,
            act.button("Cancel") { cancelBuild = true; progressText.text = "Cancelling…" }
        )
        val warn = act.label("Note: a 256K vocabulary needs a large, diverse corpus. With a small sample the trainer stops when no pair occurs twice and reports that the target was not reached. It never pretends the vocabulary is 256K when it is not.", 11f, Palette.warn)
        build.addV(warn)
        c.addView(build)

        val test = act.card("Tokenization test & fragmentation", "Encode/decode roundtrip using the loaded vocabulary.")
        testInput = act.edit("Hello, IMA! The recurrent controller decides when a sentence is complete. fn main() { let x = 42; }")
        test.addV(testInput)
        test.addRow(act.button("Encode / decode", primary = true) { runTest() }, act.button("Reload") { Tokenizer.load(act); showInfo() })
        testOut = act.label("", 12f, Palette.text, mono = true)
        test.addV(testOut)
        c.addView(test)
        loadingForm = false
        return act.screenScroll(c)
    }

    /** Current Vocabulary-tab inputs as a form (v1.30.0); the saved prefs hold this directly. */
    private fun currentForm(): VocabularyForm.Form = VocabularyForm.Form(
        sourceKey = selectedSourceKey ?: sources.getOrNull(sourceSpinner.selectedItemPosition)?.let { sourceKey(it) } ?: "",
        sampleIndex = if (::sampleSpinner.isInitialized) sampleSpinner.selectedItemPosition else VocabularyForm.DEFAULT_SAMPLE_INDEX
    )

    private fun saveForm() { VocabularyForm.save(act, VocabularyForm.clamped(currentForm())) }

    override fun refresh() {
        if (!::infoText.isInitialized) return
        showInfo()
        if (sources.isEmpty() && (lastSourceScan == 0L || android.os.SystemClock.elapsedRealtime() - lastSourceScan > 5000)) refreshSources()
    }

    private fun showInfo() {
        val info = Tokenizer.info(act)
        infoText.text = if (info.optBoolean("loaded")) {
            val js = info.optJSONArray("specialTokens")
            "loaded: true\nvocab size: ${info.optInt("vocabSize")} (target 256000)\nmerges: ${info.optInt("merges")}\nbase tokens: ${info.optInt("baseTokens")}\nlock hash: ${info.optString("hash")}\nfile: ${Tokenizer.vocabFile(act).absolutePath} (${fmtBytes(Tokenizer.vocabFile(act).length())})\nspecials: $js"
        } else "loaded: false — no vocabulary file yet at ${Tokenizer.vocabFile(act).absolutePath}"
    }

    private fun sourceKey(s: RawSource) = s.file?.absolutePath ?: s.uri?.toString() ?: s.name

    private fun refreshSources() {
        val wasLoading = loadingForm
        loadingForm = true
        val prevKey = selectedSourceKey ?: sources.getOrNull(sourceSpinner.selectedItemPosition)?.let { sourceKey(it) }
        val prevPos = sourceSpinner.selectedItemPosition
        val list = ArrayList<RawSource>()
        val man = Datasets.loadManifest(act)
        val arr = man.optJSONArray("files") ?: JSONArray()
        fun datasetOf(path: String, uri: String): String {
            for (i in 0 until arr.length()) {
                val f = arr.getJSONObject(i)
                if ((path.isNotEmpty() && f.optString("file") == path) || (uri.isNotEmpty() && f.optString("uri") == uri)) return f.optString("id")
            }
            return ""
        }
        val root = act.getExternalFilesDir(null) ?: act.filesDir
        val raw = File(root, "raw")
        if (raw.exists()) raw.walkTopDown().filter { it.isFile && !it.name.endsWith(".part") && it.length() > 0 && it.length() < 900L * 1024 * 1024 }.forEach {
            list.add(RawSource("[internal] ${it.name} (${fmtBytes(it.length())})", it.length(), it.name, it, null, datasetOf(it.absolutePath, "")))
        }
        val imported = File(act.filesDir, "imported").apply { mkdirs() }
        imported.listFiles()?.filter { it.isFile }?.forEach {
            list.add(RawSource("[imported] ${it.name} (${fmtBytes(it.length())})", it.length(), it.name, it, null, ""))
        }
        val t = Storage.target(act)
        val tag = if (t.removable) "[microSD]" else "[SAF]"
        if (t.saf && t.ok) {
            for ((doc, _) in Storage.safRawDocs(act)) {
                val name = doc.name ?: continue
                val size = doc.length()
                if (size <= 0) continue
                list.add(RawSource("$tag $name (${fmtBytes(size)})", size, name, null, doc.uri, datasetOf("", doc.uri.toString())))
            }
        }
        sources = list.sortedByDescending { it.size }.take(80)
        lastSourceScan = android.os.SystemClock.elapsedRealtime()
        val names = if (sources.isEmpty()) listOf("(no raw text files found)") else sources.map { it.label }
        sourceSpinner.adapter = android.widget.ArrayAdapter(act, android.R.layout.simple_spinner_item, names).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        val idx = restoreIndex(sources, { sourceKey(it) }, prevKey, prevPos)
        sourceSpinner.select(idx)
        selectedSourceKey = sources.getOrNull(idx)?.let { sourceKey(it) }
        loadingForm = wasLoading
    }

    private fun importText() {
        act.pickOpenFile(this, PickAction.IMPORT_TEXT)
    }

    /** SAF picker results: imported raw text and the exported vocabulary file (also after an activity recreation). */
    override fun onPick(action: String, uri: Uri?, arg: String) {
        if (uri == null) return
        when (action) {
            PickAction.IMPORT_TEXT -> thread {
                try {
                    val dst = File(File(act.filesDir, "imported").apply { mkdirs() }, "imported_" + System.currentTimeMillis() + ".txt")
                    act.contentResolver.openInputStream(uri)?.use { ins -> FileOutputStream(dst).use { ins.copyTo(it) } }
                    main.post {
                        if (!::sourceSpinner.isInitialized) return@post
                        act.toast("Copied ${fmtBytes(dst.length())} into app storage")
                        refreshSources()
                        val idx = sources.indexOfFirst { it.file?.absolutePath == dst.absolutePath }
                        if (idx >= 0) { sourceSpinner.select(idx); selectedSourceKey = sourceKey(sources[idx]) }
                    }
                } catch (t: Throwable) { main.post { act.toast("Import failed: ${t.message}") } }
            }
            PickAction.EXPORT_VOCAB -> {
                val f = Tokenizer.vocabFile(act)
                if (!f.exists()) { act.toast("No vocabulary file to export"); return }
                thread {
                    try {
                        act.contentResolver.openOutputStream(uri)?.use { out -> FileInputStream(f).use { it.copyTo(out) } }
                        main.post { act.toast("Vocabulary exported") }
                    } catch (t: Throwable) { main.post { act.toast("Export failed: ${t.message}") } }
                }
            }
            else -> act.toast("Unknown picker action: $action")
        }
    }

    private fun startBuild() {
        if (building) { act.toast("Vocabulary build already running"); return }
        if (sources.isEmpty()) { refreshSources(); if (sources.isEmpty()) { act.toast("No raw text source: download a dataset first"); return } }
        val src = sources[sourceSpinner.selectedItemPosition.coerceIn(0, sources.size - 1)]
        val budgetBytes = VocabularyForm.SAMPLE_MB[sampleSpinner.selectedItemPosition.coerceIn(0, VocabularyForm.SAMPLE_MB.size - 1)].toLong() * 1024 * 1024
        building = true; cancelBuild = false
        progressBar.progress = 0
        val out = Tokenizer.vocabFile(act)
        thread {
            var tmpSrc: File? = null
            try {
                val srcPath: String
                if (src.file != null) srcPath = src.file.absolutePath
                else {
                    // The native trainer reads a file path. For a microSD (SAF) source, copy at most the
                    // sample budget into a temporary file; the trainer never reads more than maxBytes.
                    main.post { progressText.text = "Copying up to ${fmtBytes(budgetBytes)} from ${src.name} (SAF)…" }
                    val tmpDir = File(act.cacheDir, "tok_src").apply { mkdirs() }
                    tmpDir.listFiles()?.forEach { it.delete() }
                    val f = File(tmpDir, "sample.bin")
                    tmpSrc = f
                    val ins = act.contentResolver.openInputStream(src.uri!!) ?: throw RuntimeException("cannot open SAF source ${src.name}")
                    ins.use { i -> FileOutputStream(f).use { o ->
                        val buf = ByteArray(1 shl 16)
                        var left = budgetBytes
                        while (left > 0) {
                            val n = i.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                            if (n <= 0) break
                            o.write(buf, 0, n)
                            left -= n
                        }
                    } }
                    srcPath = f.absolutePath
                }
                val h = TokNative.nativeTrainerCreate(srcPath, 256000, budgetBytes)
                trainerHandle = h
                if (h == 0L) { main.post { progressText.text = "Trainer allocation failed" }; building = false; return@thread }
                var last = JSONObject()
                while (!cancelBuild) {
                    val p = JSONObject(TokNative.nativeTrainerStep(h, 2000))
                    last = p
                    val merges = p.optInt("merges"); val target = 256000 - 272
                    main.post {
                        progressBar.progress = ((merges.toLong() * 1000) / target).toInt().coerceIn(0, 1000)
                        progressText.text = "merges ${p.optInt("merges")} / $target · vocab ${p.optInt("vocabSize")} · unique words ${p.optInt("uniqueWords")}\nbytes read ${fmtBytes(p.optLong("bytesRead"))} of ${fmtBytes(p.optLong("maxBytes"))} · best pair count ${p.optLong("bestPairCount")} · elapsed ${String.format("%.1f", p.optDouble("elapsedMs") / 1000.0)} s"
                    }
                    if (p.optBoolean("done")) break
                }
                if (cancelBuild) {
                    TokNative.nativeTrainerFree(h); trainerHandle = 0L
                    main.post { progressText.text = "Build cancelled. Nothing was saved."; building = false }
                    return@thread
                }
                val fin = JSONObject(TokNative.nativeTrainerFinish(h, out.absolutePath))
                TokNative.nativeTrainerFree(h); trainerHandle = 0L
                main.post {
                    building = false
                    if (fin.optBoolean("ok")) {
                        Tokenizer.load(act)
                        showInfo()
                        val reached = fin.optBoolean("targetReached")
                        progressText.text = (if (reached) "Vocabulary saved: ${fin.optInt("vocabSize")} tokens, target 256,000 reached.\n" else
                            "⚠ Corpus exhausted: saved ${fin.optInt("vocabSize")} tokens — target 256,000 NOT reached (${fin.optInt("merges")} merges). Add more raw text and rebuild; the lock hash changed.\n") +
                            "hash: ${fin.optString("hash")}\nlast progress: ${last.optString("bestPairCount")} best pair count"
                        progressBar.progress = if (reached) 1000 else ((fin.optInt("vocabSize").toLong() * 1000) / 256000).toInt().coerceIn(0, 999)
                    } else progressText.text = "Save failed: ${fin.optString("error")}"
                }
            } catch (t: Throwable) {
                building = false
                main.post { progressText.text = "Build error: ${t.message}" }
            } finally {
                tmpSrc?.delete()
                tmpSrc?.parentFile?.delete()
            }
        }
    }

    private fun runTest() {
        if (Tokenizer.handle == 0L && !Tokenizer.load(act)) { testOut.text = "No vocabulary loaded."; return }
        val text = testInput.text.toString()
        val ids = Tokenizer.encode(text)
        val back = Tokenizer.decode(ids)
        val shown = ids.take(28).joinToString(" ")
        testOut.text = "tokens: ${ids.size} · chars/token: ${String.format("%.2f", text.length.toFloat() / ids.size.coerceAtLeast(1))}\nids: $shown${if (ids.size > 28) " …" else ""}\nroundtrip: ${if (back == text) "exact match ✓" else "MISMATCH ✗"}\ndecoded: $back"
    }

    private fun exportVocab() {
        val f = Tokenizer.vocabFile(act)
        if (!f.exists()) { act.toast("No vocabulary file to export"); return }
        act.createDoc("ima_256k.imavocab", this, PickAction.EXPORT_VOCAB)
    }
}
