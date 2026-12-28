package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
 * and 2.50 GB; and scans around both boundaries. Five tests since v1.49.34:
 * `screenNumbersUseTheUsLocale` checks [fmtUs], one helper for the screen number text
 * (Locale.US), under `Locale.GERMANY`; before, the other screen formats called `String.format`
 * with the default locale and a German app showed `0,00e+00`, `0,0 s` and `0,000 tok/s` on the
 * Dashboard while the report and the core showed dots. Six tests since v1.49.39:
 * `usLocaleFormattingKeepsAsciiDigitsAndHexOnALocalizedPhone` checks that `fmtUs` digits,
 * grouping and `%02x` hex stay ASCII under locales whose default formatter uses non-ASCII
 * digits (`ar-EG`, `hi-IN-u-nu-deva`) and asserts that premise on `DecimalFormatSymbols`; the
 * 40 direct `String.format(Locale.US, ...)` calls and the two `"%02x".format(it)` calls go
 * through `fmtUs` too (v1.49.39), so `Fmt.fmtUs` is the only `String.format` call in
 * `app/src/main`. Seven tests since v1.49.40: `generatedNamesStayAsciiUnderNonAsciiDigitLocales`
 * pins `fmtStamp` (`MMdd_HHmmss` names `proto_`, `auto_`, `manual_`, `run_`): the default
 * `SimpleDateFormat` prints non-ASCII digits on `ar-EG`, `fa-IR` and `hi-IN-u-nu-deva`, and
 * `fmtStamp` equals the `Locale.US` formatter (v1.49.40, moved to `Fmt.kt` with `fmtUs`).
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
    fun screenNumbersUseTheUsLocale() {
        val old = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)
            assertEquals("0.00e+00", fmtUs("%.2e", 0.0))
            assertEquals("0.0 s", fmtUs("%.1f s", 0.0))
            assertEquals("0.000 tok/s · 0 ms/token", fmtUs("%.3f tok/s · %.0f ms/token", 0.0, 0.0))
            assertEquals("5,483 tokens", fmtUs("%,d tokens", 5483))
            assertEquals("9.0810  (next-token 9.0810)", fmtUs("%.4f  (next-token %.4f)", 9.081, 9.081))
            assertEquals("7  |", fmtUs("%-3d|", 7))
            assertEquals("3.7%", fmtUs("%.1f%%", 3.7))
            assertEquals("1.1 MB", fmtBytes(1_200_000))
        } finally {
            java.util.Locale.setDefault(old)
        }
    }

    @Test
    fun usLocaleFormattingKeepsAsciiDigitsAndHexOnALocalizedPhone() {
        val old = java.util.Locale.getDefault()
        try {
            for (tag in listOf("ar-EG", "hi-IN-u-nu-deva")) {
                java.util.Locale.setDefault(java.util.Locale.forLanguageTag(tag))
                // The premise: these phones' digits are not ASCII (the default formatter prints them).
                assertTrue(tag, java.text.DecimalFormatSymbols.getInstance(java.util.Locale.forLanguageTag(tag)).getZeroDigit() != '0')
                assertEquals("5,483 tokens", fmtUs("%,d tokens", 5483))
                assertEquals("12.5%", fmtUs("%.1f%%", 12.5))
                assertEquals("ab", fmtUs("%02x", 171))
                assertEquals("00ff", fmtUs("%02x%02x", 0, 255))
            }
        } finally {
            java.util.Locale.setDefault(old)
        }
    }

    @Test
    fun generatedNamesStayAsciiUnderNonAsciiDigitLocales() {
        val old = java.util.Locale.getDefault()
        try {
            for (tag in listOf("ar-EG", "fa-IR", "hi-IN-u-nu-deva")) {
                val loc = java.util.Locale.forLanguageTag(tag)
                java.util.Locale.setDefault(loc)
                // The default name builder (DateFormat.format zero-pad / SimpleDateFormat) prints
                // these phones' digits; fmtStamp must keep the generated name ASCII.
                assertTrue(tag, java.text.SimpleDateFormat("MMdd_HHmmss", loc).format(java.util.Date(0L)).any { it.code > 127 })
                val name = fmtStamp("MMdd_HHmmss", 0L)
                assertTrue(tag + " " + name, Regex("[0-9]{4}_[0-9]{6}").matches(name))
                assertEquals(java.text.SimpleDateFormat("MMdd_HHmmss", java.util.Locale.US).format(java.util.Date(0L)), name)
            }
        } finally {
            java.util.Locale.setDefault(old)
        }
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
