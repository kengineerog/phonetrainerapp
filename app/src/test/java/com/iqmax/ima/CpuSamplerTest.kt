package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Test

class CpuSamplerTest {
    @Test fun appCpuPercentBetweenRefreshes() {
        assertEquals(3, CpuSampler.percent(1000, 5000, 1045, 6500))
        assertEquals(0, CpuSampler.percent(1000, 5000, 1000, 6500))
        assertEquals(100, CpuSampler.percent(1000, 5000, 2500, 6500))
        assertEquals(100, CpuSampler.percent(1000, 5000, 9000, 6500))
        assertEquals(67, CpuSampler.percent(0, 1000, 1000, 2500))
        // The longest window that still counts as "since the last refresh".
        assertEquals(4000L, CpuSampler.MAX_WINDOW_MS)
        assertEquals(3, CpuSampler.percent(1000, 5000, 1120, 9000))
        assertEquals(-1, CpuSampler.percent(1000, 5000, 1500, 9001))
        assertEquals(-1, CpuSampler.percent(1000, 5000, 60000, 5000 + 600000))
    }

    @Test fun unusableSamples() {
        assertEquals(-1, CpuSampler.percent(0, -1, 10, 1500))
        assertEquals(-1, CpuSampler.percent(0, 0, 10, 1500))
        assertEquals(-1, CpuSampler.percent(10, 1500, 20, 1500))
        assertEquals(-1, CpuSampler.percent(100, 5000, 90, 6500))
    }
}
