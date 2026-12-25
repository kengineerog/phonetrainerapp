package com.iqmax.ima

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlin.concurrent.thread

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
 * Spinner index to select in a rebuilt list: the item whose key matches [prevKey] if it still
 * exists, else [prevPos] clamped to the list (0 when the list is empty).
 */
fun <T> restoreIndex(items: List<T>, key: (T) -> String, prevKey: String?, prevPos: Int): Int {
    if (items.isEmpty()) return 0
    val byKey = if (prevKey == null) -1 else items.indexOfFirst { key(it) == prevKey }
    return if (byKey >= 0) byKey else prevPos.coerceIn(0, items.size - 1)
}

// ---------------------------------------------------------------------------
// 1. Dashboard
// ---------------------------------------------------------------------------

class DashboardScreen(act: MainActivity) : Screen(act) {
    override val title = "Dashboard"
    private lateinit var kParams: KV
    private lateinit var kPayload: KV
    private lateinit var kEngram: KV
    private lateinit var kComponents: TextView
    private lateinit var kState: KV
    private lateinit var kChunks: KV
    private lateinit var kTokens: KV
    private lateinit var kLoss: KV
    private lateinit var kLossParts: KV
    private lateinit var kAcc: KV
    private lateinit var kSpeed: KV
    private lateinit var kCycles: KV
    private lateinit var kFlips: KV
    private lateinit var kOpt: KV
    private lateinit var kCkpt: KV
    private lateinit var kRam: KV
    private lateinit var kStorage: TextView
    private lateinit var kExperiments: TextView
    private lateinit var autoSpinner: Spinner
    private lateinit var autoStartSpinner: Spinner
    private lateinit var autoCkptSpinner: Spinner
    private lateinit var autoStartHint: TextView
    private var startHintKey = ""
    /** Names of the valid checkpoints in the Continue selector (spinner position minus 1), newest first. */
    private var ckptChoiceNames: List<String> = emptyList()
    /** Checkpoint chosen for Continue, or null for "latest valid". Saved in the app settings; kept while that checkpoint still exists. */
    private var selectedCkpt: String? = null
    private var ckptSig = ""
    /** True while the Continue spinner list is rebuilt: selection callbacks from the adapter update are ignored. */
    private var loadingChoices = false
    private lateinit var autoBadge: TextView
    private lateinit var autoDetail: TextView
    private lateinit var autoProgress: ProgressBar
    private lateinit var autoChart: LineChartView
    private lateinit var autoSampleBox: LinearLayout
    private lateinit var autoSamplesSummary: TextView
    private lateinit var autoSamplesHolder: LinearLayout
    private lateinit var autoChecksHolder: LinearLayout
    private lateinit var autoHistoryHolder: LinearLayout
    private var historySig = ""
    private lateinit var manualPrompt: EditText
    private lateinit var manualBtn: android.widget.Button
    private lateinit var manualOut: TextView
    private var samplesSig = ""
    private var checksSig = ""
    private var specLoaded = false

