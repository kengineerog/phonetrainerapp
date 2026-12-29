package com.iqmax.ima

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.system.Os
import android.system.OsConstants
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Global engine controller: owns the native session pointer and training thread. */
object Engine {
    lateinit var app: Context
    @Volatile var ptr: Long = 0L
    @Volatile var training = false
    @Volatile var statusJson: String = "{}"
    @Volatile var phase: String = "idle"
    /**
     * Token-stream identity of the current session's trained tokens when known: set by a prototype
     * run (its stream) or a loaded checkpoint's `stream.json`; cleared by fresh weights and by
     * Training-tab runs (which record no identity). Written into `stream.json` on a manual save.
     */
    @Volatile private var sessionStream: StreamIdentity? = null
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

    /**
     * Binds the engine to the application and starts the native session on a worker thread
     * (v1.49.45). Building the session allocates the 256M-parameter model, which takes seconds on
     * a slow device: it used to run inside `MainActivity.onCreate` on the UI thread, so the first
     * launch after an install or an update could show the system dialog `IMA Trainer isn't
     * responding`. Returns at once.
     */
    fun init(ctx: Context) {
        app = ctx.applicationContext
        warmUp()
    }

    @Volatile private var warming = false
    private val warmLock = Any()

    /**
     * Starts the native session on a worker thread when it does not exist yet (v1.49.45): the
     * worker calls [ensure] and then applies the saved scheduler profile and excluded core. A
     * failed creation (`Native.create()` returned 0) stays marked as warming, so the 1.5 s UI
     * ticker does not retry it; the next explicit [ensure] call tries again. Returns at once.
     */
    fun warmUp() {
        if (ptr != 0L) return
        synchronized(warmLock) {
            if (warming) return
            warming = true
        }
        Thread({
            runCatching {
                if (ensure() != 0L) {
                    val p = Storage.prefs(app)
                    withSession { Native.setSchedulerProfile(it, p.getInt("sched_profile", 1)) }
                    val ex = p.getInt("excluded_core", -1)
                    if (ex != -1) withSession { Native.schedulerRefresh(it, ex) }
                }
            }
            if (ptr != 0L) warming = false
        }, "ima-engine-warmup").start()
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
            if (training) busy = true else { old = ptr; ptr = fresh; sessionStream = null; liveFlipScale = 1.0 }
        } finally { wl.unlock() }
        if (busy) { runCatching { Native.destroy(fresh) }; return "a training run is active" }
        if (old != 0L) runCatching { Native.destroy(old) }
        return null
    }

    /**
     * Fresh status from the native session. It never waits on a session swap (during one it
     * returns the last saved status) and never builds the session on the caller's thread: while
     * the worker thread builds the first session (v1.49.45) it makes sure the worker runs and
     * returns the cached status with state `starting` ([EngineStart.pendingStatus]).
     */
    fun refreshStatus(): JSONObject {
        return try {
            val rl = sessionLock.readLock()
            if (!rl.tryLock()) return JSONObject(statusJson).put("state", phase)
            try {
                val p = ptr
                if (p == 0L) {
                    warmUp()
                    return EngineStart.pendingStatus(statusJson)
                }
                JSONObject(Native.statusJson(p))
            } finally { rl.unlock() }
        } catch (e: Exception) { JSONObject().put("state", "idle") }
    }

    /**
     * flipScale the live session holds (v1.27.0): set by [setConfig] when the engine accepts the
     * config and reset to 1.0 with a fresh session. The Training-tab spinner reads this cache
     * instead of making a JNI call in build() on the UI thread.
     */
    @Volatile var liveFlipScale: Double = 1.0
        private set
    // @Synchronized (v1.27.1): concurrent setConfig callers run one after the other, and the cache
    // write stays under the session read lock with the native set, so liveFlipScale always names
    // the flipScale of the last accepted call (resetSession sets 1.0 under the write lock).
    @Synchronized
    fun setConfig(json: String): Boolean = withSession { s ->
        val ok = Native.setConfig(s, json)
        if (ok) runCatching { liveFlipScale = PrototypeFormat.normalizeScale(JSONObject(json).optDouble("flipScale", 1.0)) }
        ok
    }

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
        if (r.optBoolean("ok")) {
            writeVocabLock(dir)
            // A manually saved checkpoint carries the stream identity of the current session when
            // known; a directory without identity must not keep a stale sidecar from before.
            val sid = sessionStream
            if (sid != null) StreamIdentity.write(dir, sid)
            else runCatching { File(dir, StreamIdentity.FILE).delete() }
        }
        return r
    }

    /** Loads and verifies a checkpoint. Refused with a JSON error while training is active. */
    fun loadCheckpoint(dir: String): JSONObject {
        val r = withModelIfIdle { JSONObject(Native.loadCheckpoint(it, dir)) }
            ?: return JSONObject().put("ok", false).put("error", TRAINING_BUSY)
        if (r.optBoolean("ok")) sessionStream = StreamIdentity.read(File(dir))
        return r
    }

    /** Greedy generation. [vocabMin]..[vocabMax] masks picks to ids that decode with the built vocabulary (0/0 = all 256K ids). With [stopAtBoundary] false an ACL scope boundary does not end generation. Refused with an error while training is active. */
    fun generate(prompt: IntArray, maxTokens: Int, scope: Int, domain: Int, vocabMin: Int = 0, vocabMax: Int = 0, stopAtBoundary: Boolean = true): JSONObject =
        withModelIfIdle { JSONObject(Native.generate(it, prompt, maxTokens, scope, 0, domain, vocabMin, vocabMax, stopAtBoundary)) }
            ?: JSONObject().put("error", TRAINING_BUSY).put("tokens", JSONArray())

    /**
     * Evaluates the current session on a token stream without training: up to [maxChunks] chunks
     * of up to [chunkTokens] tokens, starting at token index [startToken] (ids are 4 bytes each).
     * Returns the native result `{"ok":true,"nll":…,"tokens":…,"chunks":…}` or
     * `{"ok":false,"error":…}`. Refused while training is active. Blocking: call off the UI thread.
     */
    fun evaluateFile(file: File, startToken: Long, maxChunks: Int, chunkTokens: Int): JSONObject =
        evaluateSource(startToken, maxChunks, chunkTokens) {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        }

    /** [evaluateFile] for a tokenized stream opened through the Storage Access Framework. */
    fun evaluateUri(uri: Uri, startToken: Long, maxChunks: Int, chunkTokens: Int): JSONObject =
        evaluateSource(startToken, maxChunks, chunkTokens) {
            app.contentResolver.openFileDescriptor(uri, "r") ?: throw RuntimeException("cannot open tokenized file")
        }

    private fun evaluateSource(startToken: Long, maxChunks: Int, chunkTokens: Int,
                               open: () -> ParcelFileDescriptor): JSONObject {
        try {
            return withModelIfIdle { p ->
                open().use { pfd ->
                    if (startToken > 0) Os.lseek(pfd.fileDescriptor, startToken * 4L, OsConstants.SEEK_SET)
                    // The native evaluator closes the descriptor it receives.
                    JSONObject(Native.evaluateFile(p, pfd.detachFd(), maxChunks, chunkTokens))
                }
            } ?: JSONObject().put("ok", false).put("error", TRAINING_BUSY)
        } catch (t: Throwable) {
            return JSONObject().put("ok", false).put("error", t.message ?: t.toString())
        }
    }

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

    /**
     * Starts training on [tokenFile]; [resumeTokens] is the token index in the stream where reading
     * starts (0 = start of the stream). [stream] is the identity of the stream content when the
     * caller knows it (automatic prototype runs): it is written into the checkpoint sidecar
     * `stream.json` when the run saves its checkpoint, so a later continued run can check that it
     * trains on the same stream. Null (the Training tab) records no identity.
     */
    fun startTraining(tokenFile: File, maxChunks: Int, chunkTokens: Int, ckptEvery: Int,
                      resumeTokens: Long, name: String, stream: StreamIdentity? = null,
                      onDone: (JSONObject) -> Unit) =
        startTrainingSource(maxChunks, chunkTokens, ckptEvery, resumeTokens, name, stream, onDone) {
            ParcelFileDescriptor.open(tokenFile, ParcelFileDescriptor.MODE_READ_ONLY)
        }

    /** [startTraining] for a tokenized stream opened through the Storage Access Framework (microSD or any SAF tree). */
    fun startTrainingUri(uri: Uri, maxChunks: Int, chunkTokens: Int, ckptEvery: Int,
                         resumeTokens: Long, name: String, stream: StreamIdentity? = null,
                         onDone: (JSONObject) -> Unit) =
        startTrainingSource(maxChunks, chunkTokens, ckptEvery, resumeTokens, name, stream, onDone) {
            app.contentResolver.openFileDescriptor(uri, "r") ?: throw RuntimeException("cannot open tokenized file")
        }

    private fun startTrainingSource(maxChunks: Int, chunkTokens: Int, ckptEvery: Int, resumeTokens: Long,
                                    name: String, stream: StreamIdentity?, onDone: (JSONObject) -> Unit,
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
            val trained = phase == "done" || phase == "stopped"
            // The session now holds the weights of this run: its stream is the one trained on
            // (null for the Training tab, which records no identity). Set before training=false.
            sessionStream = if (trained) stream else null
            training = false
            if (trained) {
                val ck = File(ckptDir)
                writeVocabLock(ck)
                if (stream != null) StreamIdentity.write(ck, stream)
                else runCatching { File(ck, StreamIdentity.FILE).delete() }
            }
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
