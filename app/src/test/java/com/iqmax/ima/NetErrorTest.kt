package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class NetErrorTest {
    @Test fun networkFailuresGiveTheNetworkMessage() {
        // v1.31.2: offline Datasets requests report one readable message, not the raw exception text.
        assertEquals("network unavailable (no connection or timeout)", NetError.TEXT)
        assertEquals(NetError.TEXT, NetError.text(UnknownHostException("Unable to resolve host huggingface.co")))
        assertEquals(NetError.TEXT, NetError.text(ConnectException("Connection refused")))
        assertEquals(NetError.TEXT, NetError.text(NoRouteToHostException("No route to host")))
        assertEquals(NetError.TEXT, NetError.text(SocketTimeoutException("timeout")))
    }

    @Test fun otherExceptionsKeepTheirOwnMessage() {
        assertEquals("disk full", NetError.text(IOException("disk full")))
        assertEquals("boom", NetError.text(RuntimeException("boom")))
        assertEquals("java.lang.IllegalStateException", NetError.text(IllegalStateException()))
    }
}
