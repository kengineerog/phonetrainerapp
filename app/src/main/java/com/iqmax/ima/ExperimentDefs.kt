package com.iqmax.ima

import org.json.JSONObject

/**
 * One arm of an experiment. [maskToStream] (experiment 13, since v1.24.0) sets
 * `ModelConfig.vocabMaskHi` at run time to the stream's observed id range + 1, so the loss is on
 * the masked ln(mask) scale like the Dashboard prototype.
 */
data class Arm(val label: String, val configJson: String, val useB: Boolean = false, val chunkTokens: Int? = null, val maskToStream: Boolean = false)

/** One controlled experiment: id, title, question, arms and an optional note. */
data class ExperimentDef(val id: Int, val title: String, val question: String, val arms: List<Arm>, val note: String = "")

/**
 * Catalog of the 13 controlled experiments and the Experiments-tab inputs (v1.29.0): the
 * experiment definitions, the default arm config, the chunk/token choices and the description
 * text. No files and no Android classes (only `org.json`), so host JVM tests can read it; the
 * runner and the file I/O stay in [Experiments] (`run`, `streamMask`, `streamVocabMask`,
 * `loadResults`).
 */
object ExperimentDefs {
    const val MAX_CHUNKS = 256
    const val DEFAULT_EXP_ID = 1
    const val DEFAULT_CHUNKS = 4
    /** Chunk-token choices of the Experiments tab, in spinner order. */
    val CHUNK_TOKENS = listOf(8, 16, 24, 32)
    const val DEFAULT_CHUNK_TOKENS = 16

    private fun cfg(vararg over: Pair<String, Any>): String {
        val o = JSONObject()
        o.put("optimizer", "diode").put("engramEnabled", true).put("engramNgramEnabled", true)
            .put("engramAssocEnabled", true).put("recurrentEnabled", true).put("adaptiveDepth", true)
            .put("fixedCycles", 2).put("maxCycles", 4).put("mtpEnabled", true).put("aclEnabled", true)
            .put("binaryKvCache", true)
        for ((k, v) in over) o.put(k, v)
        return o.toString()
    }

    /** The 13 controlled experiments with reproducible configurations. */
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

    /** Experiment with [id], or null when there is none. */
    fun def(id: Int): ExperimentDef? = DEFS.firstOrNull { it.id == id }

    /** Spinner label of an experiment: "12. IMA-Diode vs IMA-PBF vs IMA-SGDAT". */
    fun label(d: ExperimentDef): String = "${d.id}. ${d.title}"

    /** True when an arm of [d] reads token file B (experiments 8 and 9 need two files). */
    fun needsTwoFiles(d: ExperimentDef): Boolean = d.arms.any { it.useB }

    /** Description text under the experiment spinner: question, arms with their config JSON, note. */
    fun describe(d: ExperimentDef): String {
        val sb = StringBuilder()
        sb.append("Q: ${d.question}\n")
        if (d.arms.isNotEmpty()) {
            sb.append("Arms:\n")
            for (a in d.arms) sb.append("• ${a.label}: ${a.configJson}\n")
        }
        if (d.note.isNotEmpty()) sb.append("Note: ${d.note}")
        return sb.toString()
    }

    /** Spinner index of a chunk-token choice; an unknown value falls back to the default (16). */
    fun chunkTokensIndex(v: Int): Int {
        val i = CHUNK_TOKENS.indexOf(v)
        return if (i >= 0) i else CHUNK_TOKENS.indexOf(DEFAULT_CHUNK_TOKENS)
    }
}
