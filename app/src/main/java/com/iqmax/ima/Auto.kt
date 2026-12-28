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
 * checkpoint) -> held-out probe before training (the 128 tokens after the planned trained end,
 * scored on the starting weights, v1.49.24) -> train -> save a checkpoint -> generate sample
 * completions masked to the built vocabulary, so the picked ids always decode to text bytes ->
 * score the trained session on the unseen tokens that follow the trained part of the stream ->
 * held-out probe after training (the same probe window on the trained session; the unseen
 * evaluation itself when it scored that window, else one more forward pass). The start mode is
 * recorded in the result (startWeights, resumedFrom).
 * Every step acts on real files and reports real counts and measurements; nothing is pre-filled.
 * Saved files live in [PrototypeStore], shared text helpers in [PrototypeFormat], card state
 * and detail text in [PrototypeCard], history and comparison text in [PrototypeHistoryText], the
 * report in [PrototypeReport].
 */
object AutoPrototype {
    const val DATASET_ID = "Trelis/tiny-shakespeare"
    const val DATASET_FILE = "input.txt"
    const val CHUNK_TOKENS = 16
    const val SAMPLE_TOKENS = 24
    /** Length of the longer automatic sample that ignores the ACL boundary stop (the engine caps a completion at 128 tokens). */
    const val LONG_SAMPLE_TOKENS = 64
    /** Longest completion a manual check can ask for. */
    const val MAX_CHECK_TOKENS = 128
    /** Held-out evaluation after training: chunks read from the stream after the trained tokens. */
    const val EVAL_CHUNKS = 8
    /** First non-special token id: ids 0..15 are specials, 16..271 raw bytes, 272.. learned merges. */
    const val SAMPLE_VOCAB_MIN = 16
    private val PROMPTS = listOf("The ", "First Citizen:\n", "All:\n")
    private const val SAMPLE_BUDGET = 32L * 1024 * 1024
    private const val DATASET_LICENSE = "MIT (LICENSE file in the dataset repository; not in cardData)"

    private class Cancelled : RuntimeException("Stopped by user")
    private data class Src(val name: String, val file: File?, val uri: Uri?)

