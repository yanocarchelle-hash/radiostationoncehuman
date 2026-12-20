package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PlaybackMode
import com.example.data.PlaylistWithCount
import com.example.data.RepeatMode
import com.example.data.TrackEntity
import com.example.player.PlaybackManager
import com.example.player.PlaybackState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface NavSection {
    data object Library : NavSection
    data object Favorites : NavSection
    data object Radio : NavSection
    data class Playlist(val id: Long, val name: String) : NavSection
}

enum class SortField {
    TITLE,
    ARTIST,
    DURATION
}

data class LibraryUiState(
    val activeSection: NavSection = NavSection.Library,
    val searchQuery: String = "",
    val sortField: SortField = SortField.TITLE,
    val sortAscending: Boolean = true,
    val tracks: List<TrackEntity> = emptyList(),
    val radioStations: List<TrackEntity> = emptyList(),
    val allTracksCount: Int = 0,
    val playlists: List<PlaylistWithCount> = emptyList(),
    val currentTrack: TrackEntity? = null,
    val playbackState: PlaybackState = PlaybackState(),
    val playbackMode: PlaybackMode = PlaybackMode.AUTO,
    val repeatMode: RepeatMode = RepeatMode.ALL,
    val isOnline: Boolean = true,
    val downloadingProgress: Map<Long, Float?> = emptyMap(),
    val isImporting: Boolean = false,
    val isTuningRadio: Boolean = false,
    val liveRadioTitle: String? = null,
    val offlineStorageBytes: Long = 0L,
    val saveLocalCopyOnImport: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("echo_radio_prefs", Context.MODE_PRIVATE)
    private val playbackManager = PlaybackManager.getInstance(application)
    private val repository = playbackManager.repository

    private val _activeSection = MutableStateFlow<NavSection>(NavSection.Library)
    private val _searchQuery = MutableStateFlow("")
    private val _sortField = MutableStateFlow(SortField.TITLE)
    private val _sortAscending = MutableStateFlow(true)
    private val _downloadingProgress = MutableStateFlow<Map<Long, Float?>>(emptyMap())
    private val _isImporting = MutableStateFlow(false)
    private val _isTuningRadio = MutableStateFlow(false)
    private val _offlineStorageBytes = MutableStateFlow(0L)
    private val _saveLocalCopyOnImport = MutableStateFlow(prefs.getBoolean("save_local_copy", false))

    private val _localMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = merge(_localMessages, playbackManager.messages)
        .let { flow ->
            val shared = MutableSharedFlow<String>(extraBufferCapacity = 16)
            viewModelScope.launch { flow.collect { shared.emit(it) } }
            shared.asSharedFlow()
        }

    private val radioStationsFlow = repository.radioStations
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val activeSectionTracksFlow = _activeSection.flatMapLatest { section ->
        when (section) {
            NavSection.Library -> repository.allTracks
            NavSection.Favorites -> repository.favoriteTracks
            NavSection.Radio -> repository.radioStations
            is NavSection.Playlist -> repository.observePlaylist(section.id).map { it?.tracks.orEmpty() }
        }
    }

    private val filterParamsFlow = combine(
        _searchQuery,
        _sortField,
        _sortAscending,
        playbackManager.playbackMode
    ) { query, sort, asc, mode ->
        FilterParams(query, sort, asc, mode)
    }

    private val filteredTracksFlow = combine(
        activeSectionTracksFlow,
        filterParamsFlow
    ) { rawTracks, params ->
        var list = rawTracks
        if (params.mode == PlaybackMode.OFFLINE_ONLY) {
            list = list.filter { it.isAvailableOffline }
        }
        val q = params.query.trim()
        if (q.isNotEmpty()) {
            list = list.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    (it.folderName?.contains(q, ignoreCase = true) == true)
            }
        }
        val sorted = when (params.sort) {
            SortField.TITLE -> list.sortedBy { it.title.lowercase() }
            SortField.ARTIST -> list.sortedBy { it.artist.lowercase() }
            SortField.DURATION -> list.sortedBy { it.durationMs }
        }
        if (params.ascending) sorted else sorted.reversed()
    }

    private val metaFlow = combine(
        _activeSection,
        _searchQuery,
        _sortField,
        _sortAscending,
        repository.playlists
    ) { section, query, sort, asc, playlists ->
        MetaBundle(section, query, sort, asc, playlists)
    }

    private val settingsFlow = combine(
        playbackManager.playbackMode,
        playbackManager.repeatMode,
        playbackManager.networkMonitor.isOnline,
        _downloadingProgress,
        _isImporting
    ) { mode, repeat, online, downloading, importing ->
        SettingsBundle(mode, repeat, online, downloading, importing)
    }

    private val storageFlow = combine(
        _offlineStorageBytes,
        _saveLocalCopyOnImport,
        radioStationsFlow,
        _isTuningRadio,
        playbackManager.liveRadioTitle
    ) { bytes, saveLocal, stations, isTuning, liveTitle ->
        RadioExtraBundle(bytes, saveLocal, stations, isTuning, liveTitle)
    }

    val uiState: StateFlow<LibraryUiState> = combine(
        metaFlow,
        filteredTracksFlow,
        playbackManager.allTracks,
        playbackManager.playbackState,
        settingsFlow
    ) { meta, visibleTracks, allTracks, playback, settings ->
        val currentTrack = playback.currentTrackId?.let { id ->
            allTracks.firstOrNull { it.id == id }
        } ?: playbackManager.currentTrack.value
        LibraryUiState(
            activeSection = meta.section,
            searchQuery = meta.query,
            sortField = meta.sort,
            sortAscending = meta.ascending,
            tracks = visibleTracks,
            allTracksCount = allTracks.size,
            playlists = meta.playlists,
            currentTrack = currentTrack,
            playbackState = playback,
            playbackMode = settings.mode,
            repeatMode = settings.repeat,
            isOnline = settings.online,
            downloadingProgress = settings.downloading,
            isImporting = settings.importing
        )
    }.combine(storageFlow) { state, extra ->
        state.copy(
            offlineStorageBytes = extra.bytes,
            saveLocalCopyOnImport = extra.saveLocal,
            radioStations = extra.stations,
            isTuningRadio = extra.isTuning,
            liveRadioTitle = extra.liveTitle
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    init {
        refreshOfflineStorageUsage()
    }

    fun observePlaylistIdsForTrack(trackId: Long) =
        repository.observePlaylistIdsForTrack(trackId)

    fun selectSection(section: NavSection) {
        _activeSection.value = section
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggleSort(field: SortField) {
        if (_sortField.value == field) {
            _sortAscending.value = !_sortAscending.value
        } else {
            _sortField.value = field
            _sortAscending.value = true
        }
    }

    fun playTrack(track: TrackEntity) {
        val queue = if (track.isRadioStation && _activeSection.value is NavSection.Radio) {
            radioStationsFlow.value
        } else {
            uiState.value.tracks.takeIf { list -> list.any { it.id == track.id } }
        }
        playbackManager.playTrack(track, queue = queue)
    }

    fun togglePlayPause() {
        playbackManager.togglePlayPause(fallbackTracks = uiState.value.tracks)
    }

    fun playNext() {
        playbackManager.playNext()
    }

    fun playPrevious() {
        playbackManager.playPrevious()
    }

    fun seekTo(positionMs: Long) {
        playbackManager.seekTo(positionMs)
    }

    fun setVolume(volume: Float) {
        playbackManager.setVolume(volume)
    }

    fun toggleMute() {
        playbackManager.toggleMute()
    }

    fun cycleRepeatMode() {
        playbackManager.cycleRepeatMode()
    }

    fun setPlaybackMode(mode: PlaybackMode) {
        playbackManager.setPlaybackMode(mode)
    }

    fun setSaveLocalCopyOnImport(enabled: Boolean) {
        _saveLocalCopyOnImport.value = enabled
        prefs.edit().putBoolean("save_local_copy", enabled).apply()
    }

    fun toggleFavorite(track: TrackEntity) {
        viewModelScope.launch {
            repository.toggleFavorite(track)
        }
    }

    fun toggleFavoriteCurrent() {
        val current = uiState.value.currentTrack ?: return
        toggleFavorite(current)
    }

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            val count = repository.importAudioFiles(uris, saveOfflineCopy = _saveLocalCopyOnImport.value)
            _isImporting.value = false
            refreshOfflineStorageUsage()
            _localMessages.tryEmit(
                if (count > 0) "Added $count audio file${if (count == 1) "" else "s"} to library"
                else "Selected file(s) already in library"
            )
        }
    }

    fun importAudioFolder(treeUri: Uri) {
        viewModelScope.launch {
            _isImporting.value = true
            val count = repository.importAudioFolder(treeUri, saveOfflineCopy = _saveLocalCopyOnImport.value)
            _isImporting.value = false
            refreshOfflineStorageUsage()
            _localMessages.tryEmit(
                if (count > 0) "Imported $count track${if (count == 1) "" else "s"} from folder"
                else "No new audio files found in folder"
            )
        }
    }

    fun scanDeviceMusic() {
        viewModelScope.launch {
            _isImporting.value = true
            runCatching {
                repository.scanDeviceMusic(saveOfflineCopy = _saveLocalCopyOnImport.value)
            }.onSuccess { count ->
                refreshOfflineStorageUsage()
                _localMessages.tryEmit(
                    if (count > 0) "Scan complete: added $count song${if (count == 1) "" else "s"} from phone"
                    else "Scan complete: no new music files found on phone"
                )
            }.onFailure { err ->
                _localMessages.tryEmit(err.message ?: "Scan failed — check audio storage permission")
            }
            _isImporting.value = false
        }
    }

    fun addStreamLink(url: String, title: String, artist: String, downloadOfflineNow: Boolean) {
        viewModelScope.launch {
            val result = repository.addStreamLink(url, title, artist)
            result.onSuccess { track ->
                _localMessages.tryEmit("Added stream: ${track.title}")
                if (downloadOfflineNow) {
                    downloadTrackOffline(track)
                }
            }.onFailure { err ->
                _localMessages.tryEmit(err.message ?: "Failed to add stream link")
            }
        }
    }

    fun addAndTuneRadioStation(
        url: String,
        stationName: String,
        djName: String,
        frequency: String,
        tuneImmediately: Boolean
    ) {
        viewModelScope.launch {
            _isTuningRadio.value = true
            val result = repository.addRadioStation(
                rawUrl = url,
                stationName = stationName,
                djName = djName,
                frequency = frequency
            )
            _isTuningRadio.value = false
            result.onSuccess { station ->
                if (tuneImmediately) {
                    val error = playbackManager.playTrack(
                        track = station,
                        queue = radioStationsFlow.value.ifEmpty { listOf(station) }
                    )
                    if (error == null) {
                        _localMessages.tryEmit("Tuning in: ${station.title}")
                    }
                } else {
                    _localMessages.tryEmit("Saved DJ station: ${station.title}")
                }
            }.onFailure { err ->
                _localMessages.tryEmit(err.message ?: "Could not add DJ radio station")
            }
        }
    }

    fun updateRadioStation(
        stationId: Long,
        url: String,
        stationName: String,
        djName: String,
        frequency: String
    ) {
        viewModelScope.launch {
            _isTuningRadio.value = true
            val result = repository.updateRadioStation(
                stationId = stationId,
                rawUrl = url,
                stationName = stationName,
                djName = djName,
                frequency = frequency
            )
            _isTuningRadio.value = false
            result.onSuccess { updated ->
                _localMessages.tryEmit("Updated station: ${updated.title}")
                val pbState = playbackManager.playbackState.value
                if (pbState.currentTrackId == stationId && (pbState.isPlaying || pbState.isBuffering || pbState.errorMessage != null)) {
                    playbackManager.playTrack(updated, queue = radioStationsFlow.value.ifEmpty { listOf(updated) })
                }
            }.onFailure { err ->
                _localMessages.tryEmit(err.message ?: "Could not update station")
            }
        }
    }

    fun downloadTrackOffline(track: TrackEntity) {
        if (_downloadingProgress.value.containsKey(track.id)) return
        viewModelScope.launch {
            _downloadingProgress.update { it + (track.id to 0f) }
            val result = repository.downloadTrackForOffline(track) { progress ->
                _downloadingProgress.update { it + (track.id to progress) }
            }
            _downloadingProgress.update { it - track.id }
            refreshOfflineStorageUsage()
            result.onSuccess {
                _localMessages.tryEmit("Saved offline: ${track.title}")
            }.onFailure { err ->
                _localMessages.tryEmit(err.message ?: "Offline download failed")
            }
        }
    }

    fun removeOfflineCopy(track: TrackEntity) {
        viewModelScope.launch {
            repository.removeOfflineCopy(track)
            refreshOfflineStorageUsage()
            _localMessages.tryEmit("Removed offline copy: ${track.title}")
        }
    }

    fun clearAllOfflineCache() {
        viewModelScope.launch {
            repository.clearAllOfflineCache()
            refreshOfflineStorageUsage()
            _localMessages.tryEmit("Offline cache cleared")
        }
    }

    fun deleteTrack(track: TrackEntity) {
        viewModelScope.launch {
            playbackManager.clearIfCurrent(track.id)
            repository.deleteTrack(track)
            refreshOfflineStorageUsage()
            _localMessages.tryEmit("Removed from library: ${track.title}")
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (id != null) {
                _activeSection.value = NavSection.Playlist(id, name.trim())
                _localMessages.tryEmit("Playlist created: ${name.trim()}")
            }
        }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        viewModelScope.launch {
            repository.renamePlaylist(playlistId, newName)
            val current = _activeSection.value
            if (current is NavSection.Playlist && current.id == playlistId) {
                _activeSection.value = NavSection.Playlist(playlistId, newName.trim())
            }
            _localMessages.tryEmit("Playlist renamed")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
            val current = _activeSection.value
            if (current is NavSection.Playlist && current.id == playlistId) {
                _activeSection.value = NavSection.Library
            }
            _localMessages.tryEmit("Playlist deleted")
        }
    }

    fun toggleTrackInPlaylist(playlistId: Long, trackId: Long, isMember: Boolean) {
        viewModelScope.launch {
            if (isMember) {
                repository.removeTrackFromPlaylist(playlistId, trackId)
            } else {
                repository.addTrackToPlaylist(playlistId, trackId)
            }
        }
    }

    fun removeTrackFromActivePlaylist(track: TrackEntity) {
        val current = _activeSection.value
        if (current is NavSection.Playlist) {
            viewModelScope.launch {
                repository.removeTrackFromPlaylist(current.id, track.id)
                _localMessages.tryEmit("Removed from ${current.name}")
            }
        }
    }

    private fun refreshOfflineStorageUsage() {
        viewModelScope.launch {
            _offlineStorageBytes.value = repository.totalOfflineStorageBytes()
        }
    }

    private data class FilterParams(
        val query: String,
        val sort: SortField,
        val ascending: Boolean,
        val mode: PlaybackMode
    )

    private data class MetaBundle(
        val section: NavSection,
        val query: String,
        val sort: SortField,
        val ascending: Boolean,
        val playlists: List<PlaylistWithCount>
    )

    private data class SettingsBundle(
        val mode: PlaybackMode,
        val repeat: RepeatMode,
        val online: Boolean,
        val downloading: Map<Long, Float?>,
        val importing: Boolean
    )

    private data class RadioExtraBundle(
        val bytes: Long,
        val saveLocal: Boolean,
        val stations: List<TrackEntity>,
        val isTuning: Boolean,
        val liveTitle: String?
    )
}
