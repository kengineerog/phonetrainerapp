package com.iqmax.ima

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.concurrent.thread

/**
 * Process-wide state of the checkpoint import and export jobs. The worker thread outlives the
 * screen that started it (tab switch or activity recreation), so progress, result and the
 * running flags live here; only one import and one export run at a time per process. [ui] is the
 * Checkpoints screen that currently shows the job state; a new screen replaces it and the old
 * screen clears it in [Screen.onDestroy].
 */
object CheckpointJobs {
    private val main = Handler(Looper.getMainLooper())
    @Volatile var exportResult = ""
    @Volatile var exportProgress = ""
    @Volatile var exporting = false
    @Volatile var importResult = ""
    @Volatile var importProgress = ""
    @Volatile var importing = false
    @Volatile var ui: Ui? = null

    interface Ui {
        /** Main thread: refresh the status text; [reload] also rebuilds the card list when a checkpoint changed. */
        fun jobStatus(reload: Boolean)
        /** Main thread: show a toast for a finished job. */
        fun jobToast(msg: String)
    }

    /** Main thread: live progress refresh. */
    fun postStatus() { main.post { ui?.jobStatus(false) } }

    /** Main thread: finished job (status, card list and toast). */
    fun postDone(msg: String) {
        main.post {
            val u = ui ?: return@post
            u.jobStatus(true)
            u.jobToast(msg)
        }
    }
}

class CheckpointsScreen(act: MainActivity) : Screen(act) {
    override val title = "Checkpoints"
    private lateinit var listBox: LinearLayout
    private lateinit var statusText: TextView
    private val main = Handler(Looper.getMainLooper())
    private var verifyResult = ""
    /** Last engine session line (main thread only), reused by export and import ticks. */
    private var engineLine = ""
    /** Signature of the checkpoint cards currently in listBox; null until the list was drawn once. */
    private var listSig: String? = null
    private val jobsUi = object : CheckpointJobs.Ui {
        override fun jobStatus(reload: Boolean) {
            if (reload) refresh() else updateStatus(false)
        }

        override fun jobToast(msg: String) = act.toast(msg)
    }

    override fun onDestroy() {
        if (CheckpointJobs.ui === jobsUi) CheckpointJobs.ui = null
    }

    override fun build(): View {
        CheckpointJobs.ui = jobsUi
        val c = act.vbox()
        c.addView(act.card("Checkpoints & crash recovery", "Each checkpoint directory holds weights.bin (32 MB binary weights), optimizer.bin (32 MB binary momentum), kv.bin (binary KV cache), engram_index.bin, optimizer_meta.bin, state.json and a manifest.sha256 written last, plus the sidecars vocab.lock (vocabulary lock hash) and stream.json (fingerprint of the token stream the run trained on; automatic prototype runs only). Loading verifies the manifest before accepting any file. Export .zip writes the whole directory as a zip archive (entries stored byte for byte, top folder = checkpoint name) through Android's document picker; Import .zip reads such an archive back into app storage after checking its manifest, and refuses a name that already exists."))
        val top = act.card("Actions")
        top.addRow(
            act.button("Refresh") { refresh() },
            act.button("Save checkpoint", primary = true) {
                if (Engine.training) { act.toast("Training is running: wait until it ends or stop it before saving"); return@button }
                val name = "manual_" + android.text.format.DateFormat.format("MMdd_HHmmss", System.currentTimeMillis()).toString()
                thread {
                    val r = Engine.saveCheckpoint(name)
                    main.post { act.toast(if (r.optBoolean("ok")) "Saved $name" else "Save failed: ${r.optString("error")}"); refresh() }
                }
            },
            act.button("Import .zip…") { importCheckpoint() }
        )
        statusText = act.label("", 11f, Palette.dim, mono = true)
        top.addV(statusText)
        listSig = null
        c.addView(top)
        listBox = act.vbox()
        c.addView(listBox)
        return act.screenScroll(c)
    }

