package com.iqmax.ima

import android.content.Context
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File

/**
 * Saved files of the automatic prototype in `Engine.logsDir()`: the last result
 * (`prototype.json`), the run history (`prototype_history.json`, newest first, at most 32 runs:
 * `MAX` in `appcore/src/protohistory.rs`; 12 before v1.49.26) and the last manual check (`manual_check.json`). It is
 * the only writer of
 * these three files; a missing or unreadable file reads as null / empty and nothing is invented.
 * The pipeline is in [AutoPrototype], the card text in [PrototypeCard], the history and
 * comparison text in [PrototypeHistoryText], the report in [PrototypeReport].
 *
 * The `Context` functions use `Engine.logsDir()`; the internal `File` overloads take the
 * directory directly, so the file rules run in host JVM tests (`PrototypeStoreTest`).
 *
 * Since v1.49.8 (Rust migration step 4h) the history rules run in the Rust core
 * (`CoreNative.historyEntry`, `historyAppend`, `historySeed`; `appcore/src/protohistory.rs`):
 * the 17 entry fields (13 original fields plus the four held-out probe fields since v1.49.25)
 * with the org.json readers of the result, the newest-first append (at most
 * 32 entries since v1.49.26) and the first-use seed of a saved ready result. This object keeps the files, the
 * `prototype.json` cache keyed on its file stamp, the shared file stamp (`fileStamp`, v1.49.29; `historyStamp`
 * for the history file since v1.49.28) and the `running` → `interrupted` fix. Since v1.49.30 the cache is
 * one immutable `ResultEntry` behind one field; every read and write runs under the `@Synchronized`
 * monitor (the `@Volatile` was dropped in v1.49.31), so the monitor alone gives visibility and
 * atomicity. The card cache in [PrototypeCard.CardCache] keeps its `@Volatile` entry.
 */
object PrototypeStore {
    private const val RESULT_NAME = "prototype.json"
    private const val HISTORY_NAME = "prototype_history.json"
    private const val MANUAL_CHECK_NAME = "manual_check.json"

    /** Cached result with the directory it came from and the stamp it was read at (the cache never crosses directories; one immutable entry since v1.49.30, guarded by the `@Synchronized` monitor since v1.49.31). */
    private class ResultEntry(val dir: String, val stamp: String, val value: JSONObject)
    private var cache: ResultEntry? = null

    /** Last finished run (ready / error / stopped / interrupted), or null when none exists. */
    fun load(ctx: Context): JSONObject? = load(Engine.logsDir())

    @Synchronized
    internal fun load(dir: File): JSONObject? {
        // Since v1.49.29 the cache also keys on the stamp of prototype.json, so an external change
        // of the saved result (new size or time) is read again, like the history file (v1.49.28).
        val stamp = fileStamp(dir, RESULT_NAME)
        cache?.let { if (it.dir == dir.path && it.stamp == stamp) return it.value }
        val r = readObject(File(dir, RESULT_NAME))
        if (r == null) {
            if (cache?.dir == dir.path) clearCache()
            return null
        }
        // A run marked "running" can only be left over from a process that was closed (or cut off).
        val fixed = if (r.optString("status") == "running") JSONObject().put("status", "interrupted") else r
        cache = ResultEntry(dir.path, stamp, fixed)
        return fixed
    }

    /** Saves [jo] as the current result (in memory and in `prototype.json`). */
    fun persist(ctx: Context, jo: JSONObject) = persist(Engine.logsDir(), jo)

    @Synchronized
    internal fun persist(dir: File, jo: JSONObject) {
        // Publish only after a successful write (v1.49.31): a failed write keeps the previous
        // cache entry, so the cache never pairs the new object with the stamp of the old file.
        if (runCatching { File(dir, RESULT_NAME).writeText(jo.toString(1)) }.isSuccess) {
            cache = ResultEntry(dir.path, fileStamp(dir, RESULT_NAME), jo)
        }
    }

    /** Drops the in-memory result cache; host tests call it in teardown, so no temporary directory stays cached (v1.49.29). */
    @Synchronized
    internal fun clearCache() { cache = null }

    /**
     * Saved run history, newest first. On first use (no history file yet) it holds the saved finished
     * result, so an existing result is not lost; nothing is invented.
     */
    fun loadHistory(ctx: Context): JSONArray = loadHistory(Engine.logsDir())

    @Synchronized
    internal fun loadHistory(dir: File): JSONArray {
        readArray(File(dir, HISTORY_NAME))?.let { return it }
        val r = load(dir) ?: return JSONArray()
        // Seed rule in the core (v1.49.8): one entry for a saved ready result, else nothing.
        return CoreNative.historySeed(r.toString())?.let { JSONArray(it) } ?: JSONArray()
    }

    /**
     * Stamp of the history file (v1.49.28): `none` when the file does not exist, else
     * `lastModified:length` (`fileStamp`, v1.49.29). The Dashboard card cache keys on it, so a
     * change of the history file alone (not only a new saved result) rebuilds the card.
     */
    fun historyStamp(ctx: Context): String = historyStamp(Engine.logsDir())

    @Synchronized
    internal fun historyStamp(dir: File): String = fileStamp(dir, HISTORY_NAME)

    /**
     * Stamp of a saved file (v1.49.29): `none` when it does not exist, else `lastModified:length`.
     * Both caches key on it (the result cache in `load`/`persist` on `prototype.json`, the
     * Dashboard card cache on `prototype_history.json`), so a change of either file alone is read
     * again. An equal-length rewrite inside one filesystem timestamp tick is not detected.
     */
    @Synchronized
    internal fun fileStamp(dir: File, name: String): String {
        val f = File(dir, name)
        return if (!f.exists()) "none" else f.lastModified().toString() + ":" + f.length()
    }

    /** Writes the full history array to the history file. */
    fun saveHistory(ctx: Context, arr: JSONArray) = saveHistory(Engine.logsDir(), arr)

    @Synchronized
    internal fun saveHistory(dir: File, arr: JSONArray) {
        replaceHistory(dir, arr)
    }

    /**
     * Replaces the whole history array with [arr] (CSV import, v1.49.43; merged history,
     * v1.50.0); true when the write succeeded. The Dashboard writes the imported or merged
     * entries and reports the result; the history stamp changes, so the card and its history
     * block rebuild on the next refresh.
     */
    fun replaceHistory(ctx: Context, arr: JSONArray): Boolean = replaceHistory(Engine.logsDir(), arr)

    @Synchronized
    internal fun replaceHistory(dir: File, arr: JSONArray): Boolean =
        runCatching { File(dir, HISTORY_NAME).writeText(arr.toString(1)) }.isSuccess

    /** Adds one ready run to the history (newest first, at most 32); called by [AutoPrototype]. */
    fun appendHistory(ctx: Context, old: JSONArray, r: JSONObject) = appendHistory(Engine.logsDir(), old, r)

    /**
     * Append rule in the core (v1.49.8): the new entry (time = optLong("finishedAt", now)) first,
     * then up to 31 entries of [old]; a non-finite double throws JSONException like before.
     */
    @Synchronized
    internal fun appendHistory(dir: File, old: JSONArray, r: JSONObject) {
        val text = CoreNative.historyAppend(old.toString(), r.toString(), System.currentTimeMillis())
            ?: throw JSONException("JSON does not allow non-finite numbers.")
        saveHistory(dir, JSONArray(text))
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
