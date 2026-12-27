package com.iqmax.ima

/**
 * Reuse decision for a cached update APK (v1.49.7; moved out of `Updates.check` so host tests can
 * call it; the hash itself comes from the Rust core `CoreNative.sha256File`, v1.49.6).
 *
 * Returns 2 when the cached file size and its SHA-256 match the release asset, 1 when only the
 * size can be checked (the release lists no digest), and 0 for a cache miss (a new download is
 * needed).
 *
 * Rules: an empty or non-positive [cachedSize] is a miss; a known [assetSize] (above 0) must
 * equal [cachedSize]; when the release lists a digest ([assetSha] not empty) the cached hash
 * [cachedSha] must be known and equal (hex digits compare without case); with no release digest
 * a size match is enough, so the hash is not needed.
 */
fun cachedApkHit(cachedSize: Long, assetSize: Long, cachedSha: String?, assetSha: String): Int {
    if (cachedSize <= 0L) return 0
    if (assetSize > 0L && cachedSize != assetSize) return 0
    if (assetSha.isEmpty()) return 1
    if (cachedSha.isNullOrEmpty()) return 0
    return if (cachedSha.equals(assetSha, ignoreCase = true)) 2 else 0
}

/** Text for a [cachedApkHit] value: `SHA-256 verified` (2), `size verified` (1), empty for a miss. */
fun cachedApkVerified(hit: Int): String = when (hit) {
    2 -> "SHA-256 verified"
    1 -> "size verified"
    else -> ""
}
