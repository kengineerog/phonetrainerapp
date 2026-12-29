package com.iqmax.ima

import org.json.JSONObject

/**
 * Pure start-up rule of the engine session (v1.49.45). Building the 256M-parameter model takes
 * seconds on a slow device, so since v1.49.45 it runs on a worker thread (`Engine.warmUp`) and
 * the UI thread reads the status through `Engine.refreshStatus`. While the session does not
 * exist yet the status is the cached status with state [STARTING]. No Android calls, so host JVM
 * tests pin the rule (`EngineStartTest`).
 */
internal object EngineStart {
    /** State of the status while the worker thread builds the first session (shown on the Dashboard). */
    const val STARTING = "starting"

    /**
     * Status reported while the session is not built yet: the last cached status text ([cached],
     * `{}` before the first one; not a JSON object gives `{}`) with its state set to [STARTING].
     * The other cached fields stay, so the screens keep their last values during the start.
     */
    fun pendingStatus(cached: String): JSONObject =
        (runCatching { JSONObject(cached) }.getOrNull() ?: JSONObject()).put("state", STARTING)
}
