package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.PlaylistWithCount
import com.example.data.TrackEntity
import com.example.ui.components.AddSourceDialog
import com.example.ui.components.AddStreamLinkDialog
import com.example.ui.components.AddToPlaylistDialog
import com.example.ui.components.BottomPlayerBar
import com.example.ui.components.DjRadioSection
import com.example.ui.components.EditRadioStationDialog
import com.example.ui.components.OnceHumanBackdrop
import com.example.ui.components.PlaylistNameDialog
import com.example.ui.components.SidebarPanel
import com.example.ui.components.StorageAndStreamDialog
import com.example.ui.components.TrackListSection
import com.example.ui.theme.HairlineBorder
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.StardustTeal
import com.example.ui.theme.TextPrimary
import com.example.widget.EchoRadioWidgetProvider
import kotlinx.coroutines.launch

@Composable
fun EchoRadioApp(
    viewModel: MusicViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    var showAddSourceDialog by remember { mutableStateOf(false) }
    var showStreamDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<PlaylistWithCount?>(null) }
    var trackForPlaylist by remember { mutableStateOf<TrackEntity?>(null) }
    var stationToEdit by remember { mutableStateOf<TrackEntity?>(null) }
    var showStorageSettings by remember { mutableStateOf(false) }

    val audioPermission = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted: Boolean ->
        if (granted) {
            viewModel.scanDeviceMusic()
        } else {
            scope.launch {
                snackbarHostState.showSnackbar("Audio permission denied. You can still use Add Folder or Add Files.")
            }
        }
    }

    var askedNotificationPermission by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Playback continues smoothly even if notifications are denied
    }

    LaunchedEffect(state.playbackState.isPlaying) {
        if (state.playbackState.isPlaying &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !askedNotificationPermission
        ) {
            val hasNotifPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!hasNotifPerm) {
                askedNotificationPermission = true
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val triggerScanPhone: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.scanDeviceMusic()
        } else {
            audioPermissionLauncher.launch(audioPermission)
        }
    }

    // Zero-permission SAF multi-file audio picker
    val pickFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            viewModel.importAudioFiles(uris)
        }
    }

    // Zero-permission SAF folder picker
    val pickFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            viewModel.importAudioFolder(treeUri)
        }
    }

    // Return to Music Library on system Back when viewing Favorites or a Playlist
    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BackHandler(enabled = !drawerState.isOpen && state.activeSection !is NavSection.Library) {
        viewModel.selectSection(NavSection.Library)
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        OnceHumanBackdrop()

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = ObsidianElevated,
                        contentColor = TextPrimary,
                        actionColor = StardustTeal
                    )
                }
            }
        ) { _ ->
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideLayout = maxWidth >= 600.dp

                val mainContent: @Composable () -> Unit = {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxSize()
                        ) {
                            if (isWideLayout) {
                                SidebarPanel(
                                    activeSection = state.activeSection,
                                    playlists = state.playlists,
                                    playbackMode = state.playbackMode,
                                    isOnline = state.isOnline,
                                    offlineStorageBytes = state.offlineStorageBytes,
                                    onSelectSection = { viewModel.selectSection(it) },
                                    onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                                    onRenamePlaylist = { playlistToRename = it },
                                    onDeletePlaylist = { viewModel.deletePlaylist(it.playlist.id) },
                                    onOpenStorageSettings = { showStorageSettings = true },
                                    modifier = Modifier.width(214.dp)
                                )
                                VerticalDivider(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .padding(vertical = 12.dp),
                                    thickness = 1.dp,
                                    color = HairlineBorder.copy(alpha = 0.55f)
                                )
                            }

                            if (state.activeSection is NavSection.Radio) {
                                DjRadioSection(
                                    stations = state.radioStations,
                                    currentTrack = state.currentTrack,
                                    playbackState = state.playbackState,
                                    liveRadioTitle = state.liveRadioTitle,
                                    isOnline = state.isOnline,
                                    isTuning = state.isTuningRadio,
                                    isWideLayout = isWideLayout,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onOpenStorageSettings = { showStorageSettings = true },
                                    onTuneInNew = viewModel::addAndTuneRadioStation,
                                    onStationClick = viewModel::playTrack,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onAddToPlaylist = { trackForPlaylist = it },
                                    onEditStation = { stationToEdit = it },
                                    onDeleteStation = viewModel::deleteTrack,
                                    modifier = Modifier.weight(1f)
                                )
                            } else {
                                TrackListSection(
                                    activeSection = state.activeSection,
                                    tracks = state.tracks,
                                    searchQuery = state.searchQuery,
                                    sortField = state.sortField,
                                    sortAscending = state.sortAscending,
                                    currentTrackId = state.currentTrack?.id,
                                    isPlaying = state.playbackState.isPlaying,
                                    playbackMode = state.playbackMode,
                                    isWideLayout = isWideLayout,
                                    isImporting = state.isImporting,
                                    downloadingProgress = state.downloadingProgress,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onToggleSort = viewModel::toggleSort,
                                    onOpenDrawer = { scope.launch { drawerState.open() } },
                                    onOpenAddSourceDialog = { showAddSourceDialog = true },
                                    onOpenStorageSettings = { showStorageSettings = true },
                                    onScanPhone = triggerScanPhone,
                                    onPickFiles = { pickFilesLauncher.launch(arrayOf("audio/*")) },
                                    onPickFolder = { pickFolderLauncher.launch(null) },
                                    onOpenStreamDialog = { showStreamDialog = true },
                                    onTrackClick = viewModel::playTrack,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onAddToPlaylist = { trackForPlaylist = it },
                                    onDownloadOffline = viewModel::downloadTrackOffline,
                                    onRemoveOfflineCopy = viewModel::removeOfflineCopy,
                                    onRemoveFromPlaylist = viewModel::removeTrackFromActivePlaylist,
                                    onDeleteTrack = viewModel::deleteTrack,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        BottomPlayerBar(
                            currentTrack = state.currentTrack,
                            playbackState = state.playbackState,
                            repeatMode = state.repeatMode,
                            isWideLayout = isWideLayout,
                            isDownloadingCurrent = state.currentTrack?.id?.let {
                                state.downloadingProgress.containsKey(it)
                            } == true,
                            liveRadioTitle = state.liveRadioTitle,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onPrevious = viewModel::playPrevious,
                            onNext = viewModel::playNext,
                            onSeekTo = viewModel::seekTo,
                            onCycleRepeat = viewModel::cycleRepeatMode,
                            onToggleFavorite = viewModel::toggleFavoriteCurrent,
                            onOpenAddToPlaylist = { trackForPlaylist = it },
                            onDownloadOffline = viewModel::downloadTrackOffline,
                            onToggleMute = viewModel::toggleMute,
                            onVolumeChange = viewModel::setVolume
                        )
                    }
                }

                if (isWideLayout) {
                    mainContent()
                } else {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(
                                drawerContainerColor = ObsidianSurface,
                                modifier = Modifier
                                    .width(276.dp)
                                    .border(1.dp, HairlineBorder.copy(alpha = 0.6f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .safeDrawingPadding()
                                ) {
                                    SidebarPanel(
                                        activeSection = state.activeSection,
                                        playlists = state.playlists,
                                        playbackMode = state.playbackMode,
                                        isOnline = state.isOnline,
                                        offlineStorageBytes = state.offlineStorageBytes,
                                        onSelectSection = { section ->
                                            viewModel.selectSection(section)
                                            scope.launch { drawerState.close() }
                                        },
                                        onCreatePlaylistClick = {
                                            scope.launch { drawerState.close() }
                                            showCreatePlaylistDialog = true
                                        },
                                        onRenamePlaylist = { playlistToRename = it },
                                        onDeletePlaylist = { viewModel.deletePlaylist(it.playlist.id) },
                                        onOpenStorageSettings = {
                                            scope.launch { drawerState.close() }
                                            showStorageSettings = true
                                        }
                                    )
                                }
                            }
                        },
                        content = mainContent
                    )
                }
            }
        }
    }

    if (showAddSourceDialog) {
        AddSourceDialog(
            onDismiss = { showAddSourceDialog = false },
            onScanPhone = triggerScanPhone,
            onPickFiles = { pickFilesLauncher.launch(arrayOf("audio/*")) },
            onPickFolder = { pickFolderLauncher.launch(null) },
            onOpenStreamLink = { showStreamDialog = true },
            onOpenDjRadio = { viewModel.selectSection(NavSection.Radio) }
        )
    }

    stationToEdit?.let { station ->
        EditRadioStationDialog(
            station = station,
            onDismiss = { stationToEdit = null },
            onSave = { url, name, dj, freq ->
                viewModel.updateRadioStation(station.id, url, name, dj, freq)
            }
        )
    }

    if (showStreamDialog) {
        AddStreamLinkDialog(
            onDismiss = { showStreamDialog = false },
            onAddStream = viewModel::addStreamLink
        )
    }

    if (showCreatePlaylistDialog) {
        PlaylistNameDialog(
            title = "New Playlist",
            initialName = "",
            confirmLabel = "Create",
            onDismiss = { showCreatePlaylistDialog = false },
            onConfirm = viewModel::createPlaylist
        )
    }

    playlistToRename?.let { target ->
        PlaylistNameDialog(
            title = "Rename Playlist",
            initialName = target.playlist.name,
            confirmLabel = "Save",
            onDismiss = { playlistToRename = null },
            onConfirm = { newName -> viewModel.renamePlaylist(target.playlist.id, newName) }
        )
    }

    trackForPlaylist?.let { track ->
        val memberIds by viewModel.observePlaylistIdsForTrack(track.id)
            .collectAsStateWithLifecycle(initialValue = emptyList())
        AddToPlaylistDialog(
            track = track,
            playlists = state.playlists,
            memberPlaylistIds = memberIds.toSet(),
            onDismiss = { trackForPlaylist = null },
            onToggleMembership = { playlistId, isMember ->
                viewModel.toggleTrackInPlaylist(playlistId, track.id, isMember)
            },
            onCreatePlaylist = viewModel::createPlaylist
        )
    }

    if (showStorageSettings) {
        StorageAndStreamDialog(
            playbackMode = state.playbackMode,
            isOnline = state.isOnline,
            offlineStorageBytes = state.offlineStorageBytes,
            saveLocalCopyOnImport = state.saveLocalCopyOnImport,
            onDismiss = { showStorageSettings = false },
            onSelectMode = viewModel::setPlaybackMode,
            onToggleSaveLocalCopy = viewModel::setSaveLocalCopyOnImport,
            onClearOfflineCache = viewModel::clearAllOfflineCache,
            onPinWidget = {
                val pinned = EchoRadioWidgetProvider.requestPinWidget(context)
                if (!pinned) {
                    scope.launch {
                        snackbarHostState.showSnackbar("Long-press your home screen → Widgets → Echo Radio.")
                    }
                }
            }
        )
    }
}
