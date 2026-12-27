package com.example.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.audio.playback.SonoraShuffleMode
import com.example.core.designsystem.MorphPolygonShape
import com.example.core.designsystem.SonoraAmbientParticles
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.sonoraHazeSurface
import com.example.core.library.sorting.ListSortOption
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.formatDuration
import com.example.core.ui.squishyPress
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Unified real-time finger-tracking Mini Player ↔ Now Playing surface.
 * A single 0f..1f progress drives container geometry, corner radius, Haze -> gradient background,
 * artwork shape morphing, and control crossfade smoothly in both directions.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SonoraPlayerOverlay(
    playback: PlaybackUiState,
    particlesEnabled: Boolean,
    bottomBarInsetDp: androidx.compose.ui.unit.Dp,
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
    modifier: Modifier = Modifier
) {
    val currentItem = playback.currentItem ?: return
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val motion = SonoraTheme.tokens.motion
    val haptic = LocalHapticFeedback.current

    val progress = remember { Animatable(0f) }
    val isExpanded by remember { derivedStateOf { progress.value > 0.5f } }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }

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
        val fullWidthPx = constraints.maxWidth.toFloat()
        val fullHeightPx = constraints.maxHeight.toFloat()
        val dragSpanPx = (fullHeightPx - with(density) { 180.dp.toPx() }).coerceAtLeast(180f)

        val p = progress.value.coerceIn(0f, 1f)
        val miniHeight = 68.dp
        val miniHorizontalMargin = 16.dp
        val miniBottomOffset = bottomBarInsetDp + 8.dp
        val miniTopPx = fullHeightPx - with(density) { (miniBottomOffset + miniHeight).toPx() }

        val topPx = miniTopPx * (1f - p)
        val horizontalMargin = lerp(miniHorizontalMargin, 0.dp, p)
        val containerHeightDp = lerp(miniHeight, maxHeight, p)
        val containerCorner = lerp(34.dp, 0.dp, p)

        val miniSurfaceTint = MaterialTheme.colorScheme.surfaceContainerHigh
        val fullTopColor = MaterialTheme.colorScheme.primaryContainer
        val fullBottomColor = MaterialTheme.colorScheme.surface
        val currentBgBottom = lerp(miniSurfaceTint.copy(alpha = 0f), fullBottomColor, p)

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
                    scope.launch {
                        progress.animateTo(target, motion.expressiveSpring())
                    }
                },
                onDragCancel = {
                    val target = if (progress.value >= 0.5f) 1f else 0f
                    scope.launch { progress.animateTo(target, motion.expressiveSpring()) }
                },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    velocityTracker.addPosition(change.uptimeMillis, change.position)
                    val delta = -dragAmount / dragSpanPx
                    scope.launch {
                        progress.snapTo((progress.value + delta).coerceIn(0f, 1f))
                    }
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

        Surface(
            shape = RoundedCornerShape(containerCorner),
            color = Color.Transparent,
            shadowElevation = if (p < 0.95f) 10.dp else 0.dp,
            modifier = Modifier
                .offset { IntOffset(0, topPx.roundToInt()) }
                .padding(horizontal = horizontalMargin)
                .fillMaxWidth()
                .height(containerHeightDp)
                .clip(RoundedCornerShape(containerCorner))
                .sonoraHazeSurface(
                    blurRadius = 24.dp,
                    tintColor = miniSurfaceTint,
                    tintAlpha = 0.72f,
                    fallbackColor = miniSurfaceTint,
                    enabled = p < 0.92f
                )
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            fullTopColor.copy(alpha = p),
                            currentBgBottom
                        )
                    )
                )
                .then(dragModifier)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Sparse ambient particles on expanded Now Playing
                if (p > 0.25f) {
                    SonoraAmbientParticles(
                        enabled = particlesEnabled,
                        modifier = Modifier.alpha(((p - 0.25f) / 0.75f).coerceIn(0f, 1f)),
                        dotCount = 16
                    )
                }

                // Collapsed Mini Player row (fades smoothly as user drags up)
                val miniAlpha = (1f - p * 2.2f).coerceIn(0f, 1f)
                if (miniAlpha > 0.01f) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(miniHeight)
                            .alpha(miniAlpha)
                            .clickable(enabled = p < 0.3f, onClick = expand)
                            .padding(start = 10.dp, end = 8.dp)
                            .testTag("mini_player_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SonoraArtwork(
                            contentUri = currentItem.contentUri,
                            filePath = currentItem.filePath,
                            albumId = currentItem.albumId,
                            contentDescription = currentItem.title,
                            shape = SonoraExpressiveShapes.Cookie6Shape,
                            iconSize = 20.dp,
                            maxDecodePx = 160,
                            onAccentColor = onAccentColor,
                            modifier = Modifier.size(48.dp)
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = currentItem.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentItem.artist.ifBlank { "Unknown artist" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val miniPlayInteraction = remember { MutableInteractionSource() }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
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
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                    }
                }

                // Expanded Full-Screen Now Playing
                val fullAlpha = ((p - 0.15f) / 0.85f).coerceIn(0f, 1f)
                if (fullAlpha > 0.01f) {
                    val queue = playback.queue
                    val pagerState = rememberPagerState(
                        initialPage = playback.currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0)),
                        pageCount = { queue.size.coerceAtLeast(1) }
                    )

                    // Sync pager when playback index changes externally
                    LaunchedEffect(playback.currentIndex, queue.size) {
                        val safeTarget = playback.currentIndex.coerceIn(0, (queue.size - 1).coerceAtLeast(0))
                        if (pagerState.currentPage != safeTarget && !pagerState.isScrollInProgress) {
                            pagerState.animateScrollToPage(safeTarget)
                        }
                    }
                    // Switch track when user finishes swiping artwork
                    LaunchedEffect(pagerState.settledPage) {
                        if (queue.isNotEmpty() && pagerState.settledPage != playback.currentIndex) {
                            onSelectQueueIndex(pagerState.settledPage)
                        }
                    }

                    val morphTarget = remember(currentItem.trackId, playback.currentIndex) {
                        SonoraExpressiveShapes.polygonForTrackSeed(currentItem.trackId + playback.currentIndex)
                    }
                    val trackShape = remember(morphTarget, p) {
                        val morph = androidx.graphics.shapes.Morph(SonoraExpressiveShapes.cookie6, morphTarget)
                        MorphPolygonShape(morph, progress = p)
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .alpha(fullAlpha)
                            .padding(horizontal = 24.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Top bar with handle & collapse button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = collapse,
                                modifier = Modifier.testTag("np_collapse_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Collapse player",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Text(
                                text = "Now playing",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Box {
                                IconButton(
                                    onClick = { showMoreMenu = true },
                                    modifier = Modifier.testTag("np_more_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreHoriz,
                                        contentDescription = "More options",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                DropdownMenu(
                                    expanded = showMoreMenu,
                                    onDismissRequest = { showMoreMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Sleep timer") },
                                        onClick = { showMoreMenu = false; collapse(); onOpenSleepTimer() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Audio engine & EQ") },
                                        onClick = { showMoreMenu = false; collapse(); onOpenAudioEngine() }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Locate file") },
                                        onClick = { showMoreMenu = false; onLocateFile(currentItem) }
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.weight(0.6f))

                        // Horizontal swipeable artwork pager
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            pageSpacing = 24.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                        ) { page ->
                            val item = queue.getOrNull(page) ?: currentItem
                            val pageScale by animateFloatAsState(
                                targetValue = if (page == pagerState.currentPage) 1f else 0.86f,
                                animationSpec = motion.expressiveSpring(),
                                label = "art_page_scale"
                            )
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                SonoraArtwork(
                                    contentUri = item.contentUri,
                                    filePath = item.filePath,
                                    albumId = item.albumId,
                                    contentDescription = item.title,
                                    shape = trackShape,
                                    iconSize = 72.dp,
                                    maxDecodePx = 640,
                                    modifier = Modifier
                                        .size(276.dp)
                                        .graphicsLayer {
                                            scaleX = pageScale
                                            scaleY = pageScale
                                        }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.weight(0.6f))

                        // Centered bold title & artist
                        Text(
                            text = currentItem.title,
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = currentItem.artist.ifBlank { "Unknown artist" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Spacer(modifier = Modifier.height(24.dp))

                        // Seek bar + times
                        var isSeeking by remember { mutableStateOf(false) }
                        var seekFraction by remember { mutableFloatStateOf(0f) }
                        val dur = playback.durationMs.coerceAtLeast(1L)
                        val displayFrac = if (isSeeking) seekFraction else (playback.positionMs.toFloat() / dur).coerceIn(0f, 1f)

                        Slider(
                            value = displayFrac,
                            onValueChange = {
                                isSeeking = true
                                seekFraction = it
                            },
                            onValueChangeFinished = {
                                onSeekTo((seekFraction * dur).toLong())
                                isSeeking = false
                            },
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatDuration(if (isSeeking) (seekFraction * dur).toLong() else playback.positionMs),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatDuration(playback.durationMs),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        // Scalloped Prev / Wide Pill Play-Pause with text label / Scalloped Next
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)
                        ) {
                            val prevInteraction = remember { MutableInteractionSource() }
                            Surface(
                                shape = SonoraExpressiveShapes.Cookie7Shape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onPrevious()
                                },
                                interactionSource = prevInteraction,
                                modifier = Modifier
                                    .size(64.dp)
                                    .squishyPress(prevInteraction, pressedScale = 0.88f)
                                    .testTag("np_prev_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipPrevious,
                                        contentDescription = "Previous track",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }

                            val playInteraction = remember { MutableInteractionSource() }
                            val playPressed by playInteraction.collectIsPressedAsState()
                            val playCorner by animateDpAsState(
                                targetValue = when {
                                    playPressed -> 22.dp
                                    playback.isPlaying -> 28.dp
                                    else -> 40.dp
                                },
                                animationSpec = motion.expressiveSpring(),
                                label = "play_pill_corner"
                            )
                            val playBg by animateColorAsState(
                                targetValue = if (playback.isPlaying) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.primary,
                                animationSpec = motion.snappySpring(),
                                label = "play_pill_bg"
                            )
                            Surface(
                                shape = RoundedCornerShape(playCorner),
                                color = playBg,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onTogglePlayPause()
                                },
                                interactionSource = playInteraction,
                                modifier = Modifier
                                    .height(72.dp)
                                    .weight(1f)
                                    .squishyPress(playInteraction, pressedScale = 0.94f)
                                    .testTag("np_play_pause_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                                ) {
                                    Icon(
                                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                    Text(
                                        text = if (playback.isPlaying) "Pause" else "Play",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }

                            val nextInteraction = remember { MutableInteractionSource() }
                            Surface(
                                shape = SonoraExpressiveShapes.Cookie7Shape,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNext()
                                },
                                interactionSource = nextInteraction,
                                modifier = Modifier
                                    .size(64.dp)
                                    .squishyPress(nextInteraction, pressedScale = 0.88f)
                                    .testTag("np_next_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = "Next track",
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Shuffle & Repeat compact row
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val shuffleActive = playback.shuffleMode != SonoraShuffleMode.OFF
                            Surface(
                                shape = CircleShape,
                                color = if (shuffleActive) MaterialTheme.colorScheme.tertiaryContainer else Color.Transparent,
                                onClick = onCycleShuffle,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle: ${playback.shuffleMode.label}",
                                        tint = if (shuffleActive) MaterialTheme.colorScheme.onTertiaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            val repeatActive = playback.repeatMode != SonoraRepeatMode.OFF
                            Surface(
                                shape = CircleShape,
                                color = if (repeatActive) MaterialTheme.colorScheme.tertiaryContainer else Color.Transparent,
                                onClick = onCycleRepeat,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (playback.repeatMode == SonoraRepeatMode.ONE) {
                                            Icons.Rounded.RepeatOne
                                        } else Icons.Rounded.Repeat,
                                        contentDescription = "Repeat: ${playback.repeatMode.label}",
                                        tint = if (repeatActive) MaterialTheme.colorScheme.onTertiaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Connected action button group: lyrics, like, locate file, queue, more
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val actions: List<Triple<ImageVector, String, () -> Unit>> = listOf(
                                Triple(Icons.Rounded.Lyrics, "Lyrics") { collapse(); onOpenLyrics() },
                                Triple(
                                    if (playback.isCurrentFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    "Like",
                                    onToggleFavorite
                                ),
                                Triple(Icons.Rounded.FolderOpen, "Locate") { onLocateFile(currentItem) },
                                Triple(Icons.Rounded.QueueMusic, "Queue") { showQueueSheet = true },
                                Triple(Icons.Rounded.MoreHoriz, "More") { showMoreMenu = true }
                            )
                            actions.forEachIndexed { idx, (icon, label, action) ->
                                val interaction = remember { MutableInteractionSource() }
                                val isLikedSlot = idx == 1 && playback.isCurrentFavorite
                                val shape = RoundedCornerShape(
                                    topStart = if (idx == 0) 24.dp else 8.dp,
                                    bottomStart = if (idx == 0) 24.dp else 8.dp,
                                    topEnd = if (idx == actions.lastIndex) 24.dp else 8.dp,
                                    bottomEnd = if (idx == actions.lastIndex) 24.dp else 8.dp
                                )
                                Surface(
                                    shape = shape,
                                    color = if (isLikedSlot) MaterialTheme.colorScheme.errorContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    onClick = action,
                                    interactionSource = interaction,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(52.dp)
                                        .squishyPress(interaction, pressedScale = 0.90f)
                                        .testTag("np_group_$label")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = label,
                                            tint = if (isLikedSlot) MaterialTheme.colorScheme.onErrorContainer
                                            else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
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
}
