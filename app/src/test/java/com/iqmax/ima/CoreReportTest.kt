package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * Host JNI tests of the v1.49.14 report text helpers in the Rust core
 * (`appcore/src/protoreport.rs`) through [CoreNative] and the text objects [PrototypeCard],
 * [PrototypeHistoryText] and [PrototypeReport]. The oracle is the replaced Kotlin code of
 * `PrototypeReport`; the `PrototypeTextTest` cases test the same helpers through those objects.
 */
class CoreReportTest {
    // ---- the replaced Kotlin code (oracle) ----
    private fun oldBoundaryHit(step: Int): String =
        if (step >= 0) "ACL boundary hit after $step tokens" else "ACL boundary hit: none"

    private fun oldStartLine(r: JSONObject): String = when (r.optString("startWeights")) {
        "fresh" -> "fresh weights (same deterministic start every run)"
        "checkpoint" -> "continued from ${r.optString("resumedFrom")} (" +
            String.format(Locale.US, "%,d", r.optLong("resumedTokens")) + " tokens trained before this run)"
        else -> ""
    }

    private fun oldSampleSummary(r: JSONObject): String {
        val arr = r.optJSONArray("sampleCandidates") ?: return ""
        var inMask = 0; var readable = 0; var n = 0
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            if (!c.has("inMask")) return ""
            n++
            if (c.optBoolean("inMask", false)) inMask++
            if (c.optInt("readable", 0) > 0) readable++
        }
        if (n == 0) return ""
        val lo = r.optInt("sampleVocabMin", AutoPrototype.SAMPLE_VOCAB_MIN)
        val hi = r.optInt("sampleVocabMax", 0)
        return "$n prompts · all ids inside mask [$lo, $hi): $inMask/$n · with readable text: $readable/$n"
    }

    private fun oldLongSampleMeta(c: JSONObject): String =
        "${c.optInt("tokens")} tokens · mask [${c.optInt("maskMin", AutoPrototype.SAMPLE_VOCAB_MIN)}, ${c.optInt("maskMax", 0)}): " +
            (if (c.optBoolean("inMask", false)) "all ids inside" else "ids outside") +
            " · readable chars: ${c.optInt("readable", 0)} · stopped by boundary: ${c.optBoolean("stoppedByBoundary", false)}" +
            " · " + oldBoundaryHit(c.optInt("firstBoundaryStep", -1))

    private fun oldLongSampleBlock(r: JSONObject): String {
        val c = r.optJSONObject("longSample") ?: return ""
        if (c.length() == 0 || (c.optInt("tokens", 0) <= 0 && c.optString("text").isEmpty())) return ""
        val max = r.optInt("longSampleMax", AutoPrototype.LONG_SAMPLE_TOKENS)
        val sb = StringBuilder()
        sb.append("\nLONG SAMPLE (ACL boundary stop off, up to ").append(max).append(" tokens)\n")
        sb.append("prompt: \"").append(c.optString("prompt").replace("\n", "\\n")).append("\"\n")
        sb.append("text: \"").append(c.optString("text").replace("\n", "\\n")).append("\"\n")
        sb.append(oldLongSampleMeta(c)).append("\n")
        return sb.toString()
    }

    private fun oldManualLine(manual: JSONObject): String {
        val sb = StringBuilder()
        sb.append("prompt: \"").append(manual.optString("prompt").replace("\n", "\\n")).append("\" · session: ")
            .append(manual.optString("session")).append("\n")
        sb.append("text: \"").append(manual.optString("text").replace("\n", "\\n")).append("\" · ")
            .append(manual.optInt("tokens")).append(" tokens · readable ").append(manual.optInt("readable"))
            .append(" · all ids inside ").append(manual.optBoolean("inMask")).append(" · stopped by boundary ")
            .append(manual.optBoolean("stoppedByBoundary"))
        if (manual.has("stopAtBoundary")) sb.append(" · boundary stop ").append(if (manual.optBoolean("stopAtBoundary", true)) "on" else "off")
        if (manual.has("firstBoundaryStep")) sb.append(" · ").append(oldBoundaryHit(manual.optInt("firstBoundaryStep", -1)))
        return sb.toString()
    }

    private fun oldSpecSummary(spec: JSONObject): String {
        val sb = StringBuilder()
        val comps = spec.optJSONArray("components")
        if (comps != null) for (i in 0 until comps.length()) {
            val o = comps.getJSONObject(i)
            sb.append(String.format(Locale.US, "%-16s %,12d / %,12d  %s\n", o.optString("name"), o.optLong("actual"),
                o.optLong("target"), if (o.optLong("actual") == o.optLong("target")) "ok" else "MISMATCH"))
        }
        sb.append("vocab ${spec.optInt("vocab")} · hidden ${spec.optInt("hidden")} · heads ${spec.optInt("heads")}×${spec.optInt("headDim")}")
        return sb.toString()
    }

    private fun oldCheckRows(r: JSONObject): List<PrototypeCard.CheckRow> {
        val arr = r.optJSONArray("checks") ?: return emptyList()
        val out = ArrayList<PrototypeCard.CheckRow>()
        for (i in 0 until arr.length()) {
            val c = arr.optJSONObject(i) ?: continue
            out.add(PrototypeCard.CheckRow(c.optString("name"), c.optBoolean("ok", false), c.optString("detail")))
        }
        return out
    }

    @Test fun boundaryHitAndStartLineMatchTheReplacedKotlinRules() {
        for (step in listOf(Int.MIN_VALUE, -7, -1, 0, 1, 6, 4096, Int.MAX_VALUE))
            assertEquals("step $step", oldBoundaryHit(step), PrototypeCard.boundaryHit(step))
        val results = listOf(
            JSONObject().put("startWeights", "fresh"),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", "proto_1225_110754").put("resumedTokens", 512),
            JSONObject(),
            JSONObject().put("startWeights", "checkpoint"),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", JSONObject.NULL).put("resumedTokens", JSONObject.NULL),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", 7).put("resumedTokens", "1234567"),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", "p").put("resumedTokens", Long.MIN_VALUE),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", "p").put("resumedTokens", Long.MAX_VALUE),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", "p").put("resumedTokens", "04"),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", "p").put("resumedTokens", "1e3"),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", "p").put("resumedTokens", 1.9),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", "p").put("resumedTokens", 0),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", "p").put("resumedTokens", -1234),
            JSONObject().put("startWeights", "checkpoint").put("resumedFrom", "p").put("resumedTokens", true),
            JSONObject().put("startWeights", "FRESH"),
            JSONObject().put("startWeights", ""),
            JSONObject().put("startWeights", JSONObject.NULL),
            JSONObject().put("startWeights", 5),
            JSONObject().put("status", "ready"))
        for (r in results) assertEquals("start $r", oldStartLine(r), PrototypeCard.startLine(r))
        assertEquals("", CoreNative.protoReportStartLine("not json"))
        assertEquals("", CoreNative.protoReportStartLine("{\"startWeights\":\"fresh"))
    }

    @Test fun sampleSummaryMatchesTheReplacedKotlinRule() {
        val results = listOf(
            JSONObject().put("sampleVocabMin", 16).put("sampleVocabMax", 11262)
                .put("sampleCandidates", JSONArray()
                    .put(JSONObject().put("inMask", true).put("readable", 12))
                    .put(JSONObject().put("inMask", true).put("readable", 0))),
            JSONObject().put("sampleCandidates", JSONArray()
                .put(JSONObject().put("inMask", false).put("readable", "3"))
                .put(7).put("x").put(JSONObject.NULL)
                .put(JSONObject().put("inMask", "TRUE"))
                .put(JSONObject().put("inMask", 1).put("readable", 2))
                .put(JSONObject().put("inMask", JSONObject.NULL).put("readable", -5))),
            JSONObject().put("sampleVocabMin", "32").put("sampleVocabMax", -3)
                .put("sampleCandidates", JSONArray().put(JSONObject().put("inMask", true).put("readable", 1))),
            JSONObject().put("sampleVocabMin", "04").put("sampleVocabMax", 1.9)
                .put("sampleCandidates", JSONArray().put(JSONObject().put("inMask", true))),
            JSONObject(),
            JSONObject().put("sampleCandidates", JSONArray()),
            JSONObject().put("sampleCandidates", JSONObject()),
            JSONObject().put("sampleCandidates", JSONArray().put(7).put("x").put(JSONArray().put(JSONObject().put("inMask", true)))),
            JSONObject().put("sampleCandidates", JSONArray().put(JSONObject().put("inMask", true)).put(JSONObject().put("tokens", 1))),
            JSONObject().put("sampleCandidates", JSONArray().put(JSONObject().put("inMask", true)).put(7).put(JSONObject().put("tokens", 1))),
            JSONObject().put("sampleCandidates", JSONArray().put(JSONObject().put("inMask", JSONObject.NULL).put("readable", 3))))
        for (r in results) assertEquals("summary $r", oldSampleSummary(r), PrototypeCard.sampleSummary(r))
        assertEquals("", CoreNative.protoReportSampleSummary("not json"))
    }

    @Test fun longSampleMetaAndBlockMatchTheReplacedKotlinRules() {
        val long = JSONObject().put("prompt", "The ").put("text", "First Citizen:\nBefore we proceed")
            .put("tokens", 64).put("maskMin", 16).put("maskMax", 11262).put("inMask", true)
            .put("readable", 33).put("stoppedByBoundary", false).put("firstBoundaryStep", 4).put("ms", 2100.0)
        val samples = listOf(
            long,
            JSONObject(),
            JSONObject().put("tokens", 5).put("inMask", "TRUE").put("firstBoundaryStep", 0).put("readable", "9"),
            JSONObject().put("tokens", "64").put("maskMin", "04").put("maskMax", 2.9).put("inMask", JSONObject.NULL)
                .put("stoppedByBoundary", "TRUE").put("firstBoundaryStep", "-1"),
            JSONObject().put("tokens", 1).put("maskMin", -5).put("maskMax", Int.MAX_VALUE).put("firstBoundaryStep", Int.MIN_VALUE))
        for (c in samples) assertEquals("meta $c", oldLongSampleMeta(c), PrototypeCard.longSampleMeta(c))
        val results = listOf(
            JSONObject().put("longSample", JSONObject(long.toString())).put("longSampleMax", 64),
            JSONObject().put("longSample", JSONObject(long.toString())),
            JSONObject().put("longSample", JSONObject().put("tokens", 0).put("text", "x")),
            JSONObject().put("longSample", JSONObject().put("tokens", 0).put("text", "")),
            JSONObject().put("longSample", JSONObject().put("tokens", -3)),
            JSONObject().put("longSample", JSONObject().put("tokens", 1)).put("longSampleMax", 128),
            JSONObject().put("longSample", JSONObject().put("tokens", 1)).put("longSampleMax", "7"),
            JSONObject().put("longSample", JSONObject().put("tokens", 1)).put("longSampleMax", "x"),
            JSONObject().put("longSample", JSONObject().put("tokens", 2).put("prompt", "a\nb\rc").put("text", "t\n\nu")),
            JSONObject().put("longSample", JSONObject().put("tokens", 1).put("text", "x").put("firstBoundaryStep", -1)),
            JSONObject().put("longSample", JSONObject()),
            JSONObject().put("longSample", JSONObject.NULL),
            JSONObject().put("longSample", JSONArray().put(JSONObject().put("tokens", 1))),
            JSONObject())
        for (r in results) assertEquals("block $r", oldLongSampleBlock(r), PrototypeCard.longSampleBlock(r))
        assertEquals("", CoreNative.protoReportLongSampleBlock("not json"))
        assertEquals(oldLongSampleMeta(JSONObject()), CoreNative.protoReportLongSampleMeta("not json"))
    }

    @Test fun manualLineMatchesTheReplacedKotlinRule() {
        val old = JSONObject().put("ok", true).put("prompt", "The ").put("session", "loaded checkpoint proto_x")
            .put("text", "MIRAN").put("tokens", 3).put("readable", 5).put("inMask", true).put("stoppedByBoundary", true)
        val manuals = listOf(
            old,
            JSONObject(old.toString()).put("stoppedByBoundary", false).put("tokens", 64)
                .put("stopAtBoundary", false).put("firstBoundaryStep", 6),
            JSONObject(old.toString()).put("stopAtBoundary", true).put("firstBoundaryStep", 3),
            JSONObject().put("stopAtBoundary", true).put("firstBoundaryStep", -1),
            JSONObject().put("stopAtBoundary", JSONObject.NULL).put("firstBoundaryStep", JSONObject.NULL),
            JSONObject().put("stopAtBoundary", "false").put("firstBoundaryStep", 0),
            JSONObject().put("prompt", "The\nA").put("session", "s\nx").put("text", "T\nB").put("tokens", "64")
                .put("readable", "5").put("inMask", "TRUE").put("stoppedByBoundary", 1),
            JSONObject().put("tokens", -4).put("readable", 2.9).put("firstBoundaryStep", "12"),
            JSONObject())
        for (m in manuals) assertEquals("manual $m", oldManualLine(m), PrototypeCard.manualLine(m))
        assertEquals(oldManualLine(JSONObject()), CoreNative.protoReportManualLine("not json"))
    }

    @Test fun specSummaryAndCheckRowsMatchTheReplacedKotlinRules() {
        val specs = listOf(
            JSONObject().put("vocab", 11262).put("hidden", 512).put("heads", 8).put("headDim", 64)
                .put("components", JSONArray()
                    .put(JSONObject().put("name", "total").put("actual", 256000000L).put("target", 256000000L))
                    .put(JSONObject().put("name", "engram").put("actual", 64000000L).put("target", 64000000L))
                    .put(JSONObject().put("name", "weights").put("actual", 1).put("target", 2))),
            JSONObject().put("components", JSONArray()
                .put(JSONObject().put("name", "a_very_long_component_name").put("actual", 0).put("target", 0))
                .put(JSONObject().put("actual", 1).put("target", 0))
                .put(JSONObject().put("name", 5).put("actual", -1234).put("target", "1234567"))
                .put(JSONObject().put("name", "😀").put("actual", Long.MIN_VALUE).put("target", Long.MAX_VALUE))),
            JSONObject().put("vocab", "11262").put("hidden", 1.9).put("heads", "1e2").put("headDim", "x"),
            JSONObject(),
            JSONObject().put("vocab", -1).put("hidden", 11262).put("heads", 256000000).put("headDim", 64),
            JSONObject().put("components", JSONArray().put(JSONObject().put("name", "x").put("actual", "04").put("target", 1.9))))
        for (s in specs) assertEquals("spec $s", oldSpecSummary(s), PrototypeReport.specSummary(s))
        assertEquals("vocab 0 · hidden 0 · heads 0×0", CoreNative.protoReportSpecSummary("not json"))
        // A non-object component is skipped in the core (the old getJSONObject(i) threw).
        val mixed = PrototypeReport.specSummary(JSONObject().put("components", JSONArray().put(7)
            .put(JSONObject().put("name", "x").put("actual", 1).put("target", 1)).put(JSONObject.NULL)))
        assertTrue(mixed, mixed.endsWith("\nvocab 0 · hidden 0 · heads 0×0") && mixed.contains("x "))
        assertEquals(1, mixed.split("\n").size - 1)
        val results = listOf(
            JSONObject().put("checks", JSONArray()
                .put(JSONObject().put("name", "training").put("ok", true).put("detail", "32 / 32 chunks"))
                .put(JSONObject().put("name", "unseen").put("ok", false).put("detail", "n/a"))
                .put(7).put("x")
                .put(JSONObject().put("name", "x").put("ok", "TRUE"))
                .put(JSONObject().put("detail", 5))
                .put(JSONObject().put("name", JSONObject.NULL).put("ok", 1).put("detail", JSONObject.NULL))
                .put(JSONObject(JSONObject().put("name", "n").put("ok", JSONObject.NULL).put("detail", "d").toString()))),
            JSONObject(),
            JSONObject().put("checks", JSONObject()),
            JSONObject().put("checks", JSONArray().put(1).put("x").put(JSONObject.NULL).put(JSONArray())),
            JSONObject().put("checks", JSONArray()))
        for (r in results) assertEquals("checks $r", oldCheckRows(r), PrototypeCard.checkRows(r))
        assertEquals(0, CoreNative.protoReportCheckRows("not json").size)
        assertEquals(listOf("a", "1", "d", "b", "0", "e"), CoreNative.protoReportCheckRows(
            JSONObject().put("checks", JSONArray()
                .put(JSONObject().put("name", "a").put("ok", true).put("detail", "d"))
                .put(JSONObject().put("name", "b").put("ok", false).put("detail", "e"))).toString()).toList())
    }
}
