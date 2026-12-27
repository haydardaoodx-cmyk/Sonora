package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.audio.playback.SonoraSessionCommands
import com.example.core.companion.SimilarTrackPick
import com.example.core.designsystem.SonoraTheme
import com.example.core.library.data.db.TrackEntity
import com.example.feature.companion.AlarmsScreen
import com.example.feature.companion.CarModeScreen
import com.example.feature.companion.LectureModeSheet
import com.example.feature.companion.LyricsScreen
import com.example.feature.companion.RingtoneCutterSheet
import com.example.feature.companion.ScrobbleAndAutomationScreen
import com.example.feature.companion.SimilarAndAutoMixSheet
import com.example.feature.companion.StatsAndBackupScreen
import com.example.feature.home.HomeScreen
import com.example.feature.library.LibraryScreen
import com.example.feature.more.AboutScreen
import com.example.feature.more.AudioEngineScreen
import com.example.feature.more.MoreScreen
import com.example.feature.more.ScanReportScreen
import com.example.feature.more.ScannerScreen
import com.example.feature.more.SubDestination
import com.example.feature.more.ThemeStudioScreen
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.player.MiniPlayerBar
import com.example.feature.player.NowPlayingScreen
import com.example.feature.search.SearchScreen
import com.example.feature.tags.SmartPlaylistBuilderScreen
import com.example.feature.tags.TagEditorAndHealthScreen
import com.example.feature.tags.TrackPersonalSheet
import com.example.ui.SonoraViewModel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

enum class TopDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    LIBRARY(R.string.nav_library, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic, "nav_library"),
    SEARCH(R.string.nav_search, Icons.Rounded.Search, Icons.Outlined.Search, "nav_search"),
    MORE(R.string.nav_more, Icons.Rounded.MoreHoriz, Icons.Outlined.MoreHoriz, "nav_more")
}

class MainActivity : ComponentActivity() {
    private var expandRequestCounter by mutableIntStateOf(0)
    private var pendingShortcut by mutableStateOf<String?>(null)
    private var shortcutCounter by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntentExtras(intent)
        val container = (application as SonoraApplication).container

