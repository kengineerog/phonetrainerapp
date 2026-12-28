package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host tests of the Training-tab tokenization job state [TokenizeJob] (v1.49.15; status line text
 * since v1.49.16): one job at a time, progress values, the cancel request, the outcome stored on
 * `end` and the text of the job status line in the Token stream card. No native code is loaded.
 * The encoder side of cancel (progress callback returns false, `.tmp` removed, `Err("cancelled")`)
 * is tested in `tokenizer/src/lib.rs` `stream_tests::cancelled_encode_stops_and_removes_partial_tmp`.
 */
class TokenizeJobTest {
    @Test
    fun beginClaimsTheJobOnceAndClearsTheLastResult() {
        TokenizeJob.end()
        assertFalse(TokenizeJob.active)
        assertEquals(TokenizeJob.IDLE, TokenizeJob.phase)
        assertTrue(TokenizeJob.begin("input.txt"))
        assertTrue(TokenizeJob.active)
        assertEquals(TokenizeJob.RUNNING, TokenizeJob.phase)
        assertEquals("input.txt", TokenizeJob.label)
        assertEquals(0L, TokenizeJob.bytes)
        assertEquals(0L, TokenizeJob.tokens)
        assertEquals("", TokenizeJob.note)
        assertFalse(TokenizeJob.cancelRequested)
        TokenizeJob.progress(524288L, 123456L)
        // A second job cannot start while the first one is active; it does not change the state.
        assertFalse(TokenizeJob.begin("other.txt"))
        assertEquals("input.txt", TokenizeJob.label)
        assertEquals(524288L, TokenizeJob.bytes)
        assertEquals(123456L, TokenizeJob.tokens)
        TokenizeJob.requestCancel()
        assertTrue(TokenizeJob.cancelRequested)
        TokenizeJob.end(TokenizeJob.DONE, "123456 tokens → input_1.tokens")
        assertFalse(TokenizeJob.active)
        assertFalse(TokenizeJob.cancelRequested)
        assertEquals(TokenizeJob.DONE, TokenizeJob.phase)
        assertEquals("123456 tokens → input_1.tokens", TokenizeJob.note)
        // The next job starts clean: RUNNING, no cancel flag, zero progress, no old note.
        assertTrue(TokenizeJob.begin("second.txt"))
        assertEquals(TokenizeJob.RUNNING, TokenizeJob.phase)
        assertEquals("second.txt", TokenizeJob.label)
        assertEquals(0L, TokenizeJob.bytes)
        assertEquals(0L, TokenizeJob.tokens)
        assertEquals("", TokenizeJob.note)
        assertFalse(TokenizeJob.cancelRequested)
        TokenizeJob.end()
    }

    @Test
    fun cancelRequestNeedsAnActiveJob() {
        TokenizeJob.end()
        assertFalse(TokenizeJob.active)
        TokenizeJob.requestCancel()
        assertFalse("an idle job cannot be cancelled", TokenizeJob.cancelRequested)
        assertTrue(TokenizeJob.begin("x.txt"))
        TokenizeJob.requestCancel()
        assertTrue(TokenizeJob.cancelRequested)
        TokenizeJob.end()
        assertFalse(TokenizeJob.cancelRequested)
    }

    @Test
    fun runningLineShowsProgressAndTheCancelRequest() {
        TokenizeJob.end()
        assertTrue(TokenizeJob.begin("big_cancel.txt"))
        assertEquals("Tokenizing big_cancel.txt: 0 B → 0 tokens", TokenizeJob.runningLine())
        assertEquals("Tokenizing big_cancel.txt: 0 B → 0 tokens", TokenizeJob.statusLine())
        TokenizeJob.progress(1048576L, 480812L)
        assertEquals("Tokenizing big_cancel.txt: 1.0 MB → 480812 tokens", TokenizeJob.runningLine())
        TokenizeJob.requestCancel()
        assertEquals("Tokenizing big_cancel.txt: 1.0 MB → 480812 tokens · cancelling…", TokenizeJob.runningLine())
        assertEquals(TokenizeJob.runningLine(), TokenizeJob.statusLine())
        TokenizeJob.end()
    }

    @Test
    fun statusLineIsEmptyWhenIdleOrCleared() {
        TokenizeJob.end()
        assertEquals("", TokenizeJob.statusLine())
        assertTrue(TokenizeJob.begin("a.txt"))
        TokenizeJob.progress(2048L, 5L)
        TokenizeJob.end(TokenizeJob.DONE, "5 tokens → a_1.tokens")
        assertNotEquals("", TokenizeJob.statusLine())
        // end() with no outcome clears the line (used by the tests; the app always sets an outcome).
        TokenizeJob.end()
        assertEquals("", TokenizeJob.statusLine())
        assertEquals("", TokenizeJob.note)
    }

    @Test
    fun statusLineShowsTheDoneResult() {
        TokenizeJob.end()
        assertTrue(TokenizeJob.begin("input.txt"))
        TokenizeJob.progress(1153433L, 480812L)
        TokenizeJob.end(TokenizeJob.DONE, "480812 tokens → input.txt_86849.tokens · parallel, 4 threads, 4364 ms")
        assertEquals("Tokenized input.txt: 480812 tokens → input.txt_86849.tokens · parallel, 4 threads, 4364 ms",
            TokenizeJob.statusLine())
        // Streaming encoder result (no "parallel, N threads" part).
        assertTrue(TokenizeJob.begin("test.csv"))
        TokenizeJob.progress(9331L, 9331L)
        TokenizeJob.end(TokenizeJob.DONE, "9331 tokens → test.csv_9331.tokens")
        assertEquals("Tokenized test.csv: 9331 tokens → test.csv_9331.tokens", TokenizeJob.statusLine())
    }

    @Test
    fun statusLineShowsCancelledWithTheProgressReached() {
        TokenizeJob.end()
        assertTrue(TokenizeJob.begin("big_cancel.txt"))
        TokenizeJob.progress(4194304L, 1048576L)
        TokenizeJob.requestCancel()
        TokenizeJob.end(TokenizeJob.CANCELLED)
        assertEquals("Tokenization cancelled: big_cancel.txt (4.0 MB read, 1048576 tokens)", TokenizeJob.statusLine())
        // Cancelled before the first progress report: the name only.
        assertTrue(TokenizeJob.begin("x.txt"))
        TokenizeJob.end(TokenizeJob.CANCELLED)
        assertEquals("Tokenization cancelled: x.txt", TokenizeJob.statusLine())
    }

    @Test
    fun statusLineShowsTheFailureText() {
        TokenizeJob.end()
        assertTrue(TokenizeJob.begin("x.txt"))
        TokenizeJob.end(TokenizeJob.FAILED, "open failed: EACCES")
        assertEquals("Tokenization failed: open failed: EACCES", TokenizeJob.statusLine())
        // No error text: the source name tells which file failed.
        assertTrue(TokenizeJob.begin("y.txt"))
        TokenizeJob.end(TokenizeJob.FAILED)
        assertEquals("Tokenization failed: y.txt", TokenizeJob.statusLine())
        TokenizeJob.end()
    }
}
