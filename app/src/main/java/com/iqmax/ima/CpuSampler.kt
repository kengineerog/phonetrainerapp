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
     * CPU percent of one core used between two samples; -1 when the samples are not usable
     * (no previous wall time, wall clock did not move, or the CPU time went backwards).
     */
    fun percent(prevCpuMs: Long, prevWallMs: Long, cpuMs: Long, wallMs: Long): Int {
        val dw = wallMs - prevWallMs
        val dc = cpuMs - prevCpuMs
        if (prevWallMs <= 0L || dw <= 0L || dc < 0L) return -1
        return (dc * 100.0 / dw).roundToInt().coerceIn(0, 100)
    }
}
