package com.iqmax.ima

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.InputStream

/** A tokenized stream for experiments: an internal file or a SAF (microSD) document. */
data class TokenSrc(val name: String, val file: File?, val uri: Uri?)
/**
 * Runner and file I/O of the controlled experiments; the definitions live in [ExperimentDefs]
 * (pure Kotlin, host-tested; v1.29.0), the setup prefs in [ExperimentForm].
 */
object Experiments {
    @Volatile var cancelRequested = false

    /**
     * Highest token id in the first 2,000,000 int32 LE tokens of [ins] plus one, as a mask count
     * for `ModelConfig.vocabMaskHi`: 0 when the stream is empty or the range is not a usable mask
     * (below [PrototypeFormat.MASK_MIN] or the full head). Pure, so host tests can call it.
     */
    fun streamMask(ins: InputStream): Int {
        val b = ByteArray(4)
        var max = 0
        var count = 0
        val input = if (ins is BufferedInputStream) ins else BufferedInputStream(ins, 1 shl 16)
        while (count < 2_000_000) {
            var got = 0
            while (got < 4) {
                val n = input.read(b, got, 4 - got)
                if (n < 0) break
                got += n
            }
            if (got < 4) break
            val v = (b[0].toInt() and 0xFF) or ((b[1].toInt() and 0xFF) shl 8) or
                ((b[2].toInt() and 0xFF) shl 16) or ((b[3].toInt() and 0xFF) shl 24)
            if (v > max) max = v
            count++
        }
        val m = max + 1
        return if (count == 0 || m < PrototypeFormat.MASK_MIN || m >= PrototypeFormat.VOCAB_SIZE) 0 else m
    }

    /** Mask count for [tf], or 0 when it cannot be read or the range is not a valid mask. */
    fun streamVocabMask(ctx: Context, tf: TokenSrc): Int = try {
        val ins = if (tf.file != null) FileInputStream(tf.file) else ctx.contentResolver.openInputStream(tf.uri!!)
        ins?.use { streamMask(it) } ?: 0
    } catch (t: Throwable) { 0 }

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
                // Experiment 13 (v1.24.0): mask the loss at run time to the stream's observed id
                // range + 1, like the Dashboard prototype's vocabulary mask.
                var cfgJson = arm.configJson
                var maskHi = 0
                if (arm.maskToStream) {
                    maskHi = streamVocabMask(ctx, tf)
                    cfgJson = JSONObject(arm.configJson).put("vocabMaskHi", maskHi).toString()
                }
                Native.setConfig(p, cfgJson)
                val pfd = if (tf.file != null) ParcelFileDescriptor.open(tf.file, ParcelFileDescriptor.MODE_READ_ONLY)
                          else ctx.contentResolver.openFileDescriptor(tf.uri!!, "r") ?: throw RuntimeException("cannot open tokenized file")
                val ct = arm.chunkTokens ?: chunkTokens
                st = JSONObject(Native.trainSession(p, pfd.detachFd(), chunks, ct, 0, "", ""))
                st.put("config", cfgJson)
                st.put("chunkTokens", ct)
                st.put("tokenFile", tf.name)
                if (arm.maskToStream) {
                    st.put("vocabMaskHi", maskHi)
                    // An unreadable stream or an id range outside 2..255,999 leaves the arm on the
                    // full head; the row says so instead of promising an ln(mask) scale.
                    if (maskHi == 0) st.put("maskError", "stream unreadable or id range not maskable")
                }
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
