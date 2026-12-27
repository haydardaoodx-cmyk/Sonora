package com.example.feature.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.audio.playback.SonoraShuffleMode
import com.example.core.designsystem.GlassSurface
import com.example.core.designsystem.NowPlayingDesignId
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.SonoraTrackTransition
import com.example.core.designsystem.nowPlayingArtShape
import com.example.core.designsystem.playButtonShape
import com.example.core.designsystem.skipButtonsShape
import androidx.compose.ui.graphics.RectangleShape
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.formatDuration
import com.example.core.ui.squishyPress

data class NowPlayingCallbacks(
    val onCollapse: () -> Unit,
    val onTogglePlayPause: () -> Unit,
    val onNext: () -> Unit,
    val onPrevious: () -> Unit,
    val onSeekTo: (Long) -> Unit,
    val onCycleShuffle: () -> Unit,
    val onCycleRepeat: () -> Unit,
    val onLongPressRepeat: () -> Unit,
    val onToggleFavorite: () -> Unit,
    val onOpenQueue: () -> Unit,
    val onOpenLyrics: () -> Unit,
    val onOpenStats: () -> Unit,
    val onOpenOrganize: () -> Unit,
    val onOpenSongInfo: () -> Unit,
    val onOpenArtist: (String) -> Unit,
    val onOpenAlbum: (String) -> Unit
)

/**
 * Renders one of the 10 genuinely distinct Now Playing layouts while keeping EVERY
 * playback & library feature reachable on all 10 designs.
 */
@Composable
fun NowPlayingDesignStage(
    design: NowPlayingDesignId,
    playback: PlaybackUiState,
    currentItem: QueueItem,
    forwardDirection: Boolean,
    lyricSnippet: String?,
    cb: NowPlayingCallbacks,
    modifier: Modifier = Modifier
) {
    when (design) {
        NowPlayingDesignId.FULL_COVER -> FullCoverDesign(playback, currentItem, forwardDirection, cb, modifier)
        NowPlayingDesignId.VINYL_TURNTABLE -> VinylDesign(playback, currentItem, forwardDirection, cb, modifier)
        NowPlayingDesignId.CASSETTE -> CassetteDesign(playback, currentItem, forwardDirection, cb, modifier)
        NowPlayingDesignId.CARD_STACK -> CardStackDesign(playback, currentItem, forwardDirection, cb, modifier)
        NowPlayingDesignId.BIG_TYPOGRAPHY -> BigTypographyDesign(playback, currentItem, forwardDirection, cb, modifier)
        NowPlayingDesignId.LYRICS_FIRST -> LyricsFirstDesign(playback, currentItem, lyricSnippet, cb, modifier)
        NowPlayingDesignId.GESTURE_ONLY -> GestureOnlyDesign(playback, currentItem, forwardDirection, cb, modifier)
        NowPlayingDesignId.SPLIT_CONTROLS -> SplitControlsDesign(playback, currentItem, forwardDirection, cb, modifier)
        NowPlayingDesignId.MINIMAL -> MinimalDesign(playback, currentItem, forwardDirection, cb, modifier)
        NowPlayingDesignId.EXPRESSIVE -> ExpressiveDesign(playback, currentItem, forwardDirection, cb, modifier)
    }
}

@Composable
private fun TopHeader(
    label: String,
    currentItem: QueueItem,
    cb: NowPlayingCallbacks,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = cb.onCollapse, modifier = Modifier.testTag("np_collapse_button")) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse", tint = tint, modifier = Modifier.size(30.dp))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = tint.copy(alpha = 0.78f))
            if (currentItem.album.isNotBlank()) {
                Text(
                    text = currentItem.album,
                    style = MaterialTheme.typography.bodySmall,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { cb.onOpenAlbum(currentItem.album) }
                )
            }
        }
        IconButton(onClick = cb.onOpenSongInfo, modifier = Modifier.testTag("np_info_button")) {
            Icon(Icons.Rounded.Info, contentDescription = "Song info", tint = tint)
        }
    }
}

