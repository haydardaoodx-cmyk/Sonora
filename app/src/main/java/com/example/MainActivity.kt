package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.audio.playback.SonoraSessionCommands
import com.example.core.crash.SonoraCrashHandler
import com.example.core.designsystem.LocalSonoraBackdrop
import com.example.core.designsystem.LocalSonoraHazeState
import com.example.core.designsystem.LocalSonoraSky
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.sonoraAmbientBackground
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import com.example.core.library.data.prefs.NavTab
import com.example.core.library.sorting.SortListKeys
import com.example.core.ui.EditTabsSheet
import com.example.core.ui.SonoraFloatingBottomBar
import com.example.core.ui.icon
import com.example.feature.companion.LyricsScreen
import com.example.feature.home.HomeScreen
import com.example.feature.library.EntityDetailScreen
import com.example.feature.library.EntityKind
import com.example.feature.library.EntityPageTarget
import com.example.feature.library.LibraryScreen
import com.example.feature.more.AboutScreen
import com.example.feature.more.AudioEngineScreen
import com.example.feature.more.ScannerScreen
import com.example.feature.more.SettingsScreen
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.player.SleepTimerSheet
import com.example.feature.player.SonoraPlayerOverlay
import com.example.feature.search.SearchScreen
import com.example.feature.splash.SplashOverlay
import com.example.feature.tags.SmartPlaylistBuilderScreen
import com.example.feature.tags.TagEditorAndHealthScreen
import com.example.ui.SonoraViewModel
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.skydoves.cloudy.rememberSky
import com.skydoves.cloudy.sky
import dagger.hilt.android.AndroidEntryPoint
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

enum class AppSubScreen {
    NONE,
    SETTINGS,
    SCANNER,
    AUDIO_ENGINE,
    TAG_EDITOR,
    SMART_BUILDER,
    LYRICS,
    ABOUT
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private var expandRequestCounter by mutableIntStateOf(0)
    private var pendingShortcut by mutableStateOf<String?>(null)
    private var shortcutCounter by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntentExtras(intent)

