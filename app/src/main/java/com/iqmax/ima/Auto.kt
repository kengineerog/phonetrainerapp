package com.iqmax.ima

import android.content.Context
import android.content.Intent
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * One-tap prototype pipeline: get data -> build vocabulary -> tokenize -> set the starting weights
 * (fresh deterministic weights, or continue from the latest valid checkpoint or a chosen valid
 * checkpoint) -> train -> save a checkpoint -> generate sample completions masked to the built
 * vocabulary, so the picked ids always decode to text bytes -> score the trained session on the
 * unseen tokens that follow the trained part of the stream. The start mode is recorded in the
 * result (startWeights, resumedFrom).
 * Every step acts on real files and reports real counts and measurements; nothing is pre-filled.
 */
object AutoPrototype {
    const val DATASET_ID = "Trelis/tiny-shakespeare"
    const val DATASET_FILE = "input.txt"
    const val CHUNK_TOKENS = 16
    const val SAMPLE_TOKENS = 24
    /** Held-out evaluation after training: chunks read from the stream after the trained tokens. */
    const val EVAL_CHUNKS = 8
    /** Uniform-guess cross-entropy over the 256,000 output ids: ln(256,000). */
    private val UNIFORM_NLL = Math.log(256000.0)
    /** Finished runs kept in the history file, and entries shown on the Dashboard card. */
    const val HISTORY_MAX = 12
    const val HISTORY_SHOWN = 6
    /** First non-special token id: ids 0..15 are specials, 16..271 raw bytes, 272.. learned merges. */
    const val SAMPLE_VOCAB_MIN = 16
    private val PROMPTS = listOf("The ", "First Citizen:\n", "All:\n")
    private const val SAMPLE_BUDGET = 32L * 1024 * 1024
    private const val DATASET_LICENSE = "MIT (LICENSE file in the dataset repository; not in cardData)"

    /** Selectable training budgets: label to max chunks. */
    val BUDGETS: List<Pair<String, Int>> = listOf(
        "Quick: 32 chunks × 16 tokens (512 tokens)" to 32,
        "Standard: 128 chunks × 16 tokens (2,048 tokens)" to 128,
        "Long: 512 chunks × 16 tokens (8,192 tokens)" to 512
    )

    private class Cancelled : RuntimeException("Stopped by user")
    private data class Src(val name: String, val file: File?, val uri: Uri?)

    @Volatile var running = false
    @Volatile var cancelRequested = false
    @Volatile var step = ""
    @Volatile var progress = ""
    @Volatile var progressPm = 0
    @Volatile private var result: JSONObject? = null
    /** Key numbers of the last finished run, kept for the "vs previous run" line of the next result. */
    @Volatile private var prevSummary: JSONObject? = null

    /** One sample completion in the Dashboard sample box. */
    data class SampleRow(val prompt: String, val text: String, val meta: String, val best: Boolean)
    /** One automatic check result in the Dashboard card. */
    data class CheckRow(val name: String, val ok: Boolean, val detail: String)

    /** What the Dashboard card shows: state badge, progress, loss curve, detail, checks, run history and samples (best first). */
    data class CardState(
        val state: String,
        val badge: String,
        val progressPm: Int,
        val series: List<Float>,
        val detail: String,
        val samples: List<SampleRow> = emptyList(),
        val sampleSummary: String = "",
        val checks: List<CheckRow> = emptyList(),
        val history: List<String> = emptyList()
    )

    fun stateFile(ctx: Context): File = File(Engine.logsDir(), "prototype.json")

    /** Last finished run (ready / error / stopped / interrupted), or null when none exists. */
    @Synchronized
    fun load(ctx: Context): JSONObject? {
        result?.let { return it }
        val f = stateFile(ctx)
        if (!f.exists()) return null
        val r = runCatching { JSONObject(f.readText()) }.getOrNull() ?: return null
        // A run marked "running" can only be left over from a process that was closed (or cut off).
        val fixed = if (r.optString("status") == "running") JSONObject().put("status", "interrupted") else r
        result = fixed
        return fixed
    }

    @Synchronized
    private fun persist(ctx: Context, jo: JSONObject) {
        result = jo
        runCatching { stateFile(ctx).writeText(jo.toString(1)) }
    }

    /**
     * Starts one automatic run. [continueFromCheckpoint] false (default): the session is reset to
     * fresh deterministic weights first, so every fresh run starts from the same weights.
     * true: a valid checkpoint is loaded first and training continues from it: the latest valid one
     * when [fromCheckpoint] is null, else the valid checkpoint with that name.
     */
    fun start(context: Context, maxChunks: Int, continueFromCheckpoint: Boolean = false, fromCheckpoint: String? = null) {
        if (running) return
        val ctx = context.applicationContext
        // Keep the key numbers of the last finished run, so the new result can show a comparison line.
        val old = load(ctx)
        prevSummary = if (old != null && old.optString("status") == "ready") JSONObject()
            .put("budgetChunks", old.optInt("budgetChunks", 0))
            .put("loss", old.optDouble("loss", -1.0))
            .put("lossNext", old.optDouble("lossNext", -1.0))
            .put("tokensPerSec", old.optDouble("tokensPerSec", 0.0))
            .put("top1Acc", old.optDouble("top1Acc", -1.0))
            .put("evalNll", old.optDouble("evalNll", -1.0))
            .put("time", old.optLong("time", 0))
        else null
        // History before this run (seeded from the previous saved ready result on first use), captured
        // before the "running" state replaces result. On first use the seeded entries are written to
        // disk right away, so a run that ends stopped or with an error cannot drop the last ready
        // run from the history.
        val before = try { loadHistory(ctx) } catch (t: Throwable) { JSONArray() }
        if (!historyFile(ctx).exists() && before.length() > 0) saveHistory(ctx, before)
        running = true; cancelRequested = false; step = "start"; progress = "Preparing…"; progressPm = 0
        persist(ctx, JSONObject().put("status", "running").put("budgetChunks", maxChunks).put("time", System.currentTimeMillis()))
        Thread {
            val out = try {
                run(ctx, maxChunks, continueFromCheckpoint, fromCheckpoint)
            } catch (e: Cancelled) {
                JSONObject().put("status", "stopped").put("time", System.currentTimeMillis()).put("budgetChunks", maxChunks)
                    .put("note", "Stopped by user at step: $step")
            } catch (t: Throwable) {
                JSONObject().put("status", "error").put("time", System.currentTimeMillis()).put("budgetChunks", maxChunks)
                    .put("error", t.message ?: t.toString())
            }
            // Write the history before the result object changes, so a card built for the new result
            // already shows this run in the history.
            if (out.optString("status") == "ready") appendHistory(ctx, before, out)
            persist(ctx, out)
            step = ""; progress = ""
            running = false
        }.start()
    }

    private fun checkCancel() { if (cancelRequested) throw Cancelled() }

    private fun setStep(what: String, text: String) { step = what; progress = text }