@Composable
private fun TappableTitleArtist(
    item: QueueItem,
    cb: NowPlayingCallbacks,
    textAlign: TextAlign = TextAlign.Center,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (textAlign == TextAlign.Start) Alignment.Start else Alignment.CenterHorizontally
    ) {
        Text(
            text = item.title,
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = color,
            textAlign = textAlign,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.artist.ifBlank { "Unknown artist" },
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable(enabled = item.artist.isNotBlank()) { cb.onOpenArtist(item.artist) }
            )
            if (item.album.isNotBlank()) {
                Text("•", color = color.copy(alpha = 0.5f))
                Text(
                    text = item.album,
                    style = MaterialTheme.typography.bodyMedium,
                    color = color.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { cb.onOpenAlbum(item.album) }
                )
            }
        }
    }
}

@Composable
private fun SeekBarBlock(playback: PlaybackUiState, onSeekTo: (Long) -> Unit, tint: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    var seeking by remember { mutableStateOf(false) }
    var frac by remember { mutableFloatStateOf(0f) }
    val dur = playback.durationMs.coerceAtLeast(1L)
    val value = if (seeking) frac else (playback.positionMs.toFloat() / dur).coerceIn(0f, 1f)
    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = value,
            onValueChange = { seeking = true; frac = it },
            onValueChangeFinished = { onSeekTo((frac * dur).toLong()); seeking = false },
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)
            )
        )
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatDuration(if (seeking) (frac * dur).toLong() else playback.positionMs), style = MaterialTheme.typography.bodySmall.copy(fontFamily = SonoraMonoFont), color = tint)
            if (playback.isAbLoopActive) {
                Text("A-B LOOP", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            }
            Text(formatDuration(playback.durationMs), style = MaterialTheme.typography.bodySmall.copy(fontFamily = SonoraMonoFont), color = tint)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TransportControls(
    playback: PlaybackUiState,
    cb: NowPlayingCallbacks,
    widePlayPill: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    val shapes = SonoraTheme.tokens.themeConfig.shapes
    val playShape = remember(shapes) { shapes.playButtonShape() }
    val skipShape = remember(shapes) { shapes.skipButtonsShape() }
    val motion = SonoraTheme.tokens.motion

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
    ) {
        val shuffleOn = playback.shuffleMode != SonoraShuffleMode.OFF
        IconButton(onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            cb.onCycleShuffle()
        }) {
            Icon(
                Icons.Rounded.Shuffle,
                contentDescription = "Shuffle: ${playback.shuffleMode.label}",
                tint = if (shuffleOn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        val prevInter = remember { MutableInteractionSource() }
        Surface(
            shape = skipShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); cb.onPrevious() },
            interactionSource = prevInter,
            modifier = Modifier.size(58.dp).squishyPress(prevInter, 0.88f).testTag("np_prev_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(28.dp))
            }
        }

        val playInter = remember { MutableInteractionSource() }
        val pressed by playInter.collectIsPressedAsState()
        val playCorner by animateDpAsState(if (pressed) 18.dp else if (playback.isPlaying) 24.dp else 36.dp, motion.expressiveSpring(), label = "play_corner")
        Surface(
            shape = if (widePlayPill) RoundedCornerShape(playCorner) else playShape,
            color = MaterialTheme.colorScheme.primary,
            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); cb.onTogglePlayPause() },
            interactionSource = playInter,
            modifier = (if (widePlayPill) Modifier.height(68.dp).weight(1f) else Modifier.size(76.dp))
                .squishyPress(playInter, 0.92f)
                .testTag("np_play_pause_button")
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                Icon(
                    if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playback.isPlaying) "Pause" else "Play",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(32.dp)
                )
                if (widePlayPill) {
                    Text(if (playback.isPlaying) "Pause" else "Play", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }

        val nextInter = remember { MutableInteractionSource() }
        Surface(
            shape = skipShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); cb.onNext() },
            interactionSource = nextInter,
            modifier = Modifier.size(58.dp).squishyPress(nextInter, 0.88f).testTag("np_next_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(28.dp))
            }
        }

        val repeatOn = playback.repeatMode != SonoraRepeatMode.OFF
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(if (repeatOn) MaterialTheme.colorScheme.tertiaryContainer else Color.Transparent)
                .combinedClickable(
                    onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); cb.onCycleRepeat() },
                    onLongClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); cb.onLongPressRepeat() }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = playback.repeatMode.icon(),
                contentDescription = "Repeat: ${playback.repeatMode.label}",
                tint = if (repeatOn) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (playback.repeatMode == SonoraRepeatMode.REPEAT_N) {
                Text(
                    text = playback.repeatRemaining.toString(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp)
                )
            }
        }
    }
}

