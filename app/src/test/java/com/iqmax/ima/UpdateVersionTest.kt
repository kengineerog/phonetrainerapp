package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host JVM tests for [versionNewer], the update release comparison (v1.49.6, Rust migration
 * step 4g): the rule moved from `Updates.isNewer` to the Rust core (`appcore/src/netupdate.rs`)
 * through `CoreNative.versionNewer`; these tests check the core through the host library. Pure
 * Kotlin wrapper, no Android calls. Since v1.49.8 the first three tests keep a short smoke set
 * (the full cases are in the Rust tests of `netupdate.rs`) and the parity test also compares a
 * list of multi-digit pairs, not only single BMP characters.
 */
class UpdateVersionTest {
    @Test fun newerReleaseWinsPartByPart() {
        assertTrue(versionNewer("v1.49.6", "1.49.5"))
        assertFalse(versionNewer("v1.49.5", "1.49.5")) // equal is not newer
        assertTrue(versionNewer("v1.49.10", "v1.49.9")) // numbers compare, not text
        assertFalse(versionNewer("v1.49.9", "v1.49.10"))
        assertTrue(versionNewer("v2.0", "v1.9.9"))
    }

    @Test fun missingOrNonNumericPartsCountAsZero() {
        assertFalse(versionNewer("1.49", "1.49.0")) // a missing part is 0, so 1.49 equals 1.49.0
        assertTrue(versionNewer("1.2.1", "1.2.x"))
        assertFalse(versionNewer("2147483648.1", "1.0")) // above Int.MAX_VALUE: part 0, like toIntOrNull
        assertTrue(versionNewer("2147483647.0", "1.0")) // Int.MAX_VALUE itself still parses
        assertTrue(versionNewer("1.2.3", "1.2.2.9"))
    }

    @Test fun prefixesSuffixesAndSpacesAreHandled() {
        assertTrue(versionNewer("vV2.0", "1.0")) // one v, then one V, like removePrefix twice
        assertTrue(versionNewer("  v1.10  ", "1.9")) // trimmed
        assertFalse(versionNewer("1.49.5-rc1", "1.49.5")) // pre-release text is cut
        assertFalse(versionNewer("1.49.5+build.7", "1.49.5")) // build metadata is cut
        assertTrue(versionNewer("1.50-rc1", "1.49.9+build"))
    }

    @Test fun trimMatchesKotlinStringTrimForEveryBmpChar() {
        // Kotlin String.trim() trims Char.isWhitespace() (Character.isWhitespace || isSpaceChar):
        // 28 characters (U+0009..U+000D, U+001C..U+001F, U+0020, U+00A0, U+1680, U+2000..U+200A,
        // U+2028, U+2029, U+202F, U+205F, U+3000). The core rule must agree for every BMP character
        // both before and after the numbers; U+0085, U+180E and U+FEFF are kept, like Kotlin.
        val bad = StringBuilder()
        var n = 0
        for (c in 0..0xFFFF) {
            val ch = c.toChar()
            for ((remote, local) in listOf("${ch}2.0" to "1.5", "1.6$ch" to "1.5")) {
                val want = isNewerReference(remote, local)
                val got = versionNewer(remote, local)
                if (want != got) {
                    n++
                    if (bad.length < 240) bad.append(String.format(" U+%04X (core=%s kotlin=%s)", c, got, want))
                }
            }
        }
        assertEquals("characters where the core and Kotlin trim() differ:$bad", 0, n)
    }

    @Test fun multiDigitInputsMatchKotlinToIntOrNull() {
        // Pairs that exercise toIntOrNull() beyond one character: Int range edges, leading zeros,
        // signs, Unicode Nd digits, empty and dotted parts.
        val pairs = listOf(
            "2147483648.1" to "1.0", "2147483647.0" to "1.0", "-2147483648.0" to "1.0",
            "999999999999999999999999999999.0" to "2147483647.0", "0001.0002" to "1.2",
            "1.2.3" to "1.2.2.9", "1.49" to "1.49.0", "1.49.0" to "1.49",
            "\u0661\u0662.0" to "11.9", "\uFF11.\uFF10" to "1.0", "1.0" to "\u0661.\u0660",
            "\u0968.0" to "1.5", "\u0CED.0" to "6.9", "1.\uD835\uDFCF" to "1.0",
            "0x10.0" to "1.0", "1.-1" to "1.0", "+1.2" to "1.2", "1.2" to "+1.2",
            "1..2" to "1.0", "-1.0" to "0.5", "v.1" to "0", "vv1.0" to "0.5"
        )
        for ((remote, local) in pairs) {
            assertEquals("pair [$remote] vs [$local]", isNewerReference(remote, local), versionNewer(remote, local))
        }
    }

    /** The replaced Kotlin rule (`Updates.isNewer` before v1.49.6), used as the parity reference. */
    private fun isNewerReference(remote: String, local: String): Boolean {
        fun parts(s: String) = s.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+').split('.').map { it.toIntOrNull() ?: 0 }
        val a = parts(remote)
        val b = parts(local)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    @Test fun networkErrorKindsThroughTheCore() {
        // The core owns the network message (kinds 1..3); the Kotlin NetErrorTest checks the exception mapping.
        assertEquals(NetError.TEXT, CoreNative.netError(1, "Unable to resolve host huggingface.co"))
        assertEquals(NetError.TEXT, CoreNative.netError(2, "Connection refused"))
        assertEquals(NetError.TEXT, CoreNative.netError(3, "timeout"))
        assertEquals("disk full", CoreNative.netError(0, "disk full"))
        assertEquals("HTTP 404", CoreNative.netError(4, "HTTP 404"))
        assertEquals("", CoreNative.netError(-1, ""))
    }
}
