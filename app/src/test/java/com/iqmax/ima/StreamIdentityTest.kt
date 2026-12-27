package com.iqmax.ima

import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

/**
 * Host JVM tests for [StreamIdentity]: the checkpoint sidecar `stream.json` (JSON text, parse,
 * write, read) and the SHA-256 identity of a stream file or stream. Each test uses a fresh
 * temporary directory, so no Android Context and no engine library is needed:
 * `gradlew --no-daemon testDebugUnitTest`.
 */
class StreamIdentityTest {
    private lateinit var dir: File

    /** SHA-256 of the 16 ASCII bytes "0123456789abcdef" (four 4-byte token ids). */
    private val sha16 = "9f9f5111f7b27a781f1f1ddde5ebc2dd2b796bfc7365c9c28b548e564176929f"

    @Before fun makeDir() {
        dir = Files.createTempDirectory("ima_stream_").toFile()
    }

    @After fun removeDir() {
        dir.walkBottomUp().forEach { it.delete() }
    }

    @Test fun toJsonAndParseRoundTrip() {
        val id = StreamIdentity("auto_1225_144823.tokens", 16L, sha16)
        assertEquals(4L, id.tokens)
        assertEquals("auto_1225_144823.tokens · 9f9f5111f7b2…", id.short())
        // One JSON object with version, name, bytes, tokens and sha256 (key order is not fixed).
        val o = JSONObject(id.toJson())
        assertEquals(1, o.getInt("version"))
        assertEquals("auto_1225_144823.tokens", o.getString("name"))
        assertEquals(16L, o.getLong("bytes"))
        assertEquals(4L, o.getLong("tokens"))
        assertEquals(sha16, o.getString("sha256"))
        assertEquals(5, o.length())
        assertEquals(id, StreamIdentity.parse(id.toJson()))
    }

    @Test fun parseRejectsInvalidSidecars() {
        val good = StreamIdentity("s.tokens", 16L, sha16).toJson()
        assertEquals("s.tokens", StreamIdentity.parse(good)!!.name)
        fun edit(block: (JSONObject) -> Unit): String = JSONObject(good).let { block(it); it.toString() }
        // Not JSON, or JSON that is not an object with version 1.
        assertNull(StreamIdentity.parse(""))
        assertNull(StreamIdentity.parse("not json"))
        assertNull(StreamIdentity.parse("[]"))
        assertNull(StreamIdentity.parse(edit { it.put("version", 2) }))
        assertNull(StreamIdentity.parse(edit { it.put("version", 0) }))
        assertNull(StreamIdentity.parse(edit { it.remove("version") }))
        // Name must be non-empty and not too long.
        assertNull(StreamIdentity.parse(edit { it.remove("name") }))
        assertNull(StreamIdentity.parse(edit { it.put("name", "") }))
        assertNull(StreamIdentity.parse(edit { it.put("name", "x".repeat(201)) }))
        assertEquals("x".repeat(200), StreamIdentity.parse(edit { it.put("name", "x".repeat(200)) })!!.name)
        // Bytes must be non-negative and tokens must equal bytes / 4.
        assertNull(StreamIdentity.parse(edit { it.put("bytes", -4); it.put("tokens", -1) }))
        assertNull(StreamIdentity.parse(edit { it.put("bytes", -1) }))
        assertNull(StreamIdentity.parse(edit { it.put("tokens", 5) }))
        assertNull(StreamIdentity.parse(edit { it.remove("tokens") }))
        // 20 bytes with 4 tokens is a mismatch (20 / 4 = 5); 17 bytes with 4 tokens is valid (integer division).
        assertNull(StreamIdentity.parse(edit { it.put("bytes", 20) }))
        assertEquals(4L, StreamIdentity.parse(edit { it.put("bytes", 17) })!!.tokens)
        // SHA-256 must be 64 lowercase hex digits.
        assertNull(StreamIdentity.parse(edit { it.put("sha256", sha16.uppercase()) }))
        assertNull(StreamIdentity.parse(edit { it.put("sha256", sha16.dropLast(1)) }))
        assertNull(StreamIdentity.parse(edit { it.put("sha256", "") }))
        assertNull(StreamIdentity.parse(edit { it.remove("sha256") }))
    }