@Composable
private fun UtilityActionStrip(playback: PlaybackUiState, cb: NowPlayingCallbacks) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val items = listOf(
            Triple(Icons.Rounded.BarChart, "Stats", cb.onOpenStats),
            Triple(if (playback.isCurrentFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder, "Like", cb.onToggleFavorite),
            Triple(Icons.Rounded.BookmarkBorder, "Organize", cb.onOpenOrganize),
            Triple(Icons.Rounded.Lyrics, "Lyrics", cb.onOpenLyrics),
            Triple(Icons.Rounded.QueueMusic, "Queue", cb.onOpenQueue)
        )
        items.forEachIndexed { idx, (icon, label, action) ->
            val liked = idx == 1 && playback.isCurrentFavorite
            val shape = RoundedCornerShape(
                topStart = if (idx == 0) 22.dp else 8.dp,
                bottomStart = if (idx == 0) 22.dp else 8.dp,
                topEnd = if (idx == items.lastIndex) 22.dp else 8.dp,
                bottomEnd = if (idx == items.lastIndex) 22.dp else 8.dp
            )
            Surface(
                shape = shape,
                color = if (liked) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
                onClick = action,
                modifier = Modifier.weight(1f).height(50.dp).testTag("np_action_$label")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = label, tint = if (liked) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun ArtStage(
    currentItem: QueueItem,
    forwardDirection: Boolean,
    sizeDp: Int,
    shape: androidx.compose.ui.graphics.Shape? = null
) {
    val shapes = SonoraTheme.tokens.themeConfig.shapes
    val resolvedShape = shape ?: remember(shapes) { shapes.nowPlayingArtShape() }
    SonoraTrackTransition(
        targetKey = "${currentItem.instanceId}_${currentItem.trackId}",
        transitionId = SonoraTheme.tokens.themeConfig.trackTransition,
        forwardDirection = forwardDirection
    ) { _ ->
        SonoraArtwork(
            contentUri = currentItem.contentUri,
            filePath = currentItem.filePath,
            albumId = currentItem.albumId,
            contentDescription = currentItem.title,
            shape = resolvedShape,
            iconSize = 72.dp,
            maxDecodePx = 720,
            modifier = Modifier.size(sizeDp.dp)
        )
    }
}

// 1. Expressive
@Composable
private fun ExpressiveDesign(playback: PlaybackUiState, item: QueueItem, fwd: Boolean, cb: NowPlayingCallbacks, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopHeader("Expressive", item, cb)
        Spacer(modifier = Modifier.weight(0.55f))
        ArtStage(item, fwd, 290)
        Spacer(modifier = Modifier.weight(0.55f))
        TappableTitleArtist(item, cb)
        Spacer(modifier = Modifier.height(18.dp))
        SeekBarBlock(playback, cb.onSeekTo)
        Spacer(modifier = Modifier.height(14.dp))
        TransportControls(playback, cb, widePlayPill = true)
        Spacer(modifier = Modifier.height(14.dp))
        UtilityActionStrip(playback, cb)
    }
}

// 2. Minimal
@Composable
private fun MinimalDesign(playback: PlaybackUiState, item: QueueItem, fwd: Boolean, cb: NowPlayingCallbacks, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 28.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopHeader("Minimal", item, cb)
        Spacer(modifier = Modifier.weight(1f))
        ArtStage(item, fwd, 240, shape = RoundedCornerShape(28.dp))
        Spacer(modifier = Modifier.height(34.dp))
        TappableTitleArtist(item, cb)
        Spacer(modifier = Modifier.height(22.dp))
        SeekBarBlock(playback, cb.onSeekTo)
        Spacer(modifier = Modifier.height(20.dp))
        TransportControls(playback, cb, widePlayPill = false)
        Spacer(modifier = Modifier.weight(1f))
        UtilityActionStrip(playback, cb)
    }
}

// 3. Full cover
@Composable
private fun FullCoverDesign(playback: PlaybackUiState, item: QueueItem, fwd: Boolean, cb: NowPlayingCallbacks, modifier: Modifier) {
    Box(modifier = modifier.fillMaxSize()) {
        SonoraTrackTransition("${item.instanceId}_${item.trackId}", SonoraTheme.tokens.themeConfig.trackTransition, fwd, Modifier.fillMaxSize()) {
            SonoraArtwork(
                contentUri = item.contentUri,
                filePath = item.filePath,
                albumId = item.albumId,
                contentDescription = item.title,
                shape = RectangleShape,
                iconSize = 84.dp,
                maxDecodePx = 768,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent, Color.Black.copy(alpha = 0.78f))
                )
            )
        )
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(18.dp)) {
            TopHeader("Full cover", item, cb, tint = Color.White)
            Spacer(modifier = Modifier.weight(1f))
            GlassSurface(shape = RoundedCornerShape(30.dp), tintColor = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    TappableTitleArtist(item, cb, textAlign = TextAlign.Start)
                    SeekBarBlock(playback, cb.onSeekTo)
                    TransportControls(playback, cb, widePlayPill = true)
                    UtilityActionStrip(playback, cb)
                }
            }
        }
    }
}

