package com.iqmax.ima

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

/**
 * Host JVM tests for the rules of the run-history CSV import moved out of `DashboardScreen` in
 * v1.49.44 (`PrototypeHistoryImport`): the 256 KiB read cap, the strict UTF-8 decode, the busy
 * guard and every text of the confirmation dialog and the toasts (the merge texts since
 * v1.50.0, the merge preview since v1.51.0). Pure Kotlin; no Android calls.
 */
class PrototypeHistoryImportTest {
    @Test
    fun readAcceptsFilesUpToTheCapAndRefusesMore() {
        val cap = PrototypeHistoryImport.MAX_BYTES
        assertEquals(256 * 1024, cap)
        val exact = ByteArray(cap) { (it % 251).toByte() }
        assertArrayEquals(exact, PrototypeHistoryImport.read(ByteArrayInputStream(exact)))
        // One byte over the cap is refused before the whole stream is read.
        assertNull(PrototypeHistoryImport.read(ByteArrayInputStream(ByteArray(cap + 1))))
        assertEquals(0, PrototypeHistoryImport.read(ByteArrayInputStream(ByteArray(0)))!!.size)
        // A stream that fails halfway gives null, not a partial file.
        val broken = object : InputStream() {
            private var n = 0
            override fun read(): Int {
                if (++n > 10) throw IOException("boom")
                return 'a'.code
            }
        }
        assertNull(PrototypeHistoryImport.read(broken))
    }

    @Test
    fun decodeIsStrictUtf8() {
        assertEquals("time_ms,loss\n1,2\n", PrototypeHistoryImport.decode("time_ms,loss\n1,2\n".toByteArray(Charsets.UTF_8)))
        assertEquals("proto_1228_153618 ✓", PrototypeHistoryImport.decode("proto_1228_153618 ✓".toByteArray(Charsets.UTF_8)))
        // A byte-order mark is kept here; the core CSV reader skips it.
        assertEquals("\uFEFFa", PrototypeHistoryImport.decode(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte(), 'a'.code.toByte())))
        // Truncated and invalid sequences give null (never a replacement character).
        assertNull(PrototypeHistoryImport.decode(byteArrayOf('a'.code.toByte(), 0xC3.toByte())))
        assertNull(PrototypeHistoryImport.decode(byteArrayOf(0xFF.toByte(), 0xFE.toByte(), 0x41)))
        assertNull(PrototypeHistoryImport.decode(byteArrayOf(0xC0.toByte(), 0xAF.toByte())))
    }

    @Test
    fun busyGuardNamesTheActiveRun() {
        assertNull(PrototypeHistoryImport.busyMessage(false, false))
        assertEquals("A run is active. Import the history after it ends.", PrototypeHistoryImport.busyMessage(true, false))
        assertEquals("A run is active. Import the history after it ends.", PrototypeHistoryImport.busyMessage(false, true))
        assertEquals("A run is active. Import the history after it ends.", PrototypeHistoryImport.busyMessage(true, true))
    }

    @Test
    fun confirmTextsNameBothCounts() {
        assertEquals("Replace the stored run history (29 runs) with the 2 runs in this CSV file, or merge the 2 runs into it? A run that is already stored is skipped.", PrototypeHistoryImport.confirmMessage(29, 2))
        assertEquals("Replace the stored run history (1 run) with the 1 run in this CSV file, or merge the 1 run into it? A run that is already stored is skipped.", PrototypeHistoryImport.confirmMessage(1, 1))
        assertEquals("Load the 2 runs from this CSV file into the run history?", PrototypeHistoryImport.confirmMessage(0, 2))
        assertEquals("Load the 1 run from this CSV file into the run history?", PrototypeHistoryImport.confirmMessage(0, 1))
        assertEquals("Replace", PrototypeHistoryImport.confirmButton(29))
        assertEquals("Replace", PrototypeHistoryImport.confirmButton(1))
        assertEquals("Import", PrototypeHistoryImport.confirmButton(0))
        assertEquals("Merge", PrototypeHistoryImport.mergeButton())
    }

    @Test
    fun mergePreviewNamesTheAddedSkippedAndStoredCounts() {
        assertEquals("Merge would add 2 new runs: 5 runs stored.", PrototypeHistoryImport.mergePreview(2, 2, 5))
        assertEquals("Merge would add 1 new run: 2 runs stored.", PrototypeHistoryImport.mergePreview(1, 1, 2))
        assertEquals("Merge would add 3 new runs: 6 runs stored.", PrototypeHistoryImport.mergePreview(3, 3, 6))
        assertEquals("Merge would add 1 new run and skip 3 runs (already stored or older than the newest 32): 4 runs stored.", PrototypeHistoryImport.mergePreview(1, 4, 4))
        assertEquals("Merge would add 2 new runs and skip 1 run (already stored or older than the newest 32): 32 runs stored.", PrototypeHistoryImport.mergePreview(2, 3, 32))
        assertEquals("Merge would add no new runs: the history stays at 4 runs.", PrototypeHistoryImport.mergePreview(0, 3, 4))
        assertEquals("Merge would add no new runs: the history stays at 1 run.", PrototypeHistoryImport.mergePreview(0, 1, 1))
        assertEquals("Merge would add no new runs: the history stays at 32 runs.", PrototypeHistoryImport.mergePreview(0, 4, 32))
    }

    @Test
    fun mergedToastNamesTheAddedAndStoredCounts() {
        assertEquals("Merged 2 runs: 4 runs stored", PrototypeHistoryImport.mergedToast(2, 4))
        assertEquals("Merged 1 run: 32 runs stored", PrototypeHistoryImport.mergedToast(1, 32))
        assertEquals("Merged 3 runs: 5 runs stored", PrototypeHistoryImport.mergedToast(3, 5))
        assertEquals("No new runs: every imported run is already stored or older than the newest 32 runs", PrototypeHistoryImport.mergedToast(0, 3))
        assertEquals("No new runs: every imported run is already stored or older than the newest 32 runs", PrototypeHistoryImport.mergedToast(0, 32))
    }

    @Test
    fun importedToastCountsTheRuns() {
        assertEquals("Imported 2 runs", PrototypeHistoryImport.importedToast(2))
        assertEquals("Imported 1 run", PrototypeHistoryImport.importedToast(1))
        assertEquals("Imported 32 runs", PrototypeHistoryImport.importedToast(32))
    }

    @Test
    fun failureToastsNameTheReason() {
        assertEquals("Import cancelled", PrototypeHistoryImport.cancelToast())
        assertEquals("Could not read the CSV file, or it is larger than 256 KB", PrototypeHistoryImport.readErrorToast())
        assertEquals("CSV not imported: the file is not UTF-8 text", PrototypeHistoryImport.notUtf8Toast())
        assertEquals("CSV not imported: Run 1: loss is not a number", PrototypeHistoryImport.coreErrorToast("Run 1: loss is not a number"))
        assertEquals("CSV not imported: the core did not answer", PrototypeHistoryImport.coreErrorToast(null))
        assertEquals("CSV not imported: the core did not answer", PrototypeHistoryImport.coreErrorToast(""))
        assertEquals("Could not save the run history", PrototypeHistoryImport.saveFailedToast())
        assertEquals("Could not merge the run history", PrototypeHistoryImport.mergeFailedToast())
    }
}
