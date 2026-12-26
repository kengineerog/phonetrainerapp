package com.iqmax.ima

import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import kotlin.concurrent.thread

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

    /** One row of the System checks card (v1.34.0): title + chip, detail line, percent bar (max 1000). */
    private class CheckRow(val title: TextView, val chip: TextView, val detail: TextView, val bar: ProgressBar)
    private lateinit var storageCheck: CheckRow
    private lateinit var datasetCheck: CheckRow
    private lateinit var tokenCheckRow: CheckRow
    private lateinit var vulkanCheck: CheckRow
    private lateinit var openclCheck: CheckRow
    private lateinit var cpuCheck: CheckRow
    private lateinit var ramCheck: CheckRow
    @Volatile private var lastTele: JSONObject? = null
    @Volatile private var tokenBusy = false
    private var tokenResultFor: String? = null
    private var tokenResult: HfAuth.Result? = null
    private var hwDone = false
    private var cpuPrevMs = -1L
    private var cpuPrevWall = -1L
    private var cpuLoadPct = -1

    override fun build(): View {
        // build() makes new views on every tab switch: the cached probe is redrawn onto the new
        // gpuText by the first refresh() instead of staying at "Probing…".
        hwShownOn = null
        val c = act.vbox()
        val checks = act.card("System checks", "Live checks read on this device. Each bar shows a value or how far a check got: storage target (microSD?), last dataset share, Hugging Face token for gated datasets, Vulkan and OpenCL GPU, CPU load and RAM. Computed by the Rust core: " + CoreNative.version() + ".")
        storageCheck = addCheck(checks, Palette.accent)
        datasetCheck = addCheck(checks, Palette.accent)
        tokenCheckRow = addCheck(checks, Palette.accent)
        checks.addRow(act.button("Test token") { testToken() })
        vulkanCheck = addCheck(checks, Palette.purple)
        openclCheck = addCheck(checks, Palette.blue)
        cpuCheck = addCheck(checks, Palette.blue)
        ramCheck = addCheck(checks, Palette.blue)
        c.addView(checks)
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
        cpu.addRow(act.button("Apply scheduler") { applyScheduler() }, act.button("Re-probe") { hw = null; hwDone = false; loadHardware(); loadScheduler() })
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
        gpu.addV(act.button("Probe GPU") { hw = null; hwDone = false; loadHardware() })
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

    private fun addCheck(card: LinearLayout, barColor: Int): CheckRow {
        val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val t = act.label("…", 12f, Palette.text, mono = true)
        val ch = act.chip("…", Palette.dim, Palette.chip)
        head.addView(t, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(ch)
        card.addV(head)
        val d = act.label("…", 11f, Palette.dim, mono = true)
        card.addV(d)
        val b = act.progressBar(barColor)
        card.addV(b)
        card.spacer(4)
        return CheckRow(t, ch, d, b)
    }

    private fun show(r: CheckRow, c: SystemChecks.Check) {
        r.title.text = c.title
        val (fg, bg) = when (c.level) {
            SystemChecks.Level.OK -> Pair(Palette.accent, Palette.accentDim)
            SystemChecks.Level.WARN -> Pair(Palette.warn, Palette.warnDim)
            SystemChecks.Level.BAD -> Pair(Palette.danger, Palette.dangerDim)
            SystemChecks.Level.INFO -> Pair(Palette.blue, Palette.blueDim)
        }
        setChip(r.chip, c.chip, fg, bg)
        r.detail.text = c.detail
        r.bar.progress = SystemChecks.bar(c.percent)
    }

    /** Fills the System checks rows from the storage usage JSON, the dataset summary, token, probe and telemetry. */
    private fun updateChecks(u: JSONObject) {
        if (!::storageCheck.isInitialized) return
        val manifest = Datasets.loadManifest(act).optJSONArray("files") ?: JSONArray()
        val all = DatasetSummary.allVerified(manifest)
        show(storageCheck, SystemChecks.storage(u.optString("targetLabel"), u.optString("targetSaf").isNotEmpty(),
            u.optBoolean("targetRemovable"), u.optBoolean("targetOk", true), u.optBoolean("freeKnown", true),
            u.optLong("freeBytes"), u.optLong("totalBytes"), all.files, all.bytes, all.appFiles, all.appBytes))
        val s = DatasetSummary.load(act)
        if (s.id.isEmpty()) show(datasetCheck, SystemChecks.dataset("", 0, 0, 0, 0, ""))
        else {
            val st = DatasetSummary.verifiedIn(manifest, s.id)
            show(datasetCheck, SystemChecks.dataset(s.id, st.files, st.bytes, s.files, s.bytes, s.gated))
        }
        showTokenRow()
        val j = hw
        if (j != null) updateGpuChecks(j)
        else if (hwDone) showGpuNoData()
        updateTeleChecks()
    }

    /** Token row from the saved token, the inspected dataset meta and the last typed result. */
    private fun showTokenRow() {
        if (!::tokenCheckRow.isInitialized) return
        val tok = Storage.hfToken(act)
        val m = DatasetSummary.metaLoad(act)
        val base = SystemChecks.token(tok, m.id, m.gated)
        val r = tokenResult
        show(tokenCheckRow, when {
            tokenBusy -> SystemChecks.tokenTesting(base)
            r != null && tok.isNotEmpty() && tok == tokenResultFor -> SystemChecks.withResult(base, r)
            else -> base
        })
    }

    private fun showGpuNoData() {
        show(vulkanCheck, SystemChecks.gpuNoData(SystemChecks.VULKAN_TITLE))
        show(openclCheck, SystemChecks.gpuNoData(SystemChecks.OPENCL_TITLE))
    }

    private fun updateTeleChecks() {
        if (!::cpuCheck.isInitialized) return
        val t = lastTele
        show(cpuCheck, SystemChecks.cpu(cpuLoadPct, if (t != null) t.optDouble("maxTempC", -1.0) else -1.0))
        show(ramCheck, if (t != null) SystemChecks.ram(t.optLong("memTotalKB", 0), t.optLong("memAvailKB", 0)) else SystemChecks.ram(0, 0))
    }

    /** App process CPU (Process.getElapsedCpuTime) against the wall clock between two refreshes. */
    private fun sampleCpu() {
        val cpuMs = android.os.Process.getElapsedCpuTime()
        val wall = android.os.SystemClock.elapsedRealtime()
        if (cpuPrevWall >= 0L) cpuLoadPct = CpuSampler.percent(cpuPrevMs, cpuPrevWall, cpuMs, wall)
        cpuPrevMs = cpuMs
        cpuPrevWall = wall
    }

    private fun updateGpuChecks(j: JSONObject) {
        if (!::vulkanCheck.isInitialized) return
        val g = j.optJSONObject("gpu") ?: JSONObject()
        val oc = g.optJSONObject("opencl") ?: JSONObject()
        val vk = g.optJSONObject("vulkan") ?: JSONObject()
        show(vulkanCheck, SystemChecks.vulkan(vk.optBoolean("loader"), vk.optInt("devices"), vk.optString("deviceName"), vk.optBoolean("computeBackend")))
        show(openclCheck, SystemChecks.opencl(oc.optBoolean("loader"), oc.optBoolean("device"), oc.optString("deviceName"), oc.optBoolean("kernelBuild"), oc.optBoolean("kernelCorrect"), oc.optDouble("matvecMs", -1.0)))
    }

    /**
     * Checks the saved token in the background: access to the inspected gated dataset when there
     * is one (HfAuth.checkAccess), else the token itself (HfAuth.check, whoami-v2). A result is
     * kept only for the token it was made with, so a token cleared or changed during the check
     * never paints a stale row.
     */
    private fun testToken() {
        val tok = Storage.hfToken(act)
        if (tok.isEmpty()) { act.toast("No token saved: Settings → Hugging Face access"); return }
        if (tokenBusy) return
        tokenBusy = true
        val m = DatasetSummary.metaLoad(act)
        val gated = m.id.isNotEmpty() && SystemChecks.gated(m.gated)
        showTokenRow()
        thread {
            val r = if (gated) HfAuth.checkAccess(tok, m.id, m.sha) else HfAuth.check(tok)
            main.post {
                tokenBusy = false
                if (Storage.hfToken(act) == tok) { tokenResultFor = tok; tokenResult = r }
                showTokenRow()
            }
        }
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
            main.post {
                hw = j; hwDone = true; renderHw()
                if (j != null) updateGpuChecks(j)
                else if (::vulkanCheck.isInitialized) showGpuNoData()
            }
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
        updateGpuChecks(j)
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
        sampleCpu()
        updateChecks(u)
        if (!teleBusy) {
            teleBusy = true
            thread {
                val t = runCatching { JSONObject(Native.telemetryJson()) }.getOrNull()
                main.post {
                    teleBusy = false
                    lastTele = t
                    updateTeleChecks()
                    if (t != null && ::teleText.isInitialized) {
                        val freqs = t.optJSONArray("coreFreqKHz")
                        teleText.text = "RAM total ${fmtBytes(t.optLong("memTotalKB") * 1024)} · available ${fmtBytes(t.optLong("memAvailKB") * 1024)}\n" +
                            "device CPU load ${if (t.optDouble("cpuLoad", -1.0) >= 0) String.format("%.1f%%", t.optDouble("cpuLoad") * 100) else "unavailable (Android 8+ blocks /proc/stat for apps)"}\n" +
                            "max SoC/CPU temp: ${if (t.optDouble("maxTempC", -1.0) > 0) String.format("%.1f °C", t.optDouble("maxTempC")) else "not exposed"} · battery: ${if (t.optDouble("batteryTempC", -1000.0) > -100) String.format("%.1f °C", t.optDouble("batteryTempC")) else "not exposed"}\n" +
                            "core freq kHz: ${freqs ?: "[]"}"
                    }
                }
            }
        }
    }
}
