package com.iqmax.ima

import android.content.Context

/**
 * Dashboard Automatic prototype and manual-check choices saved in the app settings
 * (`ima_settings`), so a tab switch, an activity recreation or a new app process keeps the
 * selected budget, the Custom budget chunk count, start mode, Continue checkpoint, manual-check
 * length and manual-check boundary switch. Missing keys give the old defaults: Quick, 1,024
 * custom chunks, fresh weights, latest valid, 24 tokens, stop at the ACL boundary.
 */
object PrototypePrefs {
    private const val KEY_BUDGET = "proto_budget"
    private const val KEY_BUDGET_KEY = "proto_budget_key"
    private const val KEY_CUSTOM_CHUNKS = "proto_custom_chunks"
    private const val KEY_START_MODE = "proto_start_mode"
    private const val KEY_CHECKPOINT = "proto_continue_ckpt"
    private const val KEY_MANUAL_LEN = "proto_manual_len"
    private const val KEY_MANUAL_BOUNDARY = "proto_manual_boundary"

    /** Manual-check length choices in tokens (spinner order; index 0 is also the sample length). */
    val MANUAL_LENGTHS = intArrayOf(AutoPrototype.SAMPLE_TOKENS, 64, AutoPrototype.MAX_CHECK_TOKENS)

    /**
     * Budget spinner index (0 = Quick, 1 = Standard, 2 = Long, 3 = Custom, which follows Long).
     * Since v1.49.0 the choice is saved as the stable key `proto_budget_key` ("quick",
     * "standard", "long", "custom"); the old index key `proto_budget` is still written for older
     * versions and is read when no key exists (an install from v1.47.0–v1.48.0) or the key is
     * unknown (a key written by a newer version, after a downgrade; v1.49.1). 0 when unset or out
     * of range.
     */
    fun budget(ctx: Context): Int {
        val all = Storage.prefs(ctx).all
        val idx = PrototypeFormat.budgetPrefIndex(all[KEY_BUDGET_KEY] as? String)
        if (idx >= 0) return idx
        return (all[KEY_BUDGET] as? Int ?: 0).coerceIn(0, PrototypeFormat.AUTO_BUDGETS.size)
    }
    fun setBudget(ctx: Context, index: Int) {
        val i = index.coerceIn(0, PrototypeFormat.AUTO_BUDGETS.size)
        Storage.prefs(ctx).edit().putInt(KEY_BUDGET, i).putString(KEY_BUDGET_KEY, PrototypeFormat.budgetPrefKey(i)).apply()
    }

    /** Last valid Custom budget chunk count (1..4,096), saved while typing; 1,024 when unset. */
    fun customChunks(ctx: Context): Int = PrototypeFormat.clampCustomChunks(
        Storage.prefs(ctx).getInt(KEY_CUSTOM_CHUNKS, PrototypeFormat.CUSTOM_CHUNKS_DEFAULT))
    fun setCustomChunks(ctx: Context, chunks: Int) {
        Storage.prefs(ctx).edit().putInt(KEY_CUSTOM_CHUNKS, PrototypeFormat.clampCustomChunks(chunks)).apply()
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
