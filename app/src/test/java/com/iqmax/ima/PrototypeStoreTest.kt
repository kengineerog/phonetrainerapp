package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Host JVM tests for the [PrototypeStore] file rules (`prototype.json`,
 * `prototype_history.json`, `manual_check.json`). Each test uses fresh temporary directories
 * through the internal `File` overloads, so no Android Context and no engine library is needed:
 * `gradle --no-daemon testDebugUnitTest`.
 */
class PrototypeStoreTest {
    private lateinit var dir: File
    private lateinit var other: File

    @Before fun makeDirs() {
        dir = Files.createTempDirectory("ima_store_").toFile()
        other = Files.createTempDirectory("ima_store_").toFile()
    }

    @After fun removeDirs() {
        for (d in listOf(dir, other)) d.walkBottomUp().forEach { it.delete() }
        // v1.49.29: no temporary directory stays cached between tests.
        PrototypeStore.clearCache()
    }

    @Test fun persistWritesTheFileAndLoadReturnsTheCachedObject() {
        val r = JSONObject().put("status", "ready").put("trainedTokens", 512)
        PrototypeStore.persist(dir, r)
        val f = File(dir, "prototype.json")
        assertTrue(f.exists())
        assertEquals("ready", JSONObject(f.readText()).getString("status"))
        assertEquals(512, JSONObject(f.readText()).getInt("trainedTokens"))
        assertSame(r, PrototypeStore.load(dir))
    }

    @Test fun failedPersistKeepsTheCachedResultAndTheFile() {
        // v1.49.31: persist publishes only after a successful write. A read-only prototype.json
        // makes the write fail; the cache keeps the old entry and its stamp, never the new object
        // paired with the stamp of the old file.
        val r1 = JSONObject().put("status", "ready").put("trainedTokens", 100)
        val r2 = JSONObject().put("status", "ready").put("trainedTokens", 900)
        PrototypeStore.persist(dir, r1)
        val f = File(dir, "prototype.json")
        val stamp = PrototypeStore.fileStamp(dir, "prototype.json")
        assertTrue(f.setReadOnly())
        try {
            PrototypeStore.persist(dir, r2)
            assertSame(r1, PrototypeStore.load(dir))
            assertEquals(stamp, PrototypeStore.fileStamp(dir, "prototype.json"))
            assertEquals(100, JSONObject(f.readText()).getInt("trainedTokens"))
        } finally {
            f.setWritable(true)
        }
        // Once the file is writable again, persist publishes the new object and its stamp.
        PrototypeStore.persist(dir, r2)
        assertSame(r2, PrototypeStore.load(dir))
        assertEquals(900, JSONObject(f.readText()).getInt("trainedTokens"))
    }

    @Test fun loadTurnsLeftoverRunningIntoInterrupted() {
        File(dir, "prototype.json").writeText(
            JSONObject().put("status", "running").put("budgetChunks", 32).toString())
        val r = PrototypeStore.load(dir)!!
        assertEquals("interrupted", r.getString("status"))
        // The interrupted object carries the status only; it keeps no run fields and no error text.
        assertFalse(r.has("budgetChunks"))
        assertFalse(r.has("error"))
        // The file keeps its bytes; the next load is still interrupted through the cache.
        assertEquals("running", JSONObject(File(dir, "prototype.json").readText()).getString("status"))
        assertEquals("interrupted", PrototypeStore.load(dir)!!.getString("status"))
    }

    @Test fun loadReturnsNullForMissingOrBrokenFiles() {
        assertNull(PrototypeStore.load(dir))
        assertNull(PrototypeStore.loadHistory(dir).optJSONObject(0))
        assertNull(PrototypeStore.loadManualCheck(dir))
        File(dir, "prototype.json").writeText("{not json")
        File(dir, "manual_check.json").writeText("[1, 2]")
        assertNull(PrototypeStore.load(dir))
        assertNull(PrototypeStore.loadManualCheck(dir))
    }

    @Test fun cacheDoesNotLeakAcrossDirectories() {
        PrototypeStore.persist(dir, JSONObject().put("status", "ready"))
        File(other, "prototype.json").writeText(JSONObject().put("status", "stopped").toString())
        assertEquals("stopped", PrototypeStore.load(other)!!.getString("status"))
        assertEquals("ready", PrototypeStore.load(dir)!!.getString("status"))
        assertNull(PrototypeStore.load(File(dir, "sub").apply { mkdirs() }))
    }

