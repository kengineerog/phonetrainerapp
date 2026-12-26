package com.iqmax.ima

/**
 * Status lines of the Datasets-tab download batch (v1.33.0). Pure Kotlin so the exact strings
 * are host-tested (`DownloadTextTest`); [fmtBytes] gives the same sizes as the manifest text.
 * The `Downloading i/N → target: path` line is reused for every progress tick of that file.
 */
object DownloadText {
    const val IDLE = "Idle."
    const val BUSY = "A download is already running"

    /** First line of a batch before the first file starts. */
    fun begin(files: Int, target: String): String = "Downloading $files file(s) → $target…"

    /** Progress line of file [index] (1-based) of [files]: the file name and bytes done / total. */
    fun progress(index: Int, files: Int, target: String, path: String, have: Long, total: Long): String =
        "Downloading $index/$files → $target: $path\n${fmtBytes(have)} / ${fmtBytes(total)}"

    /** Interim line when one file of the batch fails; the batch continues with the next file. */
    fun failed(path: String, error: String): String = "Failed $path: $error"

    /** Final line of the batch: how many files verified and where they went. */
    fun finished(ok: Int, files: Int, target: String): String =
        "Download finished: $ok/$files files verified → $target."
}
