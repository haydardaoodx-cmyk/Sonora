package com.example.core.library.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {
    @Query("SELECT * FROM tracks WHERE isMissing = 0 ORDER BY title COLLATE NOCASE ASC")
    fun observeAllTracks(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks WHERE isMissing = 0 ORDER BY dateAddedEpochSec DESC LIMIT :limit")
    fun observeRecentlyAdded(limit: Int = 20): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks")
    suspend fun getAllTracksSnapshot(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getTrackById(id: Long): TrackEntity?

    @Query(
        """
        SELECT COUNT(*) AS trackCount,
               COUNT(DISTINCT NULLIF(album, '')) AS albumCount,
               COUNT(DISTINCT NULLIF(artist, '')) AS artistCount,
               COUNT(DISTINCT NULLIF(folderPath, '')) AS folderCount
        FROM tracks WHERE isMissing = 0
        """
    )
    fun observeLibraryCounts(): Flow<LibraryCounts>

    @Query(
        """
        SELECT album,
               MAX(CASE WHEN albumArtist != '' THEN albumArtist ELSE artist END) AS albumArtist,
               MAX(albumId) AS albumId,
               COUNT(*) AS trackCount,
               SUM(durationMs) AS totalDurationMs,
               MAX(year) AS maxYear
        FROM tracks
        WHERE isMissing = 0 AND album != ''
        GROUP BY album
        ORDER BY album COLLATE NOCASE ASC
        """
    )
    fun observeAlbums(): Flow<List<AlbumSummary>>

    @Query(
        """
        SELECT artist AS name,
               COUNT(*) AS trackCount,
               COUNT(DISTINCT NULLIF(album, '')) AS albumCount
        FROM tracks
        WHERE isMissing = 0 AND artist != ''
        GROUP BY artist
        ORDER BY artist COLLATE NOCASE ASC
        """
    )
    fun observeArtists(): Flow<List<ArtistSummary>>

    @Query(
        """
        SELECT (CASE WHEN albumArtist != '' THEN albumArtist ELSE artist END) AS name,
               COUNT(*) AS trackCount,
               COUNT(DISTINCT NULLIF(album, '')) AS albumCount
        FROM tracks
        WHERE isMissing = 0
        GROUP BY name
        ORDER BY name COLLATE NOCASE ASC
        """
    )
    fun observeAlbumArtists(): Flow<List<ArtistSummary>>

    @Query(
        """
        SELECT genre AS name, COUNT(*) AS trackCount
        FROM tracks WHERE isMissing = 0 AND genre != ''
        GROUP BY genre ORDER BY genre COLLATE NOCASE ASC
        """
    )
    fun observeGenres(): Flow<List<GroupSummary>>

    @Query(
        """
        SELECT composer AS name, COUNT(*) AS trackCount
        FROM tracks WHERE isMissing = 0 AND composer != ''
        GROUP BY composer ORDER BY composer COLLATE NOCASE ASC
        """
    )
    fun observeComposers(): Flow<List<GroupSummary>>

    @Query(
        """
        SELECT CAST(year AS TEXT) AS name, COUNT(*) AS trackCount
        FROM tracks WHERE isMissing = 0 AND year IS NOT NULL AND year > 0
        GROUP BY year ORDER BY year DESC
        """
    )
    fun observeYears(): Flow<List<GroupSummary>>

    @Query(
        """
        SELECT folderPath, folderName, COUNT(*) AS trackCount
        FROM tracks WHERE isMissing = 0
        GROUP BY folderPath, folderName
        ORDER BY folderName COLLATE NOCASE ASC
        """
    )
    fun observeFolders(): Flow<List<FolderSummary>>

    @Query(
        """
        SELECT tracks.* FROM tracks
        JOIN tracks_fts ON tracks.rowid = tracks_fts.rowid
        WHERE tracks.isMissing = 0 AND tracks_fts MATCH :ftsQuery
        ORDER BY tracks.title COLLATE NOCASE ASC
        LIMIT 200
        """
    )
    suspend fun searchFts(ftsQuery: String): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE isMissing = 0")
    suspend fun getActiveTracksSnapshot(): List<TrackEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTracks(tracks: List<TrackEntity>): List<Long>

    @Update
    suspend fun updateTracks(tracks: List<TrackEntity>)

    @Query("UPDATE tracks SET isMissing = 1 WHERE id IN (:ids)")
    suspend fun markMissing(ids: List<Long>)

    @Query("DELETE FROM tracks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}

@Dao
interface PersonalStateDao {
    @Query("SELECT * FROM track_personal_states WHERE fingerprint = :fingerprint LIMIT 1")
    fun observeState(fingerprint: String): Flow<TrackPersonalStateEntity?>

    @Query("SELECT * FROM track_personal_states")
    fun observeAllStates(): Flow<List<TrackPersonalStateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(state: TrackPersonalStateEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(states: List<TrackPersonalStateEntity>)
}

@Dao
interface PlaylistDao {
    @Query(
        """
        SELECT p.id, p.name, p.description, p.isSmart, p.isPinned,
               COUNT(pt.fingerprint) AS trackCount,
               p.smartRuleJson, p.createdAtMs, p.updatedAtMs
        FROM playlists p
        LEFT JOIN playlist_tracks pt ON p.id = pt.playlistId
        GROUP BY p.id
        ORDER BY p.isPinned DESC, p.updatedAtMs DESC
        """
    )
    fun observePlaylistSummaries(): Flow<List<PlaylistSummary>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun renamePlaylist(id: Long, name: String, updatedAtMs: Long = System.currentTimeMillis())

    @Query("UPDATE playlists SET isPinned = :isPinned, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun setPlaylistPinned(id: Long, isPinned: Boolean, updatedAtMs: Long = System.currentTimeMillis())

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)
}

@Dao
interface TagAndMoodDao {
    @Query("SELECT * FROM tags ORDER BY groupName ASC, name ASC")
    fun observeTags(): Flow<List<TagEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Query("SELECT * FROM moods ORDER BY isBuiltIn DESC, name ASC")
    fun observeMoods(): Flow<List<MoodEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMoods(moods: List<MoodEntity>)
}

@Dao
interface ScanReportDao {
    @Query("SELECT * FROM scan_reports ORDER BY finishedAtMs DESC LIMIT 1")
    fun observeLatestReport(): Flow<ScanReportEntity?>

    @Query("SELECT * FROM scan_reports ORDER BY finishedAtMs DESC LIMIT 20")
    fun observeRecentReports(): Flow<List<ScanReportEntity>>

    @Query("SELECT * FROM scan_report_items WHERE reportId = :reportId ORDER BY id ASC")
    fun observeItemsForReport(reportId: Long): Flow<List<ScanReportItemEntity>>

    @Insert
    suspend fun insertReport(report: ScanReportEntity): Long

    @Insert
    suspend fun insertItems(items: List<ScanReportItemEntity>)

    @Transaction
    suspend fun saveReportWithItems(
        report: ScanReportEntity,
        items: List<ScanReportItemEntity>
    ): Long {
        val reportId = insertReport(report)
        if (items.isNotEmpty()) {
            insertItems(items.map { it.copy(reportId = reportId) })
        }
        return reportId
    }
}
