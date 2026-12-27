package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Host JVM tests for the cached update APK rule ([cachedApkHit], [cachedApkVerified], v1.49.7):
 * the reuse decision moved out of `Updates.check` into pure functions, and the hash comes from
 * the Rust core (`CoreNative.sha256File`, v1.49.6). Pure Kotlin plus the host Rust library; no
 * Android calls.
 */
class UpdateCacheTest {
    private val sha = "76c41e1ace489bd4ec5599259ff6a4a1c8e5af30195cb1b2c098220417fee408"

    @Test fun sizeAndDigestMatchIsAReusableDownload() {
        assertEquals(2, cachedApkHit(12545861L, 12545861L, sha, sha))
        assertEquals(2, cachedApkHit(12545861L, 12545861L, sha.uppercase(), sha)) // hex case is ignored
        assertEquals(2, cachedApkHit(12545861L, 0L, sha, sha)) // unknown asset size: the digest decides
    }

    @Test fun sizeMismatchOrOtherDigestIsAMiss() {
        assertEquals(0, cachedApkHit(12545860L, 12545861L, sha, sha)) // wrong size
        assertEquals(0, cachedApkHit(12545861L, 12545861L, "00" + sha.substring(2), sha)) // other digest
    }

    @Test fun unreadableOrMissingHashIsAMissWhenTheReleaseListsADigest() {
        assertEquals(0, cachedApkHit(12545861L, 12545861L, null, sha))
        assertEquals(0, cachedApkHit(12545861L, 12545861L, "", sha))
    }

    @Test fun noReleaseDigestNeedsOnlyASizeMatch() {
        assertEquals(1, cachedApkHit(100L, 100L, null, ""))
        assertEquals(1, cachedApkHit(100L, 0L, null, "")) // unknown asset size
        assertEquals(0, cachedApkHit(100L, 99L, null, ""))
        assertEquals(0, cachedApkHit(0L, 100L, sha, "")) // no cached file
        assertEquals(0, cachedApkHit(-1L, 100L, sha, ""))
    }

    @Test fun verifiedTextFollowsTheHit() {
        assertEquals("SHA-256 verified", cachedApkVerified(2))
        assertEquals("size verified", cachedApkVerified(1))
        assertEquals("", cachedApkVerified(0))
    }

    @Test fun coreHashOfACachedFileFeedsTheDecision() {
        val f = File.createTempFile("ima-update-", ".apk")
        try {
            f.writeBytes(ByteArray(4096) { (it * 31 + 7).toByte() })
            val h = CoreNative.sha256File(f.absolutePath)
            assertTrue(h.ok)
            assertEquals(64, h.sha256.length)
            assertEquals(2, cachedApkHit(f.length(), f.length(), h.sha256, h.sha256))
            val other = (if (h.sha256[0] == '0') "1" else "0") + h.sha256.substring(1)
            assertEquals(0, cachedApkHit(f.length(), f.length(), h.sha256, other))
            assertFalse(CoreNative.sha256File(File(f.parentFile, f.name + ".missing").absolutePath).ok)
        } finally {
            f.delete()
        }
    }
}
