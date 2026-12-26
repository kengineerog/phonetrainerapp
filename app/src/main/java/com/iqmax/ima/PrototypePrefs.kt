package com.iqmax.ima

import android.content.Context

/**
 * Dashboard Automatic prototype and manual-check choices saved in the app settings
 * (`ima_settings`), so a tab switch, an activity recreation or a new app process keeps the
 * selected budget, start mode, Continue checkpoint, manual-check length and manual-check
 * boundary switch. Missing keys give the old defaults: Quick, fresh weights, latest valid,
 * 24 tokens, stop at the ACL boundary.
 */
object PrototypePrefs {
    private const val KEY_BUDGET = "proto_budget"
    private const val KEY_START_MODE = "proto_start_mode"
    private const val KEY_CHECKPOINT = "proto_continue_ckpt"
    private const val KEY_MANUAL_LEN = "proto_manual_len"
    private const val KEY_MANUAL_BOUNDARY = "proto_manual_boundary"

    /** Manual-check length choices in tokens (spinner order; index 0 is also the sample length). */
    val MANUAL_LENGTHS = intArrayOf(AutoPrototype.SAMPLE_TOKENS, 64, AutoPrototype.MAX_CHECK_TOKENS)

    /** Budget spinner index (0 = Quick, 1 = Standard, 2 = Long); 0 when unset. */
    fun budget(ctx: Context): Int = Storage.prefs(ctx).getInt(KEY_BUDGET, 0)
    fun setBudget(ctx: Context, index: Int) {
        Storage.prefs(ctx).edit().putInt(KEY_BUDGET, index).apply()
    }

    /** True when the start mode is "continue from a checkpoint"; false (fresh weights) when unset. */
    fun continueFromCheckpoint(ctx: Context): Boolean = Storage.prefs(ctx).getInt(KEY_START_MODE, 0) == 1
    fun setContinueFromCheckpoint(ctx: Context, cont: Boolean) {
        Storage.prefs(ctx).edit().putInt(KEY_START_MODE, if (cont) 1 else 0).apply()
    }

    /** Chosen Continue checkpoint name, or "" for "latest valid". */
    fun continueCheckpoint(ctx: Context): String = Storage.prefs(ctx).getString(KEY_CHECKPOINT, "") ?: ""
    fun setContinueCheckpoint(ctx: Context, name: String?) {
        Storage.prefs(ctx).edit().putString(KEY_CHECKPOINT, name ?: "").apply()
    }

    /** Manual-check length spinner index into [MANUAL_LENGTHS] (0 = 24, 1 = 64, 2 = 128 tokens); 0 when unset. */
    fun manualLenIndex(ctx: Context): Int =
        Storage.prefs(ctx).getInt(KEY_MANUAL_LEN, 0).coerceIn(0, MANUAL_LENGTHS.size - 1)
    fun setManualLenIndex(ctx: Context, index: Int) {
        Storage.prefs(ctx).edit().putInt(KEY_MANUAL_LEN, index.coerceIn(0, MANUAL_LENGTHS.size - 1)).apply()
    }

    /** True when the manual check stops at an ACL boundary; true when unset. */
    fun manualStopBoundary(ctx: Context): Boolean = Storage.prefs(ctx).getInt(KEY_MANUAL_BOUNDARY, 1) == 1
    fun setManualStopBoundary(ctx: Context, stop: Boolean) {
        Storage.prefs(ctx).edit().putInt(KEY_MANUAL_BOUNDARY, if (stop) 1 else 0).apply()
    }
}
