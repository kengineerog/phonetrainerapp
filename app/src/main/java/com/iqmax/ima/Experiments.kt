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
 * One arm of an experiment. [maskToStream] (experiment 13, since v1.24.0) sets
 * `ModelConfig.vocabMaskHi` at run time to the stream's observed id range + 1, so the loss is on
 * the masked ln(mask) scale like the Dashboard prototype.
 */
data class Arm(val label: String, val configJson: String, val useB: Boolean = false, val chunkTokens: Int? = null, val maskToStream: Boolean = false)
data class ExperimentDef(val id: Int, val title: String, val question: String, val arms: List<Arm>, val note: String = "")

/** The 13 controlled experiments with reproducible configurations. */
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
        )),
        ExperimentDef(13, "Learning rate ×1.0 vs ×0.5 vs ×0.25", "Does a lower binary learning-rate scale lower the loss on real text?", PrototypeFormat.RATE_EXPERIMENT.map { s ->
            Arm(PrototypeFormat.rateArmLabel(s), cfg("flipScale" to s), maskToStream = true)
        }, note = "flipScale multiplies each tensor's base flip probability (0.0625..16; 1.0 = original bases). Each arm starts from the same fresh deterministic model on token file A. The loss is masked at run time to the stream's observed id range + 1 (vocabMaskHi), so the numbers are on the ln(mask) scale, like the Dashboard prototype. The Dashboard prototype's own 512-token fresh Quick run at ×0.5 (mask 11,262, 32×16) gave total EMA 14.842 against 15.495 at ×1.0, but no next-token gain; that run used a different config and mask. If the stream's id range cannot be read, the arm is marked NOT masked and scores all 256,000 ids.")
    )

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
                    if (maskHi == 0) st.put("maskError", "stream unreadable or id range not maskable; loss scored over all 256,000 ids")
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
