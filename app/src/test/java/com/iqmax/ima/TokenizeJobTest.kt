package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Host tests of the Training-tab tokenization job state [TokenizeJob] (v1.49.15; status line text
 * since v1.49.16; typed phases, text-token unit and the file name in the failure line since
 * v1.49.17; one [TokenizeJob.State] snapshot, ignores progress/cancel after the end and the
 * [TokenizeJob.doneNote] helper since v1.49.18; `statusLine(state)` since v1.49.19; source size
 * in the running line since v1.49.20; the `isRunning(state)` rule since v1.49.21): one job at a
 * time, progress values, the cancel request,
 * the outcome stored on `end`, the text of the job status line in the Token stream card and the
 * text of a captured snapshot. No native code is loaded.
 * The encoder side of cancel (progress callback returns false, `.tmp` removed, `Err("cancelled")`)
 * is tested in `tokenizer/src/lib.rs` `stream_tests::cancelled_encode_stops_and_removes_partial_tmp`.
 */
class TokenizeJobTest {
    @Before
    fun reset() { TokenizeJob.end() }

    private fun beginJob(label: String, total: Long = 0L) {
        assertTrue(TokenizeJob.begin(label, total))
        assertTrue(TokenizeJob.active)
        assertEquals(TokenizeJob.Phase.RUNNING, TokenizeJob.state.phase)
    }

    @Test
    fun beginClaimsTheJobOnceAndClearsTheLastResult() {
        assertFalse(TokenizeJob.active)
        assertEquals(TokenizeJob.Phase.IDLE, TokenizeJob.state.phase)
        beginJob("input.txt", 26_769_456L)
        var s = TokenizeJob.state
        assertEquals("input.txt", s.label)
        assertEquals(0L, s.bytes)
        assertEquals(0L, s.tokens)
        assertEquals(26_769_456L, s.total)
        assertEquals("", s.note)
        assertFalse(s.cancelRequested)
        TokenizeJob.progress(524288L, 123456L)
        // A second job cannot start while the first one is active; it does not change the state.
        assertFalse(TokenizeJob.begin("other.txt"))
        s = TokenizeJob.state
        assertEquals("input.txt", s.label)
        assertEquals(524288L, s.bytes)
        assertEquals(123456L, s.tokens)
        TokenizeJob.requestCancel()
        assertTrue(TokenizeJob.cancelRequested)
        TokenizeJob.end(TokenizeJob.Phase.DONE, "123456 text tokens → input_1.tokens")
        assertFalse(TokenizeJob.active)
        assertFalse(TokenizeJob.cancelRequested)
        s = TokenizeJob.state
        assertEquals(TokenizeJob.Phase.DONE, s.phase)
        assertEquals("123456 text tokens → input_1.tokens", s.note)
        // The next job starts clean: RUNNING, no cancel flag, zero progress, no old note.
        beginJob("second.txt")
        s = TokenizeJob.state
        assertEquals("second.txt", s.label)
        assertEquals(0L, s.bytes)
        assertEquals(0L, s.tokens)
        assertEquals(0L, s.total)
        assertEquals("", s.note)
        assertFalse(s.cancelRequested)
    }

    @Test
    fun beginNeedsAFileName() {
        assertThrows(IllegalArgumentException::class.java) { TokenizeJob.begin("") }
        val s = TokenizeJob.state
        assertEquals(TokenizeJob.Phase.IDLE, s.phase)
        assertFalse(TokenizeJob.active)
        assertEquals("", s.label)
    }

    @Test
    fun isRunningIsTrueOnlyForTheRunningPhase() {
        for (p in TokenizeJob.Phase.values()) {
            val s = TokenizeJob.State(phase = p, label = "input.txt", bytes = 5L, tokens = 2L, total = 9L)
            assertEquals("phase $p", p == TokenizeJob.Phase.RUNNING, TokenizeJob.isRunning(s))
        }
        // active is the same rule on the current snapshot, through begin/end.
        beginJob("input.txt")
        assertTrue(TokenizeJob.isRunning())
        assertTrue(TokenizeJob.isRunning(TokenizeJob.state))
        TokenizeJob.end(TokenizeJob.Phase.FAILED, "open failed: ENOENT")
        assertFalse(TokenizeJob.active)
        assertFalse(TokenizeJob.isRunning())
        assertFalse(TokenizeJob.isRunning(TokenizeJob.state))
    }

