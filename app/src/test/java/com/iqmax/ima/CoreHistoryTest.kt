package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Host JVM tests for the run-history rules in the Rust core (`appcore/src/protohistory.rs`,
 * v1.49.8, migration step 4h): `CoreNative.historyEntry`, `historyAppend` and `historySeed`
 * against the replaced org.json code of the old `PrototypeStore.historyEntry` (removed in
 * v1.49.9; the tests call `CoreNative.historyEntry` directly), `appendHistory` and the
 * `loadHistory` seeding, kept here as the reference (`refEntry`, `refSeed`). Pure Kotlin plus the
 * host Rust library; no Android calls.
 */
class CoreHistoryTest {
    private val ints = listOf("budgetChunks", "vocabLossMask", "probeTokens")
    private val longs = listOf("time", "resumedTokens", "trainedTokens", "probeStartToken")
    private val doubles = listOf("loss", "lossNext", "top1Acc", "tokensPerSec", "evalNll", "probeBeforeNll", "probeAfterNll")
    private val strings = listOf("startWeights", "resumedFrom", "checkpoint")

    /** The replaced Kotlin `PrototypeStore.historyEntry` with org.json readers (reference; the 13
     * fields, plus the four held-out probe fields since v1.49.25). */
    private fun refEntry(r: JSONObject, fallback: Long): JSONObject = JSONObject()
        .put("time", r.optLong("finishedAt", fallback))
        .put("budgetChunks", r.optInt("budgetChunks", 0))
        .put("startWeights", r.optString("startWeights")).put("resumedFrom", r.optString("resumedFrom"))
        .put("resumedTokens", r.optLong("resumedTokens", 0))
        .put("trainedTokens", r.optLong("trainedTokens", 0))
        .put("loss", r.optDouble("loss", -1.0)).put("lossNext", r.optDouble("lossNext", -1.0))
        .put("top1Acc", r.optDouble("top1Acc", -1.0)).put("tokensPerSec", r.optDouble("tokensPerSec", 0.0))
        .put("evalNll", r.optDouble("evalNll", -1.0))
        .put("probeBeforeNll", r.optDouble("probeBeforeNll", -1.0)).put("probeAfterNll", r.optDouble("probeAfterNll", -1.0))
        .put("probeTokens", r.optInt("probeTokens", 0)).put("probeStartToken", r.optLong("probeStartToken", -1L))
        .put("vocabLossMask", r.optInt("vocabLossMask", 0))
        .put("checkpoint", r.optString("checkpoint"))

    private fun keys(o: JSONObject): Set<String> {
        val a = o.names() ?: return emptySet()
        return (0 until a.length()).map { a.getString(it) }.toSet()
    }

    private fun assertSameEntry(want: JSONObject, got: JSONObject, what: String) {
        assertEquals(what, keys(want), keys(got))
        for (k in ints) assertEquals("$what $k", want.getInt(k), got.getInt(k))
        for (k in longs) assertEquals("$what $k", want.getLong(k), got.getLong(k))
        for (k in doubles) assertEquals("$what $k", want.getDouble(k).toRawBits(), got.getDouble(k).toRawBits())
        for (k in strings) assertEquals("$what $k", want.getString(k), got.getString(k))
    }

    /**
     * Compares the core entry of [r] (fallback [fallback]) with the org.json reference; when the
     * reference refuses the result (non-finite number) the core must return null too.
     */
    private fun sameOn(r: JSONObject, fallback: Long) {
        val want = try { refEntry(r, fallback) } catch (e: JSONException) { null }
        val got = CoreNative.historyEntry(r.toString(), fallback)?.let { JSONObject(it) }
        if (want == null) {
            assertNull("org.json refused; the core must too", got)
        } else {
            assertTrue("core returned null for $r", got != null)
            assertSameEntry(want, got!!, r.toString())
        }
    }

