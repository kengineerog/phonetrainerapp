package com.iqmax.ima

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

/**
 * Host JNI tests of the v1.49.13 stream-choice rules and refusal texts in the Rust core
 * (`appcore/src/protostream.rs`) through [CoreNative]. The oracle is the replaced Kotlin code
 * of `PrototypeFormat`; the 64 `PrototypeTextTest` cases test the same rules through
 * `PrototypeFormat`.
 */
class CoreStreamTest {
    private fun g(n: Long): String = String.format(Locale.US, "%,d", n)
    private fun oldMin(chunks: Int, chunkTokens: Int): Long = (chunks.toLong() - 1).coerceAtLeast(0) * chunkTokens + 2
    private fun oldPick(tokens: List<Long>, need: Long): Int = tokens.indexOfFirst { it >= need }
    private fun oldPickReadable(tokens: List<Long>, readable: List<Boolean>, need: Long): Int {
        if (tokens.size != readable.size) return -1
        for (i in tokens.indices) if (readable[i] && tokens[i] >= need) return i
        return -1
    }
    private fun oldIsCheckpoint(candSha: String, candName: String, savedSha: String, savedName: String): Boolean =
        if (savedSha.isNotEmpty()) candSha == savedSha else if (savedName.isNotEmpty()) candName == savedName else false
    private fun oldSaved(names: List<String>, shas: List<String>, savedSha: String, savedName: String): Int {
        if (names.size != shas.size) return -1
        for (i in names.indices) if (oldIsCheckpoint(shas[i], names[i], savedSha, savedName)) return i
        if (savedSha.isNotEmpty()) for (i in names.indices) if (shas[i].isEmpty() && names[i] == savedName) return i
        return -1
    }
    private fun oldSkipped(tokens: List<Long>, readable: List<Boolean>, need: Long, chosen: Int): List<Int> {
        if (tokens.size != readable.size) return emptyList()
        val out = ArrayList<Int>()
        val end = if (chosen >= 0) chosen.coerceAtMost(tokens.size) else tokens.size
        for (i in 0 until end) if (!readable[i] && tokens[i] >= need) out.add(i)
        return out
    }
    private fun oldNote(names: List<String>): String =
        if (names.isEmpty()) "" else " · skipped unreadable: " + names.joinToString(", ")
    private fun oldOffset(cp: String, p: Long, s: Long, n: String): String? {
        if (s <= 0 || p < s) return null
        return "The checkpoint $cp has processed " + g(p) + " tokens, but the token stream $n has only " + g(s) +
            " tokens. Pick another checkpoint or token stream, or use fresh weights."
    }
    private fun oldShort(n: String, start: Long, s: Long, chunks: Int, ct: Int): String? {
        if (s <= 0 || chunks <= 0 || ct <= 0) return null
        val minTokens = oldMin(chunks, ct)
        val remaining = s - start
        if (remaining >= minTokens) return null
        return "The token stream $n has only " + g(remaining.coerceAtLeast(0)) + " tokens left from token " + g(start) +
            "; the $chunks-chunk budget needs at least " + g(minTokens) +
            " tokens. Pick another token stream or checkpoint, or use a larger dataset."
    }
    private fun oldMismatch(cp: String, ss: String, ssha: String, n: String, nsha: String): String? {
        if (ssha.isEmpty() || nsha.isEmpty() || ssha == nsha) return null
        return "The checkpoint $cp was trained on the token stream $ss (fingerprint " + ssha.take(12) +
            "…); the selected token stream $n is a different stream (fingerprint " + nsha.take(12) +
            "…). Its processed-token count belongs to the stream it trained on. Pick another checkpoint or use fresh weights."
    }
    private fun oldUnreadable(name: String): String {
        val n = name.trim()
        return (if (n.isEmpty()) "The selected token stream" else "The token stream $n") +
            " cannot be read (no read permission, or the file or document is missing). " +
            "The run cannot train on it: restore read access, tokenize the file again, or pick another stream."
    }
    private fun oldHint(name: String, count: Long?, chosen: Boolean, recorded: Boolean): String {
        val which = if (chosen) "chosen checkpoint" else "latest valid checkpoint"
        val n = count?.let { g(it) }
        val c = if (n == null) "trained token count unknown" else "$n tokens trained"
        val start = if (n == null) "from the checkpoint's processed-token count" else "from token $n"
        return "Fresh: reset the session to the same deterministic weights before training. " +
            "Continue ($which): load $name ($c) first, then train the selected budget on the next part " +
            "of the token stream, $start. A stream that cannot fill the budget from there" +
            (if (recorded) ", or is not the stream the checkpoint trained on," else "") +
            " is refused before training."
    }