    override fun refresh() {
        if (!::listBox.isInitialized) return
        val list = CheckpointStore.list(act)
        val sig = list.joinToString("|") { "${it.name}:${it.modified}:${it.bytes}:${it.valid}" }
        // refresh() runs every 1.5 s. Replacing the cards on every tick would steal taps from the
        // Load/Verify/Delete buttons, so the list is redrawn only when a checkpoint changed.
        // listSig is null before the first draw (also for an empty list), so the "No checkpoints
        // yet" message is added for an empty directory although its signature is "".
        if (sig != listSig) {
            listSig = sig
            listBox.removeAllViews()
            if (list.isEmpty()) {
                listBox.addView(act.label("No checkpoints yet. Start a training run; checkpoints are written every N chunks and at the end.", 12f, Palette.dim))
            }
            for (info in list) {
                val card = act.card(info.name + (if (info.valid) " · valid layout" else " · INCOMPLETE"), CheckpointStore.fmtTime(info.modified) + " · " + fmtBytes(info.bytes))
                val s = info.summary
                val nll = s.optDouble("lastNll", 0.0)
                val lock = if (info.vocabLock.isEmpty()) "not recorded" else info.vocabLock.take(16) + "…"
                val stream = info.stream?.let { "${it.short()} · ${String.format("%,d", it.tokens)} tokens" } ?: "not recorded"
                card.addV(act.label(
                    "optimizer: ${s.optString("optimizer", "?")} · tokens: ${s.optString("processedTokens", "?")} · steps: ${s.optString("steps", "?")}\n" +
                        "last NLL: ${if (nll > 0.0) String.format("%.4f", nll) else "n/a"} · cycles(last): ${s.optString("lastCycles", "n/a")} · flips: ${s.optString("flipsTotal", "?")}\n" +
                        "vocab lock: $lock\nstream: $stream",
                    11f, Palette.text, mono = true))
                card.addRow(
                    act.button("Load", primary = true) {
                        if (Engine.training) { act.toast("Training is running: wait until it ends or stop it before loading"); return@button }
                        thread {
                            val r = Engine.loadCheckpoint(info.dir.absolutePath)
                            main.post { act.toast(if (r.optBoolean("ok")) "Loaded ${info.name}" else "Load failed: ${r.optString("error")}") }
                        }
                    },
                    act.button("Verify") {
                        if (Engine.training) { act.toast("Training is running: wait until it ends or stop it before verifying"); return@button }
                        thread {
                            val r = Engine.loadCheckpoint(info.dir.absolutePath)
                            val msg = if (r.optBoolean("ok")) "${info.name}: manifest + blobs verified, loaded" else "${info.name}: verification failed — ${r.optString("error")}"
                            main.post {
                                verifyResult = msg
                                updateStatus()
                                act.toast(msg)
                            }
                        }
                    }
                )
                card.addRow(
                    act.button("Export .zip…") { exportCheckpoint(info) },
                    act.button("Delete") {
                        android.app.AlertDialog.Builder(act).setTitle("Delete ${info.name}?").setMessage("This removes the checkpoint directory permanently.")
                            .setPositiveButton("Delete") { _, _ -> info.dir.deleteRecursively(); refresh() }
                            .setNegativeButton("Cancel", null).show()
                    }
                )
                listBox.addView(card)
            }
        }
        updateStatus()
    }

    /**
     * Status text: verify result, export progress or last export, checkpoint directory and engine
     * session. Export ticks pass refreshEngine = false so they reuse the session line from the
     * last ticker refresh instead of calling into the engine on every progress update.
     */
    private fun updateStatus(refreshEngine: Boolean = true) {
        if (!::statusText.isInitialized) return
        if (refreshEngine || engineLine.isEmpty()) {
            val st = Engine.refreshStatus()
            engineLine = "engine: current session has ${st.optInt("modelSteps", 0)} steps / ${st.optLong("modelProcessedTokens", 0)} tokens"
        }
        val j = CheckpointJobs
        val ex = when {
            j.exportProgress.isNotEmpty() -> "export: ${j.exportProgress}\n"
            j.exportResult.isNotEmpty() -> "export: ${j.exportResult}\n"
            else -> ""
        }
        val im = when {
            j.importProgress.isNotEmpty() -> "import: ${j.importProgress}\n"
            j.importResult.isNotEmpty() -> "import: ${j.importResult}\n"
            else -> ""
        }
        statusText.text = (if (verifyResult.isNotEmpty()) "verify: $verifyResult\n" else "") + ex + im +
            "directory: ${Engine.checkpointsDir().absolutePath}\n$engineLine"
    }

    /** Reads a checkpoint zip archive (from the document picker) back into app storage. */
    private fun importCheckpoint() {
        if (CheckpointJobs.importing) { act.toast("A checkpoint import is already running"); return }
        CheckpointJobs.importing = true
        if (!act.pickOpenFile(this, PickAction.IMPORT_CHECKPOINT, mime = "application/zip")) CheckpointJobs.importing = false
    }

    /** Picker results for checkpoint import and export (also delivered after an activity recreation). */
    override fun onPick(action: String, uri: Uri?, arg: String) {
        when (action) {
            PickAction.IMPORT_CHECKPOINT -> if (uri == null) CheckpointJobs.importing = false else runImport(uri)
            PickAction.EXPORT_CHECKPOINT -> if (uri == null) CheckpointJobs.exporting = false else runExport(uri, arg)
            else -> act.toast("Unknown picker action: $action")
        }
    }

