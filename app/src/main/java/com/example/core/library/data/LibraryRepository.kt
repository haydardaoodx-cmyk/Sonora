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
import com.example.core.library.data.db.TrackArtistRelationEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackGenreRelationEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.prefs.SettingsRepository
import android.content.Context
import com.example.core.library.scanner.DiscoveredFolder
import com.example.core.library.scanner.FileSystemMusicScanner
import com.example.core.library.scanner.MediaStoreScanner
import com.example.core.library.scanner.ScanDiffEngine
import com.example.core.library.scanner.ScanProgress
import com.example.core.library.search.ParsedSearchQuery
import com.example.core.library.search.SearchQueryParser
import com.example.core.library.search.TextNormalizer
import com.example.core.library.tags.MultiValueConfig
import com.example.core.library.tags.MultiValueSplitter
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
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
    private val settingsRepository: SettingsRepository,
    private val context: Context? = null
) {
    private val trackDao = database.trackDao()
    private val personalDao = database.personalStateDao()
    private val playlistDao = database.playlistDao()
    private val tagAndMoodDao = database.tagAndMoodDao()
    private val scanReportDao = database.scanReportDao()

    private val _scanStatus = MutableStateFlow(ScanStatus())
    val scanStatus: StateFlow<ScanStatus> = _scanStatus.asStateFlow()

    private val phaseDao = database.phaseDao()

    val libraryCounts: Flow<LibraryCounts> = combine(
        trackDao.observeLibraryCounts(),
        phaseDao.observeSplitArtistCount()
    ) { counts, splitArtists ->
        if (splitArtists > 0) counts.copy(artistCount = splitArtists) else counts
    }
    val allTracks: Flow<List<TrackEntity>> = trackDao.observeAllTracks()
    val recentlyAdded: Flow<List<TrackEntity>> = trackDao.observeRecentlyAdded(limit = 16)
    val albums: Flow<List<AlbumSummary>> = trackDao.observeAlbums()
    val artists: Flow<List<ArtistSummary>> = combine(
        phaseDao.observeSplitArtists(),
        trackDao.observeArtists()
    ) { split, raw -> split.ifEmpty { raw } }
    val albumArtists: Flow<List<ArtistSummary>> = combine(
        phaseDao.observeSplitAlbumArtists(),
        trackDao.observeAlbumArtists()
    ) { split, raw -> split.ifEmpty { raw } }
    val genres: Flow<List<GroupSummary>> = combine(
        phaseDao.observeSplitGenres(),
        trackDao.observeGenres()
    ) { split, raw -> split.ifEmpty { raw } }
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

    suspend fun discoverAudioFolders(): List<DiscoveredFolder> {
        val merged = linkedMapOf<String, DiscoveredFolder>()
        val direct = if (FileSystemMusicScanner.hasAllFilesAccess()) {
            FileSystemMusicScanner.discoverAllMusicFolders(respectNoMedia = false)
        } else {
            emptyList()
        }
        val source = if (direct.isNotEmpty()) direct else scanner.discoverAudioFolders()
        for (folder in source) {
            val display = com.example.core.library.data.prefs.ScanSettings
                .displayRelativePath(folder.folderPath)
                .ifBlank { folder.folderPath }
            val key = com.example.core.library.data.prefs.ScanSettings
                .canonicalRelativePath(folder.folderPath)
            val prev = merged[key]
            if (prev == null) {
                merged[key] = folder.copy(
                    folderPath = display,
                    folderName = display.substringAfterLast('/').ifBlank { folder.folderName }
                )
            } else {
                merged[key] = prev.copy(trackCount = maxOf(prev.trackCount, folder.trackCount))
            }
        }
        return merged.values.sortedWith(
            compareByDescending<DiscoveredFolder> { it.trackCount }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.folderName }
        )
    }

    suspend fun runIncrementalScan(
        onProgress: (ScanProgress) -> Unit = {}
    ): ScanReportEntity = withContext(Dispatchers.IO) {
        _scanStatus.value = ScanStatus(isScanning = true, progress = ScanProgress(0, 0, ""))
        try {
            val startedAt = System.currentTimeMillis()
            val scanSettings = settingsRepository.settingsFlow.first().scanSettings
            val existing = trackDao.getAllTracksSnapshot()

            val (scannedRecords, noMediaFolders) = if (
                context != null && FileSystemMusicScanner.hasAllFilesAccess()
            ) {
                val (msRecords, msNoMedia) = runCatching {
                    scanner.scanDeviceAudio(scanSettings) { }
                }.getOrDefault(emptyList<com.example.core.library.scanner.ScannedAudioRecord>() to emptySet())
                val msHints = msRecords
                    .filter { it.filePath.isNotBlank() }
                    .associateBy { FileSystemMusicScanner.normalizePathKey(it.filePath) }
                val (fsRecords, fsNoMedia) = FileSystemMusicScanner.scanAudioFiles(
                    context = context,
                    settings = scanSettings,
                    existingTracks = existing,
                    mediaStoreHintsByPath = msHints
                ) { prog ->
                    _scanStatus.value = ScanStatus(isScanning = true, progress = prog)
                    onProgress(prog)
                }
                val emptySelection = scanSettings.musicSourceMode == com.example.core.library.data.prefs.MusicSourceMode.SELECTED_FOLDERS &&
                    scanSettings.selectedFolders.isEmpty()
                if (fsRecords.isNotEmpty() || emptySelection ||
                    scanSettings.musicSourceMode == com.example.core.library.data.prefs.MusicSourceMode.SELECTED_FOLDERS
                ) {
                    fsRecords to (fsNoMedia + msNoMedia)
                } else {
                    msRecords to msNoMedia
                }
            } else {
                scanner.scanDeviceAudio(scanSettings) { prog ->
                    _scanStatus.value = ScanStatus(isScanning = true, progress = prog)
                    onProgress(prog)
                }
            }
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
            val multiValueConfig = settingsRepository.settingsFlow.first().multiValueConfig
            reindexMultiValueRelations(multiValueConfig)

            _scanStatus.value = ScanStatus(isScanning = false, progress = null, lastError = null)
            com.example.core.ui.AlbumArtResolver.clearMissingCache()
            context?.let { ctx ->
                com.example.core.library.scanner.ArtworkCacheWorker.enqueue(ctx)
            }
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
     * Rebuilds normalized artist, album-artist, and genre relation tables using the enabled
     * separators and exceptions so every tab, count, and page updates immediately.
     */
    suspend fun reindexMultiValueRelations(config: MultiValueConfig) = withContext(Dispatchers.IO) {
        val activeTracks = trackDao.getActiveTracksSnapshot()
        val artistRels = ArrayList<TrackArtistRelationEntity>(activeTracks.size * 2)
        val genreRels = ArrayList<TrackGenreRelationEntity>(activeTracks.size)

        for (track in activeTracks) {
            if (track.artist.isNotBlank()) {
                MultiValueSplitter.split(track.artist, config).forEach { name ->
                    artistRels.add(
                        TrackArtistRelationEntity(
                            trackId = track.id,
                            name = name,
                            nameKey = name.lowercase(),
                            isAlbumArtist = false
                        )
                    )
                }
            }
            val aaRaw = track.albumArtist.ifBlank { track.artist }
            if (aaRaw.isNotBlank()) {
                MultiValueSplitter.split(aaRaw, config).forEach { name ->
                    artistRels.add(
                        TrackArtistRelationEntity(
                            trackId = track.id,
                            name = name,
                            nameKey = name.lowercase(),
                            isAlbumArtist = true
                        )
                    )
                }
            }
            if (track.genre.isNotBlank()) {
                MultiValueSplitter.split(track.genre, config).forEach { name ->
                    genreRels.add(
                        TrackGenreRelationEntity(
                            trackId = track.id,
                            name = name,
                            nameKey = name.lowercase()
                        )
                    )
                }
            }
        }

        database.withTransaction {
            phaseDao.clearArtistRelations()
            phaseDao.clearGenreRelations()
            artistRels.chunked(500).forEach { phaseDao.insertArtistRelations(it) }
            genreRels.chunked(500).forEach { phaseDao.insertGenreRelations(it) }
        }
    }

    suspend fun ensureMultiValueRelationsIndexed() = withContext(Dispatchers.IO) {
        val activeCount = trackDao.getActiveTracksSnapshot().size
        if (activeCount > 0 && phaseDao.countArtistRelations() == 0) {
            val cfg = settingsRepository.settingsFlow.first().multiValueConfig
            reindexMultiValueRelations(cfg)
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

            val personalMap = personalDao.observeAllStates().first().associateBy { it.fingerprint }
            val tagLookup = tagAndMoodDao.observeTags().first().associateBy { it.id }
            val tagNamesByFp = database.phaseDao().getAllTrackTagsSnapshot()
                .groupBy { it.fingerprint }
                .mapValues { e -> e.value.mapNotNull { tagLookup[it.tagId]?.name?.lowercase() }.toSet() }
            val moodLookup = tagAndMoodDao.observeMoods().first().associateBy { it.id }
            val moodNamesByFp = database.phaseDao().getAllTrackMoodsSnapshot()
                .groupBy { it.fingerprint }
                .mapValues { e -> e.value.mapNotNull { moodLookup[it.moodId]?.name?.lowercase() }.toSet() }
            val notesByFp = database.phaseDao().getAllNotesSnapshot()
                .filter { it.targetType == "track" }
                .groupBy { it.targetKey }
                .mapValues { e -> e.value.joinToString(" ") { it.body } }

            val rawTokens = rawQuery.trim().split(Regex("\\s+"))
            val tagFilter = rawTokens.firstOrNull { it.startsWith("tag:", true) }?.substringAfter(":")?.lowercase()
            val moodFilter = rawTokens.firstOrNull { it.startsWith("mood:", true) }?.substringAfter(":")?.lowercase()
            val noteFilter = rawTokens.firstOrNull { it.startsWith("note:", true) }?.substringAfter(":")?.lowercase()
            val ratingMin = rawTokens.firstOrNull { it.startsWith("rating:", true) }?.substringAfter(":")?.toFloatOrNull()
            val hasExtraFilter = tagFilter != null || moodFilter != null || noteFilter != null || ratingMin != null

            val cleanFreeText = rawTokens.filterNot {
                it.startsWith("tag:", true) || it.startsWith("mood:", true) ||
                    it.startsWith("note:", true) || it.startsWith("rating:", true) ||
                    it.contains(":")
            }.joinToString(" ")

            val ftsQuery = TextNormalizer.toFtsQuery(if (hasExtraFilter) cleanFreeText else parsed.freeText)
            val baseCandidates: List<TrackEntity> = if (ftsQuery.isNotEmpty()) {
                val ftsHits = runCatching { trackDao.searchFts(ftsQuery) }.getOrDefault(emptyList())
                if (ftsHits.isNotEmpty()) {
                    ftsHits
                } else {
                    val tokens = TextNormalizer.normalize(if (hasExtraFilter) cleanFreeText else parsed.freeText)
                        .split(' ').filter { it.isNotBlank() }
                    trackDao.getActiveTracksSnapshot().filter { track ->
                        val noteStr = notesByFp[track.fingerprint].orEmpty()
                        val tagStr = tagNamesByFp[track.fingerprint].orEmpty().joinToString(" ")
                        val moodStr = moodNamesByFp[track.fingerprint].orEmpty().joinToString(" ")
                        val haystack = "${track.normalizedSearchText} ${TextNormalizer.normalize("$noteStr $tagStr $moodStr")}"
                        tokens.all { tok -> TextNormalizer.fuzzyContains(haystack, tok) }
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
                val tagOk = tagFilter == null || tagNamesByFp[track.fingerprint].orEmpty().any { it.contains(tagFilter) }
                val moodOk = moodFilter == null || moodNamesByFp[track.fingerprint].orEmpty().any { it.contains(moodFilter) }
                val noteOk = noteFilter == null || TextNormalizer.normalize(notesByFp[track.fingerprint].orEmpty()).contains(TextNormalizer.normalize(noteFilter))
                val ratingOk = ratingMin == null || ((personalMap[track.fingerprint]?.ratingHalfStars ?: 0) / 2f) >= ratingMin
                formatOk && artistOk && albumOk && genreOk && yearOk && tagOk && moodOk && noteOk && ratingOk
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