// 4. Vinyl turntable
@Composable
private fun VinylDesign(playback: PlaybackUiState, item: QueueItem, fwd: Boolean, cb: NowPlayingCallbacks, modifier: Modifier) {
    val spin = if (playback.isPlaying && !SonoraTheme.tokens.motion.reduceMotion) {
        val inf = rememberInfiniteTransition(label = "vinyl_spin")
        val a by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart), label = "deg")
        a
    } else 0f

    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopHeader("Vinyl", item, cb)
        Spacer(modifier = Modifier.weight(0.5f))
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(300.dp)) {
            Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { rotationZ = spin }) {
                drawCircle(Color(0xFF16161A))
                for (r in 1..6) {
                    drawCircle(Color.White.copy(alpha = 0.08f), radius = size.minDimension * (0.24f + r * 0.042f), style = Stroke(1.5f))
                }
                drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, size.height * 0.5f), Offset(size.width, size.height * 0.5f), strokeWidth = 2f)
            }
            Box(modifier = Modifier.graphicsLayer { rotationZ = spin }) {
                ArtStage(item, fwd, 152, shape = CircleShape)
            }
            Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface))
        }
        Spacer(modifier = Modifier.weight(0.5f))
        TappableTitleArtist(item, cb)
        Spacer(modifier = Modifier.height(16.dp))
        SeekBarBlock(playback, cb.onSeekTo)
        Spacer(modifier = Modifier.height(12.dp))
        TransportControls(playback, cb, widePlayPill = false)
        Spacer(modifier = Modifier.height(14.dp))
        UtilityActionStrip(playback, cb)
    }
}

