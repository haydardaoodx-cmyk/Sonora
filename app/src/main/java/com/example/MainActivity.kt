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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.audio.playback.SonoraSessionCommands
import com.example.core.companion.LyricsLoader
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
import com.example.core.ui.LocalSonoraSelectionOverlaySlot
import com.example.core.ui.MultiValuePickRequest
import com.example.core.ui.MultiValuePickerDialog
import com.example.core.ui.SonoraFloatingBottomBar
import com.example.core.ui.icon
import com.example.core.ui.openMultiValueOrDirect
import com.example.feature.companion.LyricsScreen
import com.example.feature.home.HomeScreen
import com.example.feature.library.EntityDetailScreen
import com.example.feature.library.EntityKind
import com.example.feature.library.EntityPageTarget
import com.example.feature.library.LibraryScreen
import com.example.feature.library.PlaylistDetailScreen
import com.example.feature.library.PlaylistDetailTarget
import com.example.feature.more.AboutScreen
import com.example.feature.more.AudioEngineScreen
import com.example.feature.more.ScannerScreen
import com.example.feature.more.SettingsScreen
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.onboarding.SonoraTourGuideOverlay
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        enableEdgeToEdge(
            statusBarStyle = androidx.activity.SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = androidx.activity.SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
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
                                onToggleFolder = { path -> viewModel.toggleSelectedFolder(path, autoRescan = false) },
                                onSetSelectedFolders = { paths -> viewModel.setSelectedFolders(paths, autoRescan = false) },
                                onSetHideRecordings = viewModel::setHideRecordings,
                                onSetHideShortClips = viewModel::setHideShortClips,
                                onStartScan = { viewModel.saveAndStartScan() },
                                onFinish = { viewModel.completeOnboarding() },
                                onSetMusicSourceMode = viewModel::setMusicSourceMode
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
    val artworkPalette by viewModel.artworkPalette.collectAsStateWithLifecycle()
    val artCacheMap by viewModel.artCacheMap.collectAsStateWithLifecycle()
    val artCacheProgress by viewModel.artCacheProgress.collectAsStateWithLifecycle()
    val backupStatusMessage by viewModel.backupStatusMessage.collectAsStateWithLifecycle()
    var playerProgressProvider by remember { mutableStateOf<() -> Float>({ 0f }) }
    var playerTravelPx by remember { mutableStateOf(1f) }

    // Kick off background WebP artwork & Palette caching prioritizing queue + first visible tracks.
    LaunchedEffect(allTracks.size, playback.queue.size) {
        if (allTracks.isNotEmpty()) {
            val priority = buildList {
                playback.currentItem?.trackId?.let { if (it > 0L) add(it) }
                playback.queue.take(15).forEach { if (it.trackId > 0L) add(it.trackId) }
                allTracks.take(30).forEach { if (it.id > 0L) add(it.id) }
            }.distinct().toLongArray()
            viewModel.enqueueArtworkCache(priorityTrackIds = priority, replace = false)
        }
    }
    val favoriteFps = remember(personalStates) {
        personalStates.filter { it.isFavorite }.mapTo(HashSet()) { it.fingerprint }
    }

    val visibleTabs = remember(settings.tabOrder, settings.visibleTabs) {
        settings.visibleOrderedTabs()
    }
    val resolvedSmartTracks by viewModel.resolvedSmartPlaylistTracks.collectAsStateWithLifecycle()
    val playlistCoverTracks by viewModel.playlistCoverTracks.collectAsStateWithLifecycle()
    val homeTab = remember(settings.homeTabId, settings.tabOrder, settings.visibleTabs) {
        settings.effectiveHomeTab()
    }
    var didApplyInitialHomeTab by rememberSaveable { mutableStateOf(false) }
    var activeTab by rememberSaveable { mutableStateOf(homeTab) }
    LaunchedEffect(homeTab) {
        if (!didApplyInitialHomeTab) {
            activeTab = homeTab
            didApplyInitialHomeTab = true
        }
    }

    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var subScreenStack by remember { mutableStateOf<List<AppSubScreen>>(emptyList()) }
    val subScreen = subScreenStack.lastOrNull() ?: AppSubScreen.NONE
    val pushSubScreen: (AppSubScreen) -> Unit = { next ->
        if (next == AppSubScreen.NONE) {
            subScreenStack = emptyList()
        } else if (subScreenStack.lastOrNull() != next) {
            subScreenStack = subScreenStack + next
        }
    }
    val popSubScreen: () -> Unit = {
        if (subScreenStack.isNotEmpty()) {
            subScreenStack = subScreenStack.dropLast(1)
        }
    }

    var entityStack by remember { mutableStateOf<List<EntityPageTarget>>(emptyList()) }
    val entityTarget = entityStack.lastOrNull()
    val pushEntity: (EntityPageTarget) -> Unit = { target ->
        if (entityStack.lastOrNull() != target) {
            entityStack = entityStack + target
        }
    }
    val popEntity: () -> Unit = {
        if (entityStack.isNotEmpty()) {
            entityStack = entityStack.dropLast(1)
        }
    }

    var playlistStack by remember { mutableStateOf<List<PlaylistDetailTarget>>(emptyList()) }
    val activePlaylistTarget = playlistStack.lastOrNull()
    val pushPlaylist: (PlaylistDetailTarget) -> Unit = { target ->
        if (playlistStack.lastOrNull() != target) {
            playlistStack = playlistStack + target
        }
    }
    val popPlaylist: () -> Unit = {
        if (playlistStack.isNotEmpty()) {
            playlistStack = playlistStack.dropLast(1)
        }
    }

    var collapseRequestCounter by remember { mutableIntStateOf(0) }
    var showTourReplay by remember { mutableStateOf(false) }
    val selectionOverlaySlot = remember { mutableStateOf<(@Composable () -> Unit)?>(null) }

    var activeMultiValuePick by remember { mutableStateOf<MultiValuePickRequest?>(null) }
    val openArtistSmart: (String) -> Unit = { raw ->
        openMultiValueOrDirect(
            rawValue = raw,
            fieldTitle = "artist",
            config = settings.multiValueConfig,
            icon = Icons.Rounded.Person,
            onShowPicker = { activeMultiValuePick = it },
            onDirect = { picked ->
                collapseRequestCounter++
                playlistStack = emptyList()
                pushEntity(EntityPageTarget(EntityKind.ARTIST, picked))
            }
        )
    }
    val openGenreSmart: (String) -> Unit = { raw ->
        openMultiValueOrDirect(
            rawValue = raw,
            fieldTitle = "genre",
            config = settings.multiValueConfig,
            icon = Icons.Rounded.Category,
            onShowPicker = { activeMultiValuePick = it },
            onDirect = { picked ->
                collapseRequestCounter++
                playlistStack = emptyList()
                pushEntity(EntityPageTarget(EntityKind.GENRE, picked))
            }
        )
    }
    val openComposerSmart: (String) -> Unit = { raw ->
        openMultiValueOrDirect(
            rawValue = raw,
            fieldTitle = "composer",
            config = settings.multiValueConfig,
            icon = Icons.Rounded.MusicNote,
            onShowPicker = { activeMultiValuePick = it },
            onDirect = { picked ->
                collapseRequestCounter++
                playlistStack = emptyList()
                pushEntity(EntityPageTarget(EntityKind.COMPOSER, picked))
            }
        )
    }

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
    var hasExternalOrEmbeddedLyrics by remember(currentTrackId, currentItem?.contentUri, currentItem?.filePath) {
        mutableStateOf(false)
    }
    LaunchedEffect(
        currentTrackId,
        currentItem?.contentUri,
        currentItem?.filePath,
        settings.preferLrcOverEmbedded
    ) {
        val uri = currentItem?.contentUri.orEmpty()
        val path = currentItem?.filePath.orEmpty()
        if (uri.isBlank() && path.isBlank()) {
            hasExternalOrEmbeddedLyrics = false
            return@LaunchedEffect
        }
        hasExternalOrEmbeddedLyrics = withContext(Dispatchers.IO) {
            runCatching {
                val bundle = LyricsLoader.loadBundleForTrack(
                    context = context,
                    contentUriString = uri,
                    filePath = path,
                    title = currentItem?.title.orEmpty(),
                    preferLrcOverEmbedded = settings.preferLrcOverEmbedded
                )
                bundle.synced != null || bundle.plain != null || bundle.preferred != null
            }.getOrDefault(false)
        }
    }
    val currentHasLyrics = currentLyrics?.lrcContent?.isNotBlank() == true || hasExternalOrEmbeddedLyrics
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
                    subScreenStack = emptyList()
                    playlistStack = emptyList()
                    entityStack = emptyList()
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
            activeTab = homeTab
        }
    }

    // Proper hierarchical back stack: subScreen -> playlist -> entity -> search -> non-home tab -> exit app on Home.
    BackHandler(enabled = subScreen != AppSubScreen.NONE) {
        if (subScreen == AppSubScreen.TAG_EDITOR) tagEditorSeedTracks = emptyList()
        popSubScreen()
    }
    BackHandler(
        enabled = subScreen == AppSubScreen.NONE && (
            playlistStack.isNotEmpty() || entityStack.isNotEmpty() || isSearchOpen || activeTab != homeTab
            )
    ) {
        when {
            playlistStack.isNotEmpty() -> popPlaylist()
            entityStack.isNotEmpty() -> popEntity()
            isSearchOpen -> isSearchOpen = false
            else -> activeTab = homeTab
        }
    }

    AnimatedContent(
        targetState = subScreen,
        transitionSpec = {
            val bouncy = spring<Float>(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMediumLow
            )
            if (targetState != AppSubScreen.NONE) {
                (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(initialScale = 0.96f, animationSpec = bouncy)) togetherWith
                    (fadeOut(spring(stiffness = Spring.StiffnessMedium)) + scaleOut(targetScale = 1.02f))
            } else {
                (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(initialScale = 1.02f, animationSpec = bouncy)) togetherWith
                    (fadeOut(spring(stiffness = Spring.StiffnessMedium)) + scaleOut(targetScale = 0.96f))
            }
        },
        label = "sub_screen_transition"
    ) { activeSub ->
    when (activeSub) {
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
            onOpenFolders = { pushSubScreen(AppSubScreen.SCANNER) },
            onOpenAudioEngine = { pushSubScreen(AppSubScreen.AUDIO_ENGINE) },
            onOpenEditTabs = { showEditTabsSheet = true },
            onOpenAbout = { pushSubScreen(AppSubScreen.ABOUT) },
            onBack = { popSubScreen() },
            onUpdateThemeConfig = viewModel::updateThemeConfig,
            onUpdateMultiValueConfig = viewModel::updateMultiValueConfig,
            backupStatusMessage = backupStatusMessage,
            onSelectBackupFolder = viewModel::setBackupFolderTreeUri,
            onSetAutoBackupEnabled = viewModel::setAutoBackupEnabled,
            onRunBackupNow = viewModel::runManualBackupNow,
            onRestoreBackupUri = viewModel::restoreBackupFromUri,
            onUpdateAudioPreferences = viewModel::updateAudioPreferences,
            onSetPreferLrcOverEmbedded = viewModel::setPreferLrcOverEmbedded,
            onSetPreferSyncedLyrics = viewModel::setPreferSyncedLyrics,
            onReplayTour = {
                showTourReplay = true
                popSubScreen()
            }
        )

        AppSubScreen.SCANNER -> ScannerScreen(
            scanSettings = settings.scanSettings,
            discoveredFolders = discoveredFolders,
            isDiscoveringFolders = isDiscoveringFolders,
            scanStatus = scanStatus,
            onRefreshFolders = viewModel::refreshDiscoveredFolders,
            onBack = { popSubScreen() },
            onRunScan = { viewModel.saveAndStartScan() },
            onToggleFolder = { path -> viewModel.toggleSelectedFolder(path, autoRescan = true) },
            onSetSelectedFolders = { paths -> viewModel.setSelectedFolders(paths, autoRescan = true) },
            onSetHideRecordings = viewModel::setHideRecordings,
            onSetHideShortClips = viewModel::setHideShortClips,
            onRespectNoMediaChange = viewModel::setRespectNoMedia,
            onMinDurationChange = viewModel::setMinDurationSeconds,
            onReset = viewModel::resetScanSettings,
            onSetMusicSourceMode = viewModel::setMusicSourceMode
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
            onBack = { popSubScreen() },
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
                popSubScreen()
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
                popSubScreen()
                activeTab = NavTab.PLAYLISTS
            },
            onPlayPreview = { preview -> if (preview.isNotEmpty()) viewModel.playFromList(preview, 0) },
            onBack = { popSubScreen() }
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
            onBack = { popSubScreen() },
            contentUri = currentItem?.contentUri.orEmpty(),
            filePath = currentItem?.filePath.orEmpty(),
            preferLrcOverEmbedded = settings.preferLrcOverEmbedded,
            preferSyncedLyrics = settings.preferSyncedLyrics
        )

        AppSubScreen.ABOUT -> AboutScreen(onBack = { popSubScreen() })

        AppSubScreen.NONE -> {
            CompositionLocalProvider(
                LocalSonoraHazeState provides hazeState,
                LocalSonoraBackdrop provides layerBackdrop,
                LocalSonoraSky provides sky,
                LocalSonoraSelectionOverlaySlot provides selectionOverlaySlot,
                com.example.core.ui.LocalArtworkCacheMap provides artCacheMap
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
                        val routeKey: Any = when {
                            activePlaylistTarget != null -> activePlaylistTarget
                            entityTarget != null -> entityTarget
                            isSearchOpen -> "search"
                            else -> activeTab
                        }
                        AnimatedContent(
                            targetState = routeKey,
                            modifier = backdropMod,
                            transitionSpec = {
                                val bouncyFloat = spring<Float>(
                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                )
                                (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) +
                                    scaleIn(initialScale = 0.965f, animationSpec = bouncyFloat) +
                                    slideInVertically(
                                        initialOffsetY = { it / 28 },
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioLowBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )) togetherWith (
                                    fadeOut(spring(stiffness = Spring.StiffnessMedium)) +
                                        scaleOut(targetScale = 0.985f)
                                    )
                            },
                            label = "root_route_transition"
                        ) { key ->
                            when (key) {
                                is PlaylistDetailTarget -> {
                                    PlaylistDetailScreen(
                                        target = key,
                                        allTracks = allTracks,
                                        playlists = playlists,
                                        resolvedSmartTracks = resolvedSmartTracks,
                                        playlistCoverTracks = playlistCoverTracks,
                                        favoriteFps = favoriteFps,
                                        settings = settings,
                                        viewModel = viewModel,
                                        currentTrackId = currentTrackId,
                                        bottomPadding = listBottomPad,
                                        onPlayFromList = viewModel::playFromList,
                                        onPlayNext = handlePlayNext,
                                        onAddToQueue = handleAddToQueue,
                                        onSetSort = viewModel::setSortForList,
                                        onDeletePlaylist = viewModel::deletePlaylist,
                                        onOpenTagEditor = { seed ->
                                            tagEditorSeedTracks = seed
                                            pushSubScreen(AppSubScreen.TAG_EDITOR)
                                        },
                                        onBack = { popPlaylist() },
                                        modifier = mod
                                    )
                                }
                                is EntityPageTarget -> {
                                    EntityDetailScreen(
                                        target = key,
                                        allTracks = allTracks,
                                        multiValueConfig = settings.multiValueConfig,
                                        onPlayTracks = viewModel::playFromList,
                                        onOpenAlbum = { album -> pushEntity(EntityPageTarget(EntityKind.ALBUM, album)) },
                                        onOpenArtist = openArtistSmart,
                                        onBack = { popEntity() },
                                        modifier = mod,
                                        artistIndex = artistIndex,
                                        playlists = playlists,
                                        favoriteFps = favoriteFps,
                                        currentTrackId = currentTrackId,
                                        bottomPadding = listBottomPad,
                                        onOpenGenre = openGenreSmart,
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
                                            pushSubScreen(AppSubScreen.TAG_EDITOR)
                                        }
                                    )
                                }
                                "search" -> {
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
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                NavTab.HOME -> {
                                    val (homeScrollIdx, homeScrollOff) = remember { viewModel.getScrollPosition("home") }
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
                                        onOpenSettings = { pushSubScreen(AppSubScreen.SETTINGS) },
                                        onOpenFolders = { pushSubScreen(AppSubScreen.SCANNER) },
                                        onNavigateTab = { tab ->
                                            playlistStack = emptyList()
                                            entityStack = emptyList()
                                            isSearchOpen = false
                                            activeTab = tab
                                        },
                                        modifier = Modifier.fillMaxSize(),
                                        initialScrollIndex = homeScrollIdx,
                                        initialScrollOffset = homeScrollOff,
                                        onSaveScroll = { idx, off -> viewModel.saveScrollPosition("home", idx, off) }
                                    )
                                }
                                else -> {
                                    val tabToRender = key as? NavTab ?: activeTab
                                    LibraryScreen(
                                        activeTab = tabToRender,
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
                                        onOpenSmartBuilder = { pushSubScreen(AppSubScreen.SMART_BUILDER) },
                                        onOpenTagEditor = { seed ->
                                            tagEditorSeedTracks = seed
                                            pushSubScreen(AppSubScreen.TAG_EDITOR)
                                        },
                                        onOpenFolders = { pushSubScreen(AppSubScreen.SCANNER) },
                                        modifier = Modifier.fillMaxSize(),
                                        artistIndex = artistIndex,
                                        onOpenArtistPage = openArtistSmart,
                                        onOpenAlbumPage = { name -> pushEntity(EntityPageTarget(EntityKind.ALBUM, name)) },
                                        onOpenGenrePage = openGenreSmart,
                                        onOpenPlaylistScreen = { target -> pushPlaylist(target) }
                                    )
                                }
                            }
                        }
                    }

                    // Behind-screen layer: moves up 8%, scales to 0.92, 32dp rounded corners, 50% black scrim.
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val p = playerProgressProvider().coerceIn(0f, 1f)
                                if (p > 0.001f) {
                                    translationY = -playerTravelPx * 0.08f * p
                                    val sc = lerp(1f, 0.92f, p)
                                    scaleX = sc
                                    scaleY = sc
                                    shape = RoundedCornerShape(32.dp * p)
                                    clip = true
                                } else {
                                    clip = false
                                }
                            }
                            .drawWithContent {
                                drawContent()
                                val p = playerProgressProvider().coerceIn(0f, 1f)
                                if (p > 0.001f) {
                                    drawRect(Color.Black.copy(alpha = 0.50f * p))
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            if (useRail) {
                                NavigationRail(containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
                                    visibleTabs.forEach { tab ->
                                        val selected = !isSearchOpen && activeTab == tab && entityTarget == null && activePlaylistTarget == null
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = {
                                                playlistStack = emptyList()
                                                entityStack = emptyList()
                                                isSearchOpen = false
                                                activeTab = tab
                                            },
                                            icon = { Icon(tab.icon(selected), contentDescription = tab.label) },
                                            label = { Text(tab.label) }
                                        )
                                    }
                                    NavigationRailItem(
                                        selected = isSearchOpen,
                                        onClick = {
                                            playlistStack = emptyList()
                                            entityStack = emptyList()
                                            isSearchOpen = true
                                        },
                                        icon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                                        label = { Text("Search") }
                                    )
                                }
                            }

                            Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                mainContent(Modifier.fillMaxSize())

                                // Subtle compact artwork cache progress badge while background WorkManager job runs.
                                artCacheProgress?.let { (done, total) ->
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(top = 8.dp, end = 12.dp)
                                            .zIndex(80f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                progress = { (done.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                                modifier = Modifier.size(14.dp),
                                                strokeWidth = 2.dp
                                            )
                                            Text(
                                                text = "Art $done/$total",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                if (!useRail) {
                                    SonoraFloatingBottomBar(
                                        visibleTabs = visibleTabs,
                                        selectedTab = activeTab,
                                        isSearchSelected = isSearchOpen,
                                        onSelectTab = { tab ->
                                            playlistStack = emptyList()
                                            entityStack = emptyList()
                                            isSearchOpen = false
                                            activeTab = tab
                                        },
                                        onOpenSearch = {
                                            playlistStack = emptyList()
                                            entityStack = emptyList()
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

                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .padding(bottom = if (playback.currentItem != null) bottomBarInset + 84.dp else bottomBarInset + 8.dp)
                                        .zIndex(90f)
                                ) {
                                    selectionOverlaySlot.value?.invoke()
                                }
                            }
                        }
                    }

                    // TRUE FULL-SCREEN Now Playing layer — sits ABOVE top bar, mini player, bottom bar, rail, and system bar insets.
                    SonoraPlayerOverlay(
                        playback = playback,
                        particlesEnabled = settings.particlesEnabled,
                        bottomBarInsetDp = bottomBarInset,
                        expandRequestCounter = expandRequestCounter,
                        collapseRequestCounter = collapseRequestCounter,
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
                        onOpenLyrics = { pushSubScreen(AppSubScreen.LYRICS) },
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
                        onOpenAudioEngine = { pushSubScreen(AppSubScreen.AUDIO_ENGINE) },
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(200f),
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
                        onOpenArtist = openArtistSmart,
                        onOpenAlbum = { album -> playlistStack = emptyList(); pushEntity(EntityPageTarget(EntityKind.ALBUM, album)) },
                        onOpenYear = { year -> playlistStack = emptyList(); pushEntity(EntityPageTarget(EntityKind.YEAR, year.toString())) },
                        onOpenGenre = openGenreSmart,
                        onOpenComposer = openComposerSmart,
                        onOpenMood = { mood -> playlistStack = emptyList(); pushEntity(EntityPageTarget(EntityKind.MOOD, mood)) },
                        onSelectNowPlayingDesign = { d -> viewModel.updateThemeConfig { it.copy(nowPlayingDesign = d) } },
                        hasLyrics = currentHasLyrics,
                        artworkPalette = artworkPalette,
                        onTransitionStateChanged = { provider, travelPx ->
                            playerProgressProvider = provider
                            playerTravelPx = travelPx
                        },
                        onCycleAbLoop = viewModel::cycleAbLoop,
                        onOpenFolder = { filePath ->
                            val folder = filePath.substringBeforeLast('/', missingDelimiterValue = "")
                            if (folder.isNotBlank()) {
                                playlistStack = emptyList()
                                pushEntity(EntityPageTarget(EntityKind.FOLDER, folder))
                            }
                        },
                        onPlayNextCurrent = { qi ->
                            allTracks.firstOrNull { it.id == qi.trackId }?.let(handlePlayNext)
                        },
                        onAddToQueueCurrent = { qi ->
                            allTracks.firstOrNull { it.id == qi.trackId }?.let(handleAddToQueue)
                        },
                        onAddToPlaylistCurrent = { qi ->
                            scope.launch {
                                snackbarHostState.showSnackbar("Open Playlists to add \"${qi.title}\"")
                            }
                        },
                        onDeleteCurrentTrack = { qi ->
                            viewModel.removeQueueItem(playback.currentIndex)
                            scope.launch {
                                snackbarHostState.showSnackbar("Removed \"${qi.title}\" from queue")
                            }
                        }
                    )

                    // Single non-interactive ambient effect layer drawn ABOVE all other layers
                    if (settings.particlesEnabled) {
                        com.example.core.designsystem.SonoraAmbientParticles(
                            enabled = true,
                            modifier = Modifier
                                .fillMaxSize()
                                .zIndex(300f)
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
            homeTabId = homeTab.id,
            onSetHomeTab = viewModel::setHomeTabId,
            onSave = viewModel::saveNavTabs,
            onDismiss = { showEditTabsSheet = false }
        )
    }

    activeMultiValuePick?.let { request ->
        MultiValuePickerDialog(
            request = request,
            onDismiss = { activeMultiValuePick = null }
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

    AnimatedVisibility(
        visible = !settings.hasSeenTour || showTourReplay,
        enter = fadeIn(spring(stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(spring(stiffness = Spring.StiffnessMedium))
    ) {
        SonoraTourGuideOverlay(
            onFinish = {
                showTourReplay = false
                viewModel.setHasSeenTour(true)
            }
        )
    }
}
