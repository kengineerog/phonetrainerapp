package com.iqmax.ima

import android.os.Handler
import android.os.Looper

/**
 * Process-wide state of the Datasets-tab download batch (v1.33.0). One batch runs at a time:
 * `Download selected` refuses a second start while [running] is true, because a second worker
 * would write the same `.part` files at the same time. The status line lives here, not in a
 * view, so after a tab switch the rebuilt Datasets screen shows the current progress or the
 * last result again instead of `Idle.`. A new app process starts with [status] empty.
 */
object DatasetsDownloads {
    private val main = Handler(Looper.getMainLooper())

    /** True from [begin] until the batch's [finish] was handled on the main thread. */
    @Volatile var running = false
        private set

    /** Last status text of the current or last batch; empty when no batch ran in this process. */
    @Volatile var status = ""
        private set

    /** The Datasets screen that shows the status (set in `build()`, cleared in `onDestroy`). */
    @Volatile var ui: Ui? = null

    interface Ui {
        /** Main thread: show [text] in the transfer status line. */
        fun downloadStatus(text: String)
        /** Main thread: the batch ended; refresh the manifest text. */
        fun downloadDone()
    }

    /**
     * Main thread: a batch starts (call before the worker thread starts). Returns false when a
     * batch is already running, so the caller refuses the start (v1.33.1: the check lives here).
     */
    fun begin(text: String): Boolean {
        if (running) return false
        running = true
        status = text
        ui?.downloadStatus(text)
        return true
    }

    /** Thread-safe: a status line change during the batch. */
    fun post(text: String) {
        main.post {
            status = text
            ui?.downloadStatus(text)
        }
    }

    /** Thread-safe: the batch ended; [text] is the final status line. */
    fun finish(text: String) {
        main.post {
            running = false
            status = text
            val u = ui
            u?.downloadStatus(text)
            u?.downloadDone()
        }
    }
}
