package com.iqmax.ima

import kotlin.math.roundToInt

/**
 * CPU use of the IMA Trainer process (v1.34.0) for the System checks "CPU load" bar. Android 8
 * (Oreo) blocks /proc/stat for apps with SELinux (and hides the denial), so no normal app can
 * read whole-device CPU load; the native telemetry sampler reports "sampling" for that reason.
 * This sampler uses android.os.Process.getElapsedCpuTime() (CPU milliseconds of this process)
 * and the wall-clock time between two app refreshes (about 1.5 s):
 * percent = 100 × CPU ms / wall ms (100 % = one core fully busy).
 * The arithmetic is pure and host-tested in CpuSamplerTest.
 */
object CpuSampler {
    /**
     * Longest sample window that still counts as "since the last refresh" (v1.34.1): the screen
     * tick is about 1.5 s, so a longer gap (tab or app was away) gives -1 and the row shows
     * SAMPLING until the next refresh instead of dividing by the whole away time.
     */
    const val MAX_WINDOW_MS = 4000L

    /**
     * CPU percent of one core used between two samples; -1 when the samples are not usable
     * (no previous wall time, wall clock did not move, the CPU time went backwards, or the
     * window is longer than [MAX_WINDOW_MS]).
     */
    fun percent(prevCpuMs: Long, prevWallMs: Long, cpuMs: Long, wallMs: Long): Int {
        val dw = wallMs - prevWallMs
        val dc = cpuMs - prevCpuMs
        if (prevWallMs <= 0L || dw <= 0L || dc < 0L || dw > MAX_WINDOW_MS) return -1
        return (dc * 100.0 / dw).roundToInt().coerceIn(0, 100)
    }
}
