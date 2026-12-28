package com.iqmax.ima

/**
 * State of the single raw-file tokenization job started from the Training tab (v1.49.15; own file
 * and typed [Phase] since v1.49.17). It lives outside the screen so a tab switch or an activity
 * recreation still shows the job status and the Cancel button. One job at a time; the worker in
 * TrainingScreen updates [bytes] and [tokens] and ends the job with a [Phase]. Since v1.49.16
 * [statusLine] is the text of the Token stream card's job line (progress, result or error),
 * written only by the screen's refresh().
 */
object TokenizeJob {
    /** Lifecycle of the job; [RUNNING] is the only phase with an active job. */
    enum class Phase { IDLE, RUNNING, DONE, CANCELLED, FAILED }

    @Volatile var phase = Phase.IDLE; private set
    @Volatile var label = ""; private set
    @Volatile var bytes = 0L; private set
    @Volatile var tokens = 0L; private set
    @Volatile var cancelRequested = false; private set
    /** Detail of the finished job: text tokens, output file and speed for [Phase.DONE]; the error for [Phase.FAILED]. */
    @Volatile var note = ""; private set

    /** True while a tokenization job runs: the Cancel button and the progress line show. */
    val active: Boolean get() = phase == Phase.RUNNING

    /** Claims the job for [label] (the raw file name); false when another tokenization job is active. */
    @Synchronized
    fun begin(label: String): Boolean {
        require(label.isNotEmpty()) { "the job needs the raw file name" }
        if (active) return false
        // Clear the last job's text before RUNNING becomes visible, so a reader never pairs the
        // new phase with the old label, byte count or note (v1.49.17).
        this.label = label; bytes = 0L; tokens = 0L; cancelRequested = false; note = ""
        phase = Phase.RUNNING
        return true
    }

    fun progress(bytes: Long, tokens: Long) { this.bytes = bytes; this.tokens = tokens }

    fun requestCancel() { if (active) cancelRequested = true }

    /**
     * Releases the job with its outcome ([Phase.DONE], [Phase.CANCELLED], [Phase.FAILED]) and
     * the detail [note] shown after the outcome; [Phase.IDLE] clears the line and the job text
     * (label, bytes, tokens, note). [bytes] and [tokens] keep the last progress values for an
     * outcome. [Phase.RUNNING] is refused: a job starts with [begin].
     */
    @Synchronized
    fun end(phase: Phase = Phase.IDLE, note: String = "") {
        require(phase != Phase.RUNNING) { "end() takes an outcome, not RUNNING" }
        this.phase = phase; this.note = note; cancelRequested = false
        if (phase == Phase.IDLE) { label = ""; bytes = 0L; tokens = 0L }
    }

    /** Progress line of the running job: `Tokenizing input.txt: 1.0 MB → 240000 text tokens` (+ ` · cancelling…`). */
    private fun runningLine(): String =
        "Tokenizing $label: ${fmtBytes(bytes)} → $tokens text tokens" + (if (cancelRequested) " · cancelling…" else "")

    /**
     * Text of the Token stream card's job status line: the progress line while a job runs, else the
     * outcome of the last job, or "" when no job ran since the screen was built:
     * `Tokenized input.txt: 480812 text tokens → input.txt_86849.tokens · parallel, 4 threads, 4364 ms`,
     * `Tokenization cancelled: big_cancel.txt (4.0 MB read, 900000 text tokens)`,
     * `Tokenization failed: big_cancel.txt: open failed: EACCES` (or `Tokenization failed: big_cancel.txt`
     * when there is no error text). The counts are text tokens: the stream adds the markers (an
     * <eos> every 512 text tokens, <bos>, <|code|> / <|/code|>), so the spinner above shows a
     * slightly larger id count (v1.49.17).
     */
    fun statusLine(): String = when (phase) {
        Phase.RUNNING -> runningLine()
        Phase.DONE -> "Tokenized $label: $note"
        Phase.CANCELLED -> "Tokenization cancelled: $label" + (if (bytes > 0L || tokens > 0L) " (${fmtBytes(bytes)} read, $tokens text tokens)" else "")
        Phase.FAILED -> "Tokenization failed: $label" + (if (note.isEmpty()) "" else ": $note")
        Phase.IDLE -> ""
    }
}
