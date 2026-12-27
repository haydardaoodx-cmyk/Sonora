package com.example.feature.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.audio.playback.SonoraShuffleMode
import com.example.core.designsystem.GestureAction
import com.example.core.designsystem.MorphingPlayPauseButton
import com.example.core.designsystem.NowPlayingLayout
import com.example.core.designsystem.SeekBarStyle
import com.example.core.designsystem.SkipKickIconButton
import com.example.core.designsystem.SonoraAnimatedBackground
import com.example.core.designsystem.SonoraShapeId
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.TrackInfoSheet
import kotlin.math.abs
import kotlin.math.sin

/**
 * Full-screen Material 3 Expressive Now Playing supporting all 12 Stage C layouts,
 * all 14 Stage D animated AGSL/Canvas backgrounds & 8 Blur/Glass styles,
 * 4 seek bar styles, remappable gestures, tappable metadata, and companion quick actions.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NowPlayingScreen(
    playback: PlaybackUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onCycleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (Int) -> Unit,
    onUndoQueue: () -> Unit,
    onStartSleepTimer: (Int, Boolean) -> Unit,
    onExtendSleepTimer: () -> Unit,
    onCancelSleepTimer: () -> Unit,
    onAccentColor: (Color?) -> Unit,
    onOpenLyrics: () -> Unit = {},
    onOpenPersonal: () -> Unit = {},
    onOpenSimilar: () -> Unit = {},
    onOpenLecture: () -> Unit = {},
    onOpenRingtone: () -> Unit = {},
    onMetadataSearch: ((String) -> Unit)? = null
) {
    BackHandler(onBack = onCollapse)
    val item = playback.currentItem ?: run { onCollapse(); return }

    val tokens = SonoraTheme.tokens
    val cfg = tokens.themeConfig
    val motion = tokens.motion
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = cfg.hapticsEnabled
    val hidden = cfg.hiddenNpElements

    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var lastHapticBucket by remember { mutableIntStateOf(-1) }
    var dragY by remember { mutableFloatStateOf(0f) }
    var dragX by remember { mutableFloatStateOf(0f) }

    fun dispatchGesture(action: GestureAction, forward: Boolean = true) {
        when (action) {
            GestureAction.NEXT_PREV -> if (forward) onNext() else onPrevious()
            GestureAction.SEEK_10 -> onSeekTo((playback.positionMs + if (forward) 10_000L else -10_000L).coerceIn(0L, playback.durationMs))
            GestureAction.COLLAPSE -> onCollapse()
            GestureAction.OPEN_QUEUE -> showQueueSheet = true
            GestureAction.OPEN_LYRICS -> onOpenLyrics()
            GestureAction.FAVORITE -> onToggleFavorite()
            GestureAction.QUICK_INFO -> showInfoSheet = true
            GestureAction.NONE -> Unit
        }
    }

    val displayedPosMs = if (isScrubbing) (scrubFraction * playback.durationMs).toLong() else playback.positionMs
    val sliderValue = if (isScrubbing) scrubFraction else {
        if (playback.durationMs > 0L) (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f) else 0f
    }

    val artScale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1.0f else 0.91f,
        animationSpec = motion.expressiveSpring(),
        label = "np_art_scale"
    )

    val inf = rememberInfiniteTransition(label = "vinyl")
    val spinDeg by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "vinyl_deg"
    )
    val activeSpin = if (playback.isPlaying && !motion.reduceMotion) spinDeg else 0f

    val shapesCfg = cfg.shapeTargets
    val resolvedArtShapeId = remember(shapesCfg.albumArt, shapesCfg.randomPerSong, item.trackId, cfg.nowPlayingLayout) {
        when (cfg.nowPlayingLayout) {
            NowPlayingLayout.VINYL, NowPlayingLayout.CIRCLE_DIAL -> SonoraShapeId.CIRCLE
            else -> SonoraShapes.resolveForTrack(shapesCfg.albumArt, shapesCfg.randomPerSong, item.trackId)
        }
    }
    val shouldSpinArt = (cfg.nowPlayingLayout == NowPlayingLayout.VINYL || shapesCfg.rotateWhilePlaying) &&
        cfg.nowPlayingLayout != NowPlayingLayout.CASSETTE &&
        cfg.nowPlayingLayout != NowPlayingLayout.POSTER_EDITORIAL &&
        resolvedArtShapeId != SonoraShapeId.SQUARE
    val artShape = remember(resolvedArtShapeId, cfg.cornerScale, cfg.nowPlayingLayout) {
        when (cfg.nowPlayingLayout) {
            NowPlayingLayout.VINYL, NowPlayingLayout.CIRCLE_DIAL -> CircleShape
            NowPlayingLayout.IMMERSIVE -> RoundedCornerShape(36.dp)
            NowPlayingLayout.MINIMAL -> RoundedCornerShape(22.dp)
            else -> SonoraShapes.shapeFor(resolvedArtShapeId, cfg.cornerScale)
        }
    }

    val artGestureModifier = Modifier
        .pointerInput(item.instanceId, cfg.gestureSwipeArt) {
            detectHorizontalDragGestures(
                onDragStart = { dragX = 0f },
                onHorizontalDrag = { _, d -> dragX += d },
                onDragEnd = {
                    if (dragX < -100f) dispatchGesture(cfg.gestureSwipeArt, forward = true)
                    else if (dragX > 100f) dispatchGesture(cfg.gestureSwipeArt, forward = false)
                    dragX = 0f
                }
            )
        }
        .pointerInput(item.instanceId, cfg.gestureDoubleTapSides, cfg.gestureLongPressArt) {
            detectTapGestures(
                onDoubleTap = { offset -> dispatchGesture(cfg.gestureDoubleTapSides, forward = offset.x > size.width / 2f) },
                onLongPress = { dispatchGesture(cfg.gestureLongPressArt) }
            )
        }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(item.instanceId, cfg.gestureSwipeDown, cfg.gestureSwipeUp) {
                detectVerticalDragGestures(
                    onDragStart = { dragY = 0f },
                    onVerticalDrag = { _, amount -> dragY += amount },
                    onDragEnd = {
                        if (dragY > 140f) dispatchGesture(cfg.gestureSwipeDown)
                        else if (dragY < -140f) dispatchGesture(cfg.gestureSwipeUp)
                        dragY = 0f
                    }
                )
            }
    ) {
        // Stage D: 14 Animated AGSL/Canvas backgrounds + 8 Blur/Glass styles
        SonoraAnimatedBackground(
            style = cfg.backgroundLayer,
            blurStyle = cfg.blurStyle,
            isPlaying = playback.isPlaying,
            blurRadiusDp = cfg.blurStrengthDp,
            tintAlpha = cfg.blurTintAlpha,
            grainAmount = cfg.blurGrain,
            canBlur = tokens.canBlur,
            reduceMotion = motion.reduceMotion,
            animationSpeed = cfg.animationSpeed,
            primary = MaterialTheme.colorScheme.primary,
            secondary = MaterialTheme.colorScheme.secondary,
            tertiary = MaterialTheme.colorScheme.tertiary,
            background = MaterialTheme.colorScheme.background,
            underlay = {
                SonoraArtwork(
                    contentUri = item.contentUri,
                    filePath = item.filePath,
                    albumId = item.albumId,
                    contentDescription = null,
                    shape = RoundedCornerShape(0.dp),
                    iconSize = 0.dp,
                    maxDecodePx = 160,
                    onAccentColor = onAccentColor,
                    modifier = Modifier.fillMaxSize()
                )
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 24.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onCollapse, modifier = Modifier.testTag("np_collapse_button")) {
                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = stringResource(R.string.np_collapse), modifier = Modifier.size(30.dp))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "${cfg.nowPlayingLayout.label.uppercase()} · ${stringResource(R.string.np_now_playing).uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (playback.sleepTimer.isActive) {
                        Text(
                            text = if (playback.sleepTimer.waitingForTrackEnd) stringResource(R.string.np_sleep_waiting)
                            else "⏱ ${playback.sleepTimer.formattedRemaining()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                IconButton(onClick = { showInfoSheet = true }, modifier = Modifier.testTag("np_info_button")) {
                    Icon(Icons.Rounded.Info, contentDescription = stringResource(R.string.menu_info))
                }
            }

            Spacer(Modifier.height(8.dp))

            // Main body dispatched across all 12 distinct layouts
            Box(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    NowPlayingLayoutBody(
                        layout = cfg.nowPlayingLayout,
                        item = item,
                        playback = playback,
                        artShape = artShape,
                        artScale = artScale,
                        activeSpin = activeSpin,
                        shouldSpinArt = shouldSpinArt,
                        sliderValue = sliderValue,
                        displayedPosMs = displayedPosMs,
                        hidden = hidden,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        artGestureModifier = artGestureModifier,
                        onToggleFavorite = onToggleFavorite,
                        onOpenLyrics = onOpenLyrics,
                        onOpenQueue = { showQueueSheet = true },
                        onSelectQueueIndex = onSelectQueueIndex,
                        onSeekTo = onSeekTo,
                        onMetadataClick = onMetadataSearch?.let { handler ->
                            { query: String ->
                                onCollapse()
                                handler(query)
                            }
                        },
                        seekBarContent = {
                            StyledSeekBar(
                                style = cfg.seekBarStyle,
                                progress = sliderValue,
                                isPlaying = playback.isPlaying,
                                accent = MaterialTheme.colorScheme.primary,
                                trackBg = MaterialTheme.colorScheme.surfaceContainerHighest,
                                onScrubChange = { frac ->
                                    isScrubbing = true
                                    scrubFraction = frac
                                    val bucket = (frac * 20).toInt()
                                    if (bucket != lastHapticBucket) {
                                        lastHapticBucket = bucket
                                        if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onScrubEnd = {
                                    isScrubbing = false
                                    lastHapticBucket = -1
                                    onSeekTo((scrubFraction * playback.durationMs).toLong())
                                }
                            )
                        },
                        transportContent = {
                            val sideBtnShape = remember(cfg.shapeTargets.playerButtons, cfg.cornerScale) {
                                SonoraShapes.shapeFor(cfg.shapeTargets.playerButtons, cfg.cornerScale)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                IconButton(onClick = onCycleShuffle, modifier = Modifier.testTag("np_shuffle_button")) {
                                    Icon(
                                        Icons.Rounded.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = if (playback.shuffleMode != SonoraShuffleMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = sideBtnShape) {
                                    SkipKickIconButton(
                                        isNext = false,
                                        onClick = onPrevious,
                                        size = 56.dp,
                                        iconSize = 32.dp,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.testTag("np_prev_button")
                                    )
                                }
                                MorphingPlayPauseButton(
                                    isPlaying = playback.isPlaying,
                                    size = 82.dp,
                                    iconSize = 40.dp,
                                    baseShape = cfg.shapeTargets.playButton,
                                    playingShape = SonoraShapeId.CIRCLE,
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    onClick = onTogglePlayPause,
                                    modifier = Modifier.testTag("np_play_pause_button")
                                )
                                Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = sideBtnShape) {
                                    SkipKickIconButton(
                                        isNext = true,
                                        onClick = onNext,
                                        size = 56.dp,
                                        iconSize = 32.dp,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.testTag("np_next_button")
                                    )
                                }
                                IconButton(onClick = onCycleRepeat, modifier = Modifier.testTag("np_repeat_button")) {
                                    Icon(
                                        if (playback.repeatMode == SonoraRepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                        contentDescription = "Repeat",
                                        tint = if (playback.repeatMode != SonoraRepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        },
                        onTogglePlayPause = onTogglePlayPause,
                        onNext = onNext,
                        onPrevious = onPrevious
                    )
                }
            }

            // Utility & Companion row
            if ("utility_row" !in hidden) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onOpenLyrics, modifier = Modifier.testTag("np_lyrics_button")) {
                        Icon(Icons.Rounded.Lyrics, contentDescription = "Lyrics", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onOpenPersonal, modifier = Modifier.testTag("np_personal_button")) {
                        Icon(Icons.Rounded.Style, contentDescription = "Rate, tags & notes", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onOpenSimilar, modifier = Modifier.testTag("np_similar_button")) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "Play similar", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onOpenLecture, modifier = Modifier.testTag("np_lecture_button")) {
                        Icon(Icons.Rounded.Bookmark, contentDescription = "Lecture bookmarks", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onOpenRingtone, modifier = Modifier.testTag("np_ringtone_button")) {
                        Icon(Icons.Rounded.ContentCut, contentDescription = "Ringtone cutter", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { showSleepSheet = true }, modifier = Modifier.testTag("np_sleep_button")) {
                        Icon(Icons.Rounded.Bedtime, contentDescription = "Sleep timer", tint = if (playback.sleepTimer.isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { showQueueSheet = true }, modifier = Modifier.testTag("np_queue_button")) {
                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Queue", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    if (showQueueSheet) {
        QueueSheet(playback.queue, playback.currentIndex, playback.canUndoQueue, onSelectQueueIndex, onMoveQueueItem, onRemoveQueueItem, onUndoQueue) { showQueueSheet = false }
    }
    if (showSleepSheet) {
        SleepTimerSheet(playback.sleepTimer, onStartSleepTimer, onExtendSleepTimer, onCancelSleepTimer) { showSleepSheet = false }
    }
    if (showInfoSheet) {
        TrackInfoSheet(
            track = item.toTrackEntityPlaceholder(),
            onMetadataClick = onMetadataSearch?.let { handler ->
                { query: String ->
                    showInfoSheet = false
                    onCollapse()
                    handler(query)
                }
            },
            onDismiss = { showInfoSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun StyledSeekBar(
    style: SeekBarStyle,
    progress: Float,
    isPlaying: Boolean,
    accent: Color,
    trackBg: Color,
    onScrubChange: (Float) -> Unit,
    onScrubEnd: () -> Unit
) {
    Box(modifier = Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
        if (style == SeekBarStyle.WAVY) {
            LinearWavyProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = accent,
                trackColor = trackBg,
                amplitude = { if (isPlaying) 1f else 0f },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
                val w = size.width
                val h = size.height
                val midY = h / 2f
                val activeX = w * progress.coerceIn(0f, 1f)
                when (style) {
                    SeekBarStyle.WAVEFORM -> {
                        val bars = 40
                        val barW = (w / bars) * 0.6f
                        for (i in 0 until bars) {
                            val bx = i * (w / bars)
                            val pseudoH = (0.3f + 0.7f * abs(sin(i * 1.7f))) * h * 0.8f
                            drawRoundRect(
                                color = if (bx <= activeX) accent else trackBg,
                                topLeft = Offset(bx, midY - pseudoH / 2f),
                                size = Size(barW, pseudoH),
                                cornerRadius = CornerRadius(3f, 3f)
                            )
                        }
                    }
                    SeekBarStyle.PILL -> {
                        drawRoundRect(trackBg, Offset(0f, midY - 7f), Size(w, 14f), CornerRadius(7f, 7f))
                        drawRoundRect(accent, Offset(0f, midY - 7f), Size(activeX.coerceAtLeast(10f), 14f), CornerRadius(7f, 7f))
                    }
                    else -> {
                        drawLine(trackBg, Offset(0f, midY), Offset(w, midY), strokeWidth = 3f, cap = StrokeCap.Round)
                        drawLine(accent, Offset(0f, midY), Offset(activeX, midY), strokeWidth = 4f, cap = StrokeCap.Round)
                    }
                }
                drawCircle(accent, radius = 9f, center = Offset(activeX, midY))
            }
        }
        Slider(
            value = progress,
            onValueChange = onScrubChange,
            onValueChangeFinished = onScrubEnd,
            modifier = Modifier.fillMaxWidth().testTag("np_seek_slider"),
            colors = SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent
            )
        )
    }
}
