package com.iqmax.ima

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Self-update from the project's GitHub Releases (github.com/kengineerog/phonetrainerapp).
 *
 * The app asks GitHub for the latest release. If the release version is newer than the installed
 * one, the release APK is downloaded to app storage, checked against the size and (when GitHub
 * publishes it) the SHA-256 digest of the release asset, and then handed to the Android package
 * installer. Android always asks the user to confirm the install.
 */
object Updates {
    const val REPO = "kengineerog/phonetrainerapp"
    const val API_LATEST = "https://api.github.com/repos/$REPO/releases/latest"
    const val KEY_AUTO = "auto_update"
    const val ACTION_INSTALL_RESULT = "com.iqmax.ima.INSTALL_RESULT"
    private const val CHANNEL = "ima_updates"
    private const val NOTIF_ID = 4201

    // state: idle | checking | uptodate | available | downloading | ready | installing | installed | error
    @Volatile var state: String = "idle"
        private set
    @Volatile var latestVersion: String = ""
        private set
    @Volatile var verified: String = ""
        private set
    @Volatile var message: String = ""
        private set
    @Volatile var progress: Int = -1
        private set
    @Volatile var lastCheck: Long = 0L
        private set

    private var assetUrl: String = ""
    private var assetSize: Long = 0L
    private var assetSha256: String = ""
    private val busy = AtomicBoolean(false)

    fun versionName(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "0"
    } catch (e: Exception) { "0" }

    fun autoDownload(ctx: Context): Boolean = Storage.prefs(ctx).getBoolean(KEY_AUTO, true)

    fun setAutoDownload(ctx: Context, on: Boolean) {
        Storage.prefs(ctx).edit().putBoolean(KEY_AUTO, on).apply()
    }

    fun updateDir(ctx: Context): File = File(ctx.filesDir, "updates").apply { mkdirs() }

    /** True when release version [remote] is newer than installed version [local] (numeric dot parts; the rule runs in the Rust core since v1.49.6, [versionNewer]). */
    fun isNewer(remote: String, local: String): Boolean = versionNewer(remote, local)

