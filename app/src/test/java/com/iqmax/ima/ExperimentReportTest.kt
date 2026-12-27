package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

/**
 * Host JVM tests for the experiment report text ([ExperimentReport]): the header lines, the
 * recorded-results section, one run block and the arm summary shared with the Experiments card.
 * Uses the real org.json classes and no Android classes: `gradle --no-daemon testDebugUnitTest`.
 */
class ExperimentReportTest {
    private lateinit var zone: TimeZone
    private lateinit var locale: Locale
    // 2026-12-25 14:04 UTC, the same instant as the history tests of PrototypeTextTest.
    private val t1404 = 1798207440000L

    @Before fun fixTimeZone() {
        zone = TimeZone.getDefault()
        locale = Locale.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
    }

    @After fun restore() {
        TimeZone.setDefault(zone)
        Locale.setDefault(locale)
    }

    /** Saved arm config of the helpers below. */
    private val cfg = "{\"optimizer\":\"diode\",\"flipScale\":1.0}"

    /** A finished arm with every metric, a 11,262-id vocabulary mask, file tiny.tokens and a saved config. */
    private fun arm(): JSONObject = JSONObject().apply {
        put("state", "done"); put("loss", 8.1234); put("lossNext", 7.5); put("lossMtp", 6.25); put("avgCycles", 2.5)
        put("tokensPerSec", 3.4567); put("flipRate", 0.01234); put("top1Acc", 0.1234); put("mtpTop1Acc", 0.0567)
        put("scopeAcc", 0.5); put("boundaryAcc", 0.75); put("chunksDone", 32); put("chunkTokens", 16)
        put("tokenFile", "tiny.tokens"); put("vocabMaskHi", 11262); put("config", cfg)
    }

    private val armText = "• scale 1.0: loss 8.1234 · next 7.5000 · mtp 6.2500 · cycles 2.50 · 3.457 tok/s · flips 1.23e-02\n" +
        "   top1 12.3% · mtp-top1 5.7% · scope 50.0% · boundary 75.0% · chunks 32×16 · file tiny.tokens · loss masked to 11,262 ids"

    /** Minimal saved run: id, title, time, status and the default 4×16 budget. */
    private fun run(id: Int, title: String, time: Long): JSONObject = JSONObject().put("expId", id).put("title", title)
        .put("time", time).put("status", "done").put("chunks", 4).put("chunkTokens", 16)

    @Test fun headerNamesAppDeviceAndTime() {
        assertEquals(
            "IMA Trainer — experiment report\n" +
                "app: 1.46.0 (versionCode 80) · package com.iqmax.ima\n" +
                "device: Google sdk_gphone64_x86_64 · Android 17 (API 37) · x86_64\n" +
                "generated: 2026-12-25 14:04:00\n",
            ExperimentReport.header(
                "1.46.0 (versionCode 80) · package com.iqmax.ima",
                "Google sdk_gphone64_x86_64 · Android 17 (API 37) · x86_64",
                "2026-12-25 14:04:00"
            )
        )
    }

    @Test fun bodyWithoutResultsSaysSo() {
        assertEquals("RECORDED EXPERIMENTS\nNo recorded experiments. Run one on the Experiments tab first.\n",
            ExperimentReport.body(JSONArray()))
    }

    @Test fun armSummaryPrintsAllMetricsAndTheMaskNote() {
        assertEquals(armText, ExperimentReport.armSummary("scale 1.0", arm()))
    }

    @Test fun armSummaryShowsNoDataErrorsAndUnmaskedNotes() {
        assertEquals("• arm B: no data", ExperimentReport.armSummary("arm B", JSONObject()))
        assertEquals("• arm A: error native session allocation failed",
            ExperimentReport.armSummary("arm A", JSONObject().put("state", "error").put("error", "native session allocation failed")))
        // No vocabMaskHi: no mask note. Missing metrics keep the arm defaults (losses -1, the rest 0).
        assertEquals("• arm A: loss -1.0000 · next -1.0000 · mtp -1.0000 · cycles 0.00 · 0.000 tok/s · flips 0.00e+00\n" +
            "   top1 0.0% · mtp-top1 0.0% · scope 0.0% · boundary 0.0% · chunks 0×0 · file ",
            ExperimentReport.armSummary("arm A", JSONObject().put("state", "done")))
        // Mask 0: the run was not masked; the saved reason is shown when there is one.
        val bad = JSONObject().put("state", "done").put("vocabMaskHi", 0)
        assertTrue(ExperimentReport.armSummary("arm A", bad).endsWith(" · file  · NOT masked (all 256,000 ids)"))
        val why = JSONObject().put("state", "done").put("vocabMaskHi", 0).put("maskError", "stream unreadable or id range not maskable")
        assertTrue(ExperimentReport.armSummary("arm A", why).endsWith(" · NOT masked (all 256,000 ids: stream unreadable or id range not maskable)"))
    }

