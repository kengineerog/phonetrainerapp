package com.iqmax.ima

import android.net.Uri
import android.view.View
import android.widget.TextView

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
