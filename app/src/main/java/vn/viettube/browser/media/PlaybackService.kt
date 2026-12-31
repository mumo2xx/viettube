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

class PlaybackService : Service() {

    companion object {
        private const val CHANNEL_ID = "viettube_playback"
        private const val NOTIF_ID = 3001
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
            } catch (_: Exception) {
            }
        }

        fun update(playing: Boolean, title: String) {
            instance?.applyState(playing, title)
        }

        fun stop(ctx: Context) {
            try {
                ctx.stopService(Intent(ctx, PlaybackService::class.java))
            } catch (_: Exception) {
            }
        }
    }

    private var session: MediaSession? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var playing = false
    private var title = "VietTube"

    override fun onCreate() {
        super.onCreate()
        instance = this
        createChannel()
        session = MediaSession(this, "VietTube").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    commandHandler?.invoke("play")
                    applyState(true, title)
                }

                override fun onPause() {
                    commandHandler?.invoke("pause")
                    applyState(false, title)
                }

                override fun onSkipToNext() {
                    commandHandler?.invoke("next")
                }

                override fun onSkipToPrevious() {
                    commandHandler?.invoke("prev")
                }

                override fun onStop() {
                    commandHandler?.invoke("pause")
                    applyState(false, title)
                }
            })
            isActive = true
        }
        val n = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, n)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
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

    private fun applyState(isPlaying: Boolean, newTitle: String) {
        playing = isPlaying
        title = newTitle
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        if (isPlaying) {
            if (wakeLock == null && pm != null) {
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "viettube:playback")
                wakeLock?.setReferenceCounted(false)
            }
            if (wakeLock?.isHeld == false) wakeLock?.acquire(3 * 60 * 60 * 1000L)
        } else {
            if (wakeLock?.isHeld == true) wakeLock?.release()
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
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.notify(NOTIF_ID, buildNotification())
        } catch (_: Exception) {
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
