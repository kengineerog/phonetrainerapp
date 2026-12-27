package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host JVM tests for [versionNewer], the update release comparison (v1.49.6, Rust migration
 * step 4g): the rule moved from `Updates.isNewer` to the Rust core (`appcore/src/netupdate.rs`)
 * through `CoreNative.versionNewer`; these tests check the core through the host library. Pure
 * Kotlin wrapper, no Android calls.
 */
class UpdateVersionTest {
    @Test fun newerReleaseWinsPartByPart() {
        assertTrue(versionNewer("v1.49.6", "1.49.5"))
        assertFalse(versionNewer("v1.49.5", "1.49.5")) // equal is not newer
        assertFalse(versionNewer("v1.49.5", "v1.49.6"))
        assertTrue(versionNewer("1.50.0", "1.49.9"))
        assertTrue(versionNewer("v2.0", "v1.9.9"))
        assertTrue(versionNewer("v1.49.10", "v1.49.9")) // numbers compare, not text
        assertFalse(versionNewer("v1.49.9", "v1.49.10"))
    }

    @Test fun missingOrNonNumericPartsCountAsZero() {
        assertFalse(versionNewer("1.49", "1.49.0")) // a missing part is 0, so 1.49 equals 1.49.0
        assertFalse(versionNewer("1.49.0", "1.49"))
        assertTrue(versionNewer("1.49.0.1", "1.49"))
        assertTrue(versionNewer("1.2.1", "1.2.x"))
        assertFalse(versionNewer("1.2.x", "1.2.0"))
        assertFalse(versionNewer("1.2.x", "1.2.1"))
        assertTrue(versionNewer("1.2.3", ""))
        assertFalse(versionNewer("", ""))
        assertFalse(versionNewer("", "0.0.0"))
        assertFalse(versionNewer("2147483648.1", "1.0")) // above Int.MAX_VALUE: part 0, like toIntOrNull
        assertTrue(versionNewer("2147483647.0", "1.0")) // Int.MAX_VALUE itself still parses
        assertFalse(versionNewer("1.-1", "1.0")) // text before the '-' is only "1.": parts 1, 0
        assertTrue(versionNewer("1.2.3", "1.2.2.9"))
    }

    @Test fun prefixesSuffixesAndSpacesAreHandled() {
        assertTrue(versionNewer("V2.0", "1.0"))
        assertTrue(versionNewer("vV2.0", "1.0")) // one v, then one V, like removePrefix twice
        assertTrue(versionNewer("  v1.10  ", "1.9")) // trimmed
        assertFalse(versionNewer("1.49.5-rc1", "1.49.5")) // pre-release text is cut
        assertTrue(versionNewer("1.49.5-rc1", "1.49.4"))
        assertFalse(versionNewer("1.49.5+build.7", "1.49.5")) // build metadata is cut
        assertFalse(versionNewer("1.49.5+9", "1.49.5.1")) // "+9" is not a part
        assertFalse(versionNewer("1.49.5", "1.49.5-rc9"))
        assertTrue(versionNewer("1.50-rc1", "1.49.9+build"))
        assertFalse(versionNewer("v1.49.5-rc1+build", "1.49.5"))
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
