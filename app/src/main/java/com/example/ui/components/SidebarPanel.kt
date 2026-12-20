package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PlaybackMode
import com.example.data.PlaylistWithCount
import com.example.ui.NavSection
import com.example.ui.theme.BadgeOffline
import com.example.ui.theme.BadgeStream
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StardustTeal
import com.example.ui.theme.StardustTealBright
import com.example.ui.theme.StardustTealGlow
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SidebarPanel(
    activeSection: NavSection,
    playlists: List<PlaylistWithCount>,
    playbackMode: PlaybackMode,
    isOnline: Boolean,
    offlineStorageBytes: Long,
    onSelectSection: (NavSection) -> Unit,
    onCreatePlaylistClick: () -> Unit,
    onRenamePlaylist: (PlaylistWithCount) -> Unit,
    onDeletePlaylist: (PlaylistWithCount) -> Unit,
    onOpenStorageSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = 12.dp, bottom = 10.dp)
    ) {
        // Music Library tab
        SidebarNavItem(
            label = stringResource(R.string.nav_music_library),
            icon = Icons.Filled.MusicNote,
            selected = activeSection is NavSection.Library,
            onClick = { onSelectSection(NavSection.Library) },
            testTag = "nav_library_item"
        )

        Spacer(modifier = Modifier.height(4.dp))

        // My Favorites tab
        SidebarNavItem(
            label = stringResource(R.string.nav_my_favorites),
            icon = Icons.Filled.Favorite,
            selected = activeSection is NavSection.Favorites,
            onClick = { onSelectSection(NavSection.Favorites) },
            testTag = "nav_favorites_item"
        )

        Spacer(modifier = Modifier.height(4.dp))

        // DJ Radio Input tab
        SidebarNavItem(
            label = stringResource(R.string.nav_dj_radio),
            icon = Icons.Filled.Radio,
            selected = activeSection is NavSection.Radio,
            onClick = { onSelectSection(NavSection.Radio) },
            testTag = "nav_dj_radio_item"
        )

        // Subtle divider matching screenshot
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            thickness = 1.dp,
            color = HairlineBorder.copy(alpha = 0.8f)
        )

        // My Playlists header + square [+] button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.nav_my_playlists),
                style = MaterialTheme.typography.titleMedium,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onCreatePlaylistClick,
                modifier = Modifier.testTag("create_playlist_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .border(1.dp, HairlineBorder, RoundedCornerShape(2.dp))
                        .background(ObsidianElevated.copy(alpha = 0.8f), RoundedCornerShape(2.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.cd_add_playlist),
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Scrollable playlists list
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (playlists.isEmpty()) {
                item {
                    Text(
                        text = "No playlists yet",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                    )
                }
            } else {
                items(playlists, key = { it.playlist.id }) { item ->
                    val isSelected = activeSection is NavSection.Playlist && activeSection.id == item.playlist.id
                    PlaylistSidebarRow(
                        item = item,
                        selected = isSelected,
                        onClick = { onSelectSection(NavSection.Playlist(item.playlist.id, item.playlist.name)) },
                        onRename = { onRenamePlaylist(item) },
                        onDelete = { onDeletePlaylist(item) }
                    )
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            thickness = 1.dp,
            color = HairlineBorder.copy(alpha = 0.65f)
        )

        // Compact Mode & Offline Storage status card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ObsidianVoid.copy(alpha = 0.55f))
                .border(1.dp, HairlineBorder.copy(alpha = 0.7f), RoundedCornerShape(3.dp))
                .clickable(onClick = onOpenStorageSettings)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("sidebar_storage_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when {
                    playbackMode == PlaybackMode.OFFLINE_ONLY -> Icons.Filled.CloudOff
                    isOnline -> Icons.Filled.Wifi
                    else -> Icons.Filled.WifiOff
                },
                contentDescription = null,
                tint = when {
                    playbackMode == PlaybackMode.OFFLINE_ONLY -> BadgeOffline
                    isOnline -> BadgeStream
                    else -> DangerCoral
                },
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (playbackMode) {
                        PlaybackMode.AUTO -> "Mode: Auto"
                        PlaybackMode.OFFLINE_ONLY -> "Mode: Offline Only"
                        PlaybackMode.STREAM_FIRST -> "Mode: Stream First"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Cache: ${formatBytes(offlineStorageBytes)} · ${if (isOnline) "Online" else "Offline"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SidebarNavItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val activeBrush = Brush.horizontalGradient(
        colors = listOf(
            StardustTeal.copy(alpha = 0.62f),
            StardustTealGlow.copy(alpha = 0.35f),
            Color.Transparent
        )
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(
                if (selected) Modifier.background(activeBrush) else Modifier
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(if (selected) StardustTealBright else Color.Transparent)
        )
        Spacer(modifier = Modifier.width(15.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) TextPrimary else TextSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) TextPrimary else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PlaylistSidebarRow(
    item: PlaylistWithCount,
    selected: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val activeBrush = Brush.horizontalGradient(
        colors = listOf(
            StardustTeal.copy(alpha = 0.55f),
            StardustTealGlow.copy(alpha = 0.28f),
            Color.Transparent
        )
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(if (selected) Modifier.background(activeBrush) else Modifier)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(if (selected) StardustTealBright else Color.Transparent)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
            contentDescription = null,
            tint = if (selected) StardustTealBright else TextSecondary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.playlist.name,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${item.trackCount} track${if (item.trackCount == 1) "" else "s"}",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted
            )
        }
        Box {
            IconButton(onClick = { menuExpanded = true }) {
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "Playlist options",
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
                    text = { Text("Rename", color = TextPrimary) },
                    leadingIcon = { Icon(Icons.Filled.Edit, null, tint = TextSecondary) },
                    onClick = {
                        menuExpanded = false
                        onRename()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Delete", color = DangerCoral) },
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