    private fun run(ctx: Context, maxChunks: Int, continueFromCheckpoint: Boolean, fromCheckpoint: String?): JSONObject {
        if (Engine.training) throw RuntimeException("A training run is already active. Stop it first.")
        if (Storage.safTree(ctx) != null && !Storage.target(ctx).ok) {
            throw RuntimeException("The microSD folder permission is missing. Pick the folder again in Settings.")
        }
        val res = JSONObject().put("time", System.currentTimeMillis()).put("budgetChunks", maxChunks)

        // 1. Data: reuse an existing token stream (when a vocabulary already exists), else an existing
        //    raw file, else download the small public default dataset.
        var hasVocab = Tokenizer.load(ctx)
        var token: Src? = if (hasVocab) findTokenStream(ctx) else null
        var raw: Src? = null
        if (token != null) {
            res.put("tokenReused", true).put("dataSource", token.name)
            setStep("data", "Using existing token stream ${token.name}")
        } else {
            checkCancel()
            raw = findRaw(ctx)
            if (raw != null) {
                res.put("dataSource", raw.name)
                setStep("data", "Using existing raw file ${raw.name}")
            } else {
                setStep("data", "No data yet: downloading $DATASET_ID/$DATASET_FILE from Hugging Face…")
                val src = downloadDefault(ctx) { have, total ->
                    progress = "Downloading $DATASET_ID/$DATASET_FILE: ${fmtBytes(have)} / ${fmtBytes(total)}"
                }
                raw = src
                res.put("dataSource", src.name).put("dataset", DATASET_ID)
            }
        }
        checkCancel()

        // 2. Vocabulary: reuse the frozen vocabulary file if one is loaded; otherwise build it from the raw file.
        if (!hasVocab) {
            val r = raw ?: throw RuntimeException("No raw data file to build a vocabulary from.")
            setStep("vocab", "Building vocabulary from ${r.name}…")
            val fin = buildVocab(ctx, r) { text -> progress = text }
            res.put("vocabReused", false).put("vocabTargetReached", fin.optBoolean("targetReached"))
            hasVocab = Tokenizer.load(ctx)
            if (!hasVocab) throw RuntimeException("Vocabulary file could not be loaded after the build")
        } else {
            res.put("vocabReused", true)
        }
        val vinfo = Tokenizer.info(ctx)
        if (!vinfo.optBoolean("loaded")) throw RuntimeException("Vocabulary file could not be loaded")
        res.put("vocabSize", vinfo.optInt("vocabSize")).put("vocabHash", vinfo.optString("hash"))
        checkCancel()

        // 3. Tokenize the raw file into a token stream (internal storage, or ima/tokenized/ on the microSD card).
        var tok = token
        if (tok == null) {
            val r = raw ?: throw RuntimeException("No raw data file to tokenize")
            setStep("tokenize", "Tokenizing ${r.name}…")
            tok = tokenize(ctx, r) { text -> progress = text }
            res.put("tokenReused", false)
        }
        val tk = tok
        res.put("tokenStream", tk.name).put("tokenStreamStorage", if (tk.uri != null) "saf" else "app")
        val streamBytes = tk.file?.length() ?: Storage.safTokenDocs(ctx).firstOrNull { it.uri == tk.uri }?.length() ?: 0L
        res.put("streamTokens", streamBytes / 4)
        checkCancel()

        // 4. Starting weights, always recorded in the result:
        //    fresh      = reset the session to fresh deterministic weights (same start every run);
        //    checkpoint = load a valid checkpoint and continue training from it: the latest valid
        //                 one (fromCheckpoint null) or the chosen valid checkpoint by name.
        if (Engine.training) throw RuntimeException("A training run is already active. Stop it first.")
        if (continueFromCheckpoint) {
            val valid = validCheckpoints(ctx)
            val chosen: CheckpointStore.Info = if (fromCheckpoint == null) {
                valid.firstOrNull()
                    ?: throw RuntimeException("Continue from checkpoint was selected, but no valid checkpoint exists yet. Use fresh weights for the first run.")
            } else {
                valid.firstOrNull { it.name == fromCheckpoint }
                    ?: throw RuntimeException("The chosen checkpoint $fromCheckpoint is not valid or no longer exists. Pick another checkpoint or use fresh weights.")
            }
            val vhash = vinfo.optString("hash")
            if (chosen.vocabLock.isNotEmpty() && vhash.isNotEmpty() && chosen.vocabLock != vhash)
                throw RuntimeException("The checkpoint ${chosen.name} was saved with a different vocabulary. Pick another checkpoint or use fresh weights.")
            setStep("start", "Loading checkpoint ${chosen.name}…")
            checkCancel()
            val lr = Engine.loadCheckpoint(chosen.dir.absolutePath)
            if (!lr.optBoolean("ok")) throw RuntimeException("Could not load checkpoint ${chosen.name}: ${lr.optString("error").ifEmpty { "unknown error" }}")
            res.put("startWeights", "checkpoint").put("resumedFrom", chosen.name)
                .put("resumedTokens", Engine.refreshStatus().optLong("modelProcessedTokens", 0))
        } else {
            setStep("start", "Resetting the session to fresh deterministic weights…")
            checkCancel()
            Engine.resetSession()?.let { throw RuntimeException("Could not reset the session to fresh weights: $it.") }
            res.put("startWeights", "fresh")
        }
        checkCancel()

        // 5. Train with the chosen starting weights; wait for the end of the run.
        if (Engine.training) throw RuntimeException("A training run is already active. Stop it first.")
        val ckptName = "proto_" + android.text.format.DateFormat.format("MMdd_HHmmss", System.currentTimeMillis()).toString()
        setStep("train", "Training: 0 / $maxChunks chunks")
        progressPm = 0
        val st = train(ctx, tk, maxChunks, ckptName)
        val state = st.optString("state", Engine.phase)
        if (state != "done") {
            res.put("chunksDone", st.optLong("chunksDone")).put("trainedTokens", st.optLong("tokensThisRun"))
                .put("chunkTokens", CHUNK_TOKENS)
                .put("loss", st.optDouble("loss", -1.0)).put("lossNext", st.optDouble("lossNext", -1.0))
                .put("lossMtp", st.optDouble("lossMtp", -1.0)).put("lossHalt", st.optDouble("lossHalt", -1.0))
                .put("lossPonder", st.optDouble("lossPonder", -1.0)).put("lossScope", st.optDouble("lossScope", -1.0))
                .put("lossBoundary", st.optDouble("lossBoundary", -1.0)).put("sessionMs", st.optDouble("sessionMs", 0.0))
                .put("lossNextSeries", st.optJSONArray("lossNextSeries") ?: JSONArray())
            if (state == "error") {
                // A native training error is a failed run, not a user stop.
                return res.put("status", "error").put("error", st.optString("error").ifEmpty { "training ended with state 'error'" })
            }
            return res.put("status", "stopped").put("note", "Training ended with state '$state'" +
                (if (st.optString("error").isNotEmpty()) ": ${st.optString("error")}" else ""))
        }
        res.put("checkpoint", ckptName).put("chunks", maxChunks).put("chunkTokens", CHUNK_TOKENS)
            .put("trainedTokens", st.optLong("tokensThisRun")).put("chunksDone", st.optLong("chunksDone"))
            .put("loss", st.optDouble("loss", -1.0)).put("lossNext", st.optDouble("lossNext", -1.0))
            .put("tokensPerSec", st.optDouble("tokensPerSec", 0.0))
            .put("lossMtp", st.optDouble("lossMtp", -1.0)).put("lossHalt", st.optDouble("lossHalt", -1.0))
            .put("lossPonder", st.optDouble("lossPonder", -1.0)).put("lossScope", st.optDouble("lossScope", -1.0))
            .put("lossBoundary", st.optDouble("lossBoundary", -1.0)).put("avgCycles", st.optDouble("avgCycles", 0.0))
            .put("top1Acc", st.optDouble("top1Acc", 0.0)).put("mtpTop1Acc", st.optDouble("mtpTop1Acc", 0.0))
            .put("scopeAcc", st.optDouble("scopeAcc", 0.0)).put("boundaryAcc", st.optDouble("boundaryAcc", 0.0))
            .put("engramHitRate", st.optDouble("engramHitRate", 0.0)).put("engramConfidence", st.optDouble("engramConfidence", 0.0))
            .put("flipRate", st.optDouble("flipRate", 0.0)).put("sessionMs", st.optDouble("sessionMs", 0.0))
            .put("lossSeries", st.optJSONArray("lossSeries") ?: JSONArray())
            .put("lossNextSeries", st.optJSONArray("lossNextSeries") ?: JSONArray())
        checkCancel()

        // 6. Sample completions masked to the built vocabulary (byte tokens + merges), so every pick decodes.
        val vocabSize = vinfo.optInt("vocabSize")
        setStep("sample", "Making sample completions masked to $vocabSize vocabulary ids…")
        val s = sample(ctx, vocabSize)
        res.put("prompt", s.optString("prompt")).put("sample", s.optString("text")).put("sampleTokens", s.optInt("tokens"))
            .put("sampleIds", s.optString("ids")).put("sampleStoppedByBoundary", s.optBoolean("stoppedByBoundary", false))
            .put("sampleVocabMin", SAMPLE_VOCAB_MIN).put("sampleVocabMax", vocabSize)
            .put("sampleCandidates", s.optJSONArray("candidates") ?: JSONArray())

        // 7. Held-out evaluation: score the trained session (forward pass only, no weight change)
        //    on the next EVAL_CHUNKS chunks of the same stream, after the tokens training consumed.
        setStep("eval", "Scoring unseen tokens after token " + String.format(Locale.US, "%,d", res.optLong("trainedTokens")) + "…")
        val ev = evaluateUnseen(tk, res.optLong("trainedTokens"))
        res.put("evalStartToken", ev.optLong("startToken")).put("evalChunks", ev.optInt("chunks", 0))
            .put("evalTokens", ev.optInt("tokens", 0)).put("evalMs", ev.optDouble("ms", 0.0))
            .put("evalUniformNll", UNIFORM_NLL)
        if (ev.optBoolean("ok") && ev.optInt("tokens", 0) > 0) {
            res.put("evalNll", ev.optDouble("nll", -1.0))
        } else {
            res.put("evalError", if (!ev.optBoolean("ok", false)) ev.optString("error").ifEmpty { "the evaluator returned no result" }
                else "the token stream has no tokens after the trained part")
        }
        res.put("checks", buildChecks(ctx, res, ckptName, s.optJSONArray("candidates") ?: JSONArray()))
        prevSummary?.let { res.put("previous", it) }
        res.put("status", "ready").put("finishedAt", System.currentTimeMillis())
        return res
    }

