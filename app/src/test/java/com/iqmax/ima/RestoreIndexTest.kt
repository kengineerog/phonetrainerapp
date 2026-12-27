package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host JVM tests for [restoreIndex]: the spinner index rule used by the Training, Vocabulary
 * and Experiments file pickers after a rebuild or a Rescan. The 4 v1.29.1 tests are unchanged;
 * since v1.44.0 the rule runs in the Rust core (`appcore/src/restoreindex.rs`) through the host
 * library, so these tests check the core. Pure Kotlin wrapper, no Android calls.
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

    // ---- v1.44.0: edges through the core ----

    @Test fun duplicateAndEmptyKeysPickTheFirstMatch() {
        val dup = listOf("x", "b", "b", "c")
        assertEquals(1, idx("b", 0, dup))          // first of two equal keys, as indexOfFirst
        assertEquals(0, idx("x", 3, dup))
        val empty = listOf("", "a")
        assertEquals(0, idx("", 1, empty))         // an empty stored key matches an empty key
        assertEquals(1, idx(null, 1, empty))       // a null stored key never searches
    }

    @Test fun extremePositionsAndSingleItemListsStayInRange() {
        assertEquals(2, idx("gone.tokens", Int.MAX_VALUE))
        assertEquals(0, idx("gone.tokens", Int.MIN_VALUE))
        val one = listOf("only.tokens")
        assertEquals(0, idx("gone.tokens", 5, one))
        assertEquals(0, idx("only.tokens", 5, one))
        assertEquals(0, restoreIndex(emptyList<String>(), { it }, null, Int.MIN_VALUE))
    }

    @Test fun keysMatchExactlyAcrossUnicodeCaseAndDigits() {
        val list = listOf("café", "😀", "数据", "01", "1")
        assertEquals(1, idx("😀", 0, list))
        assertEquals(2, idx("CAFÉ", 2, list))      // exact match only: case matters
        assertEquals(4, idx("1", 0, list))
        assertEquals(3, idx("01", 4, list))
        val many = (0 until 120).map { "file-%03d.tokens".format(it) }
        assertEquals(119, idx("file-119.tokens", 0, many))
        assertEquals(119, idx("file-999.tokens", 500, many))
        // The key function is applied to the items, not to their text form.
        val picks = listOf(Pair("A", 1), Pair("B", 2), Pair("C", 3))
        assertEquals(1, restoreIndex(picks, { "pick-" + it.first }, "pick-B", 0))
        assertEquals(2, restoreIndex(picks, { "pick-" + it.first }, "pick-Z", 7))
    }
}
