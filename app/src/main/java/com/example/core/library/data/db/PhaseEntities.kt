package com.example.core.library.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Phase 3: Playlist folders and custom cover metadata.
 */
@Entity(tableName = "playlist_folders")
data class PlaylistFolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_meta")
data class PlaylistMetaEntity(
    @PrimaryKey val playlistId: Long,
    val folderId: Long? = null,
    val coverUri: String? = null,
    val coverColorArgb: Long = 0xFFFF9B66,
    val sortMode: String = "manual"
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val query: String,
    val isSaved: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

/**
 * Phase 4: Safe metadata edit undo log (original files are never modified destructively).
 */
@Entity(
    tableName = "tag_edit_history",
    indices = [Index(value = ["fingerprint"]), Index(value = ["batchId"])]
)
data class TagEditHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchId: Long,
    val trackId: Long,
    val fingerprint: String,
    val prevTitle: String,
    val prevArtist: String,
    val prevAlbumArtist: String,
    val prevAlbum: String,
    val prevGenre: String,
    val prevComposer: String,
    val prevYear: Int?,
    val prevTrackNumber: Int?,
    val prevDiscNumber: Int?,
    val editedAtMs: Long = System.currentTimeMillis()
)

/**
 * Phase 5: Saved EQ/DSP presets with optional auto-assignment to device/album/artist/genre.
 */
@Entity(tableName = "eq_presets")
data class EqPresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val presetJson: String,
    val assignType: String = "none", // none, device, album, artist, genre
    val assignKey: String = "",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "track_loudness")
data class TrackLoudnessEntity(
    @PrimaryKey val fingerprint: String,
    val integratedLufs: Float,
    val trackGainDb: Float,
    val peakLinear: Float,
    val analyzedAtMs: Long = System.currentTimeMillis()
)

/**
 * Phase 7: Synced lyrics (LRC, word-by-word, translation, transliteration) and play events for stats.
 */
@Entity(tableName = "lyrics")
data class LyricsEntity(
    @PrimaryKey val fingerprint: String,
    val lrcContent: String,
    val translationContent: String = "",
    val transliterationContent: String = "",
    val offsetMs: Long = 0L,
    val isRtl: Boolean = false,
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "play_events",
    indices = [Index(value = ["playedAtMs"]), Index(value = ["fingerprint"])]
)
data class PlayEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val formatExtension: String,
    val durationPlayedMs: Long,
    val playedAtMs: Long = System.currentTimeMillis()
)

/**
 * Phase 8: Long-audio bookmarks, playlist alarms, and offline scrobble queue.
 */
@Entity(
    tableName = "bookmarks",
    indices = [Index(value = ["fingerprint"])]
)
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val positionMs: Long,
    val note: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val hour: Int,
    val minute: Int,
    val playlistId: Long? = null,
    val enabled: Boolean = true,
    val gradualFadeSec: Int = 30
)

@Entity(tableName = "scrobble_queue")
data class ScrobbleQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val artist: String,
    val title: String,
    val album: String,
    val startedAtSec: Long,
    val service: String = "listenbrainz", // listenbrainz, lastfm
    val synced: Boolean = false
)

/**
 * Normalized multi-value artist & genre relations populated via MultiValueSplitter
 * so Artists, Album Artists, Genres, counts, and detail pages stay in sync.
 */
@Entity(
    tableName = "track_artist_relations",
    primaryKeys = ["trackId", "nameKey", "isAlbumArtist"],
    indices = [Index(value = ["nameKey"]), Index(value = ["isAlbumArtist"])]
)
data class TrackArtistRelationEntity(
    val trackId: Long,
    val name: String,
    val nameKey: String,
    val isAlbumArtist: Boolean
)

@Entity(
    tableName = "track_genre_relations",
    primaryKeys = ["trackId", "nameKey"],
    indices = [Index(value = ["nameKey"])]
)
data class TrackGenreRelationEntity(
    val trackId: Long,
    val name: String,
    val nameKey: String
)

@Dao
interface PhaseDao {
    // Playlist folders & meta
    @Query("SELECT * FROM playlist_folders ORDER BY name COLLATE NOCASE ASC")
    fun observePlaylistFolders(): Flow<List<PlaylistFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistFolder(folder: PlaylistFolderEntity): Long

    @Query("DELETE FROM playlist_folders WHERE id = :id")
    suspend fun deletePlaylistFolder(id: Long)

    @Query("SELECT * FROM playlist_meta")
    fun observePlaylistMeta(): Flow<List<PlaylistMetaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlaylistMeta(meta: PlaylistMetaEntity)

    // Playlist track membership
    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    fun observePlaylistTracks(playlistId: Long): Flow<List<PlaylistTrackCrossRef>>

