package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host tests of the Training-tab tokenization job state [TokenizeJob] (v1.49.15): one job at a
 * time, progress values, the cancel request and the state-line note. No native code is loaded.
 * The encoder side of cancel (progress callback returns false, `.tmp` removed, `Err("cancelled")`)
 * is tested in `tokenizer/src/lib.rs` `stream_tests::cancelled_encode_stops_and_removes_partial_tmp`.
 */
class TokenizeJobTest {
    @Test
    fun beginClaimsTheJobOnceAndEndReleasesIt() {
        TokenizeJob.end("")
        assertFalse(TokenizeJob.active)
        assertTrue(TokenizeJob.begin("input.txt"))
        assertTrue(TokenizeJob.active)
        assertEquals("input.txt", TokenizeJob.label)
        assertEquals(0L, TokenizeJob.bytes)
        assertEquals(0L, TokenizeJob.tokens)
        assertFalse(TokenizeJob.cancelRequested)
        // A second job cannot start while the first one is active; it does not change the state.
        assertFalse(TokenizeJob.begin("other.txt"))
        assertEquals("input.txt", TokenizeJob.label)
        TokenizeJob.progress(524288L, 123456L)
        assertEquals(524288L, TokenizeJob.bytes)
        assertEquals(123456L, TokenizeJob.tokens)
        TokenizeJob.requestCancel()
        assertTrue(TokenizeJob.cancelRequested)
        TokenizeJob.end(" · tokenized 123456 tokens")
        assertFalse(TokenizeJob.active)
        assertFalse(TokenizeJob.cancelRequested)
        assertEquals(" · tokenized 123456 tokens", TokenizeJob.lastNote)
        // The next job starts clean: no cancel flag, zero progress.
        assertTrue(TokenizeJob.begin("second.txt"))
        assertEquals("second.txt", TokenizeJob.label)
        assertEquals(0L, TokenizeJob.bytes)
        assertEquals(0L, TokenizeJob.tokens)
        assertFalse(TokenizeJob.cancelRequested)
        TokenizeJob.end(null)
    }

    @Test
    fun endWithoutNoteKeepsThePreviousNote() {
        TokenizeJob.end("")
        assertTrue(TokenizeJob.begin("a.txt"))
        TokenizeJob.end(" · tokenized 10 tokens")
        assertEquals(" · tokenized 10 tokens", TokenizeJob.lastNote)
        assertTrue(TokenizeJob.begin("b.txt"))
        TokenizeJob.end(" · tokenization cancelled")
        assertEquals(" · tokenization cancelled", TokenizeJob.lastNote)
        assertTrue(TokenizeJob.begin("c.txt"))
        TokenizeJob.end()
        assertEquals(" · tokenization cancelled", TokenizeJob.lastNote)
        assertFalse(TokenizeJob.active)
        TokenizeJob.end("")
    }

    @Test
    fun cancelRequestNeedsAnActiveJob() {
        TokenizeJob.end("")
        assertFalse(TokenizeJob.active)
        TokenizeJob.requestCancel()
        assertFalse("an idle job cannot be cancelled", TokenizeJob.cancelRequested)
        assertTrue(TokenizeJob.begin("x.txt"))
        TokenizeJob.requestCancel()
        assertTrue(TokenizeJob.cancelRequested)
        TokenizeJob.end("")
        assertFalse(TokenizeJob.cancelRequested)
    }

    @Test
    fun cancelledErrorTextIsSharedWithTheRustEncoder() {
        assertEquals("cancelled", Tokenizer.CANCELLED)
    }
}
