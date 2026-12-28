package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host tests of the "Delete stream…" rules [TokenStreams] (v1.49.22): when the button is
 * disabled, which selection follows a delete, and the dialog and toast texts. The file delete,
 * the dialog and the spinner are in TrainingScreen (device-tested on the emulator). No native
 * code is loaded.
 */
class TokenStreamsTest {
    @Test
    fun disabledReasonIsNullOnlyWhenIdleWithAStream() {
        assertNull(TokenStreams.disabledReason(tokenizing = false, training = false, hasStream = true))
    }

    @Test
    fun disabledReasonNamesTheTokenizationJobFirst() {
        // A job and a training run at once: the card names the tokenization job (same card).
        val r = TokenStreams.disabledReason(tokenizing = true, training = true, hasStream = false)
        assertEquals("Tokenization is running: wait for it to end", r)
        assertEquals("Tokenization is running: wait for it to end",
            TokenStreams.disabledReason(tokenizing = true, training = false, hasStream = true))
    }

    @Test
    fun disabledReasonBlocksWhileTrainingRuns() {
        assertEquals("Training is running: stop it before deleting a stream",
            TokenStreams.disabledReason(tokenizing = false, training = true, hasStream = true))
    }

    @Test
    fun disabledReasonWithoutAStream() {
        assertEquals("No token stream selected",
            TokenStreams.disabledReason(tokenizing = false, training = false, hasStream = false))
    }

    @Test
    fun onlyInternalStreamsAreDeletable() {
        assertNull(TokenStreams.notDeletableReason(internal = true))
        val r = TokenStreams.notDeletableReason(internal = false)
        assertEquals("Only internal streams can be deleted here: remove microSD and SAF streams in your file manager", r)
        assertTrue(r!!.startsWith("Only internal streams"))
    }

    @Test
    fun nextKeyAfterDeleteTakesTheNextOlderStream() {
        val keys = listOf("a.tokens", "b.tokens", "c.tokens")
        assertEquals("c.tokens", TokenStreams.nextKeyAfterDelete(keys, 1))
        // The newest stream deleted: the next older one is first in the list.
        assertEquals("b.tokens", TokenStreams.nextKeyAfterDelete(keys, 0))
    }

    @Test
    fun nextKeyAfterDeleteFallsBackToTheNewerStreamForTheOldest() {
        assertEquals("b.tokens", TokenStreams.nextKeyAfterDelete(listOf("a.tokens", "b.tokens", "c.tokens"), 2))
        assertEquals("a.tokens", TokenStreams.nextKeyAfterDelete(listOf("a.tokens", "b.tokens"), 1))
    }

    @Test
    fun nextKeyAfterDeleteIsNullWhenNoStreamRemainsOrThePositionIsInvalid() {
        assertNull(TokenStreams.nextKeyAfterDelete(listOf("only.tokens"), 0))
        assertNull(TokenStreams.nextKeyAfterDelete(emptyList(), 0))
        assertNull(TokenStreams.nextKeyAfterDelete(listOf("a.tokens", "b.tokens"), -1))
        assertNull(TokenStreams.nextKeyAfterDelete(listOf("a.tokens", "b.tokens"), 2))
    }

    @Test
    fun deleteMessageNamesTheStreamTheSizeAndBothConsequences() {
        val m = TokenStreams.deleteMessage("big_cancel.txt_2317.tokens", "44.0 MB")
        assertEquals("Delete big_cancel.txt_2317.tokens (44.0 MB)?\n\n" +
            "This removes the internal token stream file permanently.\n" +
            "A continued run from a checkpoint that recorded this stream is refused with a clear error.", m)
        assertTrue(m.contains("permanently"))
        assertFalse(m.contains("microSD"))
    }

    @Test
    fun deletedNoteNamesTheStream() {
        assertEquals("Deleted token stream input.txt_29528.tokens", TokenStreams.deletedNote("input.txt_29528.tokens"))
    }
}
