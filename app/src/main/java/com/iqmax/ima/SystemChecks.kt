package com.iqmax.ima

import java.util.Locale

/**
 * Pure text and numbers of the Hardware-tab "System checks" card (v1.34.0): one [Check] per row
 * (title, short chip, detail line, percent 0..100) for the storage target (microSD or internal),
 * the last inspected dataset and its downloaded share of all files, the Hugging Face token for
 * gated datasets, the Vulkan and OpenCL GPU probes, CPU load and RAM use. HardwareScreen only
 * reads the values and draws the bars; this file has no Android code and is host-tested in
 * SystemChecksTest.
 */
object SystemChecks {
    enum class Level { OK, WARN, BAD, INFO }
    data class Check(val title: String, val chip: String, val detail: String, val percent: Int, val level: Level)

    /** Percent of [done] in [total], clamped to 0..100 (0 when the total is unknown). */
    fun percentOf(done: Long, total: Long): Int =
        if (total <= 0L || done <= 0L) 0 else (done.toDouble() * 100.0 / total).toInt().coerceIn(0, 100)

    /** ProgressBar value for a [Check] percent (the bars use max 1000). */
    fun bar(percent: Int): Int = percent.coerceIn(0, 100) * 10

    /** A saved token with its middle hidden: `hf_abcd…1234`; `…` for a token of 10 characters or fewer. */
    fun maskToken(token: String): String =
        if (token.length <= 10) "…" else token.take(7) + "…" + token.takeLast(4)

    /** Storage target: is the microSD card the storage target, and how much space is free. */
    fun storage(label: String, saf: Boolean, removable: Boolean, ok: Boolean, freeKnown: Boolean,
                freeBytes: Long, totalBytes: Long, dsFiles: Int, dsBytes: Long): Check {
        val stored = "stored datasets: $dsFiles file(s) · ${fmtBytes(dsBytes)}"
        val freePct = percentOf(freeBytes, totalBytes)
        val free = if (freeKnown) "free ${fmtBytes(freeBytes)} of ${fmtBytes(totalBytes)} ($freePct% free) · $stored"
                   else "free space unknown · $stored"
        return when {
            saf && !ok -> Check("Storage target", "PERMISSION",
                "$label · Storage folder permission is missing: Settings → Choose storage folder. · $stored", 0, Level.BAD)
            saf && removable -> Check("Storage target", "MICROSD", "microSD card: $label · $free", freePct, Level.OK)
            saf -> Check("Storage target", "NOT MICROSD", "SAF folder on non-removable storage: $label · $free", freePct, Level.WARN)
            else -> Check("Storage target", "INTERNAL", "internal app storage (no microSD folder chosen) · $free", freePct, Level.WARN)
        }
    }

    /** Gated flag of Hugging Face metadata as a short note. */
    fun gatedNote(gated: String): String = when {
        gated.isEmpty() || gated == "false" || gated == "False" -> "not gated"
        gated == "auto" -> "gated: auto (a token may be needed)"
        else -> "GATED ($gated): needs a Hugging Face token with access"
    }

    /** Last inspected dataset: verified bytes of all files (the "percentage of all dataset"). */
    fun dataset(id: String, verifiedFiles: Int, verifiedBytes: Long, totalFiles: Int, totalBytes: Long, gated: String): Check {
        if (id.isEmpty()) return Check("Dataset", "NONE",
            "No dataset inspected yet. Open the Datasets tab and inspect a dataset; its downloaded share of all files shows here.", 0, Level.INFO)
        val pct = percentOf(verifiedBytes, totalBytes)
        val chip = if (totalBytes > 0L && verifiedBytes >= totalBytes) "COMPLETE" else "$pct%"
        val files = if (totalFiles > 0) "$verifiedFiles of $totalFiles files" else "$verifiedFiles file(s)"
        return Check("Dataset: $id", chip,
            "$files on disk · ${fmtBytes(verifiedBytes)} of ${fmtBytes(totalBytes)} verified ($pct%) · ${gatedNote(gated)}",
            pct, if (verifiedBytes > 0L) Level.OK else Level.INFO)
    }

    /** Hugging Face token row; the detail tells where to put the token. */
    fun token(token: String): Check =
        if (token.isEmpty()) Check("Hugging Face token", "NOT SET",
            "No token saved. Put a read token in Settings → Hugging Face access (field hf_…), tap Save token, then tap Test token here. Gated datasets (for example lmsys) need it.", 0, Level.WARN)
        else Check("Hugging Face token", "SET",
            "Saved token ${maskToken(token)} (app-private preferences, sent only to huggingface.co). Tap Test token to check it.", 100, Level.OK)

