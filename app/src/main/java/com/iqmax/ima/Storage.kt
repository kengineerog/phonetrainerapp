package com.iqmax.ima

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.StatFs
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import android.provider.DocumentsContract
import android.system.Os
import androidx.documentfile.provider.DocumentFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Storage budgets, SAF root and settings. */
object Storage {
    const val GB = 1024L * 1024L * 1024L
    val BUDGETS: List<Pair<String, Long>> = listOf(
        "Training datasets" to 100L * GB,
        "Checkpoints & weights" to 20L * GB,
        "Tokenization & preprocessing" to 15L * GB,
        "Experiments & logs" to 10L * GB,
        "Reserved" to 25L * GB
    )

    fun prefs(ctx: Context) = ctx.getSharedPreferences("ima_settings", Context.MODE_PRIVATE)

    fun safTree(ctx: Context): Uri? = prefs(ctx).getString("saf_tree", null)?.let { runCatching { Uri.parse(it) }.getOrNull() }

    fun setSafTree(ctx: Context, uri: Uri?) {
        val old = safTree(ctx)
        prefs(ctx).edit().apply {
            if (uri == null) remove("saf_tree") else putString("saf_tree", uri.toString())
        }.apply()
        // Give up the persisted grant on the previous folder (for example after switching to internal storage).
        if (old != null && old != uri) runCatching {
            ctx.contentResolver.releasePersistableUriPermission(old,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    /** Where raw datasets and tokenized streams go: the user's SAF tree (normally microSD) or internal app storage. */
    data class Target(val saf: Boolean, val ok: Boolean, val removable: Boolean, val label: String,
                      val freeBytes: Long, val totalBytes: Long, val freeKnown: Boolean)

    private fun statvfs(path: String): Pair<Long, Long>? = try {
        val st = Os.statvfs(path)
        Pair(st.f_bavail * st.f_frsize, st.f_blocks * st.f_frsize)
    } catch (e: Exception) { null }

    private fun treeVolume(ctx: Context, tree: Uri): StorageVolume? = try {
        val prefix = DocumentsContract.getTreeDocumentId(tree).substringBefore(':', "")
        if (prefix.isEmpty() || prefix.equals("primary", true)) null
        else {
            val sm = ctx.getSystemService(Context.STORAGE_SERVICE) as StorageManager
            sm.storageVolumes.firstOrNull { it.uuid != null && it.uuid.equals(prefix, true) }
        }
    } catch (e: Exception) { null }

    fun target(ctx: Context): Target {
        val tree = safTree(ctx)
        if (tree == null) {
            val (free, total) = freeBytes(ctx)
            return Target(false, true, false, "internal app storage", free, total, true)
        }
        val granted = ctx.contentResolver.persistedUriPermissions.any {
            it.uri.toString() == tree.toString() && it.isReadPermission && it.isWritePermission
        }
        val vol = treeVolume(ctx, tree)
        val removable = vol?.isRemovable ?: false
        val vlabel = runCatching { vol?.getDescription(ctx) }.getOrNull()?.takeIf { it.isNotBlank() } ?: vol?.uuid ?: ""
        val label = when {
            !granted -> "SAF folder (permission lost — choose the folder again)"
            removable -> "microSD ($vlabel)"
            else -> "SAF folder"
        }
        val stat = if (granted && removable) vol?.uuid?.let { statvfs("/storage/$it") } else null
        val (ifree, itotal) = if (!removable) freeBytes(ctx) else Pair(0L, 0L)
        return Target(true, granted, removable, label,
            stat?.first ?: if (removable) 0L else ifree,
            stat?.second ?: if (removable) 0L else itotal,
            if (removable) stat != null else true)
    }

    /** Root "ima" folder inside the chosen SAF tree; created when [create] is true. */
    fun safIma(ctx: Context, create: Boolean): DocumentFile? {
        val tree = safTree(ctx) ?: return null
        if (!ctx.contentResolver.persistedUriPermissions.any { it.uri.toString() == tree.toString() && it.isWritePermission }) return null
        val root = runCatching { DocumentFile.fromTreeUri(ctx, tree) }.getOrNull() ?: return null
        if (!root.exists()) return null
        return root.findFile("ima") ?: if (create) root.createDirectory("ima") else null
    }

    /** Raw dataset files under ima/raw_<dataset>/ on the SAF tree (document, dataset folder suffix). */
    fun safRawDocs(ctx: Context): List<Pair<DocumentFile, String>> {
        val out = ArrayList<Pair<DocumentFile, String>>()
        val ima = safIma(ctx, false) ?: return out
        val dirs = runCatching { ima.listFiles() }.getOrNull() ?: return out
        for (d in dirs) {
            val name = d.name ?: continue
            if (!d.isDirectory || !name.startsWith("raw_")) continue
            for (f in runCatching { d.listFiles() }.getOrNull() ?: emptyArray()) {
                if (f.isFile && f.length() > 0 && !(f.name ?: "").endsWith(".part")) out.add(Pair(f, name.removePrefix("raw_")))
            }
        }
        return out
    }

    /** Tokenized streams (.tokens) under ima/tokenized/ on the SAF tree. */
    fun safTokenDocs(ctx: Context): List<DocumentFile> {
        val ima = safIma(ctx, false) ?: return emptyList()
        val dir = ima.findFile("tokenized") ?: return emptyList()
        if (!dir.isDirectory) return emptyList()
        return (runCatching { dir.listFiles() }.getOrNull() ?: emptyArray()).filter { it.isFile && (it.name ?: "").endsWith(".tokens") }
    }

    fun safTokenDir(ctx: Context, create: Boolean): DocumentFile? {
        val ima = safIma(ctx, create) ?: return null
        return ima.findFile("tokenized") ?: if (create) ima.createDirectory("tokenized") else null
    }

    fun hfToken(ctx: Context): String = prefs(ctx).getString("hf_token", "") ?: ""

    fun appRawDir(ctx: Context, datasetId: String): File =
        File((ctx.getExternalFilesDir(null) ?: ctx.filesDir), "raw/${datasetId.replace('/', '_')}").apply { mkdirs() }

    fun freeBytes(ctx: Context): Pair<Long, Long> {
        val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        return try {
            val st = StatFs(dir.absolutePath)
            Pair(st.availableBytes, st.totalBytes)
        } catch (e: Exception) { Pair(0L, 0L) }
    }

    fun usage(ctx: Context): JSONObject {
        val t = target(ctx)
        val m = Datasets.loadManifest(ctx)
        var dsBytes = 0L
        val files = m.optJSONArray("files") ?: JSONArray()
        for (i in 0 until files.length()) {
            val f = files.getJSONObject(i)
            if (f.optString("status") == "verified") dsBytes += f.optLong("size", 0)
        }
        val ckptBytes = Engine.checkpointsDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        var prepBytes = Engine.tokenizedDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        if (t.saf && t.ok) prepBytes += safTokenDocs(ctx).sumOf { it.length() }
        val logBytes = Engine.logsDir().walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return JSONObject()
            .put("freeBytes", t.freeBytes).put("totalBytes", t.totalBytes)
            .put("freeKnown", t.freeKnown).put("targetLabel", t.label)
            .put("targetOk", t.ok).put("targetSaf", t.saf).put("targetRemovable", t.removable)
            .put("datasetsBytes", dsBytes).put("checkpointsBytes", ckptBytes)
            .put("prepBytes", prepBytes).put("logsBytes", logBytes)
            .put("saf", Storage.safTree(ctx)?.toString() ?: "")
    }
}

/** Scheduler profile saved in the app settings (`sched_profile`), used by the Experiments screen. */
object ProfileStore {
    fun current(ctx: android.content.Context): Int = Storage.prefs(ctx).getInt("sched_profile", 1)
}