    @Test fun minStreamTokensAndPickStreamMatchTheReplacedKotlinRules() {
        val pairs = listOf(1 to 16, 0 to 16, -5 to 16, 32 to 16, 128 to 16, 136 to 16, 4096 to 16, 2 to 1,
            2 to 0, 2 to -16, Int.MIN_VALUE to 16, Int.MAX_VALUE to 16, Int.MAX_VALUE to Int.MAX_VALUE, 2 to Int.MIN_VALUE)
        for ((c, t) in pairs) assertEquals("min $c/$t", oldMin(c, t), CoreNative.protoMinStreamTokens(c, t))
        val lists = listOf(emptyList(), listOf(480812L, 86L), listOf(86L, 480812L), listOf(86L, 2033L, 480812L),
            listOf(498L), listOf(86L, 60L), listOf(86L), listOf(0L, -1L, Long.MAX_VALUE), listOf(242L, 241L))
        for (tokens in lists) for (need in listOf(-1L, 0L, 86L, 242L, 498L, 2162L, Long.MAX_VALUE)) {
            assertEquals("pick $tokens / $need", oldPick(tokens, need), CoreNative.protoPickStream(tokens.toLongArray(), need))
        }
    }

    @Test fun readableAndSavedStreamChoiceMatchTheReplacedKotlinRules() {
        val tokenSets = listOf(listOf(480812L, 86L), listOf(480812L, 2033L), listOf(3000L, 100L, 4000L),
            listOf(100L, 498L), listOf(498L), emptyList())
        val readableSets = listOf(listOf(true, true), listOf(false, true), listOf(false, true, true),
            listOf(true, true), listOf(true), emptyList())
        for ((i, tokens) in tokenSets.withIndex()) for (need in listOf(498L, 2000L, 2162L)) {
            val readable = readableSets[i]
            assertEquals("readable $tokens / $readable / $need", oldPickReadable(tokens, readable, need),
                CoreNative.protoPickReadableStream(tokens.toLongArray(), readable.toBooleanArray(), need))
        }
        val sha = "69afe6f26e40aaaa"
        val other = "b".repeat(64)
        val nameSets = listOf(
            listOf("a.tokens", "b.tokens") to listOf(sha, ""),
            listOf("zz.tokens", "auto.tokens") to listOf("", sha),
            listOf("none.tokens", "moved.tokens") to listOf("other", sha),
            listOf("zz.tokens", "auto.tokens") to listOf("", "other"),
            listOf("zz.tokens", "moved.tokens") to listOf("", sha),
            listOf("zz.tokens", "auto.tokens") to listOf("other", "more"),
            listOf("a.tokens", "n.tokens") to listOf("", ""),
            listOf("a.tokens") to emptyList(),
            emptyList<String>() to emptyList())
        for ((names, shas) in nameSets) for (savedSha in listOf(sha, other, "")) for (savedName in listOf("zz.tokens", "n.tokens", "")) {
            assertEquals("saved $names / $shas / $savedSha / $savedName", oldSaved(names, shas, savedSha, savedName),
                CoreNative.protoSavedStreamIndex(names.toTypedArray(), shas.toTypedArray(), savedSha, savedName))
        }
        for (cs in listOf(sha, other, "")) for (cn in listOf("input.txt_32010.tokens", "other.tokens", ""))
            for (ss in listOf(sha, "")) for (sn in listOf("input.txt_32010.tokens", "")) {
                assertEquals("checkpoint $cs / $cn / $ss / $sn", oldIsCheckpoint(cs, cn, ss, sn),
                    CoreNative.protoIsCheckpointStream(cs, cn, ss, sn))
            }
    }

    @Test fun skippedUnreadableListAndNoteMatchTheReplacedKotlinRules() {
        val cases = listOf(
            Triple(listOf(3000L, 100L, 4000L), listOf(false, true, true), 2),
            Triple(listOf(3000L, 4000L), listOf(true, true), 0),
            Triple(listOf(3000L, 4000L), listOf(false, false), -1),
            Triple(listOf(3000L, 100L, 50L), listOf(false, true, false), -1),
            Triple(listOf(3000L, 4000L, 5000L), listOf(false, false, false), 1),
            Triple(listOf(3000L, 4000L), listOf(false, false), 99),
            Triple(listOf(3000L), emptyList(), -1),
            Triple(emptyList(), emptyList(), 0))
        for ((tokens, readable, chosen) in cases) for (need in listOf(2162L, 3500L, 5000L)) {
            val want = oldSkipped(tokens, readable, need, chosen)
            val got = CoreNative.protoSkippedUnreadable(tokens.toLongArray(), readable.toBooleanArray(), need, chosen)
            assertEquals("skipped $tokens / $readable / $need / $chosen", want, got.toList())
        }
        for (names in listOf(emptyList(), listOf("a.tokens"), listOf("a.tokens", "b.tokens"), listOf("x y.tokens", "")))
            assertEquals("note $names", oldNote(names), CoreNative.protoSkippedUnreadableNote(names.toTypedArray()))
    }

