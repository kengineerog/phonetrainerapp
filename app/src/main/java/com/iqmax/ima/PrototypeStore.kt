package com.iqmax.ima

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Saved files of the automatic prototype in `Engine.logsDir()`: the last result
 * (`prototype.json`), the run history (`prototype_history.json`, newest first, at most
 * `HISTORY_MAX` runs) and the last manual check (`manual_check.json`). It only reads and writes
 * real JSON files; a missing or unreadable file reads as null / empty and nothing is invented.
 * The pipeline is in [AutoPrototype], the card and report text in [PrototypeReport].
 */
object PrototypeStore {
    /** Finished runs kept in the history file. */
    private const val HISTORY_MAX = 12

    @Volatile private var cachedResult: JSONObject? = null

    fun stateFile(ctx: Context): File = File(Engine.logsDir(), "prototype.json")

    /** Last finished run (ready / error / stopped / interrupted), or null when none exists. */
    @Synchronized
    fun load(ctx: Context): JSONObject? {
        cachedResult?.let { return it }
        val f = stateFile(ctx)
        if (!f.exists()) return null
        val r = runCatching { JSONObject(f.readText()) }.getOrNull() ?: return null
        // A run marked "running" can only be left over from a process that was closed (or cut off).
        val fixed = if (r.optString("status") == "running") JSONObject().put("status", "interrupted") else r
        cachedResult = fixed
        return fixed
    }

    /** Saves [jo] as the current result (in memory and in `prototype.json`). */
    @Synchronized
    fun persist(ctx: Context, jo: JSONObject) {
        cachedResult = jo
        runCatching { stateFile(ctx).writeText(jo.toString(1)) }
    }

    /** File with finished automatic runs, newest first (a JSON array of summaries). */
    fun historyFile(ctx: Context): File = File(Engine.logsDir(), "prototype_history.json")

    private fun readHistoryFile(ctx: Context): JSONArray? = runCatching {
        val f = historyFile(ctx)
        if (f.exists()) JSONArray(f.readText()) else null
    }.getOrNull()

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
        .put("checkpoint", r.optString("checkpoint"))

    /**
     * Saved run history, newest first. On first use (no history file yet) it holds the saved finished
     * result, so an existing result is not lost; nothing is invented.
     */
    @Synchronized
    fun loadHistory(ctx: Context): JSONArray {
        readHistoryFile(ctx)?.let { return it }
        val r = load(ctx)
        if (r != null && r.optString("status") == "ready") {
            return JSONArray().put(historyEntry(r, r.optLong("finishedAt", r.optLong("time", 0L))))
        }
        return JSONArray()
    }

    /** Writes the full history array to the history file ([AutoPrototype.start] seeds it on first use). */
    @Synchronized
    fun saveHistory(ctx: Context, arr: JSONArray) {
        runCatching { historyFile(ctx).writeText(arr.toString(1)) }
    }

    /** Adds one ready run to the history (newest first, at most HISTORY_MAX); called by [AutoPrototype]. */
    @Synchronized
    fun appendHistory(ctx: Context, old: JSONArray, r: JSONObject) {
        val out = JSONArray()
        out.put(historyEntry(r, r.optLong("finishedAt", System.currentTimeMillis())))
        for (i in 0 until minOf(old.length(), HISTORY_MAX - 1)) out.put(old.get(i))
        saveHistory(ctx, out)
    }

    /** File with the last manual check result. */
    fun manualCheckFile(ctx: Context): File = File(Engine.logsDir(), "manual_check.json")

    fun loadManualCheck(ctx: Context): JSONObject? = runCatching {
        val f = manualCheckFile(ctx)
        if (f.exists()) JSONObject(f.readText()) else null
    }.getOrNull()
}
