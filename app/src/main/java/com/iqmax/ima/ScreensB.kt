package com.iqmax.ima

import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread

// ---------------------------------------------------------------------------
// 5. Hardware
// ---------------------------------------------------------------------------

class HardwareScreen(act: MainActivity) : Screen(act) {
    override val title = "Hardware"
    private lateinit var cpuText: TextView
    private lateinit var profileSpinner: Spinner
    private lateinit var excludeSpinner: Spinner
    private lateinit var schedStatus: TextView
    private lateinit var gpuText: TextView
    private lateinit var teleText: TextView
    private lateinit var benchText: TextView
    private lateinit var storageText: TextView
    private var hw: JSONObject? = null
    /** The GPU text view that already shows the cached hardware probe; null when a rebuild needs a redraw. */
    private var hwShownOn: TextView? = null
    private var benchLast = "Not measured yet."
    private var profiles: JSONArray? = null
    private var eCores: List<Int> = emptyList()
    @Volatile private var teleBusy = false
    private val main = Handler(Looper.getMainLooper())

    override fun build(): View {
        // build() makes new views on every tab switch: the cached probe is redrawn onto the new
        // gpuText by the first refresh() instead of staying at "Probing…".
        hwShownOn = null
        val c = act.vbox()
        c.addView(act.card("Hardware discovery", "All topology, GPU and telemetry values are read on this device at runtime. Nothing about the Snapdragon 675 is hard-coded."))

        val cpu = act.card("CPU topology & scheduler")
        cpuText = act.label("Probing…", 12f, Palette.text, mono = true)
        cpu.addV(cpuText)
        cpu.addV(act.label("Scheduler profile", 11f, Palette.dim))
        profileSpinner = act.darkSpinner(listOf("Tokenizer priority", "Balanced", "Training priority"), 1)
        cpu.addV(profileSpinner)
        cpu.addV(act.label("Excluded core (reserved for Android — cannot be enforced exclusively without root)", 11f, Palette.dim))
        excludeSpinner = act.darkSpinner(listOf("Auto (last E-core)"))
        cpu.addV(excludeSpinner)
        cpu.addRow(act.button("Apply scheduler") { applyScheduler() }, act.button("Re-probe") { hw = null; loadHardware(); loadScheduler() })
        schedStatus = act.label("", 11f, Palette.dim, mono = true)
        cpu.addV(schedStatus)
        c.addView(cpu)

        val bench = act.card("CPU benchmark (binary matvec, 8192 × 768 packed bits)")
        bench.addV(act.label("Measures the packed 1-bit dot-product kernel used by every forward pass. On this engine weights are 1 bit, so a MAC is a popcount-based XNOR.", 11f, Palette.dim))
        bench.addV(act.button("Run CPU benchmark", primary = true) { runBench() })
        benchText = act.label(benchLast, 12f, Palette.text, mono = true)
        bench.addV(benchText)
        c.addView(bench)

        val gpu = act.card("GPU compute probe (OpenCL / Vulkan)")
        gpu.addV(act.button("Probe GPU") { hw = null; loadHardware() })
        gpuText = act.label("Probing…", 12f, Palette.text, mono = true)
        gpu.addV(gpuText)
        c.addView(gpu)

        val tele = act.card("Live telemetry")
        teleText = act.label("…", 12f, Palette.text, mono = true)
        tele.addV(teleText)
        c.addView(tele)

        val storage = act.card("Storage & budgets", "Initial budgets for ~170 GB of available removable storage. Budgets are guidance; downloads are checked against real free space.")
        storageText = act.label("", 12f, Palette.text, mono = true)
        storage.addV(storageText)
        c.addView(storage)
        return act.screenScroll(c)
    }

