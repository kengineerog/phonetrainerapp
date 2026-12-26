package com.iqmax.ima

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Last inspected dataset summary (v1.34.0): the dataset id, the total file count and bytes of
 * its file listing (the "all dataset" total for the download share on the Hardware-tab System
 * checks card), the gated flag of its Hugging Face metadata and the save time. DatasetsScreen
 * saves it after each successful file listing; it contains no file names, so it stays small.
 * [fromTree], [fromJson], [verifiedIn] and [allVerified] are pure and host-tested in
 * DatasetSummaryTest.
 */
object DatasetSummary {
    const val KEY = "datasets_summary_json"
    data class Summary(val id: String = "", val files: Int = 0, val bytes: Long = 0L, val gated: String = "", val savedAt: Long = 0L)

    /** Total files and bytes of a tree listing (HF tree API entries carry `size`). */
    fun fromTree(id: String, gated: String, tree: JSONArray, savedAt: Long): Summary {
        var bytes = 0L
        for (i in 0 until tree.length()) bytes += (tree.optJSONObject(i)?.optLong("size", 0L) ?: 0L).coerceAtLeast(0L)
        return Summary(id.trim().take(200), tree.length(), bytes, gated.trim().take(20), savedAt.coerceAtLeast(0L))
    }

    fun toJson(s: Summary): String =
        JSONObject().put("id", s.id).put("files", s.files).put("bytes", s.bytes).put("gated", s.gated).put("savedAt", s.savedAt).toString()

    fun fromJson(text: String): Summary = runCatching {
        val o = JSONObject(text)
        val id = o.opt("id") as? String ?: return Summary()
        val gated = o.opt("gated") as? String ?: ""
        Summary(id.trim().take(200), o.optInt("files", 0).coerceAtLeast(0), o.optLong("bytes", 0L).coerceAtLeast(0L), gated.trim().take(20), o.optLong("savedAt", 0L).coerceAtLeast(0L))
    }.getOrElse { Summary() }

    /** The saved summary, or an empty one (id "") when nothing was saved or the value is bad. */
    fun load(ctx: Context): Summary = fromJson(PrefsJson.load(ctx, KEY))

    fun save(ctx: Context, s: Summary) { PrefsJson.save(ctx, KEY, toJson(s)) }

    /** Verified files of dataset [id] in manifest `files`: (count, bytes). */
    fun verifiedIn(files: JSONArray, id: String): Pair<Int, Long> = countVerified(files, id)

    /** All verified manifest files: (count, bytes). */
    fun allVerified(files: JSONArray): Pair<Int, Long> = countVerified(files, null)

    private fun countVerified(files: JSONArray, id: String?): Pair<Int, Long> {
        var n = 0
        var b = 0L
        for (i in 0 until files.length()) {
            val f = files.optJSONObject(i) ?: continue
            if (f.optString("status") != "verified") continue
            if (id != null && f.optString("id") != id) continue
            n++
            b += f.optLong("size", 0L).coerceAtLeast(0L)
        }
        return Pair(n, b)
    }
}