    /** Automatic checks for a finished run: real file and value checks, not guesses. */
    private fun buildChecks(ctx: Context, r: JSONObject, ckptName: String, candidates: JSONArray): JSONArray {
        val out = JSONArray()
        fun add(name: String, ok: Boolean, detail: String) {
            out.put(JSONObject().put("name", name).put("ok", ok).put("detail", detail))
        }
        val streamTokens = r.optLong("streamTokens")
        add("data", streamTokens > 0, "token stream ${r.optString("tokenStream")} · ${String.format(Locale.US, "%,d", streamTokens)} tokens")
        val vSize = r.optInt("vocabSize")
        add("vocabulary", vSize > SAMPLE_VOCAB_MIN, String.format(Locale.US, "%,d", vSize) + " tokens loaded · hash " + r.optString("vocabHash").take(12))
        val chunks = r.optInt("chunksDone")
        val budget = r.optInt("budgetChunks")
        val tokens = r.optLong("trainedTokens")
        val maxTokens = chunks.toLong() * r.optInt("chunkTokens", CHUNK_TOKENS)
        // A chunk stops at an EOS token, so a run can train fewer tokens than chunks × chunk size.
        add("training", chunks == budget && chunks > 0 && tokens > 0 && tokens <= maxTokens,
            "$chunks / $budget chunks · ${String.format(Locale.US, "%,d", tokens)} tokens of max ${String.format(Locale.US, "%,d", maxTokens)} (chunks stop at EOS)")
        val info = CheckpointStore.list(ctx).firstOrNull { it.name == ckptName }
        add("checkpoint", info != null && info.valid,
            if (info == null) "$ckptName not found"
            else "$ckptName · ${fmtBytes(info.bytes)} · " + (if (info.valid) "weights 32,000,000 B + manifest ok" else "layout invalid"))
        // Only added when the held-out evaluation ran and produced tokens (the stream can end at the trained part).
        if (r.has("evalNll")) {
            val et = r.optInt("evalTokens", 0)
            val nll = r.optDouble("evalNll", -1.0)
            add("unseen", et > 0 && nll.isFinite() && nll > 0.0, unseenSummary(r))
        }
        val n = candidates.length()
        var inMask = 0; var maskOk = 0; var tokOk = 0; var readable = 0
        for (i in 0 until n) {
            val c = candidates.optJSONObject(i) ?: continue
            if (c.optInt("tokens", 0) > 0) tokOk++
            if (c.optBoolean("inMask", false)) inMask++
            if (c.optInt("maskMin", -1) == SAMPLE_VOCAB_MIN && c.optInt("maskMax", -1) == vSize) maskOk++
            if (c.optInt("readable", 0) > 0) readable++
        }
        add("mask", n == PROMPTS.size && maskOk == n && inMask == n,
            "$inMask / $n prompts · all ids inside [${SAMPLE_VOCAB_MIN}, $vSize) · " + (if (maskOk == n) "mask applied" else "mask not applied"))
        add("samples", n == PROMPTS.size && tokOk == n, "$tokOk / $n prompts returned tokens · readable text: $readable / $n")
        return out
    }

    /** Existing tokenized stream, microSD preferred when newer; only positive-length streams count. */
    private fun findTokenStream(ctx: Context): Src? {
        val internal = Engine.tokenizedDir().listFiles()
            ?.filter { it.name.endsWith(".tokens") && it.length() > 0 }?.maxByOrNull { it.lastModified() }
        val t = Storage.target(ctx)
        if (t.saf && t.ok) {
            val d = Storage.safTokenDocs(ctx).filter { it.length() > 0 }.maxByOrNull { it.lastModified() }
            if (d != null && d.uri != null && d.lastModified() >= (internal?.lastModified() ?: 0L)) {
                return Src(d.name ?: "tokens", null, d.uri)
            }
        }
        return internal?.let { Src(it.name, it, null) }
    }

    /** Existing raw file: plain-text-like files first, then the largest; internal and microSD (SAF). */
    private fun findRaw(ctx: Context): Src? {
        val list = ArrayList<Pair<Src, Long>>()
        val textish = Regex("(?i)\\.(txt|text|jsonl|json|csv|tsv|md|py)$")
        val root = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        for (dir in listOf(File(root, "raw"), File(ctx.filesDir, "imported"))) {
            if (!dir.isDirectory) continue
            // App downloads live in raw/<dataset>/ subfolders, so walk the whole tree.
            dir.walkTopDown().forEach { f ->
                if (f.isFile && f.length() in 1..(900L * 1024 * 1024) && !f.name.endsWith(".part")) {
                    list.add(Pair(Src(f.name, f, null), f.length()))
                }
            }
        }
        val t = Storage.target(ctx)
        if (t.saf && t.ok) {
            for ((doc, _) in Storage.safRawDocs(ctx)) {
                val name = doc.name ?: continue
                val len = doc.length()
                if (len > 0) list.add(Pair(Src(name, null, doc.uri), len))
            }
        }
        if (list.isEmpty()) return null
        list.sortWith(compareByDescending<Pair<Src, Long>> { textish.containsMatchIn(it.first.name) }.thenByDescending { it.second })
        return list.first().first
    }