// 5. Cassette deck
@Composable
private fun CassetteDesign(playback: PlaybackUiState, item: QueueItem, fwd: Boolean, cb: NowPlayingCallbacks, modifier: Modifier) {
    val spin = if (playback.isPlaying && !SonoraTheme.tokens.motion.reduceMotion) {
        val inf = rememberInfiniteTransition(label = "reel_spin")
        val a by inf.animateFloat(0f, 360f, infiniteRepeatable(tween(4500, easing = LinearEasing), RepeatMode.Restart), label = "reel_deg")
        a
    } else 0f

    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopHeader("Cassette", item, cb)
        Spacer(modifier = Modifier.weight(0.45f))
        GlassSurface(shape = RoundedCornerShape(28.dp), tintColor = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth().height(230.dp)) {
            Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("SIDE A · ${item.formatExtension.uppercase().ifBlank { "HI-FI" }}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = SonoraMonoFont), color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Text(formatDuration(playback.durationMs), style = MaterialTheme.typography.labelMedium.copy(fontFamily = SonoraMonoFont), color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
                Box(modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF1A1A1F)), contentAlignment = Alignment.Center) {
                    Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.CenterVertically) {
                        Reel(spin)
                        ArtStage(item, fwd, 68, shape = RoundedCornerShape(10.dp))
                        Reel(spin)
                    }
                }
                Text(item.title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(modifier = Modifier.weight(0.45f))
        TappableTitleArtist(item, cb)
        Spacer(modifier = Modifier.height(16.dp))
        SeekBarBlock(playback, cb.onSeekTo)
        Spacer(modifier = Modifier.height(14.dp))
        TransportControls(playback, cb, widePlayPill = true)
        Spacer(modifier = Modifier.height(14.dp))
        UtilityActionStrip(playback, cb)
    }
}

@Composable
private fun Reel(rotationDeg: Float) {
    val ring = MaterialTheme.colorScheme.primary
    Canvas(modifier = Modifier.size(54.dp).graphicsLayer { rotationZ = rotationDeg }) {
        drawCircle(Color.White.copy(alpha = 0.85f), style = Stroke(3f))
        for (i in 0..5) {
            val a = i * (Math.PI / 3.0)
            drawLine(
                color = ring,
                start = center,
                end = Offset(center.x + (kotlin.math.cos(a) * size.minDimension * 0.36f).toFloat(), center.y + (kotlin.math.sin(a) * size.minDimension * 0.36f).toFloat()),
                strokeWidth = 5f,
                cap = StrokeCap.Round
            )
        }
    }
}

// 6. Card stack
@Composable
private fun CardStackDesign(playback: PlaybackUiState, item: QueueItem, fwd: Boolean, cb: NowPlayingCallbacks, modifier: Modifier) {
    val prevItem = playback.queue.getOrNull(playback.currentIndex - 1)
    val nextItem = playback.queue.getOrNull(playback.currentIndex + 1)
    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TopHeader("Card stack", item, cb)
        Spacer(modifier = Modifier.weight(0.5f))
        Box(modifier = Modifier.fillMaxWidth().height(310.dp), contentAlignment = Alignment.Center) {
            if (prevItem != null) {
                Box(modifier = Modifier.offset(x = (-32).dp, y = 10.dp).graphicsLayer { rotationZ = -7f; alpha = 0.55f }) {
                    SonoraArtwork(prevItem.contentUri, prevItem.filePath, prevItem.albumId, null, shape = RoundedCornerShape(28.dp), modifier = Modifier.size(240.dp))
                }
            }
            if (nextItem != null) {
                Box(modifier = Modifier.offset(x = 32.dp, y = 12.dp).graphicsLayer { rotationZ = 7f; alpha = 0.55f }) {
                    SonoraArtwork(nextItem.contentUri, nextItem.filePath, nextItem.albumId, null, shape = RoundedCornerShape(28.dp), modifier = Modifier.size(240.dp))
                }
            }
            ArtStage(item, fwd, 272, shape = RoundedCornerShape(32.dp))
        }
        Spacer(modifier = Modifier.weight(0.5f))
        TappableTitleArtist(item, cb)
        Spacer(modifier = Modifier.height(16.dp))
        SeekBarBlock(playback, cb.onSeekTo)
        Spacer(modifier = Modifier.height(12.dp))
        TransportControls(playback, cb, widePlayPill = true)
        Spacer(modifier = Modifier.height(14.dp))
        UtilityActionStrip(playback, cb)
    }
}