    @Volatile var running = false
    @Volatile var cancelRequested = false
    @Volatile var step = ""
    @Volatile var progress = ""
    @Volatile var progressPm = 0
    /** Key numbers of the last finished run, kept for the "vs previous run" line of the next result. */
    @Volatile private var prevSummary: JSONObject? = null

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
        val old = PrototypeStore.load(ctx)
        prevSummary = if (old != null && old.optString("status") == "ready") JSONObject()
            .put("budgetChunks", old.optInt("budgetChunks", 0))
            .put("loss", old.optDouble("loss", -1.0))
            .put("lossNext", old.optDouble("lossNext", -1.0))
            .put("tokensPerSec", old.optDouble("tokensPerSec", 0.0))
            .put("top1Acc", old.optDouble("top1Acc", -1.0))
            .put("evalNll", old.optDouble("evalNll", -1.0))
            // v1.49.25: the previous run's held-out probe numbers, so the comparison line can
            // show the probe gain change (a result saved before v1.49.24 gives the defaults,
            // which read as no valid probe).
            .put("probeBeforeNll", old.optDouble("probeBeforeNll", -1.0)).put("probeAfterNll", old.optDouble("probeAfterNll", -1.0))
            .put("probeTokens", old.optInt("probeTokens", 0)).put("probeStartToken", old.optLong("probeStartToken", -1L))
            .put("vocabLossMask", old.optInt("vocabLossMask", 0))
            .put("time", old.optLong("time", 0))
        else null
        // History before this run (seeded from the previous saved ready result on first use),
        // captured before the "running" state replaces result. On first use the store writes the
        // seeded entries right away, so a run that ends stopped or with an error cannot drop the
        // last ready run from the history.
        val before = try { PrototypeStore.historyBeforeRun(ctx) } catch (t: Throwable) { JSONArray() }
        running = true; cancelRequested = false; step = "start"; progress = "Preparing…"; progressPm = 0
        PrototypeStore.persist(ctx, JSONObject().put("status", "running").put("budgetChunks", maxChunks).put("time", System.currentTimeMillis()))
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
            if (out.optString("status") == "ready") PrototypeStore.appendHistory(ctx, before, out)
            PrototypeStore.persist(ctx, out)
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
        //    raw file, else download the small public default dataset. Since v1.47.1 the newest
        //    stream that can fill the budget is used (a newer but too-short stream is skipped).
        //    Since v1.48.0 a continued run prefers the stream its checkpoint recorded (the
        //    checkpoint's processed-token position is valid in that stream only), and when no
        //    existing stream can fill the budget an existing raw file is tokenized instead.
        val contInfo: CheckpointStore.Info? = if (continueFromCheckpoint) continueCheckpoint(ctx, fromCheckpoint) else null
        var hasVocab = Tokenizer.load(ctx)
        val need = PrototypeFormat.minStreamTokens(maxChunks, CHUNK_TOKENS)
        // Since v1.49.4 a fresh choice skips streams that cannot be opened for reading; their names
        // go into the result so the run card can say which stream was skipped.
        val unreadable = ArrayList<String>()
        var token: Src? = if (hasVocab) findTokenStream(ctx, need, contInfo?.stream, unreadable) else null
        if (unreadable.isNotEmpty()) res.put("unreadableStreams", JSONArray(unreadable))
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
                // No raw file to tokenize: when streams exist but none fits the budget, reuse the
                // newest readable stream so the short-stream refusal names it and its token counts.
                token = if (hasVocab) newestTokenStream(ctx) else null
                if (token == null && hasVocab) {
                    // Streams exist but none can be read (v1.49.5): stop with the error that names the
                    // newest stream, instead of downloading the default dataset as "No data yet".
                    tokenStreams(ctx).firstOrNull()?.src?.let { throw RuntimeException(PrototypeFormat.unreadableStreamError(it.name)) }
                }
                if (token != null) {
                    res.put("tokenReused", true).put("dataSource", token.name)
                    setStep("data", "Using existing token stream ${token.name}")
                } else {
                    setStep("data", "No data yet: downloading $DATASET_ID/$DATASET_FILE from Hugging Face…")
                    val src = downloadDefault(ctx) { have, total ->
                        progress = "Downloading $DATASET_ID/$DATASET_FILE: ${fmtBytes(have)} / ${fmtBytes(total)}"
                    }
                    raw = src
                    res.put("dataSource", src.name).put("dataset", DATASET_ID)
                }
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
        // "saf": a SAF document on removable storage (the microSD card); "saf_folder": a SAF folder on
        // non-removable storage (the report names it "SAF folder", not "microSD"); "app": internal storage.
        val streamStorage = if (tk.uri == null) "app" else if (Storage.target(ctx).removable) "saf" else "saf_folder"
        res.put("tokenStream", tk.name).put("tokenStreamStorage", streamStorage)
        // Identity of the stream content (name, bytes, SHA-256 of the whole stream file): written
        // into the new checkpoint's stream.json sidecar and compared with the checkpoint's recorded
        // stream on a continued run. Since v1.49.2 a stream that cannot be read (hash null) stops the
        // run here with a clear error that names the stream (before, the unknown identity was
        // accepted, the checkpoint was loaded and the native trainer failed with a bare open error).
        // The identity is non-null from here on (v1.49.3: the dead null branches are gone).
        val streamId = (if (tk.file != null) StreamIdentity.hash(tk.file, tk.name)
            else StreamIdentity.hash(ctx, tk.uri!!, tk.name))
            ?: throw RuntimeException(PrototypeFormat.unreadableStreamError(tk.name))
        val streamBytes = streamId.bytes
        val streamTokens = streamBytes / 4
        res.put("streamTokens", streamTokens)
        res.put("streamSha256", streamId.sha256)
        checkCancel()

