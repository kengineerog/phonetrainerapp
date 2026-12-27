package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Host JVM tests for the cached update APK rule ([cachedApkHit], [cachedApkNeedsHash],
 * [cachedApkDecision], [cachedApkVerified], v1.49.7; named hit codes and `cachedApkNeedsHash`
 * since v1.49.8; `cachedApkDecision` with the lazy hash since v1.49.9): the reuse decision moved
 * out of `Updates.check` into pure functions, and the hash comes from the Rust core
 * (`CoreNative.sha256File`, v1.49.6). Pure Kotlin plus the host Rust library; no Android calls.
 */
class UpdateCacheTest {
    private val sha = "76c41e1ace489bd4ec5599259ff6a4a1c8e5af30195cb1b2c098220417fee408"

    @Test fun sizeAndDigestMatchIsAReusableDownload() {
        assertEquals(CACHE_SHA256_VERIFIED, cachedApkHit(12545861L, 12545861L, sha, sha))
        assertEquals(CACHE_SHA256_VERIFIED, cachedApkHit(12545861L, 12545861L, sha.uppercase(), sha)) // hex case is ignored
        assertEquals(CACHE_SHA256_VERIFIED, cachedApkHit(12545861L, 0L, sha, sha)) // unknown asset size: the digest decides
    }

    @Test fun sizeMismatchOrOtherDigestIsAMiss() {
        assertEquals(CACHE_MISS, cachedApkHit(12545860L, 12545861L, sha, sha)) // wrong size
        assertEquals(CACHE_MISS, cachedApkHit(12545861L, 12545861L, "00" + sha.substring(2), sha)) // other digest
    }

    @Test fun unreadableOrMissingHashIsAMissWhenTheReleaseListsADigest() {
        assertEquals(CACHE_MISS, cachedApkHit(12545861L, 12545861L, null, sha))
        assertEquals(CACHE_MISS, cachedApkHit(12545861L, 12545861L, "", sha))
    }

    @Test fun noReleaseDigestNeedsOnlyASizeMatch() {
        assertEquals(CACHE_SIZE_VERIFIED, cachedApkHit(100L, 100L, null, ""))
        assertEquals(CACHE_SIZE_VERIFIED, cachedApkHit(100L, 0L, null, "")) // unknown asset size
        assertEquals(CACHE_MISS, cachedApkHit(100L, 99L, null, ""))
        assertEquals(CACHE_MISS, cachedApkHit(0L, 100L, sha, "")) // no cached file
        assertEquals(CACHE_MISS, cachedApkHit(-1L, 100L, sha, ""))
    }

    @Test fun verifiedTextFollowsTheHit() {
        assertEquals(0, CACHE_MISS)
        assertEquals(1, CACHE_SIZE_VERIFIED)
        assertEquals(2, CACHE_SHA256_VERIFIED)
        assertEquals("SHA-256 verified", cachedApkVerified(CACHE_SHA256_VERIFIED))
        assertEquals("size verified", cachedApkVerified(CACHE_SIZE_VERIFIED))
        assertEquals("", cachedApkVerified(CACHE_MISS))
        assertEquals("", cachedApkVerified(7))
    }

    @Test fun hashIsNeededOnlyWhenTheDigestCanDecide() {
        assertTrue(cachedApkNeedsHash(12545861L, 12545861L, sha)) // size matches, digest listed
        assertTrue(cachedApkNeedsHash(12545861L, 0L, sha)) // unknown asset size: the digest decides
        assertFalse(cachedApkNeedsHash(12545861L, 12545861L, "")) // no release digest: size is enough
        assertFalse(cachedApkNeedsHash(0L, 12545861L, sha)) // no cached file
        assertFalse(cachedApkNeedsHash(-1L, 0L, sha))
        assertFalse(cachedApkNeedsHash(12545860L, 12545861L, sha)) // size mismatch: a miss without a hash
        // When a hash is needed, the decision is SHA-256 verified or a miss; otherwise it never is.
        for (size in listOf(0L, 99L, 100L)) {
            for (asset in listOf(0L, 100L)) {
                if (cachedApkNeedsHash(size, asset, sha)) {
                    assertTrue(cachedApkHit(size, asset, sha, sha) == CACHE_SHA256_VERIFIED)
                    assertEquals(CACHE_MISS, cachedApkHit(size, asset, "00" + sha.substring(2), sha))
                } else {
                    assertTrue(cachedApkHit(size, asset, sha, sha) != CACHE_SHA256_VERIFIED)
                }
            }
        }
    }

