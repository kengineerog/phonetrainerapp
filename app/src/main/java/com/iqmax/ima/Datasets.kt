package com.iqmax.ima

import android.content.Context
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Hugging Face dataset catalogue, API access, resumable verified downloads and manifest. */
object Datasets {
    data class Entry(val id: String, val category: String, val note: String)

    /**
     * Dataset metadata of [fetchMeta]: id, revision, license, gated flag, plus the config and
     * split names and the card's `configs[].data_files` path patterns ([configFiles]). The names
     * come from the datasets-server splits list and the card (`configs`, `dataset_info`); a name
     * neither source reports is left out. An error result has [ok] false and `error` text
     * ("parse error" for an invalid metadata body). Typed object since v1.41.0 (migration step
     * 4a); before, it was a `JSONObject` built from core JSON text.
     */
    data class Meta(
        val ok: Boolean = false,
        val error: String = "",
        val id: String = "",
        val sha: String = "",
        val license: String = "",
        val gated: String = "false",
        val lastModified: String = "",
        val downloads: Int = 0,
        val configs: List<String> = emptyList(),
        val splits: List<String> = emptyList(),
        val configFiles: List<ConfigFile> = emptyList()
    ) {
        /** One card pattern: a repository path glob and the config and split it declares. */
        data class ConfigFile(val config: String, val split: String, val path: String)
    }

    val CATALOG: List<Entry> = listOf(
        Entry("HuggingFaceFW/fineweb", "Language", "Web text; prefer individual shards"),
        Entry("HuggingFaceFW/fineweb-edu", "Language", "Derived from FineWeb: check overlap before adding"),
        Entry("data-is-better-together/fineweb2-sample", "Language", "Multilingual sample"),
        Entry("allenai/dolma", "Language", "Curated corpus; large shards"),
        Entry("wikimedia/wikipedia", "Language", "Wikipedia by language config"),
        Entry("HuggingFaceTB/cosmopedia", "Language", "Synthetic educational text"),
        Entry("how2everything/WildChat-4.8M", "Conversation", "Large; overlaps allenai/WildChat"),
        Entry("allenai/WildChat", "Conversation", "Check overlap with WildChat-4.8M"),
        Entry("lmsys/lmsys-chat-1m", "Conversation", "May be gated"),
        Entry("OpenAssistant/oasst1", "Conversation", "Human + synthetic"),
        Entry("anezatra/dailydialog", "Conversation", "Daily dialogue"),
        Entry("Trelis/tiny-shakespeare", "Language", "Tiny Shakespeare plain text (1.1 MB); default for the automatic prototype"),
        Entry("lmsys/chatbot_arena_conversations", "Conversation", "Arena conversations"),
        Entry("codeparrot/codeparrot-clean", "Code", "Python code"),
        Entry("claudios/code_search_net", "Code", "Multilingual code"),
        Entry("bigcode/commitpackft", "Code", "Commit messages + diffs"),
        Entry("codeparrot/github-jupyter-text-code-pairs", "Code", "Notebook text/code pairs"),
        Entry("Nan-Do/code-search-net-javascript", "Code", "JavaScript"),
        Entry("EB-Sky/python-domain-10gb", "Code", "Python"),
        Entry("codeparrot/github-code", "Code", "Inspect per-repo licenses"),
        Entry("allenai/math_qa", "Math", "Math word problems"),
        Entry("microsoft/orca-math-word-problems-200k", "Math", "Synthetic math"),
        Entry("tatsu-lab/alpaca", "Math", "Instruction data")
    )

    fun manifestFile(ctx: Context): File = File(ctx.filesDir, "datasets/manifest.json").apply { parentFile?.mkdirs() }

    fun loadManifest(ctx: Context): JSONObject {
        val f = manifestFile(ctx)
        return if (f.exists()) runCatching { JSONObject(f.readText()) }.getOrElse { JSONObject().put("files", JSONArray()) }
        else JSONObject().put("files", JSONArray())
    }

    fun saveManifest(ctx: Context, jo: JSONObject) {
        manifestFile(ctx).writeText(jo.toString(1))
    }

    /** Builds the config/split resolver ([ConfigSplitIndex], ConfigSplit.kt) from `fetchMeta` metadata. */
    fun configSplitIndex(meta: Meta): ConfigSplitIndex {
        val patterns = ArrayList<ConfigSplitIndex.Pattern>(meta.configFiles.size)
        for (f in meta.configFiles) patterns.add(ConfigSplitIndex.Pattern(f.path, f.config, f.split))
        return ConfigSplitIndex(meta.configs, meta.splits, patterns)
    }