    @Test fun entryMatchesOrgJsonOnATypicalResult() {
        val r = JSONObject().put("status", "ready").put("time", 100L).put("finishedAt", 1404L).put("budgetChunks", 32)
            .put("startWeights", "checkpoint").put("resumedFrom", "proto_1225_110754").put("resumedTokens", 512)
            .put("trainedTokens", 512).put("loss", 18.719).put("lossNext", 12.041).put("top1Acc", 0.021)
            .put("tokensPerSec", 2.39).put("evalNll", 12.344).put("vocabLossMask", 11262)
            .put("probeStartToken", 1024L).put("probeTokens", 128).put("probeBeforeNll", 9.282).put("probeAfterNll", 9.191)
            .put("checkpoint", "proto_1225_140008").put("samples", JSONArray().put("x"))
        sameOn(r, 9999L)
        // The core keeps exactly the 17 entry fields (13 + the four probe fields since v1.49.25).
        val e = JSONObject(CoreNative.historyEntry(r.toString(), 9999L)!!)
        assertEquals(17, e.length())
        assertEquals(1024L, e.getLong("probeStartToken"))
        assertEquals(128, e.getInt("probeTokens"))
        assertEquals(9.282, e.getDouble("probeBeforeNll"), 0.0)
        assertEquals(9.191, e.getDouble("probeAfterNll"), 0.0)
        // A result without probe fields (saved before v1.49.24/25) gets the defaults: no probe.
        val old = JSONObject(CoreNative.historyEntry(JSONObject().put("budgetChunks", 32).toString(), 1L)!!)
        assertEquals(-1L, old.getLong("probeStartToken"))
        assertEquals(0, old.getInt("probeTokens"))
        assertEquals(-1.0, old.getDouble("probeBeforeNll"), 0.0)
        assertEquals(-1.0, old.getDouble("probeAfterNll"), 0.0)
        assertFalse(e.has("status"))
        assertFalse(e.has("samples"))
        // No finishedAt: the caller's fallback is the time.
        sameOn(JSONObject().put("budgetChunks", 64).put("loss", 9.5), 4321L)
        sameOn(JSONObject(), 1000L)
        // Result text that is not an object counts as an empty result.
        val invalid = JSONObject(CoreNative.historyEntry("not json", 7L) ?: "")
        assertSameEntry(JSONObject(CoreNative.historyEntry("{}", 7L)!!), invalid, "invalid text")
        assertSameEntry(JSONObject(CoreNative.historyEntry("[1,2]", 7L)!!), invalid, "array text")
    }

    @Test fun entryMatchesOrgJsonOnEveryFieldType() {
        // Strings that org.json reads as numbers, booleans, arrays, objects, nulls.
        val r = JSONObject()
            .put("budgetChunks", "128").put("resumedTokens", "512").put("trainedTokens", 1.5)
            .put("loss", "18.7").put("lossNext", true).put("top1Acc", JSONArray().put(1))
            .put("tokensPerSec", JSONObject().put("a", 1)).put("evalNll", JSONObject.NULL)
            .put("vocabLossMask", "11262").put("startWeights", 5).put("resumedFrom", true)
            .put("checkpoint", JSONObject.NULL).put("finishedAt", "77")
        sameOn(r, 1L)
        // org.json optString of a single-key object is its JSON text; the core writes sorted keys.
        sameOn(JSONObject().put("startWeights", JSONObject().put("a", 1)), 1L)
        // A finishedAt that is not a number falls back to the caller's time, not to the saved time.
        sameOn(JSONObject().put("finishedAt", "x").put("time", 42L), 7L)
        sameOn(JSONObject().put("finishedAt", 1.9), 7L)
        // Odd doubles, kept as Double values.
        val b = JSONObject().put("loss", -0.0).put("tokensPerSec", 1e-7).put("top1Acc", 0.30000000000000004)
            .put("evalNll", 1.0E20).put("lossNext", 123456789.123)
        sameOn(b, 5L)
        // Numbers parsed from text (BigDecimal in org.json, number text in the core): the same.
        sameOn(JSONObject("""{"trainedTokens":1e30,"budgetChunks":1e10,"loss":1e-400,"resumedTokens":9223372036854775808}"""), 5L)
        sameOn(JSONObject("""{"trainedTokens":16.9,"budgetChunks":"1e2","resumedTokens":" 5","loss":"18.7 "}"""), 5L)
        // The probe fields follow the same readers: numeric strings read, booleans/arrays/objects fall back.
        sameOn(JSONObject().put("probeStartToken", "1024").put("probeTokens", "128").put("probeBeforeNll", "9.282 ")
            .put("probeAfterNll", 9), 5L)
        sameOn(JSONObject().put("probeStartToken", 1024.9).put("probeTokens", true).put("probeBeforeNll", JSONArray())
            .put("probeAfterNll", JSONObject()), 5L)
    }

    @Test fun doubleStringsMatchOrgJson() {
        // Every form of org.json stringToNumber that the core implements: decimal notation with
        // BigDecimal and Double.valueOf fallbacks, integer notation with the leading-zero rule.
        val forms = listOf("18.7", "18.719", "0.021", "2.39", "12.344", "-1", "0", "-0", "-0.0", "5.", "1.e2", "-.5",
            "01e1", "1e+2", "1E+2", "1e-7", "18.7 ", "18.7\t", "18.7d", "18.7f", "18.7D", "18.7e1d", "18.7dd", "1e2",
            "1e400", "-1e400", "1e-400", "1e2147483647", "1e2147483648", "1e2147483649", "1e-2147483647",
            "1e-2147483648", "1e999999999999", "1e-999999999999", "04", "04.5", " 18.7", "+5.5", ".5", "NaN",
            "Infinity", "-Infinity", "inf", "", "-", "9223372036854775808", "-9223372036854775808",
            "123456789012345678901234567890123456789012345678901234567890", "\u0661\u0662", "1,5", "0x10",
            "1_0", "1e", "1e+", "1.2.3", "true", "null", "123456789012345678901234567890", "-0 ", "-0.0 ", "-00", "-00.0")
        var compared = 0
        for (f in forms) {
            val r = JSONObject().put("loss", f)
            sameOn(r, 0L)
            compared++
        }
        assertEquals(62, compared)
    }

