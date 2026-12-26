package com.iqmax.ima

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Host JVM tests of the Rust core's hash and manifest functions (v1.36.0, migration step 2;
 * cap and UTF-16 checks added in v1.36.1),
 * called through CoreNative against the host build of libima_core (Gradle task buildCoreHost).
 * The Rust crate has the same tests in appcore/src/hash.rs; these check the JNI boundary and
 * the Kotlin wrapper.
 */
class CoreHashTest {
    private val dir: File = Files.createTempDirectory("ima-core-hash").toFile()

    @After fun cleanup() { dir.deleteRecursively() }

    @Test fun sha256FileKnownValues() {
        val f = File(dir, "abc.txt").apply { writeText("abc") }
        val h = CoreNative.sha256File(f.absolutePath)
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", h.sha256)
        assertEquals(3L, h.bytes)
        assertTrue(h.ok)
        val empty = File(dir, "empty.bin").apply { writeBytes(ByteArray(0)) }
        val e = CoreNative.sha256File(empty.absolutePath)
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", e.sha256)
        assertEquals(0L, e.bytes)
        assertTrue(e.ok)
    }

    @Test fun sha256FileErrorsAreReported() {
        val missing = CoreNative.sha256File(File(dir, "missing.bin").absolutePath)
        assertFalse(missing.ok)
        assertEquals("", missing.sha256)
        assertEquals(0L, missing.bytes)
        assertTrue(missing.error.isNotEmpty())
        // A directory cannot be hashed; the result is an error, never an empty-file hash.
        assertFalse(CoreNative.sha256File(dir.absolutePath).ok)
    }

    @Test fun verifyManifestAcceptsAGeneratedCheckpointAndNamesTheFault() {
        // The six files of a real checkpoint: the five blobs with exact sizes plus state.json.
        val ckpt = File(dir, "ckpt").apply { mkdirs() }
        val files = listOf(
            "weights.bin" to ByteArray(32_000_000),
            "optimizer.bin" to ByteArray(32_000_000),
            "kv.bin" to ByteArray(3_096_576),
            "engram_index.bin" to ("IMAEIDX1".toByteArray() + ByteArray(125_008 - 8)),
            "optimizer_meta.bin" to ByteArray(768),
            "state.json" to "{\"step\": 0}\n".toByteArray()
        )
        var manifest = ""
        for ((name, data) in files) {
            val f = File(ckpt, name)
            f.writeBytes(data)
            val h = CoreNative.sha256File(f.absolutePath)
            assertTrue(h.ok)
            manifest += "${h.sha256}  $name\n"
        }
        assertEquals("", CoreNative.verifyManifest(ckpt.absolutePath, manifest))
        assertEquals("", CoreNative.verifyManifest(ckpt.absolutePath, manifest.replace("\n", "\r\n")))
        assertEquals("", CoreNative.verifyManifest(ckpt.absolutePath, manifest.trimEnd()))
        assertEquals("manifest.sha256 is empty", CoreNative.verifyManifest(ckpt.absolutePath, "\n"))
        assertEquals("bad manifest line: garbage", CoreNative.verifyManifest(ckpt.absolutePath, "garbage\n"))
        // The 64 KiB cap is enforced by the core too, with the Kotlin message.
        assertEquals("manifest.sha256 is too large", CoreNative.verifyManifest(ckpt.absolutePath, "x".repeat(65_537)))
        // 60 UTF-16 code units are shown; a cut inside an emoji becomes U+FFFD.
        assertEquals("bad manifest line: " + "y".repeat(59) + "\uFFFD",
            CoreNative.verifyManifest(ckpt.absolutePath, "y".repeat(59) + "\uD83D\uDE00zzz\n"))

        // A changed file is named in the message.
        val extra = File(ckpt, "extra.bin").apply { writeBytes("one".toByteArray()) }
        val full = manifest + CoreNative.sha256File(extra.absolutePath).sha256 + "  extra.bin\n"
        assertEquals("", CoreNative.verifyManifest(ckpt.absolutePath, full))
        extra.writeBytes("two".toByteArray())
        assertEquals("manifest mismatch: extra.bin", CoreNative.verifyManifest(ckpt.absolutePath, full))

        // An empty state.json is refused.
        val stateLine = manifest.lines().first { it.endsWith("  state.json") }
        File(ckpt, "state.json").writeBytes(ByteArray(0))
        val emptySha = CoreNative.sha256File(File(ckpt, "state.json").absolutePath).sha256
        val badState = manifest.replace(stateLine, "$emptySha  state.json")
        assertEquals("state.json is empty", CoreNative.verifyManifest(ckpt.absolutePath, badState))
    }
}
