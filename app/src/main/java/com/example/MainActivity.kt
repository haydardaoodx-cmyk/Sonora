package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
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
import com.example.feature.search.SearchScreen
import com.example.ui.SonoraViewModel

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
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as SonoraApplication).container

        setContent {
            val viewModel: SonoraViewModel = viewModel(
                factory = SonoraViewModel.Factory(container, applicationContext)
            )
            val settings by viewModel.settings.collectAsStateWithLifecycle()

            SonoraTheme(config = settings.themeConfig) {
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
                        SonoraAppShell(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
fun SonoraAppShell(viewModel: SonoraViewModel) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val counts by viewModel.libraryCounts.collectAsStateWithLifecycle()
    val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()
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

    // Return to Home tab on back press from non-Home top destinations
    BackHandler(enabled = subDestination == SubDestination.NONE && currentTab != TopDestination.HOME) {
        currentTab = TopDestination.HOME
    }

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
            return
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
            return
        }
        SubDestination.SCAN_REPORT -> {
            ScanReportScreen(
                report = latestReport,
                items = latestReportItems,
                onBack = { subDestination = SubDestination.NONE },
                onRunScan = { viewModel.triggerScan() }
            )
            return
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
            return
        }
        SubDestination.ABOUT -> {
            AboutScreen(onBack = { subDestination = SubDestination.NONE })
            return
        }
        SubDestination.NONE -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        val mainContent: @Composable (Modifier) -> Unit = { contentModifier ->
            when (currentTab) {
                TopDestination.HOME -> HomeScreen(
                    settings = settings,
                    counts = counts,
                    scanStatus = scanStatus,
                    recentlyAdded = recentlyAdded,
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
                    viewMode = settings.libraryViewMode,
                    sortField = settings.librarySortField,
                    onViewModeChange = viewModel::setLibraryViewMode,
                    onSortFieldChange = viewModel::setLibrarySortField,
                    onCreatePlaylist = viewModel::createPlaylist,
                    onDeletePlaylist = viewModel::deletePlaylist,
                    modifier = contentModifier
                )
                TopDestination.SEARCH -> SearchScreen(
                    searchState = searchState,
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
                mainContent(Modifier.weight(1f))
            }
        } else {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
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
            ) { innerPadding ->
                mainContent(Modifier.padding(innerPadding))
            }
        }
    }
}
