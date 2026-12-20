package com.example.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.TimeUnit

class MusicRepository(
    private val context: Context,
    private val dao: MusicDao
) {
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val offlineDir: File
        get() = File(context.filesDir, "offline_audio").apply { if (!exists()) mkdirs() }

    val allTracks: Flow<List<TrackEntity>> = dao.observeAllTracks()
    val favoriteTracks: Flow<List<TrackEntity>> = dao.observeFavoriteTracks()
    val radioStations: Flow<List<TrackEntity>> = dao.observeRadioStations()
    val playlists: Flow<List<PlaylistWithCount>> = dao.observePlaylistsWithCount()

    fun observePlaylist(playlistId: Long): Flow<PlaylistWithTracks?> =
        dao.observePlaylistWithTracks(playlistId)

    fun observePlaylistIdsForTrack(trackId: Long): Flow<List<Long>> =
        dao.observePlaylistIdsForTrack(trackId)

    suspend fun toggleFavorite(track: TrackEntity) {
        dao.setFavorite(track.id, !track.isFavorite)
    }

    suspend fun setFavorite(trackId: Long, favorite: Boolean) {
        dao.setFavorite(trackId, favorite)
    }

    suspend fun createPlaylist(name: String): Long? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return dao.insertPlaylist(PlaylistEntity(name = trimmed))
    }

    suspend fun renamePlaylist(playlistId: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isNotEmpty()) {
            dao.renamePlaylist(playlistId, trimmed)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        dao.deletePlaylistById(playlistId)
    }

    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long) {
        dao.addTrackToPlaylist(PlaylistTrackCrossRef(playlistId = playlistId, trackId = trackId))
    }

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) {
        dao.removeTrackFromPlaylist(playlistId = playlistId, trackId = trackId)
    }

    suspend fun deleteTrack(track: TrackEntity) = withContext(Dispatchers.IO) {
        removeOfflineCopyInternal(track)
        dao.deleteTrackById(track.id)
    }

    suspend fun updateDurationIfUnknown(trackId: Long, durationMs: Long) {
        if (durationMs > 0L) {
            dao.updateDurationIfUnknown(trackId, durationMs)
        }
    }

    suspend fun importAudioFiles(uris: List<Uri>, saveOfflineCopy: Boolean = false): Int =
        withContext(Dispatchers.IO) {
            var imported = 0
            for (uri in uris) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                val meta = extractMetadataFromUri(uri)
                val existing = dao.getTrackByUri(uri.toString())
                if (existing != null) continue

                var offlinePath: String? = null
                var offlineSize = 0L
                if (saveOfflineCopy) {
                    val saved = copyUriToOfflineStorage(uri, meta.title)
                    if (saved != null) {
                        offlinePath = saved.absolutePath
                        offlineSize = saved.length()
                    }
                }
                val id = dao.insertTrack(
                    TrackEntity(
                        title = meta.title,
                        artist = meta.artist,
                        durationMs = meta.durationMs,
                        sourceType = SourceType.LOCAL_FILE.name,
                        sourceUri = uri.toString(),
                        offlineFilePath = offlinePath,
                        offlineFileSizeBytes = offlineSize
                    )
                )
                if (id > 0L) imported++
            }
            imported
        }

    suspend fun importAudioFolder(treeUri: Uri, saveOfflineCopy: Boolean = false): Int =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val folderName = queryFolderDisplayName(treeUri, rootDocId)
            val discovered = mutableListOf<Pair<Uri, String>>()
            collectAudioFromTree(treeUri, rootDocId, discovered, maxDepth = 4)

            var imported = 0
            for ((fileUri, displayName) in discovered) {
                if (dao.getTrackByUri(fileUri.toString()) != null) continue
                val meta = extractMetadataFromUri(fileUri, fallbackTitle = cleanTitleFromFileName(displayName))
                var offlinePath: String? = null
                var offlineSize = 0L
                if (saveOfflineCopy) {
                    val saved = copyUriToOfflineStorage(fileUri, meta.title)
                    if (saved != null) {
                        offlinePath = saved.absolutePath
                        offlineSize = saved.length()
                    }
                }
                val id = dao.insertTrack(
                    TrackEntity(
                        title = meta.title,
                        artist = meta.artist,
                        durationMs = meta.durationMs,
                        sourceType = SourceType.LOCAL_FOLDER.name,
                        sourceUri = fileUri.toString(),
                        folderName = folderName,
                        offlineFilePath = offlinePath,
                        offlineFileSizeBytes = offlineSize
                    )
                )
                if (id > 0L) imported++
            }
            imported
        }

    suspend fun scanDeviceMusic(saveOfflineCopy: Boolean = false): Int =
        withContext(Dispatchers.IO) {
            val collectionUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            }

            val projection = buildList {
                add(MediaStore.Audio.Media._ID)
                add(MediaStore.Audio.Media.TITLE)
                add(MediaStore.Audio.Media.ARTIST)
                add(MediaStore.Audio.Media.DURATION)
                add(MediaStore.Audio.Media.DISPLAY_NAME)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                }
            }.toTypedArray()

            val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
            val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

            var imported = 0
            context.contentResolver.query(collectionUri, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collectionUri, mediaId)
                    val uriString = contentUri.toString()
                    if (dao.getTrackByUri(uriString) != null) continue

                    val rawTitle = if (titleCol >= 0) cursor.getString(titleCol)?.trim().orEmpty() else ""
                    val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol)?.trim().orEmpty() else ""
                    val title = rawTitle.takeIf { it.isNotEmpty() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: cleanTitleFromFileName(displayName.ifEmpty { "Untitled Track" })

                    val rawArtist = if (artistCol >= 0) cursor.getString(artistCol)?.trim().orEmpty() else ""
                    val artist = rawArtist.takeIf { it.isNotEmpty() && !it.equals("<unknown>", ignoreCase = true) }
                        ?: "Unknown Artist"

                    val durationMs = if (durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L
                    val folderName = if (bucketCol >= 0) cursor.getString(bucketCol)?.trim()?.takeIf { it.isNotEmpty() } else null

                    var offlinePath: String? = null
                    var offlineSize = 0L
                    if (saveOfflineCopy) {
                        val saved = copyUriToOfflineStorage(contentUri, title)
                        if (saved != null) {
                            offlinePath = saved.absolutePath
                            offlineSize = saved.length()
                        }
                    }

                    val inserted = dao.insertTrack(
                        TrackEntity(
                            title = title,
                            artist = artist,
                            durationMs = durationMs,
                            sourceType = SourceType.LOCAL_FOLDER.name,
                            sourceUri = uriString,
                            folderName = folderName,
                            offlineFilePath = offlinePath,
                            offlineFileSizeBytes = offlineSize
                        )
                    )
                    if (inserted > 0L) imported++
                }
            }
            imported
        }

    suspend fun addStreamLink(
        rawUrl: String,
        customTitle: String,
        customArtist: String
    ): Result<TrackEntity> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim()
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// audio link"))
        }
        val uri = runCatching { Uri.parse(url) }.getOrNull()
        if (uri == null || uri.host.isNullOrBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Invalid stream URL"))
        }
        val existing = dao.getTrackByUri(url)
        if (existing != null) {
            return@withContext Result.failure(IllegalStateException("This link is already in your library"))
        }

        val fallbackTitle = cleanTitleFromFileName(
            uri.lastPathSegment?.takeIf { it.isNotBlank() } ?: uri.host ?: "Live Stream"
        )
        val title = customTitle.trim().ifEmpty { fallbackTitle }
        val artist = customArtist.trim().ifEmpty { uri.host ?: "Network Stream" }

        val track = TrackEntity(
            title = title,
            artist = artist,
            durationMs = 0L,
            sourceType = SourceType.STREAM_URL.name,
            sourceUri = url
        )
        val newId = dao.insertTrack(track)
        if (newId <= 0L) {
            return@withContext Result.failure(IllegalStateException("Could not save stream link"))
        }
        Result.success(track.copy(id = newId))
    }

    data class RadioMetadata(
        val stationName: String? = null,
        val streamTitle: String? = null
    )

    suspend fun addRadioStation(
        rawUrl: String,
        stationName: String,
        djName: String,
        frequency: String
    ): Result<TrackEntity> = withContext(Dispatchers.IO) {
        val trimmedUrl = rawUrl.trim()
        if (!isValidHttpUrl(trimmedUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// radio stream URL"))
        }
        val resolvedUrl = resolveRadioPlaylistUrl(trimmedUrl)
        val uri = runCatching { Uri.parse(resolvedUrl) }.getOrNull()
        if (uri == null || uri.host.isNullOrBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Invalid radio stream URL"))
        }

        val fallbackTitle = uri.host?.removePrefix("www.") ?: "DJ Radio"
        val cleanTitle = stationName.trim().ifEmpty { fallbackTitle }
        val cleanDj = djName.trim().ifEmpty { "Live DJ" }
        val cleanFreq = frequency.trim().ifEmpty { null }

        val existing = dao.getTrackByUri(resolvedUrl)
        if (existing != null) {
            // Upgrade or update station metadata cleanly if user tunes an existing URL
            val updated = existing.copy(
                title = stationName.trim().ifEmpty { existing.title },
                artist = djName.trim().ifEmpty { existing.artist },
                sourceType = SourceType.RADIO_STATION.name,
                folderName = cleanFreq ?: existing.folderName
            )
            dao.updateTrack(updated)
            return@withContext Result.success(updated)
        }

        val station = TrackEntity(
            title = cleanTitle,
            artist = cleanDj,
            durationMs = 0L,
            sourceType = SourceType.RADIO_STATION.name,
            sourceUri = resolvedUrl,
            folderName = cleanFreq
        )
        val newId = dao.insertTrack(station)
        if (newId <= 0L) {
            return@withContext Result.failure(IllegalStateException("Could not save DJ radio station"))
        }
        Result.success(station.copy(id = newId))
    }

    suspend fun updateRadioStation(
        stationId: Long,
        rawUrl: String,
        stationName: String,
        djName: String,
        frequency: String
    ): Result<TrackEntity> = withContext(Dispatchers.IO) {
        val trimmedUrl = rawUrl.trim()
        if (!isValidHttpUrl(trimmedUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// radio stream URL"))
        }
        val resolvedUrl = resolveRadioPlaylistUrl(trimmedUrl)
        val uri = runCatching { Uri.parse(resolvedUrl) }.getOrNull()
        if (uri == null || uri.host.isNullOrBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Invalid radio stream URL"))
        }
        val existing = dao.getTrackById(stationId)
            ?: return@withContext Result.failure(IllegalStateException("Station not found"))

        val duplicate = dao.getTrackByUri(resolvedUrl)
        if (duplicate != null && duplicate.id != stationId) {
            return@withContext Result.failure(IllegalStateException("Another station already uses this stream URL"))
        }

        val cleanTitle = stationName.trim().ifEmpty { uri.host?.removePrefix("www.") ?: "DJ Radio" }
        val cleanDj = djName.trim().ifEmpty { "Live DJ" }
        val cleanFreq = frequency.trim().ifEmpty { null }

        dao.updateRadioStation(
            trackId = stationId,
            title = cleanTitle,
            artist = cleanDj,
            frequency = cleanFreq,
            sourceUri = resolvedUrl
        )
        Result.success(
            existing.copy(
                title = cleanTitle,
                artist = cleanDj,
                folderName = cleanFreq,
                sourceUri = resolvedUrl
            )
        )
    }

    /**
     * Reads Icecast / Shoutcast ICY headers and first metadata block without keeping the connection open.
     */
    suspend fun fetchRadioMetadata(streamUrl: String): RadioMetadata? = withContext(Dispatchers.IO) {
        if (!isValidHttpUrl(streamUrl)) return@withContext null
        runCatching {
            val icyClient = httpClient.newBuilder()
                .connectTimeout(6, TimeUnit.SECONDS)
                .readTimeout(6, TimeUnit.SECONDS)
                .build()
            val request = Request.Builder()
                .url(streamUrl)
                .header("User-Agent", "EchoRadio/1.0")
                .header("Icy-MetaData", "1")
                .build()

            icyClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val icyName = response.header("icy-name")?.trim()?.takeIf { it.isNotEmpty() }
                val metaInt = response.header("icy-metaint")?.toIntOrNull() ?: 0
                var streamTitle: String? = null

                if (metaInt in 1..262_144) {
                    val input = response.body?.byteStream()
                    if (input != null) {
                        var skipped = 0
                        val skipBuf = ByteArray(4096)
                        while (skipped < metaInt) {
                            val toRead = minOf(skipBuf.size, metaInt - skipped)
                            val read = input.read(skipBuf, 0, toRead)
                            if (read <= 0) break
                            skipped += read
                        }
                        if (skipped == metaInt) {
                            val lenByte = input.read()
                            if (lenByte in 1..255) {
                                val metaLen = lenByte * 16
                                val metaBuf = ByteArray(metaLen)
                                var offset = 0
                                while (offset < metaLen) {
                                    val r = input.read(metaBuf, offset, metaLen - offset)
                                    if (r <= 0) break
                                    offset += r
                                }
                                val text = String(metaBuf, 0, offset, Charsets.UTF_8)
                                val match = Regex("StreamTitle='([^']*)'", RegexOption.IGNORE_CASE).find(text)
                                streamTitle = match?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotEmpty() }
                            }
                        }
                    }
                }
                if (icyName == null && streamTitle == null) null
                else RadioMetadata(stationName = icyName, streamTitle = streamTitle)
            }
        }.getOrNull()
    }

    /**
     * Resolves common DJ radio playlist links (.pls / .m3u) into the direct audio stream URL.
     */
    private fun resolveRadioPlaylistUrl(rawUrl: String): String {
        val lowerPath = rawUrl.substringBefore('?').lowercase(Locale.US)
        val isPls = lowerPath.endsWith(".pls")
        val isM3u = lowerPath.endsWith(".m3u")
        if (!isPls && !isM3u) return rawUrl

        return runCatching {
            val quickClient = httpClient.newBuilder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(8, TimeUnit.SECONDS)
                .build()
            val req = Request.Builder()
                .url(rawUrl)
                .header("User-Agent", "EchoRadio/1.0")
                .build()
            quickClient.newCall(req).execute().use { response ->
                if (!response.isSuccessful) return@use rawUrl
                val bodyBytes = response.body?.byteStream()?.use { stream ->
                    val maxBytes = 64 * 1024
                    val buffer = ByteArray(4096)
                    val out = java.io.ByteArrayOutputStream()
                    while (out.size() < maxBytes) {
                        val read = stream.read(buffer, 0, minOf(buffer.size, maxBytes - out.size()))
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                    out.toString("UTF-8")
                }.orEmpty()

                val lines = bodyBytes.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }
                val extracted = if (isPls) {
                    lines.firstOrNull { it.startsWith("File", ignoreCase = true) && it.contains('=') }
                        ?.substringAfter('=')
                        ?.trim()
                } else {
                    lines.firstOrNull { !it.startsWith("#") && isValidHttpUrl(it) }
                }
                if (extracted != null && isValidHttpUrl(extracted)) extracted else rawUrl
            }
        }.getOrDefault(rawUrl)
    }

    private fun isValidHttpUrl(url: String): Boolean {
        return url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)
    }

    suspend fun downloadTrackForOffline(
        track: TrackEntity,
        onProgress: (Float?) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!track.isStream) {
            val saved = copyUriToOfflineStorage(Uri.parse(track.sourceUri), track.title)
                ?: return@withContext Result.failure(IllegalStateException("Unable to read local audio file"))
            dao.updateOfflineCopy(track.id, saved.absolutePath, saved.length())
            val duration = extractDurationFromFile(saved)
            if (duration > 0L) dao.updateDurationIfUnknown(track.id, duration)
            onProgress(1f)
            return@withContext Result.success(saved)
        }

        runCatching {
            val request = Request.Builder()
                .url(track.sourceUri)
                .header("User-Agent", "EchoRadio/1.0")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Server returned HTTP ${response.code}")
                }
                val contentType = response.header("Content-Type")?.lowercase(Locale.US).orEmpty()
                val body = response.body ?: throw IllegalStateException("Empty response body")
                val totalBytes = body.contentLength()
                val ext = resolveExtension(track.sourceUri, contentType)
                val targetFile = File(offlineDir, "track_${track.id}_${System.currentTimeMillis()}.$ext")
                val tempFile = File(offlineDir, "${targetFile.name}.part")

                // Cap single offline file download at 250 MB to prevent runaway live radio streams
                val maxBytes = 250L * 1024L * 1024L
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            downloaded += read
                            if (downloaded > maxBytes) {
                                tempFile.delete()
                                throw IllegalStateException("Stream exceeds 250 MB offline cache limit")
                            }
                            output.write(buffer, 0, read)
                            if (totalBytes > 0L) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            } else {
                                onProgress(null)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded == 0L) {
                    tempFile.delete()
                    throw IllegalStateException("Downloaded audio file is empty")
                }

                if (!tempFile.renameTo(targetFile)) {
                    tempFile.copyTo(targetFile, overwrite = true)
                    tempFile.delete()
                }

                removeOfflineCopyInternal(track)
                dao.updateOfflineCopy(track.id, targetFile.absolutePath, targetFile.length())
                val duration = extractDurationFromFile(targetFile)
                if (duration > 0L) dao.updateDurationIfUnknown(track.id, duration)
                onProgress(1f)
                targetFile
            }
        }
    }

    suspend fun removeOfflineCopy(track: TrackEntity) = withContext(Dispatchers.IO) {
        removeOfflineCopyInternal(track)
        dao.updateOfflineCopy(track.id, null, 0L)
    }

    suspend fun clearAllOfflineCache() = withContext(Dispatchers.IO) {
        val tracks = dao.getAllTracksSnapshot()
        for (track in tracks) {
            if (track.hasOfflineCopy) {
                removeOfflineCopyInternal(track)
                dao.updateOfflineCopy(track.id, null, 0L)
            }
        }
        offlineDir.listFiles()?.forEach { it.delete() }
    }

    suspend fun totalOfflineStorageBytes(): Long = withContext(Dispatchers.IO) {
        offlineDir.listFiles()?.sumOf { it.length() } ?: 0L
    }

    private fun removeOfflineCopyInternal(track: TrackEntity) {
        val path = track.offlineFilePath ?: return
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }

    private fun copyUriToOfflineStorage(uri: Uri, title: String): File? {
        return runCatching {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.US)
            val ext = resolveExtension(uri.toString(), mime)
            val safeName = title.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").take(32)
            val target = File(offlineDir, "local_${safeName}_${System.currentTimeMillis()}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(target).use { output ->
                    input.copyTo(output, bufferSize = 16 * 1024)
                }
            } ?: return null
            if (target.length() <= 0L) {
                target.delete()
                return null
            }
            target
        }.getOrNull()
    }

    private fun collectAudioFromTree(
        treeUri: Uri,
        parentDocId: String,
        output: MutableList<Pair<Uri, String>>,
        maxDepth: Int,
        depth: Int = 0
    ) {
        if (depth > maxDepth) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else "Track"
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""

                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        collectAudioFromTree(treeUri, docId, output, maxDepth, depth + 1)
                    } else if (isAudioFile(mime, name)) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        output.add(docUri to name)
                    }
                }
            }
        }
    }

    private fun queryFolderDisplayName(treeUri: Uri, rootDocId: String): String? {
        return runCatching {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun isAudioFile(mime: String, name: String): Boolean {
        if (mime.startsWith("audio/", ignoreCase = true)) return true
        val lower = name.lowercase(Locale.US)
        return SUPPORTED_AUDIO_EXTENSIONS.any { lower.endsWith(".$it") }
    }

    private data class AudioMeta(val title: String, val artist: String, val durationMs: Long)

    private fun extractMetadataFromUri(uri: Uri, fallbackTitle: String? = null): AudioMeta {
        val displayName = fallbackTitle ?: queryDisplayName(uri) ?: "Untitled Track"
        val cleanName = cleanTitleFromFileName(displayName)
        var title: String? = null
        var artist: String? = null
        var durationMs = 0L

        val retriever = MediaMetadataRetriever()
        runCatching {
            retriever.setDataSource(context, uri)
            title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()
            artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim()
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }
        runCatching { retriever.release() }

        return AudioMeta(
            title = title?.takeIf { it.isNotEmpty() } ?: cleanName,
            artist = artist?.takeIf { it.isNotEmpty() } ?: "Unknown Artist",
            durationMs = durationMs.coerceAtLeast(0L)
        )
    }

    private fun extractDurationFromFile(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return runCatching {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        }.getOrDefault(0L).also {
            runCatching { retriever.release() }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment
    }

    private fun cleanTitleFromFileName(name: String): String {
        val stripped = name.substringAfterLast('/').substringBeforeLast('.')
        return stripped.replace('_', ' ').trim().ifEmpty { "Untitled Track" }
    }

    private fun resolveExtension(urlOrUri: String, contentType: String): String {
        return when {
            contentType.contains("mpeg") || contentType.contains("mp3") -> "mp3"
            contentType.contains("ogg") || contentType.contains("opus") -> "ogg"
            contentType.contains("wav") -> "wav"
            contentType.contains("flac") -> "flac"
            contentType.contains("aac") -> "aac"
            contentType.contains("mp4") || contentType.contains("m4a") -> "m4a"
            else -> {
                val pathExt = urlOrUri.substringBefore('?').substringAfterLast('.', "").lowercase(Locale.US)
                if (pathExt in SUPPORTED_AUDIO_EXTENSIONS) pathExt else "mp3"
            }
        }
    }

    companion object {
        private val SUPPORTED_AUDIO_EXTENSIONS = setOf(
            "mp3", "m4a", "aac", "ogg", "opus", "wav", "flac", "webm", "3gp"
        )
    }
}
