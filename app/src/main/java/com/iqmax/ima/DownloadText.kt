package com.iqmax.ima

/**
 * Status lines of the Datasets-tab download batch (v1.33.0). Since v1.42.0 (Rust migration
 * step 4b) the texts are built by the Rust core (`appcore/src/download.rs`) and read through
 * [CoreNative]; `DownloadTextTest` is the parity oracle through the host library. [fmtBytes]
 * gives the same sizes as the manifest text. The `Downloading i/N → target: path` line is reused
 * for every progress tick of that file. A failed native call gives `""` (the fixed lines become
 * an empty text), never a made-up line.
 */
object DownloadText {
    private val fixed: List<String> by lazy { CoreNative.downloadFixed() }

    /** `"Idle."` from the core (empty on a failed call). */
    val IDLE: String get() = fixed.getOrElse(0) { "" }

    /** `"A download is already running"` from the core (empty on a failed call). */
    val BUSY: String get() = fixed.getOrElse(1) { "" }

    /** First line of a batch before the first file starts. */
    fun begin(files: Int, target: String): String = CoreNative.downloadBegin(files, target)

    /** Progress line of file [index] (1-based) of [files]: the file name and bytes done / total. */
    fun progress(index: Int, files: Int, target: String, path: String, have: Long, total: Long): String =
        CoreNative.downloadProgress(index, files, target, path, have, total)

    /** Interim line when one file of the batch fails; the batch continues with the next file. */
    fun failed(path: String, error: String): String = CoreNative.downloadFailed(path, error)

    /** Final line of the batch: how many files verified and where they went. */
    fun finished(ok: Int, files: Int, target: String): String = CoreNative.downloadFinished(ok, files, target)
}
