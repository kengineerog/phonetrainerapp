package com.iqmax.ima

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.system.Os
import android.system.OsConstants
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** Global engine controller: owns the native session pointer and training thread. */
object Engine {
    lateinit var app: Context
    @Volatile var ptr: Long = 0L
    @Volatile var training = false
    @Volatile var statusJson: String = "{}"
    @Volatile var phase: String = "idle"
    private val main = Handler(Looper.getMainLooper())
    var onTrainingEnd: ((String) -> Unit)? = null
    /** Guards the native session pointer: short calls take the read lock; resetSession takes the write lock for the swap. */
    private val sessionLock = java.util.concurrent.locks.ReentrantReadWriteLock()
    private const val TRAINING_BUSY = "A training run is active. Wait for it to end or stop it first."

    private inline fun <T> withSession(block: (Long) -> T): T {
        val r = sessionLock.readLock(); r.lock()
        try { return block(ensure()) } finally { r.unlock() }
    }

    /**
     * Runs [block] with the session under the read lock, only when no training is active. Returns null
     * when training is active. A training start needs the write lock, so it cannot begin while [block]
     * runs; a model-changing call (checkpoint load/save, generation) can therefore never touch the
     * model in the middle of a training run.
     */
    private inline fun <T> withModelIfIdle(block: (Long) -> T): T? {
        if (training) return null
        val r = sessionLock.readLock(); r.lock()
        try {
            if (training) return null
            return block(ensure())
        } finally { r.unlock() }
    }

    fun init(ctx: Context) {
        app = ctx.applicationContext
        ensure()
        val p = Storage.prefs(app)
        withSession { Native.setSchedulerProfile(it, p.getInt("sched_profile", 1)) }
        val ex = p.getInt("excluded_core", -1)
        if (ex != -1) withSession { Native.schedulerRefresh(it, ex) }
    }

    @Synchronized
    fun ensure(): Long {
        if (ptr == 0L) ptr = Native.create()
        return ptr
    }

    /**
     * Replaces the native session with a new one that has fresh deterministic weights (the same
     * seed as a new app process). The new session is built off the lock and the pointer swap is
     * brief. Returns null on success, or a short reason on failure: training is active, or the new
     * session could not be created (the current session is kept then).
     * Blocking: call off the UI thread.
     */
    fun resetSession(): String? {
        if (training) return "a training run is active"
        val fresh = try { Native.create() } catch (e: Throwable) { 0L }
        if (fresh == 0L) return "the new session could not be created (not enough memory); the current session is unchanged"
        runCatching {
            val p = Storage.prefs(app)
            Native.setSchedulerProfile(fresh, p.getInt("sched_profile", 1))
            val ex = p.getInt("excluded_core", -1)
            if (ex != -1) Native.schedulerRefresh(fresh, ex)
        }
        var old = 0L
        var busy = false
        val wl = sessionLock.writeLock(); wl.lock()
        try {
            if (training) busy = true else { old = ptr; ptr = fresh }
        } finally { wl.unlock() }
        if (busy) { runCatching { Native.destroy(fresh) }; return "a training run is active" }
        if (old != 0L) runCatching { Native.destroy(old) }
        return null
    }

    /** Fresh status from the native session. It never waits on a session swap: during one it returns the last saved status. */
    fun refreshStatus(): JSONObject {
        return try {
            val rl = sessionLock.readLock()
            if (!rl.tryLock()) return JSONObject(statusJson).put("state", phase)
            try { JSONObject(Native.statusJson(ensure())) } finally { rl.unlock() }
        } catch (e: Exception) { JSONObject().put("state", "idle") }
    }

    fun setConfig(json: String): Boolean = withSession { Native.setConfig(it, json) }

    fun configJson(): JSONObject = try { withSession { JSONObject(Native.configJson(it)) } } catch (e: Exception) { JSONObject() }

    fun checkpointsDir(): File = File(app.filesDir, "checkpoints").apply { mkdirs() }
    fun checkpointRunDir(name: String): File = File(checkpointsDir(), name).apply { mkdirs() }
    fun tokenizedDir(): File = File(app.filesDir, "tokenized").apply { mkdirs() }
    fun logsDir(): File = File(app.filesDir, "experiments").apply { mkdirs() }

    /** Records the frozen tokenizer lock hash next to a checkpoint (sidecar, not part of the native manifest). */
    fun writeVocabLock(dir: File) {
        runCatching {
            val hash = Tokenizer.info(app).optString("hash", "")
            if (hash.isNotEmpty()) File(dir, "vocab.lock").writeText(hash + "\n")
        }
    }

    /** Writes a checkpoint. Refused with a JSON error while training is active (it would race the training thread). */
    fun saveCheckpoint(name: String): JSONObject {
        val dir = checkpointRunDir(name)
        val r = withModelIfIdle { JSONObject(Native.saveCheckpoint(it, dir.absolutePath, name)) }
            ?: return JSONObject().put("ok", false).put("error", TRAINING_BUSY)
        if (r.optBoolean("ok")) writeVocabLock(dir)
        return r
    }