    @Test fun hexFloatStringsAreTheDocumentedDifference() {
        // org.json reads a hexadecimal float through Java Double.valueOf; the core falls back.
        for ((f, want) in listOf("0x1.8p1" to 3.0, "0x1.8p1d" to 3.0, "-0x1.8p1" to -3.0)) {
            assertEquals(want, refEntry(JSONObject().put("loss", f), 0L).getDouble("loss"), 0.0)
            val got = JSONObject(CoreNative.historyEntry(JSONObject().put("loss", f).toString(), 0L)!!)
            assertEquals("loss of string [$f]", -1.0, got.getDouble("loss"), 0.0)
        }
    }

    @Test fun nonFiniteNumbersAreRefusedLikeOrgJson() {
        // 1e400 parses into a BigDecimal in org.json; optDouble gives Infinity and put throws.
        for (text in listOf("""{"loss":1e400}""", """{"loss":"1e400"}""", """{"loss":"-1e400"}""",
            """{"tokensPerSec":"1e2147483648"}""", """{"probeBeforeNll":1e400}""", """{"probeAfterNll":"-1e400"}""")) {
            val r = JSONObject(text)
            assertNull("core entry for $text", CoreNative.historyEntry(r.toString(), 1L))
            assertNull("core append for $text", CoreNative.historyAppend("[]", r.toString(), 1L))
            var threw = false
            try { refEntry(r, 1L) } catch (e: JSONException) { threw = true }
            assertTrue("org.json must throw for $text", threw)
            sameOn(r, 1L)
        }
        // A string that only Java Double.valueOf overflows is a plain fallback, not a refusal.
        val ok = JSONObject(CoreNative.historyEntry(JSONObject().put("loss", "1e999999999999").toString(), 1L)!!)
        assertEquals(-1.0, ok.getDouble("loss"), 0.0)
        assertEquals(-1.0, refEntry(JSONObject().put("loss", "1e999999999999"), 1L).getDouble("loss"), 0.0)
        assertNull(CoreNative.historySeed(JSONObject("""{"status":"ready","loss":1e400}""").toString()))
    }

    @Test fun appendMatchesTheOldArrayRule() {
        // Old rule: new entry (time = optLong("finishedAt", now)) first, then up to 31 old entries (v1.49.26; 11 before).
        val old = JSONArray()
        for (i in 1..33) old.put(JSONObject().put("time", i.toLong()).put("budgetChunks", 32).put("trainedTokens", i * 10))
        val r = JSONObject().put("status", "ready").put("finishedAt", 99L).put("budgetChunks", 32).put("trainedTokens", 512)
        val now = 5000L
        val want = JSONArray().put(refEntry(r, now))
        for (i in 0 until minOf(old.length(), 31)) want.put(old.get(i))
        val got = JSONArray(CoreNative.historyAppend(old.toString(), r.toString(), now)!!)
        assertEquals(32, got.length())
        assertSameEntry(want.getJSONObject(0), got.getJSONObject(0), "new entry")
        assertEquals(310L, got.getJSONObject(31).getLong("trainedTokens"))
        for (i in 1 until 32) {
            assertEquals(want.getJSONObject(i).getLong("time"), got.getJSONObject(i).getLong("time"))
            assertEquals(want.getJSONObject(i).getLong("trainedTokens"), got.getJSONObject(i).getLong("trainedTokens"))
        }
        // No finishedAt: now is the time; empty old array; old text that is not an array; non-object entries.
        val single = JSONArray(CoreNative.historyAppend("[]", JSONObject().put("budgetChunks", 128).toString(), 7000L)!!)
        assertEquals(1, single.length())
        assertEquals(7000L, single.getJSONObject(0).getLong("time"))
        assertEquals(128, single.getJSONObject(0).getInt("budgetChunks"))
        assertEquals(1, JSONArray(CoreNative.historyAppend("{not an array", "{}", 5L)!!).length())
        assertEquals(1, JSONArray(CoreNative.historyAppend("""{"a":1}""", "{}", 5L)!!).length())
        val mixed = JSONArray(CoreNative.historyAppend("""[1,"x",null,{"time":2}]""", "{}", 5L)!!)
        assertEquals(5, mixed.length())
        assertEquals(1, mixed.getInt(1))
        assertEquals("x", mixed.getString(2))
        assertTrue(mixed.isNull(3))
        assertEquals(2L, mixed.getJSONObject(4).getLong("time"))
    }

