package com.iqmax.ima

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Saved Datasets-tab facts for the Hardware-tab System checks card (v1.34.0; storage split and
 * inspected-dataset meta v1.34.1):
 * - [Summary]: the last inspected dataset listing — id, total file count and bytes ("all
 *   dataset" total for the download share), gated flag and save time (prefs key
 *   `datasets_summary_json`; no file names).
 * - [Meta]: the last inspected dataset metadata — id, gated flag and revision (prefs key
 *   `datasets_meta_json`), saved as soon as the metadata arrives, so it is known even when the
 *   file listing failed (for example a gated dataset without a token).
 * - [Stored]: verified manifest files of a dataset (or all verified manifest files) with the
 *   internal-storage part split out from the manifest `storage` field ("app" = internal app
 *   storage, "saf" = the chosen SAF folder).
 * Pure JSON and manifest arithmetic are host-tested in DatasetSummaryTest.
 */
object DatasetSummary {
    const val KEY = "datasets_summary_json"
    const val META_KEY = "datasets_meta_json"
    data class Summary(val id: String = "", val files: Int = 0, val bytes: Long = 0L, val gated: String = "", val savedAt: Long = 0L)
    data class Meta(val id: String = "", val gated: String = "", val sha: String = "")
    data class Stored(val files: Int = 0, val bytes: Long = 0L, val appFiles: Int = 0, val appBytes: Long = 0L) {
        val safFiles: Int get() = files - appFiles
        val safBytes: Long get() = bytes - appBytes
        /** True when verified files exist and all of them are in internal app storage. */
        val allInApp: Boolean get() = files > 0 && appFiles >= files
    }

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

    /** [Meta] of a Hugging Face metadata object ([Datasets.fetchMeta] output). */
    fun metaOf(id: String, meta: JSONObject): Meta =
        Meta(id.trim().take(200), meta.optString("gated", "false").trim().take(20), meta.optString("sha", "").trim().take(64))

    fun metaToJson(m: Meta): String = JSONObject().put("id", m.id).put("gated", m.gated).put("sha", m.sha).toString()

    fun metaFromJson(text: String): Meta = runCatching {
        val o = JSONObject(text)
        val id = o.opt("id") as? String ?: return Meta()
        val gated = o.opt("gated") as? String ?: ""
        val sha = o.opt("sha") as? String ?: ""
        Meta(id.trim().take(200), gated.trim().take(20), sha.trim().take(64))
    }.getOrElse { Meta() }

    fun metaLoad(ctx: Context): Meta = metaFromJson(PrefsJson.load(ctx, META_KEY))

    fun metaSave(ctx: Context, m: Meta) { PrefsJson.save(ctx, META_KEY, metaToJson(m)) }

    /** Verified files of dataset [id] in manifest `files`. */
    fun verifiedIn(files: JSONArray, id: String): Stored = countVerified(files, id)

    /** All verified manifest files. */
    fun allVerified(files: JSONArray): Stored = countVerified(files, null)

    private fun countVerified(files: JSONArray, id: String?): Stored {
        var n = 0
        var b = 0L
        var an = 0
        var ab = 0L
        for (i in 0 until files.length()) {
            val f = files.optJSONObject(i) ?: continue
            if (f.optString("status") != "verified") continue
            if (id != null && f.optString("id") != id) continue
            val sz = f.optLong("size", 0L).coerceAtLeast(0L)
            n++
            b += sz
            if (f.optString("storage") == "app") { an++; ab += sz }
        }
        return Stored(n, b, an, ab)
    }
}
