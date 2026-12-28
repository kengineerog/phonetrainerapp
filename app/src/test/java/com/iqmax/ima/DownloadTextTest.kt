package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host JVM tests of the Datasets-tab download status lines (v1.33.0). Since v1.42.0 (Rust
 * migration step 4b) the texts are built by the Rust core (`appcore/src/download.rs`) and these
 * assertions are the parity oracle through the host library (`CoreNative.download*`).
 */
class DownloadTextTest {
    @Test fun batchLines() {
        val target = "microSD (SDCARD)"
        assertEquals("Downloading 2 file(s) → microSD (SDCARD)…", DownloadText.begin(2, target))
        assertEquals("Download finished: 2/2 files verified → microSD (SDCARD).", DownloadText.finished(2, 2, target))
        assertEquals(
            "Downloading 1/2 → microSD (SDCARD): train.csv\n0 B / " + fmtBytes(1_200_000),
            DownloadText.progress(1, 2, target, "train.csv", 0, 1_200_000)
        )
        assertEquals(
            "Downloading 2/2 → internal storage: input.txt\n" + fmtBytes(1_000_000) + " / " + fmtBytes(1_100_000),
            DownloadText.progress(2, 2, "internal storage", "input.txt", 1_000_000, 1_100_000)
        )
        assertEquals("Failed train.csv: network unavailable (no connection or timeout)", DownloadText.failed("train.csv", NetError.TEXT))
        assertEquals("Download finished: 0/2 files verified → internal storage.", DownloadText.finished(0, 2, "internal storage"))
    }

    @Test fun idleAndBusyTexts() {
        assertEquals("Idle.", DownloadText.IDLE)
        assertEquals("A download is already running", DownloadText.BUSY)
        assertEquals(
            "Downloading 1/1 → microSD (SDCARD): input.txt\n0 B / 1 B",
            DownloadText.progress(1, 1, "microSD (SDCARD)", "input.txt", 0, 1)
        )
    }

    @Test fun byteUnitsAndFixedLinesComeFromTheCore() {
        assertEquals(listOf("Idle.", "A download is already running"), CoreNative.downloadFixed())
        // Every unit boundary matches the UI fmtBytes and the manifest text (Rust fmt_bytes).
        // v1.49.18: the values just below 1 MiB and 1 GiB switch unit instead of reading 1024.0.
        for (b in longArrayOf(0L, 1L, 1023L, 1024L, 2048L, 1_048_524L, 1_048_525L, 1_048_575L, 1_048_576L,
                1_073_689_395L, 1_073_689_396L, 1_073_741_823L, 1_073_741_824L, 1_610_612_736L)) {
            assertEquals(
                "Downloading 1/1 → t: p\n" + fmtBytes(0) + " / " + fmtBytes(b),
                DownloadText.progress(1, 1, "t", "p", 0, b)
            )
        }
        assertEquals("Downloading 1/1 → t: p\n1.00 GB / 1.0 KB", DownloadText.progress(1, 1, "t", "p", 1_073_741_824, 1024))
        assertEquals("Downloading 1/1 → t: p\n0 B / 1.0 MB", DownloadText.progress(1, 1, "t", "p", 0, 1_048_575))
        assertEquals("Downloading 1/1 → t: p\n0 B / 1.00 GB", DownloadText.progress(1, 1, "t", "p", 0, 1_073_741_823))
        // Unicode, emoji and newlines pass through; counts are not clamped.
        assertEquals("Failed dir/😀.parquet: bad\nline", DownloadText.failed("dir/😀.parquet", "bad\nline"))
        assertEquals("Downloading 0 file(s) → internal storage…", DownloadText.begin(0, "internal storage"))
    }

    @Test fun byteSizesIgnoreTheDefaultLocale() {
        val old = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            // The core texts and the UI fmtBytes both use `.` on a decimal-comma locale
            // (fmtBytes called String.format without a locale before v1.42.1).
            assertEquals("1.1 MB", fmtBytes(1_200_000))
            assertEquals("200.0 KB", fmtBytes(204_800))
            assertEquals("1.50 GB", fmtBytes(1_610_612_736))
            assertEquals("Downloading 1/1 → t: p\n0 B / 1.1 MB", DownloadText.progress(1, 1, "t", "p", 0, 1_200_000))
            assertEquals("Downloading 2/2 → t: p\n1.50 GB / 200.0 KB", DownloadText.progress(2, 2, "t", "p", 1_610_612_736, 204_800))
        } finally {
            java.util.Locale.setDefault(old)
        }
    }
}
