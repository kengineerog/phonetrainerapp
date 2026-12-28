package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale
import java.util.TimeZone

/**
 * Host JVM tests for the prototype text layer: [PrototypeFormat] helpers, the card state and
 * detail formatters of [PrototypeCard], the pure history and comparison text of
 * [PrototypeHistoryText], the report of [PrototypeReport] and the history entry from the core
 * (`CoreNative.historyEntry`).
 * Uses the real org.json classes (`testImplementation("org.json:json")`) and no Android classes:
 * `gradle --no-daemon testDebugUnitTest`.
 */
class PrototypeTextTest {
    private lateinit var zone: TimeZone
    private lateinit var locale: Locale
    // 2026-12-25 14:04 UTC, the finish time used in the history tests.
    private val t1404 = 1798207440000L

    /** The history entry from the Rust core (`CoreNative.historyEntry`), wrapped as Kotlin did. */
    private fun historyEntry(r: JSONObject, fallback: Long): JSONObject =
        JSONObject(CoreNative.historyEntry(r.toString(), fallback) ?: throw JSONException("JSON does not allow non-finite numbers."))

    @Before fun fixTimeZone() {
        zone = TimeZone.getDefault()
        locale = Locale.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        Locale.setDefault(Locale.US)
    }

    @After fun restoreDefaults() {
        // v1.49.29: no temporary directory or cached card stays between tests.
        PrototypeCard.clearCardCache()
        PrototypeStore.clearCache()
        TimeZone.setDefault(zone)
        Locale.setDefault(locale)
    }

    // ---- PrototypeFormat ----

    @Test fun uniformReferenceIsLn256000() {
        assertEquals(12.4529327, PrototypeFormat.UNIFORM_NLL, 1e-6)
        assertEquals("12.453", PrototypeFormat.f3(PrototypeFormat.UNIFORM_NLL))
    }

    @Test fun unseenSummaryPrintsNllBitsTokensAndReference() {
        val r = JSONObject().put("evalNll", 12.344).put("evalTokens", 128)
            .put("evalUniformNll", PrototypeFormat.UNIFORM_NLL)
        assertEquals("NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)",
            PrototypeFormat.unseenSummary(r))
    }

    @Test fun unseenSummaryUsesUniformReferenceWhenFieldIsMissing() {
        val r = JSONObject().put("evalNll", 12.344).put("evalTokens", 128)
        assertEquals("NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)",
            PrototypeFormat.unseenSummary(r))
    }

    @Test fun numberFormats() {
        assertEquals("18.719", PrototypeFormat.f3(18.7189))
        assertEquals("0.000", PrototypeFormat.f3(0.0))
        assertEquals("–", PrototypeFormat.f3(-1.0))
        assertEquals("2.1%", PrototypeFormat.pct(0.021))
        assertEquals("43.8%", PrototypeFormat.pct(0.438))
        assertEquals("1:15", PrototypeFormat.fmtEta(75))
        assertEquals("0:59", PrototypeFormat.fmtEta(59))
        assertEquals("1:00:00", PrototypeFormat.fmtEta(3600))
        assertEquals("1:01:01", PrototypeFormat.fmtEta(3661))
        assertEquals(listOf(1.5f, 2.5f), PrototypeFormat.floats(JSONArray().put(1.5).put(2.5)))
        assertTrue(PrototypeFormat.floats(null).isEmpty())
        assertTrue(PrototypeFormat.floats(JSONArray()).isEmpty())
    }

    @Test fun numberFormatsIgnoreTheDefaultLocale() {
        Locale.setDefault(Locale.GERMANY)
        assertEquals("12.344", PrototypeFormat.f3(12.344))
        assertEquals("2.1%", PrototypeFormat.pct(0.021))
        assertEquals("continued from p (4,096 tokens trained before this run)",
            PrototypeCard.startLine(JSONObject().put("startWeights", "checkpoint").put("resumedFrom", "p").put("resumedTokens", 4096)))
    }

    // ---- PrototypeReport: start line ----

    @Test fun startLine() {
        assertEquals("fresh weights (same deterministic start every run)",
            PrototypeCard.startLine(JSONObject().put("startWeights", "fresh")))
        assertEquals("continued from proto_1225_110754 (512 tokens trained before this run)",
            PrototypeCard.startLine(JSONObject().put("startWeights", "checkpoint")
                .put("resumedFrom", "proto_1225_110754").put("resumedTokens", 512)))
        assertEquals("continued from p (4,096 tokens trained before this run)",
            PrototypeCard.startLine(JSONObject().put("startWeights", "checkpoint")
                .put("resumedFrom", "p").put("resumedTokens", 4096)))
        assertEquals("", PrototypeCard.startLine(JSONObject()))
    }

    // ---- PrototypeReport: vs previous run ----

    @Test fun previousLineShowsAllFiveDeltas() {
        val r = JSONObject().put("budgetChunks", 32)
            .put("lossNext", 12.041).put("loss", 18.719).put("top1Acc", 0.021)
            .put("evalNll", 12.344).put("tokensPerSec", 2.39)
            .put("previous", JSONObject().put("budgetChunks", 32)
                .put("lossNext", 12.012).put("loss", 18.528).put("top1Acc", 0.015)
                .put("evalNll", 11.953).put("tokensPerSec", 2.32))
        assertEquals("vs previous Quick run (32 chunks): next-token loss +0.029 · loss EMA +0.191 · " +
            "top-1 accuracy +0.6% · unseen NLL +0.391 · speed +0.07 tok/s", PrototypeHistoryText.previousLine(r))
    }

    @Test fun previousLineUsesMinusSignForNegativeDelta() {
        val r = JSONObject().put("lossNext", 12.0)
            .put("previous", JSONObject().put("budgetChunks", 32).put("lossNext", 12.3))
        assertEquals("vs previous Quick run (32 chunks): next-token loss −0.300", PrototypeHistoryText.previousLine(r))
    }

    @Test fun previousLineLeavesOutValuesMissingInEitherRun() {
        val r = JSONObject().put("evalNll", 12.344).put("tokensPerSec", 2.39)
            .put("previous", JSONObject().put("budgetChunks", 128).put("evalNll", -1.0).put("tokensPerSec", 2.32))
        assertEquals("vs previous Standard run (128 chunks): speed +0.07 tok/s", PrototypeHistoryText.previousLine(r))
    }

    @Test fun previousLineWithUnknownBudgetAndNoPrevious() {
        val r = JSONObject().put("lossNext", 12.5).put("previous", JSONObject().put("budgetChunks", 64).put("lossNext", 12.0))
        assertEquals("vs previous run (64 chunks): next-token loss +0.500", PrototypeHistoryText.previousLine(r))
        assertEquals("", PrototypeHistoryText.previousLine(JSONObject().put("lossNext", 12.0)))
    }

    // ---- PrototypeReport: non-ready detail ----

    @Test fun otherDetailForEachNonReadyState() {
        assertEquals("Last automatic run failed: boom\nPress Start to try again.",
            PrototypeCard.otherDetail(JSONObject().put("status", "error").put("error", "boom")))
        assertEquals("Last automatic run stopped: stopped by user\nPress Start to run again.",
            PrototypeCard.otherDetail(JSONObject().put("status", "stopped")))
        assertEquals("Last automatic run stopped: Training ended with state 'stopped'\nPress Start to run again.",
            PrototypeCard.otherDetail(JSONObject().put("status", "stopped").put("note", "Training ended with state 'stopped'")))
        assertEquals("The last automatic run was interrupted (the app closed during the run).\nPress Start to run again.",
            PrototypeCard.otherDetail(JSONObject().put("status", "interrupted")))
        assertEquals("No prototype run yet.\nPick a budget, then press Start.",
            PrototypeCard.otherDetail(JSONObject().put("status", "running")))
    }

    @Test fun stoppedRunShowsStartModeAndPartialProgress() {
        val s = JSONObject().put("status", "stopped").put("note", "Training ended with state 'stopped'")
            .put("startWeights", "fresh").put("chunksDone", 3).put("trainedTokens", 48)
            .put("loss", 18.265).put("lossNext", 12.2)
            .put("lossMtp", 8.4).put("lossScope", 6.3).put("lossBoundary", 5.4)
        assertEquals("Last automatic run stopped: Training ended with state 'stopped'\nPress Start to run again.\n" +
            "start: fresh weights (same deterministic start every run)\n" +
            "progress: 3 chunks · 48 tokens · loss EMA 18.265 · next-token 12.200\n" +
            "      MTP 8.400 · ACL scope 6.300 · boundary 5.400", PrototypeCard.otherDetail(s))
    }

    // ---- PrototypeReport: ready detail ----

    private fun readyResult(): JSONObject = JSONObject()
        .put("budgetChunks", 32).put("startWeights", "fresh")
        .put("dataSource", "input.txt").put("dataset", "Trelis/tiny-shakespeare")
        .put("vocabSize", 11262).put("vocabReused", true)
        .put("tokenStream", "input.txt_82186.tokens").put("streamTokens", 480812).put("tokenStreamStorage", "app")
        .put("chunksDone", 32).put("chunkTokens", 16).put("trainedTokens", 512)
        .put("tokensPerSec", 2.30).put("sessionMs", 224896.0)
        .put("loss", 18.719).put("lossNext", 12.041).put("lossMtp", 8.461)
        .put("lossScope", 6.437).put("lossBoundary", 5.517).put("lossHalt", 0.913).put("lossPonder", 0.578)
        .put("top1Acc", 0.021).put("mtpTop1Acc", 0.0).put("scopeAcc", 0.004).put("boundaryAcc", 0.0)
        .put("engramHitRate", 0.438)
        .put("avgCycles", 2.31).put("flipRate", 0.00111).put("engramConfidence", 0.434)
        .put("checkpoint", "proto_1225_140008")
        .put("evalNll", 12.344).put("evalTokens", 128).put("evalUniformNll", PrototypeFormat.UNIFORM_NLL)

    @Test fun readyDetailPrintsEveryMeasuredLine() {
        val expected = listOf(
            "budget: Quick (32 chunks)",
            "start: fresh weights (same deterministic start every run)",
            "data: input.txt (Trelis/tiny-shakespeare)",
            "vocabulary: 11,262 tokens (reused existing)",
            "token stream: input.txt_82186.tokens (480,812 tokens, internal)",
            "training: 32 chunks · 512 tokens of max 512 (chunks stop at EOS) · 2.30 tok/s · 7028 ms/chunk",
            "loss: EMA 18.719 · next-token 12.041 · MTP 8.461",
            "      ACL scope 6.437 · boundary 5.517 · halt 0.913 · ponder 0.578",
            "accuracy: top-1 2.1% · MTP top-1 0.0%",
            "          scope 0.4% · boundary 0.0% · engram hit 43.8%",
            "depth: 2.31 cycles · flip rate 1.11e-03 · engram confidence 0.434",
            "checkpoint: proto_1225_140008 (see Checkpoints)",
            "unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)"
        ).joinToString("\n")
        assertEquals(expected, PrototypeCard.readyDetail(readyResult()))
    }

    @Test fun readyDetailShowsWhyUnseenWasNotMeasured() {
        val r = JSONObject().put("budgetChunks", 32)
            .put("evalError", "the token stream has no tokens after the trained part")
        val d = PrototypeCard.readyDetail(r)
        assertTrue(d.endsWith("\nunseen: not measured: the token stream has no tokens after the trained part"))
        assertFalse(d.contains("NLL"))
    }

    // ---- v1.49.24: held-out probe line ----

    private fun probeResult(before: Double, after: Double, tokens: Int = 128, start: Long = 512L): JSONObject =
        JSONObject().put("probeTokens", tokens).put("probeStartToken", start)
            .put("probeBeforeNll", before).put("probeAfterNll", after)

    @Test fun probeLineTellsLowerHigherAndNoChange() {
        assertEquals("probe: same 128 tokens at token 512: NLL 16.204 before training → 9.015 after (7.189 lower)",
            PrototypeFormat.probeLine(probeResult(16.204, 9.015)))
        assertEquals("probe: same 128 tokens at token 512: NLL 9.128 before training → 9.215 after (0.087 higher)",
            PrototypeFormat.probeLine(probeResult(9.128, 9.215)))
        // A difference below 0.0005 rounds to 0.000 and reads "no change".
        assertEquals("probe: same 128 tokens at token 512: NLL 9.015 before training → 9.015 after (no change)",
            PrototypeFormat.probeLine(probeResult(9.0154, 9.015)))
        assertEquals("probe: same 128 tokens at token 512: NLL 9.015 before training → 9.015 after (no change)",
            PrototypeFormat.probeLine(probeResult(9.015, 9.0154)))
        // Token count and start position are grouped with commas.
        assertEquals("probe: same 1,024 tokens at token 65,536: NLL 9.200 before training → 9.100 after (0.100 lower)",
            PrototypeFormat.probeLine(probeResult(9.2, 9.1, 1024, 65536L)))
    }

