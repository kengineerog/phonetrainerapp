package com.iqmax.ima

/**
 * Reuse decision for a cached update APK (v1.49.7; moved out of `Updates.check` so host tests can
 * call it; the hash itself comes from the Rust core `CoreNative.sha256File`, v1.49.6). Since
 * v1.49.8 the hit codes have names ([CACHE_MISS], [CACHE_SIZE_VERIFIED],
 * [CACHE_SHA256_VERIFIED]) and [cachedApkNeedsHash] owns the "is the hash needed" rule, so
 * `Updates.check` no longer repeats the size rule of [cachedApkHit].
 *
 * `cachedApkHit` returns [CACHE_SHA256_VERIFIED] when the cached file size and its SHA-256 match
 * the release asset, [CACHE_SIZE_VERIFIED] when only the size can be checked (the release lists
 * no digest), and [CACHE_MISS] when a new download is needed.
 *
 * Rules: an empty or non-positive [cachedSize] is a miss; a known [assetSize] (above 0) must
 * equal [cachedSize]; when the release lists a digest ([assetSha] not empty) the cached hash
 * [cachedSha] must be known and equal (hex digits compare without case); with no release digest
 * a size match is enough, so the hash is not needed.
 */

/** Hit code: no usable cached APK; a new download is needed. */
const val CACHE_MISS = 0

/** Hit code: the cached APK has the release asset's size and the release lists no digest. */
const val CACHE_SIZE_VERIFIED = 1

/** Hit code: the cached APK matches the release asset's size and SHA-256. */
const val CACHE_SHA256_VERIFIED = 2

fun cachedApkHit(cachedSize: Long, assetSize: Long, cachedSha: String?, assetSha: String): Int {
    if (cachedSize <= 0L) return CACHE_MISS
    if (assetSize > 0L && cachedSize != assetSize) return CACHE_MISS
    if (assetSha.isEmpty()) return CACHE_SIZE_VERIFIED
    if (cachedSha.isNullOrEmpty()) return CACHE_MISS
    return if (cachedSha.equals(assetSha, ignoreCase = true)) CACHE_SHA256_VERIFIED else CACHE_MISS
}

/**
 * True when [cachedApkHit] can return [CACHE_SHA256_VERIFIED] or a digest miss for this cached
 * file: the release lists a digest ([assetSha] not empty) and the cached size is usable (above
 * 0, and equal to a known [assetSize]). `Updates.check` reads the cached hash only then: with no
 * release digest, no cached file or a size mismatch the hash cannot change the decision.
 */
fun cachedApkNeedsHash(cachedSize: Long, assetSize: Long, assetSha: String): Boolean =
    assetSha.isNotEmpty() && cachedSize > 0L && (assetSize <= 0L || cachedSize == assetSize)

/** Text for a [cachedApkHit] value: `SHA-256 verified` (2), `size verified` (1), empty for a miss. */
fun cachedApkVerified(hit: Int): String = when (hit) {
    CACHE_SHA256_VERIFIED -> "SHA-256 verified"
    CACHE_SIZE_VERIFIED -> "size verified"
    else -> ""
}