    override fun build(): View {
        // build() runs again on every tab switch and creates new views, so the per-view caches must
        // start empty. Otherwise the rebuild signatures (and ckptSig for the checkpoint selector)
        // match the old values and the new holders are never filled: checks, history, samples and
        // the Continue checkpoint list would stay empty after a tab switch.
        startHintKey = ""; ckptSig = ""; ckptChoiceNames = emptyList(); loadingChoices = false
        selectedCkpt = PrototypePrefs.continueCheckpoint(act).ifEmpty { null }
        checksSig = ""; historySig = ""; samplesSig = ""
        val c = act.vbox()
        val head = act.card("IMA — Iq-Max-Autocomplete", "RE-256 recurrent-depth binary transformer · 256,000,000 parameters · 1-bit weights, optimizer state and KV cache")
        c.addView(head)

        val auto = act.card("Automatic prototype (one tap)",
            "Press Start: get data, build the vocabulary, tokenize, train, save a checkpoint, run automatic checks and make 3 sample completions (best first) with the trained model. " +
                "It uses an existing token stream or raw file first; if none exist it downloads Trelis/tiny-shakespeare/input.txt (1.1 MB, public) from Hugging Face. " +
                "Samples are masked to the built vocabulary, so the text decodes. You can also type a prompt and press Check now for a manual check. " +
                "This makes a small working prototype (512–8,192 tokens), not the 256B-token pretraining run.")
        autoSpinner = act.darkSpinner(AutoPrototype.BUDGETS.map { it.first })
        autoSpinner.setSelection(PrototypePrefs.budget(act).coerceIn(0, AutoPrototype.BUDGETS.size - 1), false)
        autoSpinner.onSelect { pos ->
            val i = pos.coerceIn(0, AutoPrototype.BUDGETS.size - 1)
            if (i != PrototypePrefs.budget(act)) PrototypePrefs.setBudget(act, i)
        }
        auto.addV(autoSpinner)
        autoStartSpinner = act.darkSpinner(listOf("Start: fresh weights", "Start: continue from a checkpoint"))
        val startCont = PrototypePrefs.continueFromCheckpoint(act)
        autoStartSpinner.setSelection(if (startCont) 1 else 0, false)
        auto.addV(autoStartSpinner)
        // Checkpoint for Continue: "Latest valid: <name>" or one entry per valid checkpoint. Off for fresh weights.
        autoCkptSpinner = act.darkSpinner(mutableListOf("Latest valid checkpoint"))
        autoCkptSpinner.isEnabled = startCont
        autoCkptSpinner.alpha = if (startCont) 1f else 0.45f
        auto.addV(autoCkptSpinner, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(4f) })
        autoStartSpinner.onSelect { pos ->
            autoCkptSpinner.isEnabled = pos == 1
            autoCkptSpinner.alpha = if (pos == 1) 1f else 0.45f
            if ((pos == 1) != PrototypePrefs.continueFromCheckpoint(act)) PrototypePrefs.setContinueFromCheckpoint(act, pos == 1)
            startHintKey = ""
        }
        autoCkptSpinner.onSelect { pos ->
            // Not a user choice: callbacks while the list is rebuilt (loadingChoices) and before the
            // valid checkpoint list has loaded (ckptChoiceNames is empty).
            if (loadingChoices || ckptChoiceNames.isEmpty()) return@onSelect
            val name = if (pos <= 0) null else ckptChoiceNames.getOrNull(pos - 1)
            if (name != selectedCkpt) {
                selectedCkpt = name
                PrototypePrefs.setContinueCheckpoint(act, name)
                refreshAuto()
            }
        }
        autoStartHint = act.label("", 10.5f, Palette.dim)
        auto.addV(autoStartHint)
        auto.addRow(
            act.button("Start", primary = true) { startAuto() },
            act.button("Stop") {
                if (!AutoPrototype.running) { act.toast("No automatic run active"); return@button }
                AutoPrototype.cancelRequested = true
                if (Engine.training) Engine.stop()
                act.toast("Stop requested")
            }
        )
        val badgeRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }
        autoBadge = act.chip("NOT RUN YET", Palette.dim, Palette.chip)
        badgeRow.addView(autoBadge)
        auto.addV(badgeRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = act.dp(6f); bottomMargin = act.dp(2f)
        })
        autoProgress = act.progressBar()
        autoProgress.visibility = View.GONE
        auto.addV(autoProgress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(8f)).apply {
            topMargin = act.dp(4f); bottomMargin = act.dp(4f)
        })
        autoDetail = act.label("", 11f, Palette.text, mono = true)
        auto.addV(autoDetail)
        autoChecksHolder = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        auto.addV(autoChecksHolder)
        autoHistoryHolder = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        auto.addV(autoHistoryHolder)
        autoChart = LineChartView(act).apply { title = "next-token loss per chunk"; lineColor = Palette.accent }
        autoChart.visibility = View.GONE
        auto.addV(autoChart, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(96f)).apply {
            topMargin = act.dp(6f)
        })
        autoSampleBox = LinearLayout(act).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                cornerRadius = act.dp(8f).toFloat()
                setColor(Palette.sampleBg)
                setStroke(act.dp(1f), Palette.accentDim)
            }
            setPadding(act.dp(10f), act.dp(8f), act.dp(10f), act.dp(8f))
            visibility = View.GONE
        }
        autoSampleBox.addView(act.label("SAMPLE COMPLETIONS — BEST FIRST", 10f, Palette.accent, bold = true).apply { letterSpacing = 0.08f })
        autoSamplesSummary = act.label("", 10.5f, Palette.dim)
        autoSampleBox.addView(autoSamplesSummary)
        autoSamplesHolder = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        autoSampleBox.addView(autoSamplesHolder)
        auto.addV(autoSampleBox, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = act.dp(8f)
        })
        val manual = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        manual.addView(act.label("MANUAL CHECK", 10f, Palette.accent, bold = true).apply {
            letterSpacing = 0.08f; setPadding(0, act.dp(8f), 0, 0)
        })
        manual.addView(act.label("Type a prompt, then press Check now: the app runs one masked completion with the current model and shows the ids, the mask and the result. The automatic run already makes 3 samples by itself.", 10.5f, Palette.dim))
        manualPrompt = act.edit("The ", "prompt for the manual check")
        manual.addV(manualPrompt, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(4f) })
        manualBtn = act.button("Check now") { runManualCheck() }
        manual.addRow(manualBtn)
        manualOut = act.label("", 11f, Palette.text, mono = true)
        manual.addV(manualOut)
        auto.addV(manual)
        auto.addRow(act.button("Report (view, copy, share)") { showReport() })
        c.addView(auto)

        val spec = act.card("Model specification (validated natively)")
        kParams = KV(act, "Parameters", "–"); kParams.addTo(spec)
        kPayload = KV(act, "Packed payload", "–"); kPayload.addTo(spec)
        kEngram = KV(act, "Engram", "–"); kEngram.addTo(spec)
        kComponents = act.label("", 11f, Palette.dim, mono = true)
        spec.addV(kComponents)
        c.addView(spec)
        specLoaded = false

        val live = act.card("Current session")
        kState = KV(act, "State", "idle"); kState.addTo(live)
        kChunks = KV(act, "Chunks", "–"); kChunks.addTo(live)
        kTokens = KV(act, "Tokens processed", "0"); kTokens.addTo(live)
        kLoss = KV(act, "Loss (EMA, next-token)", "–"); kLoss.addTo(live)
        kLossParts = KV(act, "Loss components", "–"); kLossParts.addTo(live)
        kAcc = KV(act, "Accuracy", "–"); kAcc.addTo(live)
        kSpeed = KV(act, "Throughput", "– tok/s"); kSpeed.addTo(live)
        kCycles = KV(act, "Avg recurrent depth", "–"); kCycles.addTo(live)
        kFlips = KV(act, "Flip rate / step", "–"); kFlips.addTo(live)
        kOpt = KV(act, "Optimizer", "–"); kOpt.addTo(live)
        kCkpt = KV(act, "Checkpoints saved", "0"); kCkpt.addTo(live)
        kRam = KV(act, "Engine memory", "–"); kRam.addTo(live)
        live.addRow(
            act.button("Open Training") { act.selectTab(3) },
            act.button("Save checkpoint", primary = true) {
                val name = "manual_" + android.text.format.DateFormat.format("MMdd_HHmmss", System.currentTimeMillis())
                thread {
                    val r = Engine.saveCheckpoint(name.toString())
                    act.runOnUiThread { act.toast(if (r.optBoolean("ok")) "Checkpoint saved: $name" else "Save failed: ${r.optString("error")}") }
                }
            }
        )
        c.addView(live)

        val stor = act.card("Storage & experiments")
        kStorage = act.label("", 12f, Palette.text, mono = true)
        stor.addV(kStorage)
        kExperiments = act.label("", 12f, Palette.dim)
        stor.addV(kExperiments)
        c.addView(stor)

        val honest = act.card("Research honesty")
        honest.addV(act.label(
            "This device is a development and experimental training platform. A full 256B-token pretraining run needs far more compute than a phone provides. " +
                "The training screen reports measured tokens/s and the real processed-token count. Experiments compare configurations on small token budgets; treat them as preliminary measurements, not architectural proof.",
            11f, Palette.dim))
        c.addView(honest)
        runCatching { showManual(AutoPrototype.loadManualCheck(act)) }
        return act.screenScroll(c)
    }

    override fun refresh() {
        if (!specLoaded) {
            runCatching {
                val s = JSONObject(Native.specJson())
                kParams.set("${s.optLong("totalParams")}")
                kPayload.set("${s.optLong("payloadBytes")} bytes" + if (s.optBoolean("valid")) "  ✓ exact" else "  ✗ invalid")
                kEngram.set("${s.optLong("engramParams")} (exact 64M)")
                kComponents.text = AutoPrototype.specSummary(s)
                specLoaded = true
            }
        }
        val st = Engine.refreshStatus()
        val cfg = st.optJSONObject("config") ?: JSONObject()
        kState.set(st.optString("state", "idle") + (if (st.optBoolean("paused")) " (paused)" else "") + (if (st.optString("error").isNotEmpty()) " · ${st.optString("error")}" else ""))
        val cTarget = st.optLong("chunksTarget")
        kChunks.set("${st.optLong("chunksDone")} / ${if (cTarget > 0) cTarget else "∞"} · session ${String.format("%.1f s", st.optDouble("sessionMs", 0.0) / 1000.0)}")
        kTokens.set("${st.optLong("tokensThisRun")} (run) · ${st.optLong("tokensTotal")} (all runs) · model ${st.optLong("modelProcessedTokens")}")
        val loss = st.optDouble("loss", -1.0)
        val lnext = st.optDouble("lossNext", -1.0)
        kLoss.set(if (loss < 0) "–" else String.format("%.4f  (next-token %.4f)", loss, lnext))
        kLossParts.set("MTP ${f3(st.optDouble("lossMtp", -1.0))} · halt ${f3(st.optDouble("lossHalt", -1.0))} · ponder ${f3(st.optDouble("lossPonder", -1.0))}\n" +
            "scope ${f3(st.optDouble("lossScope", -1.0))} · boundary ${f3(st.optDouble("lossBoundary", -1.0))} · engram hit ${String.format("%.1f%%", st.optDouble("engramHitRate", 0.0) * 100)}")
        kAcc.set(String.format("top-1 %.2f%% · MTP top-1 %.2f%%\nscope %.1f%% · boundary %.1f%% · conf %.2f", st.optDouble("top1Acc", 0.0) * 100, st.optDouble("mtpTop1Acc", 0.0) * 100, st.optDouble("scopeAcc", 0.0) * 100, st.optDouble("boundaryAcc", 0.0) * 100, st.optDouble("engramConfidence", 0.0)))
        val tps = st.optDouble("tokensPerSec", 0.0)
        kSpeed.set(String.format("%.3f tok/s · %.0f ms/token", tps, if (tps > 0) 1000.0 / tps else 0.0))
        kCycles.set(if (st.optLong("tokensThisRun") > 0) String.format("%.2f cycles", st.optDouble("avgCycles", 0.0)) else "–")
        kFlips.set(String.format("%.2e", st.optDouble("flipRate", 0.0)))
        kOpt.set(cfg.optString("optimizer", "–"))
        kCkpt.set("${st.optInt("checkpointCount", 0)} · last: ${st.optString("lastCheckpoint", "–").substringAfterLast('/')}")
        kRam.set(fmtBytes(st.optLong("ramBytes", 0)) + " (params 32 MB + optimizer 32 MB + KV " + fmtBytes(st.optLong("kvBytes", 0).toLong()) + ")")
        val u = Storage.usage(act)
        kStorage.text = (if (u.optBoolean("freeKnown", true)) "free ${fmtBytes(u.optLong("freeBytes"))} of ${fmtBytes(u.optLong("totalBytes"))}" else "free space on target: unknown") + "\n" +
            "datasets ${fmtBytes(u.optLong("datasetsBytes"))} · checkpoints ${fmtBytes(u.optLong("checkpointsBytes"))} · tokenized ${fmtBytes(u.optLong("prepBytes"))} · logs ${fmtBytes(u.optLong("logsBytes"))}\n" +
            "raw storage: ${u.optString("targetLabel")}" + (if (u.optBoolean("targetSaf")) " (SAF)" else " (internal)")
        val results = Experiments.loadResults(act)
        kExperiments.text = "Experiment results recorded: ${results.length()} · tokenizer: " + (if (Tokenizer.info(act).optBoolean("loaded")) "loaded" else "not built yet")
        refreshAuto(st)
    }

    private fun f3(v: Double) = if (v < 0) "–" else String.format("%.3f", v)

    private fun chipFg(state: String) = when (state) {
        "ready" -> Palette.accent
        "running" -> Palette.blue
        "stopped", "interrupted" -> Palette.warn
        "error" -> Palette.danger
        else -> Palette.dim
    }

    private fun chipBg(state: String) = when (state) {
        "ready" -> Palette.accentDim
        "running" -> Palette.blueDim
        "stopped", "interrupted" -> Palette.warnDim
        "error" -> Palette.dangerDim
        else -> Palette.chip
    }

    private fun refreshAuto(live: JSONObject? = null) {
        if (!::autoDetail.isInitialized) return
        val cs = AutoPrototype.cardState(act, live)
        setChip(autoBadge, cs.badge, chipFg(cs.state), chipBg(cs.state))
        autoDetail.text = cs.detail
        if (cs.state == "running") {
            autoProgress.visibility = View.VISIBLE
            autoProgress.progress = cs.progressPm
        } else autoProgress.visibility = View.GONE
        if (cs.series.isNotEmpty()) {
            autoChart.series = cs.series
            autoChart.visibility = View.VISIBLE
        } else autoChart.visibility = View.GONE
        val cSig = cs.checks.joinToString("|") { "${it.ok}:${it.name}:${it.detail}" }
        if (cs.checks.isEmpty()) {
            autoChecksHolder.visibility = View.GONE
            checksSig = ""
        } else {
            autoChecksHolder.visibility = View.VISIBLE
            if (cSig != checksSig) {
                checksSig = cSig
                autoChecksHolder.removeAllViews()
                autoChecksHolder.addView(act.label("AUTOMATIC CHECKS  " + cs.checks.count { it.ok } + " / " + cs.checks.size + " passed", 10f, Palette.accent, bold = true).apply {
                    letterSpacing = 0.08f; setPadding(0, act.dp(4f), 0, act.dp(2f))
                })
                for (c in cs.checks) {
                    autoChecksHolder.addView(act.label((if (c.ok) "\u2713 " else "\u2717 ") + c.name + ": " + c.detail, 11f,
                        if (c.ok) Palette.text else Palette.danger, mono = true))
                }
            }
        }
        val hSig = cs.history.joinToString("|")
        if (cs.history.isEmpty()) {
            autoHistoryHolder.visibility = View.GONE
            historySig = ""
        } else {
            autoHistoryHolder.visibility = View.VISIBLE
            if (hSig != historySig) {
                historySig = hSig
                autoHistoryHolder.removeAllViews()
                autoHistoryHolder.addView(act.label("RUN HISTORY — newest first (" + cs.history.size + (if (cs.history.size == 1) " run" else " runs") + ")", 10f, Palette.accent, bold = true).apply {
                    letterSpacing = 0.08f; setPadding(0, act.dp(6f), 0, act.dp(2f))
                })
                for (hline in cs.history) {
                    autoHistoryHolder.addView(act.label(hline, 10f, Palette.text, mono = true).apply { setPadding(0, act.dp(2f), 0, 0) })
                }
            }
        }
        // The hint and the Continue checkpoint selector only change when a run changes state, a checkpoint
        // directory changes or the user changes a selection, so the checkpoint scan is skipped on most ticks
        // (no per-tick walk over every checkpoint file).
        val hintKey = cs.state + "|" + Engine.checkpointsDir().lastModified() +
            "|" + (if (cs.state == "running") "" else cs.detail.hashCode()) +
            "|" + autoStartSpinner.selectedItemPosition + "|" + (selectedCkpt ?: "-")
        if (hintKey != startHintKey) {
            startHintKey = hintKey
            val valid = AutoPrototype.validCheckpoints(act)
            showCkptChoices(valid)
            val latest = valid.firstOrNull()
            val chosen = selectedCkpt?.let { n -> valid.firstOrNull { it.name == n } }
            val load = chosen ?: latest
            autoStartHint.text = if (load == null)
                "Fresh: reset the session to the same deterministic weights before training. Continue: no valid checkpoint yet, so run once with fresh weights first."
            else {
                val which = if (chosen != null) "chosen checkpoint" else "latest valid checkpoint"
                val toks = if (load.summary.has("processedTokens")) String.format(Locale.US, "%,d", load.summary.optLong("processedTokens")) + " tokens trained" else "trained token count unknown"
                "Fresh: reset the session to the same deterministic weights before training. Continue ($which): load ${load.name} ($toks) first, then train the selected budget again from the start of the token stream."
            }
        }
        val sSig = cs.samples.joinToString("|") { "${it.best}:${it.prompt}:${it.text}:${it.meta}" }
        if (cs.samples.isEmpty()) {
            autoSampleBox.visibility = View.GONE
            samplesSig = ""
        } else {
            autoSampleBox.visibility = View.VISIBLE
            if (sSig != samplesSig) {
                samplesSig = sSig
                autoSamplesSummary.text = cs.sampleSummary
                autoSamplesSummary.visibility = if (cs.sampleSummary.isEmpty()) View.GONE else View.VISIBLE
                autoSamplesHolder.removeAllViews()
                for ((i, s) in cs.samples.withIndex()) {
                    val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, act.dp(6f), 0, 0) }
                    head.addView(act.chip(if (s.best) "BEST" else "#${i + 1}",
                        if (s.best) Palette.accent else Palette.dim, if (s.best) Palette.accentDim else Palette.chip))
                    head.addView(act.label(" prompt: \"" + s.prompt.replace("\n", "\\n") + "\"", 11f, Palette.dim, mono = true),
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    autoSamplesHolder.addView(head)
                    val tv = act.label(if (s.text.isEmpty()) "(no printable text)" else s.text, 14f, Palette.text, mono = true)
                    if (s.text.isEmpty()) tv.setTextColor(Palette.dim)
                    tv.setPadding(0, act.dp(2f), 0, 0)
                    autoSamplesHolder.addView(tv)
                    autoSamplesHolder.addView(act.label(s.meta, 10.5f, Palette.dim))
                }
            }
        }
    }

    private fun showManual(jo: JSONObject?) {
        if (!::manualOut.isInitialized) return
        if (jo == null) {
            manualOut.text = "No manual check yet."
            return
        }
        if (!jo.optBoolean("ok", false)) {
            manualOut.text = "Error: " + jo.optString("error")
            return
        }
        val text = jo.optString("text").ifEmpty { "(no printable text)" }
        manualOut.text = "prompt: \"" + jo.optString("prompt").replace("\n", "\\n") + "\"\n" +
            "session: " + jo.optString("session").ifEmpty { "current session" } + "\n" +
            "completion: $text\n" +
            "tokens: ${jo.optInt("tokens")} · ids: ${jo.optString("ids")}\n" +
            "mask: [${jo.optInt("maskMin")}, ${jo.optInt("maskMax")}) · all ids inside: ${jo.optBoolean("inMask")} · readable chars: ${jo.optInt("readable")}\n" +
            "stopped by boundary: ${jo.optBoolean("stoppedByBoundary")} · ${String.format("%.0f", jo.optDouble("ms", 0.0))} ms" +
            " · draft checks: ${jo.optInt("draftChecks")} · accepted: ${jo.optInt("acceptedDrafts")}"
    }

    private fun runManualCheck() {
        val prompt = manualPrompt.text.toString()
        manualBtn.isEnabled = false
        manualOut.text = "Checking with the current model…"
        thread {
            val jo = try {
                AutoPrototype.manualCheck(act, prompt)
            } catch (t: Throwable) {
                JSONObject().put("ok", false).put("error", t.message ?: t.toString())
            }
            act.runOnUiThread {
                if (!::manualBtn.isInitialized) return@runOnUiThread
                manualBtn.isEnabled = true
                showManual(jo)
            }
        }
    }

    /** Plain-text report dialog: selectable text with Copy (clipboard) and Share (text intent). */
    private fun showReport() {
        val text = AutoPrototype.report(act)
        val tv = act.label(text, 10.5f, Palette.text, mono = true)
        tv.setTextIsSelectable(true)
        val scroll = ScrollView(act).apply {
            setPadding(act.dp(14f), act.dp(10f), act.dp(14f), act.dp(4f))
            addView(tv)
        }
        android.app.AlertDialog.Builder(act)
            .setTitle("Automatic prototype report")
            .setView(scroll)
            .setPositiveButton("Copy") { _, _ ->
                val cm = act.getSystemService(android.content.ClipboardManager::class.java)
                cm?.setPrimaryClip(android.content.ClipData.newPlainText("IMA Trainer report", text))
                act.toast("Report copied to clipboard")
            }
            .setNeutralButton("Share") { _, _ ->
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "IMA Trainer report")
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                runCatching { act.startActivity(Intent.createChooser(send, "Share IMA Trainer report")) }
                    .onFailure { act.toast("No app available to share the report") }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun startAuto() {
        if (AutoPrototype.running) { act.toast("Automatic run already active"); return }
        if (Engine.training) { act.toast("A training run is already active. Stop it first."); return }
        val chunks = AutoPrototype.BUDGETS[autoSpinner.selectedItemPosition.coerceIn(0, AutoPrototype.BUDGETS.size - 1)].second
        val cont = autoStartSpinner.selectedItemPosition == 1
        AutoPrototype.start(act, chunks, cont, if (cont) selectedCkpt else null)
        refreshAuto()
    }

    /** Rebuild the Continue checkpoint selector: "Latest valid: <name>" plus one line per valid checkpoint. */
    private fun showCkptChoices(valid: List<CheckpointStore.Info>) {
        val items = ArrayList<String>()
        items.add(valid.firstOrNull()?.let { "Latest valid: ${it.name}" } ?: "Latest valid checkpoint")
        for (v in valid) items.add(AutoPrototype.checkpointChoiceLabel(v))
        val sig = items.joinToString("|")
        if (sig == ckptSig) return
        ckptSig = sig
        loadingChoices = true
        try {
            ckptChoiceNames = valid.map { it.name }
            @Suppress("UNCHECKED_CAST")
            val ad = autoCkptSpinner.adapter as android.widget.ArrayAdapter<String>
            ad.clear()
            ad.addAll(items)
            ad.notifyDataSetChanged()
            val want = if (selectedCkpt != null && ckptChoiceNames.contains(selectedCkpt)) ckptChoiceNames.indexOf(selectedCkpt) + 1 else 0
            autoCkptSpinner.setSelection(want.coerceIn(0, items.size - 1), false)
        } finally {
            loadingChoices = false
        }
        // A chosen checkpoint that no longer exists (deleted, imported over) falls back to "latest valid".
        if (selectedCkpt != null && !ckptChoiceNames.contains(selectedCkpt)) {
            selectedCkpt = null
            PrototypePrefs.setContinueCheckpoint(act, null)
        }
    }
}

