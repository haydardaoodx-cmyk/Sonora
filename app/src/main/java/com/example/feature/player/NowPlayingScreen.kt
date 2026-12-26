package com.example.feature.player

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.SonoraTheme
import com.example.core.ui.FormatUtils
import com.example.core.ui.QualityBadge
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.TrackInfoSheet
import kotlinx.coroutines.delay

/**
 * Full-screen Material 3 Expressive Now Playing experience.
 * Includes shared-element artwork/title transition, morphing Play/Pause control,
 * atmospheric album-art background, haptic scrubbing with time bubble, favorite burst,
 * shuffle/repeat modes, Queue sheet, Sleep Timer sheet, and Track Info sheet.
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
    onAccentColor: (Color?) -> Unit
) {
    BackHandler(onBack = onCollapse)
    val item = playback.currentItem ?: run {
        onCollapse()
        return
    }

    val motion = SonoraTheme.tokens.motion
    val haptics = LocalHapticFeedback.current
    val hapticsEnabled = SonoraTheme.tokens.themeConfig.hapticsEnabled

    var showQueueSheet by remember { mutableStateOf(false) }
    var showSleepSheet by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }

    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var lastHapticBucket by remember { mutableIntStateOf(-1) }
    var collapseDragY by remember { mutableFloatStateOf(0f) }

    var favBurst by remember { mutableStateOf(false) }
    LaunchedEffect(favBurst) {
        if (favBurst) {
            delay(180)
            favBurst = false
        }
    }

    val displayedPosMs = if (isScrubbing) {
        (scrubFraction * playback.durationMs).toLong()
    } else playback.positionMs

    val sliderValue = if (isScrubbing) scrubFraction else {
        if (playback.durationMs > 0L) (playback.positionMs.toFloat() / playback.durationMs).coerceIn(0f, 1f)
        else 0f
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
    val glowColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        label = "np_glow"
    )

    with(sharedTransitionScope) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .pointerInput(item.instanceId) {
                    detectVerticalDragGestures(
                        onDragStart = { collapseDragY = 0f },
                        onVerticalDrag = { _, amount -> collapseDragY += amount },
                        onDragEnd = {
                            if (collapseDragY > 140f) onCollapse()
                            collapseDragY = 0f
                        }
                    )
                }
        ) {
            // Subtle blurred atmospheric album-art backdrop on API 31+, clean tonal gradient below
            val bgModifier = if (SonoraTheme.tokens.canBlur && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier
                    .fillMaxSize()
                    .blur(SonoraTheme.tokens.themeConfig.blurStrengthDp.dp * 2f)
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
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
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
                // Top bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = onCollapse,
                        modifier = Modifier.testTag("np_collapse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.np_collapse),
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.np_now_playing).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (playback.sleepTimer.isActive) {
                            Text(
                                text = if (playback.sleepTimer.waitingForTrackEnd) {
                                    stringResource(R.string.np_sleep_waiting)
                                } else {
                                    "⏱ ${playback.sleepTimer.formattedRemaining()}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = { showInfoSheet = true },
                        modifier = Modifier.testTag("np_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = stringResource(R.string.menu_info)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Hero Album Artwork with shared-element transition + expressive play/pause breathing scale
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        shadowElevation = if (playback.isPlaying) 18.dp else 6.dp,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxSize()
                            .scale(artScale)
                    ) {
                        SonoraArtwork(
                            contentUri = item.contentUri,
                            filePath = item.filePath,
                            albumId = item.albumId,
                            contentDescription = item.album.ifBlank { item.title },
                            shape = MaterialTheme.shapes.extraLarge,
                            iconSize = 84.dp,
                            maxDecodePx = 720,
                            modifier = Modifier
                                .fillMaxSize()
                                .sharedElement(
                                    sharedContentState = rememberSharedContentState(key = "artwork_${item.instanceId}"),
                                    animatedVisibilityScope = animatedVisibilityScope
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Title, Artist, Quality Badge & Favorite burst button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "title_${item.instanceId}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        )
                        Text(
                            text = listOfNotNull(
                                item.artist.ifBlank { null },
                                item.album.ifBlank { null }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "artist_${item.instanceId}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        )
                        val qualityLabel = buildString {
                            append(item.formatExtension.uppercase())
                            item.sampleRateHz?.let { append(" · ${it / 1000.0} kHz") }
                            item.bitrateKbps?.let { append(" · $it kbps") }
                        }
                        if (qualityLabel.isNotBlank()) {
                            QualityBadge(
                                label = qualityLabel,
                                highlight = item.formatExtension.lowercase() in setOf("flac", "wav", "alac", "aiff", "dsf", "dff"),
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            favBurst = true
                            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onToggleFavorite()
                        },
                        modifier = Modifier.testTag("np_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (playback.isCurrentFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = stringResource(
                                if (playback.isCurrentFavorite) R.string.np_unfavorite else R.string.np_favorite
                            ),
                            tint = if (playback.isCurrentFavorite) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(28.dp)
                                .scale(favScale)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Floating time bubble while scrubbing
                Box(modifier = Modifier.height(26.dp), contentAlignment = Alignment.Center) {
                    if (isScrubbing) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = CircleShape
                        ) {
                            Text(
                                text = FormatUtils.formatDuration(displayedPosMs),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                Slider(
                    value = sliderValue,
                    onValueChange = { frac ->
                        isScrubbing = true
                        scrubFraction = frac
                        val bucket = (frac * 20).toInt()
                        if (bucket != lastHapticBucket) {
                            lastHapticBucket = bucket
                            if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onValueChangeFinished = {
                        isScrubbing = false
                        lastHapticBucket = -1
                        onSeekTo((scrubFraction * playback.durationMs).toLong())
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("np_seek_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = FormatUtils.formatDuration(displayedPosMs),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "-${FormatUtils.formatDuration((playback.durationMs - displayedPosMs).coerceAtLeast(0L))}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Primary transport row: Shuffle, Previous, Morphing Play/Pause, Next, Repeat
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    IconButton(
                        onClick = onCycleShuffle,
                        modifier = Modifier.testTag("np_shuffle_button")
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = stringResource(
                                    when (playback.shuffleMode) {
                                        SonoraShuffleMode.OFF -> R.string.np_shuffle_off
                                        SonoraShuffleMode.RANDOM -> R.string.np_shuffle_random
                                        SonoraShuffleMode.SMART -> R.string.np_shuffle_smart
                                    }
                                ),
                                tint = if (playback.shuffleMode != SonoraShuffleMode.OFF) {
                                    MaterialTheme.colorScheme.primary
                                } else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (playback.shuffleMode == SonoraShuffleMode.SMART) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = onPrevious,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("np_prev_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = stringResource(R.string.np_previous),
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    // Expressive morphing Play/Pause button
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(playCorner))
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable {
                                if (hapticsEnabled) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onTogglePlayPause()
                            }
                            .testTag("np_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = playback.isPlaying,
                            transitionSpec = {
                                scaleIn(motion.expressiveSpring()) togetherWith scaleOut(motion.expressiveSpring())
                            },
                            label = "np_play_icon"
                        ) { playing ->
                            Icon(
                                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(if (playing) R.string.np_pause else R.string.np_play),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onNext,
                        modifier = Modifier
                            .size(56.dp)
                            .testTag("np_next_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.np_next),
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier.testTag("np_repeat_button")
                    ) {
                        Icon(
                            imageVector = if (playback.repeatMode == SonoraRepeatMode.ONE) {
                                Icons.Rounded.RepeatOne
                            } else Icons.Rounded.Repeat,
                            contentDescription = stringResource(
                                when (playback.repeatMode) {
                                    SonoraRepeatMode.OFF -> R.string.np_repeat_off
                                    SonoraRepeatMode.ALL -> R.string.np_repeat_all
                                    SonoraRepeatMode.ONE -> R.string.np_repeat_one
                                }
                            ),
                            tint = if (playback.repeatMode != SonoraRepeatMode.OFF) {
                                MaterialTheme.colorScheme.primary
                            } else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Utility row: Sleep Timer & Queue
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { showSleepSheet = true },
                        modifier = Modifier.testTag("np_sleep_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = stringResource(R.string.np_sleep_timer),
                            tint = if (playback.sleepTimer.isActive) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = "${playback.currentIndex + 1} / ${playback.queue.size.coerceAtLeast(1)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    IconButton(
                        onClick = { showQueueSheet = true },
                        modifier = Modifier.testTag("np_queue_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = stringResource(R.string.np_queue),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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
            onSelectIndex = onSelectQueueIndex,
            onMoveItem = onMoveQueueItem,
            onRemoveItem = onRemoveQueueItem,
            onUndo = onUndoQueue,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showSleepSheet) {
        SleepTimerSheet(
            sleepTimer = playback.sleepTimer,
            onStartTimer = onStartSleepTimer,
            onExtendTimer = onExtendSleepTimer,
            onCancelTimer = onCancelSleepTimer,
            onDismiss = { showSleepSheet = false }
        )
    }

    if (showInfoSheet) {
        TrackInfoSheet(
            track = item.toTrackEntityPlaceholder(),
            onDismiss = { showInfoSheet = false }
        )
    }
}
