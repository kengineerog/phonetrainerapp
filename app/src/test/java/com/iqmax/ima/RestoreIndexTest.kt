package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host JVM tests for [restoreIndex] (v1.29.1): the spinner index rule used by the Training,
 * Vocabulary and Experiments file pickers after a rebuild or a Rescan. Pure Kotlin, no Android
 * calls.
 */
class RestoreIndexTest {
    private val items = listOf("a.tokens", "b.tokens", "c.tokens")
    private fun idx(prevKey: String?, prevPos: Int, list: List<String> = items) = restoreIndex(list, { it }, prevKey, prevPos)

    @Test fun storedKeyWinsWhenItIsStillListed() {
        assertEquals(2, idx("c.tokens", 0))   // first item shown, saved key c
        assertEquals(1, idx("b.tokens", 2))   // the saved key wins over the previous position
        assertEquals(0, idx("a.tokens", 6))
    }

    @Test fun deletedKeyFallsBackToPreviousPositionClamped() {
        assertEquals(1, idx("gone.tokens", 1))   // same position in the new list
        assertEquals(2, idx("gone.tokens", 9))   // clamped to the last item
        assertEquals(0, idx("gone.tokens", -5))  // clamped to the first item
        assertEquals(0, idx("gone.tokens", 0))   // a rebuild passes 0: the first item
        assertEquals(0, idx(null, 0))
        assertEquals(2, idx(null, 2))
    }

    @Test fun shorterListClampsTheKeyMatchAndTheFallback() {
        assertEquals(1, idx("b.tokens", 0, listOf("x.tokens", "b.tokens")))
        assertEquals(1, idx("c.tokens", 5, listOf("x.tokens", "b.tokens")))
    }

    @Test fun emptyListGivesZero() {
        assertEquals(0, restoreIndex(emptyList<String>(), { it }, "a.tokens", 3))
    }
}