    fun statusText(ctx: Context): String {
        val local = versionName(ctx)
        val lines = ArrayList<String>()
        lines.add("Installed: v$local · source: github.com/$REPO")
        when (state) {
            "idle" -> lines.add("Not checked yet. Auto-download is ${if (autoDownload(ctx)) "ON" else "OFF"}.")
            "checking" -> lines.add("Checking GitHub for the latest release…")
            "uptodate" -> lines.add(message.ifEmpty { "Up to date: v$local" })
            "available" -> lines.add(message + (if (autoDownload(ctx)) "" else " Auto-download is OFF."))
            "downloading" -> lines.add("Downloading v$latestVersion… ${progress.coerceAtLeast(0)}%")
            "ready", "installing", "installed" -> lines.add(message)
            else -> lines.add(message.ifEmpty { "Update check failed." })
        }
        if (lastCheck > 0) lines.add("Last check: " + SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(lastCheck)))
        return lines.joinToString("\n")
    }

    fun canDownload(): Boolean = state == "available"
    fun canInstall(): Boolean = state == "ready"

    /** Called when the app starts: checks GitHub; downloads when auto-download is ON. */
    fun autoStart(ctx: Context) {
        check(ctx)
    }

    /** Check GitHub for the latest release. Returns false when another update task is running. */
    fun check(ctx: Context): Boolean {
        val app = ctx.applicationContext
        if (!busy.compareAndSet(false, true)) return false
        state = "checking"; message = ""; progress = -1
        thread(name = "ima-update-check") {
            var startDownload = false
            try {
                val (code, body) = httpGet(API_LATEST)
                lastCheck = System.currentTimeMillis()
                when {
                    code == 404 -> fail("No GitHub release is published yet. Try again after the next release.")
                    code == 403 || code == 429 -> fail("GitHub API rate limit reached (HTTP $code). Try again later.")
                    code != 200 -> fail("GitHub check failed: HTTP $code")
                    else -> {
                        val o = JSONObject(body)
                        val tag = o.optString("tag_name", "").trim()
                        val remote = tag.removePrefix("v").removePrefix("V")
                        val local = versionName(app)
                        if (remote.isEmpty()) fail("The GitHub release has no version tag.")
                        else if (!isNewer(remote, local)) {
                            latestVersion = remote
                            verified = ""
                            assetUrl = ""
                            assetSize = 0L
                            assetSha256 = ""
                            state = "uptodate"
                            message = "Up to date: v$local (latest release: v$remote)."
                            cleanOldDownloads(app, keep = null)
                        } else {
                            val asset = findApkAsset(o)
                            if (asset == null) fail("Release v$remote has no APK file.")
                            else {
                                latestVersion = remote
                                assetUrl = asset.optString("browser_download_url", "")
                                assetSize = asset.optLong("size", 0L)
                                assetSha256 = asset.optString("digest", "").removePrefix("sha256:").trim()
                                val cached = File(updateDir(app), apkName(remote))
                                // The cached APK's hash comes from the Rust core (v1.49.6) and the reuse
                                // decision is the pure helper cachedApkHit (v1.49.7; named hit codes and
                                // cachedApkNeedsHash since v1.49.8, host-tested). An unreadable cache (null
                                // hash) is a cache miss, so the check still succeeds and offers the download
                                // again. The hash is computed only when the release lists a digest and the
                                // size matches (cachedApkNeedsHash, one owner for the size rule with
                                // cachedApkHit); with no release digest an unreadable cached file with the
                                // right size shows "size verified".
                                val cachedLen = cached.length()
                                val cachedSha = if (cachedApkNeedsHash(cachedLen, assetSize, assetSha256)) cachedSha256(cached) else null
                                val hit = cachedApkHit(cachedLen, assetSize, cachedSha, assetSha256)
                                if (hit != CACHE_MISS) {
                                    verified = cachedApkVerified(hit)
                                    progress = 100
                                    state = "ready"
                                    message = "Update v$remote is downloaded (${fmtBytes(cachedLen)}, $verified). Tap Install update."
                                } else {
                                    state = "available"
                                    message = "Update v$remote available (${fmtBytes(assetSize)})."
                                    if (autoDownload(app)) startDownload = true
                                }
                            }
                        }
                    }
                }
                if (startDownload) downloadAndVerify(app)
            } catch (t: Throwable) {
                fail("Update check failed: ${t.message ?: t.javaClass.simpleName}")
            } finally {
                busy.set(false)
            }
        }
        return true
    }

    /** Download the update found by [check]. Returns false when there is nothing to download or a task is running. */
    fun download(ctx: Context): Boolean {
        val app = ctx.applicationContext
        if (state == "ready") return false
        if (state != "available") return false
        if (!busy.compareAndSet(false, true)) return false
        thread(name = "ima-update-download") {
            try {
                downloadAndVerify(app)
            } finally {
                busy.set(false)
            }
        }
        return true
    }

    private fun downloadAndVerify(app: Context) {
        val remote = latestVersion
        val url = assetUrl
        if (remote.isEmpty() || url.isEmpty()) { fail("No update URL. Tap Check now first."); return }
        val dir = updateDir(app)
        val target = File(dir, apkName(remote))
        val tmp = File(dir, apkName(remote) + ".part")
        state = "downloading"; progress = 0; message = ""; verified = ""
        var done = 0L
        try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 20000
            c.readTimeout = 60000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "IMA-Trainer/" + versionName(app) + " (Android)")
            c.setRequestProperty("Accept", "application/octet-stream")
            val code = c.responseCode
            if (code != 200) throw RuntimeException("HTTP $code")
            val total = c.contentLengthLong.takeIf { it > 0 } ?: assetSize
            val md = MessageDigest.getInstance("SHA-256")
            c.inputStream.use { ins ->
                FileOutputStream(tmp).use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        md.update(buf, 0, n)
                        done += n
                        if (total > 0) progress = ((done * 100) / total).toInt().coerceIn(0, 100)
                    }
                    out.fd.sync()
                }
            }
            c.disconnect()
            if (done <= 0) throw RuntimeException("empty file")
            if (assetSize > 0 && done != assetSize) throw RuntimeException("size mismatch (got $done bytes, release lists $assetSize)")
            val got = md.digest().joinToString("") { "%02x".format(it) }
            if (assetSha256.isNotEmpty() && !got.equals(assetSha256, ignoreCase = true)) throw RuntimeException("SHA-256 mismatch")
            verified = if (assetSha256.isNotEmpty()) "SHA-256 verified" else "size verified, no SHA-256 digest published"
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) throw RuntimeException("cannot store the APK")
            progress = 100
            state = "ready"
            message = "Update v$remote downloaded (${fmtBytes(done)}, $verified). Tap Install update."
            cleanOldDownloads(app, keep = target)
            notifyReady(app, remote)
        } catch (t: Throwable) {
            runCatching { tmp.delete() }
            fail("Download failed: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    /** Hand the downloaded APK to the Android package installer. */
    fun install(act: MainActivity) {
        if (state != "ready") {
            act.toast(when (state) {
                "available" -> "Download the update first"
                "checking", "downloading" -> "Update task is still running"
                "installing" -> "Android installer is already open"
                "installed" -> "Update installed; restart IMA Trainer"
                "uptodate" -> "Already on the latest version"
                else -> "No downloaded update. Tap Check now"
            })
            return
        }
        if (!act.packageManager.canRequestPackageInstalls()) {
            act.toast("Allow 'Install unknown apps' for IMA Trainer, then tap Install again")
            try {
                act.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${act.packageName}")))
            } catch (e: Exception) {
                act.toast("Cannot open the install permission screen: ${e.message}")
            }
            return
        }
        if (!busy.compareAndSet(false, true)) { act.toast("An update task is running"); return }
        val app = act.applicationContext
        state = "installing"; message = "Starting the Android installer…"
        thread(name = "ima-update-install") {
            try {
                val f = File(updateDir(app), apkName(latestVersion))
                if (!f.exists()) throw RuntimeException("downloaded APK is missing; tap Check now")
                val pi = app.packageManager.packageInstaller
                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
                params.setSize(f.length())
                val id = pi.createSession(params)
                var committed = false
                try {
                    pi.openSession(id).use { session ->
                        session.openWrite("base.apk", 0, f.length()).use { out ->
                            FileInputStream(f).use { it.copyTo(out, 64 * 1024) }
                            session.fsync(out)
                        }
                        val res = Intent(app, UpdateInstallReceiver::class.java).setAction(ACTION_INSTALL_RESULT)
                        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                        val pending = PendingIntent.getBroadcast(app, id, res, flags)
                        session.commit(pending.intentSender)
                        committed = true
                    }
                } finally {
                    if (!committed) runCatching { pi.abandonSession(id) }
                }
                message = "Confirm the update in the Android dialog."
            } catch (t: Throwable) {
                fail("Install could not start: ${t.message ?: t.javaClass.simpleName}")
            } finally {
                busy.set(false)
            }
        }
    }

    /** Result callback from the package installer broadcast. */
    internal fun onInstallStatus(context: Context, status: Int, msg: String) {
        val detail = msg.trim().ifEmpty { "status $status" }
        when (status) {
            PackageInstaller.STATUS_SUCCESS -> {
                state = "installed"
                message = "Update v$latestVersion installed. Restart IMA Trainer to use the new version."
                verified = ""
                runCatching { File(updateDir(context), apkName(latestVersion)).delete() }
            }
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                state = "installing"
                message = "Confirm the update in the Android dialog."
            }
            PackageInstaller.STATUS_FAILURE_ABORTED, PackageInstaller.STATUS_FAILURE_BLOCKED,
            PackageInstaller.STATUS_FAILURE_CONFLICT -> {
                val stillThere = File(updateDir(context), apkName(latestVersion)).exists()
                state = if (stillThere) "ready" else "error"
                message = "Install did not complete: $detail. You can tap Install update again."
            }
            else -> {
                state = "error"
                message = "Install failed: $detail"
            }
        }
    }

    private fun fail(msg: String) {
        state = "error"
        message = msg
        progress = -1
    }

    private fun apkName(version: String): String = "IMA-Trainer-$version.apk"

    private fun findApkAsset(release: JSONObject): JSONObject? {
        val assets = release.optJSONArray("assets") ?: return null
        var fallback: JSONObject? = null
        for (i in 0 until assets.length()) {
            val a = assets.optJSONObject(i) ?: continue
            val name = a.optString("name", "")
            if (!name.endsWith(".apk", ignoreCase = true)) continue
            if (name.startsWith("IMA-Trainer")) return a
            if (fallback == null) fallback = a
        }
        return fallback
    }

    private fun cleanOldDownloads(app: Context, keep: File?) {
        runCatching {
            val keepPath = keep?.canonicalPath
            updateDir(app).listFiles()?.forEach { f ->
                if (keepPath == null || f.canonicalPath != keepPath) f.delete()
            }
        }
    }

    /** SHA-256 of a cached update APK, computed by the Rust core (`CoreNative.sha256File`); null when the core cannot read it (treated as a cache miss). */
    private fun cachedSha256(f: File): String? {
        val h = CoreNative.sha256File(f.absolutePath)
        return if (h.ok && h.sha256.isNotEmpty()) h.sha256 else null
    }

    private fun httpGet(url: String): Pair<Int, String> {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000
        c.readTimeout = 30000
        c.instanceFollowRedirects = true
        c.setRequestProperty("User-Agent", "IMA-Trainer (Android)")
        c.setRequestProperty("Accept", "application/vnd.github+json")
        c.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        val code = c.responseCode
        val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        c.disconnect()
        return Pair(code, body)
    }

    private fun notifyReady(ctx: Context, remote: String) {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "IMA updates", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val open = PendingIntent.getActivity(ctx, 20,
                Intent(ctx, MainActivity::class.java).putExtra(MainActivity.EXTRA_OPEN_TAB, 7)
                    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("IMA Trainer update v$remote downloaded")
                .setContentText("Verified. Tap to open Settings and install.")
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            nm.notify(NOTIF_ID, n)
        } catch (e: Exception) {
            // The notification is optional; the download is still reported on the Settings screen.
        }
    }
}

/** Receives the package installer result and launches its confirmation dialog when asked. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: ""
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            val confirm: Intent? = if (Build.VERSION.SDK_INT >= 33) {
                intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
            } else {
                @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_INTENT)
            }
            if (confirm != null) {
                confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                runCatching { context.startActivity(confirm) }.onFailure {
                    Updates.onInstallStatus(context, PackageInstaller.STATUS_FAILURE, "cannot open the installer dialog: ${it.message}")
                }
            } else {
                Updates.onInstallStatus(context, PackageInstaller.STATUS_FAILURE, "installer confirmation intent missing")
            }
            return
        }
        Updates.onInstallStatus(context, status, msg)
    }
}
