package com.iqmax.ima

import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

/**
 * Error text for the Datasets network calls (v1.31.2). Since v1.49.6 the message selection runs
 * in the Rust core (`appcore/src/netupdate.rs`, `CoreNative.netError`); this object classifies
 * the Java exception type and passes a kind number (1 unknown host, 2 socket error, 3 timeout,
 * 0 other). Host-tested in `NetErrorTest`.
 */
object NetError {
    /** Shown when a request did not reach the server: no connection, DNS failure or timeout. */
    const val TEXT = "network unavailable (no connection or timeout)"

    /**
     * [TEXT] for a network failure (`UnknownHostException`, `SocketException`, `SocketTimeoutException`;
     * the last two cover connection refused, no route and socket timeouts). Any other exception keeps
     * its own message, so a local file error is not reported as a network error.
     */
    fun text(e: Throwable): String {
        val kind = when (e) {
            is UnknownHostException -> 1
            is SocketTimeoutException -> 3
            is SocketException -> 2
            else -> 0
        }
        return CoreNative.netError(kind, e.message ?: e.toString())
    }
}