    @Test fun seedMatchesTheOldSeedRule() {
        fun refSeed(r: JSONObject): JSONArray? =
            if (r.optString("status") == "ready") JSONArray().put(refEntry(r, r.optLong("time", 0L))) else null
        val cases = listOf(
            JSONObject().put("status", "ready").put("finishedAt", 555L).put("budgetChunks", 32).put("trainedTokens", 512)
                .put("loss", 18.7).put("checkpoint", "proto_x"),
            JSONObject().put("status", "ready").put("time", 42L).put("budgetChunks", 32),
            JSONObject().put("status", "ready"),
            JSONObject().put("status", "ready").put("finishedAt", "x").put("time", 42L),
            JSONObject().put("status", "error").put("time", 1L),
            JSONObject().put("status", "running").put("time", 1L),
            JSONObject().put("status", "stopped").put("time", 1L),
            JSONObject().put("status", "interrupted").put("time", 1L),
            JSONObject().put("time", 1L),
            JSONObject().put("status", "READY").put("time", 1L),
            JSONObject().put("status", 5).put("time", 1L)
        )
        for (r in cases) {
            val want = refSeed(r)
            val got = CoreNative.historySeed(r.toString())?.let { JSONArray(it) }
            if (want == null) {
                assertNull("seed for $r", got)
            } else {
                assertTrue("seed missing for $r", got != null)
                assertEquals(1, got!!.length())
                assertSameEntry(want.getJSONObject(0), got.getJSONObject(0), "seed $r")
            }
        }
        assertNull(CoreNative.historySeed("[1,2]"))
        assertNull(CoreNative.historySeed("not json"))
    }

    @Test fun storeHistoryGoesThroughTheCore() {
        val dir: File = Files.createTempDirectory("ima_hist_").toFile()
        try {
            val r = JSONObject("""{"status":"ready","finishedAt":555,"budgetChunks":32,"trainedTokens":512,"loss":18.7,"checkpoint":"proto_x"}""")
            PrototypeStore.persist(dir, r)
            val seeded = PrototypeStore.loadHistory(dir)
            assertEquals(1, seeded.length())
            assertEquals(555L, seeded.getJSONObject(0).getLong("time"))
            assertFalse(File(dir, "prototype_history.json").exists())
            // The next run seeds the history file once; append keeps the new run first.
            val before = PrototypeStore.historyBeforeRun(dir)
            assertEquals(1, before.length())
            val out = JSONObject("""{"status":"ready","finishedAt":999,"budgetChunks":32,"trainedTokens":512,"loss":17.5,"checkpoint":"proto_y"}""")
            PrototypeStore.appendHistory(dir, before, out)
            val after = PrototypeStore.loadHistory(dir)
            assertEquals(2, after.length())
            assertEquals(999L, after.getJSONObject(0).getLong("time"))
            assertEquals("proto_y", after.getJSONObject(0).getString("checkpoint"))
            assertEquals(17.5, after.getJSONObject(0).getDouble("loss"), 0.0)
            assertEquals(555L, after.getJSONObject(1).getLong("time"))
            assertEquals("proto_x", after.getJSONObject(1).getString("checkpoint"))
            // The history file is the array text.
            assertEquals(2, JSONArray(File(dir, "prototype_history.json").readText()).length())
            // A non-finite number in the result throws JSONException, like the old JSONObject.put.
            var threw = false
            try { PrototypeStore.appendHistory(dir, before, JSONObject("""{"loss":1e400}""")) } catch (e: JSONException) { threw = true }
            assertTrue(threw)
        } finally {
            dir.walkBottomUp().forEach { it.delete() }
        }
    }

    /**
     * v1.49.41: CSV export of the run history for the Dashboard "Export history (CSV)" button.
     * `PrototypeHistoryText.csvText` passes the stored array text to `CoreNative.historyCsv`
     * (Rust `protohistory::csv`): the header line, then one row per object entry (newest first,
     * 17 columns, empty cells for not-measured values); "" when no entry is stored or the text
     * holds no object entry.
     */
    @Test
    fun historyCsvTextHasTheHeaderAndOneRowPerRun() {
        val header = "time_ms,budget_chunks,start_weights,resumed_from,resumed_tokens,trained_tokens,loss,loss_next,top1_acc,tokens_per_sec,eval_nll,vocab_loss_mask,checkpoint,probe_before_nll,probe_after_nll,probe_tokens,probe_start_token"
        val full = JSONObject("""{"status":"ready","finishedAt":1404,"budgetChunks":32,"startWeights":"checkpoint","resumedFrom":"proto_1225_110754","resumedTokens":512,"trainedTokens":512,"loss":18.719,"lossNext":12.041,"top1Acc":0.021,"tokensPerSec":2.39,"evalNll":12.344,"vocabLossMask":11262,"checkpoint":"proto_1225_140008","probeBeforeNll":9.282,"probeAfterNll":9.191,"probeTokens":128,"probeStartToken":1024}""")
        val one = CoreNative.historyAppend("[]", full.toString(), 0L)!!
        val two = CoreNative.historyAppend(one, """{"status":"ready","budgetChunks":128}""", 7000L)!!
        val csv = PrototypeHistoryText.csvText(JSONArray(two))
        assertTrue(csv.endsWith("\n"))
        val lines = csv.trimEnd('\n').split('\n')
        assertEquals(3, lines.size)
        assertEquals(header, lines[0])
        assertEquals(17, lines[0].split(',').size)
        assertEquals(listOf("7000", "128", "", "", "0", "0", "", "", "", "0", "", "0", "", "", "", "", "").joinToString(","), lines[1])
        assertEquals(listOf("1404", "32", "checkpoint", "proto_1225_110754", "512", "512", "18.719", "12.041", "0.021", "2.39", "12.344", "11262", "proto_1225_140008", "9.282", "9.191", "128", "1024").joinToString(","), lines[2])
    }