    @Test fun refusalTextsMatchTheReplacedKotlinRules() {
        // offsetError: "" in the core is the Kotlin null (no refusal).
        val offsets = listOf(
            listOf("proto_a", 512L, 480812L, "auto.tokens"), listOf("proto_a", 512L, 0L, "auto.tokens"),
            listOf("proto_a", 511L, 512L, "auto.tokens"), listOf("proto_a", 512L, 512L, "auto.tokens"),
            listOf("proto_b", 1234567L, 1024L, "big.tokens"), listOf("proto_c", -5L, 1L, "s.tokens"),
            listOf("proto_d", Long.MAX_VALUE, Long.MAX_VALUE, "s.tokens"), listOf("proto_e", 10L, -3L, "s.tokens"))
        for (c in offsets) {
            val want = oldOffset(c[0] as String, c[1] as Long, c[2] as Long, c[3] as String) ?: ""
            assertEquals("offset $c", want, CoreNative.protoOffsetError(c[0] as String, c[1] as Long, c[2] as Long, c[3] as String))
        }
        // shortStreamError: the remaining count clamps at 0 and the Long subtraction wraps.
        val shorts = listOf(
            listOf("s.tokens", 0L, 0L, 32, 16), listOf("s.tokens", 0L, 480812L, 0, 16), listOf("s.tokens", 0L, 480812L, 32, 0),
            listOf("s.tokens", 512L, 1010L, 32, 16), listOf("s.tokens", 512L, 1009L, 32, 16),
            listOf("s.tokens", 5000L, 1024L, 32, 16), listOf("s.tokens", -10L, 5L, 32, 16),
            listOf("s.tokens", Long.MAX_VALUE, 10L, 2, 16), listOf("s.tokens", Long.MIN_VALUE, 5L, 2, 16),
            listOf("s.tokens", 0L, 480812L, 32, Int.MIN_VALUE), listOf("s.tokens", 0L, 480812L, Int.MAX_VALUE, 16))
        for (c in shorts) {
            val want = oldShort(c[0] as String, c[1] as Long, c[2] as Long, c[3] as Int, c[4] as Int) ?: ""
            assertEquals("short $c", want, CoreNative.protoShortStreamError(c[0] as String, c[1] as Long, c[2] as Long, c[3] as Int, c[4] as Int))
        }
        // streamMismatchError: equal or unknown sides give null; fingerprints cut to 12 chars.
        val shaA = "a".repeat(64)
        val shaB = "b".repeat(64)
        val mism = listOf(
            listOf("proto_a", "small.tokens", shaA, "small.tokens", shaA), listOf("proto_a", "small.tokens", shaA, "copy.tokens", shaA),
            listOf("proto_a", "", "", "small.tokens", shaA), listOf("proto_a", "small.tokens", shaA, "big.tokens", ""),
            listOf("proto_a", "small.tokens", shaA, "big.tokens", shaB), listOf("p", "one.tokens", "short", "two.tokens", "other"),
            listOf("p", "é.tokens", "äöüßéäöüßéäöüß", "q.tokens", "üöäßüöäßüöäßz"))
        for (c in mism) {
            val want = oldMismatch(c[0], c[1], c[2], c[3], c[4]) ?: ""
            assertEquals("mismatch $c", want, CoreNative.protoStreamMismatchError(c[0], c[1], c[2], c[3], c[4]))
        }
        // unreadableStreamError: Kotlin trim (NBSP included) and the blank-name text.
        for (n in listOf("auto_1227_050340.tokens", "  ", "", " a.tokens ", "\u00A0b.tokens\t", "a\u2007b"))
            assertEquals("unreadable '$n'", oldUnreadable(n), CoreNative.protoUnreadableStreamError(n))
        // continueHint: known, zero, negative and extreme counts; chosen/latest; stream recorded or not.
        val hints = listOf(
            listOf("proto_1225_144823", 1024L, true, true), listOf("run_x", null, false, true),
            listOf("proto_a", 0L, false, true), listOf("proto_b", 8192L, true, false), listOf("run_x", null, false, false),
            listOf("proto_c", -1234567L, true, true), listOf("proto_d", Long.MAX_VALUE, false, true),
            listOf("proto_e", Long.MIN_VALUE, true, false))
        for (c in hints) {
            val want = oldHint(c[0] as String, c[1] as Long?, c[2] as Boolean, c[3] as Boolean)
            assertEquals("hint $c", want, CoreNative.protoContinueHint(c[0] as String, c[1] as Long?, c[2] as Boolean, c[3] as Boolean))
        }
        // The wrapper gives null for an empty core text (no refusal) and passes a real text through.
        assertNull(PrototypeFormat.offsetError("proto_a", 511, 512, "s.tokens"))
        assertEquals("The checkpoint proto_a has processed 512 tokens, but the token stream s.tokens has only 512 tokens. Pick another checkpoint or token stream, or use fresh weights.",
            PrototypeFormat.offsetError("proto_a", 512, 512, "s.tokens"))
        assertArrayEquals(intArrayOf(0), PrototypeFormat.skippedUnreadable(listOf(3000L, 100L), listOf(false, true), 2162L, 1).toIntArray())
    }
}