    private fun loadScheduler() {
        runCatching {
            val sj = Engine.schedulerJson()
            val topo = sj.optJSONObject("topology") ?: return@runCatching
            profiles = topo.optJSONArray("profiles")
            val labels = ArrayList<String>()
            if (profiles != null) for (i in 0 until profiles!!.length()) labels.add(profiles!!.getJSONObject(i).optString("label", "profile $i"))
            profileSpinner.adapter = android.widget.ArrayAdapter(act, android.R.layout.simple_spinner_item, labels).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            profileSpinner.select(sj.optInt("activeProfile", 1))
            val ec = topo.optJSONArray("eCores") ?: JSONArray()
            eCores = (0 until ec.length()).map { ec.optInt(it) }
            val exLabels = ArrayList<String>(); exLabels.add("Auto (last E-core)")
            for (e in eCores) exLabels.add("CPU $e")
            val prevEx = excludeSpinner.selectedItemPosition
            excludeSpinner.adapter = android.widget.ArrayAdapter(act, android.R.layout.simple_spinner_item, exLabels).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
            excludeSpinner.select(prevEx.coerceIn(0, exLabels.size - 1))
            val s = StringBuilder()
            s.append("soc: ${topo.optString("soc")}\nclassification: ${topo.optString("classification")} · possible ${topo.optInt("possibleCpus")} · online ${topo.optInt("onlineCpus")}\n")
            s.append("P-cores: ${topo.optJSONArray("pCores")} · E-cores: ${topo.optJSONArray("eCores")}\n")
            s.append("primary workers (Gigatoken): ${topo.optJSONArray("primaryWorkers")}\nsupport pool: ${topo.optJSONArray("supportCores")} · excluded: CPU ${topo.optInt("excludedCore")}\n")
            val cores = topo.optJSONArray("cores") ?: JSONArray()
            for (i in 0 until cores.length()) {
                val o = cores.getJSONObject(i)
                s.append(String.format("cpu%-2d %s  max %5d kHz  cap %4d  cluster %2d  %s%s\n", o.optInt("id"), if (o.optBoolean("online")) "on " else "off",
                    o.optInt("maxFreqKHz"), o.optInt("capacity"), o.optInt("cluster"),
                    if (o.optBoolean("performance")) "P" else "E", if (o.optBoolean("excluded")) " (reserved)" else ""))
            }
            cpuText.text = s.toString()
            if (::schedStatus.isInitialized) {
                val cur = profiles?.optJSONObject(sj.optInt("activeProfile", 0))
                schedStatus.text = "active profile: ${cur?.optString("id")} · tokenizer primary ${cur?.optJSONArray("tokenizerPrimary")} · overflow ${cur?.optJSONArray("tokenizerOverflow")} · training support ${cur?.optJSONArray("trainingSupport")}\n" +
                    "Note: Android does not grant exclusive ownership of a core; the excluded core is simply never placed in IMA affinity masks. Verification of the last pin: ${if (Engine.refreshStatus().optInt("pinOk", -1) == 1) "affinity call succeeded" else "not yet attempted"}."
            }
        }
    }

    private fun applyScheduler() {
        val prof = profileSpinner.selectedItemPosition.coerceAtLeast(0)
        val ex = excludeSpinner.selectedItemPosition
        val exclCore = if (ex <= 0) -1 else eCores.getOrElse(ex - 1) { -1 }
        Engine.applyScheduler(prof, exclCore)
        loadScheduler()
        act.toast("Scheduler applied: profile $prof, excluded core ${if (exclCore < 0) "auto" else exclCore.toString()}")
    }

    private fun loadHardware() {
        thread {
            val j = runCatching { JSONObject(Native.hardwareJson()) }.getOrNull()
            main.post { hw = j; renderHw() }
        }
    }

    private fun renderHw() {
        if (!::gpuText.isInitialized) return
        val j = hw ?: return
        val g = j.optJSONObject("gpu") ?: JSONObject()
        val oc = g.optJSONObject("opencl") ?: JSONObject()
        val vk = g.optJSONObject("vulkan") ?: JSONObject()
        val s = StringBuilder()
        s.append("selected backend: ${g.optString("selectedBackend")}\n")
        s.append("OpenCL loader: ${oc.optBoolean("loader")} · device: ${oc.optBoolean("device")} ${oc.optString("deviceName")}\n")
        if (oc.optBoolean("device")) s.append("  version: ${oc.optString("version")} · units: ${oc.optInt("computeUnits")} · mem: ${oc.optInt("globalMemMB")} MB\n")
        s.append("  kernel build: ${oc.optBoolean("kernelBuild")} · ran: ${oc.optBoolean("kernelRan")} · correct: ${oc.optBoolean("kernelCorrect")} · matvec: ${String.format("%.2f", oc.optDouble("matvecMs", -1.0))} ms\n")
        if (oc.optString("buildLog").isNotEmpty()) s.append("  log: ${oc.optString("buildLog").take(240)}\n")
        s.append("Vulkan loader: ${vk.optBoolean("loader")} · devices: ${vk.optInt("devices")} ${vk.optString("deviceName")}\n")
        s.append("Vulkan compute backend: ${vk.optBoolean("computeBackend")} (probe only in v1)\n")
        s.append("note: ${g.optString("note")}")
        gpuText.text = s.toString()
        hwShownOn = gpuText
    }

