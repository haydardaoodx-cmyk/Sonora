package com.example.core.library.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["contentUri"], unique = true),
        Index(value = ["fingerprint"]),
        Index(value = ["album"]),
        Index(value = ["artist"]),
        Index(value = ["folderPath"]),
        Index(value = ["isMissing"])
    ]
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contentUri: String,
    val mediaStoreId: Long,
    val displayName: String,
    val title: String,
    val artist: String,
    val albumArtist: String,
    val album: String,
    val albumId: Long?,
    val genre: String,
    val composer: String,
    val year: Int?,
    val trackNumber: Int?,
    val discNumber: Int?,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val formatExtension: String,
    val bitrateKbps: Int?,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val folderPath: String,
    val folderName: String,
    val filePath: String,
    val dateAddedEpochSec: Long,
    val lastModifiedMs: Long,
    val fingerprint: String,
    val normalizedSearchText: String,
    val isMissing: Boolean = false,
    val isUnreadable: Boolean = false
)

/**
 * Full-text index (FTS4) backed by [TrackEntity] for instant offline search
 * across titles, artists, albums, genres, composers, folders, and Arabic-normalized text.
 */
@Fts4(contentEntity = TrackEntity::class)
@Entity(tableName = "tracks_fts")
data class TrackFtsEntity(
    val title: String,
    val artist: String,
    val albumArtist: String,
    val album: String,
    val genre: String,
    val composer: String,
    val folderName: String,
    val normalizedSearchText: String
)

/**
 * Personal user layer keyed by audio [fingerprint] so ratings, favorites,
 * play counts, notes, trim points, and ReplayGain survive moved/renamed files.
 */
@Entity(tableName = "track_personal_states")
data class TrackPersonalStateEntity(
    @PrimaryKey val fingerprint: String,
    val ratingHalfStars: Int = 0, // 0..10 (represents 0.0 to 5.0 stars)
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val skipCount: Int = 0,
    val lastPlayedAtMs: Long? = null,
    val lastPositionMs: Long = 0L,
    val perTrackSpeed: Float = 1.0f,
    val perTrackVolumeOffsetDb: Float = 0.0f,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val replayGainTrackDb: Float? = null,
    val replayGainAlbumDb: Float? = null,
    val integratedLufs: Float? = null
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String = "",
    val isSmart: Boolean = false,
    val smartRuleJson: String? = null,
    val isPinned: Boolean = false,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_tracks",
    primaryKeys = ["playlistId", "position"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["fingerprint"])]
)
data class PlaylistTrackCrossRef(
    val playlistId: Long,
    val position: Int,
    val fingerprint: String,
    val addedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "tags", indices = [Index(value = ["name"], unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val groupName: String = "General",
    val colorArgb: Long = 0xFFFF9B66
)

@Entity(
    tableName = "track_tags",
    primaryKeys = ["fingerprint", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["tagId"])]
)
data class TrackTagCrossRef(
    val fingerprint: String,
    val tagId: Long
)

@Entity(tableName = "moods", indices = [Index(value = ["name"], unique = true)])
data class MoodEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "graphic_eq",
    val colorArgb: Long = 0xFF83D9A6,
    val isBuiltIn: Boolean = false
)

@Entity(
    tableName = "track_moods",
    primaryKeys = ["fingerprint", "moodId"],
    foreignKeys = [
        ForeignKey(
            entity = MoodEntity::class,
            parentColumns = ["id"],
            childColumns = ["moodId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["moodId"])]
)
data class TrackMoodCrossRef(
    val fingerprint: String,
    val moodId: Long,
    val intensity: Int = 50 // 0..100
)

@Entity(
    tableName = "notes",
    indices = [Index(value = ["targetType", "targetKey"])]
)
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val targetType: String, // "track", "album", "artist", "playlist"
    val targetKey: String,
    val body: String,
    val timestampMs: Long? = null,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "scan_reports")
data class ScanReportEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAtMs: Long,
    val finishedAtMs: Long,
    val totalIndexed: Int,
    val addedCount: Int,
    val changedCount: Int,
    val movedCount: Int,
    val missingCount: Int,
    val unreadableCount: Int,
    val skippedThresholdCount: Int,
    val skippedNoMediaCount: Int
)

enum class ScanChangeType(val value: String) {
    ADDED("added"),
    CHANGED("changed"),
    MOVED("moved"),
    MISSING("missing"),
    UNREADABLE("unreadable")
}

@Entity(
    tableName = "scan_report_items",
    foreignKeys = [
        ForeignKey(
            entity = ScanReportEntity::class,
            parentColumns = ["id"],
            childColumns = ["reportId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["reportId"]), Index(value = ["changeType"])]
)
data class ScanReportItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val reportId: Long,
    val changeType: String,
    val title: String,
    val path: String,
    val detail: String = ""
)

/**
 * Projection models for Library grouping queries.
 */
data class AlbumSummary(
    val album: String,
    val albumArtist: String,
    val albumId: Long?,
    val trackCount: Int,
    val totalDurationMs: Long,
    val maxYear: Int?
)

data class ArtistSummary(
    val name: String,
    val trackCount: Int,
    val albumCount: Int
)

data class GroupSummary(
    val name: String,
    val trackCount: Int
)

data class FolderSummary(
    val folderPath: String,
    val folderName: String,
    val trackCount: Int
)

data class LibraryCounts(
    @ColumnInfo(name = "trackCount") val trackCount: Int,
    @ColumnInfo(name = "albumCount") val albumCount: Int,
    @ColumnInfo(name = "artistCount") val artistCount: Int,
    @ColumnInfo(name = "folderCount") val folderCount: Int
)

data class PlaylistSummary(
    val id: Long,
    val name: String,
    val description: String,
    val isSmart: Boolean,
    val isPinned: Boolean,
    val trackCount: Int,
    val smartRuleJson: String? = null,
    val createdAtMs: Long = 0L,
    val updatedAtMs: Long = 0L
)
