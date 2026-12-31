package vn.viettube.browser.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import vn.viettube.browser.MainActivity
import vn.viettube.browser.diag.Diagnostics

class PlaybackService : Service() {

    companion object {
        private const val CHANNEL_ID = "viettube_playback"
        private const val NOTIF_ID = 3001
        private const val WAKE_TIMEOUT_MS = 6 * 60 * 60 * 1000L
        const val ACTION_PLAY_PAUSE = "vn.viettube.browser.PLAY_PAUSE"
        const val ACTION_NEXT = "vn.viettube.browser.NEXT"
        const val ACTION_PREV = "vn.viettube.browser.PREV"

        @Volatile
        var commandHandler: ((String) -> Unit)? = null

        @Volatile
        private var instance: PlaybackService? = null

        fun start(ctx: Context) {
            try {
                val i = Intent(ctx, PlaybackService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.startForegroundService(i)
                else ctx.startService(i)
            } catch (e: Exception) {
                Diagnostics.log("SVC", "start-error " + e.javaClass.simpleName)
            }
        }

        fun update(playing: Boolean, title: String) {
            instance?.applyState(playing, title)
        }

        fun stop(ctx: Context) {
            try {
                Diagnostics.log("SVC", "stop-requested")
                ctx.stopService(Intent(ctx, PlaybackService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    private var session: MediaSession? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var playing = false
    private var title = "VietTube"
    private var lastNotified = ""

    override fun onCreate() {
        super.onCreate()
        instance = this
        Diagnostics.log("SVC", "onCreate")
        createChannel()
        session = MediaSession(this, "VietTube").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    Diagnostics.log("MEDIA", "session onPlay")
                    commandHandler?.invoke("play")
                    applyState(true, title)
                }

                override fun onPause() {
                    Diagnostics.log("MEDIA", "session onPause")
                    commandHandler?.invoke("pause")
                    applyState(false, title)
                }

                override fun onSkipToNext() {
                    Diagnostics.log("MEDIA", "session onSkipToNext")
                    commandHandler?.invoke("next")
                }

                override fun onSkipToPrevious() {
                    Diagnostics.log("MEDIA", "session onSkipToPrevious")
                    commandHandler?.invoke("prev")
                }

                override fun onStop() {
                    Diagnostics.log("MEDIA", "session onStop")
                    commandHandler?.invoke("pause")
                    applyState(false, title)
                }
            })
            isActive = true
        }
        startForegroundSafe(buildNotification())
    }

    private fun startForegroundSafe(n: Notification) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIF_ID, n)
            }
        } catch (e: Exception) {
            Diagnostics.log("SVC", "startForeground-error " + e.javaClass.simpleName)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Giu service o che do foreground neu bi khoi dong lai
        startForegroundSafe(buildNotification())
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> {
                if (playing) {
                    commandHandler?.invoke("pause")
                    applyState(false, title)
                } else {
                    commandHandler?.invoke("play")
                    applyState(true, title)
                }
            }
            ACTION_NEXT -> commandHandler?.invoke("next")
            ACTION_PREV -> commandHandler?.invoke("prev")
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        Diagnostics.log("SVC", "onTaskRemoved (giu phien phat)")
        super.onTaskRemoved(rootIntent)
    }

    private fun applyState(isPlaying: Boolean, newTitle: String) {
        val changed = (isPlaying != playing) || (newTitle != title)
        playing = isPlaying
        title = newTitle
        if (changed) Diagnostics.log("MEDIA", "state playing=" + isPlaying + " title-len=" + newTitle.length)

        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (isPlaying) {
            if (wakeLock == null && pm != null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "viettube:playback")
                wakeLock?.setReferenceCounted(false)
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(WAKE_TIMEOUT_MS)
                Diagnostics.log("POWER", "wakelock acquired (timeout 6h)")
            }
        } else {
            if (wakeLock?.isHeld == true) {
                wakeLock?.release()
                Diagnostics.log("POWER", "wakelock released")
            }
        }
        try {
            session?.setPlaybackState(
                PlaybackState.Builder()
                    .setActions(
                        PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                            PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_SKIP_TO_NEXT or
                            PlaybackState.ACTION_SKIP_TO_PREVIOUS
                    )
                    .setState(
                        if (isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                        PlaybackState.PLAYBACK_POSITION_UNKNOWN,
                        if (isPlaying) 1f else 0f
                    )
                    .build()
            )
        } catch (_: Exception) {
        }
        val key = isPlaying.toString() + "|" + title
        if (key != lastNotified) {
            lastNotified = key
            try {
                val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                nm?.notify(NOTIF_ID, buildNotification())
            } catch (_: Exception) {
            }
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(CHANNEL_ID, "Phát phương tiện", NotificationManager.IMPORTANCE_LOW)
            ch.description = "Điều khiển phát video YouTube"
            ch.setShowBadge(false)
            (getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager)?.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(): Notification {
        val open = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        var piFlags = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) piFlags = piFlags or PendingIntent.FLAG_IMMUTABLE
        val contentPi = PendingIntent.getActivity(this, 0, open, piFlags)
        val playPausePi = PendingIntent.getService(this, 1, Intent(this, PlaybackService::class.java).setAction(ACTION_PLAY_PAUSE), piFlags)
        val nextPi = PendingIntent.getService(this, 2, Intent(this, PlaybackService::class.java).setAction(ACTION_NEXT), piFlags)
        val prevPi = PendingIntent.getService(this, 3, Intent(this, PlaybackService::class.java).setAction(ACTION_PREV), piFlags)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID)
        else Notification.Builder(this)

        val iconRes = if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val label = if (playing) "Tạm dừng" else "Phát"

        builder.setContentTitle(title.ifBlank { "VietTube" })
            .setContentText(if (playing) "Đang phát" else "Đã tạm dừng")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentIntent(contentPi)
            .setOngoing(playing)
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_previous, "Video trước", prevPi).build())
            .addAction(Notification.Action.Builder(iconRes, label, playPausePi).build())
            .addAction(Notification.Action.Builder(android.R.drawable.ic_media_next, "Video tiếp", nextPi).build())

        val style = Notification.MediaStyle().setShowActionsInCompactView(0, 1, 2)
        session?.let { style.setMediaSession(it.sessionToken) }
        builder.setStyle(style)
        return builder.build()
    }

    override fun onDestroy() {
        Diagnostics.log("SVC", "onDestroy")
        if (wakeLock?.isHeld == true) wakeLock?.release()
        try {
            session?.release()
        } catch (_: Exception) {
        }
        session = null
        instance = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
