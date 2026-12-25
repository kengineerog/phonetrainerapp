package com.iqmax.ima

import android.content.Context

/**
 * Dashboard Automatic prototype choices saved in the app settings (`ima_settings`), so a tab
 * switch, an activity recreation or a new app process keeps the selected budget, start mode and
 * Continue checkpoint. Missing keys give the old defaults: Quick, fresh weights, latest valid.
 */
object PrototypePrefs {
    private const val KEY_BUDGET = "proto_budget"
    private const val KEY_START_MODE = "proto_start_mode"
    private const val KEY_CHECKPOINT = "proto_continue_ckpt"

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
}