    /** Text of an error code returned by [get] when the request did not reach the server (v1.31.1). */
    const val NET_ERROR = NetError.TEXT

    /**
     * GET returning (HTTP code, body, Link header). A network error (no connection, DNS failure,
     * timeout) is an `IOException`: it gives code 0 and an empty body instead of throwing, so
     * `search`, `fetchMeta`, `fetchTree`, Search, Inspect and the automatic Datasets restore show
     * their normal error result (v1.31.1: before, an offline request on a background thread closed
     * the app). v1.31.2: the catch is `IOException` only and the connection is closed in `finally`.
     */
    private fun get(ctx: Context, url: String, token: String? = null, connectMs: Int = 20000, readMs: Int = 40000): Triple<Int, String, String?> {
        var c: HttpURLConnection? = null
        try {
            c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = connectMs
            c.readTimeout = readMs
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "IMA-Trainer/1.0 (Android)")
            c.setRequestProperty("Accept", "application/json")
            val t = token ?: Storage.hfToken(ctx)
            if (t.isNotEmpty()) c.setRequestProperty("Authorization", "Bearer $t")
            val code = c.responseCode
            val s = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            val link = c.getHeaderField("Link")
            return Triple(code, s, link)
        } catch (e: IOException) {
            return Triple(0, "", null)
        } finally {
            c?.disconnect()
        }
    }

    /**
     * Raw search API body for [query] ("" on a non-200 answer; v1.39.0). The screen builds the
     * row array with [searchRowsOf] and the saved results with `DatasetsResults.fromSearch`,
     * both from this one body.
     */
    fun search(ctx: Context, query: String): String {
        val (code, body, _) = get(ctx, "https://huggingface.co/api/datasets?search=" + URLEncoder.encode(query, "UTF-8") + "&limit=20&sort=downloads&direction=-1")
        return if (code == 200) body else ""
    }

    /**
     * Rows of one catalogue search response body: id, downloads, likes. Since v1.38.0 the Rust
     * core parses the response (`appcore/src/hfmeta.rs`); an invalid body gives no rows.
     */
    internal fun searchRowsOf(body: String): JSONArray {
        val out = JSONArray()
        for (r in CoreNative.searchRows(body)) {
            // v1.32.1: raw counts as Long; the saved-row clamp in prefs.rs reads the full i64 value.
            out.put(JSONObject().put("id", r.id).put("downloads", r.downloads).put("likes", r.likes))
        }
        return out
    }

    /**
     * Dataset metadata: id, revision, license, gated flag, plus the config and split names and
     * the card's `configs[].data_files` path patterns (`configFiles`). The names come from the
     * datasets-server splits list and the card (`configs`, `dataset_info`); a name neither source
     * reports is left out.
     */
    fun fetchMeta(ctx: Context, id: String): Meta {
        val (code, body, _) = get(ctx, "https://huggingface.co/api/datasets/$id")
        if (code != 200) {
            return Meta(ok = false, error = when {
                code == 0 -> NET_ERROR
                code == 401 || code == 403 -> "gated or unauthorized (HTTP $code): add a read token in Settings"
                else -> "HTTP $code"
            })
        }
        // The old Kotlin code parsed the metadata body first: an invalid body gives "parse
        // error" without a splits request. Since v1.38.1 the core parses the body here (empty
        // splits) before the splits request, so that order holds for every invalid body
        // (v1.38.0 checked only the first character and still sent the request for "{...").
        val pre = CoreNative.metaFields(id, body, "")
        if (pre.isEmpty()) return Meta(ok = false, error = "parse error")
        // Short timeouts: inspect and the Automatic prototype must not wait long on this service.
        val splitsUrl = "https://datasets-server.huggingface.co/splits?dataset=" + URLEncoder.encode(id, "UTF-8").replace("+", "%20")
        val (scode, sbody, _) = get(ctx, splitsUrl, connectMs = 4000, readMs = 8000)
        if (scode != 200) return metaFromFields(pre)
        return metaFromBodies(id, body, sbody)
    }

    /**
     * Metadata of a dataset from the API body and the datasets-server splits body ("" when that
     * request failed). Since v1.38.0 the Rust core reads it (`appcore/src/hfmeta.rs`; typed
     * `Meta` and flat fields since v1.41.0, step 4a): id, sha, license, gated, lastModified,
     * downloads, configs, splits, configFiles (served names first, card names fill gaps). An
     * invalid metadata body gives `Meta(ok = false, error = "parse error")`; an invalid splits
     * body adds no served names.
     */
    internal fun metaFromBodies(id: String, body: String, splitsBody: String): Meta =
        metaFromFields(CoreNative.metaFields(id, body, splitsBody))

    /**
     * Reads the flat field list of `CoreNative.metaFields` into a [Meta]. Fewer than 6 fields
     * (empty = the core could not parse the metadata body, or the call failed) is the "parse
     * error" result. Any other list never throws: an absent, negative or non-numeric count reads
     * as 0, counts are capped to the list size, missing items stay empty and a list truncated
     * before a count slot reads that slot as an item (safe and bounded; only a broken core
     * result can cause it).
     */
    internal fun metaFromFields(f: List<String>): Meta {
        if (f.size < 6) return Meta(ok = false, error = "parse error")
        var i = 6
        fun count(): Int {
            val v = if (i < f.size) f[i].toIntOrNull() ?: 0 else 0
            i++
            return v.coerceIn(0, f.size)
        }
        fun items(n: Int): List<String> {
            val out = ArrayList<String>(minOf(n, maxOf(0, f.size - i)))
            for (k in 0 until n) {
                if (i < f.size) out.add(f[i])
                i++
            }
            return out
        }
        val configs = items(count())
        val splits = items(count())
        val nFiles = count()
        val files = ArrayList<Meta.ConfigFile>(minOf(nFiles, maxOf(0, (f.size - i) / 3)))
        for (k in 0 until nFiles) {
            val c = if (i < f.size) f[i] else ""
            val s = if (i + 1 < f.size) f[i + 1] else ""
            val p = if (i + 2 < f.size) f[i + 2] else ""
            i += 3
            files.add(Meta.ConfigFile(c, s, p))
        }
        return Meta(
            ok = true, id = f[0], sha = f[1], license = f[2], gated = f[3], lastModified = f[4],
            downloads = f[5].toIntOrNull() ?: 0, configs = configs, splits = splits, configFiles = files
        )
    }

    /** Lists files with real sizes from the Hugging Face tree API (never invented). */
    fun fetchTree(ctx: Context, id: String, rev: String): Pair<JSONArray, String?> {
        val out = JSONArray()
        var next: String? = "https://huggingface.co/api/datasets/$id/tree/$rev?recursive=true"
        var guard = 0
        while (next != null && guard < 20) {
            guard++
            val (code, body, link) = get(ctx, next)
            if (code != 200) return Pair(out, if (code == 0) NET_ERROR else "HTTP $code" + if (code == 401 || code == 403) " (gated: add token)" else "")
            runCatching {
                // v1.37.0: the Rust core parses the tree page; Kotlin only builds the rows.
                for (f in CoreNative.parseTree(body)) {
                    out.put(JSONObject()
                        .put("path", f.path)
                        .put("size", f.size)
                        .put("sha256", f.sha256)
                        .put("lfs", f.lfs))
                }
            }
            next = null
            if (link != null) {
                for (part in link.split(",")) {
                    if (part.contains("rel=\"next\"")) {
                        val m = Regex("<([^>]+)>").find(part)
                        if (m != null) next = m.groupValues[1]
                    }
                }
            }
        }
        return Pair(out, null)
    }

    /** SHA-256 of a file as 64 lowercase hex characters (v1.36.0: computed by the Rust core). */
    fun sha256File(f: File): String {
        val h = CoreNative.sha256File(f.absolutePath)
        if (!h.ok) throw IOException("cannot hash ${f.name}: ${h.error}")
        return h.sha256
    }

    /** SHA-256 of a SAF document: the Rust core reads it through a detached file descriptor. */
    private fun hashDocument(ctx: Context, uri: android.net.Uri): String? = runCatching {
        val pfd = ctx.contentResolver.openFileDescriptor(uri, "r") ?: return null
        val h = CoreNative.sha256Fd(pfd.detachFd())
        if (h.ok) h.sha256 else null
    }.getOrNull()

    /** Find a manifest entry with the same sha256 (cross-dataset dedup). */
    fun findDuplicate(m: JSONObject, sha: String, selfPath: String, selfId: String): String? {
        if (sha.isEmpty()) return null
        val arr = m.optJSONArray("files") ?: return null
        for (i in 0 until arr.length()) {
            val f = arr.getJSONObject(i)
            if (f.optString("status") != "verified") continue
            if (f.optString("sha256") == sha) {
                val tag = f.optString("id") + "/" + f.optString("path")
                if (tag != "$selfId/$selfPath") return tag
            }
        }
        return null
    }

    fun upsertEntry(m: JSONObject, entry: JSONObject) {
        val arr = m.optJSONArray("files") ?: JSONArray().also { m.put("files", it) }
        for (i in 0 until arr.length()) {
            val f = arr.getJSONObject(i)
            if (f.optString("id") == entry.optString("id") && f.optString("path") == entry.optString("path")) {
                arr.put(i, entry)
                return
            }
        }
        arr.put(entry)
    }

    /** Manifest entry written for a verified (or sha-mismatch) download. */
    private fun manifestEntry(id: String, rev: String, path: String, size: Long, expectedSha: String, sha: String,
                              category: String, license: String, config: String, split: String,
                              storage: String, uri: String, file: String): JSONObject =
        JSONObject()
            .put("id", id).put("revision", rev).put("path", path).put("size", size)
            .put("expectedSha256", expectedSha).put("sha256", sha)
            .put("category", category).put("license", license)
            .put("config", config).put("split", split)
            .put("storage", storage).put("uri", uri).put("file", file)
            .put("status", if (expectedSha.isNotEmpty() && !expectedSha.equals(sha, true)) "sha-mismatch" else "verified")
            .put("downloadedAt", System.currentTimeMillis())

    /** Dedup tag, manifest upsert + save, and the JSON result both download paths return. */
    private fun recordEntry(ctx: Context, manifest: JSONObject, entry: JSONObject): JSONObject {
        val dup = findDuplicate(manifest, entry.optString("sha256"), entry.optString("path"), entry.optString("id"))
        entry.put("dedup", dup?.let { "duplicate:$it" } ?: "unique")
        entry.put("tokens", 0)
        upsertEntry(manifest, entry)
        saveManifest(ctx, manifest)
        val ok = entry.optString("status") == "verified"
        return JSONObject().put("ok", ok).put("sha256", entry.optString("sha256")).put("dedup", entry.optString("dedup"))
            .put("error", if (ok) "" else "SHA-256 mismatch against LFS oid")
    }

    /**
     * Resumable download with size + SHA-256 verification. Uses the SAF tree when
     * configured (microSD), otherwise the app's external files directory.
     */
    fun download(ctx: Context, id: String, rev: String, path: String, expectedSize: Long, expectedSha: String,
                 category: String, license: String, config: String, split: String, onProgress: (Long, Long) -> Unit): JSONObject {
        val token = Storage.hfToken(ctx)
        val encPath = path.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
        val url = "https://huggingface.co/datasets/$id/resolve/$rev/$encPath"
        val safeName = path.replace('/', '_')
        val tree = Storage.safTree(ctx)
        if (tree == null) {
            return downloadToFile(ctx, url, token, id, rev, path, expectedSize, expectedSha, category, license, config, split, onProgress)
        }
        return runCatching {
            val root = DocumentFile.fromTreeUri(ctx, tree) ?: return JSONObject().put("ok", false).put("error", "SAF tree unavailable")
            var dir = root.findFile("ima") ?: root.createDirectory("ima") ?: return JSONObject().put("ok", false).put("error", "cannot create ima dir")
            val dsDirName = "raw_" + id.replace('/', '_')
            dir = dir.findFile(dsDirName) ?: dir.createDirectory(dsDirName) ?: return JSONObject().put("ok", false).put("error", "cannot create dataset dir")
            var part = dir.findFile("$safeName.part") ?: dir.createFile("application/octet-stream", "$safeName.part")
            if (part == null) return JSONObject().put("ok", false).put("error", "cannot create .part file")
            var have = part.length()
            if (have > expectedSize && expectedSize > 0) { part.delete(); part = dir.createFile("application/octet-stream", "$safeName.part")!!; have = 0 }
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 20000; conn.readTimeout = 60000; conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "IMA-Trainer/1.0 (Android)")
            if (token.isNotEmpty()) conn.setRequestProperty("Authorization", "Bearer $token")
            if (have > 0) conn.setRequestProperty("Range", "bytes=$have-")
            val code = conn.responseCode
            if (code == 401 || code == 403) { conn.disconnect(); return JSONObject().put("ok", false).put("error", "gated/unauthorized (HTTP $code)") }
            if (code != 200 && code != 206) { conn.disconnect(); return JSONObject().put("ok", false).put("error", "HTTP $code") }
            var total = have
            if (code == 200) have = 0
            if (code == 206) {
                val cr = conn.getHeaderField("Content-Range") ?: ""
                val m = Regex("/(\\d+)$").find(cr)
                if (m != null) total = m.groupValues[1].toLong()
            } else {
                total = conn.contentLengthLong.takeIf { it > 0 } ?: expectedSize
            }
            val pfd = ctx.contentResolver.openFileDescriptor(part.uri, "rw")
            if (pfd == null) { conn.disconnect(); return JSONObject().put("ok", false).put("error", "cannot open SAF file") }
            FileOutputStream(pfd.fileDescriptor).use { fos ->
                val ch = fos.channel
                ch.position(have)
                conn.inputStream.use { ins ->
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        val n = ins.read(buf)
                        if (n <= 0) break
                        fos.write(buf, 0, n)
                        have += n
                        onProgress(have, expectedSize)
                    }
                }
                fos.flush()
            }
            pfd.close()
            conn.disconnect()
            if (expectedSize > 0 && have != expectedSize) return JSONObject().put("ok", false).put("error", "size mismatch: got $have expected $expectedSize")
            // Verify SHA-256 by reading the SAF document back: the Rust core hashes the
            // detached file descriptor (v1.36.0) and closes it.
            val sha = hashDocument(ctx, part.uri)
                ?: return JSONObject().put("ok", false).put("error", "cannot read back the SAF file for SHA-256")
            val finalName = safeName
            var finalDoc = dir.findFile(finalName)
            if (finalDoc != null) finalDoc.delete()
            var renamed = part.renameTo(finalName)
            if (!renamed) {
                finalDoc = dir.createFile("application/octet-stream", finalName)
                if (finalDoc != null) {
                    ctx.contentResolver.openOutputStream(finalDoc.uri)?.use { o ->
                        ctx.contentResolver.openInputStream(part.uri)?.use { i -> i.copyTo(o) }
                    }
                    part.delete(); renamed = true
                }
            }
            val manifest = loadManifest(ctx)
            val entry = manifestEntry(id, rev, path, have, expectedSha, sha, category, license, config, split, "saf",
                finalDoc?.uri?.toString() ?: part.uri.toString(), "saf:ima/raw_${id.replace('/', '_')}/$safeName")
            return recordEntry(ctx, manifest, entry)
        }.getOrElse { JSONObject().put("ok", false).put("error", NetError.text(it)) }
    }

    private fun downloadToFile(ctx: Context, url: String, token: String, id: String, rev: String, path: String,
                               expectedSize: Long, expectedSha: String, category: String, license: String,
                               config: String, split: String, onProgress: (Long, Long) -> Unit): JSONObject {
        return runCatching {
            val dir = Storage.appRawDir(ctx, id)
            val safeName = path.replace('/', '_')
            val part = File(dir, "$safeName.part")
            val finalF = File(dir, safeName)
            var have = if (part.exists()) part.length() else 0L
            if (have > expectedSize && expectedSize > 0) { part.delete(); have = 0 }
            val conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 20000; conn.readTimeout = 60000; conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "IMA-Trainer/1.0 (Android)")
            if (token.isNotEmpty()) conn.setRequestProperty("Authorization", "Bearer $token")
            if (have > 0) conn.setRequestProperty("Range", "bytes=$have-")
            val code = conn.responseCode
            if (code == 401 || code == 403) { conn.disconnect(); return JSONObject().put("ok", false).put("error", "gated/unauthorized (HTTP $code)") }
            if (code != 200 && code != 206) { conn.disconnect(); return JSONObject().put("ok", false).put("error", "HTTP $code") }
            if (code == 200) { have = 0 }
            java.io.RandomAccessFile(part, "rw").use { raf ->
                raf.seek(have)
                conn.inputStream.use { ins ->
                    val buf = ByteArray(1 shl 16)
                    while (true) {
                        val n = ins.read(buf)
                        if (n <= 0) break
                        raf.write(buf, 0, n)
                        have += n
                        onProgress(have, expectedSize)
                    }
                }
            }
            conn.disconnect()
            if (expectedSize > 0 && have != expectedSize) return JSONObject().put("ok", false).put("error", "size mismatch: got $have expected $expectedSize")
            val sha = sha256File(part)
            if (finalF.exists()) finalF.delete()
            if (!part.renameTo(finalF)) return JSONObject().put("ok", false).put("error", "rename failed")
            val manifest = loadManifest(ctx)
            val entry = manifestEntry(id, rev, path, have, expectedSha, sha, category, license, config, split, "app", "", finalF.absolutePath)
            return recordEntry(ctx, manifest, entry)
        }.getOrElse { JSONObject().put("ok", false).put("error", NetError.text(it)) }
    }
}