        setContent {
            val viewModel: SonoraViewModel = viewModel(
                factory = SonoraViewModel.Factory(container, applicationContext)
            )
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val albumArtAccent by viewModel.albumArtAccent.collectAsStateWithLifecycle()

            SonoraTheme(
                config = settings.themeConfig,
                albumArtAccent = albumArtAccent
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    if (!settings.onboardingCompleted) {
                        OnboardingScreen(
                            settings = settings,
                            onSelectThemeMode = viewModel::setThemeMode,
                            onSelectSeedPalette = viewModel::setSeedPalette,
                            onSetMinDurationSeconds = viewModel::setMinDurationSeconds,
                            onComplete = { startScan ->
                                viewModel.completeOnboarding()
                                if (startScan) viewModel.triggerScan()
                            }
                        )
                    } else {
                        SonoraAppShell(
                            viewModel = viewModel,
                            expandRequestCounter = expandRequestCounter,
                            pendingShortcut = pendingShortcut,
                            shortcutCounter = shortcutCounter
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntentExtras(intent)
    }

    private fun consumeIntentExtras(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(SonoraSessionCommands.EXTRA_EXPAND_PLAYER, false)) {
            expandRequestCounter++
            intent.removeExtra(SonoraSessionCommands.EXTRA_EXPAND_PLAYER)
        }
        val shortcut = intent.getStringExtra("sonora_shortcut")
        if (!shortcut.isNullOrBlank()) {
            pendingShortcut = shortcut
            shortcutCounter++
            intent.removeExtra("sonora_shortcut")
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SonoraAppShell(
    viewModel: SonoraViewModel,
    expandRequestCounter: Int = 0,
    pendingShortcut: String? = null,
    shortcutCounter: Int = 0
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val counts by viewModel.libraryCounts.collectAsStateWithLifecycle()
    val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val albumArtists by viewModel.albumArtists.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val composers by viewModel.composers.collectAsStateWithLifecycle()
    val years by viewModel.years.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val moods by viewModel.moods.collectAsStateWithLifecycle()
    val tags by viewModel.tags.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val audioCaps by viewModel.audioCapabilities.collectAsStateWithLifecycle()
    val latestReport by viewModel.latestScanReport.collectAsStateWithLifecycle()
    val latestReportItems by viewModel.latestReportItems.collectAsStateWithLifecycle()

    // Phases 3–8 companion hub state
    val personalStates by viewModel.hub.personalStates.collectAsStateWithLifecycle()
    val recentSearches by viewModel.hub.recentSearches.collectAsStateWithLifecycle()
    val tagEditHistory by viewModel.hub.tagEditHistory.collectAsStateWithLifecycle()
    val eqPresets by viewModel.hub.eqPresets.collectAsStateWithLifecycle()
    val dspConfig by viewModel.hub.dspConfig.collectAsStateWithLifecycle()
    val playEvents by viewModel.hub.playEvents.collectAsStateWithLifecycle()
    val statsReport by viewModel.hub.statsReport.collectAsStateWithLifecycle()
    val alarms by viewModel.hub.alarms.collectAsStateWithLifecycle()
    val scrobbleQueue by viewModel.hub.scrobbleQueue.collectAsStateWithLifecycle()
    val homeMixes by viewModel.hub.homeMixes.collectAsStateWithLifecycle()
    val trackTags by viewModel.hub.trackTags.collectAsStateWithLifecycle()
    val trackMoods by viewModel.hub.trackMoods.collectAsStateWithLifecycle()
    val allNotes by viewModel.hub.allNotes.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(TopDestination.HOME) }
    var subDestination by remember { mutableStateOf(SubDestination.NONE) }
    var isPlayerExpanded by remember { mutableStateOf(false) }
    var tagEditorSeedTracks by remember { mutableStateOf<List<TrackEntity>>(emptyList()) }

    // Modal companion sheets triggered from Now Playing
    var showPersonalSheet by remember { mutableStateOf(false) }
    var showSimilarSheet by remember { mutableStateOf(false) }
    var similarPicks by remember { mutableStateOf<List<SimilarTrackPick>>(emptyList()) }
    var showLectureSheet by remember { mutableStateOf(false) }
    var showRingtoneSheet by remember { mutableStateOf(false) }

    val currentItem = playback.currentItem
    val currentTrackId = currentItem?.trackId
    val currentFingerprint = currentItem?.fingerprint.orEmpty()
    val currentTrackEntity = remember(allTracks, currentTrackId) {
        allTracks.firstOrNull { it.id == currentTrackId }
    }
    val currentLyrics by remember(currentFingerprint) {
        if (currentFingerprint.isBlank()) flowOf(null)
        else viewModel.hub.observeLyrics(currentFingerprint)
    }.collectAsStateWithLifecycle(initialValue = null)
    val currentBookmarks by remember(currentFingerprint) {
        if (currentFingerprint.isBlank()) flowOf(emptyList())
        else viewModel.hub.observeBookmarks(currentFingerprint)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    val removedMsg = stringResource(R.string.np_queue_removed)
    val undoLabel = stringResource(R.string.np_queue_undo)
    val queueAddedMsg = stringResource(R.string.menu_add_to_queue)
    val playNextMsg = stringResource(R.string.menu_play_next)

    val handleRemoveQueueItem: (Int) -> Unit = { index ->
        viewModel.removeQueueItem(index)
        uiScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = removedMsg,
                actionLabel = undoLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoLastQueueChange()
            }
        }
    }

    val handlePlayNext: (TrackEntity) -> Unit = { track ->
        viewModel.playNext(track)
        uiScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = "$playNextMsg: ${track.title}",
                duration = SnackbarDuration.Short
            )
        }
    }

    val handleAddToQueue: (TrackEntity) -> Unit = { track ->
        viewModel.addToQueue(track)
        uiScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = "$queueAddedMsg: ${track.title}",
                duration = SnackbarDuration.Short
            )
        }
    }

    // Respond to notification tap intent
    LaunchedEffect(expandRequestCounter) {
        if (expandRequestCounter > 0 && playback.currentItem != null) {
            isPlayerExpanded = true
        }
    }

    // Handle app shortcuts (resume, search, car_mode)
    LaunchedEffect(shortcutCounter, pendingShortcut) {
        if (shortcutCounter > 0 && pendingShortcut != null) {
            when (pendingShortcut) {
                "search" -> {
                    isPlayerExpanded = false
                    subDestination = SubDestination.NONE
                    currentTab = TopDestination.SEARCH
                }
                "car_mode" -> {
                    isPlayerExpanded = false
                    subDestination = SubDestination.CAR_MODE
                }
                "resume" -> {
                    if (playback.currentItem != null) {
                        if (!playback.isPlaying) viewModel.togglePlayPause()
                        isPlayerExpanded = true
                    } else if (recentlyAdded.isNotEmpty()) {
                        viewModel.playFromList(recentlyAdded, 0)
                        isPlayerExpanded = true
                    }
                }
            }
        }
    }

    // Collapse player if queue becomes empty
    LaunchedEffect(playback.currentItem) {
        if (playback.currentItem == null && isPlayerExpanded) {
            isPlayerExpanded = false
        }
    }

    // Return to Home tab on back press from non-Home top destinations
    BackHandler(
        enabled = !isPlayerExpanded && subDestination == SubDestination.NONE && currentTab != TopDestination.HOME
    ) {
        currentTab = TopDestination.HOME
    }

    val reduceMotion = settings.themeConfig.reduceMotion

    SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = isPlayerExpanded && playback.currentItem != null,
            transitionSpec = {
                if (reduceMotion) {
                    fadeIn() togetherWith fadeOut()
                } else if (targetState) {
                    (slideInVertically { it / 4 } + fadeIn()) togetherWith fadeOut()
                } else {
                    fadeIn() togetherWith (slideOutVertically { it / 4 } + fadeOut())
                }
            },
            label = "sonora_player_transition"
        ) { expanded ->
            if (expanded) {
                NowPlayingScreen(
                    playback = playback,
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this,
                    onCollapse = { isPlayerExpanded = false },
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onSeekTo = viewModel::seekTo,
                    onNext = viewModel::skipNext,
                    onPrevious = viewModel::skipPrevious,
                    onCycleShuffle = viewModel::cycleShuffle,
                    onCycleRepeat = viewModel::cycleRepeat,
                    onToggleFavorite = viewModel::toggleCurrentFavorite,
                    onSelectQueueIndex = viewModel::skipToQueueIndex,
                    onMoveQueueItem = viewModel::moveQueueItem,
                    onRemoveQueueItem = handleRemoveQueueItem,
                    onUndoQueue = viewModel::undoLastQueueChange,
                    onStartSleepTimer = viewModel::startSleepTimer,
                    onExtendSleepTimer = viewModel::extendSleepTimer,
                    onCancelSleepTimer = viewModel::cancelSleepTimer,
                    onAccentColor = viewModel::setAlbumArtAccent,
                    onOpenLyrics = {
                        isPlayerExpanded = false
                        subDestination = SubDestination.LYRICS
                    },
                    onOpenPersonal = {
                        if (currentTrackEntity != null) showPersonalSheet = true
                    },
                    onOpenSimilar = {
                        currentTrackEntity?.let { seed ->
                            uiScope.launch {
                                similarPicks = viewModel.hub.getSimilarTracks(seed, allTracks)
                                showSimilarSheet = true
                            }
                        }
                    },
                    onOpenLecture = { showLectureSheet = true },
                    onOpenRingtone = { showRingtoneSheet = true },
                    onMetadataSearch = { query ->
                        viewModel.onSearchQueryChanged(query)
                        subDestination = SubDestination.NONE
                        currentTab = TopDestination.SEARCH
                    }
                )
            } else {
                val animatedVisibilityScope = this

                when (subDestination) {
                    SubDestination.THEME_STUDIO -> {
                        ThemeStudioScreen(
                            themeConfig = settings.themeConfig,
                            onUpdateTheme = viewModel::updateThemeConfig,
                            onResetAppearance = viewModel::resetAppearance,
                            onBack = { subDestination = SubDestination.NONE }
                        )
                    }
                    SubDestination.SCANNER -> {
                        ScannerScreen(
                            scanSettings = settings.scanSettings,
                            scanStatus = scanStatus,
                            onBack = { subDestination = SubDestination.NONE },
                            onRunScan = { viewModel.triggerScan() },
                            onRespectNoMediaChange = viewModel::setRespectNoMedia,
                            onMinDurationChange = viewModel::setMinDurationSeconds,
                            onMinSizeKbChange = viewModel::setMinFileSizeKb,
                            onAddIncluded = viewModel::addIncludedFolder,
                            onRemoveIncluded = viewModel::removeIncludedFolder,
                            onAddExcluded = viewModel::addExcludedFolder,
                            onRemoveExcluded = viewModel::removeExcludedFolder,
                            onReset = viewModel::resetScanSettings
                        )
                    }
                    SubDestination.SCAN_REPORT -> {
                        ScanReportScreen(
                            report = latestReport,
                            items = latestReportItems,
                            onBack = { subDestination = SubDestination.NONE },
                            onRunScan = { viewModel.triggerScan() }
                        )
                    }
                    SubDestination.AUDIO_ENGINE -> {
                        AudioEngineScreen(
                            audioPreferences = settings.audioPreferences,
                            dspConfig = dspConfig,
                            presets = eqPresets,
                            capabilities = audioCaps,
                            onUpdateDsp = viewModel.hub::updateDspConfig,
                            onSavePreset = viewModel.hub::saveEqPreset,
                            onApplyPreset = viewModel.hub::applyEqPreset,
                            onDeletePreset = viewModel.hub::deleteEqPreset,
                            onImportAutoEq = viewModel.hub::importAutoEqText,
                            onSetGapless = viewModel::setGaplessEnabled,
                            onSetCrossfadeMs = viewModel::setCrossfadeMs,
                            onSetCrossfadeCurve = { curve ->
                                viewModel.updateAudioPreferences { it.copy(crossfadeCurve = curve) }
                            },
                            onSetReplayGainMode = viewModel::setReplayGainMode,
                            onSetResamplerQuality = { q ->
                                viewModel.updateAudioPreferences { it.copy(resamplerQuality = q) }
                            },
                            onSetUsbBitPerfect = viewModel::setUsbBitPerfect,
                            onSetPlaybackParams = viewModel::setPlaybackParams,
                            onResetAudio = viewModel::resetAudioPreferences,
                            onBack = { subDestination = SubDestination.NONE }
                        )
                    }
                    SubDestination.TAG_EDITOR -> {
                        TagEditorAndHealthScreen(
                            allTracks = allTracks,
                            initialSelection = tagEditorSeedTracks,
                            history = tagEditHistory,
                            onApplyEdits = viewModel.hub::applySafeTagEdits,
                            onUndoBatch = viewModel.hub::undoTagEditBatch,
                            onBack = {
                                tagEditorSeedTracks = emptyList()
                                subDestination = SubDestination.NONE
                            }
                        )
                    }
                    SubDestination.SMART_BUILDER -> {
                        SmartPlaylistBuilderScreen(
                            allTracks = allTracks,
                            evaluateSpec = viewModel.hub::evaluateSmartPlaylist,
                            onSaveSmartPlaylist = { name, spec ->
                                viewModel.hub.createPlaylistWithMeta(
                                    name = name,
                                    description = "Smart playlist",
                                    isSmart = true,
                                    smartRuleJson = spec.toJson()
                                )
                                subDestination = SubDestination.NONE
                                currentTab = TopDestination.LIBRARY
                            },
                            onPlayPreview = { preview ->
                                if (preview.isNotEmpty()) viewModel.playFromList(preview, 0)
                            },
                            onBack = { subDestination = SubDestination.NONE }
                        )
                    }
                    SubDestination.LYRICS -> {
                        LyricsScreen(
                            title = currentItem?.title ?: stringResource(R.string.app_name),
                            artist = currentItem?.artist ?: stringResource(R.string.home_subtitle),
                            positionMs = playback.positionMs,
                            savedLyrics = currentLyrics,
                            onSaveLyrics = { lrc, trans, trlit, offset, rtl ->
                                if (currentFingerprint.isNotBlank()) {
                                    viewModel.hub.saveLyrics(currentFingerprint, lrc, trans, trlit, offset, rtl)
                                }
                            },
                            onSeekTo = viewModel::seekTo,
                            onBack = { subDestination = SubDestination.NONE }
                        )
                    }
                    SubDestination.STATS_BACKUP -> {
                        StatsAndBackupScreen(
                            stats = statsReport,
                            playEvents = playEvents,
                            privateSession = settings.companion.privateSession,
                            themeConfig = settings.themeConfig,
                            onTogglePrivateSession = { on ->
                                viewModel.updateCompanion { it.copy(privateSession = on) }
                            },
                            onClearStats = viewModel.hub::clearPlayStats,
                            onBuildBackupJson = viewModel.hub::buildBackupJson,
                            onPreviewBackup = viewModel.hub::previewBackup,
                            onRestoreBackup = viewModel.hub::restoreBackup,
                            onBack = { subDestination = SubDestination.NONE }
                        )
                    }
                    SubDestination.CAR_MODE -> {
                        CarModeScreen(
                            playback = playback,
                            onTogglePlayPause = viewModel::togglePlayPause,
                            onNext = viewModel::skipNext,
                            onPrevious = viewModel::skipPrevious,
                            onBack = { subDestination = SubDestination.NONE }
                        )
                    }
                    SubDestination.ALARMS -> {
                        AlarmsScreen(
                            alarms = alarms,
                            playlists = playlists,
                            onSaveAlarm = viewModel.hub::saveAlarm,
                            onDeleteAlarm = viewModel.hub::deleteAlarm,
                            onBack = { subDestination = SubDestination.NONE }
                        )
                    }
                    SubDestination.SCROBBLE_AUTOMATION -> {
                        ScrobbleAndAutomationScreen(
                            companion = settings.companion,
                            scrobbleQueue = scrobbleQueue,
                            onUpdateCompanion = viewModel::updateCompanion,
                            onClearScrobbleQueue = viewModel.hub::clearScrobbleQueue,
                            onBack = { subDestination = SubDestination.NONE }
                        )
                    }
                    SubDestination.ABOUT -> {
                        AboutScreen(onBack = { subDestination = SubDestination.NONE })
                    }
                    SubDestination.NONE -> {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val useRail = maxWidth >= 600.dp

                            val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
                                when (currentTab) {
                                    TopDestination.HOME -> HomeScreen(
                                        settings = settings,
                                        counts = counts,
                                        scanStatus = scanStatus,
                                        recentlyAdded = recentlyAdded,
                                        homeMixes = homeMixes,
                                        currentTrackId = currentTrackId,
                                        onPlayFromList = viewModel::playFromList,
                                        onPlayNext = handlePlayNext,
                                        onAddToQueue = handleAddToQueue,
                                        onTriggerScan = { viewModel.triggerScan() },
                                        onAddIncludedFolder = viewModel::addIncludedFolder,
                                        onOpenThemeStudio = { subDestination = SubDestination.THEME_STUDIO },
                                        onOpenAudioEngine = { subDestination = SubDestination.AUDIO_ENGINE },
                                        onOpenScanReport = { subDestination = SubDestination.SCAN_REPORT },
                                        onOpenScannerSettings = { subDestination = SubDestination.SCANNER },
                                        onOpenCarMode = { subDestination = SubDestination.CAR_MODE },
                                        onOpenStats = { subDestination = SubDestination.STATS_BACKUP },
                                        onOpenTagEditor = {
                                            tagEditorSeedTracks = emptyList()
                                            subDestination = SubDestination.TAG_EDITOR
                                        },
                                        onOpenSmartBuilder = { subDestination = SubDestination.SMART_BUILDER },
                                        modifier = contentModifier
                                    )
                                    TopDestination.LIBRARY -> LibraryScreen(
                                        viewModel = viewModel,
                                        tracks = allTracks,
                                        albums = albums,
                                        artists = artists,
                                        albumArtists = albumArtists,
                                        genres = genres,
                                        composers = composers,
                                        years = years,
                                        folders = folders,
                                        playlists = playlists,
                                        moods = moods,
                                        tags = tags,
                                        currentTrackId = currentTrackId,
                                        viewMode = settings.libraryViewMode,
                                        sortField = settings.librarySortField,
                                        onPlayFromList = viewModel::playFromList,
                                        onPlayNext = handlePlayNext,
                                        onAddToQueue = handleAddToQueue,
                                        onViewModeChange = viewModel::setLibraryViewMode,
                                        onSortFieldChange = viewModel::setLibrarySortField,
                                        onCreatePlaylist = viewModel::createPlaylist,
                                        onDeletePlaylist = viewModel::deletePlaylist,
                                        onOpenSmartBuilder = { subDestination = SubDestination.SMART_BUILDER },
                                        onOpenTagEditor = { seed ->
                                            tagEditorSeedTracks = seed
                                            subDestination = SubDestination.TAG_EDITOR
                                        },
                                        onMetadataSearch = { query ->
                                            viewModel.onSearchQueryChanged(query)
                                            currentTab = TopDestination.SEARCH
                                        },
                                        modifier = contentModifier
                                    )
                                    TopDestination.SEARCH -> SearchScreen(
                                        searchState = searchState,
                                        recentSearches = recentSearches,
                                        currentTrackId = currentTrackId,
                                        onPlayFromList = viewModel::playFromList,
                                        onPlayNext = handlePlayNext,
                                        onAddToQueue = handleAddToQueue,
                                        onQueryChange = viewModel::onSearchQueryChanged,
                                        onSaveSearch = viewModel.hub::recordSearch,
                                        onDeleteSearch = viewModel.hub::deleteSearch,
                                        onClearUnsaved = viewModel.hub::clearUnsavedSearches,
                                        modifier = contentModifier
                                    )
                                    TopDestination.MORE -> MoreScreen(
                                        settings = settings,
                                        onToggleAdvancedMode = viewModel::setAdvancedMode,
                                        onNavigate = {
                                            if (it == SubDestination.TAG_EDITOR) tagEditorSeedTracks = emptyList()
                                            subDestination = it
                                        },
                                        modifier = contentModifier
                                    )
                                }
                            }

                            if (useRail) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .windowInsetsPadding(WindowInsets.safeDrawing)
                                ) {
                                    NavigationRail(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    ) {
                                        TopDestination.entries.forEach { dest ->
                                            val selected = currentTab == dest
                                            NavigationRailItem(
                                                selected = selected,
                                                onClick = { currentTab = dest },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                        contentDescription = stringResource(dest.labelRes)
                                                    )
                                                },
                                                label = { Text(stringResource(dest.labelRes)) },
                                                modifier = Modifier.testTag(dest.testTag)
                                            )
                                        }
                                    }
                                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            mainContent(Modifier.weight(1f))
                                            if (playback.currentItem != null) {
                                                MiniPlayerBar(
                                                    playback = playback,
                                                    sharedTransitionScope = this@SharedTransitionLayout,
                                                    animatedVisibilityScope = animatedVisibilityScope,
                                                    onExpand = { isPlayerExpanded = true },
                                                    onTogglePlayPause = viewModel::togglePlayPause,
                                                    onNext = viewModel::skipNext,
                                                    onPrevious = viewModel::skipPrevious,
                                                    onAccentColor = viewModel::setAlbumArtAccent
                                                )
                                            }
                                        }
                                        SnackbarHost(
                                            hostState = snackbarHostState,
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .fillMaxWidth()
                                                .padding(bottom = if (playback.currentItem != null) 88.dp else 12.dp)
                                        )
                                    }
                                }
                            } else {
                                Scaffold(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    contentWindowInsets = WindowInsets.safeDrawing,
                                    snackbarHost = { SnackbarHost(snackbarHostState) },
                                    bottomBar = {
                                        Column(modifier = Modifier.fillMaxWidth()) {
                                            if (playback.currentItem != null) {
                                                MiniPlayerBar(
                                                    playback = playback,
                                                    sharedTransitionScope = this@SharedTransitionLayout,
                                                    animatedVisibilityScope = animatedVisibilityScope,
                                                    onExpand = { isPlayerExpanded = true },
                                                    onTogglePlayPause = viewModel::togglePlayPause,
                                                    onNext = viewModel::skipNext,
                                                    onPrevious = viewModel::skipPrevious,
                                                    onAccentColor = viewModel::setAlbumArtAccent
                                                )
                                            }
                                            NavigationBar(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                tonalElevation = 2.dp,
                                                windowInsets = WindowInsets.navigationBars
                                            ) {
                                                TopDestination.entries.forEach { dest ->
                                                    val selected = currentTab == dest
                                                    NavigationBarItem(
                                                        selected = selected,
                                                        onClick = { currentTab = dest },
                                                        icon = {
                                                            Icon(
                                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                                contentDescription = stringResource(dest.labelRes)
                                                            )
                                                        },
                                                        label = { Text(stringResource(dest.labelRes)) },
                                                        modifier = Modifier.testTag(dest.testTag)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                ) { innerPadding ->
                                    mainContent(Modifier.padding(innerPadding))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Companion modal sheets reachable from Now Playing
    if (showPersonalSheet && currentTrackEntity != null) {
        val state = personalStates.firstOrNull { it.fingerprint == currentTrackEntity.fingerprint }
        val trackNotes = allNotes.filter { it.targetType == "track" && it.targetKey == currentTrackEntity.fingerprint }
        TrackPersonalSheet(
            track = currentTrackEntity,
            currentPositionMs = playback.positionMs,
            personalState = state,
            allTags = tags,
            trackTags = trackTags,
            allMoods = moods,
            trackMoods = trackMoods,
            notes = trackNotes,
            onToggleFavorite = { fav -> viewModel.hub.setFavorite(currentTrackEntity.fingerprint, fav) },
            onSetRating = { half -> viewModel.hub.setRatingHalfStars(currentTrackEntity.fingerprint, half) },
            onCreateTag = viewModel.hub::createTag,
            onToggleTag = { tagId, attached -> viewModel.hub.toggleTrackTag(currentTrackEntity.fingerprint, tagId, attached) },
            onSetMood = { moodId, intensity -> viewModel.hub.setTrackMood(currentTrackEntity.fingerprint, moodId, intensity) },
            onRemoveMood = { moodId -> viewModel.hub.removeTrackMood(currentTrackEntity.fingerprint, moodId) },
            onAddNote = { body, ts -> viewModel.hub.addNote("track", currentTrackEntity.fingerprint, body, ts) },
            onDeleteNote = viewModel.hub::deleteNote,
            onSeekTo = viewModel::seekTo,
            onDismiss = { showPersonalSheet = false }
        )
    }

    if (showSimilarSheet && currentItem != null) {
        SimilarAndAutoMixSheet(
            seedTitle = currentItem.title,
            picks = similarPicks,
            onPlayTracks = viewModel::playFromList,
            onDismiss = { showSimilarSheet = false }
        )
    }

    if (showLectureSheet && currentItem != null) {
        LectureModeSheet(
            positionMs = playback.positionMs,
            currentSpeed = settings.audioPreferences.speed,
            bookmarks = currentBookmarks,
            onSetSpeed = { s ->
                viewModel.setPlaybackParams(
                    speed = s,
                    pitchSemitones = settings.audioPreferences.pitchSemitones,
                    linkSpeedAndPitch = settings.audioPreferences.linkSpeedAndPitch
                )
            },
            onAddBookmark = { pos, note ->
                viewModel.hub.addBookmark(currentItem.fingerprint, pos, note)
            },
            onDeleteBookmark = viewModel.hub::deleteBookmark,
            onSeekTo = viewModel::seekTo,
            onDismiss = { showLectureSheet = false }
        )
    }

    if (showRingtoneSheet && currentItem != null) {
        RingtoneCutterSheet(
            title = currentItem.title,
            sourceUriString = currentItem.contentUri,
            durationMs = currentItem.durationMs.coerceAtLeast(playback.durationMs),
            onExportWav = viewModel.hub::exportClipWav,
            onDismiss = { showRingtoneSheet = false }
        )
    }
}