    /**
     * [c] with a [HfAuth] test result appended on its own detail line. A failed check turns the
     * row to WARN with a matching chip and an empty bar (a green SET chip with a rejected token
     * would be misleading); a valid token keeps the SET row.
     */
    fun withResult(c: Check, result: String): Check {
        val d = c.detail + "\n" + result
        return when {
            result.startsWith("Token valid") -> c.copy(detail = d)
            result.startsWith("Token rejected") -> c.copy(detail = d, chip = "REJECTED", percent = 0, level = Level.WARN)
            result.startsWith("Token has no access") -> c.copy(detail = d, chip = "NO ACCESS", percent = 0, level = Level.WARN)
            result.startsWith("Token not checked") -> c.copy(detail = d, chip = "NOT CHECKED", percent = 0, level = Level.WARN)
            else -> c.copy(detail = d)
        }
    }

    /** A GPU check row for an API the hardware probe did not describe. */
    fun gpuNoData(title: String): Check = Check(title, "NO DATA", "The hardware probe returned no data for this API.", 0, Level.WARN)

    /** Vulkan state from the hardware probe: loader, devices, compute backend (probe only in v1). */
    fun vulkan(loader: Boolean, devices: Int, deviceName: String, computeBackend: Boolean): Check {
        val name = deviceName
        return when {
            !loader -> Check("Vulkan GPU", "NO LOADER", "Vulkan loader: no — this device has no Vulkan loader library.", 0, Level.WARN)
            devices <= 0 -> Check("Vulkan GPU", "NO DEVICE", "Vulkan loader: yes · no Vulkan device found.", 33, Level.WARN)
            computeBackend -> Check("Vulkan GPU", "READY", "Vulkan loader: yes · devices: $devices · $name · compute backend: yes.", 100, Level.OK)
            else -> Check("Vulkan GPU", "PROBE ONLY",
                "Vulkan loader: yes · devices: $devices · $name · compute backend: no (probe only in v1; training and inference run on the CPU backend).", 66, Level.INFO)
        }
    }

    /** OpenCL state from the hardware probe: loader, device, kernel build and kernel result. */
    fun opencl(loader: Boolean, device: Boolean, deviceName: String, kernelBuild: Boolean, kernelCorrect: Boolean, matvecMs: Double): Check {
        val name = deviceName
        return when {
            !loader -> Check("OpenCL GPU", "NO LOADER", "OpenCL loader: no — this device has no OpenCL loader library.", 0, Level.WARN)
            !device -> Check("OpenCL GPU", "NO DEVICE", "OpenCL loader: yes · no OpenCL device found.", 25, Level.WARN)
            !kernelBuild -> Check("OpenCL GPU", "NOT BUILT", "OpenCL device: $name · kernel build failed.", 50, Level.WARN)
            !kernelCorrect -> Check("OpenCL GPU", "WRONG RESULT", "OpenCL device: $name · kernel built: yes · result mismatch.", 75, Level.WARN)
            else -> Check("OpenCL GPU", "KERNEL OK",
                "OpenCL device: $name · kernel built: yes · correct: yes" + (if (matvecMs > 0) " · matvec " + String.format(Locale.US, "%.2f", matvecMs) + " ms" else "") + ".",
                100, Level.OK)
        }
    }

    /** CPU use of the app process in percent of one core (from [CpuSampler]; a negative value means no sample yet). */
    fun cpu(pct: Int, maxTempC: Double): Check {
        if (pct < 0) return Check("CPU load", "SAMPLING", "No CPU sample yet; the value shows after the next refresh (about 1.5 s).", 0, Level.INFO)
        val p = pct.coerceIn(0, 100)
        val temp = if (maxTempC > 0.0) " · max SoC temperature " + String.format(Locale.US, "%.1f", maxTempC) + " °C" else ""
        return Check("CPU load", "$p%", "App CPU: $p% of one core since the last refresh (Android 8+ blocks whole-device CPU load for apps)$temp.", p, if (p >= 90) Level.WARN else Level.INFO)
    }

    /** RAM use from telemetry: used = total - available. */
    fun ram(totalKB: Long, availKB: Long): Check {
        if (totalKB <= 0L) return Check("RAM", "N/A", "RAM use is not reported by this device's telemetry.", 0, Level.INFO)
        val avail = availKB.coerceIn(0L, totalKB)
        val usedKB = totalKB - avail
        val pct = percentOf(usedKB, totalKB)
        return Check("RAM", "$pct%", "used ${fmtBytes(usedKB * 1024)} of ${fmtBytes(totalKB * 1024)} · available ${fmtBytes(avail * 1024)}", pct, if (pct >= 85) Level.WARN else Level.INFO)
    }
}
