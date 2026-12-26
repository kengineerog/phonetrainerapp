package com.iqmax.ima

/**
 * JNI bridge to the Rust core library (libima_core.so, crate `appcore/`). Since v1.35.0 the
 * Hardware-tab System checks texts and numbers are computed by the Rust core; SystemChecks is
 * a thin wrapper over these functions. A `Check` crosses as `String[5]`: title, chip, detail,
 * percent (decimal text), level (ordinal text).
 *
 * On Android the library is loaded from the APK (`System.loadLibrary`). Host JVM unit tests
 * load the host build of the same library through the `ima.core.dir` system property that the
 * Gradle test task sets (the `buildCoreHost` task runs `cargo build --release --lib`).
 */
object CoreNative {
    init {
        try {
            System.loadLibrary("ima_core")
        } catch (e: UnsatisfiedLinkError) {
            val dir = System.getProperty("ima.core.dir")
            val f = if (dir != null) java.io.File(dir, System.mapLibraryName("ima_core")) else null
            if (f != null && f.isFile) System.load(f.absolutePath) else throw e
        }
    }

    external fun nativeVersion(): String
    external fun nativePercentOf(done: Long, total: Long): Int
    external fun nativeBar(percent: Int): Int
    external fun nativeMaskToken(token: String): String
    external fun nativeGated(gated: String): Boolean
    external fun nativeGatedNote(gated: String): String
    external fun nativeStorage(label: String, saf: Boolean, removable: Boolean, ok: Boolean, freeKnown: Boolean,
                              freeBytes: Long, totalBytes: Long, dsFiles: Int, dsBytes: Long, appFiles: Int, appBytes: Long): Array<String>
    external fun nativeDataset(id: String, verifiedFiles: Int, verifiedBytes: Long, totalFiles: Int, totalBytes: Long, gated: String): Array<String>
    external fun nativeToken(token: String, gatedId: String, gated: String): Array<String>
    external fun nativeTokenTesting(detail: String): String
    external fun nativeWithResult(title: String, chip: String, detail: String, percent: Int, level: Int, status: Int, text: String): Array<String>
    external fun nativeGpuNoData(title: String): Array<String>
    external fun nativeVulkan(loader: Boolean, devices: Int, deviceName: String, computeBackend: Boolean): Array<String>
    external fun nativeOpencl(loader: Boolean, device: Boolean, deviceName: String, kernelBuild: Boolean, kernelCorrect: Boolean, matvecMs: Double): Array<String>
    external fun nativeCpu(pct: Int, maxTempC: Double): Array<String>
    external fun nativeRam(totalKB: Long, availKB: Long): Array<String>

    /** Version text of the loaded Rust core, e.g. `ima_core 0.1.0 (Rust)`. */
    fun version(): String = nativeVersion()
}
