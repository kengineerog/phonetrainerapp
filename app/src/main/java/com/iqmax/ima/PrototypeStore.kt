package com.iqmax.ima

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Saved files of the automatic prototype in `Engine.logsDir()`: the last result
 * (`prototype.json`), the run history (`prototype_history.json`, newest first, at most
 * `HISTORY_MAX` runs) and the last manual check (`manual_check.json`). It is the only writer of
 * these three files; a missing or unreadable file reads as null / empty and nothing is invented.
 * The pipeline is in [AutoPrototype], the card and report text in [PrototypeReport].
 *
 * The `Context` functions use `Engine.logsDir()`; the internal `File` overloads take the
 * directory directly, so the file rules run in host JVM tests (`PrototypeStoreTest`).
 */
object PrototypeStore {
    /** Finished runs kept in the history file. */
    private const val HISTORY_MAX = 12
    private const val RESULT_NAME = "prototype.json"
    private const val HISTORY_NAME = "prototype_history.json"
    private const val MANUAL_CHECK_NAME = "manual_check.json"

    /** Cached result and the directory it came from (the cache never crosses directories). */
    @Volatile private var cachedDir: String? = null
    @Volatile private var cachedResult: JSONObject? = null

    fun stateFile(ctx: Context): File = File(Engine.logsDir(), RESULT_NAME)

    /** Last finished run (ready / error / stopped / interrupted), or null when none exists. */
    fun load(ctx: Context): JSONObject? = load(Engine.logsDir())

    @Synchronized
    internal fun load(dir: File): JSONObject? {
        if (cachedDir == dir.path) cachedResult?.let { return it }
        val r = readObject(File(dir, RESULT_NAME)) ?: return null
        // A run marked "running" can only be left over from a process that was closed (or cut off).
        val fixed = if (r.optString("status") == "running") JSONObject().put("status", "interrupted") else r
        cachedDir = dir.path
        cachedResult = fixed
        return fixed
    }

    /** Saves [jo] as the current result (in memory and in `prototype.json`). */
    fun persist(ctx: Context, jo: JSONObject) = persist(Engine.logsDir(), jo)

    @Synchronized
    internal fun persist(dir: File, jo: JSONObject) {
        cachedDir = dir.path
        cachedResult = jo
        runCatching { File(dir, RESULT_NAME).writeText(jo.toString(1)) }
    }

    /** File with finished automatic runs, newest first (a JSON array of summaries). */
    fun historyFile(ctx: Context): File = File(Engine.logsDir(), HISTORY_NAME)

    /** Key numbers of one finished run, kept in the history file and shown in the RUN HISTORY list. */
    internal fun historyEntry(r: JSONObject, finishedAt: Long): JSONObject = JSONObject()
        .put("time", finishedAt)
        .put("budgetChunks", r.optInt("budgetChunks", 0))
        .put("startWeights", r.optString("startWeights")).put("resumedFrom", r.optString("resumedFrom"))
        .put("resumedTokens", r.optLong("resumedTokens", 0))
        .put("trainedTokens", r.optLong("trainedTokens", 0))
        .put("loss", r.optDouble("loss", -1.0)).put("lossNext", r.optDouble("lossNext", -1.0))
        .put("top1Acc", r.optDouble("top1Acc", -1.0)).put("tokensPerSec", r.optDouble("tokensPerSec", 0.0))
        .put("evalNll", r.optDouble("evalNll", -1.0))
        .put("vocabLossMask", r.optInt("vocabLossMask", 0))
        .put("checkpoint", r.optString("checkpoint"))

    /**
     * Saved run history, newest first. On first use (no history file yet) it holds the saved finished
     * result, so an existing result is not lost; nothing is invented.
     */
    fun loadHistory(ctx: Context): JSONArray = loadHistory(Engine.logsDir())

    @Synchronized
    internal fun loadHistory(dir: File): JSONArray {
        readArray(File(dir, HISTORY_NAME))?.let { return it }
        val r = load(dir)
        if (r != null && r.optString("status") == "ready") {
            return JSONArray().put(historyEntry(r, r.optLong("finishedAt", r.optLong("time", 0L))))
        }
        return JSONArray()
    }

    /** Writes the full history array to the history file. */
    fun saveHistory(ctx: Context, arr: JSONArray) = saveHistory(Engine.logsDir(), arr)

    @Synchronized
    internal fun saveHistory(dir: File, arr: JSONArray) {
        runCatching { File(dir, HISTORY_NAME).writeText(arr.toString(1)) }
    }

    /** Adds one ready run to the history (newest first, at most HISTORY_MAX); called by [AutoPrototype]. */
    fun appendHistory(ctx: Context, old: JSONArray, r: JSONObject) = appendHistory(Engine.logsDir(), old, r)

    @Synchronized
    internal fun appendHistory(dir: File, old: JSONArray, r: JSONObject) {
        val out = JSONArray()
        out.put(historyEntry(r, r.optLong("finishedAt", System.currentTimeMillis())))
        for (i in 0 until minOf(old.length(), HISTORY_MAX - 1)) out.put(old.get(i))
        saveHistory(dir, out)
    }

    /**
     * History before a new run starts: the saved history or the entries seeded from the saved ready
     * result. On first use (no history file yet) the seeded entries are written right away, so a run
     * that ends stopped or with an error cannot drop the last ready run. Called by [AutoPrototype.start].
     */
    fun historyBeforeRun(ctx: Context): JSONArray = historyBeforeRun(Engine.logsDir())

    @Synchronized
    internal fun historyBeforeRun(dir: File): JSONArray {
        val arr = loadHistory(dir)
        if (!File(dir, HISTORY_NAME).exists() && arr.length() > 0) saveHistory(dir, arr)
        return arr
    }

    /** File with the last manual check result. */
    fun manualCheckFile(ctx: Context): File = File(Engine.logsDir(), MANUAL_CHECK_NAME)

    /** Last saved manual check result, or null when none exists. */
    fun loadManualCheck(ctx: Context): JSONObject? = loadManualCheck(Engine.logsDir())

    internal fun loadManualCheck(dir: File): JSONObject? = readObject(File(dir, MANUAL_CHECK_NAME))

    /** Saves one manual check result (called by [AutoPrototype.manualCheck]). */
    fun saveManualCheck(ctx: Context, jo: JSONObject) = saveManualCheck(Engine.logsDir(), jo)

    internal fun saveManualCheck(dir: File, jo: JSONObject) {
        runCatching { File(dir, MANUAL_CHECK_NAME).writeText(jo.toString(1)) }
    }

    private fun readText(f: File): String? = runCatching { if (f.exists()) f.readText() else null }.getOrNull()
    private fun readObject(f: File): JSONObject? = readText(f)?.let { runCatching { JSONObject(it) }.getOrNull() }
    private fun readArray(f: File): JSONArray? = readText(f)?.let { runCatching { JSONArray(it) }.getOrNull() }
}