    @Test
    fun historyCsvTextIsEmptyWithoutAnObjectEntry() {
        val header = CoreNative.historyCsv("not json")
        assertEquals(17, header.trimEnd('\n').split(',').size)
        assertEquals("", PrototypeHistoryText.csvText(JSONArray("[]")))
        assertEquals("", PrototypeHistoryText.csvText(JSONArray("""[1,"x",null,[]]""")))
        // One object entry among non-objects is exported alone; zero values are kept, not empty.
        val csv = PrototypeHistoryText.csvText(JSONArray("""[1,{"time":1,"loss":0,"top1Acc":0,"evalNll":0,"probeTokens":0,"probeStartToken":-1},null]"""))
        val lines = csv.trimEnd('\n').split('\n')
        assertEquals(2, lines.size)
        assertEquals(header.trimEnd('\n'), lines[0])
        assertEquals(listOf("1", "0", "", "", "0", "0", "0", "", "0", "0", "0", "0", "", "", "", "", "").joinToString(","), lines[1])
    }

    @Test
    fun historyCsvQuotesTextCellsAndUsesTheHistoryReaders() {
        // Text cells with a comma or a quote are RFC 4180 quoted; string numbers follow the
        // org.json readers of the history rows (a non-number string gives an empty cell).
        val csv = PrototypeHistoryText.csvText(JSONArray("""[{"time":"55","resumedFrom":"a,b","loss":"12.5","lossNext":"x","top1Acc":true,"evalNll":0,"checkpoint":"my \"run\", 1","probeTokens":64,"probeStartToken":"8"}]"""))
        val lines = csv.trimEnd('\n').split('\n')
        assertEquals(2, lines.size)
        assertEquals(listOf("55", "0", "", "\"a,b\"", "0", "0", "12.5", "", "", "0", "0", "0", "\"my \"\"run\"\", 1\"", "", "", "64", "8").joinToString(","), lines[1])
        // A checkpoint with a newline stays one quoted cell; the dialog text shows it as stored.
        val multi = PrototypeHistoryText.csvText(JSONArray("""[{"time":2,"checkpoint":"a\nb"}]"""))
        assertTrue(multi.contains("\"a\nb\""))
    }

    /**
     * v1.49.43: CSV import of the run history (`CoreNative.historyImportCsv`, Rust
     * `protohistory::import_csv`; `PrototypeHistoryText.importCsv`). An exported CSV text
     * imports back to the same 17-field entries, exports to the same CSV text again, and a bad
     * file gives the core's reason text.
     */
    @Test
    fun importCsvRoundTripsTheExportedText() {
        val full = JSONObject("""{"status":"ready","finishedAt":1404,"budgetChunks":32,"startWeights":"checkpoint","resumedFrom":"proto_1225_110754","resumedTokens":512,"trainedTokens":512,"loss":18.719,"lossNext":12.041,"top1Acc":0.021,"tokensPerSec":2.39,"evalNll":12.344,"vocabLossMask":11262,"checkpoint":"proto_1225_140008","probeBeforeNll":9.282,"probeAfterNll":9.191,"probeTokens":128,"probeStartToken":1024}""")
        val tricky = JSONObject("""{"status":"ready","finishedAt":1700000000123,"budgetChunks":128,"startWeights":"checkpoint","resumedFrom":"a,b","resumedTokens":1024,"trainedTokens":2048,"loss":0,"lossNext":0,"top1Acc":0,"tokensPerSec":1e-7,"evalNll":0,"vocabLossMask":11262,"checkpoint":"my \"run\", 1\nline two","probeBeforeNll":0,"probeAfterNll":0,"probeTokens":1,"probeStartToken":0}""")
        var h = CoreNative.historyAppend("[]", full.toString(), 0L)!!
        h = CoreNative.historyAppend(h, tricky.toString(), 0L)!!
        h = CoreNative.historyAppend(h, """{"status":"ready","budgetChunks":128}""", 7000L)!!
        val arr = JSONArray(h)
        val csv = PrototypeHistoryText.csvText(arr)
        val imp = PrototypeHistoryText.importCsv(csv)
        assertEquals("", imp.error)
        val back = imp.history!!
        assertEquals(arr.length(), back.length())
        for (i in 0 until arr.length()) assertSameEntry(arr.getJSONObject(i), back.getJSONObject(i), "row $i")
        // The imported history exports to the same CSV text again.
        assertEquals(csv, PrototypeHistoryText.csvText(back))
        // Rows keep the stored order: the minimal run (time 7000) first, then the tricky run, then the full one.
        assertEquals(7000L, back.getJSONObject(0).getLong("time"))
        assertEquals(-1.0, back.getJSONObject(0).getDouble("loss"), 0.0)
        assertEquals("my \"run\", 1\nline two", back.getJSONObject(1).getString("checkpoint"))
        assertEquals(0.0, back.getJSONObject(1).getDouble("loss"), 0.0)
        assertEquals(128, back.getJSONObject(1).getInt("budgetChunks"))
        assertEquals(1404L, back.getJSONObject(2).getLong("time"))
        assertEquals(18.719, back.getJSONObject(2).getDouble("loss"), 0.0)
        // The raw core result: a 2-element array, "ok" and the history array JSON text.
        val raw = CoreNative.historyImportCsv(csv)!!
        assertEquals(2, raw.size)
        assertEquals("ok", raw[0])
        assertEquals(3, JSONArray(raw[1]).length())
    }

