package com.iqmax.ima

import com.iqmax.ima.SystemChecks.Level
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemChecksTest {
    private fun result(status: HfAuth.Status, text: String) = HfAuth.Result(status, text)

    @Test fun numbersAndMask() {
        assertEquals(0, SystemChecks.percentOf(0, 10))
        assertEquals(0, SystemChecks.percentOf(5, 0))
        assertEquals(100, SystemChecks.percentOf(3, 3))
        assertEquals(33, SystemChecks.percentOf(1, 3))
        assertEquals(100, SystemChecks.percentOf(12, 10))
        assertEquals(0, SystemChecks.bar(-5))
        assertEquals(370, SystemChecks.bar(37))
        assertEquals(1000, SystemChecks.bar(100))
        assertEquals(1000, SystemChecks.bar(150))
        assertEquals("hf_abcd…1234", SystemChecks.maskToken("hf_abcdefghijklmnop1234"))
        assertEquals("…", SystemChecks.maskToken("hf_123"))
        assertFalse(SystemChecks.gated(""))
        assertFalse(SystemChecks.gated("false"))
        assertFalse(SystemChecks.gated("False"))
        assertTrue(SystemChecks.gated("auto"))
        assertTrue(SystemChecks.gated("manual"))
    }

    @Test fun storageTargets() {
        val free = 508_600_000L
        val total = 510_000_000L
        val micro = SystemChecks.storage("microSD (SDCARD)", true, true, true, true, free, total, 4, 2_469_009L, 0, 0L)
        assertEquals("Storage target", micro.title)
        assertEquals("MICROSD", micro.chip)
        assertEquals(Level.OK, micro.level)
        assertEquals(99, micro.percent)
        assertEquals("microSD card: microSD (SDCARD) · free ${fmtBytes(free)} of ${fmtBytes(total)} (99% free) · stored datasets: 4 file(s) · ${fmtBytes(2_469_009L)}", micro.detail)

        // Manifest files in internal app storage are not on the card: the row turns to WARN.
        val partly = SystemChecks.storage("microSD (SDCARD)", true, true, true, true, free, total, 4, 2_469_009L, 2, 1_200_000L)
        assertEquals("PARTLY INTERNAL", partly.chip)
        assertEquals(Level.WARN, partly.level)
        assertEquals(99, partly.percent)
        assertTrue(partly.detail.contains(" · 2 file(s) · ${fmtBytes(1_200_000L)} are in internal app storage (download them again to move them to the microSD card)"))
        val allIn = SystemChecks.storage("microSD (SDCARD)", true, true, true, true, free, total, 4, 2_469_009L, 4, 2_469_009L)
        assertEquals("IN INTERNAL", allIn.chip)
        assertEquals(Level.WARN, allIn.level)

        val lost = SystemChecks.storage("SAF folder (permission lost — choose the folder again)", true, false, false, true, free, total, 4, 2_469_009L, 0, 0L)
        assertEquals("PERMISSION", lost.chip)
        assertEquals(Level.BAD, lost.level)
        assertEquals(0, lost.percent)
        assertEquals("SAF folder (permission lost — choose the folder again) · Storage folder permission is missing: Settings → Choose storage folder. · stored datasets: 4 file(s) · ${fmtBytes(2_469_009L)}", lost.detail)

        val saf = SystemChecks.storage("SAF folder", true, false, true, true, free, total, 1, 8L, 0, 0L)
        assertEquals("NOT MICROSD", saf.chip)
        assertEquals(Level.WARN, saf.level)
        assertEquals(99, saf.percent)
        assertEquals("SAF folder on non-removable storage: SAF folder · free ${fmtBytes(free)} of ${fmtBytes(total)} (99% free) · stored datasets: 1 file(s) · 8 B", saf.detail)

        val internal = SystemChecks.storage("internal app storage", false, false, true, true, free, total, 2, 100L, 2, 100L)
        assertEquals("INTERNAL", internal.chip)
        assertEquals(Level.WARN, internal.level)
        assertEquals(99, internal.percent)
        assertEquals("internal app storage (no microSD folder chosen) · free ${fmtBytes(free)} of ${fmtBytes(total)} (99% free) · stored datasets: 2 file(s) · 100 B", internal.detail)

        val unknown = SystemChecks.storage("microSD (SDCARD)", true, true, true, false, 0L, 0L, 4, 2_469_009L, 0, 0L)
        assertEquals("MICROSD", unknown.chip)
        assertEquals(0, unknown.percent)
        assertEquals("microSD card: microSD (SDCARD) · free space unknown · stored datasets: 4 file(s) · " + fmtBytes(2_469_009L), unknown.detail)
    }

    @Test fun datasetShare() {
        val none = SystemChecks.dataset("", 0, 0, 0, 0, "")
        assertEquals("Dataset", none.title)
        assertEquals("NONE", none.chip)
        assertEquals(Level.INFO, none.level)
        assertEquals(0, none.percent)
        assertTrue(none.detail.startsWith("No dataset inspected yet."))

        val part = SystemChecks.dataset("Trelis/tiny-shakespeare", 4, 2_469_009L, 9, 2_475_039L, "false")
        assertEquals("Dataset: Trelis/tiny-shakespeare", part.title)
        assertEquals("99%", part.chip)
        assertEquals(Level.OK, part.level)
        assertEquals(99, part.percent)
        assertEquals("4 of 9 files on disk · ${fmtBytes(2_469_009L)} of ${fmtBytes(2_475_039L)} verified (99%) · not gated", part.detail)

        val half = SystemChecks.dataset("a/b", 1, 500, 2, 1000, "manual")
        assertEquals("50%", half.chip)
        assertEquals(50, half.percent)
        assertTrue(half.detail.endsWith("(50%) · GATED (manual): needs a Hugging Face token with access"))

        val done = SystemChecks.dataset("a/b", 9, 1000, 9, 1000, "auto")
        assertEquals("COMPLETE", done.chip)
        assertEquals(100, done.percent)
        assertTrue(done.detail.endsWith("(100%) · gated: auto (a token may be needed)"))

        val empty = SystemChecks.dataset("a/b", 0, 0, 0, 0, "False")
        assertEquals("0%", empty.chip)
        assertEquals(Level.INFO, empty.level)
        assertEquals("0 file(s) on disk · 0 B of 0 B verified (0%) · not gated", empty.detail)
        assertEquals("not gated", SystemChecks.gatedNote(""))
    }

    @Test fun tokenRowAndResult() {
        val none = SystemChecks.token("")
        assertEquals("Hugging Face token", none.title)
        assertEquals("NOT SET", none.chip)
        assertEquals(Level.WARN, none.level)
        assertEquals(0, none.percent)
        assertTrue(none.detail.contains("Settings → Hugging Face access"))
        assertTrue(none.detail.contains("Test token"))
        assertFalse(none.detail.contains("Inspected dataset"))

        val set = SystemChecks.token("hf_abcdefghijklmnop1234")
        assertEquals("SET", set.chip)
        assertEquals(Level.OK, set.level)
        assertEquals(100, set.percent)
        assertEquals("Saved token hf_abcd…1234 (app-private preferences, sent only to huggingface.co). Tap Test token to check it.", set.detail)

        // The inspected gated dataset is named; a non-gated one adds nothing.
        val gset = SystemChecks.token("hf_abcdefghijklmnop1234", "lmsys/lmsys-chat-1m", "auto")
        assertEquals(set.detail + "\nInspected dataset lmsys/lmsys-chat-1m: gated: auto (a token may be needed). Test token checks whether the token can open it.", gset.detail)
        val gnone = SystemChecks.token("", "lmsys/lmsys-chat-1m", "manual")
        assertTrue(gnone.detail.endsWith("\nInspected dataset lmsys/lmsys-chat-1m: GATED (manual): needs a Hugging Face token with access. Test token checks whether the token can open it."))
        assertEquals(set.detail, SystemChecks.token("hf_abcdefghijklmnop1234", "Trelis/tiny-shakespeare", "false").detail)
        assertEquals(set.detail, SystemChecks.token("hf_abcdefghijklmnop1234", "", "manual").detail)

        assertEquals(set.detail + "\nTesting token…", SystemChecks.tokenTesting(set).detail)
        assertEquals("SET", SystemChecks.tokenTesting(set).chip)

        // The chip follows the typed status, not the wording of the text.
        val tested = SystemChecks.withResult(set, result(HfAuth.Status.VALID, "Token valid: user alice · token role read."))
        assertEquals(set.detail + "\nToken valid: user alice · token role read.", tested.detail)
        assertEquals("SET", tested.chip)
        assertEquals(Level.OK, tested.level)
        assertEquals(100, tested.percent)
        val oddValid = SystemChecks.withResult(set, result(HfAuth.Status.VALID, "Access to the gated dataset: OK (HTTP 307)."))
        assertEquals("SET", oddValid.chip)
        // A VALID result keeps the base row level and percent (v1.35.1: the level crosses the JNI boundary).
        val warnBase = set.copy(chip = "BASE", level = Level.WARN)
        val validWarn = SystemChecks.withResult(warnBase, result(HfAuth.Status.VALID, "Token valid: user alice."))
        assertEquals("BASE", validWarn.chip)
        assertEquals(Level.WARN, validWarn.level)
        assertEquals(100, validWarn.percent)
        assertEquals(set.detail + "\nToken valid: user alice.", validWarn.detail)
        val infoBase = set.copy(chip = "BASE", level = Level.INFO)
        assertEquals(Level.INFO, SystemChecks.withResult(infoBase, result(HfAuth.Status.VALID, "ok")).level)
        assertEquals(Level.WARN, SystemChecks.withResult(infoBase, result(HfAuth.Status.NO_ACCESS, "no")).level)
        val rejected = SystemChecks.withResult(set, HfAuth.fromResponse(401, ""))
        assertEquals("REJECTED", rejected.chip)
        assertEquals(Level.WARN, rejected.level)
        assertEquals(0, rejected.percent)
        assertEquals(set.detail + "\n" + HfAuth.fromResponse(401, "").text, rejected.detail)
        val noAccess = SystemChecks.withResult(set, HfAuth.accessResponse(403))
        assertEquals("NO ACCESS", noAccess.chip)
        assertEquals(Level.WARN, noAccess.level)
        assertEquals(0, noAccess.percent)
        val offline = SystemChecks.withResult(set, HfAuth.fromError(NetError.TEXT))
        assertEquals("NOT CHECKED", offline.chip)
        assertEquals(Level.WARN, offline.level)
        assertEquals(0, offline.percent)
        assertEquals("NO DATA", SystemChecks.gpuNoData(SystemChecks.VULKAN_TITLE).chip)
        assertEquals("Vulkan GPU", SystemChecks.gpuNoData(SystemChecks.VULKAN_TITLE).title)
        assertEquals("OpenCL GPU", SystemChecks.gpuNoData(SystemChecks.OPENCL_TITLE).title)
    }

    @Test fun gpuStages() {
        assertEquals(0, SystemChecks.vulkan(false, 0, "", false).percent)
        assertEquals("NO LOADER", SystemChecks.vulkan(false, 0, "", false).chip)
        assertEquals(Level.WARN, SystemChecks.vulkan(false, 0, "", false).level)
        assertEquals(33, SystemChecks.vulkan(true, 0, "", false).percent)
        assertEquals("NO DEVICE", SystemChecks.vulkan(true, 0, "", false).chip)
        val probe = SystemChecks.vulkan(true, 1, "Emulator Vulkan", false)
        assertEquals("Vulkan GPU", probe.title)
        assertEquals(66, probe.percent)
        assertEquals("PROBE ONLY", probe.chip)
        assertEquals(Level.INFO, probe.level)
        assertEquals("Vulkan loader: yes · devices: 1 · Emulator Vulkan · compute backend: no (probe only in v1; training and inference run on the CPU backend).", probe.detail)
        val ready = SystemChecks.vulkan(true, 2, "X", true)
        assertEquals(100, ready.percent)
        assertEquals("READY", ready.chip)
        assertEquals(Level.OK, ready.level)
        // Long device names are shown in full (no cut in the middle of a word).
        val long = SystemChecks.vulkan(true, 1, "Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0))", false)
        assertTrue(long.detail.contains("devices: 1 · Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0)) · compute backend: no"))

        val noLoader = SystemChecks.opencl(false, false, "", false, false, -1.0)
        assertEquals("OpenCL GPU", noLoader.title)
        assertEquals("NO LOADER", noLoader.chip)
        assertEquals(0, noLoader.percent)
        val noDev = SystemChecks.opencl(true, false, "", false, false, -1.0)
        assertEquals(25, noDev.percent)
        assertEquals("NO DEVICE", noDev.chip)
        val notBuilt = SystemChecks.opencl(true, true, "GPU", false, false, -1.0)
        assertEquals(50, notBuilt.percent)
        assertEquals("NOT BUILT", notBuilt.chip)
        val wrong = SystemChecks.opencl(true, true, "GPU", true, false, 0.5)
        assertEquals(75, wrong.percent)
        assertEquals("WRONG RESULT", wrong.chip)
        val ok = SystemChecks.opencl(true, true, "Adreno", true, true, 0.42)
        assertEquals(100, ok.percent)
        assertEquals("KERNEL OK", ok.chip)
        assertEquals(Level.OK, ok.level)
        assertEquals("OpenCL device: Adreno · kernel built: yes · correct: yes · matvec 0.42 ms.", ok.detail)
        val okNoMs = SystemChecks.opencl(true, true, "Adreno", true, true, -1.0)
        assertEquals("OpenCL device: Adreno · kernel built: yes · correct: yes.", okNoMs.detail)
    }

    @Test fun cpuAndRam() {
        val wait = SystemChecks.cpu(-1, 40.0)
        assertEquals("App CPU", wait.title)
        assertEquals("SAMPLING", wait.chip)
        assertEquals(Level.INFO, wait.level)
        assertEquals(0, wait.percent)
        assertEquals("No CPU sample yet; the value shows after the next refresh (about 1.5 s).", wait.detail)
        val busy = SystemChecks.cpu(37, 41.26)
        assertEquals("37%", busy.chip)
        assertEquals(37, busy.percent)
        assertEquals(Level.INFO, busy.level)
        assertEquals("37% of one core since the last refresh (Android 8+ blocks whole-device CPU load for apps) · max SoC temperature 41.3 °C.", busy.detail)
        val hot = SystemChecks.cpu(95, -1.0)
        assertEquals(95, hot.percent)
        assertEquals(Level.WARN, hot.level)
        assertEquals("95% of one core since the last refresh (Android 8+ blocks whole-device CPU load for apps).", hot.detail)
        assertEquals(100, SystemChecks.cpu(170, -1.0).percent)
        assertEquals(0, SystemChecks.cpu(0, -1.0).percent)

        val ram = SystemChecks.ram(5_700_000L, 2_300_000L)
        assertEquals("RAM", ram.title)
        assertEquals("59%", ram.chip)
        assertEquals(59, ram.percent)
        assertEquals(Level.INFO, ram.level)
        assertEquals("used ${fmtBytes(3_400_000L * 1024)} of ${fmtBytes(5_700_000L * 1024)} · available ${fmtBytes(2_300_000L * 1024)}", ram.detail)
        assertEquals("N/A", SystemChecks.ram(0, 0).chip)
        assertEquals(Level.WARN, SystemChecks.ram(1000, 100).level)
        assertEquals(0, SystemChecks.ram(1000, 2000).percent)
    }
}
