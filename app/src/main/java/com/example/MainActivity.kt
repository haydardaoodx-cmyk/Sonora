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
import com.example.core.designsystem.SonoraTheme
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
import com.example.ui.SonoraViewModel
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(SonoraSessionCommands.EXTRA_EXPAND_PLAYER, false) == true) {
            expandRequestCounter++
            intent.removeExtra(SonoraSessionCommands.EXTRA_EXPAND_PLAYER)
        }
        val container = (application as SonoraApplication).container

        setContent {
            val viewModel: SonoraViewModel = viewModel(
                factory = SonoraViewModel.Factory(container, applicationContext)
            )
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val albumArtAccent by viewModel.albumArtAccent.collectAsStateWithLifecycle()

            SonoraTheme(
                config = settings.themeConfig,
                albumArtAccent = if (settings.themeConfig.useDynamicColor) null else albumArtAccent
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
                            expandRequestCounter = expandRequestCounter
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(SonoraSessionCommands.EXTRA_EXPAND_PLAYER, false)) {
            expandRequestCounter++
            intent.removeExtra(SonoraSessionCommands.EXTRA_EXPAND_PLAYER)
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SonoraAppShell(
    viewModel: SonoraViewModel,
    expandRequestCounter: Int = 0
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

    var currentTab by remember { mutableStateOf(TopDestination.HOME) }
    var subDestination by remember { mutableStateOf(SubDestination.NONE) }
    var isPlayerExpanded by remember { mutableStateOf(false) }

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

    val handlePlayNext: (com.example.core.library.data.db.TrackEntity) -> Unit = { track ->
        viewModel.playNext(track)
        uiScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = "$playNextMsg: ${track.title}",
                duration = SnackbarDuration.Short
            )
        }
    }

    val handleAddToQueue: (com.example.core.library.data.db.TrackEntity) -> Unit = { track ->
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
    val currentTrackId = playback.currentItem?.trackId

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
                    onAccentColor = viewModel::setAlbumArtAccent
                )
            } else {
                val animatedVisibilityScope = this

                when (subDestination) {
                    SubDestination.THEME_STUDIO -> {
                        ThemeStudioScreen(
                            config = settings.themeConfig,
                            onBack = { subDestination = SubDestination.NONE },
                            onThemeModeChange = viewModel::setThemeMode,
                            onDynamicColorChange = viewModel::setDynamicColor,
                            onSeedPaletteChange = viewModel::setSeedPalette,
                            onCornerScaleChange = viewModel::setCornerScale,
                            onBlurStrengthChange = viewModel::setBlurStrength,
                            onAnimationSpeedChange = viewModel::setAnimationSpeed,
                            onReduceMotionChange = viewModel::setReduceMotion,
                            onHapticsChange = viewModel::setHapticsEnabled,
                            onReset = viewModel::resetAppearance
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
                            capabilities = audioCaps,
                            audioPreferences = settings.audioPreferences,
                            onBack = { subDestination = SubDestination.NONE },
                            onRefreshCapabilities = viewModel::refreshAudioCapabilities,
                            onGaplessChange = viewModel::setGaplessEnabled,
                            onCrossfadeChange = viewModel::setCrossfadeMs,
                            onReplayGainModeChange = viewModel::setReplayGainMode,
                            onUsbBitPerfectChange = viewModel::setUsbBitPerfect,
                            onReset = viewModel::resetAudioPreferences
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
                                        modifier = contentModifier
                                    )
                                    TopDestination.LIBRARY -> LibraryScreen(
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
                                        modifier = contentModifier
                                    )
                                    TopDestination.SEARCH -> SearchScreen(
                                        searchState = searchState,
                                        currentTrackId = currentTrackId,
                                        onPlayFromList = viewModel::playFromList,
                                        onPlayNext = handlePlayNext,
                                        onAddToQueue = handleAddToQueue,
                                        onQueryChange = viewModel::onSearchQueryChanged,
                                        modifier = contentModifier
                                    )
                                    TopDestination.MORE -> MoreScreen(
                                        settings = settings,
                                        onToggleAdvancedMode = viewModel::setAdvancedMode,
                                        onNavigate = { subDestination = it },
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
}