    @Test fun decisionHashesOnlyWhenTheHashCanDecide() {
        var calls = 0
        val counting = { calls++; sha }
        assertEquals(CACHE_SHA256_VERIFIED, cachedApkDecision(12545861L, 12545861L, sha, counting)) // size matches, digest listed
        assertEquals(1, calls)
        calls = 0
        assertEquals(CACHE_MISS, cachedApkDecision(12545860L, 12545861L, sha, counting)) // wrong size: miss without a hash
        assertEquals(CACHE_MISS, cachedApkDecision(0L, 12545861L, sha, counting)) // no cached file
        assertEquals(CACHE_MISS, cachedApkDecision(-1L, 0L, sha, counting))
        assertEquals(0, calls)
        assertEquals(CACHE_SIZE_VERIFIED, cachedApkDecision(100L, 100L, "", counting)) // no release digest: size is enough
        assertEquals(0, calls)
        assertEquals(CACHE_SHA256_VERIFIED, cachedApkDecision(100L, 0L, sha, counting)) // unknown asset size: the digest decides
        assertEquals(1, calls)
    }

    @Test fun decisionFollowsTheHashOutcome() {
        // Explicit expected codes: cached size, asset size, release digest, hash the core would return,
        // number of hash readings, expected hit code.
        fun check(size: Long, asset: Long, digest: String, hash: String?, calls: Int, want: Int) {
            var n = 0
            assertEquals(want, cachedApkDecision(size, asset, digest) { n++; hash })
            assertEquals("hash readings for size $size, asset $asset, digest '$digest'", calls, n)
        }
        check(100L, 100L, "", null, 0, CACHE_SIZE_VERIFIED) // no release digest: the size is enough
        check(100L, 0L, "", null, 0, CACHE_SIZE_VERIFIED) // unknown asset size, no digest
        check(100L, 100L, sha, sha, 1, CACHE_SHA256_VERIFIED)
        check(100L, 0L, sha, sha, 1, CACHE_SHA256_VERIFIED) // unknown asset size: the digest decides
        check(100L, 100L, sha, sha.uppercase(), 1, CACHE_SHA256_VERIFIED) // hex case is ignored
        check(100L, 100L, sha, null, 1, CACHE_MISS) // unreadable cache (null hash)
        check(100L, 100L, sha, "", 1, CACHE_MISS) // empty hash
        check(100L, 100L, sha, "00" + sha.substring(2), 1, CACHE_MISS) // other digest
        check(100L, 0L, "f".repeat(64), null, 1, CACHE_MISS) // unknown asset size, unreadable cache
        check(99L, 100L, sha, sha, 0, CACHE_MISS) // wrong size: miss without reading the hash
        check(0L, 100L, sha, sha, 0, CACHE_MISS) // no cached file
        check(-1L, 0L, sha, sha, 0, CACHE_MISS)
    }

    @Test fun coreHashOfACachedFileFeedsTheDecision() {
        val f = File.createTempFile("ima-update-", ".apk")
        try {
            f.writeBytes(ByteArray(4096) { (it * 31 + 7).toByte() })
            val h = CoreNative.sha256File(f.absolutePath)
            assertTrue(h.ok)
            assertEquals(64, h.sha256.length)
            assertTrue(cachedApkNeedsHash(f.length(), f.length(), h.sha256))
            assertEquals(CACHE_SHA256_VERIFIED, cachedApkHit(f.length(), f.length(), h.sha256, h.sha256))
            val other = (if (h.sha256[0] == '0') "1" else "0") + h.sha256.substring(1)
            assertEquals(CACHE_MISS, cachedApkHit(f.length(), f.length(), h.sha256, other))
            assertFalse(CoreNative.sha256File(File(f.parentFile, f.name + ".missing").absolutePath).ok)
        } finally {
            f.delete()
        }
    }
}