    @Test fun oddFieldTypesFollowTheCoreRules() {
        // org.json rules of the replaced Kotlin code: numeric strings and decimals count for
        // version, bytes and tokens; null and booleans do not; a non-string name takes its text.
        val base = StreamIdentity("s.tokens", 16L, sha16).toJson()
        fun edit(block: (JSONObject) -> Unit): String = JSONObject(base).let { block(it); it.toString() }
        assertEquals("s.tokens", StreamIdentity.parse(edit { it.put("version", "1") })!!.name)
        assertEquals("s.tokens", StreamIdentity.parse(edit { it.put("version", 1.9) })!!.name)
        assertNull(StreamIdentity.parse(edit { it.put("version", "01") }))
        assertNull(StreamIdentity.parse(edit { it.put("version", true) }))
        assertEquals(16L, StreamIdentity.parse(edit { it.put("bytes", "16") })!!.bytes)
        assertEquals(16L, StreamIdentity.parse(edit { it.put("bytes", 16.9) })!!.bytes)
        assertNull(StreamIdentity.parse(edit { it.put("bytes", "04") }))
        assertNull(StreamIdentity.parse(edit { it.put("bytes", " 16 ") }))
        assertEquals(4L, StreamIdentity.parse(edit { it.put("tokens", "4") })!!.tokens)
        assertEquals(4L, StreamIdentity.parse(edit { it.put("tokens", 4.9) })!!.tokens)
        assertNull(StreamIdentity.parse(edit { it.put("tokens", true) }))
        // Name: null or missing is empty; another JSON value takes its text (5 → "5").
        assertNull(StreamIdentity.parse(edit { it.put("name", JSONObject.NULL) }))
        assertEquals("5", StreamIdentity.parse(edit { it.put("name", 5) })!!.name)
        assertEquals("true", StreamIdentity.parse(edit { it.put("name", true) })!!.name)
        // Emoji count as two UTF-16 units each (Kotlin String.length): 100 emoji = 200 units pass.
        val emoji100 = "\uD83D\uDE00".repeat(100)
        assertEquals(200, StreamIdentity.parse(edit { it.put("name", emoji100) })!!.name.length)
        assertNull(StreamIdentity.parse(edit { it.put("name", emoji100 + "x") }))
        // A sha256 that is not a string cannot be 64 lowercase hex digits.
        assertNull(StreamIdentity.parse(edit { it.put("sha256", true) }))
        assertNull(StreamIdentity.parse("null"))
    }

    @Test fun writeAndReadSidecarInACheckpointDirectory() {
        val id = StreamIdentity("auto_test.tokens", 16L, sha16)
        assertNull(StreamIdentity.read(dir))
        StreamIdentity.write(dir, id)
        val f = File(dir, StreamIdentity.FILE)
        assertTrue(f.isFile)
        assertTrue(f.readText().endsWith("\n"))
        assertEquals(id, StreamIdentity.read(dir))
        // A corrupt, too large or non-file sidecar is an unknown stream, not an error.
        f.writeText("{\"version\":1,\"name\":\"x\"}")
        assertNull(StreamIdentity.read(dir))
        f.writeText(" ".repeat((StreamIdentity.MAX_BYTES + 1).toInt()))
        assertNull(StreamIdentity.read(dir))
        f.delete()
        File(dir, StreamIdentity.FILE).mkdirs()
        assertNull(StreamIdentity.read(dir))
    }

    @Test fun hashFileComputesSha256BytesAndTokens() {
        val f = File(dir, "auto_small.tokens")
        f.writeBytes("0123456789abcdef".toByteArray(Charsets.US_ASCII))
        val id = StreamIdentity.hash(f)
        assertEquals(StreamIdentity("auto_small.tokens", 16L, sha16), id)
        assertEquals(4L, id!!.tokens)
        // The given stream name is kept (for example a SAF document name).
        assertEquals("small.tokens", StreamIdentity.hash(f, "small.tokens")!!.name)
        // An empty file is a valid identity with zero bytes and a known SHA-256.
        val empty = File(dir, "empty.tokens")
        empty.writeBytes(ByteArray(0))
        val e = StreamIdentity.hash(empty)!!
        assertEquals(0L, e.bytes)
        assertTrue(Regex("[0-9a-f]{64}").matches(e.sha256))
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", e.sha256)
    }

    @Test fun hashReturnsNullForAMissingFile() {
        assertNull(StreamIdentity.hash(File(dir, "missing.tokens")))
        assertNull(StreamIdentity.hash(dir))
    }

    @Test fun hashInputStreamUsesTheGivenName() {
        val ins = ByteArrayInputStream("0123456789abcdef".toByteArray(Charsets.US_ASCII))
        assertEquals(StreamIdentity("from_stream.tokens", 16L, sha16), StreamIdentity.hash(ins, "from_stream.tokens"))
    }
}