// 7. Big typography
@Composable
private fun BigTypographyDesign(playback: PlaybackUiState, item: QueueItem, fwd: Boolean, cb: NowPlayingCallbacks, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        TopHeader("Poster", item, cb)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                ArtStage(item, fwd, 96, shape = RoundedCornerShape(22.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        item.artist.ifBlank { "Unknown artist" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(enabled = item.artist.isNotBlank()) { cb.onOpenArtist(item.artist) }
                    )
                    item.year?.takeIf { it > 0 }?.let {
                        Text("$it · ${item.formatExtension.uppercase()}", style = MaterialTheme.typography.labelLarge.copy(fontFamily = SonoraMonoFont), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 44.sp, lineHeight = 48.sp, fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SeekBarBlock(playback, cb.onSeekTo)
            TransportControls(playback, cb, widePlayPill = true)
            UtilityActionStrip(playback, cb)
        }
    }
}

// 8. Lyrics first
@Composable
private fun LyricsFirstDesign(playback: PlaybackUiState, item: QueueItem, lyricSnippet: String?, cb: NowPlayingCallbacks, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 22.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = cb.onCollapse) { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Collapse") }
            SonoraArtwork(item.contentUri, item.filePath, item.albumId, item.title, shape = RoundedCornerShape(14.dp), modifier = Modifier.size(46.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(item.artist.ifBlank { "Unknown artist" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(enabled = item.artist.isNotBlank()) { cb.onOpenArtist(item.artist) })
            }
            IconButton(onClick = cb.onOpenSongInfo) { Icon(Icons.Rounded.Info, contentDescription = "Info") }
        }
        GlassSurface(
            shape = RoundedCornerShape(28.dp),
            tintColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 16.dp).clickable { cb.onOpenLyrics() }
        ) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = lyricSnippet?.takeIf { it.isNotBlank() } ?: "Tap to open full synced lyrics, translations, and LRC editor for ${item.title}.",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SeekBarBlock(playback, cb.onSeekTo)
            TransportControls(playback, cb, widePlayPill = true)
            UtilityActionStrip(playback, cb)
        }
    }
}

// 9. Gesture only
@Composable
private fun GestureOnlyDesign(playback: PlaybackUiState, item: QueueItem, fwd: Boolean, cb: NowPlayingCallbacks, modifier: Modifier) {
    var dragAccum by remember { mutableFloatStateOf(0f) }
    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { cb.onTogglePlayPause() },
                    onDoubleTap = { cb.onToggleFavorite() },
                    onLongPress = { cb.onOpenOrganize() }
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragAccum = 0f },
                    onDragEnd = {
                        if (dragAccum < -90f) cb.onNext()
                        else if (dragAccum > 90f) cb.onPrevious()
                    },
                    onHorizontalDrag = { _, drag -> dragAccum += drag }
                )
            }
    ) {
        Column(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            TopHeader("Gesture canvas", item, cb)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                ArtStage(item, fwd, 300)
                TappableTitleArtist(item, cb)
                Text(
                    "Tap play/pause · Swipe track · Double-tap like · Hold organize",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SeekBarBlock(playback, cb.onSeekTo)
                UtilityActionStrip(playback, cb)
            }
        }
    }
}

// 10. Split controls (one-handed)
@Composable
private fun SplitControlsDesign(playback: PlaybackUiState, item: QueueItem, fwd: Boolean, cb: NowPlayingCallbacks, modifier: Modifier) {
    Column(
        modifier = modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        TopHeader("One-handed", item, cb)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ArtStage(item, fwd, 148)
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                TappableTitleArtist(item, cb, textAlign = TextAlign.Start)
                Text(
                    text = "${item.formatExtension.uppercase().ifBlank { "AUDIO" }} · ${formatDuration(playback.durationMs)}",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = SonoraMonoFont),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.weight(1f))
        GlassSurface(shape = RoundedCornerShape(30.dp), tintColor = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SeekBarBlock(playback, cb.onSeekTo)
                TransportControls(playback, cb, widePlayPill = true)
                UtilityActionStrip(playback, cb)
            }
        }
    }
}
