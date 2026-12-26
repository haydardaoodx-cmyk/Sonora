package com.example.ui

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.core.audio.HardwareAudioCapabilities
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.designsystem.SeedPalette
import com.example.core.designsystem.ThemeMode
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
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.scanner.LibraryScanWorker
import com.example.core.library.search.ParsedSearchQuery
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val parsedQuery: ParsedSearchQuery = ParsedSearchQuery(),
    val results: List<TrackEntity> = emptyList(),
    val isSearching: Boolean = false
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class SonoraViewModel(
    private val container: AppContainer,
    private val appContext: Context
) : ViewModel() {

    private val libraryRepo = container.libraryRepository
    private val settingsRepo = container.settingsRepository

    val settings: StateFlow<SonoraSettings> = settingsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, SonoraSettings())

    val libraryCounts: StateFlow<LibraryCounts> = libraryRepo.libraryCounts
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            LibraryCounts(0, 0, 0, 0)
        )

    val scanStatus: StateFlow<ScanStatus> = libraryRepo.scanStatus

    val playbackState: StateFlow<PlaybackUiState> = container.playerController.state

    private val _albumArtAccent = MutableStateFlow<Color?>(null)
    val albumArtAccent: StateFlow<Color?> = _albumArtAccent.asStateFlow()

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

    val hub: SonoraCompanionHub = SonoraCompanionHub(container, appContext, viewModelScope)

    private var searchJob: Job? = null

    init {
        refreshAudioCapabilities()
        container.playerController.connect()
        hub.ensureDefaultMoods()
    }

    fun setAlbumArtAccent(color: Color?) {
        _albumArtAccent.value = color
    }

    // Playback & queue delegation
    fun playFromList(tracks: List<TrackEntity>, startIndex: Int) {
        container.playerController.playFromList(tracks, startIndex)
    }

    fun playNext(track: TrackEntity) {
        container.playerController.playNext(track)
    }

    fun addToQueue(track: TrackEntity) {
        container.playerController.addToQueue(track)
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        container.playerController.moveQueueItem(fromIndex, toIndex)
    }

    fun removeQueueItem(index: Int) {
        container.playerController.removeQueueItem(index)
    }

    fun undoLastQueueChange() {
        container.playerController.undoLastQueueChange()
    }

    fun skipToQueueIndex(index: Int) {
        container.playerController.skipToQueueIndex(index)
    }

    fun togglePlayPause() {
        container.playerController.togglePlayPause()
    }

    fun seekTo(positionMs: Long) {
        container.playerController.seekTo(positionMs)
    }

    fun skipNext() {
        container.playerController.skipNext()
    }

    fun skipPrevious() {
        container.playerController.skipPrevious()
    }

    fun cycleShuffle() {
        container.playerController.cycleShuffle()
    }

    fun cycleRepeat() {
        container.playerController.cycleRepeat()
    }

    fun toggleCurrentFavorite() {
        container.playerController.toggleCurrentFavorite()
    }

    fun startSleepTimer(minutes: Int, finishCurrentTrack: Boolean) {
        container.playerController.startSleepTimer(minutes, finishCurrentTrack)
    }

    fun extendSleepTimer() {
        container.playerController.extendSleepTimer()
    }

    fun cancelSleepTimer() {
        container.playerController.cancelSleepTimer()
    }

    fun refreshAudioCapabilities() {
        _audioCapabilities.value = container.audioCapabilitiesDetector.inspect()
    }

    fun completeOnboarding() {
        viewModelScope.launch { settingsRepo.setOnboardingCompleted(true) }
    }

    fun triggerScan(useWorkManager: Boolean = true) {
        if (useWorkManager) {
            LibraryScanWorker.enqueue(appContext)
        } else {
            viewModelScope.launch {
                runCatching { libraryRepo.runIncrementalScan() }
            }
        }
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

    // Appearance / Theme Studio mutations
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepo.updateThemeConfig { it.copy(themeMode = mode) } }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateThemeConfig { it.copy(useDynamicColor = enabled) } }
    }

    fun setSeedPalette(palette: SeedPalette) {
        viewModelScope.launch { settingsRepo.updateThemeConfig { it.copy(seedPalette = palette) } }
    }

    fun setCornerScale(scale: Float) {
        viewModelScope.launch { settingsRepo.updateThemeConfig { it.copy(cornerScale = scale) } }
    }

    fun setBlurStrength(dp: Float) {
        viewModelScope.launch { settingsRepo.updateThemeConfig { it.copy(blurStrengthDp = dp) } }
    }

    fun setAnimationSpeed(speed: Float) {
        viewModelScope.launch { settingsRepo.updateThemeConfig { it.copy(animationSpeed = speed) } }
    }

    fun setReduceMotion(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateThemeConfig { it.copy(reduceMotion = enabled) } }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateThemeConfig { it.copy(hapticsEnabled = enabled) } }
    }

    fun resetAppearance() {
        viewModelScope.launch { settingsRepo.resetAppearance() }
    }

    // Scanner rules mutations
    fun setRespectNoMedia(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(respectNoMedia = enabled) } }
    }

    fun setMinDurationSeconds(sec: Int) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(minDurationSeconds = sec) } }
    }

    fun setMinFileSizeKb(kb: Int) {
        viewModelScope.launch { settingsRepo.updateScanSettings { it.copy(minFileSizeKb = kb) } }
    }

    fun addIncludedFolder(path: String) {
        viewModelScope.launch {
            settingsRepo.updateScanSettings { it.copy(includedFolders = it.includedFolders + path) }
        }
    }

    fun removeIncludedFolder(path: String) {
        viewModelScope.launch {
            settingsRepo.updateScanSettings { it.copy(includedFolders = it.includedFolders - path) }
        }
    }

    fun addExcludedFolder(path: String) {
        viewModelScope.launch {
            settingsRepo.updateScanSettings { it.copy(excludedFolders = it.excludedFolders + path) }
        }
    }

    fun removeExcludedFolder(path: String) {
        viewModelScope.launch {
            settingsRepo.updateScanSettings { it.copy(excludedFolders = it.excludedFolders - path) }
        }
    }

    fun resetScanSettings() {
        viewModelScope.launch { settingsRepo.resetScanSettings() }
    }

    // Audio & UI preferences
    fun setAdvancedMode(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.setAdvancedMode(enabled) }
    }

    fun setGaplessEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(gaplessEnabled = enabled) } }
    }

    fun setCrossfadeMs(ms: Int) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(crossfadeMs = ms) } }
    }

    fun setReplayGainMode(mode: String) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(replayGainMode = mode) } }
    }

    fun setUsbBitPerfect(enabled: Boolean) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences { it.copy(usbBitPerfectEnabled = enabled) } }
        container.playerController.setBitPerfectMode(enabled)
    }

    fun setPlaybackParams(speed: Float, pitchSemitones: Float, linkSpeedAndPitch: Boolean) {
        viewModelScope.launch {
            settingsRepo.updateAudioPreferences {
                it.copy(speed = speed, pitchSemitones = pitchSemitones, linkSpeedAndPitch = linkSpeedAndPitch)
            }
        }
        container.playerController.setPlaybackParams(speed, pitchSemitones, linkSpeedAndPitch)
    }

    fun updateAudioPreferences(transform: (com.example.core.library.data.prefs.AudioPreferences) -> com.example.core.library.data.prefs.AudioPreferences) {
        viewModelScope.launch { settingsRepo.updateAudioPreferences(transform) }
    }

    fun updateThemeConfig(transform: (com.example.core.designsystem.ThemeConfig) -> com.example.core.designsystem.ThemeConfig) {
        viewModelScope.launch { settingsRepo.updateThemeConfig(transform) }
    }

    fun updateCompanion(transform: (com.example.core.library.data.prefs.CompanionPreferences) -> com.example.core.library.data.prefs.CompanionPreferences) {
        viewModelScope.launch { settingsRepo.updateCompanion(transform) }
    }

    fun resumeTrackIfPresent(track: TrackEntity, lastPosMs: Long) {
        container.playerController.resumeLastPositionIfPresent(track, lastPosMs)
    }

    fun resetAudioPreferences() {
        viewModelScope.launch { settingsRepo.resetAudioPreferences() }
        hub.updateDspConfig { com.example.core.audio.dsp.DspConfig() }
        container.playerController.setPlaybackParams(1f, 0f, false)
        container.playerController.setBitPerfectMode(false)
    }

    fun setLibraryViewMode(mode: String) {
        viewModelScope.launch { settingsRepo.setLibraryViewMode(mode) }
    }

    fun setLibrarySortField(field: String) {
        viewModelScope.launch { settingsRepo.setLibrarySortField(field) }
    }

    fun setSortForTab(tabKey: String, sortField: String) {
        viewModelScope.launch {
            settingsRepo.updateCompanion { it.copy(sortByTab = it.sortByTab + (tabKey to sortField)) }
        }
    }

    class Factory(
        private val container: AppContainer,
        private val context: Context
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SonoraViewModel(container, context.applicationContext) as T
        }
    }
}
