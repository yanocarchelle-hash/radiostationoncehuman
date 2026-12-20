package com.example.data

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class SourceType {
    LOCAL_FILE,
    LOCAL_FOLDER,
    STREAM_URL,
    RADIO_STATION
}

enum class PlaybackMode {
    AUTO,
    OFFLINE_ONLY,
    STREAM_FIRST
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

@Entity(
    tableName = "tracks",
    indices = [Index(value = ["sourceUri"], unique = true)]
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val artist: String,
    val durationMs: Long = 0L,
    val sourceType: String = SourceType.LOCAL_FILE.name,
    val sourceUri: String,
    val folderName: String? = null,
    val offlineFilePath: String? = null,
    val offlineFileSizeBytes: Long = 0L,
    val isFavorite: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
) {
    val parsedSourceType: SourceType
        get() = runCatching { SourceType.valueOf(sourceType) }.getOrDefault(SourceType.LOCAL_FILE)

    val isStream: Boolean
        get() = parsedSourceType == SourceType.STREAM_URL || parsedSourceType == SourceType.RADIO_STATION

    val isRadioStation: Boolean
        get() = parsedSourceType == SourceType.RADIO_STATION

    val hasOfflineCopy: Boolean
        get() = !offlineFilePath.isNullOrBlank()

    val isAvailableOffline: Boolean
        get() = !isStream || hasOfflineCopy
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "trackId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TrackEntity::class,
            parentColumns = ["id"],
            childColumns = ["trackId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("trackId")]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val trackId: Long,
    val addedAt: Long = System.currentTimeMillis()
)

data class PlaylistWithCount(
    @Embedded val playlist: PlaylistEntity,
    val trackCount: Int
)

data class PlaylistWithTracks(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = PlaylistTrackCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "trackId"
        )
    )
    val tracks: List<TrackEntity>
)