    @Test
    fun cancelRequestNeedsAnActiveJob() {
        assertFalse(TokenizeJob.active)
        TokenizeJob.requestCancel()
        assertFalse("an idle job cannot be cancelled", TokenizeJob.cancelRequested)
        beginJob("x.txt")
        TokenizeJob.requestCancel()
        assertTrue(TokenizeJob.cancelRequested)
        TokenizeJob.end()
        assertFalse(TokenizeJob.cancelRequested)
    }

    @Test
    fun endRefusesTheRunningPhase() {
        beginJob("x.txt")
        TokenizeJob.progress(4096L, 900L)
        assertThrows(IllegalArgumentException::class.java) { TokenizeJob.end(TokenizeJob.Phase.RUNNING) }
        // The job is still running and keeps its progress and note.
        assertTrue(TokenizeJob.active)
        val s = TokenizeJob.state
        assertEquals(TokenizeJob.Phase.RUNNING, s.phase)
        assertEquals(4096L, s.bytes)
        assertEquals(900L, s.tokens)
        assertEquals("", s.note)
        assertEquals("Tokenizing x.txt: 4.0 KB → 900 text tokens", TokenizeJob.statusLine())
    }

    @Test
    fun runningLineShowsProgressAndTheCancelRequest() {
        beginJob("big_cancel.txt")
        assertEquals("Tokenizing big_cancel.txt: 0 B → 0 text tokens", TokenizeJob.statusLine())
        TokenizeJob.progress(1048576L, 480812L)
        assertEquals("Tokenizing big_cancel.txt: 1.0 MB → 480812 text tokens", TokenizeJob.statusLine())
        TokenizeJob.requestCancel()
        assertEquals("Tokenizing big_cancel.txt: 1.0 MB → 480812 text tokens · cancelling…", TokenizeJob.statusLine())
    }

    @Test
    fun runningLineShowsTheReadBytesAndTheSourceSize() {
        // v1.49.20: with a known source size the running line shows <read> / <size>; a negative
        // size counts as unknown and keeps the short line. The outcome lines do not repeat it.
        beginJob("big_cancel.txt", 26_769_456L)
        assertEquals("Tokenizing big_cancel.txt: 0 B / 25.5 MB → 0 text tokens", TokenizeJob.statusLine())
        TokenizeJob.progress(8_388_608L, 3607940L)
        assertEquals("Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens", TokenizeJob.statusLine())
        TokenizeJob.requestCancel()
        assertEquals("Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens · cancelling…", TokenizeJob.statusLine())
        TokenizeJob.end(TokenizeJob.Phase.CANCELLED)
        assertEquals("Tokenization cancelled: big_cancel.txt (8.0 MB read, 3607940 text tokens)", TokenizeJob.statusLine())
        assertTrue(TokenizeJob.begin("nodim.txt", -5L))
        assertEquals(0L, TokenizeJob.state.total)
        TokenizeJob.progress(1_048_576L, 480812L)
        assertEquals("Tokenizing nodim.txt: 1.0 MB → 480812 text tokens", TokenizeJob.statusLine())
        TokenizeJob.end()
    }

    @Test
    fun runningLineUsesTheFixedByteBoundary() {
        // v1.49.18: the byte text follows the fmtBytes boundary fix (just below 1 MiB reads 1.0 MB).
        beginJob("boundary.txt")
        TokenizeJob.progress(1_048_575L, 480812L)
        assertEquals("Tokenizing boundary.txt: 1.0 MB → 480812 text tokens", TokenizeJob.statusLine())
    }

    @Test
    fun progressAndCancelAfterTheEndAreIgnored() {
        beginJob("x.txt")
        TokenizeJob.progress(2048L, 40L)
        TokenizeJob.end(TokenizeJob.Phase.CANCELLED)
        // A late worker report or Cancel tap must not touch the finished snapshot.
        TokenizeJob.progress(999999L, 777L)
        TokenizeJob.requestCancel()
        val s = TokenizeJob.state
        assertEquals(TokenizeJob.Phase.CANCELLED, s.phase)
        assertFalse(s.cancelRequested)
        assertEquals(2048L, s.bytes)
        assertEquals(40L, s.tokens)
        assertEquals("Tokenization cancelled: x.txt (2.0 KB read, 40 text tokens)", TokenizeJob.statusLine())
    }

    @Test
    fun statusLineFormatsTheGivenSnapshot() {
        beginJob("x.txt")
        TokenizeJob.progress(1024L, 10L)
        val snap = TokenizeJob.state
        TokenizeJob.progress(2048L, 20L)
        // A captured snapshot keeps its own text after the job moved on (the screen fills the
        // Cancel button and the job line from one snapshot, v1.49.19).
        assertEquals("Tokenizing x.txt: 1.0 KB → 10 text tokens", TokenizeJob.statusLine(snap))
        assertEquals("Tokenizing x.txt: 2.0 KB → 20 text tokens", TokenizeJob.statusLine())
    }