    private fun runImport(uri: Uri) {
        val j = CheckpointJobs
        j.importing = true
        j.importProgress = "reading archive…"
        j.importResult = ""
        j.postStatus()
        val resolver = act.applicationContext.contentResolver
        thread {
            var msg = "Import failed"
            try {
                var lastPost = 0L
                val r = CheckpointStore.importZip({ resolver.openInputStream(uri) }) { done ->
                    val now = System.currentTimeMillis()
                    if (now - lastPost >= 350) {
                        lastPost = now
                        j.importProgress = "reading archive: ${fmtBytes(done)}"
                        j.postStatus()
                    }
                }
                j.importProgress = ""
                if (r.optBoolean("ok")) {
                    val name = r.optString("name")
                    j.importResult = "$name · ${fmtBytes(r.optLong("bytes"))} · ${r.optInt("files")} files · ${r.optLong("ms")} ms"
                    msg = "Imported checkpoint $name"
                } else {
                    j.importResult = "failed — ${r.optString("error")}"
                    msg = "Import failed: ${r.optString("error")}"
                }
            } catch (t: Throwable) {
                j.importProgress = ""
                j.importResult = "failed — ${t.message}"
                msg = "Import failed: ${t.message}"
            } finally {
                j.importing = false
            }
            j.postDone(msg)
        }
    }

    /** Saves a complete checkpoint as a zip archive (stored entries, top folder = checkpoint name) through the document picker. */
    private fun exportCheckpoint(info: CheckpointStore.Info) {
        if (CheckpointJobs.exporting) { act.toast("A checkpoint export is already running"); return }
        // Re-read the directory now: the card was drawn on an earlier tick, and the checkpoint may
        // have lost its manifest or vanished since then.
        val cur = CheckpointStore.list(act).firstOrNull { it.name == info.name }
        if (cur == null || !cur.valid) { act.toast("Export needs a complete checkpoint (manifest.sha256 + 32,000,000-byte weights.bin)"); return }
        CheckpointJobs.exporting = true
        if (!act.createDoc("ima_ckpt_${cur.name}.zip", this, PickAction.EXPORT_CHECKPOINT, cur.name, mime = "application/zip")) CheckpointJobs.exporting = false
    }

    /** Asks the document provider to delete a partial or empty export document and reports whether it worked. */
    private fun deletePartialDocument(uri: Uri): Boolean = runCatching {
        android.provider.DocumentsContract.deleteDocument(act.applicationContext.contentResolver, uri)
    }.getOrDefault(false)

    /** Reports a failed export in the status line and toast; a partial or empty document is deleted first. */
    private fun failExport(uri: Uri, msg: String) {
        val j = CheckpointJobs
        val deleted = deletePartialDocument(uri)
        j.exportProgress = ""
        j.exportResult = "failed — $msg" + if (deleted) " (partial file removed)" else " (partial file could not be removed)"
        j.exporting = false
        j.postDone("Export failed: $msg")
    }

    /** Writes the checkpoint named [name] to the document [uri] chosen in the save picker. */
    private fun runExport(uri: Uri, name: String) {
        val j = CheckpointJobs
        // Re-read after the picker: the card was drawn on an earlier tick and an activity recreation
        // rebuilt the screen, so the checkpoint may have changed while the picker was open.
        val cur = CheckpointStore.list(act).firstOrNull { it.name == name && it.valid }
        if (cur == null) {
            failExport(uri, "checkpoint $name is no longer complete")
            return
        }
        j.exporting = true
        val fileName = "ima_ckpt_${cur.name}.zip"
        j.exportProgress = "writing $fileName…"
        j.exportResult = ""
        j.postStatus()
        val resolver = act.applicationContext.contentResolver
        thread {
            var msg: String? = null
            try {
                var lastPost = 0L
                val r = CheckpointStore.exportZip(cur, { resolver.openOutputStream(uri) }) { done, total ->
                    val now = System.currentTimeMillis()
                    if (now - lastPost >= 350) {
                        lastPost = now
                        j.exportProgress = "writing $fileName: ${fmtBytes(done)} / ${fmtBytes(total)}"
                        j.postStatus()
                    }
                }
                if (r.optBoolean("ok")) {
                    j.exportProgress = ""
                    j.exportResult = "$fileName · ${fmtBytes(r.optLong("bytes"))} · ${r.optInt("files")} files · ${r.optLong("ms")} ms"
                    msg = "Exported $fileName (${fmtBytes(r.optLong("bytes"))})"
                } else {
                    failExport(uri, r.optString("error"))
                }
            } catch (t: Throwable) {
                failExport(uri, t.message ?: t.toString())
            } finally {
                j.exporting = false
            }
            if (msg != null) j.postDone(msg)
        }
    }
}
