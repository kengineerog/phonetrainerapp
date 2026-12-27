package com.iqmax.ima

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

class DatasetsScreen(act: MainActivity) : Screen(act) {
    override val title = "Datasets"
    private lateinit var searchEdit: EditText
    private lateinit var searchResults: LinearLayout
    private lateinit var catalogBox: LinearLayout
    private lateinit var detailBox: LinearLayout
    private lateinit var rootScroll: ScrollView
    private lateinit var statusText: TextView
    private lateinit var downloadText: TextView
    private lateinit var manifestText: TextView
    private var currentMeta: JSONObject? = null
    private var currentId: String = ""
    private var currentFiles: JSONArray? = null
    private var selected: MutableSet<String> = mutableSetOf()
    /** True while build() puts the saved form into the widgets (v1.31.0): the query listener does not save then. */
    private var loadingForm = false
    /** True while Clear unchecks the boxes (v1.31.0): the checkbox listeners do not save then. */
    private var silentChecks = false
    /** True when the running inspection may scroll to the dataset card (v1.32.1: false for a restore under saved results). */
    private var pendingScroll = true
    /** v1.33.0: the process-wide download batch posts its status here (its own line under statusText). */
    private val downloadsUi = object : DatasetsDownloads.Ui {
        override fun downloadStatus(text: String) {
            if (!::downloadText.isInitialized) return
            downloadText.text = text
            downloadText.visibility = View.VISIBLE
        }
        override fun downloadDone() { updateManifestText() }
    }
    private val main = Handler(Looper.getMainLooper())

    override fun onDestroy() {
        if (DatasetsDownloads.ui === downloadsUi) DatasetsDownloads.ui = null
    }