    @Test
    fun importCsvRejectsBadFilesWithTheReason() {
        val header = "time_ms,budget_chunks,start_weights,resumed_from,resumed_tokens,trained_tokens,loss,loss_next,top1_acc,tokens_per_sec,eval_nll,vocab_loss_mask,checkpoint,probe_before_nll,probe_after_nll,probe_tokens,probe_start_token"
        val row = "1,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71408,9.01485,11262,proto_a,10.0393,9.01485,128,512"
        fun bad(t: String): String {
            val imp = PrototypeHistoryText.importCsv(t)
            assertNull("no history for a bad file", imp.history)
            return imp.error
        }
        assertEquals("The file is empty", bad(""))
        assertEquals("The first row is not the run-history CSV header (17 columns, time_ms first)", bad("time_ms,loss\n1,2\n"))
        assertEquals("The file holds no runs", bad("$header\n"))
        assertEquals("Run 1: 3 fields found, 17 are needed", bad("$header\n1,2,3\n"))
        assertEquals("Run 2: loss \"x\" is not a number", bad("$header\n$row\n" + row.replace("15.3133", "x") + "\n"))
        assertEquals("Run 1: loss cannot be negative", bad("$header\n" + row.replaceFirst(",15.3133,", ",-1,") + "\n"))
        // Whole-number cells are 0 or more since v1.49.44: a negative counter is a bad row.
        assertEquals("Run 1: budget_chunks cannot be negative", bad("$header\n" + row.replaceFirst(",32,", ",-32,") + "\n"))
        assertEquals("Run 1: time_ms cannot be negative", bad("$header\n" + row.replaceFirst("1,32,", "-1,32,") + "\n"))
        assertEquals("Run 1: probe_start_token cannot be negative", bad("$header\n" + row.dropLast(3) + "-512\n"))
        assertEquals("The file holds 33 runs; the run history keeps at most 32", bad("$header\n" + (1..33).joinToString("\n") { row } + "\n"))
        // The error through the raw core call is an array of 2 strings: "error" and the reason.
        val raw = CoreNative.historyImportCsv("nope")!!
        assertEquals("error", raw[0])
        assertEquals("The first row is not the run-history CSV header (17 columns, time_ms first)", raw[1])
        // CRLF line ends, a byte-order mark and spaces around numbers are accepted.
        val crlf = "\uFEFF" + header + "\r\n" + row.replace(",32,", ", 32 ,") + "\r\n"
        val ok = PrototypeHistoryText.importCsv(crlf)
        assertEquals("", ok.error)
        assertEquals(32, ok.history!!.getJSONObject(0).getInt("budgetChunks"))
    }

    /**
     * v1.49.43: `PrototypeStore.replaceHistory` writes the imported array over the stored history
     * (the import's confirm step) and the history file then exports the imported rows again.
     */
    @Test
    fun replaceHistoryWritesTheImportedArray() {
        val dir: File = Files.createTempDirectory("ima_hist_imp_").toFile()
        try {
            val r1 = JSONObject("""{"status":"ready","finishedAt":555,"budgetChunks":32,"trainedTokens":512,"loss":18.7,"checkpoint":"proto_x"}""")
            val r2 = JSONObject("""{"status":"ready","finishedAt":999,"budgetChunks":32,"trainedTokens":512,"loss":17.5,"checkpoint":"proto_y"}""")
            var h = CoreNative.historyAppend("[]", r1.toString(), 0L)!!
            h = CoreNative.historyAppend(h, r2.toString(), 0L)!!
            // No saved result and no history file yet: nothing is stored, nothing is seeded.
            val before = PrototypeStore.loadHistory(dir)
            assertEquals(0, before.length())
            assertFalse(File(dir, "prototype_history.json").exists())
            val imported = PrototypeHistoryText.importCsv(PrototypeHistoryText.csvText(JSONArray(h))).history!!
            assertTrue(PrototypeStore.replaceHistory(dir, imported))
            val after = PrototypeStore.loadHistory(dir)
            assertEquals(2, after.length())
            assertEquals("proto_y", after.getJSONObject(0).getString("checkpoint"))
            assertEquals(999L, after.getJSONObject(0).getLong("time"))
            assertEquals("proto_x", after.getJSONObject(1).getString("checkpoint"))
            assertEquals(PrototypeHistoryText.csvText(JSONArray(h)), PrototypeHistoryText.csvText(after))
            // A new run appends on top of the imported rows (newest first, the imported rows stay).
            PrototypeStore.appendHistory(dir, after, JSONObject("""{"status":"ready","finishedAt":1500,"budgetChunks":32,"loss":16.25,"checkpoint":"proto_z"}"""))
            val three = PrototypeStore.loadHistory(dir)
            assertEquals(3, three.length())
            assertEquals("proto_z", three.getJSONObject(0).getString("checkpoint"))
            assertEquals("proto_y", three.getJSONObject(1).getString("checkpoint"))
        } finally {
            dir.walkBottomUp().forEach { it.delete() }
        }
    }

