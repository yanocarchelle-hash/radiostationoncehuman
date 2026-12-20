package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Stream
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.PlaybackMode
import com.example.data.PlaylistWithCount
import com.example.data.TrackEntity
import com.example.ui.theme.BadgeOffline
import com.example.ui.theme.BadgeStream
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StardustTeal
import com.example.ui.theme.StardustTealBright
import com.example.ui.theme.StardustTealGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
private fun OnceHumanDialogFrame(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .background(ObsidianSurface)
                .border(1.dp, HairlineBorder, RoundedCornerShape(4.dp))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianElevated.copy(alpha = 0.8f))
                    .padding(start = 18.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                IconButton(onClick = onDismiss) {
                    StylizedCloseIcon(size = 18.dp, tint = TextSecondary)
                }
            }
            HorizontalDivider(thickness = 1.dp, color = HairlineBorder.copy(alpha = 0.7f))
            Column(modifier = Modifier.padding(18.dp)) {
                content()
            }
        }
    }
}

@Composable
private fun tacticalFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = StardustTeal,
    unfocusedBorderColor = HairlineBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    cursorColor = StardustTealBright,
    focusedLabelColor = StardustTealBright,
    unfocusedLabelColor = TextMuted,
    focusedPlaceholderColor = TextMuted,
    unfocusedPlaceholderColor = TextMuted
)

@Composable
fun AddSourceDialog(
    onDismiss: () -> Unit,
    onScanPhone: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenStreamLink: () -> Unit,
    onOpenDjRadio: () -> Unit
) {
    OnceHumanDialogFrame(title = "Add Music Source", onDismiss = onDismiss) {
        SourceOptionTile(
            title = "Scan Phone",
            subtitle = "Automatically find and add all music stored on your device",
            icon = Icons.Filled.Radar,
            onClick = {
                onDismiss()
                onScanPhone()
            },
            testTag = "source_scan_phone"
        )
        Spacer(modifier = Modifier.height(10.dp))
        SourceOptionTile(
            title = "DJ Radio Input",
            subtitle = "Tune into another DJ's live Icecast / Shoutcast radio URL",
            icon = Icons.Filled.Radio,
            onClick = {
                onDismiss()
                onOpenDjRadio()
            },
            testTag = "source_dj_radio"
        )
        Spacer(modifier = Modifier.height(10.dp))
        SourceOptionTile(
            title = "Audio Files",
            subtitle = "Select MP3, M4A, FLAC, WAV, OGG from phone storage",
            icon = Icons.Filled.AudioFile,
            onClick = {
                onDismiss()
                onPickFiles()
            },
            testTag = "source_pick_files"
        )
        Spacer(modifier = Modifier.height(10.dp))
        SourceOptionTile(
            title = "Music Folder",
            subtitle = "Scan a folder and subfolders using system picker",
            icon = Icons.Filled.CreateNewFolder,
            onClick = {
                onDismiss()
                onPickFolder()
            },
            testTag = "source_pick_folder"
        )
        Spacer(modifier = Modifier.height(10.dp))
        SourceOptionTile(
            title = "Stream Link",
            subtitle = "Add an http:// or https:// audio stream with offline option",
            icon = Icons.Filled.Link,
            onClick = {
                onDismiss()
                onOpenStreamLink()
            },
            testTag = "source_stream_link"
        )
    }
}