    /** Loads and verifies a checkpoint. Refused with a JSON error while training is active. */
    fun loadCheckpoint(dir: String): JSONObject =
        withModelIfIdle { JSONObject(Native.loadCheckpoint(it, dir)) }
            ?: JSONObject().put("ok", false).put("error", TRAINING_BUSY)

    /** Greedy generation. [vocabMin]..[vocabMax] masks picks to ids that decode with the built vocabulary (0/0 = all 256K ids). Refused with an error while training is active. */
    fun generate(prompt: IntArray, maxTokens: Int, scope: Int, domain: Int, vocabMin: Int = 0, vocabMax: Int = 0): JSONObject =
        withModelIfIdle { JSONObject(Native.generate(it, prompt, maxTokens, scope, 0, domain, vocabMin, vocabMax)) }
            ?: JSONObject().put("error", TRAINING_BUSY).put("tokens", JSONArray())

    fun applyScheduler(profile: Int, excludedCore: Int) {
        Storage.prefs(app).edit().putInt("sched_profile", profile).putInt("excluded_core", excludedCore).apply()
        withSession {
            Native.setSchedulerProfile(it, profile)
            Native.schedulerRefresh(it, excludedCore)
            Native.setSchedulerProfile(it, profile)
        }
    }

    /** CPU scheduler topology JSON (for the Hardware screen). */
    fun schedulerJson(): JSONObject = withSession { JSONObject(Native.schedulerJson(it)) }

    /** CPU binary-matvec micro-benchmark (for the Hardware screen). Holds the read lock while it runs. */
    fun benchCpu(rows: Int, cols: Int, iters: Int): JSONObject = withSession { JSONObject(Native.benchCpu(it, rows, cols, iters)) }

    fun startTraining(tokenFile: File, maxChunks: Int, chunkTokens: Int, ckptEvery: Int,
                      resumeTokens: Long, name: String, onDone: (JSONObject) -> Unit) =
        startTrainingSource(maxChunks, chunkTokens, ckptEvery, resumeTokens, name, onDone) {
            ParcelFileDescriptor.open(tokenFile, ParcelFileDescriptor.MODE_READ_ONLY)
        }

    /** Tokenized stream opened through the Storage Access Framework (microSD or any SAF tree). */
    fun startTrainingUri(uri: Uri, maxChunks: Int, chunkTokens: Int, ckptEvery: Int,
                         resumeTokens: Long, name: String, onDone: (JSONObject) -> Unit) =
        startTrainingSource(maxChunks, chunkTokens, ckptEvery, resumeTokens, name, onDone) {
            app.contentResolver.openFileDescriptor(uri, "r") ?: throw RuntimeException("cannot open tokenized file")
        }

    private fun startTrainingSource(maxChunks: Int, chunkTokens: Int, ckptEvery: Int, resumeTokens: Long,
                                    name: String, onDone: (JSONObject) -> Unit,
                                    open: () -> ParcelFileDescriptor) {
        if (training) return
        var p = 0L
        val wl = sessionLock.writeLock(); wl.lock()
        try {
            if (training) return
            training = true
            phase = "starting"
            p = ensure()
        } finally { wl.unlock() }
        val ckptDir = checkpointRunDir(name).absolutePath
        Thread {
            var result = "{}"
            try {
                val pfd = open()
                if (resumeTokens > 0) Os.lseek(pfd.fileDescriptor, resumeTokens * 4L, OsConstants.SEEK_SET)
                val fd = pfd.detachFd()
                result = Native.trainSession(p, fd, maxChunks, chunkTokens, ckptEvery, ckptDir, name)
            } catch (t: Throwable) {
                result = JSONObject().put("state", "error").put("error", t.message ?: t.toString()).toString()
            }
            statusJson = result
            phase = try { JSONObject(result).optString("state", "done") } catch (e: Exception) { "done" }
            training = false
            if (phase == "done" || phase == "stopped") writeVocabLock(File(ckptDir))
            main.post {
                val jo = try { JSONObject(result) } catch (e: Exception) { JSONObject() }
                onDone(jo)
                onTrainingEnd?.invoke(result)
            }
        }.start()
    }

    fun pause(pause: Boolean) { withSession { Native.requestPause(it, pause) } }
    fun stop() { withSession { Native.requestStop(it) } }
}

/** Storage budgets, SAF root and settings. */
object Storage {
    const val GB = 1024L * 1024L * 1024L
    val BUDGETS: List<Pair<String, Long>> = listOf(
        "Training datasets" to 100L * GB,
        "Checkpoints & weights" to 20L * GB,
        "Tokenization & preprocessing" to 15L * GB,
        "Experiments & logs" to 10L * GB,
        "Reserved" to 25L * GB
    )

    fun prefs(ctx: Context) = ctx.getSharedPreferences("ima_settings", Context.MODE_PRIVATE)

    fun safTree(ctx: Context): Uri? = prefs(ctx).getString("saf_tree", null)?.let { runCatching { Uri.parse(it) }.getOrNull() }

