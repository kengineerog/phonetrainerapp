package com.iqmax.ima

/**
 * Hardware-tab "System checks" rows (v1.34.0; Rust core since v1.35.0): one [Check] per row
 * (title, short chip, detail line, percent 0..100) for the storage target (microSD or internal,
 * with the internal part of the stored files), the last inspected dataset and its downloaded
 * share of all files, the Hugging Face token for gated datasets, the Vulkan and OpenCL GPU
 * probes, app CPU and RAM use.
 *
 * The texts and numbers are computed by the Rust core (`appcore/`, libima_core.so) and reached
 * through [CoreNative]; this object is the thin Kotlin wrapper that HardwareScreen calls.
 * Host JVM tests (SystemChecksTest) load the host build of the same Rust library, so the same
 * assertions check the Rust code. The title constants are the labels HardwareScreen uses for
 * the GPU rows before the probe answers; the Rust core emits the same titles.
 */
object SystemChecks {
    enum class Level { OK, WARN, BAD, INFO }
    data class Check(val title: String, val chip: String, val detail: String, val percent: Int, val level: Level)

    /** Labels used by HardwareScreen before the hardware probe answers (the Rust core emits the same titles). */
    const val VULKAN_TITLE = "Vulkan GPU"
    const val OPENCL_TITLE = "OpenCL GPU"

    /** A row from the Rust core; percent and level are parsed fail-safe (bad values → 0, INFO). */
    private fun check(a: Array<String>): Check =
        Check(a[0], a[1], a[2], a[3].toIntOrNull() ?: 0, Level.values()[(a[4].toIntOrNull() ?: 3).coerceIn(0, Level.values().size - 1)])

    /** Percent of [done] in [total], clamped to 0..100 (0 when the total is unknown). */
    fun percentOf(done: Long, total: Long): Int = CoreNative.nativePercentOf(done, total)

    /** ProgressBar value for a [Check] percent (the bars use max 1000). */
    fun bar(percent: Int): Int = CoreNative.nativeBar(percent)

    /** A saved token with its middle hidden: `hf_abcd…1234`; `…` for a token of 10 characters or fewer. */
    fun maskToken(token: String): String = CoreNative.nativeMaskToken(token)

    /** True for a gated Hugging Face flag other than "false" (auto and manual both need a token). */
    fun gated(gated: String): Boolean = CoreNative.nativeGated(gated)

    /** Gated flag of Hugging Face metadata as a short note. */
    fun gatedNote(gated: String): String = CoreNative.nativeGatedNote(gated)

    /**
     * Storage target: is the microSD card the storage target, how much space is free, and are
     * the verified manifest files really there. [appFiles] / [appBytes] are the verified files
     * stored in internal app storage (manifest `storage` = "app"); under a microSD target they
     * turn the row to WARN (`PARTLY INTERNAL` / `IN INTERNAL`).
     */
    fun storage(label: String, saf: Boolean, removable: Boolean, ok: Boolean, freeKnown: Boolean,
                freeBytes: Long, totalBytes: Long, dsFiles: Int, dsBytes: Long, appFiles: Int, appBytes: Long): Check =
        check(CoreNative.nativeStorage(label, saf, removable, ok, freeKnown, freeBytes, totalBytes, dsFiles, dsBytes, appFiles, appBytes))

    /** Last inspected dataset: verified bytes of all files (the "percentage of all dataset"). */
    fun dataset(id: String, verifiedFiles: Int, verifiedBytes: Long, totalFiles: Int, totalBytes: Long, gated: String): Check =
        check(CoreNative.nativeDataset(id, verifiedFiles, verifiedBytes, totalFiles, totalBytes, gated))

    /**
     * Hugging Face token row; the detail tells where to put the token. When the last inspected
     * dataset ([gatedId], [gated]) is gated, the detail adds that `Test token` checks whether
     * the token can open that dataset.
     */
    fun token(token: String, gatedId: String = "", gated: String = ""): Check =
        check(CoreNative.nativeToken(token, gatedId, gated))

    /** [c] with a "Testing token…" line while the background check runs. */
    fun tokenTesting(c: Check): Check = c.copy(detail = CoreNative.nativeTokenTesting(c.detail))

    /**
     * [c] with a [HfAuth] result appended on its own detail line. A failed check turns the row
     * to WARN with a matching chip and an empty bar (a green SET chip with a rejected token or
     * no dataset access would be misleading); a valid result keeps the row. The status is
     * passed as an explicit number (0 VALID, 1 REJECTED, 2 NO_ACCESS, 3 NOT_CHECKED); the base
     * level crosses too, so a VALID result keeps the row level as it was.
     */
    fun withResult(c: Check, r: HfAuth.Result): Check {
        val st = when (r.status) {
            HfAuth.Status.VALID -> 0
            HfAuth.Status.REJECTED -> 1
            HfAuth.Status.NO_ACCESS -> 2
            HfAuth.Status.NOT_CHECKED -> 3
        }
        return check(CoreNative.nativeWithResult(c.title, c.chip, c.detail, c.percent, c.level.ordinal, st, r.text))
    }

    /** A GPU check row for an API the hardware probe did not describe. */
    fun gpuNoData(title: String): Check = check(CoreNative.nativeGpuNoData(title))

    /** Vulkan state from the hardware probe: loader, devices, compute backend (probe only in v1). */
    fun vulkan(loader: Boolean, devices: Int, deviceName: String, computeBackend: Boolean): Check =
        check(CoreNative.nativeVulkan(loader, devices, deviceName, computeBackend))

    /** OpenCL state from the hardware probe: loader, device, kernel build and kernel result. */
    fun opencl(loader: Boolean, device: Boolean, deviceName: String, kernelBuild: Boolean, kernelCorrect: Boolean, matvecMs: Double): Check =
        check(CoreNative.nativeOpencl(loader, device, deviceName, kernelBuild, kernelCorrect, matvecMs))

    /** App process CPU in percent of one core (from [CpuSampler]; a negative value means no sample yet). */
    fun cpu(pct: Int, maxTempC: Double): Check = check(CoreNative.nativeCpu(pct, maxTempC))

    /** RAM use from telemetry: used = total - available. */
    fun ram(totalKB: Long, availKB: Long): Check = check(CoreNative.nativeRam(totalKB, availKB))
}
