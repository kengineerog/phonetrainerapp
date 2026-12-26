package com.iqmax.ima

import android.content.Context
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object CheckpointStore {
    data class Info(val dir: File, val name: String, val valid: Boolean, val summary: JSONObject, val bytes: Long, val modified: Long, val vocabLock: String, val stream: StreamIdentity?)

    fun list(ctx: Context): List<Info> {
        val root = Engine.checkpointsDir()
        val out = ArrayList<Info>()
        // Names starting with "." are temporary folders (for example an import in progress).
        val dirs = root.listFiles()?.filter { it.isDirectory && !it.name.startsWith(".") } ?: emptyList()
        for (d in dirs) {
            val state = File(d, "state.json")
            val summary = if (state.exists()) runCatching { JSONObject(state.readText()) }.getOrElse { JSONObject() } else JSONObject()
            val valid = File(d, "manifest.sha256").exists() && File(d, "weights.bin").length() == 32_000_000L
            val bytes = d.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            val lock = File(d, "vocab.lock").let { if (it.exists()) it.readText().trim() else "" }
            out.add(Info(d, d.name, valid, summary, bytes, d.lastModified(), lock, StreamIdentity.read(d)))
        }
        return out.sortedByDescending { it.modified }
    }

    fun fmtTime(ms: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))

    /** Counts the bytes written through to the wrapped stream (the archive size after ZipOutputStream closes). */
    private class CountingOut(out: java.io.OutputStream) : java.io.FilterOutputStream(out) {
        var count = 0L
        override fun write(b: Int) { out.write(b); count++ }
        override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len); count += len }
    }

    /** Names, sizes and timestamps of the regular files in a checkpoint directory, for change detection. */
    private fun listing(dir: File): String =
        dir.listFiles()?.filter { it.isFile }?.sortedBy { it.name }
            ?.joinToString("\n") { "${it.name}:${it.length()}:${it.lastModified()}" } ?: ""

    /**
     * Writes a complete checkpoint directory as a zip archive to [openOut]: every regular file in
     * the directory, stored byte for byte (no compression), under a top-level folder named after
     * the checkpoint. Size and CRC32 are computed before each entry, so a damaged archive is
     * detected when it is extracted. The directory listing is checked again before returning ok,
     * so a checkpoint that a training run rewrote during the export is reported as a failure
     * instead of a stale or corrupt archive. Blocking: call off the UI thread. Returns ok, bytes
     * (archive size), files (entry count, without the folder entry), ms; or ok=false and error.
     */
    fun exportZip(info: Info, openOut: () -> OutputStream?, onProgress: (Long, Long) -> Unit = { _, _ -> }): JSONObject {
        val t0 = System.currentTimeMillis()
        if (!info.valid) return JSONObject().put("ok", false)
            .put("error", "checkpoint layout is incomplete (needs manifest.sha256 and 32,000,000-byte weights.bin)")
        val files = info.dir.listFiles()?.filter { it.isFile }?.sortedBy { it.name } ?: emptyList()
        if (files.none { it.name == "weights.bin" } || files.none { it.name == "manifest.sha256" }) {
            return JSONObject().put("ok", false).put("error", "checkpoint files are missing")
        }
        val before = listing(info.dir)
        val total = files.sumOf { it.length() }
        var done = 0L
        return try {
            val os = openOut() ?: return JSONObject().put("ok", false).put("error", "cannot open the export file")
            val co = CountingOut(BufferedOutputStream(os, 1 shl 16))
            ZipOutputStream(co).use { zos ->
                val buf = ByteArray(1 shl 16)
                zos.putNextEntry(ZipEntry(info.name + "/").apply {
                    method = ZipEntry.STORED
                    size = 0L
                    compressedSize = 0L
                    crc = 0L
                })
                zos.closeEntry()
                for (f in files) {
                    val len = f.length()
                    val crc32 = CRC32()
                    FileInputStream(f).use { ins ->
                        while (true) { val n = ins.read(buf); if (n <= 0) break; crc32.update(buf, 0, n) }
                    }
                    zos.putNextEntry(ZipEntry(info.name + "/" + f.name).apply {
                        method = ZipEntry.STORED
                        size = len
                        compressedSize = len
                        crc = crc32.value
                    })
                    var lastReport = 0L
                    FileInputStream(f).use { ins ->
                        while (true) {
                            val n = ins.read(buf); if (n <= 0) break
                            zos.write(buf, 0, n)
                            done += n
                            val now = System.currentTimeMillis()
                            if (now - lastReport >= 350) { lastReport = now; onProgress(done, total) }
                        }
                    }
                    zos.closeEntry()
                    onProgress(done, total)
                }
            }
            if (listing(info.dir) != before) return JSONObject().put("ok", false)
                .put("error", "checkpoint changed during export — is a training run writing it?")
            JSONObject().put("ok", true).put("bytes", co.count).put("files", files.size)
                .put("ms", System.currentTimeMillis() - t0)
        } catch (t: Throwable) {
            JSONObject().put("ok", false).put("error", t.message ?: t.toString())
        }
    }

    /** Malformed checkpoint archive; the message is shown to the user. */
    private class BadArchive(message: String) : Exception(message)

    /** Plain checkpoint name or file name: letters, digits, dot, dash, underscore; no path parts. */
    private val NAME_RE = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")
    private val HEX64_RE = Regex("[0-9a-f]{64}")

    /** Size cap for manifest.sha256 (engine manifests are about 480 bytes). */
    private const val MANIFEST_MAX_BYTES = 64L * 1024

    /** Blobs `Model::loadCheckpoint` reads on load, with the exact byte sizes it requires. */
    private val BLOB_SIZES = linkedMapOf(
        "weights.bin" to 32_000_000L,
        "optimizer.bin" to 32_000_000L,
        "kv.bin" to 3_096_576L,
        "engram_index.bin" to 125_008L,
        "optimizer_meta.bin" to 768L
    )

    /**
     * Checks a checkpoint manifest against the files in [dir] with the same rules the engine's
     * `Model::loadCheckpoint` (engine/src/checkpoint.cpp) applies on load: each line must be
     * exactly `"<64 lowercase hex>  <name>"` (the engine reads `line[0..63]` and `line[66..]`),
     * every listed file must exist with that SHA-256, the five binary blobs must be listed with
     * their exact sizes, `engram_index.bin` must start with `IMAEIDX1`, and `state.json` must be
     * listed and non-empty.
     */
    private fun verifyManifest(dir: File, manifest: File) {
        if (manifest.length() > MANIFEST_MAX_BYTES) throw BadArchive("manifest.sha256 is too large")
        val md = java.security.MessageDigest.getInstance("SHA-256")
        val lines = manifest.readText().split('\n').map { it.trimEnd('\r') }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) throw BadArchive("manifest.sha256 is empty")
        val seen = HashSet<String>()
        for (line in lines) {
            if (line.length < 68 || line[64] != ' ' || line[65] != ' ') throw BadArchive("bad manifest line: ${line.take(60)}")
            val hex = line.substring(0, 64)
            val name = line.substring(66)
            if (!HEX64_RE.matches(hex) || !NAME_RE.matches(name)) throw BadArchive("bad manifest line: ${line.take(60)}")
            if (!seen.add(name)) throw BadArchive("duplicate manifest entry: $name")
            val f = File(dir, name)
            if (!f.isFile) throw BadArchive("manifest lists a missing file: $name")
            md.reset()
            FileInputStream(f).use { ins ->
                val buf = ByteArray(1 shl 16)
                while (true) { val n = ins.read(buf); if (n <= 0) break; md.update(buf, 0, n) }
            }
            val got = md.digest().joinToString("") { "%02x".format(it) }
            if (got != hex) throw BadArchive("manifest mismatch: $name")
        }
        for ((name, size) in BLOB_SIZES) {
            if (name !in seen) throw BadArchive("manifest does not list $name")
            val len = File(dir, name).length()
            if (len != size) throw BadArchive("$name is $len bytes, expected $size")
        }
        if ("state.json" !in seen) throw BadArchive("manifest does not list state.json")
        if (File(dir, "state.json").length() == 0L) throw BadArchive("state.json is empty")
        val magic = ByteArray(8)
        FileInputStream(File(dir, "engram_index.bin")).use { ins -> if (ins.read(magic) != 8) throw BadArchive("engram_index.bin is too short") }
        if (String(magic, Charsets.US_ASCII) != "IMAEIDX1") throw BadArchive("engram_index.bin magic mismatch")
    }

    /**
     * Imports a checkpoint zip archive (as written by [exportZip]) from [openIn]. The archive is
     * streamed into a temporary hidden folder inside the checkpoints directory; only entries
     * named `<name>/<file>` are accepted (one top folder, plain file names, no nested paths, no
     * duplicates), at most 32 files and 256 MB, and the manifest may be at most 64 KB. The
     * extracted folder must hold the six files the engine loads and pass [verifyManifest], so a
     * checkpoint that imports also passes `Engine.loadCheckpoint`. The temporary folder is then
     * renamed to `<name>`; an existing checkpoint with that name is refused before extraction
     * continues. Blocking: call off the UI thread. Returns ok, name, files, bytes (extracted file
     * bytes), ms; or ok=false and error.
     */
    fun importZip(openIn: () -> InputStream?, onProgress: (Long) -> Unit = {}): JSONObject {
        val t0 = System.currentTimeMillis()
        val root = Engine.checkpointsDir()
        val tmp = File(root, ".import_" + System.currentTimeMillis())
        return try {
            val ins = openIn() ?: return JSONObject().put("ok", false).put("error", "cannot open the archive")
            tmp.deleteRecursively()
            if (!tmp.mkdirs()) return JSONObject().put("ok", false).put("error", "cannot create a temporary folder in app storage")
            var topName = ""
            var files = 0
            var done = 0L
            var lastReport = 0L
            ZipInputStream(BufferedInputStream(ins, 1 shl 16)).use { zis ->
                val buf = ByteArray(1 shl 16)
                while (true) {
                    val e = zis.nextEntry ?: break
                    val raw = e.name
                    if (raw.startsWith("/") || raw.contains('\\') || raw.contains("..")) throw BadArchive("unsafe entry name: ${raw.take(60)}")
                    val isDir = raw.endsWith("/")
                    val parts = (if (isDir) raw.dropLast(1) else raw).split('/')
                    if (isDir) {
                        if (parts.size != 1 || !NAME_RE.matches(parts[0])) throw BadArchive("unexpected archive folder: ${raw.take(60)}")
                        if (topName.isEmpty()) {
                            topName = parts[0]
                            if (File(root, topName).exists()) throw BadArchive("a checkpoint named $topName already exists — delete it first")
                        } else if (topName != parts[0]) throw BadArchive("archive has more than one top folder")
                        zis.closeEntry()
                        continue
                    }
                    if (parts.size != 2 || !NAME_RE.matches(parts[0]) || !NAME_RE.matches(parts[1])) throw BadArchive("unexpected archive entry: ${raw.take(60)}")
                    if (topName.isEmpty()) {
                        topName = parts[0]
                        if (File(root, topName).exists()) throw BadArchive("a checkpoint named $topName already exists — delete it first")
                    } else if (topName != parts[0]) throw BadArchive("archive has more than one top folder")
                    if (++files > 32) throw BadArchive("archive has more than 32 files")
                    val out = File(tmp, parts[1])
                    if (out.exists()) throw BadArchive("duplicate archive entry: ${raw.take(60)}")
                    var entryBytes = 0L
                    FileOutputStream(out).use { fos ->
                        while (true) {
                            val n = zis.read(buf)
                            if (n <= 0) break
                            entryBytes += n
                            if (parts[1] == "manifest.sha256" && entryBytes > MANIFEST_MAX_BYTES) throw BadArchive("manifest.sha256 is too large")
                            done += n
                            if (done > 256L * 1024 * 1024) throw BadArchive("archive is larger than 256 MB")
                            fos.write(buf, 0, n)
                            val now = System.currentTimeMillis()
                            if (now - lastReport >= 350) { lastReport = now; onProgress(done) }
                        }
                    }
                    if (e.size >= 0 && out.length() != e.size) throw BadArchive("size mismatch in entry: ${raw.take(60)}")
                    zis.closeEntry()
                }
            }
            if (files == 0 || topName.isEmpty()) throw BadArchive("archive has no checkpoint files")
            val weights = File(tmp, "weights.bin")
            val manifest = File(tmp, "manifest.sha256")
            if (!weights.isFile || !manifest.isFile) throw BadArchive("not a checkpoint archive (needs weights.bin and manifest.sha256)")
            verifyManifest(tmp, manifest)
            val dest = File(root, topName)
            if (dest.exists()) throw BadArchive("a checkpoint named $topName already exists — delete it first")
            if (!tmp.renameTo(dest)) throw BadArchive("cannot move the imported checkpoint into place")
            JSONObject().put("ok", true).put("name", topName).put("files", files).put("bytes", done)
                .put("ms", System.currentTimeMillis() - t0)
        } catch (t: Throwable) {
            tmp.deleteRecursively()
            JSONObject().put("ok", false).put("error", t.message ?: t.toString())
        }
    }
}
