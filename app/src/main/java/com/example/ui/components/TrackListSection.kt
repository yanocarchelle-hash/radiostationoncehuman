package com.example.ui.components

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PlaybackMode
import com.example.data.SourceType
import com.example.data.TrackEntity
import com.example.ui.NavSection
import com.example.ui.SortField
import com.example.ui.theme.BadgeLocal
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
fun TrackListSection(
    activeSection: NavSection,
    tracks: List<TrackEntity>,
    searchQuery: String,
    sortField: SortField,
    sortAscending: Boolean,
    currentTrackId: Long?,
    isPlaying: Boolean,
    playbackMode: PlaybackMode,
    isWideLayout: Boolean,
    isImporting: Boolean,
    downloadingProgress: Map<Long, Float?>,
    onSearchChange: (String) -> Unit,
    onToggleSort: (SortField) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenAddSourceDialog: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    onScanPhone: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenStreamDialog: () -> Unit,
    onTrackClick: (TrackEntity) -> Unit,
    onToggleFavorite: (TrackEntity) -> Unit,
    onAddToPlaylist: (TrackEntity) -> Unit,
    onDownloadOffline: (TrackEntity) -> Unit,
    onRemoveOfflineCopy: (TrackEntity) -> Unit,
    onRemoveFromPlaylist: (TrackEntity) -> Unit,
    onDeleteTrack: (TrackEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxSize()) {
        // Top Header Bar: [Menu on portrait] [Search bar] [Add Source +] [Mode/Settings]
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!isWideLayout) {
                IconButton(
                    onClick = onOpenDrawer,
                    modifier = Modifier.testTag("open_sidebar_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Menu,
                        contentDescription = stringResource(R.string.cd_menu),
                        tint = TextPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Compact translucent Search input matching screenshot
            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(ObsidianElevated.copy(alpha = 0.75f))
                    .border(1.dp, HairlineBorder.copy(alpha = 0.75f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMuted
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = TextPrimary),
                        cursorBrush = SolidColor(StardustTealBright),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("search_input")
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Search,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.width(4.dp))

            // One-tap Scan Phone button
            IconButton(
                onClick = onScanPhone,
                enabled = !isImporting,
                modifier = Modifier.testTag("scan_phone_button")
            ) {
                if (isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = StardustTealBright
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Radar,
                        contentDescription = stringResource(R.string.cd_scan_phone),
                        tint = StardustTealBright,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            // Add Music button (+ menu: Scan / Files / Folder / Stream Link)
            IconButton(
                onClick = onOpenAddSourceDialog,
                modifier = Modifier.testTag("add_media_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(StardustTealGlow.copy(alpha = 0.85f))
                        .border(1.dp, StardustTeal, RoundedCornerShape(3.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.cd_add_media),
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Stream/Offline Mode button
            IconButton(
                onClick = onOpenStorageSettings,
                modifier = Modifier.testTag("storage_settings_button")
            ) {
                Icon(
                    imageVector = if (playbackMode == PlaybackMode.OFFLINE_ONLY) {
                        Icons.Filled.CloudOff
                    } else {
                        Icons.Filled.Tune
                    },
                    contentDescription = "Playback and offline settings",
                    tint = if (playbackMode == PlaybackMode.OFFLINE_ONLY) BadgeOffline else TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Section subtitle strip on portrait or when viewing a playlist / offline mode
        if (!isWideLayout || activeSection !is NavSection.Library || playbackMode != PlaybackMode.AUTO) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val sectionTitle = when (activeSection) {
                    NavSection.Library -> stringResource(R.string.nav_music_library)
                    NavSection.Favorites -> stringResource(R.string.nav_my_favorites)
                    NavSection.Radio -> stringResource(R.string.nav_dj_radio)
                    is NavSection.Playlist -> activeSection.name
                }
                Text(
                    text = sectionTitle.uppercase(),
                    style = MaterialTheme.typography.labelLarge,
                    color = StardustTealBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (playbackMode != PlaybackMode.AUTO) {
                    Text(
                        text = if (playbackMode == PlaybackMode.OFFLINE_ONLY) "OFFLINE ONLY" else "STREAM FIRST",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (playbackMode == PlaybackMode.OFFLINE_ONLY) BadgeOffline else BadgeStream,
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (playbackMode == PlaybackMode.OFFLINE_ONLY) BadgeOffline.copy(alpha = 0.6f)
                                else BadgeStream.copy(alpha = 0.6f),
                                RoundedCornerShape(2.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (isImporting) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
                color = StardustTealBright,
                trackColor = HairlineSubtle
            )
        }

        // Table container matching the recessed dark panel in screenshot
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ObsidianTableBg)
                .border(1.dp, HairlineSubtle, RoundedCornerShape(3.dp))
        ) {
            // Column headers: Song ◇ | Artist | Length
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(if (isWideLayout) 1.7f else 1f)
                        .clickable { onToggleSort(SortField.TITLE) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.col_song),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (sortField == SortField.TITLE) TextPrimary else TextSecondary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    SortDiamondIndicator(
                        active = sortField == SortField.TITLE,
                        ascending = sortAscending
                    )
                }

                if (isWideLayout) {
                    Row(
                        modifier = Modifier
                            .weight(1.1f)
                            .clickable { onToggleSort(SortField.ARTIST) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.col_artist),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (sortField == SortField.ARTIST) TextPrimary else TextSecondary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        SortDiamondIndicator(
                            active = sortField == SortField.ARTIST,
                            ascending = sortAscending
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .width(if (isWideLayout) 96.dp else 88.dp)
                        .clickable { onToggleSort(SortField.DURATION) }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = stringResource(R.string.col_length),
                        style = MaterialTheme.typography.labelLarge,
                        color = if (sortField == SortField.DURATION) TextPrimary else TextSecondary
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    SortDiamondIndicator(
                        active = sortField == SortField.DURATION,
                        ascending = sortAscending
                    )
                }
                Spacer(modifier = Modifier.width(36.dp))
            }

            HorizontalDivider(thickness = 1.dp, color = HairlineBorder.copy(alpha = 0.65f))

            if (tracks.isEmpty()) {
                EmptyLibraryView(
                    activeSection = activeSection,
                    hasSearchQuery = searchQuery.isNotBlank(),
                    offlineOnlyActive = playbackMode == PlaybackMode.OFFLINE_ONLY,
                    isImporting = isImporting,
                    onScanPhone = onScanPhone,
                    onPickFiles = onPickFiles,
                    onPickFolder = onPickFolder,
                    onOpenStreamDialog = onOpenStreamDialog,
                    onClearSearch = { onSearchChange("") }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    items(tracks, key = { it.id }) { track ->
                        val isCurrent = track.id == currentTrackId
                        val downloadState = downloadingProgress[track.id]
                        TrackRowItem(
                            track = track,
                            isCurrent = isCurrent,
                            isPlaying = isCurrent && isPlaying,
                            isWideLayout = isWideLayout,
                            isPlaylistView = activeSection is NavSection.Playlist,
                            isDownloading = downloadingProgress.containsKey(track.id),
                            downloadProgress = downloadState,
                            onClick = { onTrackClick(track) },
                            onToggleFavorite = { onToggleFavorite(track) },
                            onAddToPlaylist = { onAddToPlaylist(track) },
                            onDownloadOffline = { onDownloadOffline(track) },
                            onRemoveOfflineCopy = { onRemoveOfflineCopy(track) },
                            onRemoveFromPlaylist = { onRemoveFromPlaylist(track) },
                            onDeleteTrack = { onDeleteTrack(track) }
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = HairlineSubtle.copy(alpha = 0.6f),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowItem(
    track: TrackEntity,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isWideLayout: Boolean,
    isPlaylistView: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float?,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onDownloadOffline: () -> Unit,
    onRemoveOfflineCopy: () -> Unit,
    onRemoveFromPlaylist: () -> Unit,
    onDeleteTrack: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isCurrent) {
                    Modifier.background(StardustTealGlow.copy(alpha = 0.36f))
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .testTag("track_row_${track.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 0.dp, end = 0.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Active track left teal pip
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(36.dp)
                    .background(if (isCurrent) StardustTealBright else Color.Transparent)
            )

            // Diamond heart favorite button (full 48.dp touch target)
            IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier.testTag("fav_track_${track.id}")
            ) {
                DiamondHeartIcon(
                    filled = track.isFavorite,
                    size = 16.dp,
                    tint = when {
                        track.isFavorite -> StardustTealBright
                        isCurrent -> TextPrimary
                        else -> TextSecondary
                    }
                )
            }

            // Title + Source badge (+ artist on compact portrait)
            Column(
                modifier = Modifier
                    .weight(if (isWideLayout) 1.7f else 1f)
                    .padding(end = 8.dp)
            ) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                    ),
                    color = if (isCurrent) StardustTealBright else TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SourceBadge(track = track, isPlaying = isPlaying)
                    if (!isWideLayout) {
                        Text(
                            text = track.artist,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    } else if (!track.folderName.isNullOrBlank()) {
                        Text(
                            text = track.folderName,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (isWideLayout) {
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isCurrent) TextPrimary else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1.1f)
                        .padding(end = 8.dp)
                )
            }

            // Tabular duration + live download spinner
            Row(
                modifier = Modifier.width(if (isWideLayout) 82.dp else 64.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                if (isDownloading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 1.8.dp,
                        color = StardustTealBright
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = if (track.durationMs > 0L) formatDuration(track.durationMs)
                    else if (track.isStream) "LIVE"
                    else "--:--",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isCurrent) StardustTealBright else TextSecondary,
                    maxLines = 1
                )
            }

            // Track options menu
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("track_menu_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = stringResource(R.string.cd_track_options),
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
                    if (!track.isRadioStation && !track.hasOfflineCopy && !isDownloading) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (track.isStream) "Save Offline" else "Copy to Offline Vault",
                                    color = StardustTealBright
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.CloudDownload, null, tint = StardustTealBright) },
                            onClick = {
                                menuExpanded = false
                                onDownloadOffline()
                            }
                        )
                    } else if (track.hasOfflineCopy) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    "Remove Offline Copy (${formatBytes(track.offlineFileSizeBytes)})",
                                    color = TextSecondary
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.CloudOff, null, tint = TextSecondary) },
                            onClick = {
                                menuExpanded = false
                                onRemoveOfflineCopy()
                            }
                        )
                    }
                    if (isPlaylistView) {
                        DropdownMenuItem(
                            text = { Text("Remove from Playlist", color = DangerCoral) },
                            leadingIcon = { Icon(Icons.Filled.DeleteOutline, null, tint = DangerCoral) },
                            onClick = {
                                menuExpanded = false
                                onRemoveFromPlaylist()
                            }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.action_delete_track), color = DangerCoral) },
                        leadingIcon = { Icon(Icons.Filled.DeleteOutline, null, tint = DangerCoral) },
                        onClick = {
                            menuExpanded = false
                            onDeleteTrack()
                        }
                    )
                }
            }
        }

        if (isDownloading) {
            if (downloadProgress != null && downloadProgress > 0f) {
                LinearProgressIndicator(
                    progress = { downloadProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .padding(horizontal = 12.dp),
                    color = StardustTealBright,
                    trackColor = HairlineSubtle
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .padding(horizontal = 12.dp),
                    color = StardustTealBright,
                    trackColor = HairlineSubtle
                )
            }
        }
    }
}

@Composable
private fun SourceBadge(track: TrackEntity, isPlaying: Boolean) {
    val label = when {
        isPlaying && track.isRadioStation -> "ON AIR"
        isPlaying -> "PLAYING"
        track.isRadioStation -> "RADIO"
        track.hasOfflineCopy -> "OFFLINE"
        track.isStream -> "STREAM"
        track.parsedSourceType == SourceType.LOCAL_FOLDER -> "FOLDER"
        else -> "LOCAL"
    }
    val color = when {
        isPlaying && track.isRadioStation -> DangerCoral
        isPlaying -> StardustTealBright
        track.isRadioStation -> BadgeStream
        track.hasOfflineCopy -> BadgeOffline
        track.isStream -> BadgeStream
        else -> BadgeLocal
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (track.hasOfflineCopy && !isPlaying) {
            Icon(
                imageVector = Icons.Filled.CloudDone,
                contentDescription = null,
                tint = BadgeOffline,
                modifier = Modifier.size(11.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = color.copy(alpha = 0.9f),
            maxLines = 1
        )
    }
}

@Composable
private fun EmptyLibraryView(
    activeSection: NavSection,
    hasSearchQuery: Boolean,
    offlineOnlyActive: Boolean,
    isImporting: Boolean,
    onScanPhone: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
    onOpenStreamDialog: () -> Unit,
    onClearSearch: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        val title = when {
            hasSearchQuery -> "No Matching Tracks"
            offlineOnlyActive && activeSection is NavSection.Library -> "No Offline Tracks"
            activeSection is NavSection.Favorites -> stringResource(R.string.empty_favorites_title)
            activeSection is NavSection.Playlist -> stringResource(R.string.empty_playlist_title)
            else -> stringResource(R.string.empty_library_title)
        }
        val subtitle = when {
            hasSearchQuery -> "Try clearing your search filter."
            offlineOnlyActive && activeSection is NavSection.Library ->
                "Offline Only mode is enabled. Save a stream offline or import local audio files."
            activeSection is NavSection.Favorites -> stringResource(R.string.empty_favorites_subtitle)
            activeSection is NavSection.Playlist -> stringResource(R.string.empty_playlist_subtitle)
            else -> stringResource(R.string.empty_library_subtitle)
        }

        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(20.dp))

        if (hasSearchQuery) {
            TacticalActionButton(
                label = "Clear Search",
                icon = Icons.Filled.Search,
                onClick = onClearSearch,
                highlighted = true,
                testTag = "empty_clear_search_button"
            )
        } else if (activeSection is NavSection.Library) {
            TacticalActionButton(
                label = if (isImporting) "Scanning..." else stringResource(R.string.action_scan_phone),
                icon = Icons.Filled.Radar,
                onClick = { if (!isImporting) onScanPhone() },
                highlighted = true,
                testTag = "empty_scan_phone_button"
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TacticalActionButton(
                    label = stringResource(R.string.action_add_files),
                    icon = Icons.Filled.AudioFile,
                    onClick = onPickFiles,
                    highlighted = false,
                    testTag = "empty_add_files_button"
                )
                TacticalActionButton(
                    label = stringResource(R.string.action_add_folder),
                    icon = Icons.Filled.CreateNewFolder,
                    onClick = onPickFolder,
                    highlighted = false,
                    testTag = "empty_add_folder_button"
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            TacticalActionButton(
                label = stringResource(R.string.action_add_stream),
                icon = Icons.Filled.Link,
                onClick = onOpenStreamDialog,
                highlighted = false,
                testTag = "empty_add_stream_button"
            )
        }
    }
}

@Composable
fun TacticalActionButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    highlighted: Boolean,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(
                if (highlighted) StardustTealGlow.copy(alpha = 0.85f) else ObsidianVoid.copy(alpha = 0.8f)
            )
            .border(
                width = 1.dp,
                color = if (highlighted) StardustTeal else HairlineBorder,
                shape = RoundedCornerShape(3.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) StardustTealBright else TextPrimary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            maxLines = 1
        )
    }
}