    fun setSafTree(ctx: Context, uri: Uri?) {
        val old = safTree(ctx)
        prefs(ctx).edit().apply {
            if (uri == null) remove("saf_tree") else putString("saf_tree", uri.toString())
        }.apply()
        // Give up the persisted grant on the previous folder (for example after switching to internal storage).
        if (old != null && old != uri) runCatching {
            ctx.contentResolver.releasePersistableUriPermission(old,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    /** Where raw datasets and tokenized streams go: the user's SAF tree (normally microSD) or internal app storage. */
    data class Target(val saf: Boolean, val ok: Boolean, val removable: Boolean, val label: String,
                      val freeBytes: Long, val totalBytes: Long, val freeKnown: Boolean)

    private fun statvfs(path: String): Pair<Long, Long>? = try {
        val st = Os.statvfs(path)
        Pair(st.f_bavail * st.f_frsize, st.f_blocks * st.f_frsize)
    } catch (e: Exception) { null }

    private fun treeVolume(ctx: Context, tree: Uri): StorageVolume? = try {
        val prefix = DocumentsContract.getTreeDocumentId(tree).substringBefore(':', "")
        if (prefix.isEmpty() || prefix.equals("primary", true)) null
        else {
            val sm = ctx.getSystemService(Context.STORAGE_SERVICE) as StorageManager
            sm.storageVolumes.firstOrNull { it.uuid != null && it.uuid.equals(prefix, true) }
        }
    } catch (e: Exception) { null }

    fun target(ctx: Context): Target {
        val tree = safTree(ctx)
        if (tree == null) {
            val (free, total) = freeBytes(ctx)
            return Target(false, true, false, "internal app storage", free, total, true)
        }
        val granted = ctx.contentResolver.persistedUriPermissions.any {
            it.uri.toString() == tree.toString() && it.isReadPermission && it.isWritePermission
        }
        val vol = treeVolume(ctx, tree)
        val removable = vol?.isRemovable ?: false
        val vlabel = runCatching { vol?.getDescription(ctx) }.getOrNull()?.takeIf { it.isNotBlank() } ?: vol?.uuid ?: ""
        val label = when {
            !granted -> "SAF folder (permission lost — choose the folder again)"
            removable -> "microSD ($vlabel)"
            else -> "SAF folder"
        }
        val stat = if (granted && removable) vol?.uuid?.let { statvfs("/storage/$it") } else null
        val (ifree, itotal) = if (!removable) freeBytes(ctx) else Pair(0L, 0L)
        return Target(true, granted, removable, label,
            stat?.first ?: if (removable) 0L else ifree,
            stat?.second ?: if (removable) 0L else itotal,
            if (removable) stat != null else true)
    }

    /** Root "ima" folder inside the chosen SAF tree; created when [create] is true. */
    fun safIma(ctx: Context, create: Boolean): DocumentFile? {
        val tree = safTree(ctx) ?: return null
        if (!ctx.contentResolver.persistedUriPermissions.any { it.uri.toString() == tree.toString() && it.isWritePermission }) return null
        val root = runCatching { DocumentFile.fromTreeUri(ctx, tree) }.getOrNull() ?: return null
        if (!root.exists()) return null
        return root.findFile("ima") ?: if (create) root.createDirectory("ima") else null
    }

    /** Raw dataset files under ima/raw_<dataset>/ on the SAF tree (document, dataset folder suffix). */
    fun safRawDocs(ctx: Context): List<Pair<DocumentFile, String>> {
        val out = ArrayList<Pair<DocumentFile, String>>()
        val ima = safIma(ctx, false) ?: return out
        val dirs = runCatching { ima.listFiles() }.getOrNull() ?: return out
        for (d in dirs) {
            val name = d.name ?: continue
            if (!d.isDirectory || !name.startsWith("raw_")) continue
            for (f in runCatching { d.listFiles() }.getOrNull() ?: emptyArray()) {
                if (f.isFile && f.length() > 0 && !(f.name ?: "").endsWith(".part")) out.add(Pair(f, name.removePrefix("raw_")))
            }
        }
        return out
    }

    /** Tokenized streams (.tokens) under ima/tokenized/ on the SAF tree. */
    fun safTokenDocs(ctx: Context): List<DocumentFile> {
        val ima = safIma(ctx, false) ?: return emptyList()
        val dir = ima.findFile("tokenized") ?: return emptyList()
        if (!dir.isDirectory) return emptyList()
        return (runCatching { dir.listFiles() }.getOrNull() ?: emptyArray()).filter { it.isFile && (it.name ?: "").endsWith(".tokens") }
    }

    fun safTokenDir(ctx: Context, create: Boolean): DocumentFile? {
        val ima = safIma(ctx, create) ?: return null
        return ima.findFile("tokenized") ?: if (create) ima.createDirectory("tokenized") else null
    }

    fun hfToken(ctx: Context): String = prefs(ctx).getString("hf_token", "") ?: ""

    fun appRawDir(ctx: Context, datasetId: String): File =
        File((ctx.getExternalFilesDir(null) ?: ctx.filesDir), "raw/${datasetId.replace('/', '_')}").apply { mkdirs() }

    fun freeBytes(ctx: Context): Pair<Long, Long> {
        val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        return try {
            val st = StatFs(dir.absolutePath)
            Pair(st.availableBytes, st.totalBytes)
        } catch (e: Exception) { Pair(0L, 0L) }
    }

    fun usage(ctx: Context): JSONObject {
        val t = target(ctx)
        val m = Datasets.loadManifest(ctx)
        var dsBytes = 0L
        val files = m.optJSONArray("files") ?: JSONArray()
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            if (f.optString("status") == "verified") dsBytes += f.optLong("size", 0)
        }
        val ckptBytes = Engine.checkpointsDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        var prepBytes = Engine.tokenizedDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        if (t.saf && t.ok) prepBytes += safTokenDocs(ctx).sumOf { it.length() }
        val logBytes = Engine.logsDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return JSONObject()
            .put("freeBytes", t.freeBytes).put("totalBytes", t.totalBytes)
            .put("freeKnown", t.freeKnown).put("targetLabel", t.label)
            .put("targetSaf", t.saf).put("targetRemovable", t.removable)
            .put("datasetsBytes", dsBytes).put("checkpointsBytes", ckptBytes)
            .put("prepBytes", prepBytes).put("logsBytes", logBytes)
            .put("saf", Storage.safTree(ctx)?.toString() ?: "")
    }
}

/** Hugging Face dataset catalogue, API access, resumable verified downloads and manifest. */
object Datasets {
    data class Entry(val id: String, val category: String, val note: String)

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
    fun configSplitIndex(meta: JSONObject): ConfigSplitIndex {
        val configs = ArrayList<String>()
        val splits = ArrayList<String>()
        val patterns = ArrayList<ConfigSplitIndex.Pattern>()
        val ca = meta.optJSONArray("configs")
        if (ca != null) for (i in 0 until ca.length()) ca.optString(i, "").takeIf { it.isNotEmpty() }?.let { configs.add(it) }
        val sa = meta.optJSONArray("splits")
        if (sa != null) for (i in 0 until sa.length()) sa.optString(i, "").takeIf { it.isNotEmpty() }?.let { splits.add(it) }
        val pa = meta.optJSONArray("configFiles")
        if (pa != null) for (i in 0 until pa.length()) {
            val o = pa.optJSONObject(i) ?: continue
            patterns.add(ConfigSplitIndex.Pattern(o.optString("path"), o.optString("config"), o.optString("split")))
        }
        return ConfigSplitIndex(configs, splits, patterns)
    }

    private fun get(ctx: Context, url: String, token: String? = null, connectMs: Int = 20000, readMs: Int = 40000): Triple<Int, String, String?> {
        val c = URL(url).openConnection() as HttpURLConnection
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
        c.disconnect()
        return Triple(code, s, link)
    }

    fun search(ctx: Context, query: String): JSONArray {
        val (code, body, _) = get(ctx, "https://huggingface.co/api/datasets?search=" + URLEncoder.encode(query, "UTF-8") + "&limit=20&sort=downloads&direction=-1")
        val out = JSONArray()
        if (code == 200) {
            runCatching {
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    out.put(JSONObject().put("id", o.optString("id")).put("downloads", o.optInt("downloads")).put("likes", o.optInt("likes")))
                }
            }
        }
        return out
    }

    /**
     * Dataset metadata: id, revision, license, gated flag, plus the config and split names and
     * the card's `configs[].data_files` path patterns (`configFiles`). The names come from the
     * datasets-server splits list and the card (`configs`, `dataset_info`); a name neither source
     * reports is left out.
     */
    fun fetchMeta(ctx: Context, id: String): JSONObject {
        val (code, body, _) = get(ctx, "https://huggingface.co/api/datasets/$id")
        if (code != 200) {
            return JSONObject().put("ok", false).put("error", if (code == 401 || code == 403) "gated or unauthorized (HTTP $code): add a read token in Settings" else "HTTP $code")
        }
        return runCatching {
            val o = JSONObject(body)
            val card = o.optJSONObject("cardData") ?: JSONObject()
            val license = card.optString("license", "") + (if (card.optJSONArray("license_name") != null) "" else "")
            val cardCfg = LinkedHashSet<String>()
            val cardSpl = LinkedHashSet<String>()
            val cfgFiles = JSONArray()
            // Card file patterns (config -> glob -> split) and the card's config/split names.
            val cfgs = card.optJSONArray("configs")
            if (cfgs != null) for (i in 0 until cfgs.length()) {
                val c = cfgs.optJSONObject(i) ?: continue
                val name = c.optString("config_name", c.optString("name", ""))
                if (name.isNotEmpty()) cardCfg.add(name)
                val dfs = c.optJSONArray("data_files")
                if (dfs != null) for (j in 0 until dfs.length()) {
                    val d = dfs.optJSONObject(j) ?: continue
                    val p = d.optString("path", "")
                    val s = d.optString("split", "")
                    if (name.isNotEmpty() && p.isNotEmpty()) cfgFiles.put(JSONObject().put("config", name).put("split", s).put("path", p))
                    if (s.isNotEmpty()) cardSpl.add(s)
                }
            }
            val addInfo: (JSONObject) -> Unit = { di ->
                val name = di.optString("config_name", "")
                if (name.isNotEmpty()) cardCfg.add(name)
                val sp = di.optJSONArray("splits")
                if (sp != null) for (j in 0 until sp.length()) {
                    val s = sp.optJSONObject(j)?.optString("name", "") ?: ""
                    if (s.isNotEmpty()) cardSpl.add(s)
                }
            }
            val diArr = card.optJSONArray("dataset_info")
            if (diArr != null) for (i in 0 until diArr.length()) diArr.optJSONObject(i)?.let(addInfo)
            card.optJSONObject("dataset_info")?.let(addInfo)
            // Served (config, split) pairs from the datasets-server; card names fill gaps.
            val srvCfg = LinkedHashSet<String>()
            val srvSpl = LinkedHashSet<String>()
            // Short timeouts: inspect and the Automatic prototype must not wait long on this service.
            val splitsUrl = "https://datasets-server.huggingface.co/splits?dataset=" + URLEncoder.encode(id, "UTF-8").replace("+", "%20")
            val (scode, sbody, _) = runCatching { get(ctx, splitsUrl, connectMs = 4000, readMs = 8000) }.getOrElse { Triple(0, "", null) }
            if (scode == 200) runCatching {
                val arr = JSONObject(sbody).optJSONArray("splits") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val s = arr.optJSONObject(i) ?: continue
                    val c = s.optString("config", ""); val sp = s.optString("split", "")
                    if (c.isNotEmpty()) srvCfg.add(c)
                    if (sp.isNotEmpty()) srvSpl.add(sp)
                }
            }
            val cfgNames = LinkedHashSet<String>().apply { addAll(srvCfg); addAll(cardCfg) }
            val splNames = LinkedHashSet<String>().apply { addAll(srvSpl); addAll(cardSpl) }
            JSONObject()
                .put("ok", true).put("id", id).put("sha", o.optString("sha", o.optString("lastModified", "")))
                .put("license", if (license.isEmpty()) "(not declared in cardData)" else license)
                .put("gated", o.optString("gated", "false"))
                .put("lastModified", o.optString("lastModified", ""))
                .put("downloads", o.optInt("downloads", 0))
                .put("configs", JSONArray(cfgNames))
                .put("splits", JSONArray(splNames))
                .put("configFiles", cfgFiles)
        }.getOrElse { JSONObject().put("ok", false).put("error", "parse error") }
    }

