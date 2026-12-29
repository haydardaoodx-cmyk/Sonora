package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.audio.AudioCapabilitiesDetector
import com.example.core.audio.HardwareAudioCapabilities
import com.example.core.companion.AutoBackupWorker
import com.example.core.audio.dsp.DspConfig
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.SonoraPlayerController
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.library.data.LibraryRepository
import com.example.core.library.data.ScanStatus
import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.FolderSummary
import com.example.core.library.data.db.GroupSummary
import com.example.core.library.data.db.LibraryCounts
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.ScanReportEntity
import com.example.core.library.data.db.ScanReportItemEntity
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import com.example.core.library.tags.ArtistIndex
import com.example.core.library.tags.MultiValueConfig
import com.example.core.library.data.prefs.AudioPreferences
import com.example.core.library.data.prefs.CompanionPreferences
import com.example.core.library.data.prefs.FolderFilterMode
import com.example.core.library.data.prefs.HeadphoneBehavior
import com.example.core.library.data.prefs.NavTab
import com.example.core.library.data.prefs.SettingsRepository
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.scanner.DiscoveredFolder
import com.example.core.library.scanner.LibraryScanWorker
import com.example.core.library.search.ParsedSearchQuery
import com.example.core.library.playlists.SmartEvalContext
import com.example.core.library.playlists.SmartPlaylistEngine
import com.example.core.library.playlists.SmartPlaylistSpec
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SortListKeys
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchUiState(
    val query: String = "",
    val parsedQuery: ParsedSearchQuery = ParsedSearchQuery(),
    val results: List<TrackEntity> = emptyList(),
    val isSearching: Boolean = false
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel
class SonoraViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val database: SonoraDatabase,
    private val libraryRepo: LibraryRepository,
    private val settingsRepo: SettingsRepository,
    private val playerController: SonoraPlayerController
) : ViewModel() {

    private val audioCapabilitiesDetector = AudioCapabilitiesDetector(appContext)

    val settings: StateFlow<SonoraSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SonoraSettings())

    val libraryCounts: StateFlow<LibraryCounts> = libraryRepo.libraryCounts
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            LibraryCounts(0, 0, 0, 0)
        )

    val scanStatus: StateFlow<ScanStatus> = libraryRepo.scanStatus

    val playbackState: StateFlow<PlaybackUiState> = playerController.state

    val albumArtAccent: StateFlow<Color?> = playerController.artworkAccent
    val artworkPalette: StateFlow<com.example.core.designsystem.SonoraArtworkPalette?> = playerController.artworkPalette

    val artCacheMap: StateFlow<Map<Long, com.example.core.library.data.db.TrackArtCacheEntity>> =
        database.artCacheDao().observeAll()
            .map { list -> list.associateBy { it.trackId } }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val artCacheProgress: StateFlow<Pair<Int, Int>?> =
        androidx.work.WorkManager.getInstance(appContext)
            .getWorkInfosForUniqueWorkFlow(com.example.core.library.scanner.ArtworkCacheWorker.UNIQUE_WORK_NAME)
            .map { infos ->
                val info = infos.firstOrNull { !it.state.isFinished } ?: return@map null
                val done = info.progress.getInt(com.example.core.library.scanner.ArtworkCacheWorker.KEY_PROCESSED, 0)
                val total = info.progress.getInt(com.example.core.library.scanner.ArtworkCacheWorker.KEY_TOTAL, 0)
                if (total > 0 && done < total) done to total else null
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun enqueueArtworkCache(priorityTrackIds: LongArray = longArrayOf(), replace: Boolean = false) {
        com.example.core.library.scanner.ArtworkCacheWorker.enqueue(appContext, priorityTrackIds, replace)
    }

    private val _backupStatusMessage = MutableStateFlow<String?>(null)
    val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

    private val _discoveredFolders = MutableStateFlow<List<DiscoveredFolder>>(emptyList())
    val discoveredFolders: StateFlow<List<DiscoveredFolder>> = _discoveredFolders.asStateFlow()

    private val _isDiscoveringFolders = MutableStateFlow(false)
    val isDiscoveringFolders: StateFlow<Boolean> = _isDiscoveringFolders.asStateFlow()

    val allTracks: StateFlow<List<TrackEntity>> = libraryRepo.allTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentlyAdded: StateFlow<List<TrackEntity>> = libraryRepo.recentlyAdded
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albums: StateFlow<List<AlbumSummary>> = libraryRepo.albums
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val artists: StateFlow<List<ArtistSummary>> = libraryRepo.artists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val albumArtists: StateFlow<List<ArtistSummary>> = libraryRepo.albumArtists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val genres: StateFlow<List<GroupSummary>> = libraryRepo.genres
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val composers: StateFlow<List<GroupSummary>> = libraryRepo.composers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val years: StateFlow<List<GroupSummary>> = libraryRepo.years
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val folders: StateFlow<List<FolderSummary>> = libraryRepo.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistSummary>> = libraryRepo.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tags: StateFlow<List<TagEntity>> = libraryRepo.tags
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val moods: StateFlow<List<MoodEntity>> = libraryRepo.moods
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestScanReport: StateFlow<ScanReportEntity?> = libraryRepo.latestScanReport
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val latestReportItems: StateFlow<List<ScanReportItemEntity>> = latestScanReport
        .flatMapLatest { report ->
            if (report == null) flowOf(emptyList())
            else libraryRepo.observeReportItems(report.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    private val _audioCapabilities = MutableStateFlow<HardwareAudioCapabilities?>(null)
    val audioCapabilities: StateFlow<HardwareAudioCapabilities?> = _audioCapabilities.asStateFlow()

    val hub: SonoraCompanionHub = SonoraCompanionHub(database, settingsRepo, appContext, viewModelScope)

    val likedTracks: StateFlow<List<TrackEntity>> = combine(
        allTracks,
        hub.personalStates
    ) { tracks, states ->
        val favFps = states.filter { it.isFavorite }.mapTo(HashSet()) { it.fingerprint }
        tracks.filter { it.fingerprint in favFps }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Pre-indexed off the main thread for O(1) artist pages & latest-song artist pictures!
    val artistIndex: StateFlow<ArtistIndex> = combine(
        allTracks,
        settings.map { it.multiValueConfig }.distinctUntilChanged()
    ) { tracks, mvConfig ->
        ArtistIndex.build(tracks, mvConfig)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ArtistIndex.Empty)

    // Live resolved tracks for EVERY smart playlist (evaluated off main thread from tags/moods/notes/personal state).
    private val smartEvalContext: StateFlow<SmartEvalContext> = combine(
        hub.personalStates,
        tags,
        hub.trackTags,
        moods,
        hub.trackMoods
    ) { personal, tagList, tTags, moodList, tMoods ->
        arrayOf<Any>(personal, tagList, tTags, moodList, tMoods)
    }.combine(hub.allNotes) { arr, noteList ->
        @Suppress("UNCHECKED_CAST")
        SmartEvalContext.build(
            personal = arr[0] as List<com.example.core.library.data.db.TrackPersonalStateEntity>,
            tags = arr[1] as List<TagEntity>,
            trackTags = arr[2] as List<com.example.core.library.data.db.TrackTagCrossRef>,
            moods = arr[3] as List<MoodEntity>,
            trackMoods = arr[4] as List<com.example.core.library.data.db.TrackMoodCrossRef>,
            notes = noteList
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            SmartEvalContext(emptyMap(), emptyMap(), emptyMap(), emptyMap())
        )

    val resolvedSmartPlaylistTracks: StateFlow<Map<Long, List<TrackEntity>>> = combine(
        playlists,
        allTracks,
        smartEvalContext
    ) { playlistList, tracks, ctx ->
        if (tracks.isEmpty()) return@combine emptyMap()
        val smartOnly = playlistList.filter { it.isSmart }
        if (smartOnly.isEmpty()) return@combine emptyMap()
        smartOnly.associate { pl ->
            val spec = SmartPlaylistSpec.fromJson(pl.smartRuleJson)
            pl.id to SmartPlaylistEngine.evaluate(tracks, spec, ctx)
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Ordered track list preview (up to 4 distinct-album tracks) per playlist ID for dynamic 2x2 collage covers.
    val playlistCoverTracks: StateFlow<Map<Long, List<TrackEntity>>> = combine(
        playlists,
        allTracks,
        hub.allPlaylistTrackRefs,
        resolvedSmartPlaylistTracks
    ) { playlistList, tracks, refs, smartMap ->
        val byFp = tracks.associateBy { it.fingerprint }
        val refsByPl = refs.groupBy { it.playlistId }
        playlistList.associate { pl ->
            val plTracks = if (pl.isSmart) {
                smartMap[pl.id].orEmpty()
            } else {
                refsByPl[pl.id].orEmpty().sortedBy { it.position }.mapNotNull { byFp[it.fingerprint] }
            }
            val distinctAlbumTracks = plTracks
                .distinctBy { t ->
                    when {
                        t.albumId != null && t.albumId > 0L -> "aid:${t.albumId}"
                        t.album.isNotBlank() -> "alb:${t.album.trim().lowercase()}"
                        else -> "uri:${t.contentUri}"
                    }
                }
                .take(4)
            val chosen = if (distinctAlbumTracks.size >= 4) distinctAlbumTracks else plTracks.take(4)
            pl.id to chosen
        }
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    private var searchJob: Job? = null

    init {
        refreshAudioCapabilities()
        playerController.connect()
        hub.ensureDefaultMoods()
        viewModelScope.launch(Dispatchers.IO) {
            libraryRepo.ensureMultiValueRelationsIndexed()
        }
    }

    fun setAlbumArtAccent(@Suppress("UNUSED_PARAMETER") color: Color?) {
        // Root artwork accent is now driven directly from Player.Listener.onMediaItemTransition.
    }

    fun refreshDiscoveredFolders() {
        if (_isDiscoveringFolders.value) return
        viewModelScope.launch(Dispatchers.IO) {
            _isDiscoveringFolders.value = true
            try {
                _discoveredFolders.value = libraryRepo.discoverAudioFolders()
            } finally {
                _isDiscoveringFolders.value = false
            }
        }
    }

    // Playback & queue delegation
    fun playFromList(tracks: List<TrackEntity>, startIndex: Int) {
        playerController.playFromList(tracks, startIndex)
    }

    fun playNext(track: TrackEntity) {
        playerController.playNext(track)
    }

    fun playNextBatch(tracks: List<TrackEntity>) {
        tracks.asReversed().forEach { playerController.playNext(it) }
    }

    fun addToQueue(track: TrackEntity) {
        playerController.addToQueue(track)
    }

    fun addToQueueBatch(tracks: List<TrackEntity>) {
        tracks.forEach { playerController.addToQueue(it) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        playerController.moveQueueItem(fromIndex, toIndex)
    }

    fun removeQueueItem(index: Int) {
        playerController.removeQueueItem(index)
    }

    fun undoLastQueueChange() {
        playerController.undoLastQueueChange()
    }

    fun skipToQueueIndex(index: Int) {
        playerController.skipToQueueIndex(index)
    }

    fun togglePlayPause() {
        playerController.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        playerController.seekTo(positionMs)
    }

    fun skipNext() {
        playerController.skipNext()
    }

    fun skipPrevious() {
        playerController.skipPrevious()
    }

    fun cycleShuffle() {
        playerController.cycleShuffle()
    }

    fun cycleRepeat() {
        playerController.cycleRepeat()
    }

    fun setRepeatMode(mode: SonoraRepeatMode) {
        playerController.setRepeatMode(mode)
    }

    fun setRepeatNCount(count: Int) {
        playerController.setRepeatNCount(count)
    }

    fun setLoopPointA() {
        playerController.setLoopPointA()
    }

    fun setLoopPointB() {
        playerController.setLoopPointB()
    }

    fun clearAbLoop() {
        playerController.clearAbLoop()
    }

    fun toggleCurrentFavorite() {
        playerController.toggleCurrentFavorite()
    }

    fun clearPlaybackError() {
        playerController.clearPlaybackError()
    }

    fun startSleepTimer(minutes: Int, finishCurrentTrack: Boolean) {
        playerController.startSleepTimer(minutes, finishCurrentTrack)
    }

    fun extendSleepTimer() {
        playerController.extendSleepTimer()
    }

    fun cancelSleepTimer() {
        playerController.cancelSleepTimer()
    }

    fun refreshAudioCapabilities() {
        _audioCapabilities.value = audioCapabilitiesDetector.inspect()
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepo.setOnboardingCompleted(true) }
    }

    @Volatile
    private var pendingFolderSaveJob: Job? = null

    fun triggerScan(useWorkManager: Boolean = true) {
        val pending = pendingFolderSaveJob
        if (pending != null && pending.isActive) {
            viewModelScope.launch {
                pending.join()
                if (useWorkManager) {
                    LibraryScanWorker.enqueue(appContext)
                } else {
                    runCatching { libraryRepo.runIncrementalScan() }
                }
            }
            return
        }
        if (useWorkManager) {
            LibraryScanWorker.enqueue(appContext)
        } else {
            viewModelScope.launch {
                runCatching { libraryRepo.runIncrementalScan() }
            }
        }
    }

    fun saveAndStartScan(selectedPaths: Set<String>? = null, useWorkManager: Boolean = true) {
        val job = viewModelScope.launch {
            if (selectedPaths != null) {
                val normalized = selectedPaths.map {
                    com.example.core.library.data.prefs.ScanSettings.displayRelativePath(it).ifBlank { it }
                }.toSet()
                settingsRepo.updateScanSettings { current ->
                    val updated = current.copy(selectedFolders = normalized)
                    playerController.filterQueueByAllowedPaths { filePath -> updated.isFolderPathAllowed(filePath) }
                    updated
                }
            } else {
                pendingFolderSaveJob?.join()
            }
            if (useWorkManager) {
                LibraryScanWorker.enqueue(appContext)
            } else {
                runCatching { libraryRepo.runIncrementalScan() }
            }
        }
        pendingFolderSaveJob = job
    }

    fun onSearchQueryChanged(query: String) {
        _searchState.value = _searchState.value.copy(query = query, isSearching = query.isNotBlank())
        searchJob?.cancel()
        if (query.isBlank()) {
            _searchState.value = SearchUiState()
            return
        }
        searchJob = viewModelScope.launch {
            delay(120)
            val (parsed, results) = libraryRepo.searchTracks(query)
            _searchState.value = SearchUiState(
                query = query,
                parsedQuery = parsed,
                results = results,
                isSearching = false
            )
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch { libraryRepo.createPlaylist(name) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { libraryRepo.deletePlaylist(id) }
    }

    // Appearance mutations (Phase 3 & 10)
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.setThemeMode(mode) }
    }

    fun setParticlesEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setParticlesEnabled(enabled) }
    }

    // Navigation tabs (Phase 5)
    fun saveNavTabs(order: List<NavTab>, visibleIds: Set<String>) {
        viewModelScope.launch { settingsRepo.saveNavTabs(order, visibleIds) }
    }

    fun setHomeTabId(tabId: String) {
        viewModelScope.launch { settingsRepo.setHomeTabId(tabId) }
    }

    fun setPreferLrcOverEmbedded(preferLrc: Boolean) {
        viewModelScope.launch { settingsRepo.setPreferLrcOverEmbedded(preferLrc) }
    }

    fun setPreferSyncedLyrics(preferSynced: Boolean) {
        viewModelScope.launch { settingsRepo.setPreferSyncedLyrics(preferSynced) }
    }

    fun setPlaylistOrderIds(ids: List<Long>) {
        viewModelScope.launch { settingsRepo.setPlaylistOrderIds(ids) }
    }

    fun setPlaylistCoverUri(playlistId: Long, uri: String?) {
        viewModelScope.launch { settingsRepo.setPlaylistCoverUri(playlistId, uri) }
    }

    fun setPlaylistReorderUnlocked(unlocked: Boolean) {
        viewModelScope.launch { settingsRepo.setPlaylistReorderUnlocked(unlocked) }
    }

    fun setHasSeenTour(seen: Boolean) {
        viewModelScope.launch { settingsRepo.setHasSeenTour(seen) }
    }

    fun renamePlaylist(playlistId: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            database.playlistDao().renamePlaylist(playlistId, clean)
        }
    }

    fun setPlaylistPinned(playlistId: Long, pinned: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            database.playlistDao().setPlaylistPinned(playlistId, pinned)
        }
    }

    private val savedScrollPositions = HashMap<String, Pair<Int, Int>>()

    fun saveScrollPosition(key: String, index: Int, offset: Int) {
        savedScrollPositions[key] = index to offset
    }

    fun getScrollPosition(key: String): Pair<Int, Int> =
        savedScrollPositions[key] ?: (0 to 0)

    // Per-list sorting (Phase 7) — sorting Queue never restarts the current track
    fun setSortForList(listKey: String, option: ListSortOption) {
        viewModelScope.launch { settingsRepo.setSortForList(listKey, option) }
        if (listKey == SortListKeys.QUEUE) {
            playerController.sortQueuePreservingCurrent(option)
        }
    }

    // Music source & folder mode (#5)
    fun setMusicSourceMode(mode: com.example.core.library.data.prefs.MusicSourceMode) {
        val prev = pendingFolderSaveJob
        val job = viewModelScope.launch {
            prev?.join()
            settingsRepo.updateScanSettings { current ->
                val nextFolderMode = if (mode == com.example.core.library.data.prefs.MusicSourceMode.SELECTED_FOLDERS) {
                    FolderFilterMode.INCLUSIVE
                } else {
                    FolderFilterMode.EXCLUSIVE
                }
                val updated = current.copy(musicSourceMode = mode, folderMode = nextFolderMode)
                playerController.filterQueueByAllowedPaths { path -> updated.isFolderPathAllowed(path) }
                updated
            }
            if (settings.value.onboardingCompleted) {
                LibraryScanWorker.enqueue(appContext)
            }
        }
        pendingFolderSaveJob = job
    }

    fun setFolderMode(mode: FolderFilterMode) {
        val prev = pendingFolderSaveJob
        pendingFolderSaveJob = viewModelScope.launch {
            prev?.join()
            settingsRepo.updateScanSettings { current ->
                val updated = current.copy(folderMode = mode)
                playerController.filterQueueByAllowedPaths { path -> updated.isFolderPathAllowed(path) }
                updated
            }
        }
    }

    fun toggleSelectedFolder(path: String, autoRescan: Boolean = true) {
        val display = com.example.core.library.data.prefs.ScanSettings.displayRelativePath(path).ifBlank { path }
        val key = com.example.core.library.data.prefs.ScanSettings.canonicalRelativePath(path)
        val prev = pendingFolderSaveJob
        pendingFolderSaveJob = viewModelScope.launch {
            prev?.join()
            settingsRepo.updateScanSettings { current ->
                val exists = current.selectedFolders.any {
                    com.example.core.library.data.prefs.ScanSettings.canonicalRelativePath(it) == key
                }
                val updatedSet = if (exists) {
                    current.selectedFolders.filterNot {
                        com.example.core.library.data.prefs.ScanSettings.canonicalRelativePath(it) == key
                    }.toSet()
                } else {
                    current.selectedFolders + display
                }
                val updated = current.copy(selectedFolders = updatedSet)
                playerController.filterQueueByAllowedPaths { filePath -> updated.isFolderPathAllowed(filePath) }
                updated
            }
            if (autoRescan && settings.value.onboardingCompleted) {
                LibraryScanWorker.enqueue(appContext)
            }
        }
    }

    fun setSelectedFolders(paths: Set<String>, autoRescan: Boolean = true) {
        val normalized = paths.map {
            com.example.core.library.data.prefs.ScanSettings.displayRelativePath(it).ifBlank { it }
        }.toSet()
        val prev = pendingFolderSaveJob
        pendingFolderSaveJob = viewModelScope.launch {
            prev?.join()
            settingsRepo.updateScanSettings { current ->
                val updated = current.copy(selectedFolders = normalized)
                playerController.filterQueueByAllowedPaths { filePath -> updated.isFolderPathAllowed(filePath) }
                updated
            }
            if (autoRescan && settings.value.onboardingCompleted) {
                LibraryScanWorker.enqueue(appContext)
            }
        }
    }

    fun cycleAbLoop(): String = playerController.cycleAbLoopAtCurrentPosition()

    fun setHideRecordings(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(hideRecordings = enabled) } }
    }

    fun setHideShortClips(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(hideShortClips = enabled) } }
    }

    fun setRespectNoMedia(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(respectNoMedia = enabled) } }
    }

    fun setMinDurationSeconds(sec: Int) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(minDurationSeconds = sec) } }
    }

    fun setMinFileSizeKb(kb: Int) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(minFileSizeKb = kb) } }
    }

    fun resetScanSettings() {
        viewModelScope.launch { settingsRepo.resetScanSettings() }
    }

    // Playback preferences (Phase 10)
    fun setGaplessEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(gaplessEnabled = enabled) } }
    }

    fun setResumeOnRestart(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(resumeOnRestart = enabled) } }
    }

    fun setHeadphoneBehavior(behavior: HeadphoneBehavior) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(headphoneBehavior = behavior) } }
    }

    fun setCrossfadeMs(ms: Int) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(crossfadeMs = ms) } }
    }

    fun setReplayGainMode(mode: String) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(replayGainMode = mode) } }
    }

    fun setUsbBitPerfect(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(usbBitPerfectEnabled = enabled) } }
        playerController.setBitPerfectMode(enabled)
    }

    fun setPlaybackParams(speed: Float, pitchSemitones: Float, linkSpeedAndPitch: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateAudioPreferences {
                it.copy(speed = speed, pitchSemitones = pitchSemitones, linkSpeedAndPitch = linkSpeedAndPitch)
            }
        }
        playerController.setPlaybackParams(speed, pitchSemitones, linkSpeedAndPitch)
    }

    fun updateAudioPreferences(transform: (AudioPreferences) -> AudioPreferences) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences(transform) }
    }

    fun updateThemeConfig(transform: (ThemeConfig) -> ThemeConfig) {
        viewModelScope.launch { settingsRepo.updateThemeConfig(transform) }
    }

    fun updateMultiValueConfig(config: MultiValueConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            settingsRepo.updateMultiValueConfig { config }
            libraryRepo.reindexMultiValueRelations(config)
        }
    }

    fun setLyricsFolderTreeUri(uriString: String) {
        viewModelScope.launch { settingsRepo.setLyricsFolderTreeUri(uriString) }
    }

    fun setBackupFolderTreeUri(uriString: String) {
        viewModelScope.launch {
            settingsRepo.setBackupFolderTreeUri(uriString)
            _backupStatusMessage.value = "Backup folder connected"
            if (settings.value.autoBackupEnabled) {
                AutoBackupWorker.schedule(appContext, true)
            }
        }
    }

    fun setAutoBackupEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepo.setAutoBackupEnabled(enabled)
            AutoBackupWorker.schedule(appContext, enabled && settings.value.backupFolderTreeUri.isNotBlank())
            _backupStatusMessage.value = if (enabled) "Daily auto-backup scheduled" else "Auto-backup paused"
        }
    }

    fun runManualBackupNow() {
        val treeUri = settings.value.backupFolderTreeUri
        if (treeUri.isBlank()) {
            _backupStatusMessage.value = "Pick a backup folder first"
            return
        }
        _backupStatusMessage.value = "Writing backup..."
        viewModelScope.launch(Dispatchers.IO) {
            val fileName = AutoBackupWorker.writeBackupToSafFolder(
                context = appContext,
                database = database,
                settingsRepo = settingsRepo,
                treeUriString = treeUri
            )
            _backupStatusMessage.value = if (fileName != null) {
                "Saved $fileName"
            } else {
                "Backup failed — re-select folder"
            }
        }
    }

    fun restoreBackupFromUri(uri: Uri) {
        _backupStatusMessage.value = "Restoring backup..."
        viewModelScope.launch(Dispatchers.IO) {
            val json = runCatching {
                appContext.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.getOrNull()
            if (json.isNullOrBlank()) {
                _backupStatusMessage.value = "Could not read backup file"
                return@launch
            }
            hub.restoreBackup(json) { ok ->
                _backupStatusMessage.value = if (ok) "Backup restored successfully" else "Invalid backup file"
            }
        }
    }

    fun observeTrackStats(fingerprint: String): Flow<TrackPlayStatsSummary> =
        if (fingerprint.isBlank()) flowOf(TrackPlayStatsSummary())
        else database.phaseDao().observeTrackPlayStats(fingerprint)

    fun observeTrackPlayEvents(fingerprint: String): Flow<List<PlayEventEntity>> =
        if (fingerprint.isBlank()) flowOf(emptyList())
        else database.phaseDao().observePlayEventsForTrack(fingerprint)

    fun observeBookmarks(fingerprint: String): Flow<List<BookmarkEntity>> =
        if (fingerprint.isBlank()) flowOf(emptyList())
        else hub.observeBookmarks(fingerprint)

    fun observeNotesForTrack(fingerprint: String): Flow<List<NoteEntity>> =
        if (fingerprint.isBlank()) flowOf(emptyList())
        else hub.observeNotesFor("track", fingerprint)

    fun addBookmark(fingerprint: String, positionMs: Long, note: String) {
        if (fingerprint.isBlank()) return
        hub.addBookmark(fingerprint, positionMs, note)
    }

    fun deleteBookmark(id: Long) {
        hub.deleteBookmark(id)
    }

    fun setTrackRating(fingerprint: String, ratingStars: Float) {
        if (fingerprint.isBlank()) return
        hub.setRatingHalfStars(fingerprint, (ratingStars * 2f).toInt().coerceIn(0, 10))
    }

    fun toggleTrackTag(fingerprint: String, tagId: Long, currentlyAttached: Boolean) {
        if (fingerprint.isBlank()) return
        hub.toggleTrackTag(fingerprint, tagId, currentlyAttached)
    }

    fun createTagAndAttach(fingerprint: String, name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val id = database.tagAndMoodDao().insertTag(TagEntity(name = clean))
            if (fingerprint.isNotBlank() && id > 0L) {
                database.phaseDao().insertTrackTag(com.example.core.library.data.db.TrackTagCrossRef(fingerprint, id))
            }
        }
    }

    fun toggleTrackMood(fingerprint: String, moodId: Long, currentlyAttached: Boolean) {
        if (fingerprint.isBlank()) return
        if (currentlyAttached) hub.removeTrackMood(fingerprint, moodId)
        else hub.setTrackMood(fingerprint, moodId, 75)
    }

    fun addTrackNote(fingerprint: String, body: String, timestampMs: Long?) {
        if (fingerprint.isBlank() || body.isBlank()) return
        hub.addNote("track", fingerprint, body, timestampMs)
    }

    fun deleteNote(id: Long) {
        hub.deleteNote(id)
    }

    fun updateCompanion(transform: (CompanionPreferences) -> CompanionPreferences) {
        viewModelScope.launch { settingsRepo.updateCompanion(transform) }
    }

    fun resetAudioPreferences() {
        viewModelScope.launch {
            settingsRepo.updateAudioPreferences { AudioPreferences() }
        }
        hub.updateDspConfig { DspConfig() }
        playerController.setPlaybackParams(1f, 0f, false)
        playerController.setBitPerfectMode(false)
    }
}