        // 4. Starting weights, always recorded in the result:
        //    fresh      = reset the session to fresh deterministic weights (same start every run);
        //    checkpoint = load a valid checkpoint and continue training from it: the latest valid
        //                 one (fromCheckpoint null) or the chosen valid checkpoint by name.
        if (Engine.training) throw RuntimeException("A training run is already active. Stop it first.")
        // Stream token index where training reads: 0 for fresh weights, the model's processed-token
        // count for a continued run, so a continued run trains the next part of the stream.
        var streamOffset = 0L
        if (continueFromCheckpoint) {
            // Resolved at the data step since v1.48.0, so the run can prefer the checkpoint's stream.
            val chosen: CheckpointStore.Info = contInfo
                ?: throw RuntimeException("Continue from checkpoint was selected, but no checkpoint was resolved.")
            val vhash = vinfo.optString("hash")
            if (chosen.vocabLock.isNotEmpty() && vhash.isNotEmpty() && chosen.vocabLock != vhash)
                throw RuntimeException("The checkpoint ${chosen.name} was saved with a different vocabulary. Pick another checkpoint or use fresh weights.")
            // The processed-token count is a position in the stream the checkpoint trained on: a
            // different stream (the recorded SHA-256 in stream.json differs) is refused before the
            // checkpoint is loaded. An unknown identity on either side is accepted as before.
            val savedStream = chosen.stream
            PrototypeFormat.streamMismatchError(chosen.name, savedStream?.name ?: "", savedStream?.sha256 ?: "",
                tk.name, streamId.sha256)?.let { throw RuntimeException(it) }
            setStep("start", "Loading checkpoint ${chosen.name}…")
            checkCancel()
            val lr = Engine.loadCheckpoint(chosen.dir.absolutePath)
            if (!lr.optBoolean("ok")) throw RuntimeException("Could not load checkpoint ${chosen.name}: ${lr.optString("error").ifEmpty { "unknown error" }}")
            // Continue in the data too: the stream starts at the tokens the model already processed.
            val processed = Engine.refreshStatus().optLong("modelProcessedTokens", 0).coerceAtLeast(0)
            PrototypeFormat.offsetError(chosen.name, processed, streamTokens, tk.name)?.let { throw RuntimeException(it) }
            streamOffset = processed
            res.put("startWeights", "checkpoint").put("resumedFrom", chosen.name).put("resumedTokens", processed)
        } else {
            setStep("start", "Resetting the session to fresh deterministic weights…")
            checkCancel()
            Engine.resetSession()?.let { throw RuntimeException("Could not reset the session to fresh weights: $it.") }
            res.put("startWeights", "fresh")
        }
        // A full budget needs at least (budget - 1) × chunkTokens + 2 tokens in the stream: a chunk
        // consumes up to chunkTokens tokens (less when it stops at EOS). Refuse before training when
        // the stream is too short for the chosen budget (fresh runs and continued runs alike).
        PrototypeFormat.shortStreamError(tk.name, streamOffset, streamTokens, maxChunks, CHUNK_TOKENS)?.let {
            // Name the unreadable streams a fresh run skipped, so the message does not point only at
            // the short readable stream (v1.49.5).
            val extra = if (unreadable.isNotEmpty()) " Skipped unreadable streams: " + unreadable.joinToString(", ") + "." else ""
            throw RuntimeException(it + extra)
        }
        res.put("streamOffset", streamOffset)
        checkCancel()