    /**
     * v1.50.0: `PrototypeHistoryText.merge` / `CoreNative.historyMerge` (`protohistory::merge_json`):
     * the stored runs stay, an imported run already stored is skipped, the result is newest
     * first, and a second merge of the same file adds nothing.
     */
    @Test
    fun mergeAddsImportedRunsNewestFirstWithoutDuplicates() {
        val r1 = JSONObject("""{"status":"ready","finishedAt":555,"budgetChunks":32,"trainedTokens":512,"loss":18.7,"checkpoint":"proto_x"}""")
        val r2 = JSONObject("""{"status":"ready","finishedAt":999,"budgetChunks":32,"trainedTokens":512,"loss":17.5,"checkpoint":"proto_y"}""")
        val r3 = JSONObject("""{"status":"ready","finishedAt":1500,"budgetChunks":32,"trainedTokens":512,"loss":16.25,"checkpoint":"proto_z"}""")
        val stored = JSONArray(CoreNative.historyAppend(CoreNative.historyAppend("[]", r1.toString(), 0L)!!, r2.toString(), 0L)!!)
        var h = CoreNative.historyAppend("[]", r3.toString(), 0L)!!
        h = CoreNative.historyAppend(h, r2.toString(), 0L)!!
        h = CoreNative.historyAppend(h, r1.toString(), 0L)!!
        val imported = PrototypeHistoryText.importCsv(PrototypeHistoryText.csvText(JSONArray(h))).history!!
        val m = PrototypeHistoryText.merge(stored, imported)
        assertEquals(1, m.added)
        val merged = m.history!!
        assertEquals(3, merged.length())
        assertEquals(listOf("proto_z", "proto_y", "proto_x"), (0 until 3).map { merged.getJSONObject(it).getString("checkpoint") })
        assertEquals(listOf(1500L, 999L, 555L), (0 until 3).map { merged.getJSONObject(it).getLong("time") })
        // The stored runs (proto_y time 999, proto_x time 555) stay as they were, not the imported copies.
        for (i in 0 until stored.length()) {
            val s = stored.getJSONObject(i)
            val at = (0 until merged.length()).first { merged.getJSONObject(it).getLong("time") == s.getLong("time") }
            assertSameEntry(s, merged.getJSONObject(at), "stored ${s.getString("checkpoint")}")
        }
        // Raw core result: a 2-element array, the merged array JSON text and the added count text.
        val raw = CoreNative.historyMerge(stored.toString(), imported.toString())!!
        assertEquals(2, raw.size)
        assertEquals("1", raw[1])
        assertEquals(3, JSONArray(raw[0]).length())
        // Merging the same file again adds nothing and keeps the same CSV text.
        val again = PrototypeHistoryText.merge(merged, imported)
        assertEquals(0, again.added)
        assertEquals(PrototypeHistoryText.csvText(merged), PrototypeHistoryText.csvText(again.history!!))
        // Invalid texts count as empty in the core.
        val none = CoreNative.historyMerge("nope", "{}")!!
        assertEquals("[]", none[0])
        assertEquals("0", none[1])
    }

    /**
     * v1.50.0: the merged history keeps at most 32 runs (newest first by time): imported runs
     * newer than the stored ones enter and push out the oldest, an imported run older than 32
     * newer runs is dropped and counts as not added.
     */
    @Test
    fun mergeCapsAtThirtyTwoAndReportsNoNewRunsForOlderRows() {
        var h = "[]"
        for (t in 100L..131L) {
            val r = JSONObject("""{"status":"ready","finishedAt":$t,"budgetChunks":32,"trainedTokens":512,"loss":17.0,"checkpoint":"s$t"}""")
            h = CoreNative.historyAppend(h, r.toString(), 0L)!!
        }
        val stored = JSONArray(h)
        assertEquals(32, stored.length())
        assertEquals(131L, stored.getJSONObject(0).getLong("time"))
        val older = JSONArray(CoreNative.historyAppend("[]", JSONObject("""{"status":"ready","finishedAt":50,"budgetChunks":32,"trainedTokens":512,"loss":17.0,"checkpoint":"older"}""").toString(), 0L)!!)
        val capped = PrototypeHistoryText.merge(stored, older)
        assertEquals(0, capped.added)
        assertEquals(32, capped.history!!.length())
        assertEquals(PrototypeHistoryText.csvText(stored), PrototypeHistoryText.csvText(capped.history!!))
        val newer = JSONArray(CoreNative.historyAppend("[]", JSONObject("""{"status":"ready","finishedAt":500,"budgetChunks":32,"trainedTokens":512,"loss":17.0,"checkpoint":"newer"}""").toString(), 0L)!!)
        val m = PrototypeHistoryText.merge(stored, newer)
        assertEquals(1, m.added)
        val merged = m.history!!
        assertEquals(32, merged.length())
        assertEquals("newer", merged.getJSONObject(0).getString("checkpoint"))
        assertEquals(131L, merged.getJSONObject(1).getLong("time"))
        assertEquals(101L, merged.getJSONObject(31).getLong("time"))
    }

