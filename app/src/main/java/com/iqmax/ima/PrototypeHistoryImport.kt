package com.iqmax.ima

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

/**
 * Pure rules of the run-history CSV import (v1.49.43; moved out of `DashboardScreen` in
 * v1.49.44): the 256 KiB read cap ([read]), the strict UTF-8 decode ([decode]), the busy guard
 * ([busyMessage]) and every text of the dialog and the toasts: [confirmMessage],
 * [mergePreview], [confirmButton], [mergeButton], [importedToast], [mergedToast], [cancelToast],
 * [readErrorToast], [notUtf8Toast], [coreErrorToast] and [saveFailedToast] (the last five since
 * v1.49.45, the merge texts since v1.50.0, [mergePreview] since v1.51.0). No Android calls, so host JVM tests pin the texts
 * and the limits (`PrototypeHistoryImportTest`). The file I/O, the import core call and the
 * dialog stay in `DashboardScreen.importHistory` / `showImportConfirm`; the merge core call is
 * in `DashboardScreen.mergeImported` (v1.50.0).
 */
internal object PrototypeHistoryImport {
    /** Largest CSV file accepted (bytes); 32 runs are about 5 KB. */
    const val MAX_BYTES = 256 * 1024

    /**
     * Reads [ins] to the end and returns the bytes; null when the stream fails or holds more
     * than [MAX_BYTES] bytes (the read stops at the first byte over the cap). The caller closes
     * the stream.
     */
    fun read(ins: InputStream): ByteArray? = runCatching {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val r = ins.read(buf)
            if (r < 0) break
            out.write(buf, 0, r)
            if (out.size() > MAX_BYTES) return null
        }
        out.toByteArray()
    }.getOrNull()

    /** Strict UTF-8 text of [bytes]; null when a byte sequence is not valid UTF-8. */
    fun decode(bytes: ByteArray): String? = runCatching {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(ByteBuffer.wrap(bytes)).toString()
    }.getOrNull()

    /**
     * Why an import must wait, or null when no run is active. A running automatic prototype run
     * would append to the history when it finishes, and a training run holds the engine.
     */
    fun busyMessage(running: Boolean, training: Boolean): String? =
        if (running || training) "A run is active. Import the history after it ends." else null

    /**
     * Message of the `Import run history` dialog: replace the stored runs or merge the file
     * into them (v1.50.0; since v1.50.1 it says that a run that is already stored is skipped),
     * or load into an empty history.
     */
    fun confirmMessage(stored: Int, incoming: Int): String {
        val add = incoming.toString() + " " + runs(incoming)
        return if (stored > 0) "Replace the stored run history ($stored " + runs(stored) + ") with the $add in this CSV file, or merge the $add into it? A run that is already stored is skipped."
        else "Load the $add from this CSV file into the run history?"
    }

    /**
     * Preview line under the dialog message when runs are stored (v1.51.0): what `Merge` would
     * do with the picked file, from the core merge of the stored and imported arrays (shown
     * before the tap; `Merge` repeats the merge on the tap). [added] imported runs would enter
     * the history, [incoming] is the run count of the CSV file, [total] is the merged history
     * size (at most 32). `Merge would add 2 new runs: 5 runs stored.`; `Merge would add 1 new
     * run and skip 3 runs (already stored or older than the newest 32): 4 runs stored.`;
     * `Merge would add no new runs: the history stays at 4 runs.`
     */
    fun mergePreview(added: Int, incoming: Int, total: Int): String {
        if (added <= 0) return "Merge would add no new runs: the history stays at $total " + runs(total) + "."
        val skipped = incoming - added
        val skip = if (skipped > 0) " and skip $skipped " + runs(skipped) + " (already stored or older than the newest 32)" else ""
        return "Merge would add $added new " + runs(added) + skip + ": $total " + runs(total) + " stored."
    }

    /** Positive button of the dialog: `Replace` when runs are stored, else `Import`. */
    fun confirmButton(stored: Int): String = if (stored > 0) "Replace" else "Import"

    /** Neutral button of the dialog (v1.50.0, only when runs are stored): `Merge`. */
    fun mergeButton(): String = "Merge"

    /** Toast after a successful write: `Imported 2 runs`. */
    fun importedToast(n: Int): String = "Imported $n " + runs(n)

    /**
     * Toast after a merge (v1.50.0): `Merged 2 runs: 4 runs stored` when [added] imported runs
     * entered the history, else that no run was added (every imported run is already stored or
     * older than the newest 32 runs).
     */
    fun mergedToast(added: Int, total: Int): String =
        if (added > 0) "Merged $added " + runs(added) + ": $total " + runs(total) + " stored"
        else "No new runs: every imported run is already stored or older than the newest 32 runs"

    /** Toast when the document picker returned without a file. */
    fun cancelToast(): String = "Import cancelled"

    /** Toast when the picked file could not be read or holds more than [MAX_BYTES] bytes. */
    fun readErrorToast(): String = "Could not read the CSV file, or it is larger than 256 KB"

    /** Toast when the picked file is not valid UTF-8 text. */
    fun notUtf8Toast(): String = "CSV not imported: the file is not UTF-8 text"

    /** Toast when the core refused the CSV: `CSV not imported: <reason>` (or that the core did not answer). */
    fun coreErrorToast(reason: String?): String =
        "CSV not imported: " + (if (reason.isNullOrEmpty()) "the core did not answer" else reason)

    /** Toast when the core validated the CSV but the history file could not be written. */
    fun saveFailedToast(): String = "Could not save the run history"

    /** Toast when the core merge call failed or returned unusable text (v1.50.1); nothing was written. */
    fun mergeFailedToast(): String = "Could not merge the run history"

    private fun runs(n: Int): String = if (n == 1) "run" else "runs"
}
