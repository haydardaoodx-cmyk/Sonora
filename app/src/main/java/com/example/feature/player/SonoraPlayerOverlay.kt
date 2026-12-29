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
import androidx.compose.foundation.gestures.snapTo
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.designsystem.BackgroundStyleId
import com.example.core.designsystem.NowPlayingDesignId
import com.example.core.designsystem.SonoraAmbientParticles
import com.example.core.designsystem.SonoraAnimatedBackground
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.miniPlayerArtShape
import com.example.core.designsystem.sonoraGlass
import com.example.feature.more.NowPlayingDesignsSheet
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import com.example.core.library.sorting.ListSortOption
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import com.example.core.ui.ArtworkPreloader
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.squishyPress
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sin

enum class PlayerSheetValue { COLLAPSED, EXPANDED }

/**
 * Single-container Mini Player ↔ Now Playing driven by [AnchoredDraggableState]:
 * - Continuous drag progress (0f = collapsed, 1f = expanded), interruptible & velocity-spring settled.
 * - Bounds, margins, corner radius, scrim, mini chrome, and expanded chrome interpolate strictly
 *   in layout & draw phases (ZERO per-frame recomposition!).
 * - Supports Android Predictive Back scrubbing the exact same progress value.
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
    onSelectNowPlayingDesign: (NowPlayingDesignId) -> Unit = {}
) {
    val currentItem = playback.currentItem ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tokens = SonoraTheme.tokens
    val config = tokens.themeConfig

    // Preload previous/next queue artwork into Coil memory cache so transitions never flash placeholder!
    LaunchedEffect(playback.currentIndex, playback.queue.size) {
        if (playback.queue.isNotEmpty()) {
            ArtworkPreloader.preloadNeighbors(
                context = context,
                items = playback.queue.map { Triple(it.contentUri, it.filePath, it.albumId) },
                currentIndex = playback.currentIndex,
                nowPlayingPx = 720
            )
        }
    }

    val decay = rememberSplineBasedDecay<Float>()
    val draggableState = remember {
        AnchoredDraggableState(
            initialValue = PlayerSheetValue.COLLAPSED,
            positionalThreshold = { dist: Float -> dist * 0.30f },
            velocityThreshold = { with(density) { 120.dp.toPx() } },
            snapAnimationSpec = spring(
                dampingRatio = 0.80f,
                stiffness = 580f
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

    val collapse: () -> Unit = {
        scope.launch { draggableState.animateTo(PlayerSheetValue.COLLAPSED) }
    }
    val expand: () -> Unit = {
        scope.launch { draggableState.animateTo(PlayerSheetValue.EXPANDED) }
    }

    LaunchedEffect(expandRequestCounter) {
        if (expandRequestCounter > 0) {
            draggableState.animateTo(PlayerSheetValue.EXPANDED)
        }
    }

    LaunchedEffect(collapseRequestCounter) {
        if (collapseRequestCounter > 0) {
            draggableState.animateTo(PlayerSheetValue.COLLAPSED)
        }
    }

    val isExpandedOrDragging by remember {
        derivedStateOf { draggableState.currentValue == PlayerSheetValue.EXPANDED }
    }

    // Predictive Back scrubs the exact same continuous container progress smoothly!
    PredictiveBackHandler(enabled = isExpandedOrDragging) { backEvents: Flow<BackEventCompat> ->
        val expandedOffset = draggableState.anchors.positionOf(PlayerSheetValue.EXPANDED)
        val collapsedOffset = draggableState.anchors.positionOf(PlayerSheetValue.COLLAPSED)
        if (expandedOffset.isNaN() || collapsedOffset.isNaN()) {
            try {
                backEvents.collect { /* wait for gesture finish */ }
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val miniHeightDp = 70.dp
        val miniHeightPx = with(density) { miniHeightDp.toPx() }
        val miniBottomOffsetPx = with(density) { (bottomBarInsetDp + 6.dp).toPx() }
        val miniTopPx = (fullHeightPx - miniBottomOffsetPx - miniHeightPx).coerceAtLeast(1f)
        val miniMarginPx = with(density) { 14.dp.toPx() }
        val miniCornerPx = with(density) { 28.dp.toPx() }

        LaunchedEffect(miniTopPx) {
            draggableState.updateAnchors(
                DraggableAnchors {
                    PlayerSheetValue.COLLAPSED at miniTopPx
                    PlayerSheetValue.EXPANDED at 0f
                }
            )
        }

        // Pure read-only lambda invoked ONLY inside layout / draw phases (NO recomposition per drag frame!)
        val progressProvider: () -> Float = remember(draggableState, miniTopPx) {
            {
                val off = if (draggableState.offset.isNaN()) miniTopPx else draggableState.offset
                (1f - (off / miniTopPx)).coerceIn(0f, 1f)
            }
        }

        val miniArtShape = remember(config.shapes) { config.shapes.miniPlayerArtShape() }
        val cs = MaterialTheme.colorScheme
        val expandedActive by remember {
            derivedStateOf {
                progressProvider() > 0.01f || draggableState.targetValue == PlayerSheetValue.EXPANDED
            }
        }
        val miniInteractive by remember {
            derivedStateOf {
                progressProvider() < 0.22f && draggableState.targetValue == PlayerSheetValue.COLLAPSED
            }
        }
        val bgAnimActive by remember {
            derivedStateOf { progressProvider() > 0.50f }
        }

        // Scrim drawn strictly in draw phase
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val p = progressProvider()
                    if (p > 0.01f) {
                        drawRect(Color.Black.copy(alpha = 0.42f * p))
                    }
                }
        )

        val containerCornerShape = remember { RoundedCornerShape(28.dp) }
        val isMostlyExpanded by remember {
            derivedStateOf { progressProvider() > 0.72f }
        }
        val miniVisible by remember {
            derivedStateOf { progressProvider() < 0.28f }
        }

        // ONE continuous water-glass bubble container whose bounds, margins, specular rim, and corner radius morph seamlessly!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layout { measurable, constraints ->
                    val p = progressProvider()
                    val bubbleBulge = sin(p * Math.PI).toFloat()
                    val hPad = (lerp(miniMarginPx, 0f, p) * (1f - bubbleBulge * 0.28f)).coerceAtLeast(0f).roundToInt()
                    val top = lerp(miniTopPx, 0f, p).roundToInt()
                    val height = lerp(miniHeightPx, constraints.maxHeight.toFloat(), p).roundToInt()
                        .coerceIn(1, constraints.maxHeight)
                    val width = (constraints.maxWidth - hPad * 2).coerceAtLeast(1)
                    val placeable = measurable.measure(
                        Constraints.fixed(width, height)
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        placeable.place(x = hPad, y = top)
                    }
                }
                .graphicsLayer {
                    val p = progressProvider()
                    val bubbleArc = sin(p * Math.PI).toFloat()
                    val corner = lerp(miniCornerPx, 0f, p) + bubbleArc * 22f
                    shape = RoundedCornerShape(corner)
                    clip = true
                }
                .then(
                    if (!isMostlyExpanded) {
                        Modifier.sonoraGlass(
                            shape = containerCornerShape,
                            tintColor = cs.surfaceContainerHigh,
                            allowLens = true
                        )
                    } else {
                        Modifier.background(cs.surface)
                    }
                )
                .drawWithContent {
                    drawContent()
                    val p = progressProvider()
                    if (p in 0.03f..0.94f) {
                        // Luminous liquid water-glass bubble specular rim during transition
                        val rimAlpha = sin(p * Math.PI).toFloat() * 0.58f
                        val corner = lerp(miniCornerPx, 0f, p) + sin(p * Math.PI).toFloat() * 22f
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = rimAlpha),
                                    cs.primary.copy(alpha = rimAlpha * 0.45f),
                                    Color.White.copy(alpha = rimAlpha * 0.72f)
                                )
                            ),
                            cornerRadius = CornerRadius(corner, corner),
                            style = Stroke(width = 2.2.dp.toPx())
                        )
                    }
                }
                .drawBehind {
                    // Blend smoothly into full Now Playing surface as it expands.
                    val p = progressProvider()
                    val overlayAlpha = ((p - 0.14f) / 0.54f).coerceIn(0f, 1f)
                    if (overlayAlpha > 0f) {
                        drawRect(cs.surface.copy(alpha = overlayAlpha))
                    }
                }
                .anchoredDraggable(
                    state = draggableState,
                    orientation = Orientation.Vertical
                )
        ) {
            // Animated background layer for expanded Now Playing (strictly draw/alpha phase)
            if (expandedActive) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = ((progressProvider() - 0.10f) / 0.55f).coerceIn(0f, 1f)
                        }
                ) {
                    SonoraAnimatedBackground(
                        style = config.backgroundStyle,
                        intensity = config.backgroundIntensity,
                        speed = config.backgroundSpeed,
                        artUri = currentItem.contentUri,
                        artFilePath = currentItem.filePath,
                        artAlbumId = currentItem.albumId,
                        isPlaying = playback.isPlaying,
                        active = bgAnimActive
                    )
                }
            }

            // Expanded Now Playing content (fades/scales in continuously inside the SAME container)
            if (expandedActive) {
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

                NowPlayingDesignStage(
                    design = config.nowPlayingDesign,
                    playback = playback,
                    currentItem = currentItem,
                    forwardDirection = playback.lastTransitionForward,
                    lyricSnippet = lyricSnippet,
                    cb = callbacks,
                    metaPreview = metaPreview,
                    hasLyrics = hasLyrics || !lyricSnippet.isNullOrBlank(),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val p = progressProvider()
                            val a = ((p - 0.08f) / 0.52f).coerceIn(0f, 1f)
                            val sc = lerp(0.92f, 1f, a)
                            alpha = a
                            scaleX = sc
                            scaleY = sc
                            translationY = (1f - a) * 28f
                        }
                )

                // Ambient effects rendered ABOVE opaque Now Playing design backdrops (non-interactive!)
                if (particlesEnabled && config.backgroundStyle != BackgroundStyleId.CONSTELLATION) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                alpha = ((progressProvider() - 0.35f) / 0.55f).coerceIn(0f, 1f) * 0.85f
                            }
                    ) {
                        SonoraAmbientParticles(enabled = bgAnimActive, dotCount = 16)
                    }
                }
            }

            // Collapsed Mini Player chrome — strictly disabled the moment expansion begins so it NEVER steals Now Playing taps!
            if (miniVisible && progressProvider() < 0.22f) {
                val progressFrac by animateFloatAsState(
                    targetValue = (playback.positionMs.toFloat() / playback.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
                    animationSpec = tween(180),
                    label = "mini_prog"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(miniHeightDp)
                        .graphicsLayer {
                            val p = progressProvider()
                            alpha = (1f - p * 4.5f).coerceIn(0f, 1f)
                            translationY = -p * 18f
                        }
                        .then(
                            if (miniInteractive && progressProvider() < 0.05f) {
                                Modifier.clickable(onClick = expand)
                            } else Modifier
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
                                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                    tint = cs.onPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }

                    // Crisp attached progress line along the bottom edge of the mini player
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
        }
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
