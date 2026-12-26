package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Test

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
}
