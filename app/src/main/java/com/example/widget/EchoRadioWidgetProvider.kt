package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.RepeatMode
import com.example.player.MediaPlaybackService
import com.example.player.PlaybackManager
import java.util.Locale

class EchoRadioWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (widgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(widgetId, buildWidgetViews(context, appWidgetManager, widgetId))
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        appWidgetManager.updateAppWidget(appWidgetId, buildWidgetViews(context, appWidgetManager, appWidgetId))
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == AppWidgetManager.ACTION_APPWIDGET_UPDATE) {
            updateAllWidgets(context)
        }
    }

    companion object {
        private const val COMPACT_HEIGHT_THRESHOLD_DP = 92

        fun hasActiveWidgets(context: Context): Boolean {
            return runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, EchoRadioWidgetProvider::class.java)
                manager.getAppWidgetIds(component).isNotEmpty()
            }.getOrDefault(false)
        }

        fun updateAllWidgets(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, EchoRadioWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) return
                for (id in ids) {
                    manager.updateAppWidget(id, buildWidgetViews(context, manager, id))
                }
            }
        }

        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            return runCatching {
                val manager = AppWidgetManager.getInstance(context)
                if (!manager.isRequestPinAppWidgetSupported) return false
                val provider = ComponentName(context, EchoRadioWidgetProvider::class.java)
                manager.requestPinAppWidget(provider, null, null)
            }.getOrDefault(false)
        }

        private fun buildWidgetViews(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int
        ): RemoteViews {
            val fullViews = buildRemoteViews(context, isCompact = false)
            val compactViews = buildRemoteViews(context, isCompact = true)

            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                RemoteViews(
                    mapOf(
                        SizeF(180f, 56f) to compactViews,
                        SizeF(250f, 100f) to fullViews
                    )
                )
            } else {
                val minHeight = manager.getAppWidgetOptions(widgetId)
                    .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 110)
                if (minHeight in 1..COMPACT_HEIGHT_THRESHOLD_DP) compactViews else fullViews
            }
        }

        private fun buildRemoteViews(context: Context, isCompact: Boolean): RemoteViews {
            val playback = PlaybackManager.getInstance(context)
            val track = playback.currentTrack.value
            val state = playback.playbackState.value
            val liveTitle = playback.liveRadioTitle.value
            val repeatMode = playback.repeatMode.value

            val layoutRes = if (isCompact) R.layout.widget_echo_radio_compact else R.layout.widget_echo_radio
            val views = RemoteViews(context.packageName, layoutRes)

            val hasError = track != null && state.errorMessage != null
            val isLiveRadio = track?.isRadioStation == true

            val statusText = when {
                track == null -> "ECHO RADIO"
                hasError -> "SIGNAL ERROR"
                isLiveRadio && state.isPlaying -> "ON AIR"
                isLiveRadio && state.isBuffering -> "TUNING..."
                state.isBuffering -> "BUFFERING..."
                state.isPlaying -> "NOW PLAYING"
                else -> "PAUSED"
            }
            val statusColor = when {
                hasError -> 0xFFE06469.toInt()
                isLiveRadio && state.isPlaying -> 0xFFFF8589.toInt()
                else -> 0xFFECF3F1.toInt()
            }

            val titleText = when {
                track == null -> "No signal selected"
                isLiveRadio && !liveTitle.isNullOrBlank() -> liveTitle
                else -> track.title
            }
            val artistText = when {
                track == null -> "Tap to open Echo Radio"
                hasError -> state.errorMessage.orEmpty()
                isLiveRadio && !liveTitle.isNullOrBlank() -> "${track.title} · DJ ${track.artist}"
                isLiveRadio -> "DJ: ${track.artist}"
                else -> track.artist
            }

            val timeText = when {
                track == null -> "--:--"
                hasError -> "ERR"
                isLiveRadio -> "LIVE"
                state.durationMs > 0L -> "${formatClock(state.positionMs)}/${formatClock(state.durationMs)}"
                else -> if (state.positionMs > 0L) formatClock(state.positionMs) else "00:00"
            }

            val progressValue = when {
                track == null || hasError -> 0
                isLiveRadio -> if (state.isPlaying) 1000 else 0
                state.durationMs > 0L -> ((state.positionMs * 1000L) / state.durationMs).toInt().coerceIn(0, 1000)
                else -> 0
            }

            views.setTextViewText(R.id.widget_status, statusText)
            views.setTextColor(R.id.widget_status, if (isCompact && !hasError && !(isLiveRadio && state.isPlaying)) 0xFF4BE8C9.toInt() else statusColor)
            views.setTextViewText(R.id.widget_title, titleText)
            views.setTextViewText(R.id.widget_artist, artistText)
            views.setTextColor(R.id.widget_artist, if (hasError) 0xFFE06469.toInt() else 0xFF9EB0AA.toInt())
            views.setTextViewText(R.id.widget_time, timeText)
            views.setProgressBar(R.id.widget_progress, 1000, progressValue, false)

            val favIcon = if (track?.isFavorite == true) {
                R.drawable.ic_widget_diamond_heart_filled
            } else {
                R.drawable.ic_widget_diamond_heart_outline
            }
            views.setImageViewResource(R.id.widget_fav_btn, favIcon)

            if (!isCompact) {
                val modeIcon = if (isLiveRadio) R.drawable.ic_widget_radio else R.drawable.ic_widget_note
                views.setImageViewResource(R.id.widget_mode_icon, modeIcon)

                if (track == null) {
                    views.setViewVisibility(R.id.widget_source_badge, View.GONE)
                } else {
                    val (badgeText, isAlertBadge, badgeTextColor) = when {
                        hasError -> Triple("ERR", true, 0xFFFF8589.toInt())
                        isLiveRadio -> Triple(
                            track.folderName?.takeIf { it.isNotBlank() } ?: "LIVE",
                            state.isPlaying,
                            if (state.isPlaying) 0xFFFFA3A6.toInt() else 0xFF4BE8C9.toInt()
                        )
                        state.isUsingOfflineFile && track.isStream -> Triple("OFFLINE", false, 0xFF4BE8C9.toInt())
                        track.isStream -> Triple("STREAM", false, 0xFF7DD8FF.toInt())
                        else -> Triple("LOCAL", false, 0xFF4BE8C9.toInt())
                    }
                    views.setViewVisibility(R.id.widget_source_badge, View.VISIBLE)
                    views.setTextViewText(R.id.widget_source_badge, badgeText)
                    views.setTextColor(R.id.widget_source_badge, badgeTextColor)
                    views.setInt(
                        R.id.widget_source_badge,
                        "setBackgroundResource",
                        if (isAlertBadge) R.drawable.widget_badge_live_bg else R.drawable.widget_badge_bg
                    )
                }

                val repeatIcon = when (repeatMode) {
                    RepeatMode.OFF -> R.drawable.ic_widget_repeat_off
                    RepeatMode.ALL -> R.drawable.ic_widget_repeat_all
                    RepeatMode.ONE -> R.drawable.ic_widget_repeat_one
                }
                views.setImageViewResource(R.id.widget_repeat_btn, repeatIcon)
                views.setOnClickPendingIntent(
                    R.id.widget_repeat_btn,
                    controlPendingIntent(context, MediaPlaybackService.ACTION_CYCLE_REPEAT, 205)
                )
            }

            val playIcon = if (state.isPlaying || state.isBuffering) R.drawable.ic_media_pause else R.drawable.ic_media_play
            views.setImageViewResource(R.id.widget_play_pause_btn, playIcon)

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                200,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_content_area, openAppPending)
            if (!isCompact) {
                views.setOnClickPendingIntent(R.id.widget_header_area, openAppPending)
            }

            views.setOnClickPendingIntent(
                R.id.widget_prev_btn,
                controlPendingIntent(context, MediaPlaybackService.ACTION_PREV, 201)
            )
            views.setOnClickPendingIntent(
                R.id.widget_play_pause_btn,
                controlPendingIntent(context, MediaPlaybackService.ACTION_PLAY_PAUSE, 202)
            )
            views.setOnClickPendingIntent(
                R.id.widget_next_btn,
                controlPendingIntent(context, MediaPlaybackService.ACTION_NEXT, 203)
            )
            views.setOnClickPendingIntent(
                R.id.widget_fav_btn,
                controlPendingIntent(context, MediaPlaybackService.ACTION_TOGGLE_FAVORITE, 204)
            )
            return views
        }

        private fun formatClock(ms: Long): String {
            val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }

        private fun controlPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
            val intent = Intent(context, MediaPlaybackService::class.java).apply {
                this.action = action
            }
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            } else {
                PendingIntent.getService(
                    context,
                    requestCode,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
        }
    }
}
