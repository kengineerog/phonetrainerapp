package com.iqmax.ima

/**
 * State of the single raw-file tokenization job started from the Training tab (v1.49.15; own file
 * and typed [Phase] since v1.49.17; one immutable [State] snapshot since v1.49.18). It lives
 * outside the screen so a tab switch or an activity recreation still shows the job status and the
 * Cancel button. One job at a time; the worker in TrainingScreen updates [State.bytes] and
 * [State.tokens] and ends the job with a [Phase]. Since v1.49.16 [statusLine] is the text of the
 * Token stream card's job line (progress, result or error), written only by the screen's refresh().
 *
 * Threading: [state] is the only mutable field and it is @Volatile. Every change replaces the
 * whole snapshot under the object lock (the mutators are @Synchronized), so a reader that takes
 * `val s = TokenizeJob.state` once always formats one consistent job (never an old label with a
 * new byte count). [progress] and [requestCancel] do nothing unless the job is RUNNING. Since
 * v1.49.20 [begin] also takes the source size ([State.total]) so the running line shows how far
 * the job got, and the screen disables its `Tokenize raw file…` button while a job runs. Since
 * v1.49.21 [isRunning] is the one rule for the running phase: [active] and the screen (the
 * Cancel button and the Tokenize button) use it.
 */
object TokenizeJob {
    /** Lifecycle of the job; [RUNNING] is the only phase with an active job. */
    enum class Phase { IDLE, RUNNING, DONE, CANCELLED, FAILED }

    /**
     * One immutable snapshot of the job. [total] is the size of the source file in bytes when
     * known (0 = unknown; set by [begin] and shown only in the running line). [note] is the detail
     * of the finished job: text tokens, output file and speed for [Phase.DONE]; the error for
     * [Phase.FAILED]; unused for [Phase.CANCELLED]. The [Phase.IDLE] snapshot is the empty default.
     */
    data class State(
        val phase: Phase = Phase.IDLE,
        val label: String = "",
        val bytes: Long = 0L,
        val tokens: Long = 0L,
        val total: Long = 0L,
        val cancelRequested: Boolean = false,
        val note: String = ""
    )

    /** The current snapshot; [begin], [progress], [requestCancel] and [end] replace it as a whole. */
    @Volatile var state = State()
        private set

    /**
     * The one-job rule (v1.49.21): true when the snapshot [s] is the RUNNING phase. The screen
     * passes its `job` snapshot here for the Cancel button and the `Tokenize raw file…` button;
     * [active] is the same rule on the current [state].
     */
    fun isRunning(s: State = state): Boolean = s.phase == Phase.RUNNING

    /** True while a tokenization job runs: the Cancel button and the progress line show. */
    val active: Boolean get() = isRunning()

    /** True after the user tapped Cancel for the running job (the worker stops at its next check). */
    val cancelRequested: Boolean get() = state.cancelRequested

    /**
     * Claims the job for [label] (the raw file name) and the source size [total] in bytes (0 =
     * unknown; a negative value counts as unknown, v1.49.20); false when another tokenization job
     * is active. The new RUNNING snapshot carries no old label, byte count, note or cancel flag.
     * [label] must not be empty; the screen falls back to "raw" when a picked document has no
     * name (`ifEmpty { "raw" }`), so the picker path cannot hit this require.
     */
    @Synchronized
    fun begin(label: String, total: Long = 0L): Boolean {
        require(label.isNotEmpty()) { "the job needs the raw file name" }
        if (active) return false
        state = State(phase = Phase.RUNNING, label = label, total = total.coerceAtLeast(0L))
        return true
    }

    /** Stores the worker's progress; ignored when no job runs (e.g. a late report after [end]). */
    @Synchronized
    fun progress(bytes: Long, tokens: Long) {
        val s = state
        if (!isRunning(s)) return
        state = s.copy(bytes = bytes, tokens = tokens)
    }

    /** Asks the running job to stop at its next check; ignored when no job runs. */
    @Synchronized
    fun requestCancel() {
        val s = state
        if (isRunning(s) && !s.cancelRequested) state = s.copy(cancelRequested = true)
    }

    /**
     * Releases the job with its outcome ([Phase.DONE], [Phase.CANCELLED], [Phase.FAILED]) and
     * the detail [note] shown after the outcome; [Phase.IDLE] clears the line and the job text
     * (back to the empty default snapshot). [State.bytes] and [State.tokens] keep the last
     * progress values for an outcome. [Phase.RUNNING] is refused: a job starts with [begin].
     */
    @Synchronized
    fun end(phase: Phase = Phase.IDLE, note: String = "") {
        require(phase != Phase.RUNNING) { "end() takes an outcome, not RUNNING" }
        state = if (phase == Phase.IDLE) State() else state.copy(phase = phase, note = note, cancelRequested = false)
    }

    /**
     * Result text of a finished job, used for the [Phase.DONE] note and the `Tokenized: …` toast:
     * `480812 text tokens → input.txt_86849.tokens` plus [via] (` · parallel, 4 threads, 4364 ms`
     * for the parallel native encoder, "" for the streaming encoder).
     */
    fun doneNote(tokens: Long, outName: String, via: String = ""): String = "$tokens text tokens → $outName$via"

    /**
     * Progress line of the running job: `Tokenizing input.txt: 1.0 MB / 1.1 MB → 240000 text tokens`
     * when the source size is known (v1.49.20), else `Tokenizing input.txt: 1.0 MB → 240000 text
     * tokens`; plus ` · cancelling…` after a Cancel tap.
     */
    private fun runningLine(s: State): String {
        val read = if (s.total > 0L) "${fmtBytes(s.bytes)} / ${fmtBytes(s.total)}" else fmtBytes(s.bytes)
        return "Tokenizing ${s.label}: $read → ${s.tokens} text tokens" + (if (s.cancelRequested) " · cancelling…" else "")
    }

    /**
     * Text of the Token stream card's job status line, built from [s] (default: the current
     * [state] snapshot): the progress line while a job runs, else the outcome of the last job, or
     * "" when no job ran since the screen was built:
     * `Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens`,
     * `Tokenized input.txt: 480812 text tokens → input.txt_86849.tokens · parallel, 4 threads, 4364 ms`,
     * `Tokenization cancelled: big_cancel.txt (4.0 MB read, 900000 text tokens)`,
     * `Tokenization failed: big_cancel.txt: open failed: EACCES` (or `Tokenization failed: big_cancel.txt`
     * when there is no error text). The counts are text tokens: the stream adds the markers (an
     * <eos> every 512 text tokens, <bos>, <|code|> / <|/code|>), so the spinner above shows a
     * slightly larger id count (v1.49.17). Since v1.49.19 the screen passes the same snapshot to
     * the Cancel button and to this line, so both describe one job.
     */
    fun statusLine(s: State = state): String = when (s.phase) {
        Phase.RUNNING -> runningLine(s)
        Phase.DONE -> "Tokenized ${s.label}: ${s.note}"
        Phase.CANCELLED -> "Tokenization cancelled: ${s.label}" + (if (s.bytes > 0L || s.tokens > 0L) " (${fmtBytes(s.bytes)} read, ${s.tokens} text tokens)" else "")
        Phase.FAILED -> "Tokenization failed: ${s.label}" + (if (s.note.isEmpty()) "" else ": ${s.note}")
        Phase.IDLE -> ""
    }
}