    @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistTracksSnapshot(playlistId: Long): List<PlaylistTrackCrossRef>

    @Query("SELECT * FROM playlist_tracks")
    suspend fun getAllPlaylistTracksSnapshot(): List<PlaylistTrackCrossRef>

    @Query("SELECT * FROM playlist_tracks ORDER BY playlistId ASC, position ASC")
    fun observeAllPlaylistTracks(): Flow<List<PlaylistTrackCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylistTracks(refs: List<PlaylistTrackCrossRef>)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun clearPlaylistTracks(playlistId: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND fingerprint = :fingerprint")
    suspend fun removeTrackFromPlaylist(playlistId: Long, fingerprint: String)

    @Query("SELECT * FROM playlists ORDER BY isPinned DESC, updatedAtMs DESC")
    suspend fun getAllPlaylistsSnapshot(): List<PlaylistEntity>

    @Query("UPDATE playlists SET name = :name, description = :description, isPinned = :isPinned, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun updatePlaylist(id: Long, name: String, description: String, isPinned: Boolean, updatedAtMs: Long)

    // Recent & saved searches
    @Query("SELECT * FROM recent_searches ORDER BY isSaved DESC, updatedAtMs DESC LIMIT 20")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentSearch(entry: RecentSearchEntity)

    @Query("DELETE FROM recent_searches WHERE query = :query")
    suspend fun deleteRecentSearch(query: String)

    @Query("DELETE FROM recent_searches WHERE isSaved = 0")
    suspend fun clearUnsavedSearches()

    // Tags, moods, notes full access
    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteTag(id: Long)

    @Query("SELECT * FROM track_tags")
    fun observeAllTrackTags(): Flow<List<TrackTagCrossRef>>

    @Query("SELECT * FROM track_tags")
    suspend fun getAllTrackTagsSnapshot(): List<TrackTagCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrackTag(ref: TrackTagCrossRef)

    @Query("DELETE FROM track_tags WHERE fingerprint = :fingerprint AND tagId = :tagId")
    suspend fun deleteTrackTag(fingerprint: String, tagId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMood(mood: MoodEntity): Long

    @Query("SELECT * FROM track_moods")
    fun observeAllTrackMoods(): Flow<List<TrackMoodCrossRef>>

    @Query("SELECT * FROM track_moods")
    suspend fun getAllTrackMoodsSnapshot(): List<TrackMoodCrossRef>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTrackMood(ref: TrackMoodCrossRef)

    @Query("DELETE FROM track_moods WHERE fingerprint = :fingerprint AND moodId = :moodId")
    suspend fun deleteTrackMood(fingerprint: String, moodId: Long)

    @Query("SELECT * FROM notes ORDER BY createdAtMs DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE targetType = :type AND targetKey = :key ORDER BY COALESCE(timestampMs, 0) ASC, createdAtMs DESC")
    fun observeNotesFor(type: String, key: String): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesSnapshot(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNote(id: Long)

    // Tag edit undo log
    @Query("SELECT * FROM tag_edit_history ORDER BY editedAtMs DESC LIMIT 50")
    fun observeTagEditHistory(): Flow<List<TagEditHistoryEntity>>

    @Query("SELECT * FROM tag_edit_history WHERE batchId = :batchId")
    suspend fun getHistoryForBatch(batchId: Long): List<TagEditHistoryEntity>

    @Insert
    suspend fun insertTagEditHistory(items: List<TagEditHistoryEntity>)

    @Query("DELETE FROM tag_edit_history WHERE batchId = :batchId")
    suspend fun deleteHistoryBatch(batchId: Long)

    // EQ presets & loudness
    @Query("SELECT * FROM eq_presets ORDER BY updatedAtMs DESC")
    fun observeEqPresets(): Flow<List<EqPresetEntity>>

    @Query("SELECT * FROM eq_presets")
    suspend fun getAllEqPresetsSnapshot(): List<EqPresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEqPreset(preset: EqPresetEntity): Long

    @Query("DELETE FROM eq_presets WHERE id = :id")
    suspend fun deleteEqPreset(id: Long)

    @Query("SELECT * FROM track_loudness WHERE fingerprint = :fingerprint LIMIT 1")
    suspend fun getLoudness(fingerprint: String): TrackLoudnessEntity?

    @Query("SELECT * FROM track_loudness")
    fun observeAllLoudness(): Flow<List<TrackLoudnessEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLoudness(entry: TrackLoudnessEntity)

    // Lyrics
    @Query("SELECT * FROM lyrics WHERE fingerprint = :fingerprint LIMIT 1")
    fun observeLyrics(fingerprint: String): Flow<LyricsEntity?>

    @Query("SELECT * FROM lyrics")
    suspend fun getAllLyricsSnapshot(): List<LyricsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLyrics(lyrics: LyricsEntity)

    @Query("DELETE FROM lyrics WHERE fingerprint = :fingerprint")
    suspend fun deleteLyrics(fingerprint: String)

    // Play events / statistics
    @Query("SELECT * FROM play_events ORDER BY playedAtMs DESC")
    fun observePlayEvents(): Flow<List<PlayEventEntity>>

    @Query("SELECT * FROM play_events ORDER BY playedAtMs DESC")
    suspend fun getPlayEventsSnapshot(): List<PlayEventEntity>

    @Query("SELECT * FROM play_events WHERE fingerprint = :fingerprint ORDER BY playedAtMs DESC")
    fun observePlayEventsForTrack(fingerprint: String): Flow<List<PlayEventEntity>>

    @Query(
        """
        SELECT COUNT(*) AS playCount,
               MIN(playedAtMs) AS firstPlayedAtMs,
               MAX(playedAtMs) AS lastPlayedAtMs,
               COALESCE(SUM(durationPlayedMs), 0) AS totalListenMs
        FROM play_events
        WHERE fingerprint = :fingerprint
        """
    )
    fun observeTrackPlayStats(fingerprint: String): Flow<TrackPlayStatsSummary>

    @Insert
    suspend fun insertPlayEvent(event: PlayEventEntity)

    @Query("DELETE FROM play_events")
    suspend fun clearPlayEvents()

    // Bookmarks
    @Query("SELECT * FROM bookmarks WHERE fingerprint = :fingerprint ORDER BY positionMs ASC")
    fun observeBookmarks(fingerprint: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmarks ORDER BY createdAtMs ASC")
    suspend fun getAllBookmarksSnapshot(): List<BookmarkEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookmark(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun deleteBookmark(id: Long)

    // Alarms
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC")
    fun observeAlarms(): Flow<List<AlarmEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlarm(alarm: AlarmEntity): Long

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun deleteAlarm(id: Long)

    // Offline scrobble queue
    @Query("SELECT * FROM scrobble_queue ORDER BY startedAtSec DESC LIMIT 100")
    fun observeScrobbleQueue(): Flow<List<ScrobbleQueueEntity>>

    @Insert
    suspend fun insertScrobble(item: ScrobbleQueueEntity)

    @Query("DELETE FROM scrobble_queue WHERE id = :id")
    suspend fun deleteScrobble(id: Long)

    @Query("DELETE FROM scrobble_queue")
    suspend fun clearScrobbleQueue()

    // Multi-value artist & genre relations
    @Query(
        """
        SELECT r.name AS name,
               COUNT(DISTINCT r.trackId) AS trackCount,
               COUNT(DISTINCT NULLIF(t.album, '')) AS albumCount
        FROM track_artist_relations r
        JOIN tracks t ON t.id = r.trackId
        WHERE t.isMissing = 0 AND r.isAlbumArtist = 0
        GROUP BY r.nameKey
        ORDER BY r.name COLLATE NOCASE ASC
        """
    )
    fun observeSplitArtists(): Flow<List<ArtistSummary>>

    @Query(
        """
        SELECT r.name AS name,
               COUNT(DISTINCT r.trackId) AS trackCount,
               COUNT(DISTINCT NULLIF(t.album, '')) AS albumCount
        FROM track_artist_relations r
        JOIN tracks t ON t.id = r.trackId
        WHERE t.isMissing = 0 AND r.isAlbumArtist = 1
        GROUP BY r.nameKey
        ORDER BY r.name COLLATE NOCASE ASC
        """
    )
    fun observeSplitAlbumArtists(): Flow<List<ArtistSummary>>

    @Query(
        """
        SELECT r.name AS name,
               COUNT(DISTINCT r.trackId) AS trackCount
        FROM track_genre_relations r
        JOIN tracks t ON t.id = r.trackId
        WHERE t.isMissing = 0
        GROUP BY r.nameKey
        ORDER BY r.name COLLATE NOCASE ASC
        """
    )
    fun observeSplitGenres(): Flow<List<GroupSummary>>

    @Query("SELECT COUNT(DISTINCT nameKey) FROM track_artist_relations WHERE isAlbumArtist = 0")
    fun observeSplitArtistCount(): Flow<Int>

    @Query("DELETE FROM track_artist_relations")
    suspend fun clearArtistRelations()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertArtistRelations(items: List<TrackArtistRelationEntity>)

    @Query("DELETE FROM track_genre_relations")
    suspend fun clearGenreRelations()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGenreRelations(items: List<TrackGenreRelationEntity>)

    @Query("SELECT COUNT(*) FROM track_artist_relations")
    suspend fun countArtistRelations(): Int
}

data class TrackPlayStatsSummary(
    val playCount: Int = 0,
    val firstPlayedAtMs: Long? = null,
    val lastPlayedAtMs: Long? = null,
    val totalListenMs: Long = 0L
)

object SonoraPhaseMigrations {
    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_folders` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `playlist_meta` (`playlistId` INTEGER NOT NULL, `folderId` INTEGER, `coverUri` TEXT, `coverColorArgb` INTEGER NOT NULL, `sortMode` TEXT NOT NULL, PRIMARY KEY(`playlistId`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `recent_searches` (`query` TEXT NOT NULL, `isSaved` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`query`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `tag_edit_history` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `batchId` INTEGER NOT NULL, `trackId` INTEGER NOT NULL, `fingerprint` TEXT NOT NULL, `prevTitle` TEXT NOT NULL, `prevArtist` TEXT NOT NULL, `prevAlbumArtist` TEXT NOT NULL, `prevAlbum` TEXT NOT NULL, `prevGenre` TEXT NOT NULL, `prevComposer` TEXT NOT NULL, `prevYear` INTEGER, `prevTrackNumber` INTEGER, `prevDiscNumber` INTEGER, `editedAtMs` INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tag_edit_history_fingerprint` ON `tag_edit_history` (`fingerprint`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_tag_edit_history_batchId` ON `tag_edit_history` (`batchId`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `eq_presets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `presetJson` TEXT NOT NULL, `assignType` TEXT NOT NULL, `assignKey` TEXT NOT NULL, `updatedAtMs` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `track_loudness` (`fingerprint` TEXT NOT NULL, `integratedLufs` REAL NOT NULL, `trackGainDb` REAL NOT NULL, `peakLinear` REAL NOT NULL, `analyzedAtMs` INTEGER NOT NULL, PRIMARY KEY(`fingerprint`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `lyrics` (`fingerprint` TEXT NOT NULL, `lrcContent` TEXT NOT NULL, `translationContent` TEXT NOT NULL, `transliterationContent` TEXT NOT NULL, `offsetMs` INTEGER NOT NULL, `isRtl` INTEGER NOT NULL, `updatedAtMs` INTEGER NOT NULL, PRIMARY KEY(`fingerprint`))")
            db.execSQL("CREATE TABLE IF NOT EXISTS `play_events` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fingerprint` TEXT NOT NULL, `title` TEXT NOT NULL, `artist` TEXT NOT NULL, `album` TEXT NOT NULL, `genre` TEXT NOT NULL, `formatExtension` TEXT NOT NULL, `durationPlayedMs` INTEGER NOT NULL, `playedAtMs` INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_events_playedAtMs` ON `play_events` (`playedAtMs`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_events_fingerprint` ON `play_events` (`fingerprint`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `bookmarks` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fingerprint` TEXT NOT NULL, `positionMs` INTEGER NOT NULL, `note` TEXT NOT NULL, `createdAtMs` INTEGER NOT NULL)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_bookmarks_fingerprint` ON `bookmarks` (`fingerprint`)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `alarms` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `label` TEXT NOT NULL, `hour` INTEGER NOT NULL, `minute` INTEGER NOT NULL, `playlistId` INTEGER, `enabled` INTEGER NOT NULL, `gradualFadeSec` INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE IF NOT EXISTS `scrobble_queue` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `fingerprint` TEXT NOT NULL, `artist` TEXT NOT NULL, `title` TEXT NOT NULL, `album` TEXT NOT NULL, `startedAtSec` INTEGER NOT NULL, `service` TEXT NOT NULL, `synced` INTEGER NOT NULL)")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            // Non-destructive upgrade ensuring composite lookup index exists on play_events.
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_events_fingerprint` ON `play_events` (`fingerprint`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_play_events_playedAtMs` ON `play_events` (`playedAtMs`)")
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `track_artist_relations` (`trackId` INTEGER NOT NULL, `name` TEXT NOT NULL, `nameKey` TEXT NOT NULL, `isAlbumArtist` INTEGER NOT NULL, PRIMARY KEY(`trackId`, `nameKey`, `isAlbumArtist`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_artist_relations_nameKey` ON `track_artist_relations` (`nameKey`)")
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_artist_relations_isAlbumArtist` ON `track_artist_relations` (`isAlbumArtist`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `track_genre_relations` (`trackId` INTEGER NOT NULL, `name` TEXT NOT NULL, `nameKey` TEXT NOT NULL, PRIMARY KEY(`trackId`, `nameKey`))"
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_genre_relations_nameKey` ON `track_genre_relations` (`nameKey`)")
        }
    }
}