    @Test
    fun statusLineIsEmptyWhenIdleOrCleared() {
        assertEquals("", TokenizeJob.statusLine())
        beginJob("a.txt")
        TokenizeJob.progress(2048L, 5L)
        TokenizeJob.end(TokenizeJob.Phase.DONE, "5 text tokens → a_1.tokens")
        assertNotEquals("", TokenizeJob.statusLine())
        // end() with no outcome clears the line and the job text (used by the tests and @Before;
        // the app always sets an outcome): back to the empty default snapshot.
        TokenizeJob.end()
        assertEquals("", TokenizeJob.statusLine())
        assertEquals(TokenizeJob.State(), TokenizeJob.state)
    }

    @Test
    fun statusLineShowsTheDoneResult() {
        beginJob("input.txt")
        TokenizeJob.progress(1153433L, 480812L)
        TokenizeJob.end(TokenizeJob.Phase.DONE, "480812 text tokens → input.txt_86849.tokens · parallel, 4 threads, 4364 ms")
        assertEquals("Tokenized input.txt: 480812 text tokens → input.txt_86849.tokens · parallel, 4 threads, 4364 ms",
            TokenizeJob.statusLine())
        // Streaming encoder result (no "parallel, N threads" part).
        beginJob("test.csv")
        TokenizeJob.progress(9331L, 9331L)
        TokenizeJob.end(TokenizeJob.Phase.DONE, "9331 text tokens → test.csv_9331.tokens")
        assertEquals("Tokenized test.csv: 9331 text tokens → test.csv_9331.tokens", TokenizeJob.statusLine())
    }

    @Test
    fun doneNoteBuildsTheNoteAndTheToastText() {
        // Streaming encoder: no "parallel" part.
        assertEquals("480812 text tokens → input.txt_1.tokens", TokenizeJob.doneNote(480812L, "input.txt_1.tokens"))
        // Parallel native encoder: the via text is the " · parallel, N threads, MS ms" part.
        val via = " · parallel, 4 threads, 4364 ms"
        assertEquals("480812 text tokens → input.txt_1.tokens$via",
            TokenizeJob.doneNote(480812L, "input.txt_1.tokens", via))
        // The same text is the DONE note of the job line (the toast adds "Tokenized: " before it).
        beginJob("input.txt")
        TokenizeJob.progress(1153433L, 480812L)
        val note = TokenizeJob.doneNote(480812L, "input.txt_1.tokens", via)
        TokenizeJob.end(TokenizeJob.Phase.DONE, note)
        assertEquals("Tokenized input.txt: $note", TokenizeJob.statusLine())
    }

    @Test
    fun statusLineShowsCancelledWithTheProgressReached() {
        beginJob("big_cancel.txt")
        TokenizeJob.progress(4194304L, 1048576L)
        TokenizeJob.requestCancel()
        TokenizeJob.end(TokenizeJob.Phase.CANCELLED)
        assertEquals("Tokenization cancelled: big_cancel.txt (4.0 MB read, 1048576 text tokens)", TokenizeJob.statusLine())
        // Cancelled before the first progress report: the name only.
        beginJob("x.txt")
        TokenizeJob.end(TokenizeJob.Phase.CANCELLED)
        assertEquals("Tokenization cancelled: x.txt", TokenizeJob.statusLine())
    }

    @Test
    fun statusLineShowsTheFailureTextWithTheFileName() {
        beginJob("x.txt")
        TokenizeJob.end(TokenizeJob.Phase.FAILED, "open failed: EACCES")
        assertEquals("Tokenization failed: x.txt: open failed: EACCES", TokenizeJob.statusLine())
        // No error text: the source name tells which file failed.
        beginJob("y.txt")
        TokenizeJob.end(TokenizeJob.Phase.FAILED)
        assertEquals("Tokenization failed: y.txt", TokenizeJob.statusLine())
        // An error that names another file keeps both: the job's file first, then the error text.
        beginJob("z.txt")
        TokenizeJob.end(TokenizeJob.Phase.FAILED, "cannot create z.txt_123.tokens on the storage folder")
        assertEquals("Tokenization failed: z.txt: cannot create z.txt_123.tokens on the storage folder", TokenizeJob.statusLine())
    }
}
