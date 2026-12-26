package com.example.feature.player

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.audio.playback.SonoraShuffleMode
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import com.example.core.designsystem.FavoriteBurstButton
import com.example.core.designsystem.GestureAction
import com.example.core.designsystem.MorphingPlayPauseButton
import com.example.core.designsystem.NowPlayingLayout
import com.example.core.designsystem.SeekBarStyle
import com.example.core.designsystem.SkipKickIconButton
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.SonoraShapeId
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.VisualizerMode
import com.example.core.ui.FormatUtils
import com.example.core.ui.QualityBadge
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.TrackInfoSheet
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Full-screen Material 3 Expressive Now Playing supporting all 6 layouts
 * (Classic, Immersive, Vinyl, Cassette, Minimal, Lyrics-first), 4 seek bar styles,
 * remappable gestures, embedded FFT visualizer, and companion quick actions.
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
    onOpenRingtone: () -> Unit = {}
) {
    BackHandler(onBack = onCollapse)
    val item = playback.currentItem ?: run { onCollapse(); return }

    val cfg = SonoraTheme.tokens.themeConfig
    val motion = SonoraTheme.tokens.motion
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
    var favBurst by remember { mutableStateOf(false) }

    LaunchedEffect(favBurst) { if (favBurst) { delay(180); favBurst = false } }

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
        targetValue = if (playback.isPlaying) 1.0f else 0.90f,
        animationSpec = motion.expressiveSpring(),
        label = "np_art_scale"
    )
    val favScale by animateFloatAsState(
        targetValue = if (favBurst) 1.32f else 1.0f,
        animationSpec = motion.expressiveSpring(),
        label = "np_fav_scale"
    )
    val playCorner by animateDpAsState(
        targetValue = if (playback.isPlaying) 24.dp else 44.dp,
        animationSpec = motion.expressiveSpring(),
        label = "np_play_corner"
    )
    val glowColor by animateColorAsState(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), label = "np_glow")

    val inf = rememberInfiniteTransition(label = "vinyl")
    val spinDeg by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "vinyl_deg"
    )
    val activeSpin = if (playback.isPlaying && !motion.reduceMotion) spinDeg else 0f

    with(sharedTransitionScope) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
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
            val bgModifier = if (SonoraTheme.tokens.canBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.fillMaxSize().blur((cfg.blurStrengthDp * 2f).dp)
            } else Modifier.fillMaxSize()

            Box(modifier = bgModifier) {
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
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.background.copy(alpha = cfg.blurTintAlpha),
                                glowColor,
                                MaterialTheme.colorScheme.background.copy(alpha = 0.96f)
                            )
                        )
                    )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .widthIn(max = 560.dp)
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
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
                            text = if (cfg.nowPlayingLayout == NowPlayingLayout.LYRICS_FIRST) "LYRICS MODE" else stringResource(R.string.np_now_playing).uppercase(),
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

                Spacer(Modifier.height(10.dp))

                // Hero area adapting to all layouts + expressive shape targets & optional slow spin
                val shapesCfg = cfg.shapeTargets
                val resolvedArtShapeId = remember(shapesCfg.albumArt, shapesCfg.randomPerSong, item.trackId, cfg.nowPlayingLayout) {
                    when (cfg.nowPlayingLayout) {
                        NowPlayingLayout.VINYL -> SonoraShapeId.CIRCLE
                        else -> SonoraShapes.resolveForTrack(shapesCfg.albumArt, shapesCfg.randomPerSong, item.trackId)
                    }
                }
                val shouldSpinArt = (cfg.nowPlayingLayout == NowPlayingLayout.VINYL || shapesCfg.rotateWhilePlaying) &&
                    cfg.nowPlayingLayout != NowPlayingLayout.CASSETTE &&
                    resolvedArtShapeId != SonoraShapeId.SQUARE
                val artShape = remember(resolvedArtShapeId, cfg.cornerScale, cfg.nowPlayingLayout) {
                    when (cfg.nowPlayingLayout) {
                        NowPlayingLayout.VINYL -> CircleShape
                        NowPlayingLayout.IMMERSIVE -> RoundedCornerShape(36.dp)
                        NowPlayingLayout.MINIMAL -> RoundedCornerShape(22.dp)
                        else -> SonoraShapes.shapeFor(resolvedArtShapeId, cfg.cornerScale)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth(if (cfg.nowPlayingLayout == NowPlayingLayout.MINIMAL) 0.68f else 0.94f)
                        .aspectRatio(if (cfg.nowPlayingLayout == NowPlayingLayout.CASSETTE) 1.45f else 1f)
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
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (cfg.visualizerMode == VisualizerMode.GLOW && "visualizer" !in hidden) {
                        SonoraVisualizer(VisualizerMode.GLOW, cfg.visualizerSensitivity, playback.isPlaying)
                    }
                    Surface(
                        shape = artShape,
                        shadowElevation = if (playback.isPlaying) 18.dp else 6.dp,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxSize().scale(artScale).rotate(if (shouldSpinArt) activeSpin * 0.2f else 0f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            SonoraArtwork(
                                contentUri = item.contentUri,
                                filePath = item.filePath,
                                albumId = item.albumId,
                                contentDescription = item.album.ifBlank { item.title },
                                shape = artShape,
                                iconSize = 84.dp,
                                maxDecodePx = 720,
                                modifier = Modifier.fillMaxSize().sharedElement(
                                    sharedContentState = rememberSharedContentState(key = "artwork_${item.instanceId}"),
                                    animatedVisibilityScope = animatedVisibilityScope
                                )
                            )
                            if (cfg.nowPlayingLayout == NowPlayingLayout.VINYL) {
                                Box(Modifier.size(46.dp).clip(CircleShape).background(MaterialTheme.colorScheme.background))
                            }
                            if (cfg.nowPlayingLayout == NowPlayingLayout.CASSETTE) {
                                Row(horizontalArrangement = Arrangement.spacedBy(32.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f)).rotate(activeSpin))
                                    Box(Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.65f)).rotate(activeSpin))
                                }
                            }
                            if (cfg.nowPlayingLayout == NowPlayingLayout.LYRICS_FIRST) {
                                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable { onOpenLyrics() }, contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.Lyrics, null, tint = Color.White, modifier = Modifier.size(36.dp))
                                        Text("Tap for synced lyrics", style = MaterialTheme.typography.labelMedium, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }

                // Embedded FFT Visualizer strip
                if (cfg.visualizerMode != VisualizerMode.OFF && cfg.visualizerMode != VisualizerMode.GLOW && "visualizer" !in hidden) {
                    Box(Modifier.fillMaxWidth().height(42.dp).padding(top = 6.dp)) {
                        SonoraVisualizer(
                            mode = cfg.visualizerMode,
                            sensitivity = cfg.visualizerSensitivity,
                            isPlaying = playback.isPlaying
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Title, Artist, Quality & Favorite
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "title_${item.instanceId}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        )
                        Text(
                            text = listOfNotNull(item.artist.ifBlank { null }, item.album.ifBlank { null }).joinToString(" · "),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "artist_${item.instanceId}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        )
                        if ("quality" !in hidden) {
                            val qualityLabel = buildString {
                                append(item.formatExtension.uppercase())
                                item.sampleRateHz?.let { append(" · ${it / 1000.0} kHz") }
                                item.bitrateKbps?.let { append(" · $it kbps") }
                            }
                            if (qualityLabel.isNotBlank()) {
                                QualityBadge(
                                    label = qualityLabel,
                                    highlight = item.formatExtension.lowercase() in setOf("flac", "wav", "alac", "aiff")
                                )
                            }
                        }
                    }
                    FavoriteBurstButton(
                        isFavorite = playback.isCurrentFavorite,
                        onClick = onToggleFavorite,
                        iconSize = 28.dp,
                        modifier = Modifier.testTag("np_favorite_button")
                    )
                }

                Spacer(Modifier.height(10.dp))

                // Styled Seek bar + invisible interactive Slider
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

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(FormatUtils.formatDuration(displayedPosMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("-${FormatUtils.formatDuration((playback.durationMs - displayedPosMs).coerceAtLeast(0L))}", style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Spacer(Modifier.height(10.dp))

                // Expressive Transport Controls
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
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = sideBtnShape
                    ) {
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
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = sideBtnShape
                    ) {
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

                // Utility & Companion row
                if ("utility_row" !in hidden) {
                    Spacer(Modifier.height(6.dp))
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
    }

    if (showQueueSheet) {
        QueueSheet(playback.queue, playback.currentIndex, playback.canUndoQueue, onSelectQueueIndex, onMoveQueueItem, onRemoveQueueItem, onUndoQueue) { showQueueSheet = false }
    }
    if (showSleepSheet) {
        SleepTimerSheet(playback.sleepTimer, onStartSleepTimer, onExtendSleepTimer, onCancelSleepTimer) { showSleepSheet = false }
    }
    if (showInfoSheet) {
        TrackInfoSheet(item.toTrackEntityPlaceholder()) { showInfoSheet = false }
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
                            val pseudoH = (0.3f + 0.7f * kotlin.math.abs(sin(i * 1.7f))) * h * 0.8f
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
        // Interactive accessible Slider overlaid with transparent visual track
        Slider(
            value = progress,
            onValueChange = onScrubChange,
            onValueChangeFinished = onScrubEnd,
            modifier = Modifier.fillMaxWidth().testTag("np_seek_slider"),
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = Color.Transparent,
                activeTrackColor = Color.Transparent,
                inactiveTrackColor = Color.Transparent
            )
        )
    }
}
