package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/**
 * Host tests of the UI byte-size text [fmtBytes] at the unit boundaries (v1.49.18; the switch
 * points are named constants in Ui.kt and in the Rust core since v1.49.19). Before the fix a
 * value just below 1 MiB printed `1024.0 KB` and one just below 1 GiB printed `1024.0 MB`. Now
 * the unit follows the rounded value: the switch is where one decimal would round to 1024.0
 * (1023.95 × 1024 = 1_048_524.8 and 1023.95 × 1 MiB = 1_073_689_395.2, rounded up to whole
 * bytes), so 1 MiB − 51 B reads `1.0 MB` and 1 GiB − 52,428 B reads `1.00 GB`. The Rust core
 * `fmt_bytes` uses the same thresholds; `DownloadTextTest` checks the same values against it
 * (manifest and download status lines come from the core). Four tests since v1.49.19 (the
 * away-from-the-boundary values sit in the two switch tests): 0/1/1023 B and the last KB
 * value; the KB/MB switch with 200.0 KB and 1.1 MB; the MB/GB switch with 1.50 GB, 12.0 MB
 * and 2.50 GB; and scans around both boundaries.
 */
class FmtBytesTest {
    @Test
    fun bytesAndLastKbValue() {
        assertEquals("0 B", fmtBytes(0))
        assertEquals("1 B", fmtBytes(1))
        assertEquals("1023 B", fmtBytes(1023))
        assertEquals("1023.9 KB", fmtBytes(1_048_524)) // last KB value: 1023.94921875 KB
    }

    @Test
    fun kibDoesNotRoundTo1024() {
        assertEquals("1.0 KB", fmtBytes(1024))
        assertEquals("1.5 KB", fmtBytes(1536))
        assertEquals("200.0 KB", fmtBytes(204_800))
        assertEquals("1.0 MB", fmtBytes(1_048_525))     // first MB value: 0.999951 MiB
        assertEquals("1.0 MB", fmtBytes(1_048_575))     // 1 MiB − 1 B: was "1024.0 KB"
        assertEquals("1.0 MB", fmtBytes(1_048_576))
        assertEquals("1.1 MB", fmtBytes(1_200_000))
    }

    @Test
    fun mibDoesNotRoundTo1024() {
        assertEquals("1023.9 MB", fmtBytes(1_073_689_395)) // last MB value: 1023.9499998 MB
        assertEquals("1.00 GB", fmtBytes(1_073_689_396))   // first GB value: 0.999951 GiB
        assertEquals("1.00 GB", fmtBytes(1_073_741_823))   // 1 GiB − 1 B: was "1024.0 MB"
        assertEquals("1.00 GB", fmtBytes(1_073_741_824))
        assertEquals("1.50 GB", fmtBytes(1_610_612_736))
        assertEquals("12.0 MB", fmtBytes(12_600_000))
        assertEquals("2.50 GB", fmtBytes(2_684_354_560))
    }

    @Test
    fun noValueInTheSwitchedRangesStartsWith1024() {
        // 1 MiB ± 4 KiB in byte steps, then 1 GiB ± 4 MiB in 64 KiB steps.
        for (b in 1_044_480L..1_052_672L) assertFalse(b.toString(), fmtBytes(b).startsWith("1024."))
        var b = 1_069_547_520L
        while (b <= 1_077_936_128L) {
            assertFalse(b.toString(), fmtBytes(b).startsWith("1024."))
            b += 65_536L
        }
    }
}
