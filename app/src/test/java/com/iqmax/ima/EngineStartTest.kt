package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host JVM tests for the start-up status rule of the engine session (v1.49.45, `EngineStart`):
 * while the worker thread builds the first session the screens read the cached status with
 * state `starting`, never a status built on the UI thread. Pure Kotlin; no Android calls.
 */
class EngineStartTest {
    @Test
    fun pendingStatusKeepsCachedFieldsAndSetsStarting() {
        val cached = """{"state":"idle","chunksDone":7,"tokensTotal":1234,"loss":1.5}"""
        val st = EngineStart.pendingStatus(cached)
        assertEquals("starting", st.getString("state"))
        assertEquals(7L, st.getLong("chunksDone"))
        assertEquals(1234L, st.getLong("tokensTotal"))
        assertEquals(1.5, st.getDouble("loss"), 0.0)
    }

    @Test
    fun pendingStatusNeedsAJsonObject() {
        assertEquals("starting", EngineStart.pendingStatus("{}").getString("state"))
        assertEquals("starting", EngineStart.pendingStatus("").getString("state"))
        assertEquals("starting", EngineStart.pendingStatus("not json").getString("state"))
        assertEquals(1, EngineStart.pendingStatus("not json").length())
        assertEquals("starting", EngineStart.STARTING)
    }
}