    override fun build(): View {
        loadingForm = true
        val savedForm = DatasetsForm.load(act)
        selected = savedForm.selected.toMutableSet()
        val c = act.vbox()
        c.addView(act.card("Hugging Face Dataset Manager", "Search, inspect metadata/license/revision, pick individual shards, resumable download with size + SHA-256 verification, cross-dataset dedup and storage accounting."))

        val search = act.card("Search Hugging Face")
        searchEdit = act.edit(savedForm.query, "dataset query, e.g. fineweb")
        // v1.31.0: the search query is saved in DatasetsForm (datasets_form_json) on every change.
        searchEdit.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { saveForm() }
        })
        search.addV(searchEdit)
        search.addRow(
            act.button("Search", primary = true) { doSearch() },
            act.button("Add by ID") { inspect(searchEdit.text.toString().trim()) }
        )
        searchResults = act.vbox()
        search.addV(searchResults)
        c.addView(search)
        // v1.32.0: the last search results are shown again (caption says they are saved; Search refreshes them).
        val savedResults = DatasetsResults.load(act)
        if (savedResults.rows.isNotEmpty()) renderResults(savedResults, saved = true)

        val cat = act.card("IMA dataset catalogue", "Curated sources from the IMA specification. Inspect before downloading; never downloads automatically.")
        catalogBox = act.vbox()
        cat.addV(catalogBox)
        c.addView(cat)
        for (e in Datasets.CATALOG) {
            val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, act.dp(4f), 0, act.dp(4f)) }
            val box = act.vbox()
            box.addView(act.label(e.id, 12f, Palette.text, mono = true))
            box.addView(act.label("${e.category} · ${e.note}", 10f, Palette.dim))
            row.addView(box, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(act.button("Inspect") { inspect(e.id) })
            catalogBox.addView(row)
        }

        detailBox = act.vbox()
        c.addView(detailBox)

        val st = act.card("Transfer status")
        statusText = act.label(DownloadText.IDLE, 12f, Palette.text, mono = true)
        st.addV(statusText)
        // v1.33.0: the download batch has its own line (DatasetsDownloads): it keeps its progress
        // and result across tab switches and is not overwritten by inspect / search / restore notes.
        downloadText = act.label(DatasetsDownloads.status, 12f, Palette.text, mono = true)
        downloadText.visibility = if (DatasetsDownloads.status.isEmpty()) View.GONE else View.VISIBLE
        st.addV(downloadText)
        manifestText = act.label("", 11f, Palette.dim, mono = true)
        st.addV(manifestText)
        st.addRow(
            act.button("Refresh manifest") { updateManifestText() },
            act.button("Storage folder (SAF)") { act.pickTree(this, PickAction.STORAGE_FOLDER) }
        )
        c.addView(st)
        rootScroll = act.screenScroll(c)
        loadingForm = false
        DatasetsDownloads.ui = downloadsUi
        // v1.31.0: inspect the saved dataset again; the saved file selection (put into `selected`
        // above) is checked when its file list arrives (loadTree keeps only the listed paths).
        // v1.32.1: when saved search results are shown at the top, the restored inspection does
        // not scroll to the dataset card, so the tab opens on the saved results.
        if (savedForm.datasetId.isNotEmpty()) inspect(savedForm.datasetId, restoreSelection = true, scroll = savedResults.rows.isEmpty())
        return rootScroll
    }

    /** Datasets-tab inputs as a form (v1.31.0); the saved prefs hold this directly. */
    private fun currentForm(): DatasetsForm.Form = DatasetsForm.Form(
        query = if (::searchEdit.isInitialized) searchEdit.text.toString() else "",
        datasetId = currentId,
        selected = selected.toList()
    )

    /** Saves the Datasets-tab inputs (v1.31.0): search query, inspected dataset id and file selection. */
    private fun saveForm() {
        if (loadingForm || !::searchEdit.isInitialized) return
        DatasetsForm.save(act, currentForm())
    }

    /** Results of the storage-folder pickers (also delivered after an activity recreation). */
    override fun onPick(action: String, uri: Uri?, arg: String) {
        if (uri == null) return
        when (action) {
            PickAction.STORAGE_FOLDER -> {
                Storage.setSafTree(act, uri)
                act.toast("SAF storage root set")
                updateManifestText()
            }
            PickAction.DOWNLOAD_FOLDER -> {
                Storage.setSafTree(act, uri)
                act.toast("Storage folder set: " + Storage.target(act).label)
                updateManifestText()
                // After an activity recreation the inspected dataset and the file selection are
                // restored from the saved form, but the file list may still be loading when the
                // folder result arrives: the folder is saved and the user taps Download selected
                // again. In the same activity the download continues.
                if (currentMeta != null && selected.isNotEmpty()) startDownload()
            }
            else -> act.toast("Unknown picker action: $action")
        }
    }

    private fun scrollToDetail() {
        rootScroll.post { rootScroll.smoothScrollTo(0, detailBox.top) }
    }

    /** First `max` names, then a count of the rest (a dataset can have hundreds of configs). */
    private fun namesPreview(names: List<String>, max: Int = 4): String =
        if (names.size <= max) names.joinToString(", ")
        else names.take(max).joinToString(", ") + " … (+" + (names.size - max) + " more)"

    override fun refresh() { updateManifestText() }

    private fun updateManifestText() {
        if (!::manifestText.isInitialized) return
        val m = Datasets.loadManifest(act)
        val arr = m.optJSONArray("files") ?: JSONArray()
        var verified = 0; var bytes = 0L; var dup = 0
        val lines = StringBuilder()
        for (i in 0 until arr.length()) {
            val f = arr.getJSONObject(i)
            if (f.optString("status") == "verified") { verified++; bytes += f.optLong("size") }
            if (f.optString("dedup").startsWith("duplicate:")) dup++
            val cfg = f.optString("config"); val spl = f.optString("split")
            val cs = ConfigSplitIndex.label(cfg, spl)
            if (lines.length < 600) lines.append("· ${f.optString("id")}/${f.optString("path")} [$cs] — ${fmtBytes(f.optLong("size"))} — ${f.optString("status")} — ${f.optString("dedup")}\n")
        }
        val t = Storage.target(act)
        manifestText.text = "Target: " + t.label + (if (t.freeKnown) " · free ${fmtBytes(t.freeBytes)} of ${fmtBytes(t.totalBytes)}" else "") + "\n" +
            "SAF root: " + (Storage.safTree(act)?.toString() ?: "not set (using internal app storage)") +
            "\nmanifest: $verified verified files · ${fmtBytes(bytes)} · $dup duplicates\n$lines"
    }

    /** Renders search rows: a fresh result, or the saved rows of the last search with a caption (v1.32.0). */
    private fun renderResults(res: DatasetsResults.Results, saved: Boolean) {
        searchResults.removeAllViews()
        if (res.rows.isEmpty()) {
            searchResults.addView(act.label("No results or network unavailable.", 12f, Palette.dim))
            return
        }
        if (saved) {
            val whenText = if (res.savedAt > 0) " · " + java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date(res.savedAt)) else ""
            searchResults.addView(act.label("Saved results for \"${res.query}\"$whenText — tap Search to refresh", 11f, Palette.dim))
        }
        for (row in res.rows) {
            val line = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            line.addView(act.label("${row.id}\n↓${row.downloads} · ♥${row.likes}", 12f, Palette.text, mono = true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            line.addView(act.button("Inspect") { inspect(row.id) })
            searchResults.addView(line)
        }
    }

    private fun doSearch() {
        val q = searchEdit.text.toString().trim()
        if (q.isEmpty()) return
        statusText.text = "Searching…"
        thread {
            val body = Datasets.search(act, q)
            main.post {
                val arr = Datasets.searchRowsOf(body)
                val res = DatasetsResults.fromSearch(q, body, System.currentTimeMillis())
                renderResults(res, saved = false)
                // A search with rows replaces the saved results (v1.32.0); no rows (no hits or offline) keeps them.
                if (res.rows.isNotEmpty()) DatasetsResults.save(act, res)
                statusText.text = "Search: ${arr.length()} results for \"$q\""
            }
        }
    }

    private fun inspect(id: String, restoreSelection: Boolean = false, scroll: Boolean = true) {
        if (id.isEmpty()) return
        currentId = id
        currentMeta = null; currentFiles = null
        pendingScroll = scroll
        // A restored inspection (build(), v1.31.0) keeps the selection that build() put into
        // `selected`; a fresh inspection clears it and saves the new dataset id at once.
        if (!restoreSelection) { selected = mutableSetOf(); saveForm() }
        detailBox.removeAllViews()
        statusText.text = "Fetching metadata for $id …"
        thread {
            val meta = Datasets.fetchMeta(act, id)
            main.post {
                // A late response for an older inspection is ignored (v1.31.0).
                if (currentId != id) return@post
                if (!meta.optBoolean("ok")) {
                    statusText.text = "$id: ${meta.optString("error")}"
                    return@post
                }
                currentMeta = meta
                renderMeta(meta)
                loadTree(id, meta)
            }
        }
    }

    private fun renderMeta(meta: JSONObject) {
        detailBox.removeAllViews()
        // v1.34.1: id, gated flag and revision for the System checks token test (saved before the
        // listing, so a gated dataset whose listing fails without a token is still known).
        DatasetSummary.metaSave(act, DatasetSummary.metaOf(currentId, meta))
        val card = act.card("Dataset: $currentId", "Inspection only; choose files below.")
        val lic = meta.optString("license")
        val gated = meta.optString("gated", "false")
        val cs = Datasets.configSplitIndex(meta)
        val cfgLine = if (cs.configs.isEmpty()) "Configs: not reported by Hugging Face metadata" else "Configs (${cs.configs.size}): " + namesPreview(cs.configs)
        val splLine = if (cs.splits.isEmpty()) "Splits: not reported by Hugging Face metadata" else "Splits (${cs.splits.size}): " + namesPreview(cs.splits)
        card.addV(act.label("Revision: ${meta.optString("sha")}\nLicense: $lic\nGated: $gated\nLast modified: ${meta.optString("lastModified")}\n$cfgLine\n$splLine", 12f, Palette.text, mono = true))
        card.addV(act.label("File rows show the config/split when the metadata identifies it; downloads store it in the manifest.", 11f, Palette.dim))
        if (lic.contains("not declared") || lic.isEmpty()) {
            card.addV(act.label("⚠ License not declared in cardData. Check the dataset page before using it in training.", 11f, Palette.warn))
        }
        if (gated != "false" && gated != "False" && gated != "auto") {
            card.addV(act.label("⚠ Gated dataset: add a Hugging Face read token in Settings to download.", 11f, Palette.warn))
        }
        detailBox.addView(card)
        if (pendingScroll) scrollToDetail()
    }

    private fun loadTree(id: String, meta: JSONObject) {
        val rev = meta.optString("sha")
        statusText.text = "Listing files of $id @ ${rev.take(10)} …"
        thread {
            val (arr, err) = Datasets.fetchTree(act, id, rev)
            val cs = Datasets.configSplitIndex(meta)
            main.post {
                // A late response for an older inspection is ignored (v1.31.0).
                if (currentId != id) return@post
                if (err != null) { statusText.text = "Tree error for $id: $err"; return@post }
                currentFiles = arr
                // v1.34.0: total files and bytes of this dataset for the System checks card (no file names).
                DatasetSummary.save(act, DatasetSummary.fromTree(id, meta.optString("gated", "false"), arr, System.currentTimeMillis()))
                val card = act.card("Files (${arr.length()})", "Real sizes from the HF tree API. Select individual shards; total is computed from selected files. Config/split comes from the dataset card patterns and served splits when known.")
                val sorted = ArrayList<JSONObject>()
                for (i in 0 until arr.length()) sorted.add(arr.getJSONObject(i))
                sorted.sortBy { it.optLong("size") }
                val limit = minOf(sorted.size, 60)
                // v1.31.0: a restored selection keeps only the paths that are listed below
                // (the rule lives in DatasetsForm.keepListed and is host-tested since v1.31.1).
                val shown = HashSet<String>()
                for (i in 0 until limit) shown.add(sorted[i].optString("path"))
                val kept = DatasetsForm.keepListed(selected.toList(), shown)
                if (kept.size != selected.size) { selected = kept.toMutableSet(); saveForm() }
                val total = act.label("Selected: 0 files · 0 B", 12f, Palette.accent, mono = true)
                val checks = ArrayList<Pair<String, android.widget.CheckBox>>()
                for (i in 0 until limit) {
                    val f = sorted[i]
                    val path = f.optString("path")
                    val (cfg, spl) = cs.resolve(path)
                    val csTag = ConfigSplitIndex.tag(cfg, spl)
                    val cb = android.widget.CheckBox(act).apply {
                        text = "$path  ${fmtBytes(f.optLong("size"))}" + (if (f.optBoolean("lfs")) "  [LFS sha256]" else "  [git]") + csTag
                        textSize = 11f
                        setTextColor(Palette.text)
                        typeface = android.graphics.Typeface.MONOSPACE
                        // Checked before the listener is attached, so restoring does not save again.
                        isChecked = selected.contains(path)
                        setOnCheckedChangeListener { _, on ->
                            if (silentChecks) return@setOnCheckedChangeListener
                            if (on) selected.add(path) else selected.remove(path)
                            updateSel(total); saveForm()
                        }
                    }
                    checks.add(Pair(path, cb))
                    card.addV(cb)
                }
                if (sorted.size > limit) card.addV(act.label("Showing the $limit smallest files of ${sorted.size}. Use search / smaller subsets.", 10f, Palette.dim))
                card.addV(total)
                updateSel(total)
                card.addRow(
                    act.button("Download selected", primary = true) { startDownload() },
                    act.button("Clear") {
                        silentChecks = true
                        for ((_, cb) in checks) cb.isChecked = false
                        silentChecks = false
                        selected.clear(); updateSel(total); saveForm()
                    }
                )
                // Keep the dataset card above the file list: revision, license, gated flag,
                // configs and splits stay visible while files are selected.
                detailBox.addView(card)
                statusText.text = "Loaded ${arr.length()} files for $id"
                if (pendingScroll) scrollToDetail()
            }
        }
    }

    private fun updateSel(totalLabel: TextView) {
        val arr = currentFiles ?: return
        var bytes = 0L
        for (i in 0 until arr.length()) {
            val f = arr.getJSONObject(i)
            if (selected.contains(f.optString("path"))) bytes += f.optLong("size")
        }
        totalLabel.text = "Selected: ${selected.size} files · ${fmtBytes(bytes)}"
    }

    private fun startDownload() {
        // v1.33.0: one batch at a time (a second worker would write the same .part files); this
        // early check only avoids the folder dialog, DatasetsDownloads.begin() owns the rule.
        if (DatasetsDownloads.running) { act.toast(DownloadText.BUSY); return }
        if (selected.isEmpty()) { act.toast("Select at least one file"); return }
        if (Storage.safTree(act) == null) {
            android.app.AlertDialog.Builder(act)
                .setTitle("Save datasets to microSD?")
                .setMessage("No microSD folder is selected. Datasets will be saved to internal storage unless you pick a folder on the microSD card now. You can also change this later in Settings.")
                .setPositiveButton("Choose microSD folder") { _, _ -> act.pickTree(this, PickAction.DOWNLOAD_FOLDER) }
                .setNegativeButton("Use internal storage") { _, _ -> beginDownload() }
                .show()
            return
        }
        beginDownload()
    }

    private fun beginDownload() {
        val meta = currentMeta ?: return
        val arr = currentFiles ?: return
        if (selected.isEmpty()) { act.toast("Select at least one file"); return }
        val files = ArrayList<JSONObject>()
        for (i in 0 until arr.length()) {
            val f = arr.getJSONObject(i)
            if (selected.contains(f.optString("path"))) files.add(f)
        }
        val target = Storage.target(act)
        if (!target.ok) { act.toast("Storage folder permission is missing: choose the microSD folder again"); return }
        val need = files.sumOf { it.optLong("size") }
        if (target.freeKnown && need > target.freeBytes) { act.toast("Not enough free space on ${target.label}: need ${fmtBytes(need)}, free ${fmtBytes(target.freeBytes)}"); return }
        if (need > 180L * Storage.GB) { act.toast("A single acquisition above 180 GB is not allowed"); return }
        val rev = meta.optString("sha")
        val lic = meta.optString("license")
        val id = currentId
        val cs = Datasets.configSplitIndex(meta)
        // v1.33.0: the batch status lives in DatasetsDownloads (DatasetsScreen shows it through
        // downloadsUi), so it is still right after a tab switch; one batch runs at a time and
        // begin() refuses a second start. v1.33.1: the worker uses the app context, so a recreated
        // activity is not held by a running batch.
        if (!DatasetsDownloads.begin(DownloadText.begin(files.size, target.label))) { act.toast(DownloadText.BUSY); return }
        val app = act.applicationContext
        thread {
            var okCount = 0
            for ((idx, f) in files.withIndex()) {
                val path = f.optString("path")
                val (cfg, spl) = cs.resolve(path)
                DatasetsDownloads.post(DownloadText.progress(idx + 1, files.size, target.label, path, 0, f.optLong("size")))
                var lastPost = 0L
                val r = Datasets.download(app, id, rev, path, f.optLong("size"), f.optString("sha256"), categoryOf(id), lic, cfg, spl) { have, total ->
                    val now = System.currentTimeMillis()
                    if (now - lastPost > 120 || have == total) {
                        lastPost = now
                        DatasetsDownloads.post(DownloadText.progress(idx + 1, files.size, target.label, path, have, total))
                    }
                }
                if (r.optBoolean("ok")) okCount++ else DatasetsDownloads.post(DownloadText.failed(path, r.optString("error")))
            }
            DatasetsDownloads.finish(DownloadText.finished(okCount, files.size, target.label))
        }
    }

    private fun categoryOf(id: String): String {
        Datasets.CATALOG.firstOrNull { it.id == id }?.let { return it.category }
        return "Other"
    }
}
