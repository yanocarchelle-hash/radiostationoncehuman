package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TrackEntity
import com.example.player.PlaybackState
import com.example.ui.theme.AnomalyCrimson
import com.example.ui.theme.BadgeOffline
import com.example.ui.theme.BadgeStream
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.HairlineSubtle
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianTableBg
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StardustTeal
import com.example.ui.theme.StardustTealBright
import com.example.ui.theme.StardustTealGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DjRadioSection(
    stations: List<TrackEntity>,
    currentTrack: TrackEntity?,
    playbackState: PlaybackState,
    liveRadioTitle: String?,
    isOnline: Boolean,
    isTuning: Boolean,
    isWideLayout: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    onTuneInNew: (url: String, stationName: String, djName: String, frequency: String, tuneNow: Boolean) -> Unit,
    onStationClick: (TrackEntity) -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onEditStation: (TrackEntity) -> Unit,
    onDeleteStation: (TrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboard = LocalClipboardManager.current

    var streamUrl by remember { mutableStateOf("") }
    var stationName by remember { mutableStateOf("") }
    var djName by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("") }

    val isUrlValid = remember(streamUrl) {
        val trimmed = streamUrl.trim()
        trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
    }

    val isCurrentRadio = currentTrack?.isRadioStation == true
    val isOnAir = isCurrentRadio && playbackState.isPlaying
    val isCurrentRadioError = isCurrentRadio && playbackState.errorMessage != null

    Column(modifier = modifier.fillMaxSize()) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isWideLayout) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("radio_open_sidebar_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = stringResource(R.string.cd_menu),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.width(8.dp))
            }

            Icon(
                imageVector = Icons.Filled.Radio,
                contentDescription = null,
                tint = StardustTealBright,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "DJ RADIO INPUT",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            // Live ON AIR / TUNING / ERROR / STANDBY pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(2.dp))
                    .background(
                        if (isOnAir || isCurrentRadioError) AnomalyCrimson.copy(alpha = 0.25f)
                        else ObsidianElevated.copy(alpha = 0.7f)
                    )
                    .border(
                        1.dp,
                        if (isOnAir || isCurrentRadioError) DangerCoral else HairlineBorder,
                        RoundedCornerShape(2.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .background(
                            color = when {
                                isOnAir -> DangerCoral
                                isCurrentRadioError -> DangerCoral
                                isCurrentRadio && playbackState.isBuffering -> StardustTealBright
                                !isOnline -> TextMuted
                                else -> BadgeOffline
                            },
                            shape = CircleShape
                        )
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = when {
                        isOnAir -> "ON AIR"
                        isCurrentRadioError -> "ERROR"
                        isCurrentRadio && playbackState.isBuffering -> "TUNING"
                        !isOnline -> "OFFLINE"
                        else -> "STANDBY"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isOnAir || isCurrentRadioError) TextPrimary else TextSecondary
                )
            }

            IconButton(
                onClick = onOpenStorageSettings,
                modifier = Modifier.testTag("radio_settings_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Tune,
                    contentDescription = "Playback and offline settings",
                    tint = TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!isOnline) {
                item(key = "offline_banner") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(3.dp))
                            .background(AnomalyCrimson.copy(alpha = 0.16f))
                            .border(1.dp, DangerCoral.copy(alpha = 0.55f), RoundedCornerShape(3.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WifiOff,
                            contentDescription = null,
                            tint = DangerCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "No internet connection. Reconnect to tune into a DJ's live radio broadcast.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }

            // Active Radio Receiver Readout when a DJ station is tuned in
            if (isCurrentRadio && currentTrack != null) {
                item(key = "active_tuner_card") {
                    ActiveRadioReadoutCard(
                        station = currentTrack,
                        playbackState = playbackState,
                        liveRadioTitle = liveRadioTitle,
                        onTogglePlayPause = onTogglePlayPause,
                        onRetry = { onStationClick(currentTrack) },
                        onToggleFavorite = { onToggleFavorite(currentTrack) }
                    )
                }
            }

            // DJ Radio Stream Input Card
            item(key = "radio_input_card") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(3.dp))
                        .background(ObsidianTableBg)
                        .border(1.dp, HairlineBorder.copy(alpha = 0.85f), RoundedCornerShape(3.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        StardustTealGlow.copy(alpha = 0.55f),
                                        ObsidianElevated.copy(alpha = 0.6f)
                                    )
                                )
                            )
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height(16.dp)
                                .background(StardustTealBright)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "TUNE A DJ BROADCAST",
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                    }

                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Paste another DJ's live radio URL (Icecast, Shoutcast, MP3, AAC, OGG, .pls, or .m3u) to play it here.",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = streamUrl,
                            onValueChange = { streamUrl = it },
                            label = { Text("Radio Stream URL") },
                            placeholder = { Text("https://dj-station.example/live.mp3") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val pasted = clipboard.getText()?.text?.trim().orEmpty()
                                        if (pasted.isNotEmpty()) streamUrl = pasted
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentPaste,
                                        contentDescription = "Paste stream URL",
                                        tint = StardustTealBright,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            colors = radioFieldColors(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dj_radio_url_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        if (isWideLayout) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = stationName,
                                    onValueChange = { stationName = it },
                                    label = { Text("Station Name (Optional)") },
                                    placeholder = { Text("Late Night Echo") },
                                    singleLine = true,
                                    colors = radioFieldColors(),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .testTag("dj_radio_station_input")
                                )
                                OutlinedTextField(
                                    value = djName,
                                    onValueChange = { djName = it },
                                    label = { Text("DJ / Host (Optional)") },
                                    placeholder = { Text("DJ Name") },
                                    singleLine = true,
                                    colors = radioFieldColors(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dj_radio_host_input")
                                )
                                OutlinedTextField(
                                    value = frequency,
                                    onValueChange = { frequency = it },
                                    label = { Text("Channel / Freq") },
                                    placeholder = { Text("104.7 FM") },
                                    singleLine = true,
                                    colors = radioFieldColors(),
                                    modifier = Modifier
                                        .weight(0.75f)
                                        .testTag("dj_radio_freq_input")
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = stationName,
                                onValueChange = { stationName = it },
                                label = { Text("Station Name (Optional)") },
                                placeholder = { Text("Late Night Echo") },
                                singleLine = true,
                                colors = radioFieldColors(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dj_radio_station_input")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = djName,
                                    onValueChange = { djName = it },
                                    label = { Text("DJ / Host") },
                                    placeholder = { Text("DJ Name") },
                                    singleLine = true,
                                    colors = radioFieldColors(),
                                    modifier = Modifier
                                        .weight(1.2f)
                                        .testTag("dj_radio_host_input")
                                )
                                OutlinedTextField(
                                    value = frequency,
                                    onValueChange = { frequency = it },
                                    label = { Text("Freq / Ch") },
                                    placeholder = { Text("104.7 FM") },
                                    singleLine = true,
                                    colors = radioFieldColors(),
                                    modifier = Modifier
                                        .weight(0.9f)
                                        .testTag("dj_radio_freq_input")
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TacticalActionButton(
                                label = if (isTuning) "Tuning..." else stringResource(R.string.action_tune_in),
                                icon = Icons.Filled.Podcasts,
                                onClick = {
                                    if (isUrlValid && !isTuning) {
                                        onTuneInNew(streamUrl, stationName, djName, frequency, true)
                                        streamUrl = ""
                                        stationName = ""
                                        djName = ""
                                        frequency = ""
                                    }
                                },
                                highlighted = isUrlValid,
                                testTag = "dj_radio_tune_now_button",
                                modifier = Modifier.weight(1.1f)
                            )

                            TacticalActionButton(
                                label = stringResource(R.string.action_save_station),
                                icon = Icons.Filled.BookmarkAdd,
                                onClick = {
                                    if (isUrlValid && !isTuning) {
                                        onTuneInNew(streamUrl, stationName, djName, frequency, false)
                                        streamUrl = ""
                                        stationName = ""
                                        djName = ""
                                        frequency = ""
                                    }
                                },
                                highlighted = false,
                                testTag = "dj_radio_save_station_button",
                                modifier = Modifier.weight(0.9f)
                            )
                        }
                    }
                }
            }

            // Saved DJ Stations Header
            item(key = "stations_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "SAVED DJ FREQUENCIES",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Text(
                        text = "${stations.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = StardustTealBright
                    )
                }
            }

            if (stations.isEmpty()) {
                item(key = "stations_empty") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(3.dp))
                            .background(ObsidianTableBg)
                            .border(1.dp, HairlineSubtle, RoundedCornerShape(3.dp))
                            .padding(horizontal = 24.dp, vertical = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Radio,
                            contentDescription = null,
                            tint = TextMuted,
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "NO DJ FREQUENCIES SAVED",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Enter a live DJ radio URL above and tap Tune In Now or Save Station.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(stations, key = { it.id }) { station ->
                    val isSelected = currentTrack?.id == station.id
                    DjStationRow(
                        station = station,
                        isCurrent = isSelected,
                        isPlaying = isSelected && playbackState.isPlaying,
                        isBuffering = isSelected && playbackState.isBuffering,
                        hasError = isSelected && playbackState.errorMessage != null,
                        onClick = { onStationClick(station) },
                        onToggleFavorite = { onToggleFavorite(station) },
                        onAddToPlaylist = { onAddToPlaylist(station) },
                        onEdit = { onEditStation(station) },
                        onDelete = { onDeleteStation(station) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveRadioReadoutCard(
    station: TrackEntity,
    playbackState: PlaybackState,
    liveRadioTitle: String?,
    onTogglePlayPause: () -> Unit,
    onRetry: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val isPlaying = playbackState.isPlaying
    val isBuffering = playbackState.isBuffering
    val errorMessage = playbackState.errorMessage
    val hasError = errorMessage != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(
                Brush.horizontalGradient(
                    colors = if (hasError) {
                        listOf(
                            AnomalyCrimson.copy(alpha = 0.28f),
                            ObsidianTableBg
                        )
                    } else {
                        listOf(
                            StardustTealGlow.copy(alpha = 0.65f),
                            ObsidianTableBg
                        )
                    }
                )
            )
            .border(
                1.dp,
                if (hasError) DangerCoral.copy(alpha = 0.8f) else StardustTeal.copy(alpha = 0.7f),
                RoundedCornerShape(3.dp)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        when {
            isPlaying -> SignalBarsIndicator(modifier = Modifier.padding(end = 10.dp))
            hasError -> Icon(
                imageVector = Icons.Filled.ErrorOutline,
                contentDescription = null,
                tint = DangerCoral,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(22.dp)
            )
            else -> Icon(
                imageVector = Icons.Filled.Podcasts,
                contentDescription = null,
                tint = StardustTealBright,
                modifier = Modifier
                    .padding(end = 10.dp)
                    .size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        isPlaying -> "NOW ON AIR"
                        hasError -> "STREAM ERROR"
                        isBuffering -> "CONNECTING..."
                        else -> "PAUSED"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = when {
                        isPlaying -> StardustTealBright
                        hasError -> DangerCoral
                        else -> TextSecondary
                    }
                )
                if (!station.folderName.isNullOrBlank()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = station.folderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = BadgeStream
                    )
                }
            }
            Text(
                text = station.title,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (hasError) errorMessage.orEmpty() else liveRadioTitle ?: "DJ: ${station.artist}",
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    hasError -> DangerCoral
                    liveRadioTitle != null -> StardustTealBright
                    else -> TextSecondary
                },
                maxLines = if (hasError) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        IconButton(onClick = onToggleFavorite) {
            DiamondHeartIcon(
                filled = station.isFavorite,
                size = 18.dp,
                tint = if (station.isFavorite) StardustTealBright else TextSecondary
            )
        }

        if (hasError) {
            IconButton(
                onClick = onRetry,
                modifier = Modifier.testTag("active_radio_retry_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = "Retry radio stream",
                    tint = DangerCoral,
                    modifier = Modifier.size(22.dp)
                )
            }
        } else {
            IconButton(
                onClick = onTogglePlayPause,
                modifier = Modifier.testTag("active_radio_play_pause_button")
            ) {
                if (isBuffering) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = StardustTealBright
                    )
                } else {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause radio" else "Play radio",
                        tint = TextPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun DjStationRow(
    station: TrackEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    hasError: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(
                when {
                    hasError -> AnomalyCrimson.copy(alpha = 0.16f)
                    isCurrent -> StardustTealGlow.copy(alpha = 0.42f)
                    else -> ObsidianTableBg
                }
            )
            .border(
                width = 1.dp,
                color = when {
                    hasError -> DangerCoral.copy(alpha = 0.7f)
                    isCurrent -> StardustTeal
                    else -> HairlineSubtle
                },
                shape = RoundedCornerShape(3.dp)
            )
            .clickable(onClick = onClick)
            .testTag("dj_station_row_${station.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(60.dp)
                .background(if (isCurrent) StardustTealBright else Color.Transparent)
        )

        IconButton(onClick = onToggleFavorite) {
            DiamondHeartIcon(
                filled = station.isFavorite,
                size = 16.dp,
                tint = when {
                    station.isFavorite -> StardustTealBright
                    isCurrent -> TextPrimary
                    else -> TextSecondary
                }
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = 8.dp, horizontal = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = station.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium
                    ),
                    color = if (isCurrent) StardustTealBright else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!station.folderName.isNullOrBlank()) {
                    Text(
                        text = station.folderName,
                        style = MaterialTheme.typography.labelSmall,
                        color = BadgeStream,
                        modifier = Modifier
                            .border(1.dp, BadgeStream.copy(alpha = 0.55f), RoundedCornerShape(2.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = when {
                    hasError -> "DJ: ${station.artist} · ERROR (Tap to retry)"
                    isPlaying -> "DJ: ${station.artist} · ON AIR"
                    isBuffering -> "DJ: ${station.artist} · TUNING"
                    else -> "DJ: ${station.artist} · LIVE"
                },
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    hasError -> DangerCoral
                    isPlaying -> BadgeOffline
                    else -> TextMuted
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isBuffering) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(16.dp),
                strokeWidth = 2.dp,
                color = StardustTealBright
            )
        } else if (isPlaying) {
            SignalBarsIndicator(modifier = Modifier.padding(end = 6.dp))
        } else if (hasError) {
            Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = "Tap to retry",
                tint = DangerCoral,
                modifier = Modifier
                    .padding(end = 6.dp)
                    .size(18.dp)
            )
        }

        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Station options",
                    tint = TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = ObsidianElevated
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.action_add_to_playlist), color = TextPrimary) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null, tint = TextSecondary) },
                    onClick = {
                        menuExpanded = false
                        onAddToPlaylist()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Edit Station", color = TextPrimary) },
                    leadingIcon = { Icon(Icons.Filled.Edit, null, tint = StardustTealBright) },
                    onClick = {
                        menuExpanded = false
                        onEdit()
                    }
                )
                HorizontalDivider(color = HairlineSubtle)
                DropdownMenuItem(
                    text = { Text("Remove Station", color = DangerCoral) },
                    leadingIcon = { Icon(Icons.Filled.DeleteOutline, null, tint = DangerCoral) },
                    onClick = {
                        menuExpanded = false
                        onDelete()
                    }
                )
            }
        }
    }
}

@Composable
private fun SignalBarsIndicator(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "signal_bars")
    val p1 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "bar1"
    )
    val p2 by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.3f,
        animationSpec = infiniteRepeatable(tween(540, easing = LinearEasing), RepeatMode.Reverse),
        label = "bar2"
    )
    val p3 by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
        label = "bar3"
    )

    Row(
        modifier = modifier.height(18.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        listOf(p1, p2, p3).forEach { frac ->
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height((16 * frac).dp.coerceAtLeast(4.dp))
                    .background(StardustTealBright, RoundedCornerShape(1.dp))
            )
        }
    }
}

@Composable
private fun radioFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = StardustTeal,
    unfocusedBorderColor = HairlineBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = StardustTealBright,
    focusedLabelColor = StardustTealBright,
    unfocusedLabelColor = TextMuted,
    focusedPlaceholderColor = TextMuted,
    unfocusedPlaceholderColor = TextMuted,
    focusedContainerColor = ObsidianVoid.copy(alpha = 0.5f),
    unfocusedContainerColor = ObsidianVoid.copy(alpha = 0.4f)
)
