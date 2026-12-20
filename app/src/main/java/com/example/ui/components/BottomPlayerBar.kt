package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.RepeatMode
import com.example.data.TrackEntity
import com.example.player.PlaybackState
import com.example.ui.theme.BadgeOffline
import com.example.ui.theme.BadgeStream
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StardustTeal
import com.example.ui.theme.StardustTealBright
import com.example.ui.theme.StardustTealDim
import com.example.ui.theme.StardustTealGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun BottomPlayerBar(
    currentTrack: TrackEntity?,
    playbackState: PlaybackState,
    repeatMode: RepeatMode,
    isWideLayout: Boolean,
    isDownloadingCurrent: Boolean,
    liveRadioTitle: String? = null,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenAddToPlaylist: (TrackEntity) -> Unit,
    onDownloadOffline: (TrackEntity) -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var showVolumePopover by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        ObsidianVoid.copy(alpha = 0.88f),
                        StardustTealGlow.copy(alpha = 0.25f),
                        ObsidianVoid.copy(alpha = 0.96f)
                    )
                )
            )
            .navigationBarsPadding()
    ) {
        // Full-width thin glowing progress line with vertical white thumb marker (|)
        ScrubberProgressLine(
            positionMs = playbackState.positionMs,
            durationMs = playbackState.durationMs,
            bufferPercent = playbackState.bufferPercent,
            enabled = currentTrack != null && playbackState.durationMs > 0L,
            onSeekTo = onSeekTo
        )

        if (isWideLayout) {
            // Exact landscape horizontal layout matching Once Human screenshot
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left: scrolling song-artist + tiny quick-action icons
                Column(modifier = Modifier.weight(1.2f)) {
                    TrackTitleLine(
                        currentTrack = currentTrack,
                        playbackState = playbackState,
                        liveRadioTitle = liveRadioTitle
                    )
                    QuickPlayerActions(
                        currentTrack = currentTrack,
                        playbackState = playbackState,
                        isDownloadingCurrent = isDownloadingCurrent,
                        showVolumePopover = showVolumePopover,
                        onShowVolumeChange = { showVolumePopover = it },
                        onToggleFavorite = onToggleFavorite,
                        onOpenAddToPlaylist = onOpenAddToPlaylist,
                        onDownloadOffline = onDownloadOffline,
                        onToggleMute = onToggleMute,
                        onVolumeChange = onVolumeChange
                    )
                }

                // Center: Repeat | Prev | Play/Pause (glowing teal circle) | Next
                TransportControls(
                    isPlaying = playbackState.isPlaying,
                    isBuffering = playbackState.isBuffering,
                    repeatMode = repeatMode,
                    onCycleRepeat = onCycleRepeat,
                    onPrevious = onPrevious,
                    onTogglePlayPause = onTogglePlayPause,
                    onNext = onNext,
                    modifier = Modifier.weight(1f)
                )

                // Right: tabular time display 00:05/04:15
                Box(
                    modifier = Modifier.weight(1.2f),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    TimeReadout(playbackState = playbackState, isStream = currentTrack?.isStream == true)
                }
            }
        } else {
            // Compact portrait mobile layout so nothing truncates or collides
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        TrackTitleLine(
                            currentTrack = currentTrack,
                            playbackState = playbackState,
                            liveRadioTitle = liveRadioTitle
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    TimeReadout(playbackState = playbackState, isStream = currentTrack?.isStream == true)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    QuickPlayerActions(
                        currentTrack = currentTrack,
                        playbackState = playbackState,
                        isDownloadingCurrent = isDownloadingCurrent,
                        showVolumePopover = showVolumePopover,
                        onShowVolumeChange = { showVolumePopover = it },
                        onToggleFavorite = onToggleFavorite,
                        onOpenAddToPlaylist = onOpenAddToPlaylist,
                        onDownloadOffline = onDownloadOffline,
                        onToggleMute = onToggleMute,
                        onVolumeChange = onVolumeChange
                    )
                    TransportControls(
                        isPlaying = playbackState.isPlaying,
                        isBuffering = playbackState.isBuffering,
                        repeatMode = repeatMode,
                        onCycleRepeat = onCycleRepeat,
                        onPrevious = onPrevious,
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onNext
                    )
                }
            }
        }
    }
}

