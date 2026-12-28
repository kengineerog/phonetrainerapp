package com.iqmax.ima

import android.content.Context
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/** Tokenizer handle management and bounded-memory streaming tokenization. */
object Tokenizer {
    /** Error text of a cancelled tokenization job (the Rust encoder returns the same text). */
    const val CANCELLED = "cancelled"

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
     * rule (`tokenizer/src/lib.rs` `stream_tests`). Since v1.49.15 [cancelled] is asked before each
     * 256 KiB read and before the final piece: true stops the job with error [CANCELLED].
     */
    private fun encodeTo(input: InputStream, out: OutputStream, vocab: Long, codeDomain: Boolean,
                         onProgress: (Long, Long) -> Unit, cancelled: () -> Boolean): Pair<Long, Long> {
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
            if (cancelled()) throw IllegalStateException(CANCELLED)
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
        if (cancelled()) throw IllegalStateException(CANCELLED)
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
     * Since v1.49.15 the job opens its own vocabulary handle from [vocabPath] (freed when it ends),
     * so a reload of the shared [handle] on another tab cannot free it during the job; [cancelled]
     * stops the job (error [CANCELLED], `.tmp` removed, output untouched).
     */
    fun tokenizeStream(input: InputStream, outFile: File, vocabPath: String, codeDomain: Boolean,
                       onProgress: (Long, Long) -> Unit, cancelled: () -> Boolean = { false }): JSONObject {
        val vocab = TokNative.nativeLoad(vocabPath)
        if (vocab == 0L) return JSONObject().put("ok", false).put("error", "vocabulary not loaded")
        try {
            val tmp = File(outFile.absolutePath + ".tmp")
            return try {
                val (bytes, tokens) = FileOutputStream(tmp).use { fos ->
                    encodeTo(input, BufferedOutputStream(fos, 1 shl 17), vocab, codeDomain, onProgress, cancelled)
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
        } finally {
            TokNative.nativeFree(vocab)
        }
    }

    /** Same streaming tokenization, but the caller opens the output (for example a SAF document on microSD). */
    fun tokenizeStreamTo(input: InputStream, openOut: () -> OutputStream?, vocabPath: String, codeDomain: Boolean,
                         onProgress: (Long, Long) -> Unit, cancelled: () -> Boolean = { false }): JSONObject {
        val vocab = TokNative.nativeLoad(vocabPath)
        if (vocab == 0L) return JSONObject().put("ok", false).put("error", "vocabulary not loaded")
        try {
            return try {
                val os = openOut() ?: return JSONObject().put("ok", false).put("error", "cannot open tokenized output")
                val (bytes, tokens) = BufferedOutputStream(os, 1 shl 17).use { out ->
                    encodeTo(input, out, vocab, codeDomain, onProgress, cancelled)
                }
                JSONObject().put("ok", true).put("bytes", bytes).put("tokens", tokens)
            } catch (t: Throwable) {
                JSONObject().put("ok", false).put("error", t.message ?: t.toString())
            }
        } finally {
            TokNative.nativeFree(vocab)
        }
    }

    /**
     * Parallel file tokenization in the native Rust encoder (internal files only; the Rust encoder
     * reads and writes filesystem paths). Writes the same stream layout as [tokenizeStream]:
     * <bos>, optional <|code|>, an <eos> after every 512 text tokens, <|/code|> if [codeDomain],
     * final <eos>. Uses min(4, cores) threads. Returns {ok, bytes, tokens, ms, threads, file} or
     * {ok:false, error}; tokens counts the text token ids only (the markers are extra ids).
     * Since v1.49.15 it calls `nativeEncodeFileCancellable`: [cancelled] is asked at every progress
     * report; true stops the encode with error [CANCELLED] and removes the `.tmp` file.
     */
    fun encodeFileParallel(ctx: Context, input: File, outFile: File, codeDomain: Boolean,
                           onProgress: (Long, Long) -> Unit, cancelled: () -> Boolean = { false }): JSONObject {
        val vocab = vocabFile(ctx)
        if (!vocab.exists()) return JSONObject().put("ok", false).put("error", "vocabulary not built")
        val threads = minOf(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
        val cb = object : EncodeProgressCancel {
            override fun onProgress(read: Long, written: Long): Boolean {
                onProgress(read, written)
                return !cancelled()
            }
        }
        fun cleanup() { runCatching { File(outFile.absolutePath + ".tmp").delete() } }
        val raw = try {
            TokNative.nativeEncodeFileCancellable(input.absolutePath, outFile.absolutePath, vocab.absolutePath, threads, "", codeDomain, 512, cb)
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

/**
 * State of the single raw-file tokenization job started from the Training tab (v1.49.15). It lives
 * outside the screen so a tab switch or an activity recreation still shows the job status and the
 * Cancel button. One job at a time; the worker in TrainingScreen updates [bytes] and [tokens] and
 * ends the job with an outcome. Since v1.49.16 [statusLine] is the text of the Token stream card's
 * job line (progress, result or error), written only by the screen's refresh().
 */
object TokenizeJob {
    const val IDLE = "idle"
    const val RUNNING = "running"
    const val DONE = "done"
    const val CANCELLED = "cancelled"
    const val FAILED = "failed"

    @Volatile var active = false; private set
    @Volatile var phase = IDLE; private set
    @Volatile var label = ""; private set
    @Volatile var bytes = 0L; private set
    @Volatile var tokens = 0L; private set
    @Volatile var cancelRequested = false; private set
    /** Detail of the finished job: tokens, output file and speed for [DONE]; the error for [FAILED]. */
    @Volatile var note = ""; private set

    /** Claims the job for [label]; false when another tokenization job is active. */
    @Synchronized
    fun begin(label: String): Boolean {
        if (active) return false
        active = true; phase = RUNNING; this.label = label; bytes = 0L; tokens = 0L; cancelRequested = false; note = ""
        return true
    }

    fun progress(bytes: Long, tokens: Long) { this.bytes = bytes; this.tokens = tokens }

    fun requestCancel() { if (active) cancelRequested = true }

    /**
     * Releases the job with its outcome ([DONE], [CANCELLED], [FAILED]; [IDLE] clears the line) and
     * the detail [note] shown after the outcome. [bytes] and [tokens] keep the last progress values.
     */
    @Synchronized
    fun end(outcome: String = IDLE, note: String = "") {
        phase = outcome; this.note = note; cancelRequested = false; active = false
    }

    /** Progress line of the running job: `Tokenizing input.txt: 1.0 MB → 240000 tokens` (+ ` · cancelling…`). */
    fun runningLine(): String =
        "Tokenizing $label: ${fmtBytes(bytes)} → $tokens tokens" + (if (cancelRequested) " · cancelling…" else "")

    /**
     * Text of the Token stream card's job status line: the progress line while a job runs, else the
     * outcome of the last job, or "" when no job ran since the screen was built:
     * `Tokenized input.txt: 480812 tokens → input.txt_86849.tokens · parallel, 4 threads, 4364 ms`,
     * `Tokenization cancelled: big_cancel.txt (4.0 MB read, 900000 tokens)`,
     * `Tokenization failed: <error>`.
     */
    fun statusLine(): String = when {
        active -> runningLine()
        phase == DONE -> "Tokenized $label: $note"
        phase == CANCELLED -> "Tokenization cancelled: $label" + (if (bytes > 0L || tokens > 0L) " (${fmtBytes(bytes)} read, $tokens tokens)" else "")
        phase == FAILED -> if (note.isEmpty()) "Tokenization failed: $label" else "Tokenization failed: $note"
        else -> ""
    }
}
