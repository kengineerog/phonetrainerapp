package com.iqmax.ima

import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Error text for the Datasets network calls (v1.31.2). Pure Kotlin, host-tested in `NetErrorTest`.
 */
object NetError {
    /** Shown when a request did not reach the server: no connection, DNS failure or timeout. */
    const val TEXT = "network unavailable (no connection or timeout)"

    /**
     * [TEXT] for a network failure (`UnknownHostException`, `SocketException`, `SocketTimeoutException`;
     * the last two cover connection refused, no route and socket timeouts). Any other exception keeps
     * its own message, so a local file error is not reported as a network error.
     */
    fun text(e: Throwable): String = when (e) {
        is UnknownHostException, is SocketException, is SocketTimeoutException -> TEXT
        else -> e.message ?: e.toString()
    }
}