@Composable
private fun ScrubberProgressLine(
    positionMs: Long,
    durationMs: Long,
    bufferPercent: Int,
    enabled: Boolean,
    onSeekTo: (Long) -> Unit
) {
    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val progress = if (dragging) {
        dragFraction
    } else if (durationMs > 0L) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(22.dp)
            .pointerInput(enabled, durationMs) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSeekTo((frac * durationMs).toLong())
                }
            }
            .pointerInput(enabled, durationMs) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    },
                    onDragEnd = {
                        onSeekTo((dragFraction * durationMs).toLong())
                        dragging = false
                    },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            val midY = size.height * 0.5f
            // Track base hairline
            drawLine(
                color = HairlineBorder.copy(alpha = 0.9f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.5.dp.toPx()
            )
            // Buffer track for streams
            if (bufferPercent in 1..99 && durationMs > 0L) {
                drawLine(
                    color = StardustTealGlow.copy(alpha = 0.9f),
                    start = Offset(0f, midY),
                    end = Offset(size.width * (bufferPercent / 100f), midY),
                    strokeWidth = 2.dp.toPx()
                )
            }
            // Active played fill
            val thumbX = size.width * progress
            if (thumbX > 0f) {
                drawLine(
                    brush = Brush.horizontalGradient(
                        colors = listOf(StardustTealDim, StardustTealBright),
                        startX = 0f,
                        endX = thumbX
                    ),
                    start = Offset(0f, midY),
                    end = Offset(thumbX, midY),
                    strokeWidth = 2.dp.toPx()
                )
            }
            // Crisp vertical white thumb bar matching screenshot
            val markerX = thumbX.coerceIn(2.dp.toPx(), (size.width - 2.dp.toPx()).coerceAtLeast(2.dp.toPx()))
            drawLine(
                color = TextPrimary,
                start = Offset(markerX, midY - 7.dp.toPx()),
                end = Offset(markerX, midY + 7.dp.toPx()),
                strokeWidth = 2.5.dp.toPx()
            )
        }
    }
}