    @Test fun probeLineNeedsBothNumbersAndAPosition() {
        // Results saved before v1.49.24 have no probe fields, and an empty result has none.
        assertEquals("", PrototypeFormat.probeLine(JSONObject().put("evalNll", 9.015)))
        assertEquals("", PrototypeFormat.probeLine(JSONObject()))
        // A missing, negative or non-numeric value claims nothing.
        assertEquals("", PrototypeFormat.probeLine(probeResult(16.204, 9.015).put("probeAfterNll", -1.0)))
        assertEquals("", PrototypeFormat.probeLine(probeResult(16.204, 9.015).put("probeBeforeNll", "NaN")))
        assertEquals("", PrototypeFormat.probeLine(JSONObject().put("probeTokens", 128).put("probeStartToken", 512L)
            .put("probeBeforeNll", 16.204)))
        assertEquals("", PrototypeFormat.probeLine(probeResult(16.204, 9.015, tokens = 0)))
        assertEquals("", PrototypeFormat.probeLine(probeResult(16.204, 9.015, start = -1L)))
        val noStart = probeResult(16.204, 9.015); noStart.remove("probeStartToken")
        assertEquals("", PrototypeFormat.probeLine(noStart))
    }

    @Test fun probeLineShowsWhyTheProbeWasNotScored() {
        assertEquals("probe: not measured: the token stream has no tokens at the probe window",
            PrototypeFormat.probeLine(JSONObject().put("probeError", "the token stream has no tokens at the probe window")))
        assertEquals("probe: not measured: no probe result", PrototypeFormat.probeLine(JSONObject().put("probeError", "")))
        // The error wins over stale numbers.
        assertTrue(PrototypeFormat.probeLine(probeResult(16.204, 9.015).put("probeError", "evaluator failed"))
            .startsWith("probe: not measured: evaluator failed"))
    }

    @Test fun readyDetailShowsTheProbeLineAfterTheUnseenLine() {
        val r = readyResult().put("probeStartToken", 512L).put("probeTokens", 128)
            .put("probeBeforeNll", 9.318).put("probeAfterNll", 9.015)
        val lines = PrototypeCard.readyDetail(r).split("\n")
        val ui = lines.indexOfFirst { it.startsWith("unseen: ") }
        assertTrue(ui >= 0)
        assertEquals("probe: same 128 tokens at token 512: NLL 9.318 before training → 9.015 after (0.303 lower)", lines[ui + 1])
        // Results without probe fields keep the old text exactly (no probe line).
        assertFalse(PrototypeCard.readyDetail(readyResult()).contains("probe"))
        // A failed probe says why, in the same place after the unseen line.
        val f = PrototypeCard.readyDetail(readyResult().put("probeError", "the evaluator returned no result")).split("\n")
        assertEquals("probe: not measured: the evaluator returned no result", f[f.indexOfFirst { it.startsWith("unseen: ") } + 1])
    }

    // ---- v1.49.25: probe gain in the history rows and the comparison line, named probe rules ----

    @Test fun probeWindowStartAndReuseRule() {
        // The probe window starts at the planned trained end: stream offset + chunks × tokens per chunk.
        assertEquals(512L, PrototypeFormat.probeWindowStart(0L, 32, 16))
        assertEquals(1024L, PrototypeFormat.probeWindowStart(512L, 32, 16))
        assertEquals(2048L, PrototypeFormat.probeWindowStart(0L, 128, 16))
        assertEquals(65536L, PrototypeFormat.probeWindowStart(0L, 4096, 16))
        assertEquals(100L, PrototypeFormat.probeWindowStart(100L, 0, 16))
        // The unseen evaluation is the probe's after score only when it succeeded and scored that window.
        val ev = JSONObject().put("ok", true).put("tokens", 128).put("startToken", 512L)
        assertTrue(PrototypeFormat.probeReuseWindow(ev, 512L))
        assertFalse(PrototypeFormat.probeReuseWindow(JSONObject(ev.toString()).put("startToken", 1010L), 512L))
        assertFalse(PrototypeFormat.probeReuseWindow(JSONObject(ev.toString()).put("tokens", 0), 512L))
        assertFalse(PrototypeFormat.probeReuseWindow(JSONObject(ev.toString()).put("ok", false), 512L))
        val noStart = JSONObject(ev.toString()); noStart.remove("startToken")
        assertFalse(PrototypeFormat.probeReuseWindow(noStart, 512L))
        assertFalse(PrototypeFormat.probeReuseWindow(JSONObject(), 0L))
        assertFalse(PrototypeFormat.probeReuseWindow(JSONObject().put("ok", true).put("tokens", 128), 512L))
    }

    @Test fun probeRuleNeedsAllFourValuesForEveryOutput() {
        val ok = probeResult(10.039, 9.015)
        assertTrue(PrototypeFormat.probe(ok) != null)
        assertEquals(1.024, PrototypeFormat.probeGain(ok)!!, 1e-12)
        // One rule for the line, the history note and the gain: a missing, negative or non-numeric
        // value, a zero token count, a negative start or a recorded error means no probe.
        val bad = listOf(probeResult(10.039, 9.015).put("probeAfterNll", -1.0),
            probeResult(10.039, 9.015).put("probeBeforeNll", "x"), probeResult(10.039, 9.015, tokens = 0),
            probeResult(10.039, 9.015, start = -1L), probeResult(10.039, 9.015).put("probeError", "evaluator failed"),
            JSONObject())
        for (r in bad) {
            assertNull(r.toString(), PrototypeFormat.probe(r))
            assertTrue(r.toString(), PrototypeFormat.probeLine(r).let { it.isEmpty() || it.startsWith("probe: not measured: ") })
            assertEquals(r.toString(), "", PrototypeFormat.probeHistoryNote(r))
            assertNull(r.toString(), PrototypeFormat.probeGain(r))
        }
        assertTrue(PrototypeFormat.probeLine(probeResult(10.039, 9.015).put("probeError", "evaluator failed"))
            .startsWith("probe: not measured"))
    }

    @Test fun historyRowsShowTheProbeBeforeAndAfter() {
        // The measured fresh Quick run and Train more pass of v1.49.24, as stored entries.
        val fresh = freshQuickResult("proto_1227_233203", 3.38).put("probeStartToken", 512L).put("probeTokens", 128)
            .put("probeBeforeNll", 10.039).put("probeAfterNll", 9.015)
        val more = freshQuickResult("proto_1227_234107", 3.93).put("startWeights", "checkpoint")
            .put("resumedFrom", "proto_1227_233203").put("resumedTokens", 512).put("trainedTokens", 498)
            .put("loss", 15.204).put("lossNext", 9.064).put("top1Acc", 0.018).put("evalNll", 9.272)
            .put("probeStartToken", 1024L).put("probeTokens", 128).put("probeBeforeNll", 9.282).put("probeAfterNll", 9.191)
        val arr = JSONArray().put(historyEntry(more, 3000L)).put(historyEntry(fresh, 2000L))
        val lines = PrototypeHistoryText.formatHistory(arr, 12)
        assertTrue(lines[0], lines[0].endsWith("loss masked to 11,262 ids · probe 9.282→9.191"))
        assertTrue(lines[1], lines[1].endsWith("loss masked to 11,262 ids · probe 10.039→9.015"))
        // An entry saved before v1.49.25 (no probe fields in the result) shows no probe note.
        val old = historyEntry(freshQuickResult("proto_old", 3.3), 1000L)
        assertEquals("", PrototypeFormat.probeHistoryNote(old))
        val probeNewest = PrototypeHistoryText.formatHistory(JSONArray().put(historyEntry(fresh, 2000L)).put(old), 12)
        assertTrue(probeNewest[0], probeNewest[0].endsWith("loss masked to 11,262 ids · probe 10.039→9.015 · same numbers as #2"))
        assertFalse(probeNewest[1].contains("probe "))
        val oldNewest = PrototypeHistoryText.formatHistory(JSONArray().put(old).put(historyEntry(fresh, 2000L)), 12)
        assertTrue(oldNewest[0], oldNewest[0].endsWith("loss masked to 11,262 ids · same numbers as #2"))
        assertTrue(oldNewest[1], oldNewest[1].endsWith("loss masked to 11,262 ids · probe 10.039→9.015"))
    }

    @Test fun historyHeadingNamesTheShownAndStoredRuns() {
        // The card shows the newest 6 runs; the heading names how many the history file keeps since v1.49.26.
        assertEquals("RUN HISTORY — newest 6 of 13 runs", PrototypeHistoryText.historyHeading(6, 13))
        assertEquals("RUN HISTORY — newest 6 of 32 runs", PrototypeHistoryText.historyHeading(6, 32))
        assertEquals("RUN HISTORY — newest 6 of 7 runs", PrototypeHistoryText.historyHeading(6, 7))
        assertEquals("RUN HISTORY — newest 3 of 9 runs", PrototypeHistoryText.historyHeading(3, 9))
        // Every stored run is shown: the old heading text (v1.12.0–v1.49.25).
        assertEquals("RUN HISTORY — newest first (4 runs)", PrototypeHistoryText.historyHeading(4, 4))
        assertEquals("RUN HISTORY — newest first (6 runs)", PrototypeHistoryText.historyHeading(6, 6))
        assertEquals("RUN HISTORY — newest first (1 run)", PrototypeHistoryText.historyHeading(1, 1))
        assertEquals("", PrototypeHistoryText.historyHeading(0, 0))
    }

