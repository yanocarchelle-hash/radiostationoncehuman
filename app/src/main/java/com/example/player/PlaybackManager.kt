package com.example.player

import android.content.Context
import com.example.data.AppDatabase
import com.example.data.MusicRepository
import com.example.data.PlaybackMode
import com.example.data.RepeatMode
import com.example.data.TrackEntity
import com.example.widget.EchoRadioWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Application-scoped playback coordinator shared between the Compose UI,
 * the foreground notification MediaPlaybackService, and the home screen widget.
 */
class PlaybackManager private constructor(private val appContext: Context) {

    private val prefs = appContext.getSharedPreferences("echo_radio_prefs", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val database: AppDatabase = AppDatabase.getInstance(appContext)
    val repository: MusicRepository = MusicRepository(appContext, database.musicDao())
    val networkMonitor: NetworkMonitor = NetworkMonitor(appContext)

    private val _playbackMode = MutableStateFlow(loadPlaybackMode())
    val playbackMode: StateFlow<PlaybackMode> = _playbackMode.asStateFlow()

    private val _repeatMode = MutableStateFlow(loadRepeatMode())
    val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

    private val _currentTrack = MutableStateFlow<TrackEntity?>(null)
    val currentTrack: StateFlow<TrackEntity?> = _currentTrack.asStateFlow()

    private val _liveRadioTitle = MutableStateFlow<String?>(null)
    val liveRadioTitle: StateFlow<String?> = _liveRadioTitle.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var currentQueue: List<TrackEntity> = emptyList()
    private var notificationCallback: ((shouldShow: Boolean, isPlayingOrBuffering: Boolean) -> Unit)? = null

    val allTracks: StateFlow<List<TrackEntity>> = repository.allTracks
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    val engine: AudioPlaybackEngine = AudioPlaybackEngine(
        context = appContext,
        onTrackCompleted = { handleTrackCompleted() },
        onDurationDiscovered = { trackId, durMs ->
            scope.launch { repository.updateDurationIfUnknown(trackId, durMs) }
        },
        onLiveMetadataChanged = { trackId, title ->
            if (_currentTrack.value?.id == trackId && _currentTrack.value?.isRadioStation == true) {
                _liveRadioTitle.value = title
            }
        }
    )

    val playbackState: StateFlow<PlaybackState> = engine.state

    init {
        // Keep currentTrack synchronized with Room updates (favorites, edits, offline copy)
        scope.launch {
            allTracks.collect { list ->
                val activeId = engine.state.value.currentTrackId ?: _currentTrack.value?.id
                if (activeId != null) {
                    val refreshed = list.firstOrNull { it.id == activeId }
                    if (refreshed != null && refreshed != _currentTrack.value) {
                        _currentTrack.value = refreshed
                        syncExternalSurfaces(startServiceIfNeeded = false)
                    }
                }
            }
        }

        // Push updates to notification bar & home screen widget on meaningful state transitions
        scope.launch {
            engine.state
                .map { s ->
                    UiSyncKey(
                        trackId = s.currentTrackId,
                        isPlaying = s.isPlaying,
                        isBuffering = s.isBuffering,
                        durationMs = s.durationMs,
                        errorMessage = s.errorMessage
                    )
                }
                .distinctUntilChanged()
                .collect { key ->
                    val shouldStart = key.trackId != null && (key.isPlaying || key.isBuffering)
                    syncExternalSurfaces(startServiceIfNeeded = shouldStart)
                }
        }

        scope.launch {
            _liveRadioTitle
                .collect {
                    if (_currentTrack.value != null) {
                        syncExternalSurfaces(startServiceIfNeeded = false)
                    }
                }
        }

        // Throttled live progress sync for home screen widgets while a track is playing
        scope.launch {
            engine.state
                .map { s ->
                    if (s.isPlaying && s.durationMs > 0L) s.positionMs / 2000L else -1L
                }
                .distinctUntilChanged()
                .collect { bucket ->
                    if (bucket >= 0L && EchoRadioWidgetProvider.hasActiveWidgets(appContext)) {
                        EchoRadioWidgetProvider.updateAllWidgets(appContext)
                    }
                }
        }
    }

    fun registerServiceCallback(callback: ((shouldShow: Boolean, isPlayingOrBuffering: Boolean) -> Unit)?) {
        notificationCallback = callback
    }

    fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    fun playTrack(track: TrackEntity, queue: List<TrackEntity>? = null): String? {
        if (!queue.isNullOrEmpty()) {
            currentQueue = queue
        } else if (currentQueue.none { it.id == track.id }) {
            currentQueue = allTracks.value.ifEmpty { listOf(track) }
        }
        _currentTrack.value = track
        _liveRadioTitle.value = null
        val error = engine.playTrack(track, _playbackMode.value, networkMonitor.isOnline.value)
        if (error != null) {
            _messages.tryEmit(error)
            syncExternalSurfaces(startServiceIfNeeded = false)
        } else {
            syncExternalSurfaces(startServiceIfNeeded = true)
        }
        return error
    }

    fun togglePlayPause(fallbackTracks: List<TrackEntity> = emptyList()) {
        val track = _currentTrack.value
        val state = engine.state.value
        if (track == null) {
            val first = fallbackTracks.firstOrNull() ?: allTracks.value.firstOrNull()
            if (first != null) {
                playTrack(first, queue = fallbackTracks.ifEmpty { allTracks.value })
            } else {
                _messages.tryEmit("Add audio files, a folder, or a DJ radio link first.")
            }
            return
        }
        if (!state.isPlaying && (state.errorMessage != null || state.currentTrackId == null)) {
            playTrack(track)
            return
        }
        engine.togglePlayPause()
    }

    fun playNext() {
        val queue = effectiveQueue()
        if (queue.isEmpty()) return
        val currentId = engine.state.value.currentTrackId ?: _currentTrack.value?.id
        val idx = queue.indexOfFirst { it.id == currentId }
        val nextIdx = if (idx == -1) 0 else (idx + 1) % queue.size
        playTrack(queue[nextIdx], queue = queue)
    }

    fun playPrevious() {
        val queue = effectiveQueue()
        if (queue.isEmpty()) return
        if (engine.state.value.positionMs > 3000L) {
            engine.seekTo(0L)
            return
        }
        val currentId = engine.state.value.currentTrackId ?: _currentTrack.value?.id
        val idx = queue.indexOfFirst { it.id == currentId }
        val prevIdx = if (idx <= 0) queue.lastIndex else idx - 1
        playTrack(queue[prevIdx], queue = queue)
    }

    fun seekTo(positionMs: Long) {
        engine.seekTo(positionMs)
        syncExternalSurfaces(startServiceIfNeeded = false)
    }

    fun setVolume(volume: Float) {
        engine.setVolume(volume)
    }

    fun toggleMute() {
        engine.toggleMute()
    }

    fun stopAndDismissNotification() {
        _liveRadioTitle.value = null
        engine.stop()
        _currentTrack.value = null
        notificationCallback?.invoke(false, false)
        EchoRadioWidgetProvider.updateAllWidgets(appContext)
    }

    fun clearIfCurrent(trackId: Long) {
        if (engine.state.value.currentTrackId == trackId || _currentTrack.value?.id == trackId) {
            stopAndDismissNotification()
        }
    }

    fun toggleFavoriteCurrent() {
        val track = _currentTrack.value ?: return
        scope.launch {
            repository.toggleFavorite(track)
        }
    }

    fun cycleRepeatMode() {
        val next = when (_repeatMode.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _repeatMode.value = next
        prefs.edit().putString("repeat_mode", next.name).apply()
        syncExternalSurfaces(startServiceIfNeeded = false)
        val label = when (next) {
            RepeatMode.OFF -> "Repeat Off"
            RepeatMode.ALL -> "Repeat All"
            RepeatMode.ONE -> "Repeat One"
        }
        _messages.tryEmit(label)
    }

    fun setPlaybackMode(mode: PlaybackMode) {
        _playbackMode.value = mode
        prefs.edit().putString("playback_mode", mode.name).apply()
        val msg = when (mode) {
            PlaybackMode.AUTO -> "Auto mode: plays offline copies first, streams when needed"
            PlaybackMode.OFFLINE_ONLY -> "Offline Only mode: showing cached & local audio"
            PlaybackMode.STREAM_FIRST -> "Stream First mode: prefers live stream URLs when online"
        }
        _messages.tryEmit(msg)
    }

    fun syncExternalSurfaces(startServiceIfNeeded: Boolean) {
        EchoRadioWidgetProvider.updateAllWidgets(appContext)

        val track = _currentTrack.value
        val state = engine.state.value
        val active = track != null && state.currentTrackId != null
        val playingOrBuffering = active && (state.isPlaying || state.isBuffering)

        val callback = notificationCallback
        if (callback != null) {
            callback.invoke(active, playingOrBuffering)
        } else if (startServiceIfNeeded && active) {
            MediaPlaybackService.startOrUpdate(appContext)
        }
    }

    private fun handleTrackCompleted() {
        val queue = effectiveQueue()
        if (queue.isEmpty()) return
        val currentId = engine.state.value.currentTrackId ?: return
        val idx = queue.indexOfFirst { it.id == currentId }
        when (_repeatMode.value) {
            RepeatMode.ONE -> {
                queue.firstOrNull { it.id == currentId }?.let { playTrack(it, queue = queue) }
            }
            RepeatMode.ALL -> {
                val nextIdx = if (idx == -1) 0 else (idx + 1) % queue.size
                playTrack(queue[nextIdx], queue = queue)
            }
            RepeatMode.OFF -> {
                if (idx != -1 && idx < queue.lastIndex) {
                    playTrack(queue[idx + 1], queue = queue)
                }
            }
        }
    }

    private fun effectiveQueue(): List<TrackEntity> {
        val activeId = engine.state.value.currentTrackId ?: _currentTrack.value?.id
        return if (currentQueue.isNotEmpty() && (activeId == null || currentQueue.any { it.id == activeId })) {
            currentQueue
        } else {
            allTracks.value
        }
    }

    private fun loadPlaybackMode(): PlaybackMode {
        val raw = prefs.getString("playback_mode", PlaybackMode.AUTO.name)
        return runCatching { PlaybackMode.valueOf(raw.orEmpty()) }.getOrDefault(PlaybackMode.AUTO)
    }

    private fun loadRepeatMode(): RepeatMode {
        val raw = prefs.getString("repeat_mode", RepeatMode.ALL.name)
        return runCatching { RepeatMode.valueOf(raw.orEmpty()) }.getOrDefault(RepeatMode.ALL)
    }

    private data class UiSyncKey(
        val trackId: Long?,
        val isPlaying: Boolean,
        val isBuffering: Boolean,
        val durationMs: Long,
        val errorMessage: String?
    )

    companion object {
        @Volatile
        private var INSTANCE: PlaybackManager? = null

        fun getInstance(context: Context): PlaybackManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: PlaybackManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