        setContent {
            val viewModel: SonoraViewModel = hiltViewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val albumArtAccent by viewModel.albumArtAccent.collectAsStateWithLifecycle()
            val discoveredFolders by viewModel.discoveredFolders.collectAsStateWithLifecycle()
            val isDiscoveringFolders by viewModel.isDiscoveringFolders.collectAsStateWithLifecycle()
            val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()

            var showSplash by rememberSaveable { mutableStateOf(true) }
            var pendingCrashLog by remember {
                mutableStateOf(SonoraCrashHandler.readPendingCrashLog(applicationContext))
            }

            SonoraTheme(
                themeConfig = settings.themeConfig,
                albumArtAccent = albumArtAccent
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize().sonoraAmbientBackground(),
                    color = Color.Transparent
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (!settings.onboardingCompleted) {
                            OnboardingScreen(
                                settings = settings,
                                discoveredFolders = discoveredFolders,
                                isDiscoveringFolders = isDiscoveringFolders,
                                scanStatus = scanStatus,
                                onRefreshFolders = viewModel::refreshDiscoveredFolders,
                                onSetFolderMode = viewModel::setFolderMode,
                                onToggleFolder = viewModel::toggleSelectedFolder,
                                onSetHideRecordings = viewModel::setHideRecordings,
                                onSetHideShortClips = viewModel::setHideShortClips,
                                onStartScan = { viewModel.triggerScan() },
                                onFinish = { viewModel.completeOnboarding() }
                            )
                        } else {
                            SonoraAppShell(
                                viewModel = viewModel,
                                expandRequestCounter = expandRequestCounter,
                                pendingShortcut = pendingShortcut,
                                shortcutCounter = shortcutCounter
                            )
                        }

                        AnimatedVisibility(
                            visible = showSplash,
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            SplashOverlay(onFinished = { showSplash = false })
                        }
                    }

                    pendingCrashLog?.let { log ->
                        val clipboard = LocalClipboardManager.current
                        AlertDialog(
                            onDismissRequest = {
                                SonoraCrashHandler.clearPendingCrashLog(applicationContext)
                                pendingCrashLog = null
                            },
                            title = { Text("Sonora stopped unexpectedly") },
                            text = {
                                Column(
                                    modifier = Modifier.verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text("A crash report was saved locally on this device so you can inspect or share it.")
                                    Text(
                                        text = log.take(1200),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(log))
                                        SonoraCrashHandler.clearPendingCrashLog(applicationContext)
                                        pendingCrashLog = null
                                    },
                                    modifier = Modifier.testTag("crash_dialog_copy")
                                ) {
                                    Text("Copy crash log")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    SonoraCrashHandler.clearPendingCrashLog(applicationContext)
                                    pendingCrashLog = null
                                }) {
                                    Text("Dismiss")
                                }
                            }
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

@Composable
fun SonoraAppShell(
    viewModel: SonoraViewModel,
    expandRequestCounter: Int = 0,
    pendingShortcut: String? = null,
    shortcutCounter: Int = 0
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val counts by viewModel.libraryCounts.collectAsStateWithLifecycle()
    val scanStatus by viewModel.scanStatus.collectAsStateWithLifecycle()
    val playback by viewModel.playbackState.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val allTracks by viewModel.allTracks.collectAsStateWithLifecycle()
    val likedTracks by viewModel.likedTracks.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val artists by viewModel.artists.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val searchState by viewModel.searchState.collectAsStateWithLifecycle()
    val discoveredFolders by viewModel.discoveredFolders.collectAsStateWithLifecycle()
    val isDiscoveringFolders by viewModel.isDiscoveringFolders.collectAsStateWithLifecycle()
    val audioCaps by viewModel.audioCapabilities.collectAsStateWithLifecycle()
    val recentSearches by viewModel.hub.recentSearches.collectAsStateWithLifecycle()
    val tagEditHistory by viewModel.hub.tagEditHistory.collectAsStateWithLifecycle()
    val eqPresets by viewModel.hub.eqPresets.collectAsStateWithLifecycle()
    val dspConfig by viewModel.hub.dspConfig.collectAsStateWithLifecycle()

    val allTags by viewModel.tags.collectAsStateWithLifecycle()
    val allMoods by viewModel.moods.collectAsStateWithLifecycle()
    val trackTags by viewModel.hub.trackTags.collectAsStateWithLifecycle()
    val trackMoods by viewModel.hub.trackMoods.collectAsStateWithLifecycle()
    val personalStates by viewModel.hub.personalStates.collectAsStateWithLifecycle()
    val artistIndex by viewModel.artistIndex.collectAsStateWithLifecycle()
    val backupStatusMessage by viewModel.backupStatusMessage.collectAsStateWithLifecycle()
    val favoriteFps = remember(personalStates) {
        personalStates.filter { it.isFavorite }.mapTo(HashSet()) { it.fingerprint }
    }

    val visibleTabs = remember(settings.tabOrder, settings.visibleTabs) {
        settings.visibleOrderedTabs()
    }
    var activeTab by rememberSaveable { mutableStateOf(NavTab.HOME) }
    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var subScreen by rememberSaveable { mutableStateOf(AppSubScreen.NONE) }
    var entityTarget by remember { mutableStateOf<EntityPageTarget?>(null) }
    var showEditTabsSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var tagEditorSeedTracks by remember { mutableStateOf<List<TrackEntity>>(emptyList()) }

    val currentItem = playback.currentItem
    val currentTrackId = currentItem?.trackId
    val currentFingerprint = currentItem?.fingerprint.orEmpty()
    val currentTrackEntity = remember(allTracks, currentTrackId, currentFingerprint) {
        allTracks.firstOrNull { it.id == currentTrackId }
            ?: allTracks.firstOrNull { currentFingerprint.isNotBlank() && it.fingerprint == currentFingerprint }
    }
    val currentLyrics by remember(currentFingerprint) {
        if (currentFingerprint.isBlank()) flowOf(null)
        else viewModel.hub.observeLyrics(currentFingerprint)
    }.collectAsStateWithLifecycle(initialValue = null)
    val trackStats by remember(currentFingerprint) {
        viewModel.observeTrackStats(currentFingerprint)
    }.collectAsStateWithLifecycle(initialValue = TrackPlayStatsSummary())
    val trackPlayEvents by remember(currentFingerprint) {
        viewModel.observeTrackPlayEvents(currentFingerprint)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val trackBookmarks by remember(currentFingerprint) {
        viewModel.observeBookmarks(currentFingerprint)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val trackNotes by remember(currentFingerprint) {
        viewModel.observeNotesForTrack(currentFingerprint)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val assignedTagIds = remember(trackTags, currentFingerprint) {
        trackTags.filter { it.fingerprint == currentFingerprint }.mapTo(HashSet()) { it.tagId }
    }
    val assignedMoodIds = remember(trackMoods, currentFingerprint) {
        trackMoods.filter { it.fingerprint == currentFingerprint }.mapTo(HashSet()) { it.moodId }
    }
    val currentRatingStars = remember(personalStates, currentFingerprint) {
        val half = personalStates.firstOrNull { it.fingerprint == currentFingerprint }?.ratingHalfStars ?: 0
        half / 2f
    }

    val hazeState = rememberHazeState()
    val layerBackdrop = rememberLayerBackdrop()
    val sky = rememberSky()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val handleRemoveQueueItem: (Int) -> Unit = { idx ->
        viewModel.removeQueueItem(idx)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val res = snackbarHostState.showSnackbar(
                message = "Removed from queue",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (res == SnackbarResult.ActionPerformed) viewModel.undoLastQueueChange()
        }
    }

    val handlePlayNext: (TrackEntity) -> Unit = { track ->
        viewModel.playNext(track)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Playing next: ${track.title}", duration = SnackbarDuration.Short)
        }
    }

    val handleAddToQueue: (TrackEntity) -> Unit = { track ->
        viewModel.addToQueue(track)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar("Added to queue: ${track.title}", duration = SnackbarDuration.Short)
        }
    }

    val handlePlayNextBatch: (List<TrackEntity>) -> Unit = { list ->
        if (list.isNotEmpty()) {
            viewModel.playNextBatch(list)
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Playing next: ${list.size} songs", duration = SnackbarDuration.Short)
            }
        }
    }

    val handleAddToQueueBatch: (List<TrackEntity>) -> Unit = { list ->
        if (list.isNotEmpty()) {
            viewModel.addToQueueBatch(list)
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("Added ${list.size} songs to queue", duration = SnackbarDuration.Short)
            }
        }
    }

    LaunchedEffect(playback.playbackError) {
        playback.playbackError?.let { err ->
            snackbarHostState.showSnackbar(err, duration = SnackbarDuration.Short)
            viewModel.clearPlaybackError()
        }
    }

    LaunchedEffect(shortcutCounter, pendingShortcut) {
        if (shortcutCounter > 0 && pendingShortcut != null) {
            when (pendingShortcut) {
                "search" -> {
                    subScreen = AppSubScreen.NONE
                    isSearchOpen = true
                }
                "resume" -> {
                    if (playback.currentItem != null && !playback.isPlaying) {
                        viewModel.togglePlayPause()
                    } else if (recentlyAdded.isNotEmpty()) {
                        viewModel.playFromList(recentlyAdded, 0)
                    }
                }
            }
        }
    }

    LaunchedEffect(visibleTabs) {
        if (!isSearchOpen && activeTab !in visibleTabs) {
            activeTab = visibleTabs.first()
        }
    }

    BackHandler(enabled = subScreen == AppSubScreen.NONE && (isSearchOpen || activeTab != NavTab.HOME)) {
        if (isSearchOpen) isSearchOpen = false else activeTab = NavTab.HOME
    }

    when (subScreen) {
        AppSubScreen.SETTINGS -> SettingsScreen(
            settings = settings,
            onSetThemeMode = viewModel::setThemeMode,
            onSetParticlesEnabled = viewModel::setParticlesEnabled,
            onSetHideRecordings = viewModel::setHideRecordings,
            onSetHideShortClips = viewModel::setHideShortClips,
            onSetGaplessEnabled = viewModel::setGaplessEnabled,
            onSetResumeOnRestart = viewModel::setResumeOnRestart,
            onSetHeadphoneBehavior = viewModel::setHeadphoneBehavior,
            onRescanLibrary = { viewModel.triggerScan() },
            onOpenFolders = { subScreen = AppSubScreen.SCANNER },
            onOpenAudioEngine = { subScreen = AppSubScreen.AUDIO_ENGINE },
            onOpenEditTabs = { showEditTabsSheet = true },
            onOpenAbout = { subScreen = AppSubScreen.ABOUT },
            onBack = { subScreen = AppSubScreen.NONE },
            onUpdateThemeConfig = viewModel::updateThemeConfig,
            onUpdateMultiValueConfig = viewModel::updateMultiValueConfig,
            backupStatusMessage = backupStatusMessage,
            onSelectBackupFolder = viewModel::setBackupFolderTreeUri,
            onSetAutoBackupEnabled = viewModel::setAutoBackupEnabled,
            onRunBackupNow = viewModel::runManualBackupNow,
            onRestoreBackupUri = viewModel::restoreBackupFromUri,
            onUpdateAudioPreferences = viewModel::updateAudioPreferences
        )

        AppSubScreen.SCANNER -> ScannerScreen(
            scanSettings = settings.scanSettings,
            discoveredFolders = discoveredFolders,
            isDiscoveringFolders = isDiscoveringFolders,
            scanStatus = scanStatus,
            onRefreshFolders = viewModel::refreshDiscoveredFolders,
            onBack = { subScreen = AppSubScreen.SETTINGS },
            onRunScan = { viewModel.triggerScan() },
            onSetFolderMode = viewModel::setFolderMode,
            onToggleFolder = viewModel::toggleSelectedFolder,
            onSetHideRecordings = viewModel::setHideRecordings,
            onSetHideShortClips = viewModel::setHideShortClips,
            onRespectNoMediaChange = viewModel::setRespectNoMedia,
            onMinDurationChange = viewModel::setMinDurationSeconds,
            onReset = viewModel::resetScanSettings
        )

        AppSubScreen.AUDIO_ENGINE -> AudioEngineScreen(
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
            onSetCrossfadeCurve = { curve -> viewModel.updateAudioPreferences { it.copy(crossfadeCurve = curve) } },
            onSetReplayGainMode = viewModel::setReplayGainMode,
            onSetResamplerQuality = { q -> viewModel.updateAudioPreferences { it.copy(resamplerQuality = q) } },
            onSetUsbBitPerfect = viewModel::setUsbBitPerfect,
            onSetPlaybackParams = viewModel::setPlaybackParams,
            onResetAudio = viewModel::resetAudioPreferences,
            onBack = { subScreen = AppSubScreen.SETTINGS },
            usbBitPerfectStatus = playback.usbBitPerfectStatus,
            onUpdateAudioPreferences = viewModel::updateAudioPreferences
        )

        AppSubScreen.TAG_EDITOR -> TagEditorAndHealthScreen(
            allTracks = allTracks,
            initialSelection = tagEditorSeedTracks,
            history = tagEditHistory,
            onApplyEdits = viewModel.hub::applySafeTagEdits,
            onUndoBatch = viewModel.hub::undoTagEditBatch,
            onBack = {
                tagEditorSeedTracks = emptyList()
                subScreen = AppSubScreen.NONE
            }
        )

        AppSubScreen.SMART_BUILDER -> SmartPlaylistBuilderScreen(
            allTracks = allTracks,
            evaluateSpec = viewModel.hub::evaluateSmartPlaylist,
            onSaveSmartPlaylist = { name, spec ->
                viewModel.hub.createPlaylistWithMeta(
                    name = name,
                    description = "Smart playlist",
                    isSmart = true,
                    smartRuleJson = spec.toJson()
                )
                subScreen = AppSubScreen.NONE
                activeTab = NavTab.PLAYLISTS
            },
            onPlayPreview = { preview -> if (preview.isNotEmpty()) viewModel.playFromList(preview, 0) },
            onBack = { subScreen = AppSubScreen.NONE }
        )

        AppSubScreen.LYRICS -> LyricsScreen(
            title = currentItem?.title ?: context.getString(R.string.app_name),
            artist = currentItem?.artist ?: "Unknown artist",
            positionMs = playback.positionMs,
            savedLyrics = currentLyrics,
            onSaveLyrics = { lrc, trans, trlit, offset, rtl ->
                if (currentFingerprint.isNotBlank()) {
                    viewModel.hub.saveLyrics(currentFingerprint, lrc, trans, trlit, offset, rtl)
                }
            },
            onSeekTo = viewModel::seekTo,
            onBack = { subScreen = AppSubScreen.NONE },
            contentUri = currentItem?.contentUri.orEmpty(),
            filePath = currentItem?.filePath.orEmpty(),
            lyricsFolderTreeUri = settings.lyricsFolderTreeUri,
            onLyricsFolderSelected = viewModel::setLyricsFolderTreeUri
        )

        AppSubScreen.ABOUT -> AboutScreen(onBack = { subScreen = AppSubScreen.SETTINGS })

        AppSubScreen.NONE -> {
            CompositionLocalProvider(
                LocalSonoraHazeState provides hazeState,
                LocalSonoraBackdrop provides layerBackdrop,
                LocalSonoraSky provides sky
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp
                    val bottomBarInset = if (useRail) 12.dp else 92.dp
                    val listBottomPad = if (playback.currentItem != null) {
                        if (useRail) 104.dp else 184.dp
                    } else {
                        if (useRail) 24.dp else 108.dp
                    }

                    val mainContent: @Composable (Modifier) -> Unit = { mod ->
                        val backdropMod = mod
                            .layerBackdrop(layerBackdrop)
                            .sky(sky)
                            .hazeSource(hazeState)
                        AnimatedContent(
                            targetState = entityTarget,
                            transitionSpec = {
                                if (targetState != null) {
                                    (slideInVertically(
                                        initialOffsetY = { it / 14 },
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) + scaleIn(
                                        initialScale = 0.96f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) + fadeIn()) togetherWith (scaleOut(targetScale = 0.98f) + fadeOut())
                                } else {
                                    (scaleIn(initialScale = 0.98f) + fadeIn()) togetherWith (
                                        slideOutVertically(targetOffsetY = { it / 16 }) + fadeOut()
                                    )
                                }
                            },
                            label = "entity_page_transition"
                        ) { activeEntity ->
                            if (activeEntity != null) {
                                // Keep EntityDetailScreen outside backdropMod so it never self-samples.
                                EntityDetailScreen(
                                    target = activeEntity,
                                    allTracks = allTracks,
                                    multiValueConfig = settings.multiValueConfig,
                                    onPlayTracks = viewModel::playFromList,
                                    onOpenAlbum = { album -> entityTarget = EntityPageTarget(EntityKind.ALBUM, album) },
                                    onOpenArtist = { artist -> entityTarget = EntityPageTarget(EntityKind.ARTIST, artist) },
                                    onBack = { entityTarget = null },
                                    modifier = mod,
                                    artistIndex = artistIndex,
                                    playlists = playlists,
                                    favoriteFps = favoriteFps,
                                    currentTrackId = currentTrackId,
                                    bottomPadding = listBottomPad,
                                    onOpenGenre = { genre -> entityTarget = EntityPageTarget(EntityKind.GENRE, genre) },
                                    onPlayNext = handlePlayNext,
                                    onAddToQueue = handleAddToQueue,
                                    onPlayNextBatch = handlePlayNextBatch,
                                    onAddToQueueBatch = handleAddToQueueBatch,
                                    onToggleFavorite = { t ->
                                        viewModel.hub.setFavorite(t.fingerprint, t.fingerprint !in favoriteFps)
                                    },
                                    onToggleFavoriteBatch = { list, fav ->
                                        viewModel.hub.setFavoriteBatch(list.map { it.fingerprint }, fav)
                                        scope.launch {
                                            snackbarHostState.currentSnackbarData?.dismiss()
                                            snackbarHostState.showSnackbar(
                                                if (fav) "Liked ${list.size} songs" else "Removed ${list.size} from Liked",
                                                duration = SnackbarDuration.Short
                                            )
                                        }
                                    },
                                    onAddTracksToPlaylist = { pid, list ->
                                        viewModel.hub.addTracksToPlaylist(pid, list) { added, skipped ->
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val msg = if (skipped > 0) "Added $added ($skipped already in playlist)"
                                                else "Added $added to playlist"
                                                snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                                            }
                                        }
                                    },
                                    onCreatePlaylistAndAdd = { name, list ->
                                        viewModel.hub.createPlaylistAndAddTracks(name, list) { added ->
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(
                                                    "Created \"$name\" with $added songs",
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        }
                                    },
                                    onOpenTagEditor = { seed ->
                                        tagEditorSeedTracks = seed
                                        subScreen = AppSubScreen.TAG_EDITOR
                                    }
                                )
                            } else if (isSearchOpen) {
                                SearchScreen(
                                    searchState = searchState,
                                    recentSearches = recentSearches,
                                    sortOption = settings.sortOptionFor(SortListKeys.SEARCH),
                                    particlesEnabled = settings.particlesEnabled,
                                    currentTrackId = currentTrackId,
                                    bottomPadding = listBottomPad,
                                    onPlayFromList = viewModel::playFromList,
                                    onPlayNext = handlePlayNext,
                                    onAddToQueue = handleAddToQueue,
                                    onQueryChange = viewModel::onSearchQueryChanged,
                                    onSetSort = { opt -> viewModel.setSortForList(SortListKeys.SEARCH, opt) },
                                    onSaveSearch = { q -> viewModel.hub.recordSearch(q) },
                                    onDeleteSearch = viewModel.hub::deleteSearch,
                                    modifier = backdropMod
                                )
                            } else if (activeTab == NavTab.HOME) {
                                HomeScreen(
                                    settings = settings,
                                    counts = counts,
                                    scanStatus = scanStatus,
                                    recentlyAdded = recentlyAdded,
                                    allTracks = allTracks,
                                    currentTrackId = currentTrackId,
                                    bottomPadding = listBottomPad,
                                    onPlayFromList = viewModel::playFromList,
                                    onPlayNext = handlePlayNext,
                                    onAddToQueue = handleAddToQueue,
                                    onTriggerScan = { viewModel.triggerScan() },
                                    onOpenSettings = { subScreen = AppSubScreen.SETTINGS },
                                    onOpenFolders = { subScreen = AppSubScreen.SCANNER },
                                    onNavigateTab = { tab ->
                                        entityTarget = null
                                        isSearchOpen = false
                                        activeTab = tab
                                    },
                                    modifier = backdropMod
                                )
                            } else {
                                LibraryScreen(
                                    activeTab = activeTab,
                                    settings = settings,
                                    viewModel = viewModel,
                                    tracks = allTracks,
                                    likedTracks = likedTracks,
                                    albums = albums,
                                    artists = artists,
                                    genres = genres,
                                    folders = folders,
                                    playlists = playlists,
                                    currentTrackId = currentTrackId,
                                    bottomPadding = listBottomPad,
                                    onPlayFromList = viewModel::playFromList,
                                    onPlayNext = handlePlayNext,
                                    onAddToQueue = handleAddToQueue,
                                    onSetSort = viewModel::setSortForList,
                                    onCreatePlaylist = viewModel::createPlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onOpenSmartBuilder = { subScreen = AppSubScreen.SMART_BUILDER },
                                    onOpenTagEditor = { seed ->
                                        tagEditorSeedTracks = seed
                                        subScreen = AppSubScreen.TAG_EDITOR
                                    },
                                    onOpenFolders = { subScreen = AppSubScreen.SCANNER },
                                    modifier = backdropMod,
                                    artistIndex = artistIndex,
                                    onOpenArtistPage = { name -> entityTarget = EntityPageTarget(EntityKind.ARTIST, name) },
                                    onOpenAlbumPage = { name -> entityTarget = EntityPageTarget(EntityKind.ALBUM, name) },
                                    onOpenGenrePage = { name -> entityTarget = EntityPageTarget(EntityKind.GENRE, name) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                visibleTabs.forEach { tab ->
                                    val selected = !isSearchOpen && activeTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = {
                                            isSearchOpen = false
                                            activeTab = tab
                                        },
                                        icon = { Icon(tab.icon(selected), contentDescription = tab.label) },
                                        label = { Text(tab.label) }
                                    )
                                }
                                NavigationRailItem(
                                    selected = isSearchOpen,
                                    onClick = { isSearchOpen = true },
                                    icon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                                    label = { Text("Search") }
                                )
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            mainContent(Modifier.fillMaxSize())

                            if (!useRail) {
                                SonoraFloatingBottomBar(
                                    visibleTabs = visibleTabs,
                                    selectedTab = activeTab,
                                    isSearchSelected = isSearchOpen,
                                    onSelectTab = { tab ->
                                        entityTarget = null
                                        isSearchOpen = false
                                        activeTab = tab
                                    },
                                    onOpenSearch = {
                                        entityTarget = null
                                        isSearchOpen = true
                                    },
                                    onLongPressEditTabs = { showEditTabsSheet = true },
                                    modifier = Modifier.align(Alignment.BottomCenter)
                                )
                            }

                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(bottom = if (playback.currentItem != null) bottomBarInset + 84.dp else bottomBarInset + 8.dp)
                            )

                            SonoraPlayerOverlay(
                                playback = playback,
                                particlesEnabled = settings.particlesEnabled,
                                bottomBarInsetDp = bottomBarInset,
                                expandRequestCounter = expandRequestCounter,
                                queueSortOption = settings.sortOptionFor(SortListKeys.QUEUE),
                                onQueueSortChange = { opt -> viewModel.setSortForList(SortListKeys.QUEUE, opt) },
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSeekTo = viewModel::seekTo,
                                onNext = viewModel::skipNext,
                                onPrevious = viewModel::skipPrevious,
                                onSelectQueueIndex = viewModel::skipToQueueIndex,
                                onMoveQueueItem = viewModel::moveQueueItem,
                                onRemoveQueueItem = handleRemoveQueueItem,
                                onUndoQueue = viewModel::undoLastQueueChange,
                                onCycleShuffle = viewModel::cycleShuffle,
                                onCycleRepeat = viewModel::cycleRepeat,
                                onToggleFavorite = viewModel::toggleCurrentFavorite,
                                onAccentColor = viewModel::setAlbumArtAccent,
                                onOpenLyrics = { subScreen = AppSubScreen.LYRICS },
                                onLocateFile = { item ->
                                    val path = item.filePath.ifBlank { item.title }
                                    scope.launch {
                                        snackbarHostState.showSnackbar(
                                            message = "File: $path",
                                            duration = SnackbarDuration.Long
                                        )
                                    }
                                },
                                onOpenSleepTimer = { showSleepTimerSheet = true },
                                onOpenAudioEngine = { subScreen = AppSubScreen.AUDIO_ENGINE },
                                modifier = Modifier.fillMaxSize(),
                                onSetRepeatMode = viewModel::setRepeatMode,
                                onSetRepeatNCount = viewModel::setRepeatNCount,
                                onSetLoopA = viewModel::setLoopPointA,
                                onSetLoopB = viewModel::setLoopPointB,
                                onClearLoop = viewModel::clearAbLoop,
                                trackStats = trackStats,
                                trackPlayEvents = trackPlayEvents,
                                trackRating = currentRatingStars,
                                trackBookmarks = trackBookmarks,
                                allTags = allTags,
                                assignedTagIds = assignedTagIds,
                                allMoods = allMoods,
                                assignedMoodIds = assignedMoodIds,
                                trackNotes = trackNotes,
                                trackGenre = currentTrackEntity?.genre.orEmpty(),
                                trackComposer = currentTrackEntity?.composer.orEmpty(),
                                lyricSnippet = currentLyrics?.lrcContent?.lineSequence()
                                    ?.map { it.replace(Regex("\\[[^\\]]*]"), "").trim() }
                                    ?.firstOrNull { it.isNotBlank() },
                                onSetRating = { stars -> viewModel.setTrackRating(currentFingerprint, stars) },
                                onAddBookmark = { pos, note -> viewModel.addBookmark(currentFingerprint, pos, note) },
                                onDeleteBookmark = viewModel::deleteBookmark,
                                onToggleTag = { tagId ->
                                    viewModel.toggleTrackTag(currentFingerprint, tagId, tagId in assignedTagIds)
                                },
                                onCreateTag = { name -> viewModel.createTagAndAttach(currentFingerprint, name) },
                                onToggleMood = { moodId ->
                                    viewModel.toggleTrackMood(currentFingerprint, moodId, moodId in assignedMoodIds)
                                },
                                onAddNote = { body, ts -> viewModel.addTrackNote(currentFingerprint, body, ts) },
                                onDeleteNote = viewModel::deleteNote,
                                onOpenBackup = {
                                    scope.launch {
                                        val json = viewModel.hub.buildBackupJson(settings.themeConfig)
                                        clipboard.setText(AnnotatedString(json))
                                        snackbarHostState.showSnackbar("Backup JSON copied to clipboard")
                                    }
                                },
                                onOpenArtist = { artist -> entityTarget = EntityPageTarget(EntityKind.ARTIST, artist) },
                                onOpenAlbum = { album -> entityTarget = EntityPageTarget(EntityKind.ALBUM, album) },
                                onOpenYear = { year -> entityTarget = EntityPageTarget(EntityKind.YEAR, year.toString()) },
                                onOpenGenre = { genre -> entityTarget = EntityPageTarget(EntityKind.GENRE, genre) },
                                onOpenComposer = { composer -> entityTarget = EntityPageTarget(EntityKind.COMPOSER, composer) },
                                onOpenMood = { mood -> entityTarget = EntityPageTarget(EntityKind.MOOD, mood) },
                                onSelectNowPlayingDesign = { d -> viewModel.updateThemeConfig { it.copy(nowPlayingDesign = d) } }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditTabsSheet) {
        EditTabsSheet(
            tabOrder = settings.tabOrder,
            visibleIds = settings.visibleTabs,
            onSave = viewModel::saveNavTabs,
            onDismiss = { showEditTabsSheet = false }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            sleepTimer = playback.sleepTimer,
            onStartTimer = { mins, finish ->
                viewModel.startSleepTimer(mins, finish)
                showSleepTimerSheet = false
            },
            onExtendTimer = viewModel::extendSleepTimer,
            onCancelTimer = {
                viewModel.cancelSleepTimer()
                showSleepTimerSheet = false
            },
            onDismiss = { showSleepTimerSheet = false }
        )
    }
}
