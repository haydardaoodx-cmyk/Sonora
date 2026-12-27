package com.example.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.designsystem.BackgroundStyleId
import com.example.core.designsystem.SonoraAmbientParticles
import com.example.core.designsystem.SonoraAnimatedBackground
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
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.squishyPress
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Unified zero-halo finger-tracking Mini Player ↔ 10-Design Now Playing overlay.
 * - Mini player uses [sonoraGlass] with strict shape clipping, 1dp light edge highlight,
 *   and an attached playback progress line along the bottom edge.
 * - Expanded player hosts the chosen [BackgroundStyleId], [NowPlayingDesignId],
 *   [TrackTransitionId], Track Stats popup, Repeat Mode sheet, Organize sheet, and TagLib Song Info.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SonoraPlayerOverlay(
    playback: PlaybackUiState,
    particlesEnabled: Boolean,
    bottomBarInsetDp: Dp,
    expandRequestCounter: Int,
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
    // Optional upgraded hooks (wired in MainActivity / SonoraViewModel)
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
    onOpenMood: (String) -> Unit = {}
) {
    val currentItem = playback.currentItem ?: return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val tokens = SonoraTheme.tokens
    val motion = tokens.motion
    val config = tokens.themeConfig

    val progress = remember { Animatable(0f) }
    val isExpanded by remember { derivedStateOf { progress.value > 0.5f } }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showStatsPopup by remember { mutableStateOf(false) }
    var showRepeatSheet by remember { mutableStateOf(false) }
    var showOrganizeSheet by remember { mutableStateOf(false) }
    var showSongInfoSheet by remember { mutableStateOf(false) }

    var lastIndex by remember { mutableIntStateOf(playback.currentIndex) }
    var forwardDirection by remember { mutableStateOf(true) }
    LaunchedEffect(playback.currentIndex) {
        if (playback.currentIndex != lastIndex) {
            forwardDirection = playback.currentIndex >= lastIndex
            lastIndex = playback.currentIndex
        }
    }

    LaunchedEffect(expandRequestCounter) {
        if (expandRequestCounter > 0) {
            progress.animateTo(1f, motion.expressiveSpring())
        }
    }

    BackHandler(enabled = isExpanded) {
        scope.launch { progress.animateTo(0f, motion.expressiveSpring()) }
    }

    val collapse: () -> Unit = {
        scope.launch { progress.animateTo(0f, motion.expressiveSpring()) }
    }
    val expand: () -> Unit = {
        scope.launch { progress.animateTo(1f, motion.expressiveSpring()) }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val fullHeightPx = constraints.maxHeight.toFloat()
        val dragSpanPx = (fullHeightPx - with(density) { 180.dp.toPx() }).coerceAtLeast(180f)

        val p = progress.value.coerceIn(0f, 1f)
        val miniHeight = 70.dp
        val miniHorizontalMargin = 14.dp
        // Attached cleanly just above the floating bottom bar
        val miniBottomOffset = bottomBarInsetDp + 6.dp
        val miniTopPx = fullHeightPx - with(density) { (miniBottomOffset + miniHeight).toPx() }

        val topPx = miniTopPx * (1f - p)
        val horizontalMargin = lerp(miniHorizontalMargin, 0.dp, p)
        val containerHeightDp = lerp(miniHeight, maxHeight, p)
        val containerCorner = lerp(28.dp, 0.dp, p)
        val containerShape = RoundedCornerShape(containerCorner)
        val miniArtShape = remember(config.shapes) { config.shapes.miniPlayerArtShape() }

        val cs = MaterialTheme.colorScheme
        val velocityTracker = remember { VelocityTracker() }

        val dragModifier = Modifier.pointerInput(dragSpanPx) {
            detectVerticalDragGestures(
                onDragStart = { velocityTracker.resetTracking() },
                onDragEnd = {
                    val vy = velocityTracker.calculateVelocity().y
                    val target = when {
                        vy < -650f -> 1f
                        vy > 650f -> 0f
                        progress.value >= 0.45f -> 1f
                        else -> 0f
                    }
                    scope.launch { progress.animateTo(target, motion.expressiveSpring()) }
                },
                onDragCancel = {
                    val target = if (progress.value >= 0.5f) 1f else 0f
                    scope.launch { progress.animateTo(target, motion.expressiveSpring()) }
                },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    val delta = -dragAmount / dragSpanPx
                    scope.launch { progress.snapTo((progress.value + delta).coerceIn(0f, 1f)) }
                }
            )
        }

        // Scrim behind expanding player
        if (p > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.36f * p))
            )
        }

        // Zero shadow/halo container — strictly clipped & edged with 1dp light highlight when collapsed
        Box(
            modifier = Modifier
                .offset { IntOffset(0, topPx.roundToInt()) }
                .padding(horizontal = horizontalMargin)
                .fillMaxWidth()
                .height(containerHeightDp)
                .then(
                    if (p < 0.90f) {
                        Modifier.sonoraGlass(
                            shape = containerShape,
                            tintColor = cs.surfaceContainerHigh
                        )
                    } else {
                        Modifier.clip(containerShape).background(cs.surface)
                    }
                )
                .then(dragModifier)
        ) {
            // Animated background layer for expanded Now Playing (auto-paused when collapsed!)
            if (p > 0.12f) {
                Box(modifier = Modifier.fillMaxSize().alpha(((p - 0.12f) / 0.6f).coerceIn(0f, 1f))) {
                    SonoraAnimatedBackground(
                        style = config.backgroundStyle,
                        intensity = config.backgroundIntensity,
                        speed = config.backgroundSpeed,
                        artUri = currentItem.contentUri,
                        artFilePath = currentItem.filePath,
                        artAlbumId = currentItem.albumId,
                        isPlaying = playback.isPlaying,
                        active = p > 0.35f
                    )
                    if (particlesEnabled && config.backgroundStyle != BackgroundStyleId.CONSTELLATION) {
                        SonoraAmbientParticles(enabled = true, dotCount = 14)
                    }
                }
            }

            // Collapsed Mini Player + attached progress line
            val miniAlpha = (1f - p * 2.2f).coerceIn(0f, 1f)
            if (miniAlpha > 0.01f) {
                val progressFrac by animateFloatAsState(
                    targetValue = (playback.positionMs.toFloat() / playback.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
                    label = "mini_prog"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(miniHeight)
                        .alpha(miniAlpha)
                        .clickable(enabled = p < 0.3f, onClick = expand)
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
                            maxDecodePx = 160,
                            onAccentColor = onAccentColor,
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
                                .background(
                                    Brush.horizontalGradient(listOf(cs.primary, cs.tertiary))
                                )
                        )
                    }
                }
            }

            // Expanded Now Playing hosting the selected 1-of-10 design
            val fullAlpha = ((p - 0.18f) / 0.82f).coerceIn(0f, 1f)
            if (fullAlpha > 0.01f) {
                val callbacks = NowPlayingCallbacks(
                    onCollapse = collapse,
                    onTogglePlayPause = onTogglePlayPause,
                    onNext = {
                        forwardDirection = true
                        onNext()
                    },
                    onPrevious = {
                        forwardDirection = false
                        onPrevious()
                    },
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
                    onOpenArtist = { artist -> collapse(); onOpenArtist(artist) },
                    onOpenAlbum = { album -> collapse(); onOpenAlbum(album) }
                )

                NowPlayingDesignStage(
                    design = config.nowPlayingDesign,
                    playback = playback,
                    currentItem = currentItem,
                    forwardDirection = forwardDirection,
                    lyricSnippet = lyricSnippet,
                    cb = callbacks,
                    modifier = Modifier.fillMaxSize().alpha(fullAlpha)
                )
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
                if (mode != SonoraRepeatMode.REPEAT_N) showRepeatSheet = false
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
            onSeekTo = onSeekTo,
            onToggleTag = onToggleTag,
            onCreateTag = onCreateTag,
            onToggleMood = onToggleMood,
            onAddNote = onAddNote,
            onDeleteNote = onDeleteNote,
            onSetLoopA = onSetLoopA,
            onSetLoopB = onSetLoopB,
            onClearLoop = onClearLoop,
            onOpenSleepTimer = { collapse(); onOpenSleepTimer() },
            onOpenBackup = { collapse(); onOpenBackup() },
            onDismiss = { showOrganizeSheet = false }
        )
    }

    if (showSongInfoSheet) {
        val moodNames = remember(allMoods, assignedMoodIds) {
            allMoods.filter { it.id in assignedMoodIds }.map { it.name }
        }
        SongInfoTagLibSheet(
            item = currentItem,
            genre = trackGenre,
            composer = trackComposer,
            assignedMoodNames = moodNames,
            onOpenArtist = { collapse(); onOpenArtist(it) },
            onOpenAlbum = { collapse(); onOpenAlbum(it) },
            onOpenYear = { collapse(); onOpenYear(it) },
            onOpenGenre = { collapse(); onOpenGenre(it) },
            onOpenComposer = { collapse(); onOpenComposer(it) },
            onOpenMood = { collapse(); onOpenMood(it) },
            onDismiss = { showSongInfoSheet = false }
        )
    }
}