    /**
     * v1.50.1: duplicates match by the canonical 17 fields, not by exact JSON: a stored legacy
     * entry (13 fields, integers for whole double values) matches its exported and re-imported
     * row and stays unchanged; only a row with another field value is a new run.
     */
    @Test
    fun mergeMatchesLegacyThirteenFieldEntries() {
        val stored = JSONArray("""[{"time":100,"budgetChunks":32,"startWeights":"fresh","resumedFrom":"","resumedTokens":0,"trainedTokens":512,"loss":9,"lossNext":8,"top1Acc":0,"tokensPerSec":3,"evalNll":9,"vocabLossMask":11262,"checkpoint":"legacy"}]""")
        val csv = PrototypeHistoryText.csvText(stored)
        val imported = PrototypeHistoryText.importCsv(csv).history!!
        assertEquals(17, imported.getJSONObject(0).length())
        val m = PrototypeHistoryText.merge(stored, imported)
        assertEquals(0, m.added)
        assertEquals(1, m.history!!.length())
        val kept = m.history!!.getJSONObject(0)
        assertEquals(13, kept.length())
        assertEquals("legacy", kept.getString("checkpoint"))
        assertEquals(100L, kept.getLong("time"))
        // A row whose checkpoint differs is a new run; the equal time keeps the stored entry first.
        val other = PrototypeHistoryText.importCsv(csv.replaceFirst("legacy", "other")).history!!
        val m2 = PrototypeHistoryText.merge(stored, other)
        assertEquals(1, m2.added)
        assertEquals(2, m2.history!!.length())
        assertEquals("legacy", m2.history!!.getJSONObject(0).getString("checkpoint"))
        assertEquals("other", m2.history!!.getJSONObject(1).getString("checkpoint"))
    }

    /**
     * v1.51.0: the import dialog preview is built from the core merge result: the added count
     * of `merge`, the run count of the file and the merged history size give the preview line.
     */
    @Test
    fun mergePreviewFollowsTheCoreMerge() {
        val a = JSONObject("""{"status":"ready","finishedAt":555,"budgetChunks":32,"trainedTokens":512,"loss":18.7,"checkpoint":"proto_x"}""")
        val b = JSONObject("""{"status":"ready","finishedAt":999,"budgetChunks":32,"trainedTokens":512,"loss":17.5,"checkpoint":"proto_y"}""")
        val c = JSONObject("""{"status":"ready","finishedAt":1500,"budgetChunks":32,"trainedTokens":512,"loss":16.25,"checkpoint":"proto_z"}""")
        val stored = JSONArray(CoreNative.historyAppend(CoreNative.historyAppend("[]", a.toString(), 0L)!!, b.toString(), 0L)!!)
        var h = CoreNative.historyAppend("[]", c.toString(), 0L)!!
        h = CoreNative.historyAppend(h, b.toString(), 0L)!!
        h = CoreNative.historyAppend(h, a.toString(), 0L)!!
        val imported = PrototypeHistoryText.importCsv(PrototypeHistoryText.csvText(JSONArray(h))).history!!
        val m = PrototypeHistoryText.merge(stored, imported)
        assertEquals("Merge would add 1 new run and skip 2 runs (already stored or older than the newest 32): 3 runs stored.",
            PrototypeHistoryImport.mergePreview(m.added, imported.length(), m.history!!.length()))
        // Merging the same file again would add nothing.
        val again = PrototypeHistoryText.merge(m.history!!, imported)
        assertEquals("Merge would add no new runs: the history stays at 3 runs.",
            PrototypeHistoryImport.mergePreview(again.added, imported.length(), again.history!!.length()))
        // Legacy 13-field stored entry: its exported row is a duplicate, so the preview says so.
        val legacy = JSONArray("""[{"time":100,"budgetChunks":32,"startWeights":"fresh","resumedFrom":"","resumedTokens":0,"trainedTokens":512,"loss":9,"lossNext":8,"top1Acc":0,"tokensPerSec":3,"evalNll":9,"vocabLossMask":11262,"checkpoint":"legacy"}]""")
        val row = PrototypeHistoryText.importCsv(PrototypeHistoryText.csvText(legacy)).history!!
        val lm = PrototypeHistoryText.merge(legacy, row)
        assertEquals("Merge would add no new runs: the history stays at 1 run.",
            PrototypeHistoryImport.mergePreview(lm.added, row.length(), lm.history!!.length()))
    }
}