        // 5. Train with the chosen starting weights; wait for the end of the run.
        if (Engine.training) throw RuntimeException("A training run is already active. Stop it first.")
        val ckptName = "proto_" + android.text.format.DateFormat.format("MMdd_HHmmss", System.currentTimeMillis()).toString()
        // Since v1.22.0 the automatic run trains and scores its loss over the built vocabulary
        // (ids [0, vocabSize)) instead of all 256,000 output ids; 0 when the vocabulary is too small
        // for a mask (the native engine then uses the full 256,000 ids). Recorded in the result as
        // vocabLossMask; older results and the Training tab have no mask (0 = full 256,000 ids).
        val maskHi = PrototypeFormat.vocabMask(vinfo.optInt("vocabSize", 0), SAMPLE_VOCAB_MIN)
        res.put("vocabLossMask", maskHi)
        // Since v1.23.0 the run records its learning-rate multiplier (engine flipScale); since
        // v1.27.0 the rate depends on the budget, read from the one budget table
        // PrototypeFormat.AUTO_BUDGETS (Quick 1.0, Standard and Long 0.5).
        val flipScale = PrototypeFormat.autoLearnScale(maxChunks).toFloat()
        res.put("flipScale", flipScale.toDouble())
        // v1.49.24 held-out probe: score the window right after the planned trained part on the
        // starting weights before any training step (the probe window starts at the planned end,
        // PrototypeFormat.probeWindowStart(streamOffset, maxChunks, CHUNK_TOKENS)). The session
        // config carries the vocabulary mask first, so the probe scores the same ids as training
        // and the unseen evaluation; the evaluator is a forward pass only and changes no weight.
        // Since v1.49.25 a config the engine does not accept records probeError instead of a
        // number measured with the wrong mask. The after score is taken in step 7. A probe that
        // cannot run (no tokens there, evaluator error) records probeError.
        val probeStart = PrototypeFormat.probeWindowStart(streamOffset, maxChunks, CHUNK_TOKENS)
        res.put("probeStartToken", probeStart)
        val probeCfgOk = Engine.setConfig(autoConfig(maskHi, flipScale))
        val probeErr: String
        val probeTokens: Int
        val probeBeforeNll: Double
        if (!probeCfgOk) {
            probeErr = "the engine did not accept the run config"
            probeTokens = 0
            probeBeforeNll = -1.0
        } else {
            setStep("probe", "Scoring " + (EVAL_CHUNKS * CHUNK_TOKENS) + " probe tokens at token " +
                String.format(Locale.US, "%,d", probeStart) + " before training…")
            checkCancel()
            val pb = scoreWindow(tk, probeStart, "the token stream has no tokens at the probe window")
            probeErr = pb.optString("error")
            probeTokens = if (probeErr.isEmpty()) pb.optInt("tokens", 0) else 0
            probeBeforeNll = if (probeErr.isEmpty()) pb.optDouble("nll", -1.0) else -1.0
        }
        setStep("train", "Training: 0 / $maxChunks chunks")
        progressPm = 0
        val st = train(ctx, tk, maxChunks, ckptName, streamOffset, streamId, maskHi, flipScale)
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
            .put("longSample", s.optJSONObject("long") ?: JSONObject()).put("longSampleMax", LONG_SAMPLE_TOKENS)