    private fun runBench() {
        benchText.text = "Running…"
        thread {
            val r = runCatching { Engine.benchCpu(16384, 768, 40) }.getOrElse { JSONObject().put("ok", false) }
            val st = Engine.refreshStatus()
            main.post {
                benchLast = if (r.optBoolean("ok"))
                    String.format("rows %d × cols %d × %d iters: %.2f ms → %.2f Gbit-ops/s\nkernel acc=%d\nlast measured training throughput: %.4f tok/s",
                        r.optInt("rows"), r.optInt("cols"), r.optInt("iters"), r.optDouble("ms"), r.optDouble("gops"), r.optInt("acc"), st.optDouble("tokensPerSec", 0.0))
                else "benchmark failed"
                benchText.text = benchLast
            }
        }
    }

    override fun refresh() {
        if (!::cpuText.isInitialized) return
        if (hw == null) loadHardware() else if (hwShownOn !== gpuText) renderHw()
        loadScheduler()
        val u = Storage.usage(act)
        val s = StringBuilder()
        s.append("raw storage: ${u.optString("targetLabel")}" + (if (u.optString("saf").isNotEmpty()) " · SAF ${u.optString("saf").take(40)}" else "") + "\n")
        s.append((if (u.optBoolean("freeKnown", true)) "free ${fmtBytes(u.optLong("freeBytes"))} of ${fmtBytes(u.optLong("totalBytes"))}" else "free space on target: unknown") + "\n")
        for ((name, budget) in Storage.BUDGETS) {
            val used = when {
                name.startsWith("Training") -> u.optLong("datasetsBytes")
                name.startsWith("Checkpoints") -> u.optLong("checkpointsBytes")
                name.startsWith("Tokenization") -> u.optLong("prepBytes")
                name.startsWith("Experiments") -> u.optLong("logsBytes")
                else -> 0L
            }
            s.append(String.format("%-30s %9s / %6.0f GB (%5.2f%%)\n", name, fmtBytes(used), budget / Storage.GB.toDouble(), used * 100.0 / budget))
        }
        if (u.optBoolean("freeKnown", true) && u.optLong("freeBytes") < 5L * Storage.GB) s.append("⚠ Free space is below 5 GB: free storage before starting new downloads or training.\n")
        storageText.text = s.toString()
        if (!teleBusy) {
            teleBusy = true
            thread {
                val t = runCatching { JSONObject(Native.telemetryJson()) }.getOrNull()
                main.post {
                    teleBusy = false
                    if (t != null && ::teleText.isInitialized) {
                        val freqs = t.optJSONArray("coreFreqKHz")
                        teleText.text = "RAM total ${fmtBytes(t.optLong("memTotalKB") * 1024)} · available ${fmtBytes(t.optLong("memAvailKB") * 1024)}\n" +
                            "CPU load ${if (t.optDouble("cpuLoad", -1.0) >= 0) String.format("%.1f%%", t.optDouble("cpuLoad") * 100) else "unavailable (sampling)"}\n" +
                            "max SoC/CPU temp: ${if (t.optDouble("maxTempC", -1.0) > 0) String.format("%.1f °C", t.optDouble("maxTempC")) else "not exposed"} · battery: ${if (t.optDouble("batteryTempC", -1000.0) > -100) String.format("%.1f °C", t.optDouble("batteryTempC")) else "not exposed"}\n" +
                            "core freq kHz: ${freqs ?: "[]"}"
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 6. Experiments
// ---------------------------------------------------------------------------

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
    @Volatile private var running = false
    private val main = Handler(Looper.getMainLooper())

    override fun build(): View {
        // build() makes new views on every tab switch: clear the cached token list so the first
        // refresh() rescans and refills the file selectors and the experiment description.
        tokenPicks = emptyList(); tokenNames = emptyList(); lastFileScan = 0L
        val c = act.vbox()
        c.addView(act.card("Controlled experiments", "Each arm starts from a fresh deterministic model (same seed). Budget = chunks × chunk tokens. Results are stored in experiments/results.json and are real measurements from this device."))

        val setup = act.card("Run an experiment")
        expSpinner = act.darkSpinner(Experiments.DEFS.map { "${it.id}. ${it.title}" })
        setup.addV(expSpinner)
        descText = act.label("", 12f, Palette.text)
        setup.addV(descText)
        setup.addV(act.label("Token file A", 11f, Palette.dim))
        fileASpinner = act.darkSpinner(listOf("(none)"))
        setup.addV(fileASpinner)
        setup.addV(act.label("Token file B (for language/code and multi-line comparisons)", 11f, Palette.dim))
        fileBSpinner = act.darkSpinner(listOf("(none)"))
        fileASpinner.onSelect { pos -> tokenPicks.getOrNull(pos)?.let { selectedAKey = tokenKey(it) } }
        fileBSpinner.onSelect { pos -> tokenPicks.getOrNull(pos)?.let { selectedBKey = tokenKey(it) } }
        setup.addV(fileBSpinner)
        chunksEdit = act.edit("4", "4 chunks", numeric = true)
        chunkSpinner = act.darkSpinner(listOf("8", "16", "24", "32"), 1)
        setup.addRow(chunksEdit, chunkSpinner, act.button("Rescan") { refreshFiles() })
        setup.addRow(
            act.button("Run experiment", primary = true) { runExp() },
            act.button("Cancel (after arm)") { Experiments.cancelRequested = true; progressText.text = "Cancel requested: stopping after the current arm…" }
        )
        progressText = act.label("Idle.", 11f, Palette.text, mono = true)
        setup.addV(progressText)
        expSpinner.onSelect { pos -> describe(pos) }
        describe(expSpinner.selectedItemPosition)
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
        val d = Experiments.DEFS.getOrNull(pos) ?: return
        val sb = StringBuilder()
        sb.append("Q: ${d.question}\n")
        if (d.arms.isNotEmpty()) {
            sb.append("Arms:\n")
            for (a in d.arms) sb.append("• ${a.label}: ${a.configJson}\n")
        }
        if (d.note.isNotEmpty()) sb.append("Note: ${d.note}")
        descText.text = sb.toString()
    }

    private fun tokenKey(t: TokenSrc) = t.file?.absolutePath ?: t.uri?.toString() ?: t.name

    private fun refreshFiles() {
        lastFileScan = android.os.SystemClock.elapsedRealtime()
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
    }

    private fun runExp() {
        if (running) { act.toast("Experiment already running"); return }
        refreshFiles()
        val def = Experiments.DEFS.getOrNull(expSpinner.selectedItemPosition) ?: return
        val fa = tokenPicks.getOrNull(fileASpinner.selectedItemPosition)
        val fb = tokenPicks.getOrNull(fileBSpinner.selectedItemPosition) ?: fa
        if (def.arms.isNotEmpty() && fa == null) { act.toast("No tokenized file: tokenize a raw dataset first"); return }
        if (def.id in listOf(8, 9) && fb == null) { act.toast("Experiment ${def.id} needs token files A and B"); return }
        val chunks = (chunksEdit.text.toString().toIntOrNull() ?: 4).coerceIn(1, 64)
        val chunkTokens = listOf(8, 16, 24, 32)[chunkSpinner.selectedItemPosition.coerceIn(0, 3)]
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
        return String.format("• %s: loss %.4f · next %.4f · mtp %.4f · cycles %.2f · %.3f tok/s · flips %.2e\n   top1 %.1f%% · mtp-top1 %.1f%% · scope %.1f%% · boundary %.1f%% · chunks %d×%d · file %s",
            label, o.optDouble("loss", -1.0), o.optDouble("lossNext", -1.0), o.optDouble("lossMtp", -1.0), o.optDouble("avgCycles", 0.0),
            o.optDouble("tokensPerSec", 0.0), o.optDouble("flipRate", 0.0), o.optDouble("top1Acc", 0.0) * 100, o.optDouble("mtpTop1Acc", 0.0) * 100,
            o.optDouble("scopeAcc", 0.0) * 100, o.optDouble("boundaryAcc", 0.0) * 100, o.optInt("chunksDone"), o.optInt("chunkTokens"), o.optString("tokenFile"))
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

object ProfileStore {
    fun current(ctx: android.content.Context): Int = Storage.prefs(ctx).getInt("sched_profile", 1)
}

// ---------------------------------------------------------------------------
// 7. Checkpoints
// ---------------------------------------------------------------------------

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
        c.addView(act.card("Checkpoints & crash recovery", "Each checkpoint directory holds weights.bin (32 MB binary weights), optimizer.bin (32 MB binary momentum), kv.bin (binary KV cache), engram_index.bin, optimizer_meta.bin, state.json and a manifest.sha256 written last. Loading verifies the manifest before accepting any file. Export .zip writes the whole directory as a zip archive (entries stored byte for byte, top folder = checkpoint name) through Android's document picker; Import .zip reads such an archive back into app storage after checking its manifest, and refuses a name that already exists."))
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
                card.addV(act.label(
                    "optimizer: ${s.optString("optimizer", "?")} · tokens: ${s.optString("processedTokens", "?")} · steps: ${s.optString("steps", "?")}\n" +
                        "last NLL: ${if (nll > 0.0) String.format("%.4f", nll) else "n/a"} · cycles(last): ${s.optString("lastCycles", "n/a")} · flips: ${s.optString("flipsTotal", "?")}\n" +
                        "vocab lock: $lock",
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

// ---------------------------------------------------------------------------
// 8. Settings
// ---------------------------------------------------------------------------

class SettingsScreen(act: MainActivity) : Screen(act) {
    override val title = "Settings"
    private lateinit var safText: TextView
    private lateinit var tokenEdit: android.widget.EditText
    private lateinit var aboutText: TextView
    private lateinit var status: TextView
    private lateinit var updText: TextView
    private lateinit var updSwitch: androidx.appcompat.widget.SwitchCompat
    private lateinit var updCheckBtn: android.widget.Button
    private lateinit var updDownloadBtn: android.widget.Button
    private lateinit var updInstallBtn: android.widget.Button

    override fun build(): View {
        val c = act.vbox()
        val stor = act.card("Dataset storage (microSD via SAF)", "Android 10 does not expose the microSD card as a fixed filesystem path. Datasets, raw files and tokenized streams go to the SAF folder you choose here (normally a folder on the microSD card). Without a folder they stay in internal app storage.")
        safText = act.label("", 12f, Palette.text, mono = true)
        stor.addV(safText)
        stor.addRow(
            act.button("Choose storage folder", primary = true) { act.pickTree(this, PickAction.STORAGE_FOLDER) },
            act.button("Use internal storage") { Storage.setSafTree(act, null); show(); act.toast("Datasets now go to internal app storage") }
        )
        c.addView(stor)

        val hf = act.card("Hugging Face access", "Optional read token for gated datasets (e.g. lmsys). The token is stored in app-private preferences and only sent to huggingface.co.")
        tokenEdit = act.edit(Storage.hfToken(act), "hf_… (optional)")
        hf.addV(tokenEdit)
        hf.addRow(act.button("Save token") { Storage.prefs(act).edit().putString("hf_token", tokenEdit.text.toString().trim()).apply(); act.toast("Saved") },
            act.button("Clear token") { Storage.prefs(act).edit().remove("hf_token").apply(); tokenEdit.setText(""); act.toast("Cleared") })
        c.addView(hf)

        val upd = act.card("App updates", "Checks the latest release on github.com/${Updates.REPO}. The APK is downloaded only from that repository; its size and SHA-256 (when GitHub lists the digest) are verified, and Android always asks you to confirm the install.")
        updText = act.label("", 11f, Palette.text, mono = true)
        upd.addV(updText)
        updSwitch = androidx.appcompat.widget.SwitchCompat(act).apply {
            text = "Auto-download new versions"
            textSize = 12f
            setTextColor(Palette.text)
            isChecked = Updates.autoDownload(act)
            setOnCheckedChangeListener { _, on ->
                Updates.setAutoDownload(act, on)
                act.toast(if (on) "Auto-download ON" else "Auto-download OFF")
                if (on) Updates.check(act)
            }
        }
        upd.addV(updSwitch)
        updCheckBtn = act.button("Check now", primary = true) {
            if (!Updates.check(act)) act.toast("An update task is already running")
        }
        updDownloadBtn = act.button("Download") {
            if (Updates.download(act)) act.toast("Download started")
            else act.toast(if (Updates.state == "ready") "Already downloaded: tap Install" else "No update ready to download; tap Check now")
        }
        updInstallBtn = act.button("Install") { Updates.install(act) }
        upd.addRow(updCheckBtn, updDownloadBtn, updInstallBtn)
        c.addView(upd)

        val about = act.card("About IMA Trainer & honest limits", "Iq-Max-Autocomplete · RE-256 · 256,000,000 binary parameters · Engram 64,000,000 · vocab 256,000 · 1–4 recurrent cycles · MTP-1..3 · ACL scope/boundary controllers.")
        aboutText = act.label("", 11f, Palette.text, mono = true)
        about.addV(aboutText)
        status = act.label("", 11f, Palette.dim)
        about.addV(status)
        c.addView(about)
        return act.screenScroll(c)
    }

    /** Result of the storage-folder picker (also after an activity recreation). */
    override fun onPick(action: String, uri: Uri?, arg: String) {
        if (action != PickAction.STORAGE_FOLDER || uri == null) return
        Storage.setSafTree(act, uri)
        val t = Storage.target(act)
        act.toast("Storage folder saved: " + t.label + (if (t.removable) "" else " (not removable storage)"))
        show()
    }

    private fun show() {
        val t = Storage.target(act)
        val tree = Storage.safTree(act)
        val free = if (t.freeKnown) " · free ${fmtBytes(t.freeBytes)} of ${fmtBytes(t.totalBytes)}" else ""
        safText.text = if (tree != null) {
            "Storage target: ${t.label}$free\n" +
                "SAF root: $tree\n" +
                "Layout: ima/raw_<dataset>/ (raw files) · ima/tokenized/ (token streams)" +
                (if (!t.ok) "\n⚠ Permission is missing: tap Choose storage folder and pick the microSD folder again."
                else if (!t.removable) "\n⚠ This folder is not on removable storage. Pick the microSD card folder to keep datasets off internal storage."
                else "\n✓ Datasets and tokenized streams are written to microSD.")
        } else {
            "Storage target: ${t.label}$free\n" +
                "No microSD folder selected: datasets, raw files and tokenized streams stay in internal storage.\n" +
                "Tap Choose storage folder, open the microSD card, and pick a folder (or its root on Android 10)."
        }
    }

    override fun refresh() {
        if (!::aboutText.isInitialized) return
        show()
        if (::updText.isInitialized) {
            updText.text = Updates.statusText(act)
            val dl = Updates.canDownload()
            updDownloadBtn.isEnabled = dl
            updDownloadBtn.alpha = if (dl) 1f else 0.4f
            val inst = Updates.canInstall()
            updInstallBtn.isEnabled = inst
            updInstallBtn.alpha = if (inst) 1f else 0.4f
            val chk = Updates.state != "checking" && Updates.state != "downloading" && Updates.state != "installing"
            updCheckBtn.isEnabled = chk
            updCheckBtn.alpha = if (chk) 1f else 0.4f
            if (updSwitch.isChecked != Updates.autoDownload(act)) updSwitch.isChecked = Updates.autoDownload(act)
        }
        val st = Engine.refreshStatus()
        val tps = st.optDouble("tokensPerSec", 0.0)
        val est = if (tps > 0) {
            val years = 256e9 / tps / (365.25 * 86400.0)
            String.format("At the last measured %.4f tok/s, 256B processed tokens would take %.0f years of continuous compute on this device.", tps, years)
        } else "No throughput measured yet on this device. Start a training run and the estimate will use the measured tokens/s."
        aboutText.text = "Model: 256,000,000 params = 32,000,000 bytes packed; optimizer state 1 bit/param (32,000,000 bytes); KV cache 1 bit/value (${fmtBytes(st.optLong("kvBytes", 3096576))}).\n" +
            "Engine build: C++17 (NDK 28.2), tokenizer Rust (port of Gigatoken-style byte-level BPE; the upstream Python/PyO3 package cannot run on Android).\n" +
            "GPU: OpenCL/Vulkan are probed at runtime; training and inference in v1 run on the CPU backend with honest fallback reporting.\n" +
            "Optimizers are experimental implementations (IMA-Diode, IMA-PBF, IMA-SGDAT); they are not claimed to reproduce published methods.\n" +
            "Full 256B-token pretraining is not achievable on the Redmi Note 7 Pro. Checkpoints → Export .zip writes a binary checkpoint (weights, optimizer, KV cache, manifest) as a zip archive for backup or a larger system; tokenized streams stay in the selected storage target.\n" + est
        status.text = "RAM in engine: ${fmtBytes(st.optLong("ramBytes", 0))} · native ptr fallback: session ${if (Engine.ptr != 0L) "active" else "not created"}"
    }
}
