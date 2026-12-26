package com.iqmax.ima

/**
 * JNI bridge to the Rust core library (libima_core.so, crate `appcore/`). Since v1.35.0 the
 * Hardware-tab System checks texts and numbers are computed by the Rust core; SystemChecks is
 * a thin wrapper over these functions. A `Check` crosses as `String[5]`: title, chip, detail,
 * percent (decimal text), level (ordinal text).
 *
 * Since v1.36.0 (migration step 2) the core also does the file SHA-256 work (`sha256File`,
 * `sha256Fd`: result `String[3]` = hex, bytes, error) and the checkpoint manifest check
 * (`verifyManifest`: empty text = valid, else the message for the user).
 *
 * Since v1.37.0 (migration step 3a) the core parses Hugging Face tree API pages: `parseTree`
 * (rows `path \t size \t sha256 \t lfs`, decoded into `TreeFile`s) and `firstFile`.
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
    external fun nativeSha256File(path: String): Array<String>
    external fun nativeSha256Fd(fd: Int): Array<String>
    external fun nativeVerifyManifest(dir: String, manifest: String): String
    external fun nativeParseTree(body: String): Array<String>
    external fun nativeFirstFile(body: String): String

    /** Version text of the loaded Rust core, e.g. `ima_core 0.3.0 (Rust)`. */
    fun version(): String = nativeVersion()

    /** SHA-256 of a file or an open file descriptor: hex text, bytes read, error (empty = ok). */
    data class FileHash(val sha256: String, val bytes: Long, val error: String) {
        val ok: Boolean get() = error.isEmpty()
    }

    /** Fail-safe parse of the `String[3]` hash result (a broken result becomes an error, never a hash). */
    private fun fileHash(a: Array<String>?): FileHash = runCatching {
        FileHash(a!![0], a[1].toLongOrNull() ?: 0L, a[2])
    }.getOrElse { FileHash("", 0L, it.message ?: "bad hash result") }

    /** SHA-256 of the file at [path], computed by the Rust core. */
    fun sha256File(path: String): FileHash = fileHash(nativeSha256File(path))

    /** SHA-256 of the open descriptor [fd], computed by the Rust core; the core closes [fd]. */
    fun sha256Fd(fd: Int): FileHash = fileHash(nativeSha256Fd(fd))

    /**
     * Checks a checkpoint manifest text against the files in [dir]: empty text = valid, else the
     * error message. Fail-safe: a broken native result becomes an error text, never "valid".
     */
    fun verifyManifest(dir: String, manifestText: String): String = runCatching {
        nativeVerifyManifest(dir, manifestText) ?: "bad manifest result"
    }.getOrElse { it.message ?: "bad manifest result" }

    /** One file row of a Hugging Face tree API page (the fields `Datasets.fetchTree` keeps). */
    data class TreeFile(val path: String, val size: Long, val sha256: String, val lfs: Boolean)

    /**
     * File rows of one tree API page, parsed by the Rust core (`appcore/src/hf.rs`, v1.37.0).
     * Each row crosses as `path \t size \t sha256 \t lfs` (backslash, tab, CR and LF escaped in
     * path and sha256). Fail-safe: a broken result or a malformed row is skipped, never a
     * made-up row; an invalid body gives an empty list, like the replaced Kotlin loop.
     */
    fun parseTree(body: String): List<TreeFile> = runCatching {
        val rows = nativeParseTree(body) ?: return emptyList()
        val out = ArrayList<TreeFile>(rows.size)
        for (row in rows) {
            val f = (row ?: continue).split('\t')
            if (f.size != 4) continue
            val size = f[1].toLongOrNull() ?: continue
            out.add(TreeFile(unescape(f[0]), size, unescape(f[2]), f[3] == "1"))
        }
        out
    }.getOrElse { emptyList() }

    /** First file path of a tree API page (`HfAuth.firstFile`), computed by the Rust core. */
    fun firstFile(body: String): String = runCatching { nativeFirstFile(body) ?: "" }.getOrElse { "" }

    /** Reverse of the Rust `escape` in `hf.rs`: `\\`, `\t`, `\n`, `\r`. */
    private fun unescape(s: String): String {
        if (s.indexOf('\\') < 0) return s
        val o = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    '\\' -> { o.append('\\'); i += 2 }
                    't' -> { o.append('\t'); i += 2 }
                    'n' -> { o.append('\n'); i += 2 }
                    'r' -> { o.append('\r'); i += 2 }
                    else -> { o.append(c); i++ }
                }
            } else { o.append(c); i++ }
        }
        return o.toString()
    }
}