@Composable
private fun TrackTitleLine(
    currentTrack: TrackEntity?,
    playbackState: PlaybackState,
    liveRadioTitle: String?
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (currentTrack != null) {
            val isLiveRadioOnAir = currentTrack.isRadioStation && playbackState.isPlaying
            val sourceColor = when {
                isLiveRadioOnAir -> DangerCoral
                currentTrack.isRadioStation -> BadgeStream
                playbackState.isUsingOfflineFile -> BadgeOffline
                currentTrack.isStream -> BadgeStream
                else -> BadgeOffline
            }
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(sourceColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            val displayText = when {
                currentTrack.isRadioStation && !liveRadioTitle.isNullOrBlank() ->
                    "LIVE · $liveRadioTitle (${currentTrack.title})"
                currentTrack.isRadioStation ->
                    "ON AIR · ${currentTrack.title} - ${currentTrack.artist}"
                else -> "${currentTrack.title} - ${currentTrack.artist}"
            }
            Text(
                text = displayText,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1,
                modifier = Modifier.basicMarquee(iterations = Int.MAX_VALUE)
            )
        } else {
            Text(
                text = "No signal selected",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickPlayerActions(
    currentTrack: TrackEntity?,
    playbackState: PlaybackState,
    isDownloadingCurrent: Boolean,
    showVolumePopover: Boolean,
    onShowVolumeChange: (Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenAddToPlaylist: (TrackEntity) -> Unit,
    onDownloadOffline: (TrackEntity) -> Unit,
    onToggleMute: () -> Unit,
    onVolumeChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
            onClick = onToggleFavorite,
            enabled = currentTrack != null,
            modifier = Modifier.testTag("player_favorite_button")
        ) {
            DiamondHeartIcon(
                filled = currentTrack?.isFavorite == true,
                size = 18.dp,
                tint = when {
                    currentTrack == null -> TextMuted.copy(alpha = 0.4f)
                    currentTrack.isFavorite -> StardustTealBright
                    else -> TextSecondary
                }
            )
        }

        IconButton(
            onClick = { currentTrack?.let(onOpenAddToPlaylist) },
            enabled = currentTrack != null,
            modifier = Modifier.testTag("player_add_playlist_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.PlaylistAdd,
                contentDescription = stringResource(R.string.action_add_to_playlist),
                tint = if (currentTrack != null) TextSecondary else TextMuted.copy(alpha = 0.4f),
                modifier = Modifier.size(20.dp)
            )
        }

        if (currentTrack != null && currentTrack.isStream && !currentTrack.isRadioStation) {
            IconButton(
                onClick = { if (!currentTrack.hasOfflineCopy && !isDownloadingCurrent) onDownloadOffline(currentTrack) },
                modifier = Modifier.testTag("player_offline_button")
            ) {
                when {
                    isDownloadingCurrent -> CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = StardustTealBright
                    )
                    currentTrack.hasOfflineCopy -> Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = stringResource(R.string.offline_ready),
                        tint = BadgeOffline,
                        modifier = Modifier.size(18.dp)
                    )
                    else -> Icon(
                        imageVector = Icons.Filled.CloudDownload,
                        contentDescription = stringResource(R.string.action_save_offline),
                        tint = BadgeStream,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Box {
            IconButton(
                onClick = { onShowVolumeChange(!showVolumePopover) },
                modifier = Modifier.testTag("player_volume_button")
            ) {
                Icon(
                    imageVector = if (playbackState.isMuted || playbackState.volume <= 0.01f) {
                        Icons.AutoMirrored.Filled.VolumeOff
                    } else {
                        Icons.AutoMirrored.Filled.VolumeUp
                    },
                    contentDescription = stringResource(R.string.cd_volume),
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = showVolumePopover,
                onDismissRequest = { onShowVolumeChange(false) },
                containerColor = ObsidianElevated
            ) {
                Column(
                    modifier = Modifier
                        .width(200.dp)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (playbackState.isMuted) "Muted" else "Volume ${(playbackState.volume * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = if (playbackState.isMuted) "Unmute" else "Mute",
                            style = MaterialTheme.typography.labelSmall,
                            color = StardustTealBright,
                            modifier = Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .clickable(onClick = onToggleMute)
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                    Slider(
                        value = if (playbackState.isMuted) 0f else playbackState.volume,
                        onValueChange = onVolumeChange,
                        colors = SliderDefaults.colors(
                            thumbColor = TextPrimary,
                            activeTrackColor = StardustTeal,
                            inactiveTrackColor = HairlineBorder
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun TransportControls(
    isPlaying: Boolean,
    isBuffering: Boolean,
    repeatMode: RepeatMode,
    onCycleRepeat: () -> Unit,
    onPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier.testTag("player_repeat_button")
        ) {
            Icon(
                imageVector = if (repeatMode == RepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = stringResource(R.string.cd_repeat),
                tint = if (repeatMode == RepeatMode.OFF) TextMuted else StardustTealBright,
                modifier = Modifier.size(20.dp)
            )
        }

        IconButton(
            onClick = onPrevious,
            modifier = Modifier.testTag("player_prev_button")
        ) {
            Icon(
                imageVector = Icons.Filled.SkipPrevious,
                contentDescription = stringResource(R.string.cd_previous),
                tint = TextPrimary,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.width(6.dp))

        // Glowing Mint-Teal circular Play/Pause button matching screenshot
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(StardustTealBright, StardustTeal)
                    )
                )
                .border(1.dp, StardustTealBright.copy(alpha = 0.65f), CircleShape)
                .clickable(onClick = onTogglePlayPause)
                .testTag("player_play_pause_button"),
            contentAlignment = Alignment.Center
        ) {
            if (isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    strokeWidth = 2.5.dp,
                    color = TextPrimary
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(if (isPlaying) R.string.cd_pause else R.string.cd_play),
                    tint = Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        Spacer(modifier = Modifier.width(6.dp))

        IconButton(
            onClick = onNext,
            modifier = Modifier.testTag("player_next_button")
        ) {
            Icon(
                imageVector = Icons.Filled.SkipNext,
                contentDescription = stringResource(R.string.cd_next),
                tint = TextPrimary,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun TimeReadout(playbackState: PlaybackState, isStream: Boolean) {
    val totalStr = when {
        playbackState.durationMs > 0L -> formatDuration(playbackState.durationMs)
        isStream -> "LIVE"
        else -> "00:00"
    }
    Text(
        text = "${formatDuration(playbackState.positionMs).replace("--:--", "00:00")}/$totalStr",
        style = MaterialTheme.typography.labelMedium,
        color = TextPrimary,
        maxLines = 1
    )
}
