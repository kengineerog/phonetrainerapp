package com.iqmax.ima

import android.content.Context

/**
 * Remembered Training-tab inputs outside the Configuration form (v1.30.0), saved in the app
 * settings (`ima_settings`, key `train_extras_json`): the chosen token stream key, the
 * generation prompt, the scope and domain spinner positions and the generation length. The
 * Configuration form keeps its own key ([TrainingForm.KEY]); the learning-rate spinner is not
 * saved (it shows the live session rate). `TrainingScreen` restores these inputs in `build()` and
 * saves them on every change and before a generation. A stored token-stream key that is still
 * listed wins; a key that is no longer listed falls back to the previous position clamped
 * (`restoreIndex`, the first file after a rebuild).
 *
 * Two fallback rules (same as [ExperimentForm]): a stored value that is missing or invalid falls
 * back to the default (no token key, prompt "The quick brown fox", scope 0 = Auto, domain 0 =
 * General, 8 tokens; a stored length over 64 clamps to 64, a stored length below 1 falls back to
 * 8); the live form and a generation clamp the length to 1..64 (a typed 0 is used as 1 and
 * written back to the field on `Generate`). A stored empty prompt stays empty (the prompt may be
 * cleared on purpose).
 *
 * Since v1.40.0 (migration step 3d) the clamp and the JSON text live in the Rust core
 * (`appcore/src/forms.rs`); [clamped] is the stored-form round trip.
 */
object TrainingExtras {
    const val KEY = "train_extras_json"
    const val MAX_KEY_LEN = 1024
    const val MAX_PROMPT_LEN = 2048
    /** Scope spinner labels in spinner order (v1.30.1: the one owner of the scope choices). */
    val SCOPE_LABELS = listOf("Auto", "Word", "Phrase", "Sentence", "Paragraph", "Structural block")
    /** Domain spinner labels in spinner order (v1.30.1: the one owner of the domain choices). */
    val DOMAIN_LABELS = listOf("General", "Code")
    val SCOPE_COUNT = SCOPE_LABELS.size
    val DOMAIN_COUNT = DOMAIN_LABELS.size
    const val DEFAULT_SCOPE = 0
    const val DEFAULT_DOMAIN = 0
    const val DEFAULT_GEN_MAX = 8
    const val GEN_MAX_LIMIT = 64
    const val DEFAULT_PROMPT = "The quick brown fox"

    data class Form(
        val tokenKey: String = "",
        val prompt: String = DEFAULT_PROMPT,
        val scope: Int = DEFAULT_SCOPE,
        val domain: Int = DEFAULT_DOMAIN,
        val maxTokens: Int = DEFAULT_GEN_MAX
    )

    /** Live-form clamp: lengths stay 1..64; an unknown scope or domain falls back to its default. */
    fun clamped(f: Form): Form = fromJson(toJson(f))

    fun toJson(f: Form): String =
        CoreNative.trainingExtrasJson(arrayOf(f.tokenKey, f.prompt, f.scope.toString(), f.domain.toString(), f.maxTokens.toString()))

    /** Parse [toJson] output; a missing or invalid field keeps its default (see the class note). */
    fun fromJson(json: String?): Form {
        val a = CoreNative.trainingExtrasFromJson(json ?: "")
        if (a.size < 5) return Form()
        val d = Form()
        return Form(
            tokenKey = a[0],
            prompt = a[1],
            scope = a[2].toIntOrNull() ?: d.scope,
            domain = a[3].toIntOrNull() ?: d.domain,
            maxTokens = a[4].toIntOrNull() ?: d.maxTokens
        )
    }

    fun load(ctx: Context): Form = fromJson(PrefsJson.load(ctx, KEY))
    fun save(ctx: Context, f: Form) { PrefsJson.save(ctx, KEY, toJson(f)) }
}