    @Test fun appendHistoryKeepsThirtyTwoNewestFirst() {
        // v1.49.26: the history file keeps the newest 32 runs (12 before).
        val old = JSONArray()
        for (i in 1..33) old.put(JSONObject().put("time", i.toLong()).put("budgetChunks", 32).put("trainedTokens", i * 10))
        val r = JSONObject().put("status", "ready").put("finishedAt", 99L).put("budgetChunks", 32).put("trainedTokens", 512)
        PrototypeStore.appendHistory(dir, old, r)
        val h = PrototypeStore.loadHistory(dir)
        assertEquals(32, h.length())
        val times = (0 until h.length()).map { h.getJSONObject(it).getLong("time") }
        assertEquals(listOf(99L) + (1L..31L).toList(), times)
        assertEquals(512L, h.getJSONObject(0).getLong("trainedTokens"))
        assertEquals(310L, h.getJSONObject(31).getLong("trainedTokens"))
        // The same array is written to the history file.
        val onDisk = JSONArray(File(dir, "prototype_history.json").readText())
        assertEquals(32, onDisk.length())
        assertEquals(99L, onDisk.getJSONObject(0).getLong("time"))
    }

    @Test fun appendHistoryUsesTheWallClockWhenFinishedAtIsMissing() {
        val before = System.currentTimeMillis()
        PrototypeStore.appendHistory(dir, JSONArray(), JSONObject().put("status", "ready").put("budgetChunks", 128))
        val t = PrototypeStore.loadHistory(dir).getJSONObject(0).getLong("time")
        assertTrue(t >= before && t <= System.currentTimeMillis())
        assertEquals(128, PrototypeStore.loadHistory(dir).getJSONObject(0).getInt("budgetChunks"))
    }

    @Test fun loadHistorySeedsOneEntryFromASavedReadyResult() {
        val r = JSONObject().put("status", "ready").put("finishedAt", 555L).put("budgetChunks", 32)
            .put("trainedTokens", 512).put("loss", 18.7).put("evalNll", 12.344).put("checkpoint", "proto_x")
        PrototypeStore.persist(dir, r)
        val h = PrototypeStore.loadHistory(dir)
        assertEquals(1, h.length())
        val e = h.getJSONObject(0)
        assertEquals(555L, e.getLong("time"))
        assertEquals(32, e.getInt("budgetChunks"))
        assertEquals(512L, e.getLong("trainedTokens"))
        assertEquals(18.7, e.getDouble("loss"), 0.0)
        assertEquals(12.344, e.getDouble("evalNll"), 0.0)
        assertEquals("proto_x", e.getString("checkpoint"))
        // Seeding reads the result and writes nothing: the history file still does not exist.
        assertFalse(File(dir, "prototype_history.json").exists())
    }

    @Test fun loadHistorySeedsNothingForNonReadyResultsAndReadsBrokenHistoryAsEmpty() {
        PrototypeStore.persist(dir, JSONObject().put("status", "error").put("error", "boom"))
        assertEquals(0, PrototypeStore.loadHistory(dir).length())
        File(dir, "prototype_history.json").writeText("{not an array")
        assertEquals(0, PrototypeStore.loadHistory(dir).length())
        PrototypeStore.persist(other, JSONObject().put("status", "ready").put("finishedAt", 7L))
        File(other, "prototype_history.json").writeText("{not an array")
        val seeded = PrototypeStore.loadHistory(other)
        assertEquals(1, seeded.length())
        assertEquals(7L, seeded.getJSONObject(0).getLong("time"))
    }

    @Test fun historyBeforeRunWritesTheSeededEntryOnce() {
        PrototypeStore.persist(dir, JSONObject().put("status", "ready").put("finishedAt", 555L).put("budgetChunks", 32))
        assertFalse(File(dir, "prototype_history.json").exists())
        val before = PrototypeStore.historyBeforeRun(dir)
        assertEquals(1, before.length())
        assertEquals(555L, before.getJSONObject(0).getLong("time"))
        assertTrue(File(dir, "prototype_history.json").exists())
        assertEquals(1, JSONArray(File(dir, "prototype_history.json").readText()).length())
        // The new run replaces the result with the running state; the written history stays.
        PrototypeStore.persist(dir, JSONObject().put("status", "running"))
        val again = PrototypeStore.historyBeforeRun(dir)
        assertEquals(1, again.length())
        assertEquals(555L, again.getJSONObject(0).getLong("time"))
        // A directory with no saved result seeds nothing and writes no file.
        assertEquals(0, PrototypeStore.historyBeforeRun(other).length())
        assertFalse(File(other, "prototype_history.json").exists())
    }