    /** Lists files with real sizes from the Hugging Face tree API (never invented). */
    fun fetchTree(ctx: Context, id: String, rev: String): Pair<JSONArray, String?> {
        val out = JSONArray()
        var next: String? = "https://huggingface.co/api/datasets/$id/tree/$rev?recursive=true"
        var guard = 0
        while (next != null && guard < 20) {
            guard++
            val (code, body, link) = get(ctx, next)
            if (code != 200) return Pair(out, "HTTP $code" + if (code == 401 || code == 403) " (gated: add token)" else "")
            runCatching {
                val arr = JSONArray(body)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    if (o.optString("type") != "file") continue
                    val lfs = o.optJSONObject("lfs")
                    out.put(JSONObject()
                        .put("path", o.optString("path"))
                        .put("size", lfs?.optLong("size", o.optLong("size", 0)) ?: o.optLong("size", 0))
                        .put("sha256", lfs?.optString("oid", "") ?: "")
                        .put("lfs", lfs != null))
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

    fun sha256File(f: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(f).use { ins ->
            val buf = ByteArray(1 shl 16)
            while (true) {
                val n = ins.read(buf)
                if (n <= 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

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
            // Verify SHA-256 by reading the SAF document back.
            val md = MessageDigest.getInstance("SHA-256")
            ctx.contentResolver.openInputStream(part.uri)?.use { ins ->
                val buf = ByteArray(1 shl 16)
                while (true) { val n = ins.read(buf); if (n <= 0) break; md.update(buf, 0, n) }
            }
            val sha = md.digest().joinToString("") { "%02x".format(it) }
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
        }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: it.toString()) }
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
        }.getOrElse { JSONObject().put("ok", false).put("error", it.message ?: it.toString()) }
    }
}

/** Tokenizer handle management and bounded-memory streaming tokenization. */
object Tokenizer {
    @Volatile var handle: Long = 0L

    fun vocabFile(ctx: Context): File = File(ctx.filesDir, "vocab/ima_256k.imavocab").apply { parentFile?.mkdirs() }

    @Synchronized
    fun load(ctx: Context): Boolean {
        val f = vocabFile(ctx)
        if (!f.exists()) return false
        if (handle != 0L) { TokNative.nativeFree(handle); handle = 0L }
        handle = TokNative.nativeLoad(f.absolutePath)
        return handle != 0L
    }

    fun info(ctx: Context): JSONObject {
        if (handle == 0L) load(ctx)
        if (handle == 0L) return JSONObject().put("loaded", false)
        return runCatching { JSONObject(TokNative.nativeInfo(handle)) }.getOrElse { JSONObject().put("loaded", false) }
    }

    fun encode(text: String): IntArray = if (handle != 0L) TokNative.nativeEncode(handle, text.toByteArray(Charsets.UTF_8)) ?: IntArray(0) else IntArray(0)

    fun decode(ids: IntArray): String = if (handle != 0L) String(TokNative.nativeDecode(handle, ids) ?: ByteArray(0), Charsets.UTF_8) else ""

    private fun writeLe(buf: ByteArrayOutputStream, v: Int) {
        buf.write(v and 0xFF); buf.write((v ushr 8) and 0xFF); buf.write((v ushr 16) and 0xFF); buf.write((v ushr 24) and 0xFF)
    }

    /**
     * Stream layout must match `encode_file_streaming_fmt` in `tokenizer/src/lib.rs` (JNI
     * `nativeEncodeFile`): change both together. Host tests compare the Rust encoder with this
     * rule (`tokenizer/src/lib.rs` `stream_tests`).
     */
    private fun encodeTo(input: InputStream, out: OutputStream, vocab: Long, codeDomain: Boolean,
                         onProgress: (Long, Long) -> Unit): Pair<Long, Long> {
        var bytesRead = 0L
        var emitted = 0L
        var sinceEos = 0
        val pending = ByteArrayOutputStream()
        fun emitIds(ids: IntArray, o: OutputStream) {
            val b = ByteArrayOutputStream(ids.size * 4)
            for (id in ids) {
                writeLe(b, id)
                emitted++
                sinceEos++
                if (sinceEos >= 512) { writeLe(b, 2); sinceEos = 0 }
            }
            o.write(b.toByteArray())
        }
        fun special(id: Int, o: OutputStream) { val b = ByteArrayOutputStream(); writeLe(b, id); o.write(b.toByteArray()) }
        special(1, out) // <bos>
        if (codeDomain) special(7, out) // <|code|>
        val chunk = ByteArray(1 shl 18)
        while (true) {
            val n = input.read(chunk)
            if (n <= 0) break
            bytesRead += n
            pending.write(chunk, 0, n)
            if (pending.size() >= (1 shl 19)) {
                val arr = pending.toByteArray()
                var cut = arr.size - 1
                while (cut > 0 && !arr[cut].toInt().toChar().isWhitespace()) cut--
                if (cut <= 0) cut = arr.size
                val ids = TokNative.nativeEncode(vocab, arr.copyOfRange(0, cut)) ?: IntArray(0)
                emitIds(ids, out)
                pending.reset()
                pending.write(arr, cut, arr.size - cut)
                onProgress(bytesRead, emitted)
            }
        }
        if (pending.size() > 0) {
            val ids = TokNative.nativeEncode(vocab, pending.toByteArray()) ?: IntArray(0)
            emitIds(ids, out)
        }
        if (codeDomain) special(8, out) // <|/code|>
        special(2, out) // <eos>
        out.flush()
        return Pair(bytesRead, emitted)
    }

    /**
     * Streaming tokenization: 256 KiB bounded read buffer, split at whitespace,
     * emits int32 LE token ids with <bos> and periodic <eos> boundaries so the
     * engine can derive ACL scope/boundary hints from document structure.
     */
    fun tokenizeStream(input: InputStream, outFile: File, vocab: Long, codeDomain: Boolean,
                       onProgress: (Long, Long) -> Unit): JSONObject {
        val tmp = File(outFile.absolutePath + ".tmp")
        return try {
            val (bytes, tokens) = FileOutputStream(tmp).use { fos ->
                encodeTo(input, BufferedOutputStream(fos, 1 shl 17), vocab, codeDomain, onProgress)
            }
            if (outFile.exists()) outFile.delete()
            if (!tmp.renameTo(outFile)) {
                tmp.delete()
                JSONObject().put("ok", false).put("error", "rename failed")
            } else JSONObject().put("ok", true).put("bytes", bytes).put("tokens", tokens).put("file", outFile.absolutePath)
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            JSONObject().put("ok", false).put("error", t.message ?: t.toString())
        }
    }

    /** Same streaming tokenization, but the caller opens the output (for example a SAF document on microSD). */
    fun tokenizeStreamTo(input: InputStream, openOut: () -> OutputStream?, vocab: Long, codeDomain: Boolean,
                         onProgress: (Long, Long) -> Unit): JSONObject {
        return try {
            val os = openOut() ?: return JSONObject().put("ok", false).put("error", "cannot open tokenized output")
            val (bytes, tokens) = BufferedOutputStream(os, 1 shl 17).use { out ->
                encodeTo(input, out, vocab, codeDomain, onProgress)
            }
            JSONObject().put("ok", true).put("bytes", bytes).put("tokens", tokens)
        } catch (t: Throwable) {
            JSONObject().put("ok", false).put("error", t.message ?: t.toString())
        }
    }

    /**
     * Parallel file tokenization in the native Rust encoder (internal files only; the Rust encoder
     * reads and writes filesystem paths). Writes the same stream layout as [tokenizeStream]:
     * <bos>, optional <|code|>, an <eos> after every 512 text tokens, <|/code|> if [codeDomain],
     * final <eos>. Uses min(4, cores) threads. Returns {ok, bytes, tokens, ms, threads, file} or
     * {ok:false, error}; tokens counts the text token ids only (the markers are extra ids).
     */
    fun encodeFileParallel(ctx: Context, input: File, outFile: File, codeDomain: Boolean,
                           onProgress: (Long, Long) -> Unit): JSONObject {
        val vocab = vocabFile(ctx)
        if (!vocab.exists()) return JSONObject().put("ok", false).put("error", "vocabulary not built")
        val threads = minOf(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
        val cb = object : EncodeProgress {
            override fun onProgress(read: Long, written: Long) { onProgress(read, written) }
        }
        fun cleanup() { runCatching { File(outFile.absolutePath + ".tmp").delete() } }
        val raw = try {
            TokNative.nativeEncodeFile(input.absolutePath, outFile.absolutePath, vocab.absolutePath, threads, "", codeDomain, 512, cb)
        } catch (t: Throwable) {
            cleanup()
            return JSONObject().put("ok", false).put("error", t.message ?: t.toString())
        }
        val r = runCatching { JSONObject(raw) }.getOrElse {
            cleanup()
            return JSONObject().put("ok", false).put("error", "native encoder returned unreadable JSON")
        }
        if (!r.optBoolean("ok")) {
            cleanup()
            return JSONObject().put("ok", false).put("error", r.optString("error", "encode failed"))
        }
        return JSONObject().put("ok", true).put("bytes", r.optLong("bytesRead")).put("tokens", r.optLong("tokens"))
            .put("ms", r.optDouble("ms", 0.0)).put("threads", r.optInt("threads", threads)).put("file", outFile.absolutePath)
    }
}

/** A tokenized stream for experiments: an internal file or a SAF (microSD) document. */
data class TokenSrc(val name: String, val file: File?, val uri: Uri?)
data class Arm(val label: String, val configJson: String, val useB: Boolean = false, val chunkTokens: Int? = null)
data class ExperimentDef(val id: Int, val title: String, val question: String, val arms: List<Arm>, val note: String = "")

/** The 12 controlled experiments with reproducible configurations. */
object Experiments {
    private fun cfg(vararg over: Pair<String, Any>): String {
        val o = JSONObject()
        o.put("optimizer", "diode").put("engramEnabled", true).put("engramNgramEnabled", true)
            .put("engramAssocEnabled", true).put("recurrentEnabled", true).put("adaptiveDepth", true)
            .put("fixedCycles", 2).put("maxCycles", 4).put("mtpEnabled", true).put("aclEnabled", true)
            .put("binaryKvCache", true)
        for ((k, v) in over) o.put(k, v)
        return o.toString()
    }

    val DEFS: List<ExperimentDef> = listOf(
        ExperimentDef(1, "Recurrent vs non-recurrent", "Does shared recurrent depth improve loss per token?", listOf(
            Arm("Recurrent", cfg("recurrentEnabled" to true)),
            Arm("Non-recurrent", cfg("recurrentEnabled" to false))
        )),
        ExperimentDef(2, "Engram vs no Engram", "Effect of the 64M-parameter Engram memory.", listOf(
            Arm("Engram on", cfg("engramEnabled" to true)),
            Arm("Engram off", cfg("engramEnabled" to false))
        )),
        ExperimentDef(3, "Hashed-only vs hybrid Engram", "Contribution of learned associative memory.", listOf(
            Arm("Hybrid (hashed+assoc)", cfg("engramAssocEnabled" to true)),
            Arm("Hashed-only", cfg("engramAssocEnabled" to false))
        )),
        ExperimentDef(4, "Adaptive vs fixed depth", "Controller-selected cycles vs always 4 cycles.", listOf(
            Arm("Adaptive", cfg("adaptiveDepth" to true)),
            Arm("Fixed depth 4", cfg("adaptiveDepth" to false, "fixedCycles" to 4))
        )),
        ExperimentDef(5, "MTP vs ordinary autoregressive", "Auxiliary multi-token prediction objective.", listOf(
            Arm("MTP on", cfg("mtpEnabled" to true)),
            Arm("MTP off", cfg("mtpEnabled" to false))
        )),
        ExperimentDef(6, "ACL vs fixed completion length", "Completion scope/boundary controllers enabled vs disabled.", listOf(
            Arm("ACL on", cfg("aclEnabled" to true)),
            Arm("ACL off", cfg("aclEnabled" to false))
        )),
        ExperimentDef(7, "Binary vs higher-precision reference", "Requires an external FP reference implementation.", emptyList(),
            note = "Not run in-app: IMA never silently substitutes floating-point weights. Use the exported binary checkpoint with an external research reference; the binary KV-cache comparison is experiment 11."),
        ExperimentDef(8, "Natural language vs programming", "Compare the same configuration on a language token file and a code token file.", listOf(
            Arm("Language file (A)", cfg(), useB = false),
            Arm("Code file (B)", cfg(), useB = true)
        ), note = "Provide token file A from a natural-language dataset and token file B from a code dataset."),
        ExperimentDef(9, "Single-line vs multi-line code completion", "Compare language-file vs code-file behaviour on ACL boundary/scope accuracy.", listOf(
            Arm("A (single-line oriented)", cfg(), useB = false),
            Arm("B (multi-line code)", cfg(), useB = true)
        ), note = "Use a single-line code token file as A and a multi-line code token file as B; scope/boundary accuracy is derived from stream structure."),
        ExperimentDef(10, "Short vs long context", "Same budget with 16-token vs 64-token context chunks.", listOf(
            Arm("Short context (16)", cfg(), chunkTokens = 16),
            Arm("Long context (64)", cfg(), chunkTokens = 64)
        )),
        ExperimentDef(11, "Binary KV cache vs reference KV cache", "Strict 1-bit KV cache vs transient FP reference attention window.", listOf(
            Arm("Binary KV", cfg("binaryKvCache" to true)),
            Arm("FP reference KV", cfg("binaryKvCache" to false))
        )),
        ExperimentDef(12, "IMA-Diode vs IMA-PBF vs IMA-SGDAT", "Compare the three experimental binary optimizers.", listOf(
            Arm("IMA-Diode", cfg("optimizer" to "diode")),
            Arm("IMA-PBF", cfg("optimizer" to "pbf")),
            Arm("IMA-SGDAT", cfg("optimizer" to "sgdat"))
        ))
    )

    @Volatile var cancelRequested = false

    fun resultsFile(ctx: Context): File = File(Engine.logsDir(), "results.json")

    fun loadResults(ctx: Context): JSONArray {
        val f = resultsFile(ctx)
        return if (f.exists()) runCatching { JSONArray(f.readText()) }.getOrElse { JSONArray() } else JSONArray()
    }

    fun appendResult(ctx: Context, r: JSONObject) {
        val arr = loadResults(ctx)
        arr.put(r)
        resultsFile(ctx).writeText(arr.toString(1))
    }

    /** Runs both/three arms on fresh deterministic sessions; blocking (call off the UI thread). */
    fun run(ctx: Context, def: ExperimentDef, tokenA: TokenSrc?, tokenB: TokenSrc?, chunks: Int, chunkTokens: Int,
            profile: Int, onProgress: (String) -> Unit): JSONObject {
        val res = JSONObject().put("time", System.currentTimeMillis()).put("expId", def.id).put("title", def.title)
            .put("question", def.question).put("chunks", chunks).put("chunkTokens", chunkTokens)
            .put("tokenA", tokenA?.name ?: "").put("tokenB", tokenB?.name ?: "")
        if (def.arms.isEmpty()) {
            res.put("status", "not-run").put("note", def.note)
            appendResult(ctx, res)
            return res
        }
        val arms = JSONObject()
        for (arm in def.arms) {
            if (cancelRequested) {
                res.put("status", "cancelled").put("arms", arms).put("note", def.note)
                appendResult(ctx, res)
                return res
            }
            onProgress("${def.title}: ${arm.label}")
            val tf = (if (arm.useB) tokenB else tokenA) ?: tokenA ?: tokenB
            if (tf == null || (tf.file == null && tf.uri == null) || (tf.file != null && !tf.file.exists())) {
                res.put("status", "error").put("error", "No tokenized file selected for ${arm.label}")
                appendResult(ctx, res)
                return res
            }
            val p = Native.create()
            if (p == 0L) { res.put("status", "error").put("error", "native session allocation failed"); appendResult(ctx, res); return res }
            var st = JSONObject()
            try {
                Native.setSchedulerProfile(p, profile)
                Native.setConfig(p, arm.configJson)
                val pfd = if (tf.file != null) ParcelFileDescriptor.open(tf.file, ParcelFileDescriptor.MODE_READ_ONLY)
                          else ctx.contentResolver.openFileDescriptor(tf.uri!!, "r") ?: throw RuntimeException("cannot open tokenized file")
                val ct = arm.chunkTokens ?: chunkTokens
                st = JSONObject(Native.trainSession(p, pfd.detachFd(), chunks, ct, 0, "", ""))
                st.put("config", arm.configJson)
                st.put("chunkTokens", ct)
                st.put("tokenFile", tf.name)
            } catch (t: Throwable) {
                st = JSONObject().put("state", "error").put("error", t.message ?: t.toString())
            } finally {
                Native.destroy(p)
            }
            arms.put(arm.label, st)
        }
        res.put("status", "done").put("arms", arms).put("note", def.note)
        appendResult(ctx, res)
        return res
    }
}

object CheckpointStore {
    data class Info(val dir: File, val name: String, val valid: Boolean, val summary: JSONObject, val bytes: Long, val modified: Long, val vocabLock: String)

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
            out.add(Info(d, d.name, valid, summary, bytes, d.lastModified(), lock))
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
