package com.example.feature.player

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.zIndex
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.designsystem.AlbumArtGestureAction
import com.example.core.designsystem.NowPlayingDesignId
import com.example.core.designsystem.SonoraAnimatedBackground
import com.example.core.designsystem.SonoraArtworkPalette
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.miniPlayerArtShape
import com.example.core.designsystem.sonoraGlass
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import com.example.core.library.sorting.ListSortOption
import com.example.core.ui.ArtworkPreloader
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.squishyPress
import com.example.feature.more.NowPlayingDesignsSheet
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

enum class PlayerSheetValue { COLLAPSED, EXPANDED }

/**
 * Mini Player ↔ Full-Screen Now Playing sheet transition driven by ONE continuous progress value (0..1):
 * - Full-screen Now Playing layer starts at the exact mini player Y position and slides up via graphicsLayer.
 * - Fades 0→1 during the first 30% of motion while mini player content fades out 1→0.
 * - Top corners start rounded (28dp) and become square (0dp) at full screen.
 * - Shares [onTransitionStateChanged] with MainActivity for behind-screen parallax (-15% Y, scale 0.95, 40% black dim).
 * - Settles with a no-bounce spring (short tail) and supports Android Predictive Back.
 * - Pre-composes Now Playing so nothing heavy instantiates mid-opening; controls become interactive from 80% open.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SonoraPlayerOverlay(
    playback: PlaybackUiState,
    particlesEnabled: Boolean,
    bottomBarInsetDp: Dp,
    expandRequestCounter: Int,
    collapseRequestCounter: Int = 0,
    queueSortOption: ListSortOption,
    onQueueSortChange: (ListSortOption) -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onUndoQueue: () -> Unit,
    onCycleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAccentColor: (Color?) -> Unit,
    onOpenLyrics: () -> Unit,
    onLocateFile: (QueueItem) -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    modifier: Modifier = Modifier,
    artworkPalette: SonoraArtworkPalette? = null,
    onTransitionStateChanged: (progressProvider: () -> Float, travelPx: Float) -> Unit = { _, _ -> },
    onCycleAbLoop: () -> String = { "A-B loop toggled" },
    onSetRepeatMode: (SonoraRepeatMode) -> Unit = { onCycleRepeat() },
    onSetRepeatNCount: (Int) -> Unit = {},
    onSetLoopA: () -> Unit = {},
    onSetLoopB: () -> Unit = {},
    onClearLoop: () -> Unit = {},
    trackStats: TrackPlayStatsSummary = TrackPlayStatsSummary(),
    trackPlayEvents: List<PlayEventEntity> = emptyList(),
    trackRating: Float = 0f,
    trackBookmarks: List<BookmarkEntity> = emptyList(),
    allTags: List<TagEntity> = emptyList(),
    assignedTagIds: Set<Long> = emptySet(),
    allMoods: List<MoodEntity> = emptyList(),
    assignedMoodIds: Set<Long> = emptySet(),
    trackNotes: List<NoteEntity> = emptyList(),
    trackGenre: String = "",
    trackComposer: String = "",
    lyricSnippet: String? = null,
    hasLyrics: Boolean = false,
    onSetRating: (Float) -> Unit = {},
    onAddBookmark: (Long, String) -> Unit = { _, _ -> },
    onDeleteBookmark: (Long) -> Unit = {},
    onToggleTag: (Long) -> Unit = {},
    onCreateTag: (String) -> Unit = {},
    onToggleMood: (Long) -> Unit = {},
    onAddNote: (String, Long?) -> Unit = { _, _ -> },
    onDeleteNote: (Long) -> Unit = {},
    onOpenBackup: () -> Unit = {},
    onOpenArtist: (String) -> Unit = {},
    onOpenAlbum: (String) -> Unit = {},
    onOpenYear: (Int) -> Unit = {},
    onOpenGenre: (String) -> Unit = {},
    onOpenComposer: (String) -> Unit = {},
    onOpenMood: (String) -> Unit = {},
    onOpenFolder: (String) -> Unit = {},
    onPlayNextCurrent: (QueueItem) -> Unit = {},
    onAddToQueueCurrent: (QueueItem) -> Unit = {},
    onAddToPlaylistCurrent: (QueueItem) -> Unit = {},
    onDeleteCurrentTrack: (QueueItem) -> Unit = {},
    onSelectNowPlayingDesign: (NowPlayingDesignId) -> Unit = {}
) {
    val currentItem = playback.currentItem
    if (currentItem == null) {
        DisposableEffect(Unit) {
            onTransitionStateChanged({ 0f }, 1f)
            onDispose {}
        }
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tokens = SonoraTheme.tokens
    val config = tokens.themeConfig

    // Preload prev/current/next covers at display size + Palette off the main thread
    LaunchedEffect(playback.currentIndex, playback.queue.size) {
        if (playback.queue.isNotEmpty()) {
            ArtworkPreloader.preloadNeighbors(
                context = context,
                items = playback.queue.map { Triple(it.contentUri, it.filePath, it.albumId) },
                currentIndex = playback.currentIndex,
                nowPlayingPx = 720,
                songIds = playback.queue.map { it.trackId },
                modifiedTimes = playback.queue.map { it.lastModifiedMs },
                fallbackAccent = tokens.accentSeedColor
            )
        }
    }

    val decay = rememberSplineBasedDecay<Float>()
    val draggableState = remember {
        AnchoredDraggableState(
            initialValue = PlayerSheetValue.COLLAPSED,
            positionalThreshold = { dist: Float -> dist * 0.28f },
            velocityThreshold = { with(density) { 125.dp.toPx() } },
            // No-bounce spring with short tail so controls feel instant and never oscillate
            snapAnimationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMedium,
                visibilityThreshold = 1f
            ),
            decayAnimationSpec = decay
        )
    }

    var showQueueSheet by remember { mutableStateOf(false) }
    var showStatsPopup by remember { mutableStateOf(false) }
    var showRepeatSheet by remember { mutableStateOf(false) }
    var showOrganizeSheet by remember { mutableStateOf(false) }
    var showSongInfoSheet by remember { mutableStateOf(false) }
    var showDesignPickerSheet by remember { mutableStateOf(false) }
    var showOptionsDialog by remember { mutableStateOf(false) }
    var showFullscreenArtwork by remember { mutableStateOf(false) }
    var coverFlipMode by remember { mutableStateOf(CoverFlipMode.NONE) }
    var heartBurstCounter by remember { mutableIntStateOf(0) }
    var rippleCounter by remember { mutableIntStateOf(0) }
    var gestureFeedback by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(currentItem.instanceId) {
        coverFlipMode = CoverFlipMode.NONE
    }
    LaunchedEffect(gestureFeedback) {
        if (gestureFeedback != null) {
            delay(1300L)
            gestureFeedback = null
        }
    }

    val collapse: () -> Unit = {
        scope.launch { draggableState.animateTo(PlayerSheetValue.COLLAPSED) }
    }
    val expand: () -> Unit = {
        scope.launch { draggableState.animateTo(PlayerSheetValue.EXPANDED) }
    }

    LaunchedEffect(expandRequestCounter) {
        if (expandRequestCounter > 0) draggableState.animateTo(PlayerSheetValue.EXPANDED)
    }
    LaunchedEffect(collapseRequestCounter) {
        if (collapseRequestCounter > 0) draggableState.animateTo(PlayerSheetValue.COLLAPSED)
    }

    val isExpanded by remember {
        derivedStateOf {
            draggableState.currentValue == PlayerSheetValue.EXPANDED ||
                draggableState.targetValue == PlayerSheetValue.EXPANDED
        }
    }

    // Predictive Back scrubs the exact same continuous progress value smoothly
    PredictiveBackHandler(enabled = isExpanded) { backEvents: Flow<BackEventCompat> ->
        val expandedOffset = draggableState.anchors.positionOf(PlayerSheetValue.EXPANDED)
        val collapsedOffset = draggableState.anchors.positionOf(PlayerSheetValue.COLLAPSED)
        if (expandedOffset.isNaN() || collapsedOffset.isNaN()) {
            try {
                backEvents.collect { }
                draggableState.animateTo(PlayerSheetValue.COLLAPSED)
            } catch (_: CancellationException) {
                draggableState.animateTo(PlayerSheetValue.EXPANDED)
            }
            return@PredictiveBackHandler
        }
        var lastOffset = if (draggableState.offset.isNaN()) expandedOffset else draggableState.offset
        try {
            backEvents.collect { event ->
                val targetPx = lerp(expandedOffset, collapsedOffset, event.progress)
                val delta = targetPx - lastOffset
                lastOffset = targetPx
                draggableState.dispatchRawDelta(delta)
            }
            draggableState.animateTo(PlayerSheetValue.COLLAPSED)
        } catch (_: CancellationException) {
            draggableState.animateTo(PlayerSheetValue.EXPANDED)
        }
    }

    val handleArtAction: (AlbumArtGestureAction) -> Unit = { action ->
        when (action) {
            AlbumArtGestureAction.OPTIONS_MENU -> showOptionsDialog = true
            AlbumArtGestureAction.SONG_STATS -> showStatsPopup = true
            AlbumArtGestureAction.ADD_TO_PLAYLIST -> onAddToPlaylistCurrent(currentItem)
            AlbumArtGestureAction.FAVORITE -> {
                onToggleFavorite()
                heartBurstCounter++
                gestureFeedback = if (!playback.isCurrentFavorite) "Added to Favorites" else "Removed from Favorites"
            }
            AlbumArtGestureAction.PLAY_PAUSE -> {
                onTogglePlayPause()
                rippleCounter++
                gestureFeedback = if (playback.playWhenReady) "Paused" else "Playing"
            }
            AlbumArtGestureAction.LYRICS -> {
                coverFlipMode = if (coverFlipMode == CoverFlipMode.LYRICS) CoverFlipMode.NONE else CoverFlipMode.LYRICS
            }
            AlbumArtGestureAction.NOTES_AND_MOOD -> showOrganizeSheet = true
            AlbumArtGestureAction.FLIP_INFO_CARD -> {
                coverFlipMode = if (coverFlipMode == CoverFlipMode.INFO) CoverFlipMode.NONE else CoverFlipMode.INFO
            }
            AlbumArtGestureAction.BOOKMARK_MOMENT -> {
                onAddBookmark(playback.positionMs, "Moment at ${com.example.core.ui.formatDuration(playback.positionMs)}")
                gestureFeedback = "Bookmark saved"
            }
            AlbumArtGestureAction.AB_REPEAT -> {
                gestureFeedback = onCycleAbLoop()
            }
            AlbumArtGestureAction.SLEEP_AFTER_SONG -> {
                val turningOn = playback.repeatMode != SonoraRepeatMode.STOP_AFTER_TRACK
                onSetRepeatMode(if (turningOn) SonoraRepeatMode.STOP_AFTER_TRACK else SonoraRepeatMode.OFF)
                gestureFeedback = if (turningOn) "Sleep after this song" else "Sleep after song off"
            }
            AlbumArtGestureAction.FULLSCREEN_ARTWORK -> showFullscreenArtwork = true
            AlbumArtGestureAction.DO_NOTHING -> Unit
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val miniHeightDp = 70.dp
        val miniHeightPx = with(density) { miniHeightDp.toPx() }
        val miniBottomOffsetPx = with(density) { (bottomBarInsetDp + 6.dp).toPx() }
        val miniTopPx = (fullHeightPx - miniBottomOffsetPx - miniHeightPx).coerceAtLeast(1f)
        val corner28Px = with(density) { 28.dp.toPx() }

        LaunchedEffect(miniTopPx) {
            draggableState.updateAnchors(
                DraggableAnchors {
                    PlayerSheetValue.COLLAPSED at miniTopPx
                    PlayerSheetValue.EXPANDED at 0f
                }
            )
        }

        // Single normalized progress value (0 = collapsed, 1 = expanded) read strictly in draw/graphicsLayer
        val progressProvider: () -> Float = remember(draggableState, miniTopPx) {
            {
                val off = if (draggableState.offset.isNaN()) miniTopPx else draggableState.offset
                (1f - (off / miniTopPx)).coerceIn(0f, 1f)
            }
        }

        DisposableEffect(progressProvider, miniTopPx) {
            onTransitionStateChanged(progressProvider, miniTopPx)
            onDispose { onTransitionStateChanged({ 0f }, 1f) }
        }

        // Controls unlock immediately at 80% open (never wait for spring tail to finish!)
        val controlsEnabled by remember {
            derivedStateOf { progressProvider() >= 0.80f }
        }
        val miniInteractive by remember {
            derivedStateOf { progressProvider() < 0.20f }
        }
        val bgAnimActive by remember {
            derivedStateOf { progressProvider() > 0.25f }
        }
        val blockBehindTouches by remember {
            derivedStateOf { progressProvider() >= 0.80f }
        }

        val cs = MaterialTheme.colorScheme
        val miniArtShape = remember(config.shapes) { config.shapes.miniPlayerArtShape() }
        val miniPillShape = remember { RoundedCornerShape(28.dp) }

        // Invisible touch blocker once >=80% open so background/mini player never receive stray touches
        if (blockBehindTouches) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                awaitPointerEvent()
                            }
                        }
                    }
            )
        }

        // FULL-SCREEN NOW PLAYING LAYER (pre-composed so opening is instant, zero mid-drag hitch!)
        // Starts at exact miniPlayer Y, slides up via graphicsLayer, fades 0→1 in first 30%, corners 28dp→0dp.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progressProvider()
                    translationY = lerp(miniTopPx, 0f, p)
                    alpha = (p / 0.30f).coerceIn(0f, 1f)
                    val corner = lerp(corner28Px, 0f, p)
                    shape = RoundedCornerShape(
                        topStart = corner,
                        topEnd = corner,
                        bottomEnd = 0f,
                        bottomStart = 0f
                    )
                    clip = true
                }
                .anchoredDraggable(
                    state = draggableState,
                    orientation = Orientation.Vertical
                )
        ) {
            // Animated artwork-driven background (13 styles)
            SonoraAnimatedBackground(
                style = config.backgroundStyle,
                intensity = config.backgroundIntensity,
                speed = config.backgroundSpeed,
                artUri = currentItem.contentUri,
                artFilePath = currentItem.filePath,
                artAlbumId = currentItem.albumId,
                artworkPalette = artworkPalette,
                isPlaying = playback.playWhenReady,
                active = bgAnimActive,
                modifier = Modifier.fillMaxSize()
            )

            val callbacks = remember(
                onTogglePlayPause, onNext, onPrevious, onSeekTo,
                onCycleShuffle, onCycleRepeat, onToggleFavorite,
                onOpenLyrics, onOpenArtist, onOpenAlbum
            ) {
                NowPlayingCallbacks(
                    onCollapse = collapse,
                    onTogglePlayPause = onTogglePlayPause,
                    onNext = onNext,
                    onPrevious = onPrevious,
                    onSeekTo = onSeekTo,
                    onCycleShuffle = onCycleShuffle,
                    onCycleRepeat = onCycleRepeat,
                    onLongPressRepeat = { showRepeatSheet = true },
                    onToggleFavorite = onToggleFavorite,
                    onOpenQueue = { showQueueSheet = true },
                    onOpenLyrics = { collapse(); onOpenLyrics() },
                    onOpenStats = { showStatsPopup = true },
                    onOpenOrganize = { showOrganizeSheet = true },
                    onOpenSongInfo = { showSongInfoSheet = true },
                    onOpenDesignPicker = { showDesignPickerSheet = true },
                    onOpenArtist = { artist -> onOpenArtist(artist) },
                    onOpenAlbum = { album -> collapse(); onOpenAlbum(album) }
                )
            }

            val metaPreview = remember(allMoods, assignedMoodIds, allTags, assignedTagIds, trackNotes) {
                NowPlayingMetaPreview(
                    moods = allMoods.filter { it.id in assignedMoodIds },
                    tags = allTags.filter { it.id in assignedTagIds },
                    notes = trackNotes
                )
            }

            val bookmarkFractions = remember(trackBookmarks, playback.durationMs) {
                val dur = playback.durationMs.coerceAtLeast(1L).toFloat()
                trackBookmarks.map { (it.positionMs / dur).coerceIn(0f, 1f) }
            }

            val stageContext = remember(
                controlsEnabled,
                bookmarkFractions,
                coverFlipMode,
                lyricSnippet,
                trackGenre,
                heartBurstCounter,
                rippleCounter,
                currentItem.instanceId
            ) {
                NowPlayingStageContext(
                    controlsEnabled = controlsEnabled,
                    bookmarkFractions = bookmarkFractions,
                    flipMode = coverFlipMode,
                    lyricSnippet = lyricSnippet,
                    genre = trackGenre,
                    heartBurstCounter = heartBurstCounter,
                    rippleCounter = rippleCounter,
                    onArtAction = handleArtAction,
                    onSwipeNext = onNext,
                    onSwipePrev = onPrevious
                )
            }

            CompositionLocalProvider(LocalNowPlayingStageContext provides stageContext) {
                NowPlayingDesignStage(
                    design = config.nowPlayingDesign,
                    playback = playback,
                    currentItem = currentItem,
                    forwardDirection = playback.lastTransitionForward,
                    lyricSnippet = lyricSnippet,
                    cb = callbacks,
                    metaPreview = metaPreview,
                    hasLyrics = hasLyrics || !lyricSnippet.isNullOrBlank(),
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Short on-screen confirmation pill after album art gestures
            GestureConfirmationPill(
                message = gestureFeedback,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 112.dp)
                    .zIndex(20f)
            )
        }

        // MINI PLAYER BAR — sits at collapsed Y, fades out smoothly over the first 30% of opening
        val progressFrac by animateFloatAsState(
            targetValue = (playback.positionMs.toFloat() / playback.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
            animationSpec = tween(180),
            label = "mini_prog"
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(miniHeightDp)
                .graphicsLayer {
                    val p = progressProvider()
                    translationY = miniTopPx
                    alpha = (1f - (p / 0.30f)).coerceIn(0f, 1f)
                }
                .sonoraGlass(
                    shape = miniPillShape,
                    tintColor = cs.surfaceContainerHigh,
                    allowLens = true
                )
                .anchoredDraggable(
                    state = draggableState,
                    orientation = Orientation.Vertical,
                    enabled = miniInteractive
                )
                .then(
                    if (miniInteractive) Modifier.clickable(onClick = expand) else Modifier
                )
                .testTag("mini_player_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 10.dp, end = 10.dp, bottom = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SonoraArtwork(
                    contentUri = currentItem.contentUri,
                    filePath = currentItem.filePath,
                    albumId = currentItem.albumId,
                    contentDescription = currentItem.title,
                    shape = miniArtShape,
                    iconSize = 20.dp,
                    maxDecodePx = 180,
                    modifier = Modifier.size(50.dp)
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    Text(
                        text = currentItem.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = currentItem.artist.ifBlank { "Unknown artist" },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val miniPlayInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = CircleShape,
                    color = cs.primary,
                    enabled = miniInteractive,
                    onClick = onTogglePlayPause,
                    interactionSource = miniPlayInteraction,
                    modifier = Modifier
                        .size(48.dp)
                        .squishyPress(miniPlayInteraction)
                        .testTag("mini_play_pause_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (playback.playWhenReady) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playback.playWhenReady) "Pause" else "Play",
                            tint = cs.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(cs.onSurface.copy(alpha = 0.08f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progressFrac)
                        .background(Brush.horizontalGradient(listOf(cs.primary, cs.tertiary)))
                )
            }
        }
    }

    if (showOptionsDialog) {
        NowPlayingOptionsDialog(
            item = currentItem,
            onAddToPlaylist = { onAddToPlaylistCurrent(currentItem) },
            onPlayNext = { onPlayNextCurrent(currentItem) },
            onAddToQueue = { onAddToQueueCurrent(currentItem) },
            onGoToAlbum = { collapse(); onOpenAlbum(currentItem.album) },
            onGoToArtist = { onOpenArtist(currentItem.artist) },
            onGoToFolder = { collapse(); onOpenFolder(currentItem.filePath) },
            onEditTags = { showOrganizeSheet = true },
            onSongInfo = { showSongInfoSheet = true },
            onOpenSleepTimer = onOpenSleepTimer,
            onDeleteConfirmed = { onDeleteCurrentTrack(currentItem) },
            onFeedback = { gestureFeedback = it },
            onDismiss = { showOptionsDialog = false }
        )
    }

    if (showFullscreenArtwork) {
        FullscreenArtworkDialog(
            item = currentItem,
            onDismiss = { showFullscreenArtwork = false }
        )
    }

    if (showQueueSheet) {
        QueueSheet(
            queue = playback.queue,
            currentIndex = playback.currentIndex,
            canUndo = playback.canUndoQueue,
            sortOption = queueSortOption,
            onSortChange = onQueueSortChange,
            onSelectIndex = onSelectQueueIndex,
            onMoveItem = onMoveQueueItem,
            onRemoveItem = onRemoveQueueItem,
            onUndo = onUndoQueue,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showStatsPopup) {
        TrackStatsPopup(
            item = currentItem,
            stats = trackStats,
            events = trackPlayEvents,
            onDismiss = { showStatsPopup = false }
        )
    }

    if (showRepeatSheet) {
        RepeatModeSheet(
            currentMode = playback.repeatMode,
            repeatNCount = playback.repeatNCount,
            repeatRemaining = playback.repeatRemaining,
            onSelectMode = { mode ->
                onSetRepeatMode(mode)
                showRepeatSheet = false
            },
            onChangeN = onSetRepeatNCount,
            onDismiss = { showRepeatSheet = false }
        )
    }

    if (showOrganizeSheet) {
        OrganizeTrackSheet(
            item = currentItem,
            playback = playback,
            rating = trackRating,
            bookmarks = trackBookmarks,
            allTags = allTags,
            assignedTagIds = assignedTagIds,
            allMoods = allMoods,
            assignedMoodIds = assignedMoodIds,
            notes = trackNotes,
            onSetRating = onSetRating,
            onAddBookmark = onAddBookmark,
            onDeleteBookmark = onDeleteBookmark,
            onSeekTo = { pos ->
                onSeekTo(pos)
                showOrganizeSheet = false
            },
            onToggleTag = onToggleTag,
            onCreateTag = onCreateTag,
            onToggleMood = onToggleMood,
            onAddNote = onAddNote,
            onDeleteNote = onDeleteNote,
            onSetLoopA = onSetLoopA,
            onSetLoopB = onSetLoopB,
            onClearLoop = onClearLoop,
            onOpenSleepTimer = {
                showOrganizeSheet = false
                onOpenSleepTimer()
            },
            onOpenBackup = {
                showOrganizeSheet = false
                onOpenBackup()
            },
            onDismiss = { showOrganizeSheet = false }
        )
    }

    if (showSongInfoSheet) {
        val moodNames = allMoods.filter { it.id in assignedMoodIds }.map { it.name }
        SongInfoTagLibSheet(
            item = currentItem,
            genre = trackGenre,
            composer = trackComposer,
            assignedMoodNames = moodNames,
            onOpenArtist = { artist -> onOpenArtist(artist) },
            onOpenAlbum = { album -> collapse(); onOpenAlbum(album) },
            onOpenYear = { year -> collapse(); onOpenYear(year) },
            onOpenGenre = { g -> onOpenGenre(g) },
            onOpenComposer = { c -> onOpenComposer(c) },
            onOpenMood = { m -> collapse(); onOpenMood(m) },
            onDismiss = { showSongInfoSheet = false }
        )
    }

    if (showDesignPickerSheet) {
        NowPlayingDesignsSheet(
            current = config.nowPlayingDesign,
            onSelect = { design ->
                onSelectNowPlayingDesign(design)
            },
            onDismiss = { showDesignPickerSheet = false }
        )
    }
}