    @Test fun historyViewKeyIncludesTheHeading() {
        // v1.49.27: the Dashboard rebuilds the history block from historyViewKey(heading, rows), so a
        // stored-count change alone (same 6 rows, different total) gives a different redraw key.
        val rows = listOf("#1  12-28 01:45 · Quick 32 chunks", "#2  12-28 00:51 · Quick 32 chunks")
        val a = PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(6, 13), rows)
        val b = PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(6, 7), rows)
        assertNotEquals(a, b)
        assertEquals(a, PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(6, 13), rows.toList()))
        // The key text is the heading, then the rows (v1.49.26 row key with the heading in front).
        assertEquals("RUN HISTORY — newest first (2 runs)|#1  x|#2  y",
            PrototypeHistoryText.historyViewKey("RUN HISTORY — newest first (2 runs)", listOf("#1  x", "#2  y")))
        // When every stored run is shown the heading names the count, so adding a stored run changes the key.
        assertNotEquals(PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(3, 3), rows.take(3)),
            PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(3, 4), rows.take(3)))
    }

    // ---- v1.49.28: the card cache keys on the history-file stamp ----

    @Test fun cardFreshNeedsTheSameResultDirectoryAndHistoryStamp() {
        // The card cache is reused only while the entry's directory, the saved result object and
        // the history-file stamp all match (the entry itself is passed since v1.49.31); a new
        // stamp (an external history write), another result object or another directory
        // rebuilds the card. Since v1.49.32 the result object may be null (the no-result card).
        val a = JSONObject().put("status", "ready")
        val b = JSONObject().put("status", "ready")
        val cs = PrototypeCard.CardState("ready", "READY", 1000, emptyList(), "d")
        val none = PrototypeCard.CardState("none", "NOT RUN YET", 0, emptyList(), "d")
        val e1 = PrototypeCard.CardEntry("/d1", a, "100:5", cs)
        val eNone = PrototypeCard.CardEntry("/d1", a, "none", cs)
        val eNoResult = PrototypeCard.CardEntry("/d1", null, "none", none)
        assertTrue(PrototypeCard.cardFresh(e1, a, "/d1", "100:5"))
        assertTrue(PrototypeCard.cardFresh(eNone, a, "/d1", "none"))
        assertTrue(PrototypeCard.cardFresh(eNoResult, null, "/d1", "none"))
        assertFalse(PrototypeCard.cardFresh(e1, a, "/d1", "100:4"))
        assertFalse(PrototypeCard.cardFresh(e1, a, "/d1", "none"))
        assertFalse(PrototypeCard.cardFresh(eNone, a, "/d1", "100:5"))
        assertFalse(PrototypeCard.cardFresh(e1, b, "/d1", "100:5"))
        assertFalse(PrototypeCard.cardFresh(e1, a, "/d2", "100:5"))
        assertFalse(PrototypeCard.cardFresh(eNone, a, "/d2", "none"))
        assertFalse(PrototypeCard.cardFresh(e1, null, "/d1", "100:5"))
        assertFalse(PrototypeCard.cardFresh(eNoResult, null, "/d1", "none:1"))
        assertFalse(PrototypeCard.cardFresh(eNoResult, null, "/d2", "none"))
        assertFalse(PrototypeCard.cardFresh(eNoResult, a, "/d1", "none"))
        assertFalse(PrototypeCard.cardFresh(eNone, null, "/d1", "none"))
        assertFalse(PrototypeCard.cardFresh(null, a, "/d1", "100:5"))
        assertFalse(PrototypeCard.cardFresh(null, null, "/d1", "none"))
    }

    @Test fun cardStateRebuildsWhenOnlyTheHistoryFileChanges() {
        // An external trim of the history file (the six shown rows stay the same, the stored
        // count drops from 13 to 7) rebuilds the card through the file stamp: the heading becomes
        // `RUN HISTORY — newest 6 of 7 runs` with the same saved result object and no new run.
        val dir = Files.createTempDirectory("ima_card_").toFile()
        try {
            PrototypeStore.persist(dir, freshQuickResult("proto_1228_030000", 3.9).put("status", "ready").put("finishedAt", t1404))
            val hist = JSONArray()
            for (i in 0 until 13) hist.put(historyEntry(freshQuickResult("proto_1228_03%02d".format(i), 3.5)
                .put("finishedAt", t1404 - i * 60_000L), t1404))
            File(dir, "prototype_history.json").writeText(hist.toString())
            val a = PrototypeCard.cardState(dir)
            assertEquals(13, a.historyTotal)
            assertEquals(6, a.history.size)
            val ha = PrototypeHistoryText.historyHeading(a.history.size, a.historyTotal)
            assertEquals("RUN HISTORY — newest 6 of 13 runs", ha)
            // A second call with no file change hits the cache: the same card instance.
            assertSame(a, PrototypeCard.cardState(dir))
            // External trim to 7 entries: the six shown rows stay the same, the stored count changes.
            val trimmed = JSONArray()
            for (i in 0 until 7) trimmed.put(hist.get(i))
            File(dir, "prototype_history.json").writeText(trimmed.toString())
            val b = PrototypeCard.cardState(dir)
            assertEquals(7, b.historyTotal)
            assertEquals(a.history, b.history)
            val hb = PrototypeHistoryText.historyHeading(b.history.size, b.historyTotal)
            assertEquals("RUN HISTORY — newest 6 of 7 runs", hb)
            assertNotEquals(PrototypeHistoryText.historyViewKey(ha, a.history), PrototypeHistoryText.historyViewKey(hb, b.history))
            // Removing the file (stamp `none`) rebuilds again: the history is seeded from the saved result.
            File(dir, "prototype_history.json").delete()
            val c = PrototypeCard.cardState(dir)
            assertEquals(1, c.historyTotal)
            assertEquals(1, c.history.size)
            assertEquals("RUN HISTORY — newest first (1 run)", PrototypeHistoryText.historyHeading(c.history.size, c.historyTotal))
        } finally {
            dir.walkBottomUp().forEach { it.delete() }
        }
    }

    @Test fun cardStateRebuildsWhenTheSavedResultFileChanges() {
        // v1.49.29: the result cache keys on the stamp of prototype.json, so an external rewrite
        // of the saved result reaches the card (a new CardState, the same history file).
        val dir = Files.createTempDirectory("ima_card_").toFile()
        try {
            PrototypeStore.persist(dir, freshQuickResult("proto_1228_040000", 3.8).put("status", "ready").put("finishedAt", t1404))
            val hist = JSONArray()
            for (i in 0 until 3) hist.put(historyEntry(freshQuickResult("proto_1228_04%02d".format(i), 3.5)
                .put("finishedAt", t1404 - i * 60_000L), t1404))
            File(dir, "prototype_history.json").writeText(hist.toString())
            val a = PrototypeCard.cardState(dir)
            assertEquals("ready", a.state)
            assertEquals(3, a.historyTotal)
            assertEquals(3, a.history.size)
            // External rewrite of prototype.json: the card is rebuilt for the new result, the history stays.
            File(dir, "prototype.json").writeText(JSONObject().put("status", "stopped")
                .put("note", "stopped in a test").put("finishedAt", t1404).toString())
            val b = PrototypeCard.cardState(dir)
            assertEquals("stopped", b.state)
            assertEquals("STOPPED", b.badge)
            assertEquals(3, b.historyTotal)
            assertEquals(a.history, b.history)
            assertEquals(
                PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(a.history.size, a.historyTotal), a.history),
                PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(b.history.size, b.historyTotal), b.history))
            // A second call with no file change hits the cache: the same card instance.
            assertSame(b, PrototypeCard.cardState(dir))
            // Removing prototype.json clears the result cache and the card is NOT RUN YET again.
            // The stored history stays visible (v1.49.31): the card lists the same rows and count
            // as the report, not an empty block, and the history file is not touched. The card is
            // cached on the same path (v1.49.32) and gives the same redraw key as before the delete.
            File(dir, "prototype.json").delete()
            assertNull(PrototypeStore.load(dir))
            val c = PrototypeCard.cardState(dir)
            assertEquals("none", c.state)
            assertEquals("NOT RUN YET", c.badge)
            assertEquals("No prototype run yet.\nPick a budget, then press Start.", c.detail)
            assertEquals(3, c.historyTotal)
            assertEquals(3, c.history.size)
            assertEquals(a.history, c.history)
            assertEquals(
                PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(a.history.size, a.historyTotal), a.history),
                PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(c.history.size, c.historyTotal), c.history))
            assertSame(c, PrototypeCard.cardState(dir))
            assertEquals(3, PrototypeStore.loadHistory(dir).length())
        } finally {
            dir.walkBottomUp().forEach { it.delete() }
        }
    }

    @Test fun cardStateDoesNotCrossDirectories() {
        // v1.49.30: CardEntry carries the directory. The same saved result object in two
        // directories with the same history stamp must not reuse the other directory's card.
        // v1.49.31: the two history files are the same length with the same timestamp, so their
        // stamps are equal while their rows differ; only the directory separates the cards.
        val a = Files.createTempDirectory("ima_card_").toFile()
        val b = Files.createTempDirectory("ima_card_").toFile()
        try {
            val r = freshQuickResult("proto_1228_041500", 3.8).put("status", "ready").put("finishedAt", t1404)
            PrototypeStore.persist(a, r)
            val ha = JSONArray()
            val hb = JSONArray()
            for (i in 0 until 2) {
                ha.put(historyEntry(freshQuickResult("proto_1228_04%02d".format(i), 3.5).put("finishedAt", t1404 - i * 60_000L), t1404))
                hb.put(historyEntry(freshQuickResult("proto_1228_04%02d".format(i + 5), 3.5).put("finishedAt", t1404 - i * 60_000L), t1404))
            }
            val fa = File(a, "prototype_history.json")
            val fb = File(b, "prototype_history.json")
            fa.writeText(ha.toString())
            fb.writeText(hb.toString())
            assertEquals(fa.length(), fb.length())
            assertTrue(fa.setLastModified(1798207500000L))
            assertTrue(fb.setLastModified(1798207500000L))
            assertEquals(PrototypeStore.historyStamp(a), PrototypeStore.historyStamp(b))
            assertNotEquals("none", PrototypeStore.historyStamp(a))
            val cardA = PrototypeCard.cardState(a)
            assertEquals("ready", cardA.state)
            assertEquals(2, cardA.historyTotal)
            assertTrue(cardA.history.joinToString("\n").contains("proto_1228_0400"))
            assertSame(cardA, PrototypeCard.cardState(a))
            // Same result object and the same history stamp, other directory: a new card with b's rows.
            // The store cache holds r for b (persist last touched b), so cardState(b) sees the very
            // object cardA was built from, with an equal history stamp; only the directory differs.
            PrototypeStore.persist(b, r)
            assertSame(r, PrototypeStore.load(b))
            val cardB = PrototypeCard.cardState(b)
            assertNotSame(cardA, cardB)
            assertEquals(cardA.state, cardB.state)
            assertEquals(2, cardB.historyTotal)
            assertNotEquals(cardA.history, cardB.history)
            assertTrue(cardB.history.joinToString("\n").contains("proto_1228_0405"))
            assertFalse(cardB.history.joinToString("\n").contains("proto_1228_0400"))
            assertSame(cardB, PrototypeCard.cardState(b))
            // Switching back: the single entry holds b's card, so a's card is built again.
            val cardA2 = PrototypeCard.cardState(a)
            assertNotSame(cardB, cardA2)
            assertEquals(cardA, cardA2)
        } finally {
            a.walkBottomUp().forEach { it.delete() }
            b.walkBottomUp().forEach { it.delete() }
        }
    }

    @Test fun noResultCardIsCachedAndRebuildsWhenTheHistoryChanges() {
        // v1.49.32: the NOT RUN YET card is cached on the same CardEntry path with a null result
        // object: a second call returns the same instance, a new history stamp rebuilds it with
        // the stored rows, and saving a result replaces the entry. Since v1.49.33 a stamp change
        // while the no-result card is cached (none → file, and a 4th stored run → 4 rows) is
        // checked too.
        val dir = Files.createTempDirectory("ima_card_").toFile()
        try {
            val a = PrototypeCard.cardState(dir)
            assertEquals("none", a.state)
            assertEquals("NOT RUN YET", a.badge)
            assertEquals("No prototype run yet.\nPick a budget, then press Start.", a.detail)
            assertTrue(a.history.isEmpty())
            assertEquals(0, a.historyTotal)
            assertSame(a, PrototypeCard.cardState(dir))
            val hist = JSONArray()
            for (i in 0 until 3) hist.put(historyEntry(freshQuickResult("proto_1228_04%02d".format(i), 3.5)
                .put("finishedAt", t1404 - i * 60_000L), t1404))
            File(dir, "prototype_history.json").writeText(hist.toString())
            val b = PrototypeCard.cardState(dir)
            assertNotSame(a, b)
            assertEquals("none", b.state)
            assertEquals(3, b.historyTotal)
            assertEquals(3, b.history.size)
            assertTrue(b.history.joinToString("\n").contains("proto_1228_0400"))
            val keyB = PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(b.history.size, b.historyTotal), b.history)
            assertTrue(keyB.startsWith("RUN HISTORY — newest first (3 runs)|"))
            assertSame(b, PrototypeCard.cardState(dir))
            // v1.49.33: a new history stamp while the no-result card is cached (here a 4th stored
            // run: a non-none stamp to another non-none stamp) rebuilds the card on the same path.
            val hist4 = JSONArray()
            for (i in 0 until 4) hist4.put(historyEntry(freshQuickResult("proto_1228_04%02d".format(i), 3.5)
                .put("finishedAt", t1404 - i * 60_000L), t1404))
            File(dir, "prototype_history.json").writeText(hist4.toString())
            val e = PrototypeCard.cardState(dir)
            assertNotSame(b, e)
            assertEquals("none", e.state)
            assertEquals("NOT RUN YET", e.badge)
            assertEquals(4, e.historyTotal)
            assertEquals(4, e.history.size)
            val keyE = PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(e.history.size, e.historyTotal), e.history)
            assertTrue(keyE.startsWith("RUN HISTORY — newest first (4 runs)|"))
            assertNotEquals(keyB, keyE)
            assertSame(e, PrototypeCard.cardState(dir))
            // Saving a result replaces the no-result entry; deleting the result returns to the
            // cached no-result path with the same stored rows and the same redraw key.
            PrototypeStore.persist(dir, freshQuickResult("proto_1228_040000", 3.8).put("status", "ready").put("finishedAt", t1404))
            val c = PrototypeCard.cardState(dir)
            assertEquals("ready", c.state)
            assertEquals(4, c.historyTotal)
            assertNotSame(e, c)
            File(dir, "prototype.json").delete()
            val d = PrototypeCard.cardState(dir)
            assertEquals("none", d.state)
            assertEquals(4, d.historyTotal)
            assertEquals(e, d)
            assertEquals(keyE, PrototypeHistoryText.historyViewKey(PrototypeHistoryText.historyHeading(d.history.size, d.historyTotal), d.history))
            assertSame(d, PrototypeCard.cardState(dir))
        } finally {
            dir.walkBottomUp().forEach { it.delete() }
        }
    }

    @Test fun previousLineShowsTheProbeGainDelta() {
        // Train more pass after a fresh Quick run: gain 0.091 vs 1.024 -> probe gain −0.933.
        val fresh = JSONObject().put("budgetChunks", 32).put("vocabLossMask", 11262).put("lossNext", 9.162)
            .put("probeStartToken", 512L).put("probeTokens", 128).put("probeBeforeNll", 10.039).put("probeAfterNll", 9.015)
        val more = JSONObject().put("budgetChunks", 32).put("vocabLossMask", 11262).put("lossNext", 9.064)
            .put("probeStartToken", 1024L).put("probeTokens", 128).put("probeBeforeNll", 9.282).put("probeAfterNll", 9.191)
        assertEquals("vs previous Quick run (32 chunks): next-token loss −0.098 · probe gain −0.933",
            PrototypeHistoryText.previousLine(JSONObject(more.toString()).put("previous", fresh)))
        // A fresh run after the Train more pass: probe gain +0.933.
        assertEquals("vs previous Quick run (32 chunks): next-token loss +0.098 · probe gain +0.933",
            PrototypeHistoryText.previousLine(JSONObject(fresh.toString()).put("previous", more)))
        // No probe on the previous run (result saved before v1.49.24): no probe gain.
        assertEquals("vs previous Quick run (32 chunks): next-token loss −0.098", PrototypeHistoryText.previousLine(
            JSONObject(more.toString()).put("previous", JSONObject().put("budgetChunks", 32).put("vocabLossMask", 11262).put("lossNext", 9.162))))
        // A probe that was not measured (no numbers): no probe gain either.
        assertEquals("vs previous Quick run (32 chunks): next-token loss −0.098", PrototypeHistoryText.previousLine(
            JSONObject().put("vocabLossMask", 11262).put("lossNext", 9.064).put("probeError", "the evaluator returned no result")
                .put("previous", fresh)))
        // A different loss range: the loss deltas and the probe gain are left out.
        assertEquals("vs previous Quick run (32 chunks): loss not compared (previous run scored all 256,000 ids, this run scored 11,262 vocabulary ids)",
            PrototypeHistoryText.previousLine(JSONObject(more.toString()).put("previous", JSONObject(fresh.toString()).put("vocabLossMask", 0))))
    }

    @Test fun readyDetailOfResultBeforeUnseenEvaluationHasNoUnseenLine() {
        val r = JSONObject().put("budgetChunks", 128).put("vocabSize", 11262).put("vocabTargetReached", false)
            .put("tokenStream", "auto_x.tokens").put("streamTokens", 1000).put("tokenStreamStorage", "saf")
            .put("chunksDone", 128).put("trainedTokens", 2004).put("tokensPerSec", 2.5)
            .put("loss", 18.5).put("checkpoint", "proto_x")
        val d = PrototypeCard.readyDetail(r)
        val lines = d.split("\n")
        assertEquals("budget: Standard (128 chunks)", lines[0])
        assertFalse(d.contains("start:"))
        assertEquals("data: token stream", lines[1])
        assertEquals("vocabulary: 11,262 tokens (target 256,000 not reached: corpus exhausted)", lines[2])
        assertEquals("token stream: auto_x.tokens (1,000 tokens, microSD)", lines[3])
        assertEquals("training: 128 chunks · 2,004 tokens of max 2,048 (chunks stop at EOS) · 2.50 tok/s", lines[4])
        assertFalse(d.contains("accuracy:"))
        assertFalse(d.contains("depth:"))
        assertFalse(d.contains("unseen:"))
        assertEquals("checkpoint: proto_x (see Checkpoints)", lines[lines.size - 1])
        // A SAF folder on non-removable storage is named "SAF folder", not "microSD" (v1.19.1).
        val folder = PrototypeCard.readyDetail(JSONObject(r.toString()).put("tokenStreamStorage", "saf_folder")).split("\n")
        assertEquals("token stream: auto_x.tokens (1,000 tokens, SAF folder)", folder[3])
    }

    @Test fun readyDetailWithContinuedRunShowsResumedCheckpoint() {
        val r = JSONObject().put("budgetChunks", 32).put("startWeights", "checkpoint")
            .put("resumedFrom", "proto_1225_110754").put("resumedTokens", 512)
            .put("checkpoint", "proto_1225_140008")
        val lines = PrototypeCard.readyDetail(r).split("\n")
        assertEquals("budget: Quick (32 chunks)", lines[0])
        assertEquals("start: continued from proto_1225_110754 (512 tokens trained before this run)", lines[1])
    }

    @Test fun readyDetailShowsWhereAContinuedRunStartedInTheStream() {
        val r = readyResult()
            .put("startWeights", "checkpoint").put("resumedFrom", "proto_1225_110754").put("resumedTokens", 512)
            .put("streamOffset", 512).put("tokensPerSec", 2.13).put("sessionMs", 243200.0)
        val lines = PrototypeCard.readyDetail(r).split("\n")
        assertEquals("start: continued from proto_1225_110754 (512 tokens trained before this run)", lines[1])
        assertEquals("training: 32 chunks · 512 tokens of max 512 (chunks stop at EOS) · 2.13 tok/s · 7600 ms/chunk · starts at token 512", lines[5])
        // A fresh run (offset 0) and results saved before v1.17.0 (no streamOffset field) show no offset.
        assertFalse(PrototypeCard.readyDetail(readyResult()).contains("starts at token"))
        assertFalse(PrototypeCard.readyDetail(readyResult().put("streamOffset", 0)).contains("starts at token"))
    }

    @Test fun offsetErrorOnlyWhenTheStreamEndsAtOrBeforeTheProcessedTokens() {
        assertNull(PrototypeFormat.offsetError("proto_a", 512, 480812, "input.txt_82186.tokens"))
        assertNull(PrototypeFormat.offsetError("proto_a", 480811, 480812, "s.tokens"))
        assertNull(PrototypeFormat.offsetError("proto_a", 500, 0, "s.tokens"))
        assertEquals("The checkpoint proto_a has processed 480,812 tokens, but the token stream s.tokens has only " +
            "480,812 tokens. Pick another checkpoint or token stream, or use fresh weights.",
            PrototypeFormat.offsetError("proto_a", 480812, 480812, "s.tokens"))
        assertEquals("The checkpoint proto_a has processed 1,024 tokens, but the token stream s.tokens has only " +
            "512 tokens. Pick another checkpoint or token stream, or use fresh weights.",
            PrototypeFormat.offsetError("proto_a", 1024, 512, "s.tokens"))
    }

    @Test fun shortStreamErrorUsesTheSmallestRemainingCountThatFillsTheBudget() {
        // Quick 32 chunks × 16: 31 chunks may consume 16 tokens each, the last one needs 2 tokens = 498.
        assertNull(PrototypeFormat.shortStreamError("s.tokens", 0, 498, 32, 16))
        assertNull(PrototypeFormat.shortStreamError("s.tokens", 100, 598, 32, 16))
        assertNull(PrototypeFormat.shortStreamError("s.tokens", 512, 480812, 32, 16))
        assertNull(PrototypeFormat.shortStreamError("s.tokens", 0, 0, 32, 16))
        assertEquals("The token stream s.tokens has only 497 tokens left from token 100; the 32-chunk budget " +
            "needs at least 498 tokens. Pick another token stream or checkpoint, or use a larger dataset.",
            PrototypeFormat.shortStreamError("s.tokens", 100, 597, 32, 16))
        assertEquals("The token stream s.tokens has only 300 tokens left from token 0; the 32-chunk budget " +
            "needs at least 498 tokens. Pick another token stream or checkpoint, or use a larger dataset.",
            PrototypeFormat.shortStreamError("s.tokens", 0, 300, 32, 16))
        // Standard 128 chunks: 127 × 16 + 2 = 2,034; Long 512 chunks: 511 × 16 + 2 = 8,178.
        assertNull(PrototypeFormat.shortStreamError("s.tokens", 0, 2034, 128, 16))
        assertEquals("The token stream s.tokens has only 2,033 tokens left from token 0; the 128-chunk budget " +
            "needs at least 2,034 tokens. Pick another token stream or checkpoint, or use a larger dataset.",
            PrototypeFormat.shortStreamError("s.tokens", 0, 2033, 128, 16))
        assertEquals("The token stream s.tokens has only 0 tokens left from token 1,024; the 512-chunk budget " +
            "needs at least 8,178 tokens. Pick another token stream or checkpoint, or use a larger dataset.",
            PrototypeFormat.shortStreamError("s.tokens", 1024, 1024, 512, 16))
        // A zero budget or chunk size is not checked here (the caller checks its own inputs).
        assertNull(PrototypeFormat.shortStreamError("s.tokens", 0, 10, 0, 16))
        assertNull(PrototypeFormat.shortStreamError("s.tokens", 0, 10, 32, 0))
    }

    @Test fun continueHintNamesTheStartTokenAndTheShortStreamRefusal() {
        assertEquals("Fresh: reset the session to the same deterministic weights before training. " +
            "Continue (chosen checkpoint): load proto_1225_144823 (1,024 tokens trained) first, then train " +
            "the selected budget on the next part of the token stream, from token 1,024. A stream that cannot " +
            "fill the budget from there, or is not the stream the checkpoint trained on, is refused before training.",
            PrototypeFormat.continueHint("proto_1225_144823", 1024L, true, true))
        assertEquals("Fresh: reset the session to the same deterministic weights before training. " +
            "Continue (latest valid checkpoint): load run_x (trained token count unknown) first, then train " +
            "the selected budget on the next part of the token stream, from the checkpoint's processed-token " +
            "count. A stream that cannot fill the budget from there, or is not the stream the checkpoint trained " +
            "on, is refused before training.",
            PrototypeFormat.continueHint("run_x", null, false, true))
        assertEquals("Fresh: reset the session to the same deterministic weights before training. " +
            "Continue (latest valid checkpoint): load proto_a (0 tokens trained) first, then train the selected " +
            "budget on the next part of the token stream, from token 0. A stream that cannot fill the budget from " +
            "there, or is not the stream the checkpoint trained on, is refused before training.",
            PrototypeFormat.continueHint("proto_a", 0L, false, true))
        assertTrue(PrototypeFormat.continueHint("proto_b", 8192L, true, false).contains("(8,192 tokens trained) first"))
        assertTrue(PrototypeFormat.continueHint("proto_b", 8192L, true, true).contains("(8,192 tokens trained) first"))
    }

    @Test fun continueHintNamesTheDifferentStreamRefusalOnlyWhenAStreamIsRecorded() {
        // Checkpoint without stream.json (older build, Training tab, import, manual save): any stream is accepted.
        assertEquals("Fresh: reset the session to the same deterministic weights before training. " +
            "Continue (chosen checkpoint): load proto_1225_144823 (1,024 tokens trained) first, then train " +
            "the selected budget on the next part of the token stream, from token 1,024. A stream that cannot " +
            "fill the budget from there is refused before training.",
            PrototypeFormat.continueHint("proto_1225_144823", 1024L, true, false))
        assertFalse(PrototypeFormat.continueHint("proto_1225_144823", 1024L, true, false).contains("trained on"))
        // Same shape for an unknown token count, both stream states.
        assertTrue(PrototypeFormat.continueHint("run_x", null, false, false).endsWith(
            "from the checkpoint's processed-token count. A stream that cannot fill the budget from there is refused before training."))
        assertTrue(PrototypeFormat.continueHint("run_x", null, false, true).endsWith(
            "from the checkpoint's processed-token count. A stream that cannot fill the budget from there, or is not the " +
            "stream the checkpoint trained on, is refused before training."))
    }

    @Test fun streamMismatchErrorNamesBothStreamsAndAcceptsSameOrUnknown() {
        val shaA = "a".repeat(64)
        val shaB = "b".repeat(64)
        // Same stream bytes (same SHA-256, also under another name) or an unknown side: no refusal.
        assertNull(PrototypeFormat.streamMismatchError("proto_a", "small.tokens", shaA, "small.tokens", shaA))
        assertNull(PrototypeFormat.streamMismatchError("proto_a", "small.tokens", shaA, "copy.tokens", shaA))
        assertNull(PrototypeFormat.streamMismatchError("proto_a", "", "", "small.tokens", shaA))
        assertNull(PrototypeFormat.streamMismatchError("proto_a", "small.tokens", shaA, "big.tokens", ""))
        assertEquals("The checkpoint proto_a was trained on the token stream small.tokens (fingerprint aaaaaaaaaaaa…); " +
            "the selected token stream big.tokens is a different stream (fingerprint bbbbbbbbbbbb…). " +
            "Its processed-token count belongs to the stream it trained on. Pick another checkpoint or use fresh weights.",
            PrototypeFormat.streamMismatchError("proto_a", "small.tokens", shaA, "big.tokens", shaB))
        assertTrue(PrototypeFormat.streamMismatchError("proto_b", "one.tokens", shaA, "two.tokens", shaB)!!.contains("is a different stream"))
    }

    @Test fun unreadableStreamErrorNamesTheStream() {
        // v1.49.2: a token stream that cannot be read stops the run with a message that names it.
        val m = PrototypeFormat.unreadableStreamError("auto_1227_050340.tokens")
        assertTrue(m.startsWith("The token stream auto_1227_050340.tokens cannot be read (no read permission, or the file or document is missing)."))
        assertTrue(m.endsWith("The run cannot train on it: restore read access, tokenize the file again, or pick another stream."))
        assertEquals(m, PrototypeFormat.unreadableStreamError("auto_1227_050340.tokens"))
        // A blank name still gives a readable message; spaces around a name are trimmed.
        assertTrue(PrototypeFormat.unreadableStreamError("  ").startsWith("The selected token stream cannot be read"))
        assertTrue(PrototypeFormat.unreadableStreamError(" a.tokens ").startsWith("The token stream a.tokens cannot be read"))
    }

    // ---- PrototypeReport: checks and samples ----

    @Test fun checkRowsKeepNameOkAndDetail() {
        val rows = PrototypeCard.checkRows(JSONObject().put("checks", JSONArray()
            .put(JSONObject().put("name", "data").put("ok", true).put("detail", "token stream x · 10 tokens"))
            .put(JSONObject().put("name", "mask").put("ok", false).put("detail", "0 / 3 prompts"))))
        assertEquals(listOf(
            PrototypeCard.CheckRow("data", true, "token stream x · 10 tokens"),
            PrototypeCard.CheckRow("mask", false, "0 / 3 prompts")), rows)
        assertTrue(PrototypeCard.checkRows(JSONObject()).isEmpty())
    }

    @Test fun sampleRowsUseVerifiedFieldsWhenPresent() {
        val r = JSONObject().put("sampleCandidates", JSONArray()
            .put(JSONObject().put("prompt", "The ").put("text", "MIRANavofast").put("tokens", 3)
                .put("maskMin", 16).put("maskMax", 11262).put("inMask", true).put("readable", 12)
                .put("stoppedByBoundary", true))
            .put(JSONObject().put("prompt", "All:\n").put("text", "gest").put("tokens", 1)
                .put("maskMin", 16).put("maskMax", 11262).put("inMask", true).put("readable", 4)
                .put("stoppedByBoundary", true)))
        assertEquals(listOf(
            PrototypeCard.SampleRow("The ", "MIRANavofast",
                "3 tokens · mask [16, 11262): all ids inside · readable chars: 12 · stopped by boundary: true", true),
            PrototypeCard.SampleRow("All:\n", "gest",
                "1 tokens · mask [16, 11262): all ids inside · readable chars: 4 · stopped by boundary: true", false)),
            PrototypeCard.sampleRows(r))
    }

    @Test fun sampleRowsRankV110ResultsByLengthAndNoteTheMask() {
        val r = JSONObject().put("sampleCandidates", JSONArray()
            .put(JSONObject().put("prompt", "The ").put("text", "abc").put("tokens", 2)
                .put("maskMin", 16).put("maskMax", 11262).put("stoppedByBoundary", false))
            .put(JSONObject().put("prompt", "All:\n").put("text", "longer!").put("tokens", 2)
                .put("maskMin", 16).put("maskMax", 11262).put("stoppedByBoundary", true)))
        val rows = PrototypeCard.sampleRows(r)
        assertEquals(2, rows.size)
        assertEquals("longer!", rows[0].text)
        assertTrue(rows[0].best)
        assertFalse(rows[1].best)
        assertEquals("2 tokens · mask [16, 11262) · readable chars: 6 · stopped by boundary: true · " +
            "saved by v1.1.0, mask not re-checked", rows[0].meta)
    }

    @Test fun sampleRowsForOldSingleSampleResult() {
        val r = JSONObject().put("prompt", "The ").put("sample", "MIRAN").put("sampleTokens", 3)
            .put("sampleVocabMin", 16).put("sampleVocabMax", 11262).put("sampleStoppedByBoundary", true)
        assertEquals(listOf(PrototypeCard.SampleRow("The ", "MIRAN",
            "3 tokens · mask [16, 11262) · stopped by boundary: true", true)), PrototypeCard.sampleRows(r))
        val none = PrototypeCard.sampleRows(JSONObject())
        assertEquals(1, none.size)
        assertTrue(none[0].meta.startsWith("no printable text: tokens generated: 0, ids [], stopped by boundary: false"))
    }

    @Test fun sampleSummaryCountsMasksAndReadableText() {
        val r = JSONObject().put("sampleVocabMin", 16).put("sampleVocabMax", 11262)
            .put("sampleCandidates", JSONArray()
                .put(JSONObject().put("inMask", true).put("readable", 12))
                .put(JSONObject().put("inMask", true).put("readable", 0)))
        assertEquals("2 prompts · all ids inside mask [16, 11262): 2/2 · with readable text: 1/2",
            PrototypeCard.sampleSummary(r))
        assertEquals("", PrototypeCard.sampleSummary(JSONObject()))
        assertEquals("", PrototypeCard.sampleSummary(JSONObject().put("sampleCandidates",
            JSONArray().put(JSONObject().put("tokens", 1)))))
    }

    @Test fun boundaryHitNamesTheStepOrNone() {
        assertEquals("ACL boundary hit after 6 tokens", PrototypeCard.boundaryHit(6))
        assertEquals("ACL boundary hit after 0 tokens", PrototypeCard.boundaryHit(0))
        assertEquals("ACL boundary hit: none", PrototypeCard.boundaryHit(-1))
    }

    @Test fun longSampleRowAndBlockUseTheVerifiedFields() {
        val long = JSONObject().put("prompt", "The ").put("text", "First Citizen:\nBefore we proceed")
            .put("tokens", 64).put("maskMin", 16).put("maskMax", 11262).put("inMask", true)
            .put("readable", 33).put("stoppedByBoundary", false).put("firstBoundaryStep", 4).put("ms", 2100.0)
        val r = JSONObject().put("longSample", long).put("longSampleMax", 64)
        val row = PrototypeCard.longSampleRow(r)!!
        assertEquals("The ", row.prompt)
        assertEquals("First Citizen:\nBefore we proceed", row.text)
        assertFalse(row.best)
        assertEquals("64 tokens · mask [16, 11262): all ids inside · readable chars: 33 · stopped by boundary: false · ACL boundary hit after 4 tokens", row.meta)
        assertEquals("\nLONG SAMPLE (ACL boundary stop off, up to 64 tokens)\n" +
            "prompt: \"The \"\n" +
            "text: \"First Citizen:\\nBefore we proceed\"\n" +
            "64 tokens · mask [16, 11262): all ids inside · readable chars: 33 · stopped by boundary: false · ACL boundary hit after 4 tokens\n",
            PrototypeCard.longSampleBlock(r))
        val none = JSONObject().put("longSample", JSONObject(long.toString()).put("firstBoundaryStep", -1))
        assertTrue(PrototypeCard.longSampleMeta(none.getJSONObject("longSample")).endsWith(" · ACL boundary hit: none"))
    }

    @Test fun resultsWithoutALongSampleHaveNoLongRowOrBlock() {
        assertNull(PrototypeCard.longSampleRow(JSONObject()))
        assertNull(PrototypeCard.longSampleRow(JSONObject().put("longSample", JSONObject())))
        assertNull(PrototypeCard.longSampleRow(JSONObject().put("longSample", JSONObject().put("tokens", 0).put("text", ""))))
        assertEquals("", PrototypeCard.longSampleBlock(JSONObject()))
        assertEquals("", PrototypeCard.longSampleBlock(JSONObject().put("longSample", JSONObject())))
    }

    @Test fun manualLineKeepsOldFormatAndAddsBoundaryStopFields() {
        val old = JSONObject().put("ok", true).put("prompt", "The ").put("session", "loaded checkpoint proto_x")
            .put("text", "MIRAN").put("tokens", 3).put("readable", 5).put("inMask", true).put("stoppedByBoundary", true)
        assertEquals("prompt: \"The \" · session: loaded checkpoint proto_x\n" +
            "text: \"MIRAN\" · 3 tokens · readable 5 · all ids inside true · stopped by boundary true",
            PrototypeCard.manualLine(old))
        val off = JSONObject(old.toString()).put("stoppedByBoundary", false).put("tokens", 64)
            .put("stopAtBoundary", false).put("firstBoundaryStep", 6)
        assertEquals("prompt: \"The \" · session: loaded checkpoint proto_x\n" +
            "text: \"MIRAN\" · 64 tokens · readable 5 · all ids inside true · stopped by boundary false · boundary stop off · ACL boundary hit after 6 tokens",
            PrototypeCard.manualLine(off))
        val on = JSONObject(old.toString()).put("stoppedByBoundary", true).put("stopAtBoundary", true).put("firstBoundaryStep", 3)
        assertTrue(PrototypeCard.manualLine(on).endsWith("stopped by boundary true · boundary stop on · ACL boundary hit after 3 tokens"))
    }

    // ---- PrototypeReport: spec and history ----

    @Test fun specSummaryFormatsComponentsAndShape() {
        val spec = JSONObject().put("vocab", 11262).put("hidden", 512).put("heads", 8).put("headDim", 64)
            .put("components", JSONArray().put(JSONObject().put("name", "total")
                .put("actual", 256000000L).put("target", 256000000L)))
        val lines = PrototypeReport.specSummary(spec).split("\n")
        assertEquals(2, lines.size)
        assertTrue(lines[0], Regex("total +256,000,000 / +256,000,000  ok").matches(lines[0]))
        assertEquals("vocab 11262 · hidden 512 · heads 8×64", lines[1])
        val bad = PrototypeReport.specSummary(JSONObject().put("components",
            JSONArray().put(JSONObject().put("name", "x").put("actual", 1).put("target", 2))))
        assertTrue(bad, Regex("x +1 / +2  MISMATCH\\nvocab 0 · hidden 0 · heads 0×0").matches(bad))
    }

    @Test fun historyEntryKeepsTheKeyNumbers() {
        val r = JSONObject().put("budgetChunks", 32).put("startWeights", "checkpoint")
            .put("resumedFrom", "proto_1225_110754").put("resumedTokens", 512).put("trainedTokens", 512)
            .put("loss", 18.719).put("lossNext", 12.041).put("top1Acc", 0.021).put("tokensPerSec", 2.39)
            .put("evalNll", 12.344).put("checkpoint", "proto_1225_140008")
        val h = historyEntry(r, t1404)
        assertEquals(t1404, h.getLong("time"))
        assertEquals(32, h.getInt("budgetChunks"))
        assertEquals("checkpoint", h.getString("startWeights"))
        assertEquals("proto_1225_110754", h.getString("resumedFrom"))
        assertEquals(512L, h.getLong("resumedTokens"))
        assertEquals(512L, h.getLong("trainedTokens"))
        assertEquals(18.719, h.getDouble("loss"), 0.0)
        assertEquals(12.041, h.getDouble("lossNext"), 0.0)
        assertEquals(0.021, h.getDouble("top1Acc"), 0.0)
        assertEquals(2.39, h.getDouble("tokensPerSec"), 0.0)
        assertEquals(12.344, h.getDouble("evalNll"), 0.0)
        assertEquals("proto_1225_140008", h.getString("checkpoint"))
        val old = historyEntry(JSONObject(), 1000L)
        assertEquals(-1.0, old.getDouble("loss"), 0.0)
        assertEquals(-1.0, old.getDouble("lossNext"), 0.0)
        assertEquals(-1.0, old.getDouble("top1Acc"), 0.0)
        assertEquals(-1.0, old.getDouble("evalNll"), 0.0)
        assertEquals(0.0, old.getDouble("tokensPerSec"), 0.0)
        assertEquals("", old.getString("startWeights"))
        assertEquals("", old.getString("checkpoint"))
        assertEquals(0, old.getInt("budgetChunks"))
        // Results without probe fields (saved before v1.49.24/25) get the "no probe" defaults.
        assertEquals(-1L, old.getLong("probeStartToken"))
        assertEquals(0, old.getInt("probeTokens"))
        assertEquals(-1.0, old.getDouble("probeBeforeNll"), 0.0)
        assertEquals(-1.0, old.getDouble("probeAfterNll"), 0.0)
        val withProbe = historyEntry(r.put("probeStartToken", 512L).put("probeTokens", 128)
            .put("probeBeforeNll", 10.039).put("probeAfterNll", 9.015), t1404)
        assertEquals(512L, withProbe.getLong("probeStartToken"))
        assertEquals(128, withProbe.getInt("probeTokens"))
        assertEquals(10.039, withProbe.getDouble("probeBeforeNll"), 0.0)
        assertEquals(9.015, withProbe.getDouble("probeAfterNll"), 0.0)
    }

    @Test fun formatHistoryPrintsThreeLinesPerRun() {
        val arr = JSONArray()
            .put(JSONObject().put("time", t1404).put("budgetChunks", 32).put("startWeights", "checkpoint")
                .put("resumedFrom", "proto_1225_110754").put("resumedTokens", 512).put("trainedTokens", 512)
                .put("loss", 18.719).put("lossNext", 12.041).put("top1Acc", 0.021)
                .put("tokensPerSec", 2.39).put("evalNll", 12.344).put("checkpoint", "proto_1225_140008"))
            .put(JSONObject().put("time", t1404).put("budgetChunks", 64).put("trainedTokens", 0))
        val lines = PrototypeHistoryText.formatHistory(arr, 12)
        assertEquals(2, lines.size)
        assertEquals("#1  12-25 14:04 · Quick 32 chunks · from proto_1225_110754 (512 tokens before)\n" +
            "    512 tokens · EMA 18.719 · next 12.041 · top-1 2.1% · eval 12.344\n" +
            "    2.39 tok/s · proto_1225_140008", lines[0])
        assertEquals("#2  12-25 14:04 · 64 chunks · start not recorded\n" +
            "    0 tokens · EMA – · next – · top-1 – · eval –\n" +
            "    0.00 tok/s · no checkpoint", lines[1])
        assertEquals(1, PrototypeHistoryText.formatHistory(arr, 1).size)
        assertTrue(PrototypeHistoryText.formatHistory(JSONArray(), 12).isEmpty())
    }

    // ---- v1.49.23: repeat marker on the newest history row ----

    /** A fresh Quick run result with the device numbers (proto_1227_220106, 12-27 22:03). */
    private fun freshQuickResult(checkpoint: String, tps: Double): JSONObject = JSONObject().put("budgetChunks", 32)
        .put("startWeights", "fresh").put("trainedTokens", 512).put("loss", 15.313).put("lossNext", 9.162)
        .put("top1Acc", 0.02).put("evalNll", 9.015).put("tokensPerSec", tps).put("vocabLossMask", 11262)
        .put("checkpoint", checkpoint)

    @Test fun historyMarksTheNewestRunThatRepeatsAnOlderOne() {
        val older = historyEntry(freshQuickResult("proto_1227_210851", 3.55), 2000L)
        val newest = historyEntry(freshQuickResult("proto_1227_220106", 3.35), 3000L)
        val arr = JSONArray().put(newest).put(older)
        // time, speed and checkpoint differ; the settings and the four measured numbers are equal.
        assertEquals(1, PrototypeHistoryText.repeatOfNewest(arr))
        val lines = PrototypeHistoryText.formatHistory(arr, 12)
        assertTrue(lines[0].endsWith("loss masked to 11,262 ids · same numbers as #2"))
        assertFalse(lines[1].contains("same numbers"))
        // The match is outside the shown range (one row): no marker points at a hidden row.
        val one = PrototypeHistoryText.formatHistory(arr, 1)
        assertEquals(1, one.size)
        assertFalse(one[0].contains("same numbers"))
        // A different number, or no older run: no marker.
        val other = historyEntry(freshQuickResult("proto_x", 3.0).put("loss", 15.314), 2500L)
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(newest).put(other)))
        assertFalse(PrototypeHistoryText.formatHistory(JSONArray().put(newest), 12)[0].contains("same numbers"))
    }

    @Test fun repeatNeedsTheSameBudgetStartModeAndMask() {
        val a = historyEntry(freshQuickResult("proto_a", 3.5), 2000L)
        assertEquals(1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(a).put(historyEntry(freshQuickResult("proto_b", 3.4), 1000L))))
        // Different budget, different loss range: not the same result.
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(a).put(historyEntry(freshQuickResult("proto_c", 3.4).put("budgetChunks", 128), 900L))))
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(a).put(historyEntry(freshQuickResult("proto_d", 3.4).put("vocabLossMask", 0), 800L))))
        // A continued run: the same checkpoint and token offset repeats; another offset or checkpoint does not.
        fun cont(from: String, off: Int) = historyEntry(freshQuickResult("proto_e", 3.4).put("startWeights", "checkpoint")
            .put("resumedFrom", from).put("resumedTokens", off), 700L)
        assertEquals(1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(cont("proto_1227_210851", 512)).put(cont("proto_1227_210851", 512))))
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(cont("proto_1227_210851", 512)).put(cont("proto_1227_210851", 1024))))
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(cont("proto_1227_210851", 512)).put(cont("proto_x", 512))))
        // A fresh run and a continued run are never the same result, even with equal numbers.
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(a).put(cont("", 0))))
    }

    @Test fun repeatNeedsTheMeasuredNumbersOnBothSides() {
        val a = historyEntry(freshQuickResult("proto_a", 3.5), 2000L)
        // evalNll missing on the older entry (-1): no repeat is claimed.
        val noEval = freshQuickResult("proto_b", 3.4); noEval.remove("evalNll")
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(a).put(historyEntry(noEval, 1000L))))
        // Nothing trained: two empty entries are not a result.
        val empty = historyEntry(JSONObject().put("budgetChunks", 32), 1000L)
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(empty).put(empty)))
        // Top-1 accuracy missing on the newest entry: no repeat is claimed either.
        val noTop = freshQuickResult("proto_c", 3.4); noTop.remove("top1Acc")
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(historyEntry(noTop, 2000L)).put(a)))
    }

    @Test fun repeatOfNewestHandlesMissingEntriesAndPicksTheFirstMatch() {
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray()))
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put("x").put(JSONObject())))
        val a = historyEntry(freshQuickResult("proto_a", 4.0), 3000L)
        assertEquals(-1, PrototypeHistoryText.repeatOfNewest(JSONArray().put(JSONObject()).put(a)))
        // A different run between the newest entry and its repeat: the marker names #3.
        val other = historyEntry(freshQuickResult("proto_b", 3.9).put("loss", 15.5), 2000L)
        val again = historyEntry(freshQuickResult("proto_c", 3.8), 1000L)
        val arr = JSONArray().put(a).put(other).put(again)
        assertEquals(2, PrototypeHistoryText.repeatOfNewest(arr))
        assertTrue(PrototypeHistoryText.formatHistory(arr, 12)[0].endsWith("same numbers as #3"))
    }

    // ---- v1.22.0: vocabulary-masked loss and evaluation (vocabLossMask) ----

    @Test fun unseenSummaryUsesTheMaskedUniformReference() {
        val r = JSONObject().put("evalNll", 9.128).put("evalTokens", 128)
            .put("evalUniformNll", Math.log(11262.0)).put("evalUniformLabel", "11,262")
        assertEquals("NLL 9.128 (13.17 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)",
            PrototypeFormat.unseenSummary(r))
    }

    @Test fun previousLineSkipsLossDeltasWhenTheLossRangeDiffers() {
        val r = JSONObject().put("budgetChunks", 32).put("vocabLossMask", 11262)
            .put("lossNext", 9.512).put("loss", 16.2).put("top1Acc", 0.02).put("evalNll", 9.4).put("tokensPerSec", 2.39)
            .put("previous", JSONObject().put("budgetChunks", 32).put("vocabLossMask", 0)
                .put("lossNext", 12.041).put("loss", 18.719).put("top1Acc", 0.021).put("evalNll", 12.344).put("tokensPerSec", 2.32))
        assertEquals("vs previous Quick run (32 chunks): loss not compared (previous run scored all 256,000 ids, " +
            "this run scored 11,262 vocabulary ids) · speed +0.07 tok/s", PrototypeHistoryText.previousLine(r))
    }

    @Test fun previousLineComparesLossValuesWithTheSameMask() {
        val r = JSONObject().put("vocabLossMask", 11262).put("lossNext", 9.50).put("tokensPerSec", 2.4)
            .put("previous", JSONObject().put("budgetChunks", 32).put("vocabLossMask", 11262)
                .put("lossNext", 9.60).put("tokensPerSec", 2.4))
        assertEquals("vs previous Quick run (32 chunks): next-token loss −0.100 · speed +0.00 tok/s",
            PrototypeHistoryText.previousLine(r))
    }

    @Test fun readyDetailNotesTheMaskedLossRange() {
        val d = PrototypeCard.readyDetail(readyResult().put("vocabLossMask", 11262))
        assertTrue(d.contains("training: 32 chunks · 512 tokens of max 512 (chunks stop at EOS) · 2.30 tok/s · " +
            "7028 ms/chunk · loss masked to 11,262 of 256,000 ids"))
    }

    @Test fun historyKeepsAndPrintsTheMaskedLossRange() {
        val h = historyEntry(JSONObject().put("vocabLossMask", 11262), 1000L)
        assertEquals(11262, h.getInt("vocabLossMask"))
        assertEquals(0, historyEntry(JSONObject(), 1000L).getInt("vocabLossMask"))
        val arr = JSONArray().put(JSONObject().put("time", t1404).put("budgetChunks", 32).put("startWeights", "fresh")
            .put("trainedTokens", 512).put("loss", 18.0).put("lossNext", 9.5).put("top1Acc", 0.02)
            .put("tokensPerSec", 2.39).put("evalNll", 9.4).put("checkpoint", "proto_x").put("vocabLossMask", 11262))
        val lines = PrototypeHistoryText.formatHistory(arr, 12)
        assertEquals("#1  12-25 14:04 · Quick 32 chunks · fresh weights\n" +
            "    512 tokens · EMA 18.000 · next 9.500 · top-1 2.0% · eval 9.400\n" +
            "    2.39 tok/s · proto_x · loss masked to 11,262 ids", lines[0])
    }

    @Test fun lossMaskNormalizesTheStoredMask() {
        assertEquals(0, PrototypeFormat.lossMask(JSONObject()))
        assertEquals(0, PrototypeFormat.lossMask(JSONObject().put("vocabLossMask", 0)))
        assertEquals(0, PrototypeFormat.lossMask(JSONObject().put("vocabLossMask", 1)))
        assertEquals(0, PrototypeFormat.lossMask(JSONObject().put("vocabLossMask", -4)))
        assertEquals(0, PrototypeFormat.lossMask(JSONObject().put("vocabLossMask", 300000)))
        assertEquals(11262, PrototypeFormat.lossMask(JSONObject().put("vocabLossMask", 11262)))
        assertEquals(2, PrototypeFormat.lossMask(JSONObject().put("vocabLossMask", 2)))
        assertEquals(256000, PrototypeFormat.lossMask(JSONObject().put("vocabLossMask", 256000)))
    }

    @Test fun vocabMaskUsesTheVocabularyThreshold() {
        assertEquals(11262, PrototypeFormat.vocabMask(11262, 16))
        assertEquals(17, PrototypeFormat.vocabMask(17, 16))
        assertEquals(0, PrototypeFormat.vocabMask(16, 16))
        assertEquals(0, PrototypeFormat.vocabMask(0, 16))
        assertEquals(0, PrototypeFormat.vocabMask(256000, 16))
        assertEquals(0, PrototypeFormat.vocabMask(300000, 16))
        assertEquals(255999, PrototypeFormat.vocabMask(255999, 16))
    }

    @Test fun unseenSummaryDerivesTheUniformReferenceFromTheLabel() {
        // Since v1.23.0 only evalUniformLabel is stored; the NLL is ln of the parsed ids.
        val masked = JSONObject().put("evalNll", 9.128).put("evalTokens", 128).put("evalUniformLabel", "11,262")
        assertEquals("NLL 9.128 (13.17 bits/token) on 128 tokens after the trained part · " +
            "uniform reference 9.329 (ln 11,262)", PrototypeFormat.unseenSummary(masked))
        val full = JSONObject().put("evalNll", 12.344).put("evalTokens", 128).put("evalUniformLabel", "256,000")
        assertEquals("NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · " +
            "uniform reference 12.453 (ln 256,000)", PrototypeFormat.unseenSummary(full))
        // A label that is not a valid id count falls back to the stored NLL / the full-head default.
        val bad = JSONObject().put("evalNll", 12.344).put("evalTokens", 128).put("evalUniformLabel", "n/a")
            .put("evalUniformNll", PrototypeFormat.UNIFORM_NLL)
        assertEquals("NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · " +
            "uniform reference 12.453 (ln 256,000)", PrototypeFormat.unseenSummary(bad))
        assertEquals(11262, PrototypeFormat.idsFromLabel("11,262"))
        assertEquals(256000, PrototypeFormat.idsFromLabel("256,000"))
        assertEquals(0, PrototypeFormat.idsFromLabel(""))
        assertEquals(0, PrototypeFormat.idsFromLabel("1"))
        assertEquals(0, PrototypeFormat.idsFromLabel("300,000"))
        assertEquals(0, PrototypeFormat.idsFromLabel("-5"))
    }

    @Test fun evalMaskNormalizesTheEvaluatorMask() {
        assertEquals(11262, PrototypeFormat.evalMask(JSONObject().put("ok", true).put("vocabMaskHi", 11262)))
        assertEquals(0, PrototypeFormat.evalMask(JSONObject().put("ok", true)))
        assertEquals(0, PrototypeFormat.evalMask(JSONObject().put("ok", true).put("vocabMaskHi", 1)))
        assertEquals(0, PrototypeFormat.evalMask(JSONObject().put("ok", true).put("vocabMaskHi", 300000)))
        assertEquals(0, PrototypeFormat.evalMask(JSONObject().put("ok", false).put("vocabMaskHi", 11262)))
    }

    @Test fun vocabLabelFormatsTheMaskedAndFullIdCounts() {
        assertEquals("256,000", PrototypeFormat.vocabLabel(0))
        assertEquals("256,000", PrototypeFormat.vocabLabel(1))
        assertEquals("11,262", PrototypeFormat.vocabLabel(11262))
        assertEquals("2", PrototypeFormat.vocabLabel(2))
        assertEquals("256,000", PrototypeFormat.vocabLabel(300000))
    }

    @Test fun maskOneIsTreatedAsTheFullHeadInComparisonsAndDetails() {
        // Mask 1 is normalized to off by the engine; the report must treat it as the full head too.
        val r = JSONObject().put("budgetChunks", 32).put("vocabLossMask", 1).put("lossNext", 11.90).put("tokensPerSec", 2.4)
            .put("previous", JSONObject().put("budgetChunks", 32).put("lossNext", 12.00).put("tokensPerSec", 2.4))
        assertEquals("vs previous Quick run (32 chunks): next-token loss −0.100 · speed +0.00 tok/s",
            PrototypeHistoryText.previousLine(r))
        assertTrue(!PrototypeCard.readyDetail(readyResult().put("vocabLossMask", 1)).contains("loss masked"))
    }

    @Test fun readyDetailShowsTheLearningRateOnlyWhenItIsNotOne() {
        val d = PrototypeCard.readyDetail(readyResult().put("vocabLossMask", 11262).put("flipScale", 0.5))
        assertTrue(d.contains("loss masked to 11,262 of 256,000 ids · learning rate ×0.5"))
        assertTrue(!PrototypeCard.readyDetail(readyResult().put("flipScale", 1.0)).contains("learning rate"))
        assertTrue(!PrototypeCard.readyDetail(readyResult()).contains("learning rate"))
        assertEquals("0.5", PrototypeFormat.rateLabel(0.5))
        assertEquals("0.25", PrototypeFormat.rateLabel(0.25))
        assertEquals("0.125", PrototypeFormat.rateLabel(0.125))
        assertEquals("2", PrototypeFormat.rateLabel(2.0))
    }

    @Test fun rateLabelAndNormalizeScaleFollowTheEngineRule() {
        assertEquals(1.0, PrototypeFormat.normalizeScale(0.0), 0.0)
        assertEquals(1.0, PrototypeFormat.normalizeScale(-2.0), 0.0)
        assertEquals(1.0, PrototypeFormat.normalizeScale(Double.NaN), 0.0)
        assertEquals(0.5, PrototypeFormat.normalizeScale(0.5), 0.0)
        assertEquals(0.0625, PrototypeFormat.normalizeScale(0.01), 0.0)
        assertEquals(16.0, PrototypeFormat.normalizeScale(100.0), 0.0)
        assertEquals("0.0625", PrototypeFormat.rateLabel(0.01))
        assertEquals("16", PrototypeFormat.rateLabel(100.0))
        assertEquals("1", PrototypeFormat.rateLabel(0.0))
        assertEquals("1", PrototypeFormat.rateLabel(Double.NaN))
        assertEquals("0.0625", PrototypeFormat.rateLabel(0.0625))
        assertEquals("16", PrototypeFormat.rateLabel(16.0))
        assertTrue(PrototypeCard.readyDetail(readyResult().put("flipScale", 0.01)).contains("learning rate ×0.0625"))
        assertTrue(PrototypeCard.readyDetail(readyResult().put("flipScale", 100.0)).contains("learning rate ×16"))
    }

    @Test fun unseenSummaryStoredMaskedNllWithoutAValidLabelPrintsNoFalseLn() {
        val r = JSONObject().put("evalNll", 9.128).put("evalTokens", 128)
            .put("evalUniformNll", Math.log(11262.0)).put("evalUniformLabel", "n/a")
        assertEquals("NLL 9.128 (13.17 bits/token) on 128 tokens after the trained part · uniform reference 9.329",
            PrototypeFormat.unseenSummary(r))
    }

    private fun le(vararg ids: Int): java.io.ByteArrayInputStream {
        val b = java.io.ByteArrayOutputStream()
        for (v in ids) { b.write(v and 255); b.write((v shr 8) and 255); b.write((v shr 16) and 255); b.write((v shr 24) and 255) }
        return java.io.ByteArrayInputStream(b.toByteArray())
    }

    @Test fun streamMaskFindsTheObservedIdRange() {
        assertEquals(11262, Experiments.streamMask(le(5, 16, 11261, 11261)))
        assertEquals(2, Experiments.streamMask(le(0, 1)))
        assertEquals(273, Experiments.streamMask(le(272, 16)))
        assertEquals(0, Experiments.streamMask(le()))
        assertEquals(0, Experiments.streamMask(le(0)))
        assertEquals(0, Experiments.streamMask(le(0, 255999)))
        assertEquals(0, Experiments.streamMask(le(0, 300000)))
        // A trailing partial token is ignored.
        assertEquals(6, Experiments.streamMask(java.io.ByteArrayInputStream(byteArrayOf(5, 0, 0, 0, 16, 0))))
        assertEquals(17, Experiments.streamMask(java.io.ByteArrayInputStream(byteArrayOf(5, 0, 0, 0, 16, 0, 0, 0, 99))))
    }

    @Test fun experimentThirteenComparesThreeLearningRatesWithTheStreamMask() {
        val d = ExperimentDefs.DEFS.firstOrNull { it.id == 13 }
        assertTrue(d != null)
        assertEquals(13, ExperimentDefs.DEFS.size)
        assertEquals(3, d!!.arms.size)
        assertTrue(d.arms.all { it.maskToStream && !it.useB })
        assertEquals(1.0, JSONObject(d.arms[0].configJson).optDouble("flipScale"), 0.0)
        assertEquals(0.5, JSONObject(d.arms[1].configJson).optDouble("flipScale"), 0.0)
        assertEquals(0.25, JSONObject(d.arms[2].configJson).optDouble("flipScale"), 0.0)
        assertTrue(!JSONObject(d.arms[0].configJson).has("vocabMaskHi"))
        assertTrue(d.note.contains("vocabMaskHi"))
        assertEquals(listOf("×1.0 (default)", "×0.5", "×0.25"), d.arms.map { it.label })
        assertTrue(d.note.contains("Dashboard prototype's own 512-token"))
    }

    @Test fun rateChoicesHaveOneOwnerAndRestoreFromTheEngineConfig() {
        assertEquals(listOf(1.0, 0.5, 0.25, 0.125, 2.0, 4.0), PrototypeFormat.RATE_CHOICES)
        assertEquals(listOf(1.0, 0.5, 0.25), PrototypeFormat.RATE_EXPERIMENT)
        assertTrue(PrototypeFormat.RATE_CHOICES.containsAll(PrototypeFormat.RATE_EXPERIMENT))
        assertEquals(listOf("1.0× (default)", "0.5×", "0.25×", "0.125×", "2×", "4×"), PrototypeFormat.RATE_CHOICE_LABELS)
        assertEquals(listOf("×1.0 (default)", "×0.5", "×0.25"), PrototypeFormat.RATE_EXPERIMENT.map { PrototypeFormat.rateArmLabel(it) })
        // Engine config round trip: each offered rate maps back to its own spinner index.
        PrototypeFormat.RATE_CHOICES.forEachIndexed { i, v -> assertEquals(i, PrototypeFormat.rateChoiceIndex(v)) }
        // Edge values: 0 and NaN mean 1.0; the clamp keeps 0.0625 nearest to 0.125 and 16 nearest to 4x.
        assertEquals(0, PrototypeFormat.rateChoiceIndex(0.0))
        assertEquals(0, PrototypeFormat.rateChoiceIndex(Double.NaN))
        assertEquals(3, PrototypeFormat.rateChoiceIndex(0.0625))
        assertEquals(5, PrototypeFormat.rateChoiceIndex(16.0))
        // A tie keeps the earlier offer in RATE_CHOICES order: 3.0 -> 2x (not 4x), 0.375 -> 0.5x (not 0.25x).
        assertEquals(4, PrototypeFormat.rateChoiceIndex(3.0))
        assertEquals(1, PrototypeFormat.rateChoiceIndex(0.375))
    }

    @Test fun rateNoteIsEmptyAtOneAndNamesOtherRates() {
        assertEquals("", PrototypeFormat.rateNote(1.0))
        assertEquals("", PrototypeFormat.rateNote(0.0))       // normalized to 1.0
        assertEquals("", PrototypeFormat.rateNote(Double.NaN))
        assertEquals(" · learning rate ×0.5", PrototypeFormat.rateNote(0.5))
        assertEquals(" · learning rate ×0.25", PrototypeFormat.rateNote(0.25))
        assertEquals(" · learning rate ×2", PrototypeFormat.rateNote(2.0))
        assertEquals(" · learning rate ×0.0625", PrototypeFormat.rateNote(0.01))
        assertEquals(" · learning rate ×16", PrototypeFormat.rateNote(100.0))
    }

    @Test fun automaticBudgetsOwnNameChunksRateAndRule() {
        // One table owns the budget facts (v1.28.0): name, chunks and rate.
        assertEquals(listOf("Quick", "Standard", "Long"), PrototypeFormat.AUTO_BUDGETS.map { it.name })
        assertEquals(listOf(32, 128, 512), PrototypeFormat.AUTO_BUDGETS.map { it.chunks })
        assertEquals(listOf(1.0, 0.5, 0.5), PrototypeFormat.AUTO_BUDGETS.map { it.rate })
        assertEquals("Quick: 32 chunks × 16 tokens (512 tokens)", PrototypeFormat.autoBudgetLabel(PrototypeFormat.AUTO_BUDGETS[0], 16))
        assertEquals("Standard: 128 chunks × 16 tokens (2,048 tokens)", PrototypeFormat.autoBudgetLabel(PrototypeFormat.AUTO_BUDGETS[1], 16))
        assertEquals("Long: 512 chunks × 16 tokens (8,192 tokens)", PrototypeFormat.autoBudgetLabel(PrototypeFormat.AUTO_BUDGETS[2], 16))
        assertEquals("Quick", PrototypeFormat.autoBudgetName(32))
        assertEquals("Standard", PrototypeFormat.autoBudgetName(128))
        assertEquals("Long", PrototypeFormat.autoBudgetName(512))
        assertEquals("", PrototypeFormat.autoBudgetName(16))        // older 16-chunk results keep "16 chunks"
        assertEquals("", PrototypeFormat.autoBudgetName(0))
        assertNull(PrototypeFormat.autoBudget(64))
        assertEquals(32, PrototypeFormat.autoBudget(32)?.chunks)
        // The rate rule reads the table: each budget's own chunk count gives its own rate.
        PrototypeFormat.AUTO_BUDGETS.forEach { b -> assertEquals(b.rate, PrototypeFormat.autoLearnScale(b.chunks), 0.0) }
        assertEquals(1.0, PrototypeFormat.autoLearnScale(0), 0.0)   // below the first budget -> Quick rate
        assertEquals(1.0, PrototypeFormat.autoLearnScale(64), 0.0)  // 64 chunks: largest budget <= 64 is Quick (v1.23.0 probe: no gain at 0.5)
        assertEquals(1.0, PrototypeFormat.autoLearnScale(127), 0.0)
        assertEquals(0.5, PrototypeFormat.autoLearnScale(256), 0.0) // between Standard and Long -> Standard rate
    }

    @Test fun customBudgetLimitsLabelAndRateRule() {
        // v1.47.0: the Custom budget entry on the Dashboard (1..4,096 chunks of 16 tokens) adds no
        // entry to AUTO_BUDGETS: the three presets and their names stay unchanged.
        assertEquals(1, PrototypeFormat.CUSTOM_CHUNKS_MIN)
        assertEquals(4096, PrototypeFormat.CUSTOM_CHUNKS_MAX)
        assertEquals(1024, PrototypeFormat.CUSTOM_CHUNKS_DEFAULT)
        assertEquals(3, PrototypeFormat.AUTO_BUDGETS.size)
        assertEquals(1, PrototypeFormat.clampCustomChunks(0))
        assertEquals(1, PrototypeFormat.clampCustomChunks(-500))
        assertEquals(1, PrototypeFormat.clampCustomChunks(Int.MIN_VALUE))
        assertEquals(24, PrototypeFormat.clampCustomChunks(24))
        assertEquals(4096, PrototypeFormat.clampCustomChunks(4097))
        assertEquals(4096, PrototypeFormat.clampCustomChunks(Int.MAX_VALUE))
        // The rate of a custom budget follows the preset rule: 1.0 below 128 chunks (Quick's rate), 0.5 from 128 chunks up.
        assertEquals(1.0, PrototypeFormat.autoLearnScale(1), 0.0)
        assertEquals(1.0, PrototypeFormat.autoLearnScale(24), 0.0)
        assertEquals(1.0, PrototypeFormat.autoLearnScale(127), 0.0)
        assertEquals(0.5, PrototypeFormat.autoLearnScale(128), 0.0)
        assertEquals(0.5, PrototypeFormat.autoLearnScale(4096), 0.0)
        // Label: the preset shape with the name "Custom", the rate note only when the rate is not 1.0.
        assertEquals("Custom: 24 chunks × 16 tokens (384 tokens)", PrototypeFormat.autoCustomLabel(24, 16))
        assertEquals("Custom: 127 chunks × 16 tokens (2,032 tokens)", PrototypeFormat.autoCustomLabel(127, 16))
        assertEquals("Custom: 128 chunks × 16 tokens (2,048 tokens) · learning rate ×0.5", PrototypeFormat.autoCustomLabel(128, 16))
        assertEquals("Custom: 1024 chunks × 16 tokens (16,384 tokens) · learning rate ×0.5", PrototypeFormat.autoCustomLabel(1024, 16))
        assertEquals("Custom: 4096 chunks × 16 tokens (65,536 tokens) · learning rate ×0.5", PrototypeFormat.autoCustomLabel(99999, 16))
        assertEquals("Custom: 1 chunks × 16 tokens (16 tokens)", PrototypeFormat.autoCustomLabel(0, 16)) // clamped to 1
        // A custom chunk count has no preset name: history, detail, report and comparison keep "N chunks".
        assertEquals("", PrototypeFormat.autoBudgetName(24))
        assertEquals("", PrototypeFormat.autoBudgetName(1024))
        assertEquals("", PrototypeFormat.autoBudgetName(4096))
        assertNull(PrototypeFormat.autoBudget(1024))
        // A custom count equal to a preset count uses that preset's name (naming is by chunk count).
        assertEquals("Standard", PrototypeFormat.autoBudgetName(128))
        assertEquals("Quick", PrototypeFormat.autoBudgetName(32))
    }

    @Test fun budgetPrefKeysAreStableAndUnknownKeysGiveMinusOne() {
        // v1.49.0: the saved budget choice is a stable key, not the spinner index.
        assertEquals(listOf("quick", "standard", "long", "custom"), PrototypeFormat.AUTO_BUDGET_PREF_KEYS)
        assertEquals("quick", PrototypeFormat.budgetPrefKey(0))
        assertEquals("standard", PrototypeFormat.budgetPrefKey(1))
        assertEquals("long", PrototypeFormat.budgetPrefKey(2))
        assertEquals("custom", PrototypeFormat.budgetPrefKey(3))
        // Out-of-range indexes clamp instead of throwing: below 0 gives Quick, above Custom gives Custom.
        assertEquals("quick", PrototypeFormat.budgetPrefKey(-1))
        assertEquals("custom", PrototypeFormat.budgetPrefKey(4))
        assertEquals("custom", PrototypeFormat.budgetPrefKey(Int.MAX_VALUE))
        // Round trip for every spinner entry.
        for (i in 0..PrototypeFormat.AUTO_BUDGETS.size) assertEquals(i, PrototypeFormat.budgetPrefIndex(PrototypeFormat.budgetPrefKey(i)))
        // Null, empty or unknown keys give -1 (v1.49.1), so PrototypePrefs.budget falls back to the old index key.
        assertEquals(-1, PrototypeFormat.budgetPrefIndex(null))
        assertEquals(-1, PrototypeFormat.budgetPrefIndex(""))
        assertEquals(-1, PrototypeFormat.budgetPrefIndex("Standard"))
        assertEquals(-1, PrototypeFormat.budgetPrefIndex("custom "))
    }

    @Test fun customFieldAfterEditClampsAndKeepsLastValidOnNonNumbers() {
        // v1.49.0: typed text is normalized when editing ends.
        assertEquals(16, PrototypeFormat.customChunksFromTyped("16", 1024))
        assertEquals(24, PrototypeFormat.customChunksFromTyped(" 24 ", 1024))
        assertEquals(42, PrototypeFormat.customChunksFromTyped("0042", 1024))
        assertEquals(1, PrototypeFormat.customChunksFromTyped("0", 1024))
        assertEquals(4096, PrototypeFormat.customChunksFromTyped("4097", 1024))
        assertEquals(4096, PrototypeFormat.customChunksFromTyped("99999", 1024))
        // Any Long value is safe: a very long digit string gives the limit, not an overflow or the old value.
        assertEquals(4096, PrototypeFormat.customChunksFromTyped("99999999999", 1024))
        assertEquals(4096, PrototypeFormat.customChunksFromTyped("9223372036854775807", 1024)) // Long.MAX_VALUE
        assertEquals(4096, PrototypeFormat.customChunksFromTyped("9223372036854775808", 1024)) // one above Long.MAX_VALUE
        assertEquals(4096, PrototypeFormat.customChunksFromTyped("99999999999999999999999999", 1024))
        assertEquals(4096, PrototypeFormat.customChunksFromTyped("+99999999999999999999", 1024)) // plus sign, above Long.MAX_VALUE (v1.49.1)
        assertEquals(16, PrototypeFormat.customChunksFromTyped("+16", 1024))
        assertEquals(123, PrototypeFormat.customChunksFromTyped("١٢٣", 1024)) // Unicode digits, as toLongOrNull accepts them
        assertEquals(1, PrototypeFormat.customChunksFromTyped("-99999999999999999999", 1024)) // below Long.MIN_VALUE
        assertEquals(1, PrototypeFormat.customChunksFromTyped("-5", 1024))
        assertEquals(1024, PrototypeFormat.customChunksFromTyped("-12a", 1024))
        // Empty, blank or non-numeric text keeps the last valid count (clamped).
        assertEquals(24, PrototypeFormat.customChunksFromTyped("", 24))
        assertEquals(24, PrototypeFormat.customChunksFromTyped("   ", 24))
        assertEquals(24, PrototypeFormat.customChunksFromTyped(null, 24))
        assertEquals(24, PrototypeFormat.customChunksFromTyped("abc", 24))
        assertEquals(24, PrototypeFormat.customChunksFromTyped("12.5", 24))
        assertEquals(1, PrototypeFormat.customChunksFromTyped("", 0))
        assertEquals(4096, PrototypeFormat.customChunksFromTyped("", 99999))
    }

    @Test fun trainMoreLabelNamesTheBudgetChunks() {
        // v1.49.0: the button names the spinner budget in chunks, not the old "same budget" text.
        assertEquals("Train more (continue, 16 chunks)", PrototypeFormat.trainMoreLabel(16))
        assertEquals("Train more (continue, 32 chunks)", PrototypeFormat.trainMoreLabel(32))
        assertEquals("Train more (continue, 128 chunks)", PrototypeFormat.trainMoreLabel(128))
        assertEquals("Train more (continue, 1 chunk)", PrototypeFormat.trainMoreLabel(1))
        assertEquals("Train more (continue, 1 chunk)", PrototypeFormat.trainMoreLabel(0))
        assertEquals("Train more (continue, 4,096 chunks)", PrototypeFormat.trainMoreLabel(4096))
        assertEquals("Train more (continue, 4,096 chunks)", PrototypeFormat.trainMoreLabel(99999))
    }

    @Test fun automaticStreamChoiceSkipsTooShortNewestStreams() {
        // v1.47.1: the automatic run needs minStreamTokens(chunks, 16) tokens to fill a budget;
        // one owner for the need, shared with the short-stream error.
        assertEquals(2L, PrototypeFormat.minStreamTokens(1, 16))
        assertEquals(498L, PrototypeFormat.minStreamTokens(32, 16))
        assertEquals(2034L, PrototypeFormat.minStreamTokens(128, 16))
        assertEquals(2162L, PrototypeFormat.minStreamTokens(136, 16))
        assertEquals(65522L, PrototypeFormat.minStreamTokens(4096, 16))
        assertEquals(2L, PrototypeFormat.minStreamTokens(0, 16)) // clamped shape like 1 chunk
        assertEquals(242L, PrototypeFormat.minStreamTokens(16, 16))
        // The product is computed in Long (v1.47.2): no Int overflow for extreme Int values.
        assertEquals(2L, PrototypeFormat.minStreamTokens(Int.MIN_VALUE, 16))
        assertEquals(34359738338L, PrototypeFormat.minStreamTokens(Int.MAX_VALUE, 16))
        // pickStream takes stream token counts newest first: the newest stream that fits wins;
        // -1 since v1.48.0 when no stream fits (the run then falls back to a raw file).
        assertEquals(0, PrototypeFormat.pickStream(listOf(480812L, 86L), 2162L))       // newest fits -> newest
        assertEquals(1, PrototypeFormat.pickStream(listOf(86L, 480812L), 2162L))       // newest too short -> next
        assertEquals(2, PrototypeFormat.pickStream(listOf(86L, 2033L, 480812L), 2034L)) // 2,033 is one short
        assertEquals(0, PrototypeFormat.pickStream(listOf(498L), 498L))                 // exact fit
        assertEquals(-1, PrototypeFormat.pickStream(listOf(86L, 60L), 2162L))           // none fits -> no fit (raw fallback)
        assertEquals(-1, PrototypeFormat.pickStream(listOf(86L), 242L))                 // the emulator probe stream vs 16 chunks
        assertEquals(1, PrototypeFormat.pickStream(listOf(86L, 480812L), 242L))         // 16 chunks skip the probe stream
        assertEquals(-1, PrototypeFormat.pickStream(emptyList(), 498L))
    }

    @Test fun pickReadableStreamSkipsUnreadableStreams() {
        // v1.49.4: a fresh run skips a stream that cannot be opened for reading (a cheap probe)
        // and takes the next readable stream that fits the budget; -1 when none does.
        assertEquals(0, PrototypeFormat.pickReadableStream(listOf(480812L, 86L), listOf(true, true), 2162L))
        assertEquals(1, PrototypeFormat.pickReadableStream(listOf(480812L, 2033L), listOf(false, true), 2000L)) // newest unreadable -> next
        assertEquals(2, PrototypeFormat.pickReadableStream(listOf(3000L, 100L, 4000L), listOf(false, true, true), 2162L)) // unreadable, then too short
        assertEquals(-1, PrototypeFormat.pickReadableStream(listOf(480812L, 2033L), listOf(false, false), 2000L)) // all unreadable
        assertEquals(-1, PrototypeFormat.pickReadableStream(listOf(100L, 498L), listOf(true, true), 2162L)) // readable but too short
        assertEquals(0, PrototypeFormat.pickReadableStream(listOf(498L), listOf(true), 498L)) // exact fit
        assertEquals(-1, PrototypeFormat.pickReadableStream(listOf(498L), emptyList(), 498L)) // length mismatch
        assertEquals(-1, PrototypeFormat.pickReadableStream(emptyList(), emptyList(), 498L))
    }

    @Test fun savedStreamIndexTakesTheRecordedStream() {
        // v1.49.5: a continued run takes the stream with the checkpoint's SHA-256; when no
        // candidate has it, a candidate with the recorded name that cannot be read (SHA "") is the
        // checkpoint's own stream, so the run stops with the unreadable-stream error naming it.
        val sha = "69afe6f26e40aaaa"
        assertEquals(0, PrototypeFormat.savedStreamIndex(listOf("a.tokens", "b.tokens"), listOf(sha, ""), sha, "a.tokens"))
        assertEquals(1, PrototypeFormat.savedStreamIndex(listOf("zz.tokens", "auto.tokens"), listOf("", sha), sha, "auto.tokens"))
        assertEquals(1, PrototypeFormat.savedStreamIndex(listOf("none.tokens", "moved.tokens"), listOf("other", sha), sha, "none.tokens")) // same bytes, other name
        assertEquals(0, PrototypeFormat.savedStreamIndex(listOf("zz.tokens", "auto.tokens"), listOf("", "other"), sha, "zz.tokens")) // recorded name, unreadable, no SHA-256 match
        assertEquals(1, PrototypeFormat.savedStreamIndex(listOf("zz.tokens", "moved.tokens"), listOf("", sha), sha, "zz.tokens")) // readable SHA-256 match beats the unreadable recorded name
        assertEquals(-1, PrototypeFormat.savedStreamIndex(listOf("zz.tokens", "auto.tokens"), listOf("other", "more"), sha, "zz.tokens")) // same name, readable, other bytes
        assertEquals(1, PrototypeFormat.savedStreamIndex(listOf("a.tokens", "n.tokens"), listOf("", ""), "", "n.tokens")) // name-only sidecar
        assertEquals(-1, PrototypeFormat.savedStreamIndex(listOf("a.tokens"), emptyList(), sha, "a.tokens")) // length mismatch
        assertEquals(-1, PrototypeFormat.savedStreamIndex(emptyList(), emptyList(), sha, "a.tokens"))
    }

    @Test fun skippedUnreadableListsNewerUnreadableFittingStreams() {
        // v1.49.5: the streams a fresh run skipped for being unreadable, in order, and their note.
        assertEquals(listOf(0), PrototypeFormat.skippedUnreadable(listOf(3000L, 100L, 4000L), listOf(false, true, true), 2162L, 2)) // index 1 is readable, too short
        assertEquals(emptyList<Int>(), PrototypeFormat.skippedUnreadable(listOf(3000L, 4000L), listOf(true, true), 2162L, 0))
        assertEquals(listOf(0, 1), PrototypeFormat.skippedUnreadable(listOf(3000L, 4000L), listOf(false, false), 2162L, -1)) // nothing chosen: all fitting unreadable
        assertEquals(listOf(0), PrototypeFormat.skippedUnreadable(listOf(3000L, 100L, 50L), listOf(false, true, false), 2162L, -1)) // too short not listed
        assertEquals(emptyList<Int>(), PrototypeFormat.skippedUnreadable(listOf(3000L), emptyList(), 2162L, -1)) // length mismatch
        assertEquals("", PrototypeFormat.skippedUnreadableNote(emptyList()))
        assertEquals(" · skipped unreadable: a.tokens, b.tokens", PrototypeFormat.skippedUnreadableNote(listOf("a.tokens", "b.tokens")))
    }

    @Test fun continuedRunPrefersTheCheckpointStream() {
        // v1.48.0: a continued run takes the stream its checkpoint recorded when it is present.
        val sha = "69afe6f26e40aaaa"
        // The checkpoint records a SHA-256: the same bytes match, also under another name.
        assertTrue(PrototypeFormat.isCheckpointStream(sha, "input.txt_32010.tokens", sha, "input.txt_32010.tokens"))
        assertTrue(PrototypeFormat.isCheckpointStream(sha, "renamed.tokens", sha, "input.txt_32010.tokens"))
        assertFalse(PrototypeFormat.isCheckpointStream("other", "input.txt_32010.tokens", sha, "input.txt_32010.tokens"))
        assertFalse(PrototypeFormat.isCheckpointStream("", "input.txt_32010.tokens", sha, "input.txt_32010.tokens")) // unreadable candidate
        // Same name but different bytes is a different stream.
        assertFalse(PrototypeFormat.isCheckpointStream("other", "input.txt_32010.tokens", sha, "input.txt_32010.tokens"))
        // No SHA-256 in the checkpoint (older sidecar): the recorded name decides.
        assertTrue(PrototypeFormat.isCheckpointStream("anything", "input.txt_32010.tokens", "", "input.txt_32010.tokens"))
        assertTrue(PrototypeFormat.isCheckpointStream("", "input.txt_32010.tokens", "", "input.txt_32010.tokens"))
        assertFalse(PrototypeFormat.isCheckpointStream("anything", "other.tokens", "", "input.txt_32010.tokens"))
        // Neither recorded: no candidate matches, the normal newest-fit rule applies.
        assertFalse(PrototypeFormat.isCheckpointStream(sha, "input.txt_32010.tokens", "", ""))
        assertFalse(PrototypeFormat.isCheckpointStream("", "", "", ""))
    }

    @Test fun armMaskNoteCoversAllArmKinds() {
        // Masked arm (experiment 13 since v1.24.0): comma label through vocabLabel.
        assertEquals(" · loss masked to 11,259 ids", PrototypeFormat.armMaskNote(JSONObject().put("vocabMaskHi", 11259)))
        // Mask 0 with the stored reason (v1.26.0 text).
        assertEquals(" · NOT masked (all 256,000 ids: stream unreadable or id range not maskable)",
            PrototypeFormat.armMaskNote(JSONObject().put("vocabMaskHi", 0).put("maskError", "stream unreadable or id range not maskable")))
        // Mask 0 without a reason (a v1.24.0 failed-mask result stored no maskError).
        assertEquals(" · NOT masked (all 256,000 ids)", PrototypeFormat.armMaskNote(JSONObject().put("vocabMaskHi", 0)))
        // An older long reason is printed as stored (no duplicate "all 256,000 ids" text is added).
        assertEquals(" · NOT masked (all 256,000 ids: stream unreadable; loss scored over all 256,000 ids)",
            PrototypeFormat.armMaskNote(JSONObject().put("vocabMaskHi", 0).put("maskError", "stream unreadable; loss scored over all 256,000 ids")))
        // Experiments 1-12 and results saved before v1.24.0 carry no mask key: no note.
        assertEquals("", PrototypeFormat.armMaskNote(JSONObject().put("loss", 12.5)))
        assertEquals("", PrototypeFormat.armMaskNote(JSONObject()))
    }
}
