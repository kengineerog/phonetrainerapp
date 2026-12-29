package com.iqmax.ima

import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import kotlin.concurrent.thread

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
    private lateinit var autoCustomRow: LinearLayout
    private lateinit var autoCustomEdit: EditText
    private lateinit var autoCustomInfo: TextView
    /** Last valid Custom budget chunk count (1..4,096); saved in the app settings at once. */
    private var customChunksValid = PrototypeFormat.CUSTOM_CHUNKS_DEFAULT
    private lateinit var autoStartSpinner: Spinner
    private lateinit var autoCkptSpinner: Spinner
    private lateinit var autoStartHint: TextView
    private lateinit var autoMoreBtn: android.widget.Button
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
    private lateinit var manualLenSpinner: Spinner
    private lateinit var manualBoundarySw: androidx.appcompat.widget.SwitchCompat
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
            "Press Start: get data, build the vocabulary, tokenize, train, save a checkpoint, make 3 sample completions (best first) plus one longer sample with the ACL boundary stop off (up to 64 tokens), " +
                "score the model on unseen tokens that follow the trained part and run automatic checks. " +
                "Each run also scores 128 tokens at the end of the planned budget once on the starting weights and once after training (the probe line), so the card and the report show the run's own learning gain on that window. " +
                "It uses an existing token stream or raw file first; if none exist it downloads Trelis/tiny-shakespeare/input.txt (1.1 MB, public) from Hugging Face. " +
                "Train more continues from the newest valid checkpoint with the same budget, so each run trains the next tokens and the vs-previous line shows the change. " +
                "Samples are masked to the built vocabulary, so the text decodes. You can also type a prompt and press Check now for a manual check; the length and boundary choice are saved. " +
                "Standard, Long and a custom budget of 128 chunks or more use learning rate ×0.5 (the best next-token loss at 2,048 tokens in experiment 13); Quick and smaller custom budgets keep ×1.0. " +
                "Choose Custom to set another budget: 1–4,096 chunks (16–65,536 tokens); a large custom run can take hours on the phone. " +
                "This makes a small working prototype (512–8,192 tokens with the presets), not the 256B-token pretraining run.")
        // Label and rate come from the one budget table (v1.28.0; used directly since v1.28.1):
        // AutoPrototype.BUDGETS was removed. The rate note text comes from PrototypeFormat.rateNote.
        // Since v1.47.0 the spinner has a fourth entry, Custom: its chunk count comes from a number
        // field (1..4,096), saved while typing, and its label and rate note follow autoLearnScale.
        val customIdx = PrototypeFormat.AUTO_BUDGETS.size
        val budgetItems = PrototypeFormat.AUTO_BUDGETS.map { b ->
            PrototypeFormat.autoBudgetLabel(b, AutoPrototype.CHUNK_TOKENS) + PrototypeFormat.rateNote(b.rate)
        } + "Custom budget (set chunks below)"
        autoSpinner = act.darkSpinner(budgetItems)
        customChunksValid = PrototypePrefs.customChunks(act)
        autoSpinner.setSelection(PrototypePrefs.budget(act).coerceIn(0, customIdx), false)
        autoCustomRow = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }
        autoCustomRow.addView(act.label("Custom budget: chunks (1..4,096; 16 tokens per chunk)", 11f, Palette.dim))
        autoCustomEdit = act.edit(customChunksValid.toString(), "1..4096 chunks", numeric = true)
        autoCustomRow.addView(autoCustomEdit)
        autoCustomInfo = act.label(PrototypeFormat.autoCustomLabel(customChunksValid, AutoPrototype.CHUNK_TOKENS), 11f, Palette.text, mono = true)
        autoCustomRow.addView(autoCustomInfo)
        autoCustomEdit.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) {
                // Any typed text gives a clamped count (Long-safe) or, when empty or not a number,
                // the last valid count (customChunksFromTyped); the field text itself is
                // normalized when editing ends (normalizeCustomEdit, v1.49.0).
                val t = s?.toString() ?: return
                applyCustomChunks(PrototypeFormat.customChunksFromTyped(t, customChunksValid))
            }
        })
        // When editing ends (focus moves to another field or control, or the edit is confirmed),
        // the field shows the valid chunk count again: empty, non-numeric or out-of-range typed
        // text does not stay visible (v1.49.0).
        autoCustomEdit.setOnFocusChangeListener { _, hasFocus -> if (!hasFocus) normalizeCustomEdit() }
        autoCustomEdit.setOnEditorActionListener { _, _, _ -> normalizeCustomEdit(); false }
        autoCustomRow.visibility = if (PrototypePrefs.budget(act) == customIdx) View.VISIBLE else View.GONE
        autoSpinner.onSelect { pos ->
            val i = pos.coerceIn(0, PrototypeFormat.AUTO_BUDGETS.size)
            if (i != PrototypePrefs.budget(act)) PrototypePrefs.setBudget(act, i)
            autoCustomRow.visibility = if (i == customIdx) View.VISIBLE else View.GONE
        }
        auto.addV(autoSpinner)
        auto.addV(autoCustomRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(4f) })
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
        autoMoreBtn = act.button(PrototypeFormat.trainMoreLabel(currentBudgetChunks())) { startMore() }
        autoMoreBtn.visibility = View.GONE
        auto.addRow(autoMoreBtn)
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
        autoChart = LineChartView(act).apply { title = ChartText.LOSS_NEXT_TITLE; lineColor = Palette.accent }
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
        manual.addView(act.label("Type a prompt, pick a length and whether the ACL boundary may stop the completion, then press Check now: the app runs one masked completion with the current model and shows the ids, the mask and the result. The length and the boundary switch are saved. The automatic run already makes 3 samples by itself, plus a longer sample with the boundary stop off.", 10.5f, Palette.dim))
        manualPrompt = act.edit("The ", "prompt for the manual check")
        manual.addV(manualPrompt, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(4f) })
        manualLenSpinner = act.darkSpinner(PrototypePrefs.MANUAL_LENGTHS.map { "Length: $it tokens" })
        manualLenSpinner.setSelection(PrototypePrefs.manualLenIndex(act), false)
        manualLenSpinner.onSelect { pos ->
            val i = pos.coerceIn(0, PrototypePrefs.MANUAL_LENGTHS.size - 1)
            if (i != PrototypePrefs.manualLenIndex(act)) PrototypePrefs.setManualLenIndex(act, i)
        }
        manual.addV(manualLenSpinner, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = act.dp(4f) })
        manualBoundarySw = androidx.appcompat.widget.SwitchCompat(act).apply {
            text = "Stop at ACL boundary"
            textSize = 12f
            setTextColor(Palette.text)
            isChecked = PrototypePrefs.manualStopBoundary(act)
        }
        manualBoundarySw.setOnCheckedChangeListener { _, checked ->
            if (checked != PrototypePrefs.manualStopBoundary(act)) PrototypePrefs.setManualStopBoundary(act, checked)
        }
        manual.addV(manualBoundarySw)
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
                val name = "manual_" + fmtStamp("MMdd_HHmmss", System.currentTimeMillis())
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
        runCatching { showManual(PrototypeStore.loadManualCheck(act)) }
        return act.screenScroll(c)
    }

    override fun refresh() {
        if (!specLoaded) {
            runCatching {
                val s = JSONObject(Native.specJson())
                kParams.set("${s.optLong("totalParams")}")
                kPayload.set("${s.optLong("payloadBytes")} bytes" + if (s.optBoolean("valid")) "  ✓ exact" else "  ✗ invalid")
                kEngram.set("${s.optLong("engramParams")} (exact 64M)")
                kComponents.text = PrototypeReport.specSummary(s)
                specLoaded = true
            }
        }
        val st = Engine.refreshStatus()
        val cfg = st.optJSONObject("config") ?: JSONObject()
        kState.set(st.optString("state", "idle") + (if (st.optBoolean("paused")) " (paused)" else "") + (if (st.optString("error").isNotEmpty()) " · ${st.optString("error")}" else ""))
        val cTarget = st.optLong("chunksTarget")
        kChunks.set("${st.optLong("chunksDone")} / ${if (cTarget > 0) cTarget else "∞"} · session ${fmtUs("%.1f s", st.optDouble("sessionMs", 0.0) / 1000.0)}")
        kTokens.set("${st.optLong("tokensThisRun")} (run) · ${st.optLong("tokensTotal")} (all runs) · model ${st.optLong("modelProcessedTokens")}")
        val loss = st.optDouble("loss", -1.0)
        val lnext = st.optDouble("lossNext", -1.0)
        kLoss.set(if (loss < 0) "–" else fmtUs("%.4f  (next-token %.4f)", loss, lnext))
        kLossParts.set("MTP ${f3(st.optDouble("lossMtp", -1.0))} · halt ${f3(st.optDouble("lossHalt", -1.0))} · ponder ${f3(st.optDouble("lossPonder", -1.0))}\n" +
            "scope ${f3(st.optDouble("lossScope", -1.0))} · boundary ${f3(st.optDouble("lossBoundary", -1.0))} · engram hit ${fmtUs("%.1f%%", st.optDouble("engramHitRate", 0.0) * 100)}")
        kAcc.set(fmtUs("top-1 %.2f%% · MTP top-1 %.2f%%\nscope %.1f%% · boundary %.1f%% · conf %.2f", st.optDouble("top1Acc", 0.0) * 100, st.optDouble("mtpTop1Acc", 0.0) * 100, st.optDouble("scopeAcc", 0.0) * 100, st.optDouble("boundaryAcc", 0.0) * 100, st.optDouble("engramConfidence", 0.0)))
        val tps = st.optDouble("tokensPerSec", 0.0)
        kSpeed.set(fmtUs("%.3f tok/s · %.0f ms/token", tps, if (tps > 0) 1000.0 / tps else 0.0))
        kCycles.set(if (st.optLong("tokensThisRun") > 0) fmtUs("%.2f cycles", st.optDouble("avgCycles", 0.0)) else "–")
        kFlips.set(fmtUs("%.2e", st.optDouble("flipRate", 0.0)))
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

    private fun f3(v: Double) = if (v < 0) "–" else fmtUs("%.3f", v)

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
        val cs = PrototypeCard.cardState(act, live)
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
        // Run-history block: the heading, the newest rows and the CSV buttons. Since v1.49.43 the
        // holder is shown even without a stored run, holding only `Import history (CSV)…`, so an
        // exported history can be restored on a device with no runs yet.
        val hh = PrototypeHistoryText.historyHeading(cs.history.size, cs.historyTotal)
        val hSig = (if (cs.history.isEmpty()) "empty" else "rows") + "|" + PrototypeHistoryText.historyViewKey(hh, cs.history)
        if (hSig != historySig) {
            historySig = hSig
            autoHistoryHolder.visibility = View.VISIBLE
            autoHistoryHolder.removeAllViews()
            if (cs.history.isNotEmpty()) {
                autoHistoryHolder.addView(act.label(hh, 10f, Palette.accent, bold = true).apply {
                    letterSpacing = 0.08f; setPadding(0, act.dp(6f), 0, act.dp(2f))
                })
                for (hline in cs.history) {
                    autoHistoryHolder.addView(act.label(hline, 10f, Palette.text, mono = true).apply { setPadding(0, act.dp(2f), 0, 0) })
                }
                // v1.49.41: CSV export of every stored run (not only the shown rows); v1.49.42 the
                // CSV dialog with Copy / Save file… / Close. v1.49.43 adds the CSV import beside it.
                autoHistoryHolder.addRow(act.button("Export history (CSV)") { showHistoryCsv() }, importHistoryButton())
            } else {
                // v1.49.44: the empty block names itself and says what the button does; the audit of
                // v1.49.43 found the lone import button had no context.
                autoHistoryHolder.addView(act.label("RUN HISTORY — no runs stored yet", 10f, Palette.accent, bold = true).apply {
                    letterSpacing = 0.08f; setPadding(0, act.dp(6f), 0, act.dp(2f))
                })
                autoHistoryHolder.addView(act.label("Import a run-history CSV file to start with an earlier history.", 11f, Palette.dim))
                autoHistoryHolder.addRow(importHistoryButton())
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
                val processed = if (load.summary.has("processedTokens")) load.summary.optLong("processedTokens") else null
                PrototypeFormat.continueHint(load.name, processed, chosen != null, load.stream != null)
            }
            if (::autoMoreBtn.isInitialized) autoMoreBtn.visibility =
                if (valid.isEmpty() || cs.state == "running") View.GONE else View.VISIBLE
        }
        // The button label follows the budget without a checkpoint scan: a text compare per tick
        // (the chunk count is not part of the scan key; v1.49.1).
        if (::autoMoreBtn.isInitialized) {
            val moreLabel = PrototypeFormat.trainMoreLabel(currentBudgetChunks())
            if (autoMoreBtn.text.toString() != moreLabel) autoMoreBtn.text = moreLabel
        }
        val lrow = cs.longSample
        val sSig = cs.samples.joinToString("|") { "${it.best}:${it.prompt}:${it.text}:${it.meta}" } +
            (if (lrow != null) "|LONG:${lrow.prompt}:${lrow.text}:${lrow.meta}" else "")
        if (cs.samples.isEmpty() && lrow == null) {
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
                if (lrow != null) {
                    val head = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, act.dp(10f), 0, 0) }
                    head.addView(act.chip("LONGER", Palette.blue, Palette.blueDim))
                    head.addView(act.label(" prompt: \"" + lrow.prompt.replace("\n", "\\n") + "\" · ACL boundary stop off", 11f, Palette.dim, mono = true),
                        LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                    autoSamplesHolder.addView(head)
                    val lv = act.label(if (lrow.text.isEmpty()) "(no printable text)" else lrow.text, 14f, Palette.text, mono = true)
                    if (lrow.text.isEmpty()) lv.setTextColor(Palette.dim)
                    lv.setPadding(0, act.dp(2f), 0, 0)
                    autoSamplesHolder.addView(lv)
                    autoSamplesHolder.addView(act.label(lrow.meta, 10.5f, Palette.dim))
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
            "stopped by boundary: ${jo.optBoolean("stoppedByBoundary")} · ${fmtUs("%.0f", jo.optDouble("ms", 0.0))} ms" +
            " · draft checks: ${jo.optInt("draftChecks")} · accepted: ${jo.optInt("acceptedDrafts")}" +
            (if (jo.has("stopAtBoundary")) "\nboundary stop: " + (if (jo.optBoolean("stopAtBoundary", true)) "on" else "off") +
                " · " + PrototypeCard.boundaryHit(jo.optInt("firstBoundaryStep", -1)) else "")
    }

    private fun runManualCheck() {
        val prompt = manualPrompt.text.toString()
        val lengths = PrototypePrefs.MANUAL_LENGTHS
        val lenIdx = manualLenSpinner.selectedItemPosition.coerceIn(0, lengths.size - 1)
        val len = lengths[lenIdx]
        val boundary = manualBoundarySw.isChecked
        // Save again here: a spinner callback can arrive after the last selection change.
        PrototypePrefs.setManualLenIndex(act, lenIdx)
        PrototypePrefs.setManualStopBoundary(act, boundary)
        manualBtn.isEnabled = false
        manualOut.text = "Checking with the current model…"
        thread {
            val jo = try {
                AutoPrototype.manualCheck(act, prompt, len, boundary)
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
    private fun showReport() = act.textReportDialog("Automatic prototype report", PrototypeReport.report(act), "IMA Trainer report")

    /** Run-history CSV dialog (v1.49.41): selectable text with Copy, Save file… and Close (v1.49.42). */
    private fun showHistoryCsv() {
        val csv = PrototypeReport.historyCsv(act)
        if (csv.isEmpty()) { act.toast("Could not build the run history CSV"); return }
        act.historyCsvDialog(csv) { saveHistoryCsv() }
    }

    /** Asks the system document picker for a `.csv` file (`text/csv`); [onPick] writes the CSV. */
    private fun saveHistoryCsv() {
        val name = "ima_run_history_" + fmtStamp("MMdd_HHmmss", System.currentTimeMillis()) + ".csv"
        act.createDoc(name, this, PickAction.EXPORT_HISTORY_CSV, name, mime = "text/csv")
    }

    /** The `Import history (CSV)…` button of the run-history block: opens the system picker. */
    private fun importHistoryButton(): android.widget.Button =
        act.button("Import history (CSV)…") { act.pickOpenFile(this, PickAction.IMPORT_HISTORY_CSV) }

    /**
     * Picker results of the run-history block: the CSV save (v1.49.42) and the CSV import
     * (v1.49.43). A cancelled picker only toasts and changes nothing.
     */
    override fun onPick(action: String, uri: Uri?, arg: String) {
        when (action) {
            PickAction.EXPORT_HISTORY_CSV -> saveHistoryCsvFile(uri, arg)
            PickAction.IMPORT_HISTORY_CSV -> if (uri == null) act.toast(PrototypeHistoryImport.cancelToast()) else importHistory(uri)
        }
    }

    /**
     * Picker result of the CSV save (v1.49.42): writes the current run-history CSV text to the
     * chosen document as UTF-8 and reports the result ([arg] = the file name shown in the picker).
     */
    private fun saveHistoryCsvFile(uri: Uri?, arg: String) {
        val name = arg.ifEmpty { "history CSV" }
        if (uri == null) { act.toast("CSV not saved"); return }
        val csv = PrototypeReport.historyCsv(act)
        if (csv.isEmpty()) { act.toast("Could not build the run history CSV"); return }
        val bytes = csv.toByteArray(Charsets.UTF_8)
        val ok = runCatching {
            act.applicationContext.contentResolver.openOutputStream(uri)?.use { it.write(bytes) } ?: error("no output stream")
        }.isSuccess
        act.toast(if (ok) "Saved $name (" + fmtBytes(bytes.size.toLong()) + ")" else "CSV not saved")
    }

    /**
     * CSV import (v1.49.43): reads the picked file (at most `PrototypeHistoryImport.MAX_BYTES`),
     * decodes UTF-8 strictly and validates it with the core ([PrototypeHistoryText.importCsv]).
     * Since v1.49.44 the read, the decode and the core call run on a worker thread, so a slow
     * document provider does not block the UI; the dialog and the write run on the UI thread.
     * Every text of the import is in [PrototypeHistoryImport] (since v1.49.45).
     * A running run would append to the history when it finishes, so an import waits until it
     * ends (checked before the read, before the dialog and on `Replace` / `Import` / `Merge`).
     */
    private fun importHistory(uri: Uri) {
        PrototypeHistoryImport.busyMessage(AutoPrototype.running, Engine.training)?.let { act.toast(it); return }
        thread {
            val bytes = runCatching {
                act.applicationContext.contentResolver.openInputStream(uri)?.use { PrototypeHistoryImport.read(it) }
            }.getOrNull()
            val text = bytes?.let { PrototypeHistoryImport.decode(it) }
            val imp = text?.let { PrototypeHistoryText.importCsv(it) }
            act.runOnUiThread {
                if (!::autoHistoryHolder.isInitialized) return@runOnUiThread
                if (bytes == null) { act.toast(PrototypeHistoryImport.readErrorToast()); return@runOnUiThread }
                if (text == null) { act.toast(PrototypeHistoryImport.notUtf8Toast()); return@runOnUiThread }
                val arr = imp?.history
                if (arr == null) { act.toast(PrototypeHistoryImport.coreErrorToast(imp?.error)); return@runOnUiThread }
                showImportConfirm(arr)
            }
        }
    }

    /**
     * Confirmation dialog of the CSV import (v1.49.43; its own function since v1.49.44): names
     * the stored runs and the runs in the file ([PrototypeHistoryImport.confirmMessage]), asks
     * before the stored history is replaced and writes the imported array through
     * [PrototypeStore.replaceHistory]. Since v1.50.0, when runs are stored, it also offers
     * `Merge` ([PrototypeHistoryImport.mergeButton]): the stored runs stay and the new imported
     * runs are added ([mergeImported]). Since v1.51.0 the message ends with a preview of the
     * merge ([PrototypeHistoryImport.mergePreview]): the merge is computed from the stored and
     * imported arrays before the dialog opens, and its added, skipped and stored counts are
     * shown; `Merge` repeats the merge on the tap. When that preview merge call fails, the
     * dialog opens without the preview line and `Merge` toasts the merge failure. The busy
     * state is checked again here and on both buttons as a guard; a run cannot start through
     * the UI while the modal dialog is open.
     */
    private fun showImportConfirm(arr: JSONArray) {
        PrototypeHistoryImport.busyMessage(AutoPrototype.running, Engine.training)?.let { act.toast(it); return }
        val storedArr = runCatching { PrototypeStore.loadHistory(act) }.getOrNull() ?: JSONArray()
        val stored = storedArr.length()
        val n = arr.length()
        var message = PrototypeHistoryImport.confirmMessage(stored, n)
        if (stored > 0) {
            val m = PrototypeHistoryText.merge(storedArr, arr)
            val merged = m.history
            if (merged != null) message += "\n\n" + PrototypeHistoryImport.mergePreview(m.added, n, merged.length())
        }
        val b = android.app.AlertDialog.Builder(act)
            .setTitle("Import run history")
            .setMessage(message)
            .setPositiveButton(PrototypeHistoryImport.confirmButton(stored)) { _, _ -> replaceImported(arr, n) }
            .setNegativeButton("Cancel", null)
        if (stored > 0) b.setNeutralButton(PrototypeHistoryImport.mergeButton()) { _, _ -> mergeImported(arr) }
        b.show()
    }

    /** True (after a toast) when a run started while the import dialog was open. */
    private fun importBusy(): Boolean {
        val busy = PrototypeHistoryImport.busyMessage(AutoPrototype.running, Engine.training)
        if (busy != null) act.toast(busy)
        return busy != null
    }

    /** `Replace` / `Import` of the dialog: writes the imported array over the stored history. */
    private fun replaceImported(arr: JSONArray, n: Int) {
        if (importBusy()) return
        val ok = PrototypeStore.replaceHistory(act, arr)
        act.toast(if (ok) PrototypeHistoryImport.importedToast(n) else PrototypeHistoryImport.saveFailedToast())
        refreshAuto()
    }

    /**
     * `Merge` of the dialog (v1.50.0): reads the stored history again (a guard: the modal dialog
     * blocks starting a run, but the write should use the latest stored array), merges the
     * imported runs into it in the core ([PrototypeHistoryText.merge]) and writes the merged
     * array. The toast names the added and stored runs, or that no run was added; a failed
     * merge call toasts [PrototypeHistoryImport.mergeFailedToast] (v1.50.1).
     */
    private fun mergeImported(arr: JSONArray) {
        if (importBusy()) return
        val stored = runCatching { PrototypeStore.loadHistory(act) }.getOrNull() ?: JSONArray()
        val m = PrototypeHistoryText.merge(stored, arr)
        val merged = m.history
        if (merged == null) { act.toast(PrototypeHistoryImport.mergeFailedToast()); return }
        val ok = PrototypeStore.replaceHistory(act, merged)
        act.toast(if (ok) PrototypeHistoryImport.mergedToast(m.added, merged.length()) else PrototypeHistoryImport.saveFailedToast())
        refreshAuto()
    }

    private fun startAuto() {
        if (AutoPrototype.running) { act.toast("Automatic run already active"); return }
        if (Engine.training) { act.toast("A training run is already active. Stop it first."); return }
        val chunks = budgetChunks()
        val cont = autoStartSpinner.selectedItemPosition == 1
        AutoPrototype.start(act, chunks, cont, if (cont) selectedCkpt else null)
        refreshAuto()
    }

    /** One-tap continuation: continue from the newest valid checkpoint with the budget in the spinner. */
    private fun startMore() {
        if (AutoPrototype.running) { act.toast("Automatic run already active"); return }
        if (Engine.training) { act.toast("A training run is already active. Stop it first."); return }
        val valid = AutoPrototype.validCheckpoints(act)
        if (valid.isEmpty()) { act.toast("No valid checkpoint yet. Press Start with fresh weights first."); return }
        // Continue from "latest valid" (the newest valid checkpoint), not an older chosen one.
        selectedCkpt = null
        PrototypePrefs.setContinueCheckpoint(act, null)
        loadingChoices = true
        try {
            autoCkptSpinner.setSelection(0, false)
        } finally {
            loadingChoices = false
        }
        autoCkptSpinner.isEnabled = true
        autoCkptSpinner.alpha = 1f
        autoStartSpinner.setSelection(1, false)
        PrototypePrefs.setContinueFromCheckpoint(act, true)
        startHintKey = ""
        // Start directly as a Continue run from "latest valid", independent of spinner callback timing.
        val chunks = budgetChunks()
        AutoPrototype.start(act, chunks, true, null)
        refreshAuto()
    }

    /**
     * Chunk budget of the Automatic spinner: a preset's chunk count, or the Custom field value
     * clamped to 1..4,096 (the field text is normalized first when Custom is selected).
     */
    private fun budgetChunks(): Int {
        val i = autoSpinner.selectedItemPosition.coerceIn(0, PrototypeFormat.AUTO_BUDGETS.size)
        if (i == PrototypeFormat.AUTO_BUDGETS.size) normalizeCustomEdit()
        return currentBudgetChunks()
    }

    /** Chunk budget of the current spinner selection without touching the fields (v1.49.0). */
    private fun currentBudgetChunks(): Int {
        val i = autoSpinner.selectedItemPosition.coerceIn(0, PrototypeFormat.AUTO_BUDGETS.size)
        return if (i < PrototypeFormat.AUTO_BUDGETS.size) PrototypeFormat.AUTO_BUDGETS[i].chunks
        else PrototypeFormat.clampCustomChunks(customChunksValid)
    }

    /**
     * Ends an edit of the Custom budget field (v1.49.0): the valid chunk count is written back
     * into the field, so empty, non-numeric or out-of-range typed text is replaced by the clamped
     * count that the info line and the runs already use.
     */
    private fun normalizeCustomEdit() {
        val typed = autoCustomEdit.text.toString()
        val c = applyCustomChunks(PrototypeFormat.customChunksFromTyped(typed, customChunksValid))
        if (typed != c.toString()) autoCustomEdit.setText(c.toString())
    }

    /** Saves a clamped Custom chunk count and updates the info line; the one writer of customChunksValid (v1.49.1). */
    private fun applyCustomChunks(c: Int): Int {
        val v = PrototypeFormat.clampCustomChunks(c)
        if (v != customChunksValid) {
            customChunksValid = v
            PrototypePrefs.setCustomChunks(act, v)
            autoCustomInfo.text = PrototypeFormat.autoCustomLabel(v, AutoPrototype.CHUNK_TOKENS)
        }
        return v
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