@Composable
private fun SourceOptionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(3.dp))
            .background(ObsidianVoid.copy(alpha = 0.7f))
            .border(1.dp, HairlineBorder, RoundedCornerShape(3.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .background(StardustTealGlow.copy(alpha = 0.65f), RoundedCornerShape(3.dp))
                .border(1.dp, StardustTeal.copy(alpha = 0.7f), RoundedCornerShape(3.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = StardustTealBright, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
fun AddStreamLinkDialog(
    onDismiss: () -> Unit,
    onAddStream: (url: String, title: String, artist: String, downloadOffline: Boolean) -> Unit
) {
    var url by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var artist by remember { mutableStateOf("") }
    var saveOffline by remember { mutableStateOf(false) }

    val isValidUrl = url.trim().let {
        it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
    }

    OnceHumanDialogFrame(title = "Add Stream Link", onDismiss = onDismiss) {
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Direct Audio / Radio URL") },
            placeholder = { Text("https://example.com/audio.mp3") },
            singleLine = true,
            colors = tacticalFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stream_url_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Song / Station Title (Optional)") },
            singleLine = true,
            colors = tacticalFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stream_title_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = artist,
            onValueChange = { artist = it },
            label = { Text("Artist / Source (Optional)") },
            singleLine = true,
            colors = tacticalFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stream_artist_input")
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { saveOffline = !saveOffline }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Save for Offline", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "Downloads audio file to device storage right away",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Switch(
                checked = saveOffline,
                onCheckedChange = { saveOffline = it },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = StardustTeal,
                    uncheckedThumbColor = TextMuted,
                    uncheckedTrackColor = ObsidianVoid
                )
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TacticalDialogButton(
                text = "Cancel",
                onClick = onDismiss,
                primary = false,
                enabled = true
            )
            Spacer(modifier = Modifier.width(10.dp))
            TacticalDialogButton(
                text = if (saveOffline) "Add & Save" else "Add Stream",
                onClick = {
                    if (isValidUrl) {
                        onAddStream(url, title, artist, saveOffline)
                        onDismiss()
                    }
                },
                primary = true,
                enabled = isValidUrl,
                testTag = "confirm_add_stream_button"
            )
        }
    }
}

@Composable
fun PlaylistNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    val valid = name.trim().isNotEmpty()

    OnceHumanDialogFrame(title = title, onDismiss = onDismiss) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Playlist Name") },
            singleLine = true,
            colors = tacticalFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("playlist_name_input")
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TacticalDialogButton("Cancel", onClick = onDismiss, primary = false, enabled = true)
            Spacer(modifier = Modifier.width(10.dp))
            TacticalDialogButton(
                text = confirmLabel,
                onClick = {
                    if (valid) {
                        onConfirm(name.trim())
                        onDismiss()
                    }
                },
                primary = true,
                enabled = valid,
                testTag = "confirm_playlist_name_button"
            )
        }
    }
}

@Composable
fun AddToPlaylistDialog(
    track: TrackEntity,
    playlists: List<PlaylistWithCount>,
    memberPlaylistIds: Set<Long>,
    onDismiss: () -> Unit,
    onToggleMembership: (playlistId: Long, isMember: Boolean) -> Unit,
    onCreatePlaylist: (String) -> Unit
) {
    var newName by remember { mutableStateOf("") }

    OnceHumanDialogFrame(title = "Assign to Playlist", onDismiss = onDismiss) {
        Text(
            text = track.title,
            style = MaterialTheme.typography.bodyMedium,
            color = StardustTealBright,
            maxLines = 1
        )
        Spacer(modifier = Modifier.height(10.dp))

        if (playlists.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((playlists.size.coerceAtMost(4) * 52).dp)
            ) {
                items(playlists, key = { it.playlist.id }) { item ->
                    val checked = item.playlist.id in memberPlaylistIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clickable { onToggleMembership(item.playlist.id, checked) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { onToggleMembership(item.playlist.id, checked) },
                            colors = CheckboxDefaults.colors(
                                checkedColor = StardustTeal,
                                uncheckedColor = TextMuted,
                                checkmarkColor = ObsidianVoid
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = item.playlist.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${item.trackCount}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextMuted
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }

        HorizontalDivider(thickness = 1.dp, color = HairlineBorder.copy(alpha = 0.6f))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("New Playlist") },
                singleLine = true,
                colors = tacticalFieldColors(),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            TacticalDialogButton(
                text = "Create",
                onClick = {
                    val trimmed = newName.trim()
                    if (trimmed.isNotEmpty()) {
                        onCreatePlaylist(trimmed)
                        newName = ""
                    }
                },
                primary = true,
                enabled = newName.trim().isNotEmpty()
            )
        }
    }
}

@Composable
fun StorageAndStreamDialog(
    playbackMode: PlaybackMode,
    isOnline: Boolean,
    offlineStorageBytes: Long,
    saveLocalCopyOnImport: Boolean,
    onDismiss: () -> Unit,
    onSelectMode: (PlaybackMode) -> Unit,
    onToggleSaveLocalCopy: (Boolean) -> Unit,
    onClearOfflineCache: () -> Unit,
    onPinWidget: () -> Unit
) {
    OnceHumanDialogFrame(title = "Offline & Stream Settings", onDismiss = onDismiss) {
        Text(
            text = "PLAYBACK SOURCE PRIORITY",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary
        )
        Spacer(modifier = Modifier.height(6.dp))

        PlaybackModeOption(
            title = "Auto (Offline First)",
            subtitle = "Uses cached/local files first, streams online if uncached",
            icon = Icons.Filled.Sync,
            selected = playbackMode == PlaybackMode.AUTO,
            onClick = { onSelectMode(PlaybackMode.AUTO) }
        )
        PlaybackModeOption(
            title = "Offline Only",
            subtitle = "Plays only local files and downloaded offline copies",
            icon = Icons.Filled.CloudOff,
            selected = playbackMode == PlaybackMode.OFFLINE_ONLY,
            onClick = { onSelectMode(PlaybackMode.OFFLINE_ONLY) }
        )
        PlaybackModeOption(
            title = "Stream First",
            subtitle = "Streams URLs directly whenever network is available",
            icon = Icons.Filled.Stream,
            selected = playbackMode == PlaybackMode.STREAM_FIRST,
            onClick = { onSelectMode(PlaybackMode.STREAM_FIRST) }
        )

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 12.dp),
            thickness = 1.dp,
            color = HairlineBorder.copy(alpha = 0.65f)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleSaveLocalCopy(!saveLocalCopyOnImport) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Copy Imported Files Offline",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
                Text(
                    "Keeps an internal backup copy even if files move",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Switch(
                checked = saveLocalCopyOnImport,
                onCheckedChange = onToggleSaveLocalCopy,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = TextPrimary,
                    checkedTrackColor = StardustTeal,
                    uncheckedThumbColor = TextMuted,
                    uncheckedTrackColor = ObsidianVoid
                )
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(3.dp))
                .background(ObsidianVoid.copy(alpha = 0.7f))
                .border(1.dp, HairlineBorder.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Offline Storage: ${formatBytes(offlineStorageBytes)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Network: ${if (isOnline) "Connected" else "Offline"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOnline) BadgeStream else BadgeOffline
                )
            }
            if (offlineStorageBytes > 0L) {
                Row(
                    modifier = Modifier
                        .height(48.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .border(1.dp, DangerCoral.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                        .clickable(onClick = onClearOfflineCache)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.DeleteSweep, null, tint = DangerCoral, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Clear", style = MaterialTheme.typography.labelLarge, color = DangerCoral)
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(StardustTealGlow.copy(alpha = 0.45f))
                .border(1.dp, StardustTeal.copy(alpha = 0.8f), RoundedCornerShape(3.dp))
                .clickable(onClick = onPinWidget)
                .padding(horizontal = 14.dp)
                .testTag("pin_widget_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Widgets,
                contentDescription = null,
                tint = StardustTealBright,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Add Widget to Home Screen",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun PlaybackModeOption(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(
                selectedColor = StardustTealBright,
                unselectedColor = TextMuted
            )
        )
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) StardustTealBright else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
    }
}

@Composable
private fun TacticalDialogButton(
    text: String,
    onClick: () -> Unit,
    primary: Boolean,
    enabled: Boolean,
    testTag: String? = null
) {
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(
                when {
                    !enabled -> ObsidianElevated.copy(alpha = 0.5f)
                    primary -> StardustTeal
                    else -> ObsidianElevated
                }
            )
            .border(
                1.dp,
                when {
                    !enabled -> HairlineBorder.copy(alpha = 0.4f)
                    primary -> StardustTealBright
                    else -> HairlineBorder
                },
                RoundedCornerShape(3.dp)
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                !enabled -> TextMuted
                primary -> ObsidianVoid
                else -> TextPrimary
            }
        )
    }
}

