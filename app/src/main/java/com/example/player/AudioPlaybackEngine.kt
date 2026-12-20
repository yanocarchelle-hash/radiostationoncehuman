package com.example.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.ParserException
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.UnrecognizedInputFormatException
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import com.example.data.PlaybackMode
import com.example.data.TrackEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale

data class PlaybackState(
    val currentTrackId: Long? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isUsingOfflineFile: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferPercent: Int = 0,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(UnstableApi::class)
class AudioPlaybackEngine(
    private val context: Context,
    private val onTrackCompleted: () -> Unit,
    private val onDurationDiscovered: (trackId: Long, durationMs: Long) -> Unit,
    private val onLiveMetadataChanged: (trackId: Long, title: String?) -> Unit = { _, _ -> }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var exoPlayer: ExoPlayer? = null
    private var progressJob: Job? = null
    private var bufferingTimeoutJob: Job? = null
    private var activeTrackId: Long? = null
    private var activeTrackIsRemoteStream: Boolean = false

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val player = exoPlayer ?: return
            val trackId = activeTrackId ?: return

            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _state.value = _state.value.copy(
                        isBuffering = player.playWhenReady,
                        bufferPercent = player.bufferedPercentage.coerceIn(0, 100)
                    )
                    if (player.playWhenReady && activeTrackIsRemoteStream) {
                        startBufferingTimeout(trackId)
                    }
                }

                Player.STATE_READY -> {
                    cancelBufferingTimeout()
                    val rawDuration = player.duration
                    val knownDuration = if (rawDuration != C.TIME_UNSET && rawDuration > 0L) rawDuration else 0L
                    if (knownDuration > 0L) {
                        onDurationDiscovered(trackId, knownDuration)
                    }
                    _state.value = _state.value.copy(
                        isBuffering = false,
                        isPlaying = player.isPlaying,
                        durationMs = if (knownDuration > 0L) knownDuration else _state.value.durationMs,
                        bufferPercent = player.bufferedPercentage.coerceIn(0, 100),
                        errorMessage = null
                    )
                    if (player.isPlaying) {
                        startProgressTicker()
                    }
                }

                Player.STATE_ENDED -> {
                    cancelBufferingTimeout()
                    stopProgressTicker()
                    val dur = _state.value.durationMs
                    _state.value = _state.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        positionMs = if (dur > 0L) dur else _state.value.positionMs
                    )
                    onTrackCompleted()
                }

                Player.STATE_IDLE -> {
                    cancelBufferingTimeout()
                    stopProgressTicker()
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            val player = exoPlayer ?: return
            if (isPlaying) {
                cancelBufferingTimeout()
                _state.value = _state.value.copy(
                    isPlaying = true,
                    isBuffering = false,
                    errorMessage = null
                )
                startProgressTicker()
            } else {
                stopProgressTicker()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isBuffering = player.playWhenReady && player.playbackState == Player.STATE_BUFFERING
                )
            }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            val trackId = activeTrackId ?: return
            if (!activeTrackIsRemoteStream) return
            val liveTitle = mediaMetadata.title?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                ?: mediaMetadata.station?.toString()?.trim()?.takeIf { it.isNotEmpty() }
            if (liveTitle != null) {
                onLiveMetadataChanged(trackId, liveTitle)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val trackId = activeTrackId ?: return
            cancelBufferingTimeout()
            stopProgressTicker()
            val message = mapPlaybackError(error, isRemoteStream = activeTrackIsRemoteStream)
            _state.value = _state.value.copy(
                currentTrackId = trackId,
                isPlaying = false,
                isBuffering = false,
                errorMessage = message
            )
        }
    }

    fun playTrack(track: TrackEntity, mode: PlaybackMode, isOnline: Boolean): String? {
        val offlineFile = track.offlineFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        val useOffline = when (mode) {
            PlaybackMode.OFFLINE_ONLY -> {
                if (offlineFile != null) true
                else if (!track.isStream) false
                else {
                    val msg = "Offline Only mode active. Save this stream offline to play."
                    _state.value = _state.value.copy(
                        currentTrackId = track.id,
                        isPlaying = false,
                        isBuffering = false,
                        errorMessage = msg
                    )
                    return msg
                }
            }
            PlaybackMode.STREAM_FIRST -> {
                if (track.isStream && isOnline) false else offlineFile != null
            }
            PlaybackMode.AUTO -> offlineFile != null
        }

        if (!useOffline && track.isStream && !isOnline) {
            val msg = "You are offline. Reconnect to stream or save this audio offline."
            _state.value = _state.value.copy(
                currentTrackId = track.id,
                isPlaying = false,
                isBuffering = false,
                errorMessage = msg
            )
            return msg
        }

        val isRemoteStream = track.isStream && !useOffline
        activeTrackId = track.id
        activeTrackIsRemoteStream = isRemoteStream
        onLiveMetadataChanged(track.id, null)

        cancelBufferingTimeout()
        stopProgressTicker()

        _state.value = _state.value.copy(
            currentTrackId = track.id,
            isPlaying = false,
            isBuffering = true,
            isUsingOfflineFile = !isRemoteStream,
            positionMs = 0L,
            durationMs = track.durationMs,
            bufferPercent = if (isRemoteStream) 0 else 100,
            errorMessage = null
        )

        val player = ensurePlayer()

        return try {
            val mediaItem = buildMediaItem(track, offlineFile.takeIf { useOffline })
            applyVolume()
            player.stop()
            player.clearMediaItems()
            player.setMediaItem(mediaItem)
            player.prepare()
            player.playWhenReady = true
            if (isRemoteStream) {
                startBufferingTimeout(track.id)
            }
            null
        } catch (e: Exception) {
            cancelBufferingTimeout()
            val message = e.message?.takeIf { it.isNotBlank() } ?: "Unable to open audio source."
            _state.value = _state.value.copy(
                isPlaying = false,
                isBuffering = false,
                errorMessage = message
            )
            message
        }
    }

    fun togglePlayPause() {
        val current = _state.value
        val player = exoPlayer ?: return
        if (current.isPlaying || (current.isBuffering && player.playWhenReady)) {
            pause()
        } else {
            resume()
        }
    }

    fun pause() {
        cancelBufferingTimeout()
        stopProgressTicker()
        exoPlayer?.let { player ->
            player.playWhenReady = false
            player.pause()
        }
        _state.value = _state.value.copy(
            isPlaying = false,
            isBuffering = false
        )
    }

    fun resume() {
        val player = exoPlayer ?: return
        val trackId = activeTrackId
        applyVolume()
        if (player.playbackState == Player.STATE_IDLE || player.playerError != null) {
            player.prepare()
        }
        player.playWhenReady = true
        player.play()
        val isNowBuffering = player.playbackState == Player.STATE_BUFFERING
        _state.value = _state.value.copy(
            isBuffering = isNowBuffering,
            errorMessage = null
        )
        if (isNowBuffering && activeTrackIsRemoteStream && trackId != null) {
            startBufferingTimeout(trackId)
        }
    }

    fun seekTo(targetMs: Long) {
        val player = exoPlayer ?: return
        val dur = _state.value.durationMs
        if (dur <= 0L || !player.isCurrentMediaItemSeekable) return
        val clamped = targetMs.coerceIn(0L, dur)
        player.seekTo(clamped)
        _state.value = _state.value.copy(positionMs = clamped)
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        _state.value = _state.value.copy(volume = clamped, isMuted = clamped <= 0.001f)
        applyVolume()
    }

    fun toggleMute() {
        val current = _state.value
        val nextMuted = !current.isMuted
        val nextVolume = if (!nextMuted && current.volume <= 0.001f) 0.8f else current.volume
        _state.value = current.copy(isMuted = nextMuted, volume = nextVolume)
        applyVolume()
    }

    fun clearIfCurrent(trackId: Long) {
        if (activeTrackId == trackId) {
            stop()
        }
    }

    fun stop() {
        cancelBufferingTimeout()
        stopProgressTicker()
        exoPlayer?.let { player ->
            player.playWhenReady = false
            player.stop()
            player.clearMediaItems()
        }
        activeTrackId = null
        activeTrackIsRemoteStream = false
        _state.value = PlaybackState(
            volume = _state.value.volume,
            isMuted = _state.value.isMuted
        )
    }

    fun release() {
        cancelBufferingTimeout()
        stopProgressTicker()
        exoPlayer?.let { player ->
            player.removeListener(playerListener)
            player.release()
        }
        exoPlayer = null
        activeTrackId = null
        activeTrackIsRemoteStream = false
    }

    private fun ensurePlayer(): ExoPlayer {
        exoPlayer?.let { return it }

        // DefaultHttpDataSource uses HttpURLConnection so Shoutcast v1 "ICY 200 OK"
        // responses, cross-protocol redirects, and chunked live radio work reliably.
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("EchoRadio/1.0")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(CONNECT_TIMEOUT_MS)
            .setReadTimeoutMs(READ_TIMEOUT_MS)

        val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(MAX_LOAD_RETRIES))

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                MIN_BUFFER_MS,
                MAX_BUFFER_MS,
                BUFFER_FOR_PLAYBACK_MS,
                BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS
            )
            .build()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        return ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .also { player ->
                player.addListener(playerListener)
                player.volume = effectiveVolume()
                exoPlayer = player
            }
    }

    private fun buildMediaItem(track: TrackEntity, offlineFile: File?): MediaItem {
        val uri = when {
            offlineFile != null -> Uri.fromFile(offlineFile)
            else -> Uri.parse(track.sourceUri)
        }
        val builder = MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(uri)

        if (offlineFile == null && track.isStream) {
            val cleanPath = track.sourceUri.substringBefore('?').lowercase(Locale.US)
            if (cleanPath.endsWith(".m3u8")) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
        }
        return builder.build()
    }

    private fun startBufferingTimeout(trackId: Long) {
        cancelBufferingTimeout()
        bufferingTimeoutJob = scope.launch {
            delay(BUFFERING_TIMEOUT_MS)
            val player = exoPlayer ?: return@launch
            if (activeTrackId == trackId &&
                player.playWhenReady &&
                player.playbackState == Player.STATE_BUFFERING
            ) {
                stopProgressTicker()
                player.playWhenReady = false
                player.stop()
                _state.value = _state.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "Stream timed out while connecting. Verify the DJ station is online and the URL is direct audio."
                )
            }
        }
    }

    private fun cancelBufferingTimeout() {
        bufferingTimeoutJob?.cancel()
        bufferingTimeoutJob = null
    }

    private fun mapPlaybackError(error: PlaybackException, isRemoteStream: Boolean): String {
        val causes = generateSequence<Throwable>(error) { it.cause }.toList()

        val httpStatus = causes.filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
            .firstOrNull()?.responseCode
        if (httpStatus != null) {
            return when (httpStatus) {
                401, 403 -> "Stream refused access (HTTP $httpStatus). Station may be private or restricted."
                404, 410 -> "Radio stream not found (HTTP $httpStatus). Check the DJ broadcast link."
                502, 503, 504 -> "DJ server is unavailable or at listener limit (HTTP $httpStatus)."
                else -> "Stream server returned HTTP $httpStatus."
            }
        }

        if (causes.any { it is UnknownHostException }) {
            return "Could not reach station server. Check the URL and your internet connection."
        }
        if (causes.any { it is SocketTimeoutException }) {
            return "Connection timed out. The DJ station may be offline or overloaded."
        }
        if (causes.any { it is ConnectException }) {
            return "Connection refused by station server. Confirm the DJ broadcast is live."
        }
        if (causes.any { it is UnrecognizedInputFormatException || it is ParserException }) {
            return if (isRemoteStream) {
                "Link did not return playable audio. Use a direct stream URL (MP3, AAC, OGG, or .m3u8)."
            } else {
                "Audio format is unsupported or file is corrupted."
            }
        }

        return when (error.errorCode) {
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
            PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                "Unable to connect to stream. Check your connection and try again."
            PlaybackException.ERROR_CODE_IO_CLEARTEXT_NOT_PERMITTED ->
                "Unencrypted http:// stream was blocked. Try an https:// link."
            else -> if (isRemoteStream) {
                "Stream playback failed. Verify the link is an active live audio stream."
            } else {
                "Could not play audio file. File may have been moved or is unsupported."
            }
        }
    }

    private fun effectiveVolume(): Float =
        if (_state.value.isMuted) 0f else _state.value.volume

    private fun applyVolume() {
        exoPlayer?.volume = effectiveVolume()
    }

    private fun startProgressTicker() {
        stopProgressTicker()
        progressJob = scope.launch {
            while (isActive) {
                val player = exoPlayer
                if (player != null && _state.value.isPlaying) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    val rawDur = player.duration
                    val dur = if (rawDur != C.TIME_UNSET && rawDur > 0L) rawDur else _state.value.durationMs
                    _state.value = _state.value.copy(
                        positionMs = pos,
                        durationMs = dur,
                        bufferPercent = player.bufferedPercentage.coerceIn(0, 100)
                    )
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressTicker() {
        progressJob?.cancel()
        progressJob = null
    }

    companion object {
        private const val CONNECT_TIMEOUT_MS = 10_000
        private const val READ_TIMEOUT_MS = 12_000
        private const val BUFFERING_TIMEOUT_MS = 15_000L
        private const val MAX_LOAD_RETRIES = 2
        private const val MIN_BUFFER_MS = 15_000
        private const val MAX_BUFFER_MS = 30_000
        private const val BUFFER_FOR_PLAYBACK_MS = 1_500
        private const val BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS = 2_500
    }
}