    @Test fun historyStampFollowsTheHistoryFile() {
        // v1.49.28: the stamp of the history file: `none` when absent, else `lastModified:length`.
        assertEquals("none", PrototypeStore.historyStamp(dir))
        File(dir, "prototype_history.json").writeText("[]")
        val one = PrototypeStore.historyStamp(dir)
        assertTrue(one, one != "none" && one.contains(":"))
        assertEquals(File(dir, "prototype_history.json").length().toString(), one.substringAfter(':'))
        File(dir, "prototype_history.json").writeText("[{\"time\":1},{\"time\":2}]")
        val two = PrototypeStore.historyStamp(dir)
        assertNotEquals(one, two)
        // The length part is the file length, so a shorter file gives a different stamp.
        assertEquals(File(dir, "prototype_history.json").length().toString(), two.substringAfter(':'))
        File(dir, "prototype_history.json").writeText("[{\"time\":2}]")
        val three = PrototypeStore.historyStamp(dir)
        assertNotEquals(two, three)
        assertEquals(File(dir, "prototype_history.json").length().toString(), three.substringAfter(':'))
        File(dir, "prototype_history.json").delete()
        assertEquals("none", PrototypeStore.historyStamp(dir))
    }

    @Test fun resultCacheRereadsAnExternallyChangedResultFile() {
        // v1.49.29: the result cache keys on the stamp of prototype.json (fileStamp), like the
        // history stamp (v1.49.28): an external rewrite is read again, a missing file reads as null.
        assertEquals("none", PrototypeStore.fileStamp(dir, "prototype.json"))
        File(dir, "prototype.json").writeText(JSONObject().put("status", "stopped").toString())
        val a = PrototypeStore.load(dir)!!
        assertEquals("stopped", a.getString("status"))
        assertSame(a, PrototypeStore.load(dir))
        val stampA = PrototypeStore.fileStamp(dir, "prototype.json")
        assertTrue(stampA, stampA != "none" && stampA.endsWith(":" + File(dir, "prototype.json").length()))
        File(dir, "prototype.json").writeText(JSONObject().put("status", "ready").put("trainedTokens", 512).toString())
        val b = PrototypeStore.load(dir)!!
        assertEquals("ready", b.getString("status"))
        assertEquals(512, b.getInt("trainedTokens"))
        assertNotEquals(stampA, PrototypeStore.fileStamp(dir, "prototype.json"))
        assertSame(b, PrototypeStore.load(dir))
        // A persisted result is served from memory; an external rewrite after persist is read again too.
        val p = JSONObject().put("status", "ready").put("trainedTokens", 64)
        PrototypeStore.persist(dir, p)
        assertSame(p, PrototypeStore.load(dir))
        File(dir, "prototype.json").writeText(JSONObject().put("status", "error").put("error", "boom").toString())
        assertEquals("boom", PrototypeStore.load(dir)!!.getString("error"))
        // A deleted result file reads as null; a new file after that is read again.
        File(dir, "prototype.json").delete()
        assertNull(PrototypeStore.load(dir))
        File(dir, "prototype.json").writeText(JSONObject().put("status", "stopped").put("note", "stopped in a test").toString())
        assertEquals("stopped in a test", PrototypeStore.load(dir)!!.getString("note"))
    }

    @Test fun manualCheckRoundTrip() {
        assertNull(PrototypeStore.loadManualCheck(dir))
        val jo = JSONObject().put("ok", true).put("prompt", "The ").put("text", "MIRANavofast").put("tokens", 3)
        PrototypeStore.saveManualCheck(dir, jo)
        val back = PrototypeStore.loadManualCheck(dir)!!
        assertEquals("The ", back.getString("prompt"))
        assertEquals("MIRANavofast", back.getString("text"))
        assertEquals(3, back.getInt("tokens"))
        assertTrue(File(dir, "manual_check.json").exists())
    }
}
