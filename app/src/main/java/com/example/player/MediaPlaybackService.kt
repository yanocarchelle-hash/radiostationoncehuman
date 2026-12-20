package com.example.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState as SessionPlaybackState
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class MediaPlaybackService : Service() {

    private lateinit var playbackManager: PlaybackManager
    private lateinit var notificationManager: NotificationManager
    private lateinit var mediaSession: MediaSession
    private var artworkBitmap: Bitmap? = null
    private var isInForeground = false

    override fun onCreate() {
        super.onCreate()
        playbackManager = PlaybackManager.getInstance(this)
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        artworkBitmap = buildArtworkBitmap()

        ensureNotificationChannel()

        mediaSession = MediaSession(this, "EchoRadioMediaSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    playbackManager.togglePlayPause()
                }

                override fun onPause() {
                    playbackManager.engine.pause()
                }

                override fun onSkipToNext() {
                    playbackManager.playNext()
                }

                override fun onSkipToPrevious() {
                    playbackManager.playPrevious()
                }

                override fun onSeekTo(pos: Long) {
                    playbackManager.seekTo(pos)
                }

                override fun onStop() {
                    playbackManager.stopAndDismissNotification()
                }
            })
            isActive = true
        }

        playbackManager.registerServiceCallback { shouldShow, isPlayingOrBuffering ->
            if (!shouldShow) {
                stopForegroundCompat(removeNotification = true)
                notificationManager.cancel(NOTIFICATION_ID)
                mediaSession.isActive = false
                stopSelf()
            } else {
                mediaSession.isActive = true
                updateMediaSession()
                val notification = buildNotification()
                if (isPlayingOrBuffering) {
                    startForegroundCompat(notification)
                } else {
                    if (isInForeground) {
                        stopForegroundCompat(removeNotification = false)
                    }
                    runCatching { notificationManager.notify(NOTIFICATION_ID, notification) }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY_PAUSE -> playbackManager.togglePlayPause()
            ACTION_PREV -> playbackManager.playPrevious()
            ACTION_NEXT -> playbackManager.playNext()
            ACTION_TOGGLE_FAVORITE -> playbackManager.toggleFavoriteCurrent()
            ACTION_CYCLE_REPEAT -> playbackManager.cycleRepeatMode()
            ACTION_STOP -> {
                playbackManager.stopAndDismissNotification()
                return START_NOT_STICKY
            }
        }

        val track = playbackManager.currentTrack.value
        val state = playbackManager.playbackState.value
        if (track == null || state.currentTrackId == null) {
            // Satisfy Android O+ startForegroundService contract before shutting down if triggered with no track
            val placeholder = buildNotification()
            startForegroundCompat(placeholder)
            stopForegroundCompat(removeNotification = true)
            stopSelf()
            return START_NOT_STICKY
        }

        mediaSession.isActive = true
        updateMediaSession()
        val notification = buildNotification()
        if (state.isPlaying || state.isBuffering) {
            startForegroundCompat(notification)
        } else {
            if (!isInForeground) {
                // Ensure startForegroundService() caller never triggers ForegroundServiceDidNotStartInTimeException
                startForegroundCompat(notification)
                stopForegroundCompat(removeNotification = false)
            }
            runCatching { notificationManager.notify(NOTIFICATION_ID, notification) }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        playbackManager.registerServiceCallback(null)
        runCatching {
            mediaSession.isActive = false
            mediaSession.release()
        }
        artworkBitmap?.recycle()
        artworkBitmap = null
        super.onDestroy()
    }

    private fun updateMediaSession() {
        val track = playbackManager.currentTrack.value
        val state = playbackManager.playbackState.value
        val liveTitle = playbackManager.liveRadioTitle.value

        val title = when {
            track == null -> getString(R.string.app_name)
            track.isRadioStation && !liveTitle.isNullOrBlank() -> liveTitle
            else -> track.title
        }
        val artist = when {
            track == null -> "No signal selected"
            track.isRadioStation && !liveTitle.isNullOrBlank() -> "${track.title} · DJ ${track.artist}"
            track.isRadioStation -> "DJ: ${track.artist}"
            else -> track.artist
        }

        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, artist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, track?.folderName ?: getString(R.string.app_name))
            .putLong(MediaMetadata.METADATA_KEY_DURATION, if (track?.isRadioStation == true) -1L else state.durationMs)
            .apply {
                artworkBitmap?.let { putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, it) }
            }
            .build()
        mediaSession.setMetadata(metadata)

        val sessionState = when {
            state.isBuffering -> SessionPlaybackState.STATE_BUFFERING
            state.isPlaying -> SessionPlaybackState.STATE_PLAYING
            track != null -> SessionPlaybackState.STATE_PAUSED
            else -> SessionPlaybackState.STATE_STOPPED
        }

        val actions = SessionPlaybackState.ACTION_PLAY or
            SessionPlaybackState.ACTION_PAUSE or
            SessionPlaybackState.ACTION_PLAY_PAUSE or
            SessionPlaybackState.ACTION_SKIP_TO_NEXT or
            SessionPlaybackState.ACTION_SKIP_TO_PREVIOUS or
            SessionPlaybackState.ACTION_STOP or
            if (state.durationMs > 0L) SessionPlaybackState.ACTION_SEEK_TO else 0L

        mediaSession.setPlaybackState(
            SessionPlaybackState.Builder()
                .setActions(actions)
                .setState(sessionState, state.positionMs, if (state.isPlaying) 1f else 0f)
                .build()
        )
    }

    private fun buildNotification(): Notification {
        val track = playbackManager.currentTrack.value
        val state = playbackManager.playbackState.value
        val liveTitle = playbackManager.liveRadioTitle.value

        val title = when {
            track == null -> getString(R.string.app_name)
            track.isRadioStation && !liveTitle.isNullOrBlank() -> liveTitle
            else -> track.title
        }
        val subtitle = when {
            track == null -> "Tap to open Echo Radio"
            track.isRadioStation && state.isPlaying -> "ON AIR · ${track.title} · DJ ${track.artist}"
            track.isRadioStation -> "RADIO · ${track.title} · DJ ${track.artist}"
            state.isBuffering -> "Buffering · ${track.artist}"
            playbackManager.playbackState.value.isUsingOfflineFile -> "${track.artist} · Offline"
            track.isStream -> "${track.artist} · Stream"
            else -> track.artist
        }

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_prev),
            getString(R.string.cd_previous),
            servicePendingIntent(ACTION_PREV, 101)
        ).build()

        val playPauseIcon = if (state.isPlaying || state.isBuffering) R.drawable.ic_media_pause else R.drawable.ic_media_play
        val playPauseLabel = getString(if (state.isPlaying) R.string.cd_pause else R.string.cd_play)
        val playPauseAction = Notification.Action.Builder(
            Icon.createWithResource(this, playPauseIcon),
            playPauseLabel,
            servicePendingIntent(ACTION_PLAY_PAUSE, 102)
        ).build()

        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_next),
            getString(R.string.cd_next),
            servicePendingIntent(ACTION_NEXT, 103)
        ).build()

        val closeAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_close),
            getString(R.string.cd_close),
            servicePendingIntent(ACTION_STOP, 104)
        ).build()

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(R.drawable.ic_stat_echo_radio)
            .setColor(0xFF22C1A3.toInt())
            .setContentTitle(title)
            .setContentText(subtitle)
            .setSubText(track?.folderName ?: getString(R.string.app_name))
            .setContentIntent(contentPendingIntent)
            .setDeleteIntent(servicePendingIntent(ACTION_STOP, 105))
            .setLargeIcon(artworkBitmap)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(state.isPlaying || state.isBuffering)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(closeAction)
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun servicePendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, MediaPlaybackService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isInForeground = true
    }

    private fun stopForegroundCompat(removeNotification: Boolean) {
        if (removeNotification) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            stopForeground(STOP_FOREGROUND_DETACH)
        }
        isInForeground = false
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_playback),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Generates a sleek Once Human obsidian-teal diamond emblem bitmap for the notification card.
     */
    private fun buildArtworkBitmap(): Bitmap {
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                intArrayOf(0xFF145249.toInt(), 0xFF0E1D1B.toInt(), 0xFF0B0E0D.toInt()),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        val diamondPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF22C1A3.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        val path = Path().apply {
            moveTo(size * 0.5f, size * 0.2f)
            lineTo(size * 0.8f, size * 0.5f)
            lineTo(size * 0.5f, size * 0.8f)
            lineTo(size * 0.2f, size * 0.5f)
            close()
        }
        canvas.drawPath(path, diamondPaint)

        val centerBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFECF3F1.toInt() }
        val sideBar = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF4BE8C9.toInt() }
        canvas.drawRect(size * 0.47f, size * 0.34f, size * 0.53f, size * 0.66f, centerBar)
        canvas.drawRect(size * 0.37f, size * 0.42f, size * 0.43f, size * 0.58f, sideBar)
        canvas.drawRect(size * 0.57f, size * 0.42f, size * 0.63f, size * 0.58f, sideBar)
        return bmp
    }

    companion object {
        const val CHANNEL_ID = "echo_radio_playback"
        const val NOTIFICATION_ID = 4107

        const val ACTION_PLAY_PAUSE = "com.example.action.PLAY_PAUSE"
        const val ACTION_PREV = "com.example.action.PREV"
        const val ACTION_NEXT = "com.example.action.NEXT"
        const val ACTION_TOGGLE_FAVORITE = "com.example.action.TOGGLE_FAVORITE"
        const val ACTION_CYCLE_REPEAT = "com.example.action.CYCLE_REPEAT"
        const val ACTION_STOP = "com.example.action.STOP"
        const val ACTION_SYNC = "com.example.action.SYNC"

        fun startOrUpdate(context: Context) {
            val intent = Intent(context, MediaPlaybackService::class.java).apply { action = ACTION_SYNC }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure {
                runCatching { context.startService(intent) }
            }
        }
    }
}
