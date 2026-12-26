package com.iqmax.ima

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/**
 * Identity of a token stream (int32 LE token ids): the stream file name, its byte length, its
 * token count and the SHA-256 of the whole file. A checkpoint saved by an automatic prototype run
 * stores this identity in the sidecar `stream.json` next to `vocab.lock`; a continued prototype
 * run compares it with the stream it would train on, because the checkpoint's processed-token
 * count is a position in that stream only. Checkpoints without the sidecar (older versions, the
 * Training tab, imported archives) have an unknown identity and are accepted as before.
 * Parsing, writing and hashing only use plain files and streams, so host JVM tests can call them.
 */
data class StreamIdentity(val name: String, val bytes: Long, val sha256: String) {
    /** Token count of the stream: four bytes per token id. */
    val tokens: Long get() = bytes / 4

    /** One line for the Checkpoints screen: stream name and the first 12 hex digits of the SHA-256. */
    fun short(): String = "$name · ${sha256.take(12)}…"

    /** Sidecar text: one JSON object with version, name, bytes, tokens and sha256. */
    fun toJson(): String = JSONObject().put("version", VERSION).put("name", name).put("bytes", bytes)
        .put("tokens", tokens).put("sha256", sha256).toString()

    companion object {
        /** Sidecar file name in a checkpoint directory (not part of the native manifest). */
        const val FILE = "stream.json"
        const val VERSION = 1
        /** Sidecar size cap (a normal file is about 110 bytes). */
        const val MAX_BYTES = 4096L
        private const val NAME_MAX = 200
        private val SHA_RE = Regex("[0-9a-f]{64}")

        /** Parses `stream.json` text; null when it is not a valid version-1 identity (unknown stream). */
        fun parse(text: String): StreamIdentity? {
            val o = runCatching { JSONObject(text) }.getOrNull() ?: return null
            if (o.optInt("version", 0) != VERSION) return null
            val name = o.optString("name", "")
            val bytes = o.optLong("bytes", -1L)
            val sha = o.optString("sha256", "")
            if (name.isEmpty() || name.length > NAME_MAX) return null
            if (bytes < 0 || o.optLong("tokens", -1L) != bytes / 4) return null
            if (!SHA_RE.matches(sha)) return null
            return StreamIdentity(name, bytes, sha)
        }

        /** Reads `stream.json` from checkpoint directory [dir]; null when it is absent, too large or invalid. */
        fun read(dir: File): StreamIdentity? = runCatching {
            val f = File(dir, FILE)
            if (!f.isFile || f.length() > MAX_BYTES) null else parse(f.readText())
        }.getOrNull()

        /** Writes `stream.json` into [dir]. A write failure is ignored: the checkpoint then has an unknown stream. */
        fun write(dir: File, id: StreamIdentity) {
            runCatching { File(dir, FILE).writeText(id.toJson() + "\n") }
        }

        /** SHA-256 identity of a stream file; null when the file cannot be read. (v1.36.0: the file hash is computed by the Rust core.) */
        fun hash(file: File, name: String = file.name): StreamIdentity? = runCatching {
            val h = CoreNative.sha256File(file.absolutePath)
            if (!h.ok) throw java.io.IOException(h.error)
            StreamIdentity(name, h.bytes, h.sha256)
        }.getOrNull()

        /** SHA-256 identity of a SAF token document [uri]; null when it cannot be read. */
        fun hash(ctx: Context, uri: Uri, name: String): StreamIdentity? = runCatching {
            val ins = ctx.contentResolver.openInputStream(uri) ?: throw RuntimeException("cannot open the token stream")
            ins.use { hash(it, name) }
        }.getOrNull()

        /** Reads [ins] to the end and returns its identity (name, byte length, SHA-256); null on a read error. */
        fun hash(ins: InputStream, name: String): StreamIdentity? = runCatching {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(1 shl 16)
            var n = 0L
            while (true) {
                val r = ins.read(buf)
                if (r <= 0) break
                md.update(buf, 0, r)
                n += r
            }
            val sha = md.digest().joinToString("") { "%02x".format(it) }
            StreamIdentity(name, n, sha)
        }.getOrNull()
    }
}
