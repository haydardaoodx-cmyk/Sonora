package com.example.core.library.data

import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.FolderSummary
import com.example.core.library.data.db.GroupSummary
import com.example.core.library.data.db.LibraryCounts
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.PlaylistEntity
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.ScanReportEntity
import com.example.core.library.data.db.ScanReportItemEntity
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.prefs.SettingsRepository
import com.example.core.library.scanner.MediaStoreScanner
import com.example.core.library.scanner.ScanDiffEngine
import com.example.core.library.scanner.ScanProgress
import com.example.core.library.search.ParsedSearchQuery
import com.example.core.library.search.SearchQueryParser
import com.example.core.library.search.TextNormalizer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class ScanStatus(
    val isScanning: Boolean = false,
    val progress: ScanProgress? = null,
    val lastError: String? = null
)

class LibraryRepository(
    private val database: SonoraDatabase,
    private val scanner: MediaStoreScanner,
    private val settingsRepository: SettingsRepository
) {
    private val trackDao = database.trackDao()
    private val personalDao = database.personalStateDao()
    private val playlistDao = database.playlistDao()
    private val tagAndMoodDao = database.tagAndMoodDao()
    private val scanReportDao = database.scanReportDao()

    private val _scanStatus = MutableStateFlow(ScanStatus())
    val scanStatus: StateFlow<ScanStatus> = _scanStatus.asStateFlow()

    val libraryCounts: Flow<LibraryCounts> = trackDao.observeLibraryCounts()
    val allTracks: Flow<List<TrackEntity>> = trackDao.observeAllTracks()
    val recentlyAdded: Flow<List<TrackEntity>> = trackDao.observeRecentlyAdded(limit = 16)
    val albums: Flow<List<AlbumSummary>> = trackDao.observeAlbums()
    val artists: Flow<List<ArtistSummary>> = trackDao.observeArtists()
    val albumArtists: Flow<List<ArtistSummary>> = trackDao.observeAlbumArtists()
    val genres: Flow<List<GroupSummary>> = trackDao.observeGenres()
    val composers: Flow<List<GroupSummary>> = trackDao.observeComposers()
    val years: Flow<List<GroupSummary>> = trackDao.observeYears()
    val folders: Flow<List<FolderSummary>> = trackDao.observeFolders()
    val playlists: Flow<List<PlaylistSummary>> = playlistDao.observePlaylistSummaries()
    val tags: Flow<List<TagEntity>> = tagAndMoodDao.observeTags()
    val moods: Flow<List<MoodEntity>> = tagAndMoodDao.observeMoods()
    val latestScanReport: Flow<ScanReportEntity?> = scanReportDao.observeLatestReport()
    val recentScanReports: Flow<List<ScanReportEntity>> = scanReportDao.observeRecentReports()

    fun observeReportItems(reportId: Long): Flow<List<ScanReportItemEntity>> =
        scanReportDao.observeItemsForReport(reportId)

    fun observePersonalState(fingerprint: String): Flow<TrackPersonalStateEntity?> =
        personalDao.observeState(fingerprint)

    suspend fun runIncrementalScan(
        onProgress: (ScanProgress) -> Unit = {}
    ): ScanReportEntity = withContext(Dispatchers.IO) {
        _scanStatus.value = ScanStatus(isScanning = true, progress = ScanProgress(0, 0, ""))
        try {
            val startedAt = System.currentTimeMillis()
            val scanSettings = settingsRepository.settingsFlow.first().scanSettings
            val (scannedRecords, noMediaFolders) = scanner.scanDeviceAudio(scanSettings) { prog ->
                _scanStatus.value = ScanStatus(isScanning = true, progress = prog)
                onProgress(prog)
            }
            val existing = trackDao.getAllTracksSnapshot()
            val finishedAt = System.currentTimeMillis()

            val diff = ScanDiffEngine.computeDiff(
                existing = existing,
                scannedRecords = scannedRecords,
                settings = scanSettings,
                noMediaFolders = noMediaFolders,
                startedAtMs = startedAt,
                finishedAtMs = finishedAt
            )

            if (diff.tracksToInsert.isNotEmpty()) {
                trackDao.upsertTracks(diff.tracksToInsert)
                personalDao.insertIfAbsent(
                    diff.tracksToInsert.map { TrackPersonalStateEntity(fingerprint = it.fingerprint) }
                )
            }
            if (diff.tracksToUpdate.isNotEmpty()) {
                trackDao.updateTracks(diff.tracksToUpdate)
            }
            if (diff.missingTrackIds.isNotEmpty()) {
                trackDao.markMissing(diff.missingTrackIds)
            }

            val reportId = scanReportDao.saveReportWithItems(diff.report, diff.reportItems)
            settingsRepository.updateScanSettings { it.copy(lastScanEpochMs = finishedAt) }

            _scanStatus.value = ScanStatus(isScanning = false, progress = null, lastError = null)
            diff.report.copy(id = reportId)
        } catch (e: Exception) {
            _scanStatus.value = ScanStatus(
                isScanning = false,
                progress = null,
                lastError = e.message ?: "Scan failed"
            )
            throw e
        }
    }

    /**
     * Searches tracks using Room FTS4 first, with Arabic normalization,
     * typo-tolerant fallback, and structured query syntax filtering.
     */
    suspend fun searchTracks(rawQuery: String): Pair<ParsedSearchQuery, List<TrackEntity>> =
        withContext(Dispatchers.IO) {
            val parsed = SearchQueryParser.parse(rawQuery)
            if (parsed.isBlank) return@withContext parsed to emptyList()

            val ftsQuery = TextNormalizer.toFtsQuery(parsed.freeText)
            val baseCandidates: List<TrackEntity> = if (ftsQuery.isNotEmpty()) {
                val ftsHits = runCatching { trackDao.searchFts(ftsQuery) }.getOrDefault(emptyList())
                if (ftsHits.isNotEmpty()) {
                    ftsHits
                } else {
                    // Typo-tolerant fallback over active tracks
                    val tokens = TextNormalizer.normalize(parsed.freeText).split(' ').filter { it.isNotBlank() }
                    trackDao.getActiveTracksSnapshot().filter { track ->
                        tokens.all { tok -> TextNormalizer.fuzzyContains(track.normalizedSearchText, tok) }
                    }
                }
            } else {
                trackDao.getActiveTracksSnapshot()
            }

            val filtered = baseCandidates.filter { track ->
                val formatOk = parsed.format == null ||
                    track.formatExtension.equals(parsed.format, ignoreCase = true)
                val artistOk = parsed.artist == null ||
                    TextNormalizer.normalize(track.artist).contains(TextNormalizer.normalize(parsed.artist))
                val albumOk = parsed.album == null ||
                    TextNormalizer.normalize(track.album).contains(TextNormalizer.normalize(parsed.album))
                val genreOk = parsed.genre == null ||
                    TextNormalizer.normalize(track.genre).contains(TextNormalizer.normalize(parsed.genre))
                val yearOk = parsed.yearFilter == null ||
                    SearchQueryParser.matchesYear(track.year, parsed.yearFilter)
                formatOk && artistOk && albumOk && genreOk && yearOk
            }

            parsed to filtered
        }

    suspend fun createPlaylist(name: String, description: String = ""): Long {
        val clean = name.trim()
        if (clean.isEmpty()) return -1L
        return playlistDao.insertPlaylist(
            PlaylistEntity(name = clean, description = description.trim())
        )
    }

    suspend fun deletePlaylist(id: Long) = playlistDao.deletePlaylist(id)

    suspend fun toggleFavorite(fingerprint: String, current: Boolean) {
        val state = personalDao.observeState(fingerprint).first()
            ?: TrackPersonalStateEntity(fingerprint = fingerprint)
        personalDao.upsert(state.copy(isFavorite = !current))
    }

    suspend fun setRatingHalfStars(fingerprint: String, halfStars: Int) {
        val state = personalDao.observeState(fingerprint).first()
            ?: TrackPersonalStateEntity(fingerprint = fingerprint)
        personalDao.upsert(state.copy(ratingHalfStars = halfStars.coerceIn(0, 10)))
    }
}