    /** Downloads the small public default text file into the current storage target and verifies it. */
    private fun downloadDefault(ctx: Context, onProg: (Long, Long) -> Unit): Src {
        val meta = Datasets.fetchMeta(ctx, DATASET_ID)
        if (!meta.optBoolean("ok")) throw RuntimeException("$DATASET_ID: ${meta.optString("error")}")
        val rev = meta.optString("sha").ifEmpty { "main" }
        val (arr, err) = Datasets.fetchTree(ctx, DATASET_ID, rev)
        if (err != null) throw RuntimeException("Hugging Face file list error: $err")
        var size = 0L; var sha = ""
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("path") == DATASET_FILE) { size = o.optLong("size", 0); sha = o.optString("sha256", "") }
        }
        if (size <= 0) throw RuntimeException("$DATASET_ID has no $DATASET_FILE in its file list")
        val (dsConfig, dsSplit) = Datasets.configSplitIndex(meta).resolve(DATASET_FILE)
        val r = Datasets.download(ctx, DATASET_ID, rev, DATASET_FILE, size, sha, "Language", DATASET_LICENSE, dsConfig, dsSplit, onProg)
        if (!r.optBoolean("ok")) throw RuntimeException("download failed: ${r.optString("error")}")
        val m = Datasets.loadManifest(ctx)
        val files = m.optJSONArray("files") ?: JSONArray()
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            if (f.optString("id") == DATASET_ID && f.optString("path") == DATASET_FILE && f.optString("status") == "verified") {
                val path = f.optString("file")
                if (path.isNotEmpty() && File(path).exists()) return Src(File(path).name, File(path), null)
                val uri = f.optString("uri")
                if (uri.isNotEmpty()) return Src(DATASET_FILE.replace('/', '_'), null, Uri.parse(uri))
            }
        }
        throw RuntimeException("downloaded file not found in the dataset manifest")
    }

    /** Trains the vocabulary incrementally from the raw source (copies at most the sample budget for SAF sources). */
    private fun buildVocab(ctx: Context, src: Src, onProg: (String) -> Unit): JSONObject {
        val out = Tokenizer.vocabFile(ctx)
        var tmp: File? = null
        try {
            val path: String
            if (src.file != null) path = src.file.absolutePath
            else {
                val dir = File(ctx.cacheDir, "tok_src").apply { mkdirs() }
                dir.listFiles()?.forEach { it.delete() }
                val f = File(dir, "auto_sample.bin"); tmp = f
                val ins = ctx.contentResolver.openInputStream(src.uri!!)
                    ?: throw RuntimeException("cannot open SAF source ${src.name}")
                ins.use { i -> FileOutputStream(f).use { o ->
                    val buf = ByteArray(1 shl 16)
                    var left = SAMPLE_BUDGET
                    while (left > 0) {
                        val n = i.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                        if (n <= 0) break
                        o.write(buf, 0, n)
                        left -= n
                    }
                } }
                path = f.absolutePath
            }
            val h = TokNative.nativeTrainerCreate(path, 256000, SAMPLE_BUDGET)
            if (h == 0L) throw RuntimeException("tokenizer trainer allocation failed")
            try {
                while (true) {
                    checkCancel()
                    val p = JSONObject(TokNative.nativeTrainerStep(h, 2000))
                    onProg("vocabulary merges ${p.optInt("merges")} · vocab ${p.optInt("vocabSize")} · unique words ${p.optInt("uniqueWords")} · read ${fmtBytes(p.optLong("bytesRead"))}")
                    if (p.optBoolean("done")) break
                }
                val fin = JSONObject(TokNative.nativeTrainerFinish(h, out.absolutePath))
                if (!fin.optBoolean("ok")) throw RuntimeException("vocabulary save failed: ${fin.optString("error")}")
                return fin
            } finally {
                TokNative.nativeTrainerFree(h)
            }
        } finally {
            runCatching { tmp?.delete() }
            runCatching { tmp?.parentFile?.delete() }
        }
    }

    /** Streams the raw file into a .tokens stream: ima/tokenized/ on the storage target (microSD) or internal. */
    private fun tokenize(ctx: Context, src: Src, onProg: (String) -> Unit): Src {
        if (Tokenizer.handle == 0L && !Tokenizer.load(ctx)) throw RuntimeException("tokenizer not loaded")
        val name = "auto_" + android.text.format.DateFormat.format("MMdd_HHmmss", System.currentTimeMillis()).toString() + ".tokens"
        val t = Storage.target(ctx)
        fun openInput() = (if (src.file != null) FileInputStream(src.file) else ctx.contentResolver.openInputStream(src.uri!!))
            ?: throw RuntimeException("cannot open ${src.name}")
        if (t.saf) {
            if (!t.ok) throw RuntimeException("microSD folder permission is missing")
            val dir = Storage.safTokenDir(ctx, true) ?: throw RuntimeException("cannot create ima/tokenized on the storage folder")
            val doc = dir.createFile("application/octet-stream", name) ?: throw RuntimeException("cannot create $name on the storage folder")
            try {
                val r = openInput().use { i ->
                    Tokenizer.tokenizeStreamTo(i, { ctx.contentResolver.openOutputStream(doc.uri) }, Tokenizer.handle, false,
                        { b, tk -> onProg("${fmtBytes(b)} → $tk tokens") })
                }
                if (!r.optBoolean("ok")) throw RuntimeException(r.optString("error"))
                return Src(name, null, doc.uri)
            } catch (e: Throwable) {
                runCatching { doc.delete() }
                throw e
            }
        }
        val f = File(Engine.tokenizedDir(), name)
        val srcFile = src.file
        val r = if (srcFile != null) {
            // Internal raw file: parallel native encoder (same stream layout, up to 4 threads).
            Tokenizer.encodeFileParallel(ctx, srcFile, f, false) { b, tk -> onProg("${fmtBytes(b)} → $tk tokens (parallel)") }
        } else openInput().use { i ->
            Tokenizer.tokenizeStream(i, f, Tokenizer.handle, false, { b, tk -> onProg("${fmtBytes(b)} → $tk tokens") })
        }
        if (!r.optBoolean("ok")) throw RuntimeException(r.optString("error"))
        return Src(name, f, null)
    }

    /** Starts training in the engine thread, keeps the process in the foreground through TrainingService, waits for the result. */
    private fun train(ctx: Context, token: Src, chunks: Int, name: String): JSONObject {
        val ed = Storage.prefs(ctx).edit()
            .putInt("train_max_chunks", chunks)
            .putInt("train_chunk_tokens", CHUNK_TOKENS)
            .putInt("train_ckpt_every", 0)
            .putLong("train_resume_tokens", 0L)
            .putString("train_ckpt_name", name)
        if (token.file != null) ed.putString("train_token_file", token.file.absolutePath).putString("train_token_uri", "")
        else ed.putString("train_token_file", "").putString("train_token_uri", token.uri!!.toString())
        ed.apply()
        Engine.setConfig(JSONObject()
            .put("optimizer", "diode").put("recurrentEnabled", true).put("adaptiveDepth", true)
            .put("fixedCycles", 2).put("maxCycles", 4).put("engramEnabled", true)
            .put("engramNgramEnabled", true).put("engramAssocEnabled", true)
            .put("mtpEnabled", true).put("aclEnabled", true).put("binaryKvCache", true).toString())
        val latch = CountDownLatch(1)
        val done = AtomicReference<JSONObject>()
        val cb: (JSONObject) -> Unit = { jo -> done.set(jo); latch.countDown() }
        if (token.file != null) Engine.startTraining(token.file, chunks, CHUNK_TOKENS, 0, 0L, name, cb)
        else Engine.startTrainingUri(token.uri!!, chunks, CHUNK_TOKENS, 0, 0L, name, cb)
        if (!Engine.training) throw RuntimeException("The training session did not start")
        // The foreground service only owns the notification here: training is already active, so its start call is a no-op.
        runCatching { ctx.startForegroundService(Intent(ctx, TrainingService::class.java).setAction(TrainingService.ACTION_START)) }
        while (!latch.await(1, TimeUnit.SECONDS)) {
            if (cancelRequested) Engine.stop()
            val st = Engine.refreshStatus()
            val doneChunks = st.optLong("chunksDone")
            val target = st.optLong("chunksTarget")
            progressPm = if (target > 0) ((doneChunks * 1000) / target).toInt().coerceIn(0, 1000) else 0
            val tps = st.optDouble("tokensPerSec", 0.0)
            val etaSec = if (target > doneChunks && tps > 0) ((target - doneChunks) * CHUNK_TOKENS / tps).toLong() else 0L
            progress = "chunks $doneChunks / ${if (target > 0) target else "∞"} · ${st.optLong("tokensThisRun")} tokens · " +
                String.format(Locale.US, "%.2f", tps) + " tok/s\nloss EMA " + f3(st.optDouble("loss", -1.0)) +
                " · next-token " + f3(st.optDouble("lossNext", -1.0)) + " · MTP " + f3(st.optDouble("lossMtp", -1.0)) +
                (if (etaSec > 0) " · ETA " + fmtEta(etaSec) else "")
        }
        return done.get() ?: Engine.refreshStatus()
    }

    /** Cleans decoded text: newlines and tabs become spaces, other control bytes become '·'. Returns the text and the count of letters/digits. */
    private fun cleanText(out: IntArray): Pair<String, Int> {
        val sb = StringBuilder()
        for (c in Tokenizer.decode(out)) {
            when {
                c == '\n' || c == '\r' || c == '\t' -> sb.append(' ')
                c.code < 32 || c.code == 127 -> sb.append('·')
                else -> sb.append(c)
            }
            if (sb.length >= 300) break
        }
        val s = sb.toString().trim()
        return Pair(s, s.count { it.isLetterOrDigit() })
    }

    /**
     * One masked completion with the current session (used by the automatic samples, the manual
     * check and the Training-tab probe, so all three take the same path). Picks are limited to
     * [lo, hi) by the native engine. Returns tokens, cleaned text, readable count, mask bounds,
     * inMask, boundary stop, scope/boundary/cycles, draft stats, acceptance rate and ms.
     * Blocking: call off the UI thread.
     */
    fun maskedCompletion(promptIds: IntArray, maxTokens: Int, lo: Int, hi: Int, scope: Int = 0, domain: Int = 0): JSONObject {
        val r = Engine.generate(promptIds, maxTokens, scope, domain, lo, hi)
        val arr = r.optJSONArray("tokens") ?: JSONArray()
        val out = IntArray(arr.length()) { arr.optInt(it) }
        val (text, readable) = cleanText(out)
        val mlo = r.optInt("vocabMin", lo)
        val mhi = r.optInt("vocabMax", hi)
        val inMask = out.isNotEmpty() && mhi > mlo && out.all { it >= mlo && it < mhi }
        return JSONObject()
            .put("tokens", JSONArray().apply { for (v in out) put(v) })
            .put("text", text).put("readable", readable)
            .put("maskMin", mlo).put("maskMax", mhi).put("inMask", inMask)
            .put("stoppedByBoundary", r.optBoolean("stoppedByBoundary", false))
            .put("scope", r.optInt("scope")).put("boundary", r.optInt("boundary")).put("cycles", r.optInt("cycles"))
            .put("draftChecks", r.optInt("draftChecks", 0)).put("acceptedDrafts", r.optInt("acceptedDrafts", 0))
            .put("acceptanceRate", r.optDouble("acceptanceRate", 0.0)).put("ms", r.optDouble("ms", 0.0))
    }

    /** All token ids of a completion as one space-separated string. */
    private fun idsText(a: JSONArray?): String {
        if (a == null) return ""
        return (0 until a.length()).joinToString(" ") { a.optInt(it).toString() }
    }

    /**
     * Generates short completions for three prompts with the trained session and decodes them with the
     * vocabulary. Picks are masked to [SAMPLE_VOCAB_MIN, vocabSize), i.e. raw byte tokens and learned
     * merges, so every generated id decodes to text. Candidates are sorted best first: most readable
     * letters/digits, then longest text.
     */
    private fun sample(ctx: Context, vocabSize: Int): JSONObject {
        if (Tokenizer.handle == 0L) Tokenizer.load(ctx)
        if (Tokenizer.handle == 0L) throw RuntimeException("tokenizer not loaded")
        val cands = ArrayList<JSONObject>()
        for (p in PROMPTS) {
            checkCancel()
            val c = maskedCompletion(intArrayOf(1) + Tokenizer.encode(p), SAMPLE_TOKENS, SAMPLE_VOCAB_MIN, vocabSize)
            val toks = c.optJSONArray("tokens") ?: JSONArray()
            cands.add(JSONObject().put("prompt", p).put("text", c.optString("text")).put("tokens", toks.length())
                .put("ids", idsText(toks.mid(12))).put("stoppedByBoundary", c.optBoolean("stoppedByBoundary", false))
                .put("maskMin", c.optInt("maskMin")).put("maskMax", c.optInt("maskMax"))
                .put("inMask", c.optBoolean("inMask")).put("readable", c.optInt("readable")))
        }
        cands.sortWith(compareByDescending<JSONObject> { it.optInt("readable", 0) }.thenByDescending { it.optString("text").length })
        val all = JSONArray()
        for (c in cands) all.put(c)
        val b = cands.first()
        return JSONObject().put("text", b.optString("text")).put("prompt", b.optString("prompt"))
            .put("tokens", b.optInt("tokens")).put("ids", b.optString("ids"))
            .put("stoppedByBoundary", b.optBoolean("stoppedByBoundary", false)).put("candidates", all)
    }

    /**
     * Scores the current session on the next [EVAL_CHUNKS] chunks of the token stream [tk] after
     * the tokens training consumed ([trainedTokens]). The native evaluator runs only the forward
     * pass on each chunk: it changes no weight, optimizer state or checkpoint. Returns the native
     * object plus the start token and the elapsed milliseconds; a failure becomes `{"ok":false,…}`.
     */
    private fun evaluateUnseen(tk: Src, trainedTokens: Long): JSONObject {
        val t0 = System.nanoTime()
        val r = try {
            if (tk.file != null) Engine.evaluateFile(tk.file, trainedTokens, EVAL_CHUNKS, CHUNK_TOKENS)
            else Engine.evaluateUri(tk.uri!!, trainedTokens, EVAL_CHUNKS, CHUNK_TOKENS)
        } catch (t: Throwable) {
            JSONObject().put("ok", false).put("error", t.message ?: t.toString())
        }
        return r.put("startToken", trainedTokens).put("ms", (System.nanoTime() - t0) / 1_000_000.0)
    }

    /** First [n] entries of a JSON array of ids. */
    private fun JSONArray.mid(n: Int): JSONArray {
        val out = JSONArray()
        for (i in 0 until minOf(n, length())) out.put(optInt(i))
        return out
    }

    /** All checkpoints with a valid layout, newest first. Shared by Continue, the checkpoint selector and the hint. */
    fun validCheckpoints(ctx: Context): List<CheckpointStore.Info> = CheckpointStore.list(ctx).filter { it.valid }

    /** The newest checkpoint with a valid layout, or null. Shared by Continue, the manual check and the Dashboard hint. */
    fun latestValidCheckpoint(ctx: Context): CheckpointStore.Info? = validCheckpoints(ctx).firstOrNull()

    /** One spinner line for a valid checkpoint: name and trained tokens from its summary. */
    fun checkpointChoiceLabel(info: CheckpointStore.Info): String {
        val toks = if (info.summary.has("processedTokens")) String.format(Locale.US, "%,d", info.summary.optLong("processedTokens")) + " tokens" else "tokens unknown"
        return "${info.name} · $toks"
    }

    /** File with the last manual check result. */
    fun manualCheckFile(ctx: Context): File = File(Engine.logsDir(), "manual_check.json")

    fun loadManualCheck(ctx: Context): JSONObject? = runCatching {
        val f = manualCheckFile(ctx)
        if (f.exists()) JSONObject(f.readText()) else null
    }.getOrNull()

    /**
     * Manual check (on demand): one masked completion with a prompt typed by the user, through the
     * same helper as the automatic samples. A new app process starts from fresh weights, so when the
     * session has not trained yet the latest valid checkpoint is loaded first; the result records
     * which session was used. It does not change the saved automatic prototype result.
     * Blocking: call off the UI thread.
     */
    fun manualCheck(ctx: Context, prompt: String, maxTokens: Int = SAMPLE_TOKENS): JSONObject {
        if (running || Engine.training) return JSONObject().put("ok", false).put("error", "A training run is active. Wait for it to end, then check.")
        if (Tokenizer.handle == 0L) Tokenizer.load(ctx)
        if (Tokenizer.handle == 0L) return JSONObject().put("ok", false).put("error", "No vocabulary loaded yet. Run the automatic prototype first.")
        val vocabSize = Tokenizer.info(ctx).optInt("vocabSize", 0)
        if (vocabSize <= SAMPLE_VOCAB_MIN) return JSONObject().put("ok", false).put("error", "The vocabulary is too small for a masked check.")
        val session: String
        val st = Engine.refreshStatus()
        if (st.optLong("modelProcessedTokens", 0) <= 0) {
            val latest = latestValidCheckpoint(ctx)
            if (latest != null) {
                val lr = Engine.loadCheckpoint(latest.dir.absolutePath)
                if (!lr.optBoolean("ok")) return JSONObject().put("ok", false)
                    .put("error", "Could not load checkpoint ${latest.name}: ${lr.optString("error").ifEmpty { "unknown error" }}")
                session = "loaded checkpoint ${latest.name}"
            } else {
                session = "current session (untrained: 0 tokens processed, no checkpoint yet)"
            }
        } else {
            session = "current session (${st.optLong("modelProcessedTokens")} tokens processed)"
        }
        val text = prompt.ifEmpty { "The " }
        val c = maskedCompletion(intArrayOf(1) + Tokenizer.encode(text), maxTokens.coerceIn(1, 64), SAMPLE_VOCAB_MIN, vocabSize)
        val toks = c.optJSONArray("tokens") ?: JSONArray()
        val jo = JSONObject().put("ok", true).put("time", System.currentTimeMillis())
            .put("prompt", text).put("session", session)
            .put("text", c.optString("text")).put("readable", c.optInt("readable"))
            .put("tokens", toks.length()).put("ids", idsText(toks))
            .put("maskMin", c.optInt("maskMin")).put("maskMax", c.optInt("maskMax")).put("inMask", c.optBoolean("inMask"))
            .put("stoppedByBoundary", c.optBoolean("stoppedByBoundary", false))
            .put("ms", c.optDouble("ms", 0.0)).put("draftChecks", c.optInt("draftChecks", 0))
            .put("acceptedDrafts", c.optInt("acceptedDrafts", 0))
        runCatching { manualCheckFile(ctx).writeText(jo.toString(1)) }
        return jo
    }

    @Volatile private var cardCacheFor: JSONObject? = null
    @Volatile private var cardCacheValue: CardState? = null

    /** State, badge, progress, loss curve, detail text and sample for the Dashboard card. [live] is an optional fresh status JSON while running. */
    fun cardState(ctx: Context, live: JSONObject? = null): CardState {
        if (running) {
            val st = live ?: runCatching { Engine.refreshStatus() }.getOrNull()
            val series = floats(st?.optJSONArray("lossNextSeries"))
            return CardState("running", "RUNNING", progressPm, series, "step: $step\n$progress")
        }
        val r = load(ctx) ?: return CardState("none", "NOT RUN YET", 0, emptyList(),
            "No prototype run yet.\nPick a budget, then press Start.")
        // The ticker calls this every 1.5 s; build the card once per saved result object.
        cardCacheValue?.let { if (cardCacheFor === r) return it }
        val series = floats(r.optJSONArray("lossNextSeries") ?: r.optJSONArray("lossSeries"))
        val history = historyLines(ctx)
        val st = r.optString("status")
        val cs = if (st == "ready") {
            CardState("ready", "READY", 1000, series, readyDetail(r), sampleRows(r), sampleSummary(r), checkRows(r), history)
        } else when (st) {
            "error" -> CardState("error", "ERROR", 0, series, otherDetail(r), history = history)
            "stopped" -> CardState("stopped", "STOPPED", 0, series, otherDetail(r), history = history)
            "interrupted" -> CardState("interrupted", "INTERRUPTED", 0, emptyList(), otherDetail(r), history = history)
            else -> CardState("none", "NOT RUN YET", 0, emptyList(), otherDetail(r), history = history)
        }
        cardCacheFor = r
        cardCacheValue = cs
        return cs
    }

    /** Detail text for a saved non-ready result (error, stopped, interrupted); shared by cardState and report. */
    private fun otherDetail(r: JSONObject): String = when (r.optString("status")) {
        "error" -> "Last automatic run failed: ${r.optString("error")}\nPress Start to try again."
        "stopped" -> "Last automatic run stopped: ${r.optString("note").ifEmpty { "stopped by user" }}\nPress Start to run again." +
            stoppedDetail(r)
        "interrupted" -> "The last automatic run was interrupted (the app closed during the run).\nPress Start to run again."
        else -> "No prototype run yet.\nPick a budget, then press Start."
    }

    /**
     * Component totals and shape summary of a `Native.specJson()` object, one line per component.
     * Shared by the Dashboard spec card and `report` so both format the spec the same way.
     */
    fun specSummary(spec: JSONObject): String {
        val sb = StringBuilder()
        val comps = spec.optJSONArray("components")
        if (comps != null) for (i in 0 until comps.length()) {
            val o = comps.getJSONObject(i)
            sb.append(String.format(Locale.US, "%-16s %,12d / %,12d  %s\n", o.optString("name"), o.optLong("actual"),
                o.optLong("target"), if (o.optLong("actual") == o.optLong("target")) "ok" else "MISMATCH"))
        }
        sb.append("vocab ${spec.optInt("vocab")} · hidden ${spec.optInt("hidden")} · heads ${spec.optInt("heads")}×${spec.optInt("headDim")}")
        return sb.toString()
    }

    /**
     * Plain-text report of the saved automatic prototype result (result lines, automatic checks,
     * samples best first), the last manual check, the run history, and the model spec and device
     * the engine/app report at runtime. Only saved or measured values are printed; a section says
     * so when nothing exists yet.
     */
    fun report(ctx: Context): String {
        val sb = StringBuilder()
        val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val pi = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0) }.getOrNull()
        val device = listOf(android.os.Build.MANUFACTURER, android.os.Build.MODEL)
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(" ")
        sb.append("IMA Trainer — automatic prototype report\n")
        sb.append("app: ").append(pi?.versionName ?: "?").append(" (versionCode ").append(pi?.longVersionCode ?: -1)
            .append(") · package ").append(ctx.packageName).append("\n")
        sb.append("device: ").append(device.ifEmpty { "unknown" }).append(" · Android ").append(android.os.Build.VERSION.RELEASE)
            .append(" (API ").append(android.os.Build.VERSION.SDK_INT).append(") · ")
            .append(android.os.Build.SUPPORTED_ABIS.joinToString("+")).append("\n")
        sb.append("generated: ").append(stamp.format(java.util.Date())).append("\n")
        val spec = runCatching { JSONObject(Native.specJson()) }.getOrNull()
        if (spec != null) {
            sb.append("\nMODEL SPEC (reported by the engine)\n")
            sb.append("parameters: ").append(spec.optLong("totalParams")).append(" · packed payload: ")
                .append(spec.optLong("payloadBytes")).append(" bytes · Engram: ").append(spec.optLong("engramParams"))
                .append(" · valid: ").append(spec.optBoolean("valid")).append("\n")
            sb.append(specSummary(spec)).append("\n")
        }
        val r = load(ctx)
        if (r == null) {
            sb.append("\nRESULT\nNo automatic prototype result is saved yet. Press Start on the Dashboard to make one.\n")
        } else {
            val st = r.optString("status")
            sb.append("\nRESULT\nstatus: ").append(st.uppercase(Locale.US)).append("\n")
            val t = r.optLong("finishedAt", r.optLong("time", 0L))
            if (t > 0) sb.append("time: ").append(stamp.format(java.util.Date(t))).append("\n")
            when (st) {
                "ready" -> {
                    sb.append(readyDetail(r)).append("\n")
                    val checks = checkRows(r)
                    if (checks.isNotEmpty()) {
                        val passed = checks.count { it.ok }
                        sb.append("\nAUTOMATIC CHECKS (").append(passed).append(" / ").append(checks.size).append(" passed)\n")
                        for (c in checks) sb.append(if (c.ok) "  ✓ " else "  ✗ ").append(c.name).append(": ").append(c.detail).append("\n")
                    }
                    val rows = sampleRows(r)
                    if (rows.isNotEmpty()) {
                        sb.append("\nSAMPLES (best first)\n")
                        val sum = sampleSummary(r)
                        if (sum.isNotEmpty()) sb.append(sum).append("\n")
                        for ((i, s) in rows.withIndex()) {
                            sb.append(i + 1).append(". prompt: \"").append(s.prompt.replace("\n", "\\n")).append("\"\n")
                            sb.append("   text: \"").append(s.text.replace("\n", "\\n")).append("\"\n")
                            sb.append("   ").append(s.meta).append("\n")
                        }
                    }
                }
                "stopped", "error", "interrupted" -> sb.append(otherDetail(r)).append("\n")
                // load() reports a "running" file from a closed process as "interrupted", so a running
                // record only exists while the run is active; print the live step and progress.
                "running" -> sb.append("Run in progress at step: ").append(step).append("\n").append(progress).append("\n")
                else -> sb.append("No result lines available for this saved status.\n")
            }
        }
        val manual = loadManualCheck(ctx)
        if (manual != null && manual.optBoolean("ok")) {
            sb.append("\nLAST MANUAL CHECK (not part of the automatic result)\n")
            sb.append("prompt: \"").append(manual.optString("prompt").replace("\n", "\\n")).append("\" · session: ")
                .append(manual.optString("session")).append("\n")
            sb.append("text: \"").append(manual.optString("text").replace("\n", "\\n")).append("\" · ")
                .append(manual.optInt("tokens")).append(" tokens · readable ").append(manual.optInt("readable"))
                .append(" · all ids inside ").append(manual.optBoolean("inMask")).append(" · stopped by boundary ")
                .append(manual.optBoolean("stoppedByBoundary")).append("\n")
        }
        val hist = runCatching { loadHistory(ctx) }.getOrNull()
        val hn = hist?.length() ?: 0
        if (hn > 0) {
            sb.append("\nRUN HISTORY (newest first, ").append(hn).append(if (hn == 1) " run)\n" else " runs)\n")
            // The report prints every saved run (the card shows only the newest HISTORY_SHOWN).
            for (l in historyLines(ctx, hn, hist)) sb.append(l).append("\n")
        }
        return sb.toString().trimEnd() + "\n"
    }

    /**
     * One line for the held-out evaluation: NLL, bits/token, token count and the uniform reference
     * ln(256,000). Shared by the `unseen` check and the `unseen:` line of the card detail and report.
     */
    private fun unseenSummary(r: JSONObject): String {
        val nll = r.optDouble("evalNll", -1.0)
        return String.format(Locale.US, "NLL %.3f (%.2f bits/token) on %,d tokens after the trained part · uniform reference %.3f (ln 256,000)",
            nll, nll / Math.log(2.0), r.optInt("evalTokens", 0), r.optDouble("evalUniformNll", UNIFORM_NLL))
    }

    private fun budgetName(chunks: Int): String = when (chunks) {
        32 -> "Quick"
        128 -> "Standard"
        512 -> "Long"
        else -> ""
    }

    /** File with finished automatic runs, newest first (a JSON array of summaries). */
    fun historyFile(ctx: Context): File = File(Engine.logsDir(), "prototype_history.json")

    private fun readHistoryFile(ctx: Context): JSONArray? = runCatching {
        val f = historyFile(ctx)
        if (f.exists()) JSONArray(f.readText()) else null
    }.getOrNull()

    /** Key numbers of one finished run, kept in the history file and shown in the RUN HISTORY list. */
    private fun historyEntry(r: JSONObject, finishedAt: Long): JSONObject = JSONObject()
        .put("time", finishedAt)
        .put("budgetChunks", r.optInt("budgetChunks", 0))
        .put("startWeights", r.optString("startWeights")).put("resumedFrom", r.optString("resumedFrom"))
        .put("resumedTokens", r.optLong("resumedTokens", 0))
        .put("trainedTokens", r.optLong("trainedTokens", 0))
        .put("loss", r.optDouble("loss", -1.0)).put("lossNext", r.optDouble("lossNext", -1.0))
        .put("top1Acc", r.optDouble("top1Acc", -1.0)).put("tokensPerSec", r.optDouble("tokensPerSec", 0.0))
        .put("evalNll", r.optDouble("evalNll", -1.0))
        .put("checkpoint", r.optString("checkpoint"))

    /**
     * Saved run history, newest first. On first use (no history file yet) it holds the saved finished
     * result, so an existing result is not lost; nothing is invented.
     */
    @Synchronized
    fun loadHistory(ctx: Context): JSONArray {
        readHistoryFile(ctx)?.let { return it }
        val r = load(ctx)
        if (r != null && r.optString("status") == "ready") {
            return JSONArray().put(historyEntry(r, r.optLong("finishedAt", r.optLong("time", 0L))))
        }
        return JSONArray()
    }

    @Synchronized
    private fun saveHistory(ctx: Context, arr: JSONArray) {
        runCatching { historyFile(ctx).writeText(arr.toString(1)) }
    }

    @Synchronized
    private fun appendHistory(ctx: Context, old: JSONArray, r: JSONObject) {
        val out = JSONArray()
        out.put(historyEntry(r, r.optLong("finishedAt", System.currentTimeMillis())))
        for (i in 0 until minOf(old.length(), HISTORY_MAX - 1)) out.put(old.get(i))
        saveHistory(ctx, out)
    }

    /** History lines for the Dashboard card: the newest [HISTORY_SHOWN] runs, three short lines each. */
    private fun historyLines(ctx: Context, max: Int = HISTORY_SHOWN, loaded: JSONArray? = null): List<String> {
        val arr = loaded ?: runCatching { loadHistory(ctx) }.getOrNull() ?: return emptyList()
        val out = ArrayList<String>()
        val date = java.text.SimpleDateFormat("MM-dd HH:mm", Locale.US)
        for (i in 0 until minOf(arr.length(), max)) {
            val h = arr.optJSONObject(i) ?: continue
            val chunks = h.optInt("budgetChunks", 0)
            val name = budgetName(chunks).ifEmpty { "$chunks chunks" }
            val start = when (h.optString("startWeights")) {
                "fresh" -> "fresh weights"
                "checkpoint" -> "from ${h.optString("resumedFrom")} (" + String.format(Locale.US, "%,d", h.optLong("resumedTokens", 0)) + " tokens before)"
                else -> "start not recorded"
            }
            val top1 = h.optDouble("top1Acc", -1.0)
            val sb = StringBuilder()
            sb.append("#").append(i + 1).append("  ").append(date.format(java.util.Date(h.optLong("time", 0L))))
                .append(" · ").append(name).append(" ").append(chunks).append(" chunks · ").append(start).append("\n")
            sb.append("    ").append(String.format(Locale.US, "%,d", h.optLong("trainedTokens", 0))).append(" tokens · EMA ")
                .append(f3(h.optDouble("loss", -1.0))).append(" · next ").append(f3(h.optDouble("lossNext", -1.0)))
                .append(" · top-1 ").append(if (top1 >= 0) pct(top1) else "–")
                .append(" · eval ").append(f3(h.optDouble("evalNll", -1.0))).append("\n")
            sb.append("    ").append(String.format(Locale.US, "%.2f tok/s", h.optDouble("tokensPerSec", 0.0)))
                .append(" · ").append(h.optString("checkpoint").ifEmpty { "no checkpoint" })
            out.add(sb.toString())
        }
        return out
    }

    private fun budgetLabel(chunks: Int): String {
        val n = budgetName(chunks)
        return if (n.isEmpty()) "$chunks chunks" else "$n ($chunks chunks)"
    }

    private fun sampleRows(r: JSONObject): List<SampleRow> {
        val arr = r.optJSONArray("sampleCandidates")
        if (arr != null && arr.length() > 0) {
            val items = ArrayList<JSONObject>()
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { items.add(it) }
            val verified = items.any { it.has("inMask") && it.has("readable") }
            if (verified) {
                val out = ArrayList<SampleRow>()
                for ((i, c) in items.withIndex()) {
                    val meta = "${c.optInt("tokens")} tokens · mask [${c.optInt("maskMin", SAMPLE_VOCAB_MIN)}, ${c.optInt("maskMax", 0)}): " +
                        (if (c.optBoolean("inMask", false)) "all ids inside" else "ids outside") +
                        " · readable chars: ${c.optInt("readable", 0)} · stopped by boundary: ${c.optBoolean("stoppedByBoundary", false)}"
                    out.add(SampleRow(c.optString("prompt"), c.optString("text"), meta, i == 0))
                }
                return out
            }
            // Results saved by v1.1.0 have no mask/readability fields. Rank them as v1.1.0 did
            // (longest text first) and count readable characters from the saved text.
            items.sortByDescending { it.optString("text").length }
            val out = ArrayList<SampleRow>()
            for ((i, c) in items.withIndex()) {
                val text = c.optString("text")
                val meta = "${c.optInt("tokens")} tokens · mask [${c.optInt("maskMin", SAMPLE_VOCAB_MIN)}, ${c.optInt("maskMax", 0)})" +
                    " · readable chars: ${text.count { it.isLetterOrDigit() }} · stopped by boundary: ${c.optBoolean("stoppedByBoundary", false)}" +
                    " · saved by v1.1.0, mask not re-checked"
                out.add(SampleRow(c.optString("prompt"), text, meta, i == 0))
            }
            return out
        }
        // Older saved results have one sample and no candidate list.
        val text = r.optString("sample")
        val meta = sampleMeta(r)
        if (text.isEmpty() && meta.isEmpty()) return emptyList()
        return listOf(SampleRow(r.optString("prompt"), text, meta, true))
    }

    private fun sampleSummary(r: JSONObject): String {
        val arr = r.optJSONArray("sampleCandidates") ?: return ""
        var inMask = 0; var readable = 0; var n = 0
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            if (!c.has("inMask")) return ""
            n++
            if (c.optBoolean("inMask", false)) inMask++
            if (c.optInt("readable", 0) > 0) readable++
        }
        if (n == 0) return ""
        val lo = r.optInt("sampleVocabMin", SAMPLE_VOCAB_MIN)
        val hi = r.optInt("sampleVocabMax", 0)
        return "$n prompts · all ids inside mask [$lo, $hi): $inMask/$n · with readable text: $readable/$n"
    }

    private fun checkRows(r: JSONObject): List<CheckRow> {
        val arr = r.optJSONArray("checks") ?: return emptyList()
        val out = ArrayList<CheckRow>()
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            out.add(CheckRow(c.optString("name"), c.optBoolean("ok", false), c.optString("detail")))
        }
        return out
    }

    /** One line: how this run changed against the previous finished run. Empty when there is none. */
    private fun previousLine(r: JSONObject): String {
        val p = r.optJSONObject("previous") ?: return ""
        val parts = ArrayList<String>()
        fun delta(label: String, key: String, fmt: (Double) -> String) {
            val a = r.optDouble(key, -1.0); val b = p.optDouble(key, -1.0)
            if (a >= 0 && b >= 0) parts.add(label + " " + (if (a - b >= 0) "+" else "\u2212") + fmt(Math.abs(a - b)))
        }
        delta("next-token loss", "lossNext") { String.format(Locale.US, "%.3f", it) }
        delta("loss EMA", "loss") { String.format(Locale.US, "%.3f", it) }
        delta("top-1 accuracy", "top1Acc") { String.format(Locale.US, "%.1f%%", it * 100.0) }
        delta("unseen NLL", "evalNll") { String.format(Locale.US, "%.3f", it) }
        delta("speed", "tokensPerSec") { String.format(Locale.US, "%.2f tok/s", it) }
        if (parts.isEmpty()) return ""
        val chunks = p.optInt("budgetChunks", 0)
        val n = budgetName(chunks)
        return "vs previous " + (if (n.isEmpty()) "run" else "$n run") + " ($chunks chunks): " + parts.joinToString(" · ")
    }

    /** How the run started: fresh deterministic weights or a continued checkpoint. Empty for older saved results. */
    private fun startLine(r: JSONObject): String = when (r.optString("startWeights")) {
        "fresh" -> "fresh weights (same deterministic start every run)"
        "checkpoint" -> "continued from ${r.optString("resumedFrom")} (" +
            String.format(Locale.US, "%,d", r.optLong("resumedTokens")) + " tokens trained before this run)"
        else -> ""
    }

    private fun readyDetail(r: JSONObject): String {
        val ds = r.optString("dataset")
        val sb = StringBuilder()
        sb.append("budget: ").append(budgetLabel(r.optInt("budgetChunks", 0))).append("\n")
        val start = startLine(r)
        if (start.isNotEmpty()) sb.append("start: ").append(start).append("\n")
        sb.append("data: ").append(r.optString("dataSource").ifEmpty { "token stream" }).append(if (ds.isNotEmpty()) " ($ds)" else "").append("\n")
        sb.append("vocabulary: ").append(String.format(Locale.US, "%,d", r.optInt("vocabSize"))).append(" tokens")
        if (r.optBoolean("vocabReused")) sb.append(" (reused existing)")
        else if (!r.optBoolean("vocabTargetReached", true)) sb.append(" (target 256,000 not reached: corpus exhausted)")
        sb.append("\ntoken stream: ").append(r.optString("tokenStream")).append(" (")
            .append(String.format(Locale.US, "%,d", r.optLong("streamTokens"))).append(" tokens, ")
            .append(if (r.optString("tokenStreamStorage") == "saf") "microSD" else "internal").append(")\n")
        val chunksDone = r.optInt("chunksDone")
        val chunkSize = r.optInt("chunkTokens", CHUNK_TOKENS)
        val sessionMs = r.optDouble("sessionMs", 0.0)
        sb.append("training: ").append(chunksDone).append(" chunks · ")
            .append(String.format(Locale.US, "%,d", r.optLong("trainedTokens"))).append(" tokens of max ")
            .append(String.format(Locale.US, "%,d", chunksDone.toLong() * chunkSize)).append(" (chunks stop at EOS) · ")
            .append(String.format(Locale.US, "%.2f", r.optDouble("tokensPerSec", 0.0))).append(" tok/s")
        if (sessionMs > 0 && chunksDone > 0) sb.append(" · ").append(String.format(Locale.US, "%.0f", sessionMs / chunksDone)).append(" ms/chunk")
        sb.append("\nloss: EMA ").append(f3(r.optDouble("loss", -1.0))).append(" · next-token ").append(f3(r.optDouble("lossNext", -1.0)))
            .append(" · MTP ").append(f3(r.optDouble("lossMtp", -1.0)))
            .append("\n      ACL scope ").append(f3(r.optDouble("lossScope", -1.0))).append(" · boundary ").append(f3(r.optDouble("lossBoundary", -1.0)))
            .append(" · halt ").append(f3(r.optDouble("lossHalt", -1.0))).append(" · ponder ").append(f3(r.optDouble("lossPonder", -1.0)))
        if (r.has("top1Acc")) {
            sb.append("\naccuracy: top-1 ").append(pct(r.optDouble("top1Acc", 0.0))).append(" · MTP top-1 ").append(pct(r.optDouble("mtpTop1Acc", 0.0)))
                .append("\n          scope ").append(pct(r.optDouble("scopeAcc", 0.0))).append(" · boundary ").append(pct(r.optDouble("boundaryAcc", 0.0)))
                .append(" · engram hit ").append(pct(r.optDouble("engramHitRate", 0.0)))
        }
        if (r.has("avgCycles")) {
            sb.append("\ndepth: ").append(String.format(Locale.US, "%.2f", r.optDouble("avgCycles", 0.0))).append(" cycles · flip rate ")
                .append(String.format(Locale.US, "%.2e", r.optDouble("flipRate", 0.0))).append(" · engram confidence ")
                .append(String.format(Locale.US, "%.3f", r.optDouble("engramConfidence", 0.0)))
        }
        sb.append("\ncheckpoint: ").append(r.optString("checkpoint")).append(" (see Checkpoints)")
        // Results saved since v1.14.0 carry evalNll, or evalError when no tokens remained after the
        // trained part. Results saved before v1.14.0 have neither field and show no unseen line.
        if (r.has("evalNll") || r.has("evalError")) {
            sb.append("\nunseen: ")
            if (r.has("evalNll")) {
                sb.append(unseenSummary(r))
            } else {
                sb.append("not measured: ").append(r.optString("evalError").ifEmpty { "no evaluation result" })
            }
        }
        val prev = previousLine(r)
        if (prev.isNotEmpty()) sb.append("\n").append(prev)
        return sb.toString()
    }

    private fun stoppedDetail(r: JSONObject): String {
        if (!r.has("lossNext")) return ""
        val sb = StringBuilder()
        val start = startLine(r)
        if (start.isNotEmpty()) sb.append("\nstart: ").append(start)
        sb.append("\nprogress: ").append(r.optLong("chunksDone")).append(" chunks · ")
            .append(String.format(Locale.US, "%,d", r.optLong("trainedTokens"))).append(" tokens · loss EMA ")
            .append(f3(r.optDouble("loss", -1.0))).append(" · next-token ").append(f3(r.optDouble("lossNext", -1.0)))
        if (r.has("lossMtp")) sb.append("\n      MTP ").append(f3(r.optDouble("lossMtp", -1.0))).append(" · ACL scope ")
            .append(f3(r.optDouble("lossScope", -1.0))).append(" · boundary ").append(f3(r.optDouble("lossBoundary", -1.0)))
        return sb.toString()
    }

    private fun sampleMeta(r: JSONObject): String {
        val tokens = r.optInt("sampleTokens")
        val boundary = r.optBoolean("sampleStoppedByBoundary", false)
        if (r.optString("sample").isEmpty()) {
            return "no printable text: tokens generated: $tokens, ids [${r.optString("sampleIds")}], stopped by boundary: $boundary\n" +
                "note: the model emitted only whitespace or control bytes at this small budget. Pick Standard or Long for more training tokens."
        }
        val vmax = r.optInt("sampleVocabMax", 0)
        val mask = if (vmax > 0) " · mask [${r.optInt("sampleVocabMin", SAMPLE_VOCAB_MIN)}, $vmax)" else ""
        return "$tokens tokens$mask · stopped by boundary: $boundary"
    }

    private fun floats(a: JSONArray?): List<Float> =
        if (a == null || a.length() == 0) emptyList() else List(a.length()) { a.optDouble(it, 0.0).toFloat() }

    private fun f3(v: Double): String = if (v < 0) "–" else String.format(Locale.US, "%.3f", v)

    private fun pct(v: Double): String = String.format(Locale.US, "%.1f%%", v * 100.0)

    private fun fmtEta(sec: Long): String =
        if (sec >= 3600) String.format(Locale.US, "%d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
        else String.format(Locale.US, "%d:%02d", sec / 60, sec % 60)
}