// ---------------------------------------------------------------------------
// 2. Datasets
// ---------------------------------------------------------------------------

class DatasetsScreen(act: MainActivity) : Screen(act) {
    override val title = "Datasets"
    private lateinit var searchEdit: EditText
    private lateinit var searchResults: LinearLayout
    private lateinit var catalogBox: LinearLayout
    private lateinit var detailBox: LinearLayout
    private lateinit var rootScroll: ScrollView
    private lateinit var statusText: TextView
    private lateinit var manifestText: TextView
    private var currentMeta: JSONObject? = null
    private var currentId: String = ""
    private var currentFiles: JSONArray? = null
    private var selected: MutableSet<String> = mutableSetOf()
    private val main = Handler(Looper.getMainLooper())

    override fun build(): View {
        val c = act.vbox()
        c.addView(act.card("Hugging Face Dataset Manager", "Search, inspect metadata/license/revision, pick individual shards, resumable download with size + SHA-256 verification, cross-dataset dedup and storage accounting."))

        val search = act.card("Search Hugging Face")
        searchEdit = act.edit("", "dataset query, e.g. fineweb")
        search.addV(searchEdit)
        search.addRow(
            act.button("Search", primary = true) { doSearch() },
            act.button("Add by ID") { inspect(searchEdit.text.toString().trim()) }
        )
        searchResults = act.vbox()
        search.addV(searchResults)
        c.addView(search)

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
        statusText = act.label("Idle.", 12f, Palette.text, mono = true)
        st.addV(statusText)
        manifestText = act.label("", 11f, Palette.dim, mono = true)
        st.addV(manifestText)
        st.addRow(
            act.button("Refresh manifest") { updateManifestText() },
            act.button("Storage folder (SAF)") { act.pickTree(this, PickAction.STORAGE_FOLDER) }
        )
        c.addView(st)
        rootScroll = act.screenScroll(c)
        return rootScroll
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
                // A recreated activity has no inspected dataset or file selection yet: the folder is
                // saved and the user picks the files again. In the same activity the download continues.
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

    private fun doSearch() {
        val q = searchEdit.text.toString().trim()
        if (q.isEmpty()) return
        statusText.text = "Searching…"
        thread {
            val arr = Datasets.search(act, q)
            main.post {
                searchResults.removeAllViews()
                if (arr.length() == 0) {
                    searchResults.addView(act.label("No results or network unavailable.", 12f, Palette.dim))
                } else {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val row = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                        row.addView(act.label("${o.optString("id")}\n↓${o.optInt("downloads")} · ♥${o.optInt("likes")}", 12f, Palette.text, mono = true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                        row.addView(act.button("Inspect") { inspect(o.optString("id")) })
                        searchResults.addView(row)
                    }
                }
                statusText.text = "Search: ${arr.length()} results for \"$q\""
            }
        }
    }

    private fun inspect(id: String) {
        if (id.isEmpty()) return
        currentId = id
        currentMeta = null; currentFiles = null; selected = mutableSetOf()
        detailBox.removeAllViews()
        statusText.text = "Fetching metadata for $id …"
        thread {
            val meta = Datasets.fetchMeta(act, id)
            main.post {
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
        scrollToDetail()
    }

    private fun loadTree(id: String, meta: JSONObject) {
        val rev = meta.optString("sha")
        statusText.text = "Listing files of $id @ ${rev.take(10)} …"
        thread {
            val (arr, err) = Datasets.fetchTree(act, id, rev)
            val cs = Datasets.configSplitIndex(meta)
            main.post {
                if (err != null) { statusText.text = "Tree error for $id: $err"; return@post }
                currentFiles = arr
                val card = act.card("Files (${arr.length()})", "Real sizes from the HF tree API. Select individual shards; total is computed from selected files. Config/split comes from the dataset card patterns and served splits when known.")
                val sorted = ArrayList<JSONObject>()
                for (i in 0 until arr.length()) sorted.add(arr.getJSONObject(i))
                sorted.sortBy { it.optLong("size") }
                val limit = minOf(sorted.size, 60)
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
                        setOnCheckedChangeListener { _, on -> if (on) selected.add(path) else selected.remove(path); updateSel(total) }
                    }
                    checks.add(Pair(path, cb))
                    card.addV(cb)
                }
                if (sorted.size > limit) card.addV(act.label("Showing the $limit smallest files of ${sorted.size}. Use search / smaller subsets.", 10f, Palette.dim))
                card.addV(total)
                card.addRow(
                    act.button("Download selected", primary = true) { startDownload() },
                    act.button("Clear") { selected.clear(); for ((_, cb) in checks) cb.isChecked = false; updateSel(total) }
                )
                // Keep the dataset card above the file list: revision, license, gated flag,
                // configs and splits stay visible while files are selected.
                detailBox.addView(card)
                statusText.text = "Loaded ${arr.length()} files for $id"
                scrollToDetail()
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
        thread {
            var okCount = 0
            for ((idx, f) in files.withIndex()) {
                val path = f.optString("path")
                val (cfg, spl) = cs.resolve(path)
                main.post { statusText.text = "Downloading ${idx + 1}/${files.size} → ${target.label}: $path\n0 B / ${fmtBytes(f.optLong("size"))}" }
                var lastPost = 0L
                val r = Datasets.download(act, id, rev, path, f.optLong("size"), f.optString("sha256"), categoryOf(id), lic, cfg, spl) { have, total ->
                    val now = System.currentTimeMillis()
                    if (now - lastPost > 120 || have == total) {
                        lastPost = now
                        main.post { statusText.text = "Downloading ${idx + 1}/${files.size} → ${target.label}: $path\n${fmtBytes(have)} / ${fmtBytes(total)}" }
                    }
                }
                if (r.optBoolean("ok")) okCount++ else main.post { statusText.text = "Failed $path: ${r.optString("error")}" }
            }
            main.post {
                statusText.text = "Download finished: $okCount/${files.size} files verified → ${target.label}."
                updateManifestText()
            }
        }
    }

    private fun categoryOf(id: String): String {
        Datasets.CATALOG.firstOrNull { it.id == id }?.let { return it.category }
        return "Other"
    }
}

// ---------------------------------------------------------------------------
// 3. Vocabulary Lab
// ---------------------------------------------------------------------------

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
    private val sampleMB = listOf(8, 32, 64, 128)

    override fun build(): View {
        // build() makes new views on every tab switch: clear the scanned-source cache so the first
        // refresh() rescans and refills the spinner instead of "(no raw text files found)".
        sources = emptyList(); lastSourceScan = 0L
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
        sourceSpinner.onSelect { pos -> sources.getOrNull(pos)?.let { selectedSourceKey = sourceKey(it) } }
        build.addV(sourceSpinner)
        build.addRow(
            act.button("Rescan sources") { refreshSources() },
            act.button("Import text via SAF") { importText() }
        )
        build.addV(act.label("Sample budget:", 11f, Palette.dim))
        sampleSpinner = act.darkSpinner(sampleMB.map { "$it MB" }, 1)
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
        return act.screenScroll(c)
    }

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
        val budgetBytes = sampleMB[sampleSpinner.selectedItemPosition.coerceIn(0, sampleMB.size - 1)].toLong() * 1024 * 1024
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

// ---------------------------------------------------------------------------
// 4. Training
// ---------------------------------------------------------------------------

class TrainingScreen(act: MainActivity) : Screen(act) {
    override val title = "Training"
    private lateinit var tokenSpinner: Spinner
    private lateinit var optSpinner: Spinner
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
    private data class TokenPick(val label: String, val name: String, val size: Long, val file: File?, val uri: Uri?)
    private var tokenFiles: List<TokenPick> = emptyList()
    private var lastTokenScan = 0L
    /** Name of the token stream chosen in the spinner; kept while that file still exists. */
    private var selectedTokenName: String? = null
    /** Result of the last raw-file tokenization, shown on the Run control line while idle. */
    private var tokenizeNote = ""

    override fun build(): View {
        // build() makes new views on every tab switch: clear the token-file cache so the first
        // refresh() rescans and refills the spinner instead of "(no tokenized files yet)".
        tokenFiles = emptyList(); lastTokenScan = 0L
        val c = act.vbox()
        c.addView(act.card("Training engine", "Pure 1-bit native engine (C++/JNI). Each step updates binary weights + binary momentum through the selected optimizer; checkpoints are written atomically with SHA-256 manifests."))

        val data = act.card("Token stream")
        data.addV(act.label("Tokenized file (.tokens, int32 LE):", 11f, Palette.dim))
        tokenSpinner = act.darkSpinner(listOf("(no tokenized files yet)"))
        tokenSpinner.onSelect { pos -> tokenFiles.getOrNull(pos)?.let { selectedTokenName = it.name } }
        data.addV(tokenSpinner)
        data.addRow(act.button("Rescan files") { refreshTokens() }, act.button("Go to Vocabulary") { act.selectTab(2) })
        data.addRow(act.button("Import .tokens via SAF") { importTokens() }, act.button("Tokenize raw file…") { tokenizeRaw() })
        c.addView(data)

        val cfg = act.card("Configuration")
        cfg.addV(act.label("Optimizer", 11f, Palette.dim))
        optSpinner = act.darkSpinner(listOf("IMA-Diode", "IMA-PBF", "IMA-SGDAT"))
        cfg.addV(optSpinner)
        cfg.addV(act.label("Chunk tokens (context per chunk)", 11f, Palette.dim))
        chunkSpinner = act.darkSpinner(listOf("8", "16", "24", "32", "48", "64"), 1)
        cfg.addV(chunkSpinner)
        cfg.addV(act.label("Max chunks this run (0 = all available)", 11f, Palette.dim))
        maxChunksEdit = act.edit("4", "4", numeric = true)
        cfg.addV(maxChunksEdit)
        cfg.addV(act.label("Fixed cycles (when adaptive depth is off)", 11f, Palette.dim))
        cyclesSpinner = act.darkSpinner(listOf("1", "2", "3", "4"), 1)
        cfg.addV(cyclesSpinner)
        cfg.addV(act.label("Checkpoint every N chunks (0 = only at end)", 11f, Palette.dim))
        ckptSpinner = act.darkSpinner(listOf("1", "2", "4", "8", "0"), 1)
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
        cfg.addRow(
            act.button("Apply config") { Engine.setConfig(buildConfigJson()); act.toast("Configuration applied") },
            act.button("Save as default", primary = false) { Engine.setConfig(buildConfigJson()) }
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
        chart = LineChartView(act).apply { title = "loss next-token" }
        live.addV(chart, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(110f)))
        live.addV(act.label("Loss EMA (total weighted objective)", 11f, Palette.dim))
        chart2 = LineChartView(act).apply { title = "loss EMA"; lineColor = Palette.purple }
        live.addV(chart2, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(96f)))
        live.addV(act.label("Recurrent depth distribution", 11f, Palette.dim))
        depthHist = BarHistView(act).apply { labels = listOf("fixed/0", "1 cycle", "2 cycles", "3 cycles", "4 cycles"); barColor = Palette.blue }
        live.addV(depthHist, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(92f)))
        live.addV(act.label("ACL scope distribution", 11f, Palette.dim))
        scopeHist = BarHistView(act).apply { labels = listOf("word", "phrase", "sentence", "paragraph", "block"); barColor = Palette.purple }
        live.addV(scopeHist, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, act.dp(92f)))
        c.addView(live)

        c.addView(act.card("Causal training and masked generation",
            "Each position sees only the past tokens: attention covers previous positions only, and the next-token target is the real next token in the stream. " +
                "The MTP heads predict the next 1–3 tokens as an auxiliary training task. After training, generation with a loaded vocabulary picks only ids in [16, vocab size): raw byte tokens and learned merges. " +
                "Ids above the built vocabulary and special ids 0–15 are never picked."))

        val gen = act.card("Autocomplete / generation probe", "Runs the current session model with ACL scope control, boundary stop and MTP draft verification.")
        genPrompt = act.edit("The quick brown fox")
        gen.addV(genPrompt)
        genScope = act.darkSpinner(listOf("Auto", "Word", "Phrase", "Sentence", "Paragraph", "Structural block"))
        genDomain = act.darkSpinner(listOf("General", "Code"))
        gen.addRow(genScope, genDomain)
        genMax = act.edit("8", "8", numeric = true)
        gen.addRow(genMax, act.button("Generate", primary = true) { runGenerate() })
        genOut = act.label("", 12f, Palette.text, mono = true)
        gen.addV(genOut)
        c.addView(gen)
        return act.screenScroll(c)
    }

    private fun refreshTokens(prefer: String? = null) {
        val prevKey = prefer ?: selectedTokenName ?: tokenFiles.getOrNull(tokenSpinner.selectedItemPosition)?.name
        val prevPos = tokenSpinner.selectedItemPosition
        val picks = ArrayList<TokenPick>()
        val files = Engine.tokenizedDir().listFiles()?.filter { it.name.endsWith(".tokens") }?.sortedByDescending { it.lastModified() } ?: emptyList()
        for (f in files) picks.add(TokenPick("[internal] ${f.name} (${fmtBytes(f.length())} · ~${f.length() / 4} tokens)", f.name, f.length(), f, null))
        val t = Storage.target(act)
        val tag = if (t.removable) "[microSD]" else "[SAF]"
        if (t.saf && t.ok) {
            for (d in Storage.safTokenDocs(act).sortedByDescending { it.lastModified() }) {
                val name = d.name ?: continue
                picks.add(TokenPick("$tag $name (${fmtBytes(d.length())} · ~${d.length() / 4} tokens)", name, d.length(), null, d.uri))
            }
        }
        tokenFiles = picks
        lastTokenScan = android.os.SystemClock.elapsedRealtime()
        val names = if (picks.isEmpty()) listOf("(no tokenized files yet)") else picks.map { it.label }
        tokenSpinner.adapter = android.widget.ArrayAdapter(act, android.R.layout.simple_spinner_item, names).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }
        val idx = restoreIndex(picks, { it.name }, prevKey, prevPos)
        tokenSpinner.select(idx)
        selectedTokenName = picks.getOrNull(idx)?.name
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
                act.runOnUiThread { if (!::tokenSpinner.isInitialized) return@runOnUiThread; act.toast("Imported ${dst.name}"); refreshTokens() }
            } catch (t: Throwable) { act.runOnUiThread { act.toast("Import failed: ${t.message}") } }
        }
    }

    private fun tokenizeRaw() {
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
            val srcName = srcFile?.name ?: srcDoc?.name ?: "raw"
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
            thread {
                try {
                    val outName = srcName.take(28).replace(Regex("[^A-Za-z0-9_.-]"), "_") + "_" + System.currentTimeMillis() % 100000 + ".tokens"
                    val safTarget = Storage.target(act)
                    val progress = { r: Long, tk: Long -> act.runOnUiThread { stateText.text = "Tokenizing $srcName: ${fmtBytes(r)} → $tk tokens" } }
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
                            res = ins.use { i -> Tokenizer.tokenizeStreamTo(i, { act.contentResolver.openOutputStream(outDoc.uri) }, Tokenizer.handle, codeDomain, progress) }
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
                            res = Tokenizer.encodeFileParallel(act, srcFile, of, codeDomain) { b, tk ->
                                act.runOnUiThread { stateText.text = "Tokenizing $srcName: ${fmtBytes(b)} → $tk tokens" }
                            }
                        } else {
                            val ins = act.contentResolver.openInputStream(srcDoc!!.uri)
                                ?: throw RuntimeException("cannot open $srcName")
                            res = ins.use { i -> Tokenizer.tokenizeStream(i, of, Tokenizer.handle, codeDomain, progress) }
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
                        val via = if (res.has("threads")) String.format(" · parallel, %d threads, %.0f ms", res.optInt("threads"), res.optDouble("ms", 0.0)) else ""
                        tokenizeNote = " · tokenized ${res.optLong("tokens")} tokens$via"
                        act.toast("Tokenized: ${res.optLong("tokens")} tokens → $outName$via" + (if (outDoc != null) " on " + safTarget.label else ""))
                        refreshTokens(outName)
                        stateText.text = "State: idle$tokenizeNote"
                    }
                } catch (t: Throwable) { act.runOnUiThread { act.toast("Tokenization failed: ${t.message}") } }
            }
        }.setNegativeButton("Cancel", null)
        dlg.show()
    }

    private fun buildConfigJson(): String {
        val optimizers = listOf("diode", "pbf", "sgdat")
        val chunkList = listOf(8, 16, 24, 32, 48, 64)
        val o = JSONObject()
        o.put("optimizer", optimizers[optSpinner.selectedItemPosition.coerceIn(0, 2)])
        o.put("recurrentEnabled", swRecurrent.isChecked)
        o.put("adaptiveDepth", swAdaptive.isChecked)
        o.put("fixedCycles", cyclesSpinner.selectedItemPosition + 1)
        o.put("maxCycles", 4)
        o.put("engramEnabled", swEngram.isChecked)
        o.put("engramNgramEnabled", swEngram.isChecked && swNgram.isChecked)
        o.put("engramAssocEnabled", swEngram.isChecked && swNgram.isChecked && swAssoc.isChecked)
        o.put("mtpEnabled", swMtp.isChecked)
        o.put("aclEnabled", swAcl.isChecked)
        o.put("binaryKvCache", swBinKv.isChecked)
        return o.toString()
    }

    private fun startTraining() {
        if (Engine.training) { act.toast("Training is already running"); return }
        if (tokenFiles.isEmpty() || tokenSpinner.selectedItemPosition >= tokenFiles.size) refreshTokens()
        if (tokenFiles.isEmpty() || tokenSpinner.selectedItemPosition >= tokenFiles.size) { act.toast("No tokenized file: tokenize a raw dataset first"); return }
        val tf = tokenFiles[tokenSpinner.selectedItemPosition]
        val maxChunks = maxChunksEdit.text.toString().toIntOrNull() ?: 4
        val chunk = listOf(8, 16, 24, 32, 48, 64)[chunkSpinner.selectedItemPosition.coerceIn(0, 5)]
        val ckptEvery = listOf(1, 2, 4, 8, 0)[ckptSpinner.selectedItemPosition.coerceIn(0, 4)]
        val cfgOk = Engine.setConfig(buildConfigJson())
        if (!cfgOk) { act.toast("Config rejected"); return }
        Engine.setConfig(buildConfigJson())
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
        val prompt = genPrompt.text.toString()
        val scope = genScope.selectedItemPosition // 0 auto, 1..5 explicit
        val domain = genDomain.selectedItemPosition
        val maxTok = (genMax.text.toString().toIntOrNull() ?: 8).coerceIn(1, 64)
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
                        "draft checks: ${c.optInt("draftChecks")} · accepted: ${c.optInt("acceptedDrafts")} · acceptance: ${String.format("%.1f%%", c.optDouble("acceptanceRate", 0.0) * 100)}\n" +
                        "stopped by boundary: ${c.optBoolean("stoppedByBoundary")} · ${String.format("%.0f ms", c.optDouble("ms", 0.0))}"
                }
            } catch (t: Throwable) { act.runOnUiThread { genOut.text = "Generation error: ${t.message}" } }
        }
    }

    private fun scopeName(s: Int) = listOf("word", "phrase", "sentence", "paragraph", "structural block").getOrElse(s) { "?" }
    private fun boundaryName(b: Int) = listOf("word", "phrase", "sentence", "paragraph", "function", "class", "code block").getOrElse(b) { "none" }

    override fun refresh() {
        if (!::stateText.isInitialized) return
        if (tokenFiles.isEmpty() && (lastTokenScan == 0L || android.os.SystemClock.elapsedRealtime() - lastTokenScan > 5000)) refreshTokens()
        val st = Engine.refreshStatus()
        val state = st.optString("state", "idle")
        stateText.text = "State: $state" + (if (st.optBoolean("paused")) " (paused)" else "") + (if (st.optString("error").isNotEmpty()) "\nerror: ${st.optString("error")}" else "") + (if (state == "idle") tokenizeNote else "")
        kvs["State"]?.set(state + (if (Engine.training) " · service active" else ""))
        kvs["Chunks"]?.set("${st.optLong("chunksDone")} / ${if (st.optLong("chunksTarget") > 0) st.optLong("chunksTarget") else "∞"} (total ${st.optLong("chunksTotal")})")
        kvs["Tokens (run)"]?.set("${st.optLong("tokensThisRun")} (model ${st.optLong("modelProcessedTokens")})")
        val tps = st.optDouble("tokensPerSec", 0.0)
        kvs["Tokens/s"]?.set(String.format("%.4f tok/s · %.1f ms/token", tps, if (tps > 0) 1000.0 / tps else 0.0))
        kvs["Elapsed"]?.set(String.format("%.2f s", st.optDouble("sessionMs", 0.0) / 1000.0))
        val cTarget = st.optLong("chunksTarget"); val cDone = st.optLong("chunksDone")
        val eta = if (cTarget > cDone && tps > 0 && cDone > 0) {
            val perChunk = st.optLong("tokensThisRun").toDouble() / cDone
            ((cTarget - cDone) * perChunk / tps).toLong()
        } else -1L
        kvs["ETA"]?.set(if (eta >= 0) String.format("%d:%02d", eta / 60, eta % 60) else "–")
        fun d(k: String) = st.optDouble(k, -1.0).let { if (it < 0) "–" else String.format("%.4f", it) }
        kvs["Loss (EMA)"]?.set(d("loss"))
        kvs["Loss next-token"]?.set(d("lossNext"))
        kvs["Loss MTP"]?.set(d("lossMtp"))
        kvs["Loss halt"]?.set(d("lossHalt"))
        kvs["Loss ponder"]?.set(d("lossPonder"))
        kvs["Loss scope"]?.set(d("lossScope"))
        kvs["Loss boundary"]?.set(d("lossBoundary"))
        kvs["Avg recurrent depth"]?.set(if (st.optLong("tokensThisRun") > 0) String.format("%.3f", st.optDouble("avgCycles", 0.0)) else "–")
        kvs["Flip rate"]?.set(String.format("%.3e · total flips %d", st.optDouble("flipRate", 0.0), st.optLong("flipsTotal")))
        kvs["Top-1 acc"]?.set(String.format("%.2f%%", st.optDouble("top1Acc", 0.0) * 100))
        kvs["MTP top-1 acc"]?.set(String.format("%.2f%%", st.optDouble("mtpTop1Acc", 0.0) * 100))
        kvs["Scope acc"]?.set(String.format("%.2f%%", st.optDouble("scopeAcc", 0.0) * 100))
        kvs["Boundary acc"]?.set(String.format("%.2f%%", st.optDouble("boundaryAcc", 0.0) * 100))
        kvs["Engram hit rate"]?.set(String.format("%.2f%%", st.optDouble("engramHitRate", 0.0) * 100))
        kvs["Engram confidence"]?.set(String.format("%.3f", st.optDouble("engramConfidence", 0.0)))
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