    @Test fun runBlockPrintsQuestionSetupArmsAndNoteInOrder() {
        val r = JSONObject().put("time", t1404).put("expId", 13).put("title", "Learning-rate multiplier")
            .put("question", "Does a smaller flip scale train better?").put("chunks", 32).put("chunkTokens", 16)
            .put("tokenA", "tiny.tokens").put("tokenB", "").put("status", "done")
            .put("note", "Same seed and stream; only flipScale differs.")
        r.put("arms", JSONObject().put("scale 1.0", arm()))
        // The arm summary keeps its two metric lines; the saved engine config follows on an indented line.
        assertEquals(
            "#13 Learning-rate multiplier · 2026-12-25 14:04 · done\n" +
                "question: Does a smaller flip scale train better?\n" +
                "setup: 32 chunks × 16 tokens per chunk · files A=tiny.tokens B=–\n" +
                "$armText\n" +
                "   config: $cfg\n" +
                "note: Same seed and stream; only flipScale differs.\n",
            ExperimentReport.runBlock(r)
        )
    }

    @Test fun runBlockPrintsEveryArmWithoutDroppingOrRepeatingOne() {
        // Two arms: the key order of org.json differs between the JVM test library and Android,
        // so this checks the set of arm lines instead of their order.
        val r = JSONObject().put("expId", 13).put("title", "Learning-rate multiplier").put("time", t1404)
            .put("status", "done").put("chunks", 32).put("chunkTokens", 16)
        r.put("arms", JSONObject().put("scale 1.0", arm()).put("scale 0.5",
            JSONObject().put("state", "error").put("error", "No tokenized file selected for scale 0.5")))
        val b = ExperimentReport.runBlock(r)
        assertTrue(b.contains("$armText\n   config: $cfg\n"))
        assertTrue(b.contains("• scale 0.5: error No tokenized file selected for scale 0.5\n"))
        assertEquals(1, Regex("• scale 1\\.0: loss ").findAll(b).count())
        assertEquals(1, Regex("• scale 0\\.5: error ").findAll(b).count())
    }

    @Test fun runBlockPrintsTheSavedConfigOnlyForArmsThatHaveOne() {
        val ok = JSONObject().put("state", "done").put("loss", 8.1234)
            .put("config", "{\"optimizer\":\"diode\",\"engramEnabled\":true}")
        val failed = JSONObject().put("state", "error").put("error", "No tokenized file selected for arm B")
        val r = JSONObject().put("expId", 12).put("title", "Optimizers").put("time", t1404).put("status", "done")
            .put("chunks", 1).put("chunkTokens", 8)
        r.put("arms", JSONObject().put("arm A", ok).put("arm B", failed).put("arm C", JSONObject()))
        val b = ExperimentReport.runBlock(r)
        assertTrue(b.contains("   config: {\"optimizer\":\"diode\",\"engramEnabled\":true}\n"))
        assertEquals(1, Regex("^   config: ", RegexOption.MULTILINE).findAll(b).count())
        // An arm without a config, a failed arm and a no-data arm print no config line; an empty config string too.
        assertTrue(b.contains("• arm B: error No tokenized file selected for arm B\n"))
        assertTrue(b.contains("• arm C: no data\n"))
        val blank = JSONObject().put("state", "done").put("config", "")
        val b2 = ExperimentReport.runBlock(JSONObject().put("arms", JSONObject().put("arm A", blank)))
        assertFalse(b2.contains("config:"))
    }

    @Test fun runBlockSkipsNonObjectArmEntries() {
        val r = JSONObject().put("expId", 13).put("title", "Learning-rate multiplier").put("time", t1404)
            .put("status", "done").put("chunks", 32).put("chunkTokens", 16)
        r.put("arms", JSONObject().put("scale 1.0", arm()).put("junk", "text").put("num", 7))
        val b = ExperimentReport.runBlock(r)
        assertTrue(b.contains("$armText\n   config: $cfg\n"))
        assertEquals(1, Regex("^• ", RegexOption.MULTILINE).findAll(b).count())
        assertFalse(b.contains("junk"))
        assertFalse(b.contains("• num"))
    }