@Composable
fun EditRadioStationDialog(
    station: TrackEntity,
    onDismiss: () -> Unit,
    onSave: (url: String, stationName: String, djName: String, frequency: String) -> Unit
) {
    var url by remember(station.id) { mutableStateOf(station.sourceUri) }
    var name by remember(station.id) { mutableStateOf(station.title) }
    var dj by remember(station.id) { mutableStateOf(station.artist) }
    var freq by remember(station.id) { mutableStateOf(station.folderName.orEmpty()) }

    val isValid = url.trim().let {
        it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)
    }

    OnceHumanDialogFrame(title = "Edit DJ Station", onDismiss = onDismiss) {
        OutlinedTextField(
            value = url,
            onValueChange = { url = it },
            label = { Text("Radio Stream URL") },
            singleLine = true,
            colors = tacticalFieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("edit_radio_url_input")
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Station Name") },
            singleLine = true,
            colors = tacticalFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = dj,
            onValueChange = { dj = it },
            label = { Text("DJ / Host Name") },
            singleLine = true,
            colors = tacticalFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = freq,
            onValueChange = { freq = it },
            label = { Text("Channel / Frequency (Optional)") },
            singleLine = true,
            colors = tacticalFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TacticalDialogButton(text = "Cancel", onClick = onDismiss, primary = false, enabled = true)
            Spacer(modifier = Modifier.width(10.dp))
            TacticalDialogButton(
                text = "Save",
                onClick = {
                    if (isValid) {
                        onSave(url, name, dj, freq)
                        onDismiss()
                    }
                },
                primary = true,
                enabled = isValid,
                testTag = "confirm_edit_radio_button"
            )
        }
    }
}
