package com.iqmax.ima

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import org.json.JSONObject
import java.io.File

/** Foreground service that keeps native binary training alive with pause/resume/stop controls. */
class TrainingService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var lastNotif = 0L
    private val ticker = object : Runnable {
        override fun run() {
            val st = Engine.refreshStatus()
            updateNotification(st)
            if (!Engine.training && !starting) {
                stopForegroundCompat()
                stopSelf()
                return
            }
            handler.postDelayed(this, 1000)
        }
    }
    private var starting = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "IMA training", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun stopForegroundCompat() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) stopForeground(STOP_FOREGROUND_REMOVE)
        else @Suppress("DEPRECATION") stopForeground(true)
    }

    private fun buildNotification(text: String, paused: Boolean): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val b = Notification.Builder(this, CHANNEL)
            .setContentTitle("IMA Trainer")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
        if (paused) {
            val resume = PendingIntent.getService(this, 1, Intent(this, TrainingService::class.java).setAction(ACTION_RESUME), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            b.addAction(Notification.Action.Builder(null, "Resume", resume).build())
        } else {
            val pause = PendingIntent.getService(this, 2, Intent(this, TrainingService::class.java).setAction(ACTION_PAUSE), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            b.addAction(Notification.Action.Builder(null, "Pause", pause).build())
        }
        val stop = PendingIntent.getService(this, 3, Intent(this, TrainingService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        b.addAction(Notification.Action.Builder(null, "Stop", stop).build())
        return b.build()
    }

    private fun updateNotification(st: JSONObject) {
        val now = System.currentTimeMillis()
        if (now - lastNotif < 900) return
        lastNotif = now
        val state = st.optString("state", Engine.phase)
        val tokens = st.optLong("tokensThisRun", 0)
        val chunks = st.optLong("chunksDone", 0)
        val target = st.optLong("chunksTarget", 0)
        val loss = st.optDouble("loss", -1.0)
        val tps = st.optDouble("tokensPerSec", 0.0)
        val txt = when (state) {
            "paused" -> "Paused · $chunks/${if (target > 0) target else "∞"} chunks · loss ${if (loss > 0) String.format("%.3f", loss) else "–"}"
            "running" -> run {
                val next = st.optDouble("lossNext", -1.0)
                val eta = if (target > chunks && tps > 0 && chunks > 0) ((target - chunks) * (tokens.toDouble() / chunks) / tps).toLong() else -1L
                "$chunks/${if (target > 0) target else "∞"} chunks · ${String.format("%.2f", tps)} tok/s · loss ${if (loss > 0) String.format("%.3f", loss) else "–"}" +
                    " (next ${if (next > 0) String.format("%.3f", next) else "–"})" +
                    (if (eta >= 0) " · ETA ${String.format("%d:%02d", eta / 60, eta % 60)}" else "")
            }
            else -> "State: $state"
        }
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIF_ID, buildNotification(txt, state == "paused"))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START
        when (action) {
            ACTION_START -> {
                starting = true
                startForeground(NOTIF_ID, buildNotification("Starting binary training session…", false))
                val p = Storage.prefs(this)
                val tokenPath = p.getString("train_token_file", "") ?: ""
                val tokenUriStr = p.getString("train_token_uri", "") ?: ""
                val tokenFile = File(tokenPath)
                val maxChunks = p.getInt("train_max_chunks", 4)
                val chunkTokens = p.getInt("train_chunk_tokens", 16)
                val ckptEvery = p.getInt("train_ckpt_every", 2)
                val resumeTokens = p.getLong("train_resume_tokens", 0L)
                val name = p.getString("train_ckpt_name", "run") ?: "run"
                starting = false
                if (tokenUriStr.isNotEmpty()) {
                    // Tokenized stream on the SAF tree (microSD): the native reader uses its file descriptor.
                    Engine.startTrainingUri(android.net.Uri.parse(tokenUriStr), maxChunks, chunkTokens, ckptEvery, resumeTokens, name) { st ->
                        updateNotification(st)
                        handler.postDelayed(ticker, 900)
                    }
                } else if (!tokenFile.exists()) {
                    updateNotification(JSONObject().put("state", "error: token file missing"))
                } else {
                    Engine.startTraining(tokenFile, maxChunks, chunkTokens, ckptEvery, resumeTokens, name) { st ->
                        updateNotification(st)
                        handler.postDelayed(ticker, 900)
                    }
                }
                handler.postDelayed(ticker, 600)
            }
            ACTION_PAUSE -> { Engine.pause(true); }
            ACTION_RESUME -> { Engine.pause(false); }
            ACTION_STOP -> { Engine.stop(); }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        super.onDestroy()
    }

    companion object {
        const val CHANNEL = "ima_training"
        const val NOTIF_ID = 4101
        const val ACTION_START = "com.iqmax.ima.START"
        const val ACTION_PAUSE = "com.iqmax.ima.PAUSE"
        const val ACTION_RESUME = "com.iqmax.ima.RESUME"
        const val ACTION_STOP = "com.iqmax.ima.STOP"
    }
}