    @Test fun bodyCountsOnlyJsonObjectRuns() {
        val mixed = JSONArray().put(run(1, "Older", t1404 - 60000L)).put("junk")
            .put(run(2, "Newer", t1404)).put(7)
        val b = ExperimentReport.body(mixed)
        assertTrue(b.startsWith("RECORDED EXPERIMENTS (newest first, 2 runs)\n\n#2 Newer · "))
        assertEquals(2, Regex("^#\\d+ ", RegexOption.MULTILINE).findAll(b).count())
        // An array with no JSON object reads as no experiments, not as an N-run list with no blocks.
        assertEquals("RECORDED EXPERIMENTS\nNo recorded experiments. Run one on the Experiments tab first.\n",
            ExperimentReport.body(JSONArray().put("junk").put(7).put(JSONObject.NULL)))
        // The cap counts valid objects only: 13 runs plus non-object entries reads "newest 12 of 13 runs".
        val many = JSONArray().put("head")
        for (i in 1..13) many.put(run(i, "Exp $i", t1404 + i * 60000L))
        many.put("tail")
        val m = ExperimentReport.body(many)
        assertTrue(m.startsWith("RECORDED EXPERIMENTS (newest first, newest 12 of 13 runs)\n\n#13 Exp 13 · "))
        assertFalse(m.contains("#1 Exp 1"))
    }

    @Test fun runBlockShowsSavedErrorsAndKeepsDefaultsForMissingFields() {
        val err = JSONObject().put("expId", 7).put("title", "Engram ablation").put("time", t1404).put("status", "error")
            .put("question", "Does Engram help?").put("error", "No tokenized file selected for arm A")
            .put("chunks", 8).put("chunkTokens", 32).put("tokenA", "a.tokens").put("tokenB", "b.tokens")
        assertEquals(
            "#7 Engram ablation · 2026-12-25 14:04 · error\n" +
                "question: Does Engram help?\n" +
                "error: No tokenized file selected for arm A\n" +
                "setup: 8 chunks × 32 tokens per chunk · files A=a.tokens B=b.tokens\n",
            ExperimentReport.runBlock(err)
        )
        // A not-run record has a note and no arms; an empty record prints zero values and no arms.
        val notRun = JSONObject().put("expId", 11).put("title", "KV cache precision").put("time", t1404)
            .put("status", "not-run").put("chunks", 4).put("chunkTokens", 16).put("note", "No control arm in this app.")
        assertEquals(
            "#11 KV cache precision · 2026-12-25 14:04 · not-run\n" +
                "setup: 4 chunks × 16 tokens per chunk\n" +
                "note: No control arm in this app.\n",
            ExperimentReport.runBlock(notRun)
        )
        assertEquals("#0  · 1970-01-01 00:00 · \nsetup: 0 chunks × 0 tokens per chunk\n", ExperimentReport.runBlock(JSONObject()))
    }

    @Test fun bodyListsNewestFirstAndCountsRuns() {
        assertEquals(
            "RECORDED EXPERIMENTS (newest first, 1 run)\n" +
                "\n#1 First experiment · 2026-12-25 14:03 · done\n" +
                "setup: 4 chunks × 16 tokens per chunk\n",
            ExperimentReport.body(JSONArray().put(run(1, "First experiment", t1404 - 60000L)))
        )
        val b = ExperimentReport.body(JSONArray().put(run(1, "Older", t1404 - 60000L)).put(run(2, "Newer", t1404)))
        assertTrue(b.startsWith("RECORDED EXPERIMENTS (newest first, 2 runs)\n\n#2 Newer · 2026-12-25 14:04 · done\n"))
        val iNew = b.indexOf("#2 Newer")
        val iOld = b.indexOf("#1 Older")
        assertTrue(iNew in 1 until iOld)
        assertTrue(b.endsWith("#1 Older · 2026-12-25 14:03 · done\nsetup: 4 chunks × 16 tokens per chunk\n"))
    }

    @Test fun bodyPrintsOnlyTheNewestTwelveAndCountsTheOlderOnes() {
        val arr = JSONArray()
        for (i in 1..15) arr.put(run(i, "Exp $i", t1404 + i * 60000L))
        val b = ExperimentReport.body(arr)
        assertTrue(b.startsWith("RECORDED EXPERIMENTS (newest first, newest 12 of 15 runs)\n\n#15 Exp 15 · "))
        assertTrue(b.contains("#4 Exp 4 · "))
        assertFalse(b.contains("#3 Exp 3"))
        assertFalse(b.contains("#1 Exp 1"))
        val pos = (15 downTo 4).map { b.indexOf("#$it Exp $it") }
        assertTrue(pos.all { it >= 0 })
        assertEquals(pos.sorted(), pos)
        // Twelve runs produce exactly one block each and no "newest" cap line.
        val twelve = JSONArray()
        for (i in 1..12) twelve.put(run(i, "Exp $i", t1404 + i * 60000L))
        val full = ExperimentReport.body(twelve)
        assertTrue(full.startsWith("RECORDED EXPERIMENTS (newest first, 12 runs)\n"))
        assertEquals(12, Regex("\n#\\d+ Exp \\d+ · ").findAll(full).count())
    }
}