        // 7. Held-out evaluation: score the trained session (forward pass only, no weight change)
        //    on the next EVAL_CHUNKS chunks of the same stream, after the tokens training consumed.
        // The unseen tokens start after the part this run trained: stream offset + trained tokens.
        val evalStart = streamOffset + res.optLong("trainedTokens")
        setStep("eval", "Scoring unseen tokens after token " + String.format(Locale.US, "%,d", evalStart) + "…")
        val ev = scoreWindow(tk, evalStart, "the token stream has no tokens after the trained part")
        // The evaluator scores the same vocabulary mask as training (vocabMaskHi in its result;
        // 0 = the full 256,000 ids). The uniform reference is ln(mask) for a masked evaluation, so
        // the unseen NLL is compared with the right baseline (uniform over the scored ids).
        // Since v1.23.0 only the label is stored ("11,262" or "256,000"); PrototypeFormat derives
        // the NLL from it (ln of the parsed ids), so the two can never disagree.
        val evMask = PrototypeFormat.evalMask(ev)
        res.put("evalStartToken", ev.optLong("startToken")).put("evalChunks", ev.optInt("chunks", 0))
            .put("evalTokens", ev.optInt("tokens", 0)).put("evalMs", ev.optDouble("ms", 0.0))
            .put("evalUniformLabel", PrototypeFormat.vocabLabel(evMask))
        if (ev.optBoolean("ok")) {
            res.put("evalNll", ev.optDouble("nll", -1.0))
        } else {
            res.put("evalError", ev.optString("error"))
        }
        // v1.49.24 held-out probe, after score: the same window with the same mask. When the run
        // trained exactly the planned tokens (no chunk ended early at EOS) the unseen evaluation
        // above scored that window, so no second forward pass runs; otherwise the probe window
        // is scored once more on the trained session. Both scores must cover the same tokens.
        if (probeErr.isNotEmpty()) {
            res.put("probeError", probeErr)
        } else {
            val sameWindow = PrototypeFormat.probeReuseWindow(ev, probeStart)
            val pa = if (sameWindow) ev else { checkCancel(); scoreWindow(tk, probeStart, "the token stream has no tokens at the probe window") }
            when {
                pa.optBoolean("ok") && pa.optInt("tokens", 0) == probeTokens ->
                    res.put("probeTokens", probeTokens).put("probeBeforeNll", probeBeforeNll).put("probeAfterNll", pa.optDouble("nll", -1.0))
                !pa.optBoolean("ok") -> res.put("probeError", pa.optString("error"))
                else -> res.put("probeError", "the probe window changed between the two scores")
            }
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
        // Streams skipped because they could not be opened for reading (v1.49.4), named on the data line.
        val unreadable = r.optJSONArray("unreadableStreams")
        val skippedNames = if (unreadable != null) (0 until unreadable.length()).map { unreadable.optString(it) } else emptyList()
        add("data", streamTokens > 0, "token stream ${r.optString("tokenStream")} · ${String.format(Locale.US, "%,d", streamTokens)} tokens" + PrototypeFormat.skippedUnreadableNote(skippedNames))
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
            add("unseen", et > 0 && nll.isFinite() && nll > 0.0, PrototypeFormat.unseenSummary(r))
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

    /** One existing token stream (v1.48.0): source, modification time, token count and whether it is on the microSD card (SAF). */
    private class StreamFile(val src: Src, val modified: Long, val tokens: Long, val isSaf: Boolean)

    /**
     * Token stream for an automatic run that needs [needTokens] tokens or more; only positive-length
     * streams count. A continued run (v1.48.0) first takes the stream its checkpoint recorded
     * ([saved]: the same SHA-256, else the same name; [PrototypeFormat.isCheckpointStream]) when it
     * is present, whether or not it fits, so the checkpoint's token position stays valid and a too
     * short stream is refused by name. A stream with the recorded name that cannot be read is still
     * taken ([PrototypeFormat.savedStreamIndex], v1.49.5), so the run stops with the unreadable-
     * stream error that names it instead of switching streams. Otherwise the first readable
     * stream that can fill the budget is chosen ([PrototypeFormat.pickReadableStream], v1.49.4;
     * a cheap open/close probe, no full read; [PrototypeFormat.pickStream], v1.47.1, is kept as a
     * tested helper with no production caller) and the unreadable fitting streams before it are
     * added to [skipped] ([PrototypeFormat.skippedUnreadable], v1.49.5). Null when no readable
     * stream fits, so the caller can fall back to a raw file (v1.48.0).
     */
    private fun findTokenStream(ctx: Context, needTokens: Long, saved: StreamIdentity? = null, skipped: MutableList<String>? = null): Src? {
        val cands = tokenStreams(ctx)
        if (saved != null && (saved.sha256.isNotEmpty() || saved.name.isNotEmpty())) {
            // A continued run takes the stream the checkpoint recorded: a candidate with the recorded
            // SHA-256, else a candidate with the recorded name that cannot be read (SHA "").
            val shas = cands.map { if (saved.sha256.isNotEmpty()) streamSha(ctx, it.src) else "" }
            val si = PrototypeFormat.savedStreamIndex(cands.map { it.src.name }, shas, saved.sha256, saved.name)
            if (si >= 0) return cands[si].src
        }
        // Fresh choice: probe candidates in order (open/close, no read) until the first readable
        // stream that can fill the budget; pickReadableStream confirms it and skippedUnreadable
        // lists the unreadable fitting streams before it (v1.49.4/v1.49.5).
        val tokens = cands.map { it.tokens }
        val readable = MutableList(cands.size) { false }
        for (k in cands.indices) {
            if (tokens[k] < needTokens) continue
            if (canRead(ctx, cands[k].src)) { readable[k] = true; break }
        }
        val i = PrototypeFormat.pickReadableStream(tokens, readable, needTokens)
        if (skipped != null) for (k in PrototypeFormat.skippedUnreadable(tokens, readable, needTokens, i)) skipped.add(cands[k].src.name)
        return if (i >= 0) cands[i].src else null
    }

    /** Cheap readability probe for a stream (v1.49.4): opens and closes it; reads no tokens. */
    private fun canRead(ctx: Context, s: Src): Boolean = runCatching {
        if (s.file != null) {
            FileInputStream(s.file).use { }
            true
        } else {
            val pfd = ctx.contentResolver.openFileDescriptor(s.uri!!, "r")
            if (pfd != null) { pfd.close(); true } else false
        }
    }.getOrDefault(false)

    /** Newest existing readable token stream, for the short-stream refusal when no stream fits and no raw file exists (v1.48.0; unreadable ones skipped since v1.49.4). */
    private fun newestTokenStream(ctx: Context): Src? = tokenStreams(ctx).firstOrNull { canRead(ctx, it.src) }?.src

    /** SHA-256 of a stream file or SAF document; "" when it cannot be read. */
    private fun streamSha(ctx: Context, s: Src): String {
        val id = if (s.file != null) StreamIdentity.hash(s.file, s.name) else StreamIdentity.hash(ctx, s.uri!!, s.name)
        return id?.sha256 ?: ""
    }

    /**
     * Existing token streams (internal `.tokens` files and microSD SAF `.tokens` documents, positive
     * length; tokens = bytes / 4), newest first; the microSD stream first on a tie (v1.30.0; an
     * explicit sort key since v1.47.2).
     */
    private fun tokenStreams(ctx: Context): List<StreamFile> {
        val cands = ArrayList<StreamFile>()
        val t = Storage.target(ctx)
        if (t.saf && t.ok) {
            for (d in Storage.safTokenDocs(ctx)) {
                if (d.length() > 0) cands.add(StreamFile(Src(d.name ?: "tokens", null, d.uri), d.lastModified(), d.length() / 4, true))
            }
        }
        Engine.tokenizedDir().listFiles()
            ?.filter { it.name.endsWith(".tokens") && it.length() > 0 }
            ?.forEach { cands.add(StreamFile(Src(it.name, it, null), it.lastModified(), it.length() / 4, false)) }
        // Newest first; the microSD (SAF) stream first on a tie, as an explicit sort key (v1.47.2).
        cands.sortWith(compareByDescending<StreamFile> { it.modified }.thenBy { if (it.isSaf) 0 else 1 })
        return cands
    }

    /** The valid checkpoint a continued run starts from: [fromCheckpoint] by name, or the latest valid one (v1.48.0). */
    private fun continueCheckpoint(ctx: Context, fromCheckpoint: String?): CheckpointStore.Info {
        val valid = validCheckpoints(ctx)
        return if (fromCheckpoint == null) valid.firstOrNull()
            ?: throw RuntimeException("Continue from checkpoint was selected, but no valid checkpoint exists yet. Use fresh weights for the first run.")
        else valid.firstOrNull { it.name == fromCheckpoint }
            ?: throw RuntimeException("The chosen checkpoint $fromCheckpoint is not valid or no longer exists. Pick another checkpoint or use fresh weights.")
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
        if (!meta.ok) throw RuntimeException("$DATASET_ID: ${meta.error}")
        val rev = meta.sha.ifEmpty { "main" }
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
        // v1.49.15: every encoder path gets the cancellation flag, and the streaming paths open their
        // own vocabulary handle from the vocabulary file (freed when the job ends).
        val vocabPath = Tokenizer.vocabFile(ctx).absolutePath
        val cancelled = { cancelRequested }
        if (t.saf) {
            if (!t.ok) throw RuntimeException("microSD folder permission is missing")
            val dir = Storage.safTokenDir(ctx, true) ?: throw RuntimeException("cannot create ima/tokenized on the storage folder")
            val doc = dir.createFile("application/octet-stream", name) ?: throw RuntimeException("cannot create $name on the storage folder")
            try {
                val r = openInput().use { i ->
                    Tokenizer.tokenizeStreamTo(i, { ctx.contentResolver.openOutputStream(doc.uri) }, vocabPath, false,
                        { b, tk -> onProg("${fmtBytes(b)} → $tk tokens") }, cancelled)
                }
                if (!r.optBoolean("ok")) throw RuntimeException(r.optString("error"))
                return Src(name, null, doc.uri)
            } catch (e: Throwable) {
                runCatching { doc.delete() }
                // A Stop during tokenization ends the run as stopped, not as an error.
                checkCancel()
                throw e
            }
        }
        val f = File(Engine.tokenizedDir(), name)
        val srcFile = src.file
        val r = if (srcFile != null) {
            // Internal raw file: parallel native encoder (same stream layout, up to 4 threads).
            Tokenizer.encodeFileParallel(ctx, srcFile, f, false, { b, tk -> onProg("${fmtBytes(b)} → $tk tokens (parallel)") }, cancelled)
        } else openInput().use { i ->
            Tokenizer.tokenizeStream(i, f, vocabPath, false, { b, tk -> onProg("${fmtBytes(b)} → $tk tokens") }, cancelled)
        }
        if (!r.optBoolean("ok")) { checkCancel(); throw RuntimeException(r.optString("error")) }
        return Src(name, f, null)
    }

    /**
     * Engine config of one automatic training run (same values as before v1.49.24, now one
     * owner): the held-out probe sets it before the pre-training score so that score uses the
     * same vocabulary mask and learning-rate scale as the run, and [train] sets it again before
     * training starts (identical values, so the engine keeps its state).
     */
    private fun autoConfig(vocabMaskHi: Int, flipScale: Float): String = JSONObject()
        .put("optimizer", "diode").put("recurrentEnabled", true).put("adaptiveDepth", true)
        .put("fixedCycles", 2).put("maxCycles", 4).put("engramEnabled", true)
        .put("engramNgramEnabled", true).put("engramAssocEnabled", true)
        .put("mtpEnabled", true).put("aclEnabled", true).put("binaryKvCache", true)
        .put("vocabMaskHi", vocabMaskHi).put("flipScale", flipScale.toDouble()).toString()

    /** Starts training in the engine thread from stream token [streamOffset], keeps the process in the foreground through TrainingService, waits for the result. */
    private fun train(ctx: Context, token: Src, chunks: Int, name: String, streamOffset: Long, stream: StreamIdentity, vocabMaskHi: Int = 0, flipScale: Float = 1.0f): JSONObject {
        val ed = Storage.prefs(ctx).edit()
            .putInt("train_max_chunks", chunks)
            .putInt("train_chunk_tokens", CHUNK_TOKENS)
            .putInt("train_ckpt_every", 0)
            .putLong("train_resume_tokens", streamOffset)
            .putString("train_ckpt_name", name)
        if (token.file != null) ed.putString("train_token_file", token.file.absolutePath).putString("train_token_uri", "")
        else ed.putString("train_token_file", "").putString("train_token_uri", token.uri!!.toString())
        ed.apply()
        Engine.setConfig(autoConfig(vocabMaskHi, flipScale))
        val latch = CountDownLatch(1)
        val done = AtomicReference<JSONObject>()
        val cb: (JSONObject) -> Unit = { jo -> done.set(jo); latch.countDown() }
        if (token.file != null) Engine.startTraining(token.file, chunks, CHUNK_TOKENS, 0, streamOffset, name, stream, cb)
        else Engine.startTrainingUri(token.uri!!, chunks, CHUNK_TOKENS, 0, streamOffset, name, stream, cb)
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
                String.format(Locale.US, "%.2f", tps) + " tok/s\nloss EMA " + PrototypeFormat.f3(st.optDouble("loss", -1.0)) +
                " · next-token " + PrototypeFormat.f3(st.optDouble("lossNext", -1.0)) + " · MTP " + PrototypeFormat.f3(st.optDouble("lossMtp", -1.0)) +
                (if (etaSec > 0) " · ETA " + PrototypeFormat.fmtEta(etaSec) else "")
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
     * [lo, hi) by the native engine. [stopAtBoundary] false lets generation pass an ACL scope
     * boundary. Returns tokens, cleaned text, readable count, mask bounds,
     * inMask, boundary stop, boundary stop flag, first boundary step, scope/boundary/cycles, draft stats, acceptance rate and ms.
     * Blocking: call off the UI thread.
     */
    fun maskedCompletion(promptIds: IntArray, maxTokens: Int, lo: Int, hi: Int, scope: Int = 0, domain: Int = 0, stopAtBoundary: Boolean = true): JSONObject {
        val r = Engine.generate(promptIds, maxTokens, scope, domain, lo, hi, stopAtBoundary)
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
            .put("stopAtBoundary", stopAtBoundary).put("firstBoundaryStep", r.optInt("firstBoundaryStep", -1))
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
     * letters/digits, then longest text. After that, the best prompt is generated again for up to
     * [LONG_SAMPLE_TOKENS] tokens with the ACL boundary stop off (`long`), so a sample that an early
     * boundary ended can be read at full length; the longer sample records the boundary-stop flag
     * and the token count after which a boundary would have stopped it.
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
        checkCancel()
        val lp = b.optString("prompt")
        val lc = maskedCompletion(intArrayOf(1) + Tokenizer.encode(lp), LONG_SAMPLE_TOKENS, SAMPLE_VOCAB_MIN, vocabSize, stopAtBoundary = false)
        val ltoks = lc.optJSONArray("tokens") ?: JSONArray()
        val long = JSONObject().put("prompt", lp).put("text", lc.optString("text")).put("tokens", ltoks.length())
            .put("ids", idsText(ltoks.mid(24))).put("maskMin", lc.optInt("maskMin")).put("maskMax", lc.optInt("maskMax"))
            .put("inMask", lc.optBoolean("inMask")).put("readable", lc.optInt("readable"))
            .put("stoppedByBoundary", lc.optBoolean("stoppedByBoundary", false))
            .put("firstBoundaryStep", lc.optInt("firstBoundaryStep", -1)).put("ms", lc.optDouble("ms", 0.0))
        return JSONObject().put("text", b.optString("text")).put("prompt", b.optString("prompt"))
            .put("tokens", b.optInt("tokens")).put("ids", b.optString("ids"))
            .put("stoppedByBoundary", b.optBoolean("stoppedByBoundary", false)).put("candidates", all).put("long", long)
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

    /**
     * One held-out window score, normalized (v1.49.25): [evaluateUnseen] plus the classification
     * the three scoring sites share (the probe before score, the unseen evaluation and the probe
     * after score). The returned object is the evaluator result with `ok` true only when the
     * evaluator succeeded and scored at least one token, and `error` set to the reason otherwise:
     * the evaluator error (or "the evaluator returned no result"), or [emptyText] when the
     * evaluator succeeded but scored no tokens because the stream has none at that window.
     * `nll`, `tokens`, `startToken`, `chunks`, `vocabMaskHi` and `ms` stay as returned.
     */
    private fun scoreWindow(tk: Src, start: Long, emptyText: String): JSONObject {
        val r = evaluateUnseen(tk, start)
        val ok = r.optBoolean("ok", false)
        val tokens = r.optInt("tokens", 0)
        val err = when {
            !ok -> r.optString("error").ifEmpty { "the evaluator returned no result" }
            tokens <= 0 -> emptyText
            else -> ""
        }
        return r.put("ok", ok && tokens > 0).put("error", err)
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

    /**
     * Manual check (on demand): one masked completion with a prompt typed by the user, through the
     * same helper as the automatic samples. [maxTokens] is clamped to [1, MAX_CHECK_TOKENS]
     * (default [SAMPLE_TOKENS]); [stopAtBoundary] false lets the completion pass an ACL scope
     * boundary. A new app process starts from fresh weights, so when the
     * session has not trained yet the latest valid checkpoint is loaded first; the result records
     * which session was used. It does not change the saved automatic prototype result.
     * Blocking: call off the UI thread.
     */
    fun manualCheck(ctx: Context, prompt: String, maxTokens: Int = SAMPLE_TOKENS, stopAtBoundary: Boolean = true): JSONObject {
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
        val len = maxTokens.coerceIn(1, MAX_CHECK_TOKENS)
        val c = maskedCompletion(intArrayOf(1) + Tokenizer.encode(text), len, SAMPLE_VOCAB_MIN, vocabSize, stopAtBoundary = stopAtBoundary)
        val toks = c.optJSONArray("tokens") ?: JSONArray()
        val jo = JSONObject().put("ok", true).put("time", System.currentTimeMillis())
            .put("prompt", text).put("session", session)
            .put("text", c.optString("text")).put("readable", c.optInt("readable"))
            .put("tokens", toks.length()).put("ids", idsText(toks))
            .put("maskMin", c.optInt("maskMin")).put("maskMax", c.optInt("maskMax")).put("inMask", c.optBoolean("inMask"))
            .put("stoppedByBoundary", c.optBoolean("stoppedByBoundary", false))
            .put("stopAtBoundary", stopAtBoundary).put("maxTokens", len)
            .put("firstBoundaryStep", c.optInt("firstBoundaryStep", -1))
            .put("ms", c.optDouble("ms", 0.0)).put("draftChecks", c.optInt("draftChecks", 0))
            .put("acceptedDrafts", c.optInt("acceptedDrafts", 0))
        PrototypeStore.saveManualCheck(ctx, jo)
        return jo
    }
}
