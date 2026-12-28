package com.iqmax.ima

/**
 * Rules of the "Delete stream…" action in the Training tab's Token stream card (v1.49.22).
 *
 * Token streams accumulate in the app's internal `tokenized/` folder: the device held ten, among
 * them two 44.0 MB streams (11,539,448 ids) made from the 25.5 MB raw file `big_cancel.txt`.
 * Before v1.49.22 the app had no way to remove them. The screen owns the widgets, the
 * confirmation dialog and the file delete; the decisions that can be wrong live here so the host
 * tests (`TokenStreamsTest`) can check them without a device.
 *
 * Only internal streams (regular files under `Engine.tokenizedDir()`) are removed here: a microSD
 * or SAF document is the owner's file and stays in the file manager (the screen says so).
 */
object TokenStreams {
    /**
     * Why the Delete-stream button is disabled for the current state; null when a tap is allowed.
     * [tokenizing] is `TokenizeJob.isRunning(state)`, [training] is `Engine.training`, [hasStream]
     * is true when the spinner holds a stream. A job or a training run can read the selected
     * stream, so both block the delete; the tokenization job is named first because its button is
     * in the same card.
     */
    fun disabledReason(tokenizing: Boolean, training: Boolean, hasStream: Boolean): String? = when {
        tokenizing -> "Tokenization is running: wait for it to end"
        training -> "Training is running: stop it before deleting a stream"
        !hasStream -> "No token stream selected"
        else -> null
    }

    /**
     * Why the selected stream cannot be deleted on this screen; null when it is an internal stream
     * file ([internal] true). A microSD/SAF stream has no internal [File] and is left alone.
     */
    fun notDeletableReason(internal: Boolean): String? =
        if (internal) null else "Only internal streams can be deleted here: remove microSD and SAF streams in your file manager"

    /**
     * Key of the stream to select after the stream at [removedPos] is deleted from [keys] (spinner
     * order, newest first): the next older stream, or the newer one when the oldest stream was
     * deleted. null when no stream remains or [removedPos] is not a position in [keys].
     */
    fun nextKeyAfterDelete(keys: List<String>, removedPos: Int): String? {
        if (removedPos !in keys.indices) return null
        return keys.getOrNull(removedPos + 1) ?: keys.getOrNull(removedPos - 1)
    }

    /**
     * Text of the confirmation dialog for the internal stream [name] of [sizeText] (for example
     * "44.0 MB"). It names the stream, the size and the two consequences: the file is gone
     * permanently, and a continued automatic run from a checkpoint that recorded this stream is
     * refused with a clear error (the stream identity check in `Auto`).
     */
    fun deleteMessage(name: String, sizeText: String): String =
        "Delete $name ($sizeText)?\n\nThis removes the internal token stream file permanently.\n" +
            "A continued run from a checkpoint that recorded this stream is refused with a clear error."

    /** Toast text after the internal stream [name] was deleted. */
    fun deletedNote(name: String): String = "Deleted token stream $name"
}
