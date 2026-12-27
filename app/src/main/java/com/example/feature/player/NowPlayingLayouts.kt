package com.example.feature.player

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.designsystem.FavoriteBurstButton
import com.example.core.designsystem.MorphingPlayPauseButton
import com.example.core.designsystem.NowPlayingLayout
import com.example.core.designsystem.SkipKickIconButton
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.SonoraShapeId
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.VisualizerMode
import com.example.core.ui.FormatUtils
import com.example.core.ui.QualityBadge
import com.example.core.ui.SonoraArtwork
import kotlin.math.abs
import kotlin.math.sin

/**
 * Stage C: 12 structurally distinct Now Playing layouts rendered with shared
 * gesture-wired artwork, animated transport controls, and tappable metadata.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NowPlayingLayoutBody(
    layout: NowPlayingLayout,
    item: QueueItem,
    playback: PlaybackUiState,
    artShape: Shape,
    artScale: Float,
    activeSpin: Float,
    shouldSpinArt: Boolean,
    sliderValue: Float,
    displayedPosMs: Long,
    hidden: Set<String>,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    artGestureModifier: Modifier,
    onToggleFavorite: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenQueue: () -> Unit,
    onSelectQueueIndex: (Int) -> Unit,
    onSeekTo: (Long) -> Unit,
    onMetadataClick: ((String) -> Unit)?,
    seekBarContent: @Composable () -> Unit,
    transportContent: @Composable () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit
) {
    val cfg = SonoraTheme.tokens.themeConfig
    val showViz = cfg.visualizerMode != VisualizerMode.OFF && cfg.visualizerMode != VisualizerMode.GLOW && "visualizer" !in hidden

    when (layout) {
        // 1–6: Classic, Immersive, Vinyl, Cassette, Minimal, Lyrics-first
        NowPlayingLayout.CLASSIC,
        NowPlayingLayout.IMMERSIVE,
        NowPlayingLayout.VINYL,
        NowPlayingLayout.CASSETTE,
        NowPlayingLayout.MINIMAL,
        NowPlayingLayout.LYRICS_FIRST -> {
            val widthFrac = when (layout) {
                NowPlayingLayout.MINIMAL -> 0.66f
                NowPlayingLayout.IMMERSIVE -> 0.98f
                else -> 0.92f
            }
            val aspect = if (layout == NowPlayingLayout.CASSETTE) 1.45f else 1f
            Box(
                modifier = Modifier
                    .fillMaxWidth(widthFrac)
                    .aspectRatio(aspect)
                    .then(artGestureModifier),
                contentAlignment = Alignment.Center
            ) {
                if (cfg.visualizerMode == VisualizerMode.GLOW && "visualizer" !in hidden) {
                    SonoraVisualizer(VisualizerMode.GLOW, cfg.visualizerSensitivity, playback.isPlaying)
                }
                SharedArtworkCard(
                    item = item,
                    shape = artShape,
                    artScale = artScale,
                    rotationDeg = if (shouldSpinArt) activeSpin * 0.2f else 0f,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (layout == NowPlayingLayout.VINYL) {
                        Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.background))
                        Box(Modifier.size(16.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                    }
                    if (layout == NowPlayingLayout.CASSETTE) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.76f)
                                .height(68.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.Black.copy(alpha = 0.68f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(42.dp)) {
                                CassetteReel(activeSpin)
                                CassetteReel(activeSpin)
                            }
                        }
                    }
                    if (layout == NowPlayingLayout.LYRICS_FIRST) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.48f))
                                .clickable { onOpenLyrics() },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Lyrics, null, tint = Color.White, modifier = Modifier.size(42.dp))
                                Text("Tap for live synced lyrics", style = MaterialTheme.typography.titleSmall, color = Color.White)
                            }
                        }
                    }
                }
            }
            if (showViz) {
                Box(Modifier.fillMaxWidth().height(42.dp).padding(top = 6.dp)) {
                    SonoraVisualizer(cfg.visualizerMode, cfg.visualizerSensitivity, playback.isPlaying)
                }
            }
            Spacer(Modifier.height(14.dp))
            TappableTrackHeader(
                item = item,
                isFavorite = playback.isCurrentFavorite,
                hidden = hidden,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onToggleFavorite = onToggleFavorite,
                onMetadataClick = onMetadataClick
            )
            Spacer(Modifier.height(10.dp))
            seekBarContent()
            TimeLabelsRow(displayedPosMs, playback.durationMs)
            Spacer(Modifier.height(10.dp))
            transportContent()
        }

        // 7: Split Card — horizontal artwork + info card over big controls
        NowPlayingLayout.SPLIT_CARD -> {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.85f),
                shape = RoundedCornerShape(28.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(138.dp).then(artGestureModifier)) {
                        SharedArtworkCard(
                            item = item,
                            shape = artShape,
                            artScale = artScale,
                            rotationDeg = if (shouldSpinArt) activeSpin * 0.12f else 0f,
                            sharedTransitionScope = sharedTransitionScope,
                            animatedVisibilityScope = animatedVisibilityScope,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(item.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            item.artist.ifBlank { "Unknown" },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            modifier = Modifier.clickable(enabled = onMetadataClick != null) { onMetadataClick?.invoke(item.artist) }
                        )
                        if (item.album.isNotBlank()) {
                            Text(
                                item.album,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                modifier = Modifier.clickable(enabled = onMetadataClick != null) { onMetadataClick?.invoke(item.album) }
                            )
                        }
                        if ("quality" !in hidden) {
                            QualityBadge(item.formatExtension.uppercase(), highlight = item.formatExtension.lowercase() in setOf("flac", "wav", "alac"))
                        }
                        FavoriteBurstButton(isFavorite = playback.isCurrentFavorite, onClick = onToggleFavorite, iconSize = 24.dp)
                    }
                }
            }
            if (showViz) {
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(54.dp)) {
                    SonoraVisualizer(cfg.visualizerMode, cfg.visualizerSensitivity, playback.isPlaying)
                }
            }
            Spacer(Modifier.height(18.dp))
            seekBarContent()
            TimeLabelsRow(displayedPosMs, playback.durationMs)
            Spacer(Modifier.height(14.dp))
            transportContent()
        }

        // 8: Poster Editorial — giant magazine typography above framed artwork
        NowPlayingLayout.POSTER_EDITORIAL -> {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = item.artist.ifBlank { "SONORA" }.uppercase(),
                    style = MaterialTheme.typography.labelLarge.copy(letterSpacing = 2.sp),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable(enabled = onMetadataClick != null) { onMetadataClick?.invoke(item.artist) }
                )
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Black, lineHeight = 40.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f).aspectRatio(1.15f).then(artGestureModifier)) {
                    SharedArtworkCard(
                        item = item,
                        shape = RoundedCornerShape(26.dp),
                        artScale = artScale,
                        rotationDeg = 0f,
                        sharedTransitionScope = sharedTransitionScope,
                        animatedVisibilityScope = animatedVisibilityScope,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    FavoriteBurstButton(isFavorite = playback.isCurrentFavorite, onClick = onToggleFavorite, iconSize = 28.dp)
                    if ("quality" !in hidden) {
                        QualityBadge(item.formatExtension.uppercase(), highlight = true)
                    }
                    Text(FormatUtils.formatDuration(playback.durationMs), style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont))
                }
            }
            Spacer(Modifier.height(12.dp))
            seekBarContent()
            TimeLabelsRow(displayedPosMs, playback.durationMs)
            Spacer(Modifier.height(8.dp))
            transportContent()
        }

        // 9: Circle Dial — radial arc seek gauge wrapping centered circular artwork
        NowPlayingLayout.CIRCLE_DIAL -> {
            val accent = MaterialTheme.colorScheme.primary
            val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest
            Box(
                modifier = Modifier.fillMaxWidth(0.88f).aspectRatio(1f).then(artGestureModifier),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeW = 14.dp.toPx()
                    val inset = strokeW / 2f + 4.dp.toPx()
                    val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                    drawArc(
                        color = trackBg,
                        startAngle = 135f,
                        sweepAngle = 270f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = accent,
                        startAngle = 135f,
                        sweepAngle = 270f * sliderValue.coerceIn(0f, 1f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokeW, cap = StrokeCap.Round)
                    )
                }
                SharedArtworkCard(
                    item = item,
                    shape = CircleShape,
                    artScale = artScale * 0.96f,
                    rotationDeg = if (shouldSpinArt) activeSpin * 0.25f else 0f,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    modifier = Modifier.fillMaxSize(0.74f)
                )
            }
            TimeLabelsRow(displayedPosMs, playback.durationMs)
            Spacer(Modifier.height(10.dp))
            TappableTrackHeader(
                item = item,
                isFavorite = playback.isCurrentFavorite,
                hidden = hidden,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onToggleFavorite = onToggleFavorite,
                onMetadataClick = onMetadataClick
            )
            Spacer(Modifier.height(8.dp))
            seekBarContent()
            Spacer(Modifier.height(8.dp))
            transportContent()
        }

        // 10: Queue Peek — compact hero + live scrollable "Up Next" queue inside player
        NowPlayingLayout.QUEUE_PEEK -> {
            Row(
                modifier = Modifier.fillMaxWidth().then(artGestureModifier),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SharedArtworkCard(
                    item = item,
                    shape = artShape,
                    artScale = artScale,
                    rotationDeg = 0f,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    modifier = Modifier.size(84.dp)
                )
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(item.title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(item.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                FavoriteBurstButton(isFavorite = playback.isCurrentFavorite, onClick = onToggleFavorite, iconSize = 24.dp)
            }
            Spacer(Modifier.height(8.dp))
            seekBarContent()
            TimeLabelsRow(displayedPosMs, playback.durationMs)
            transportContent()
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.QueueMusic, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Up Next (${playback.queue.size})", style = MaterialTheme.typography.titleSmall)
                }
                Text("Full Queue", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable { onOpenQueue() })
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(150.dp),
                contentPadding = PaddingValues(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val upcoming = playback.queue.drop((playback.currentIndex + 1).coerceAtLeast(0)).take(6)
                itemsIndexed(upcoming, key = { idx, q -> "${q.instanceId}_$idx" }) { offset, q ->
                    val realIdx = playback.currentIndex + 1 + offset
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().clickable { onSelectQueueIndex(realIdx) }
                    ) {
                        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(q.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(FormatUtils.formatDuration(q.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // 11: Waveform Hero — bold animated waveform centerpiece with floating artwork badge
        NowPlayingLayout.WAVEFORM_HERO -> {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SharedArtworkCard(
                    item = item,
                    shape = artShape,
                    artScale = artScale,
                    rotationDeg = if (shouldSpinArt) activeSpin * 0.12f else 0f,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    modifier = Modifier.size(132.dp).then(artGestureModifier)
                )
                Box(modifier = Modifier.fillMaxWidth().height(136.dp)) {
                    val accent = MaterialTheme.colorScheme.primary
                    val muted = MaterialTheme.colorScheme.surfaceContainerHighest
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val bars = 46
                        val step = size.width / bars
                        val mid = size.height / 2f
                        for (i in 0 until bars) {
                            val frac = i.toFloat() / bars
                            val amp = 0.25f + 0.75f * abs(sin(i * 0.6f + activeSpin * 0.04f))
                            val bh = size.height * amp * if (playback.isPlaying) 0.92f else 0.45f
                            drawRoundRect(
                                color = if (frac <= sliderValue) accent else muted.copy(alpha = 0.7f),
                                topLeft = Offset(i * step + 1.5f, mid - bh / 2f),
                                size = Size(step * 0.62f, bh),
                                cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                            )
                        }
                    }
                }
            }
            TappableTrackHeader(
                item = item,
                isFavorite = playback.isCurrentFavorite,
                hidden = hidden,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onToggleFavorite = onToggleFavorite,
                onMetadataClick = onMetadataClick
            )
            seekBarContent()
            TimeLabelsRow(displayedPosMs, playback.durationMs)
            Spacer(Modifier.height(6.dp))
            transportContent()
        }

        // 12: Floating Dock — atmospheric hero over sleek bottom floating M3 Expressive pill dock
        NowPlayingLayout.FLOATING_DOCK -> {
            Box(
                modifier = Modifier.fillMaxWidth(0.9f).aspectRatio(0.95f).then(artGestureModifier),
                contentAlignment = Alignment.Center
            ) {
                SharedArtworkCard(
                    item = item,
                    shape = artShape,
                    artScale = artScale,
                    rotationDeg = if (shouldSpinArt) activeSpin * 0.14f else 0f,
                    sharedTransitionScope = sharedTransitionScope,
                    animatedVisibilityScope = animatedVisibilityScope,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(14.dp))
            TappableTrackHeader(
                item = item,
                isFavorite = playback.isCurrentFavorite,
                hidden = hidden,
                sharedTransitionScope = sharedTransitionScope,
                animatedVisibilityScope = animatedVisibilityScope,
                onToggleFavorite = onToggleFavorite,
                onMetadataClick = onMetadataClick
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.92f),
                shape = RoundedCornerShape(36.dp),
                shadowElevation = 10.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    seekBarContent()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SkipKickIconButton(isNext = false, onClick = onPrevious, size = 48.dp, iconSize = 28.dp, tint = MaterialTheme.colorScheme.onSurface)
                        MorphingPlayPauseButton(
                            isPlaying = playback.isPlaying,
                            size = 68.dp,
                            iconSize = 34.dp,
                            baseShape = cfg.shapeTargets.playButton,
                            playingShape = SonoraShapeId.CIRCLE,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            onClick = onTogglePlayPause
                        )
                        SkipKickIconButton(isNext = true, onClick = onNext, size = 48.dp, iconSize = 28.dp, tint = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedArtworkCard(
    item: QueueItem,
    shape: Shape,
    artScale: Float,
    rotationDeg: Float,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    modifier: Modifier = Modifier,
    overlay: (@Composable () -> Unit)? = null
) {
    with(sharedTransitionScope) {
        Surface(
            shape = shape,
            shadowElevation = 14.dp,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = modifier.scale(artScale).rotate(rotationDeg)
        ) {
            Box(contentAlignment = Alignment.Center) {
                SonoraArtwork(
                    contentUri = item.contentUri,
                    filePath = item.filePath,
                    albumId = item.albumId,
                    contentDescription = item.album.ifBlank { item.title },
                    shape = shape,
                    iconSize = 72.dp,
                    maxDecodePx = 720,
                    modifier = Modifier.fillMaxSize().sharedElement(
                        sharedContentState = rememberSharedContentState(key = "artwork_${item.instanceId}"),
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                )
                overlay?.invoke()
            }
        }
    }
}

@Composable
private fun CassetteReel(spinDeg: Float) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(Color(0xFF1F1F24))
            .rotate(spinDeg),
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.width(4.dp).height(28.dp).background(Color.White.copy(alpha = 0.72f)))
        Box(Modifier.size(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun TappableTrackHeader(
    item: QueueItem,
    isFavorite: Boolean,
    hidden: Set<String>,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onToggleFavorite: () -> Unit,
    onMetadataClick: ((String) -> Unit)?
) {
    with(sharedTransitionScope) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.sharedBounds(
                        sharedContentState = rememberSharedContentState(key = "title_${item.instanceId}"),
                        animatedVisibilityScope = animatedVisibilityScope
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val artistLabel = item.artist.ifBlank { "Unknown Artist" }
                    Text(
                        text = artistLabel,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (onMetadataClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clickable(enabled = onMetadataClick != null) { onMetadataClick?.invoke(artistLabel) }
                            .sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "artist_${item.instanceId}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                    )
                    if (item.album.isNotBlank()) {
                        Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = item.album,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .clickable(enabled = onMetadataClick != null) { onMetadataClick?.invoke(item.album) }
                        )
                    }
                }
                if ("quality" !in hidden) {
                    val q = buildString {
                        append(item.formatExtension.uppercase())
                        item.sampleRateHz?.let { append(" · ${it / 1000.0} kHz") }
                        item.bitrateKbps?.let { append(" · $it kbps") }
                    }
                    if (q.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = CircleShape,
                            onClick = { onMetadataClick?.invoke(item.formatExtension.uppercase()) }
                        ) {
                            Row(Modifier.padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (onMetadataClick != null) {
                                    Icon(Icons.Rounded.Search, null, Modifier.size(11.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                Text(q, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            }
                        }
                    }
                }
            }
            FavoriteBurstButton(isFavorite = isFavorite, onClick = onToggleFavorite, iconSize = 28.dp)
        }
    }
}

@Composable
private fun TimeLabelsRow(displayedPosMs: Long, durationMs: Long) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            FormatUtils.formatDuration(displayedPosMs),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "-${FormatUtils.formatDuration((durationMs - displayedPosMs).coerceAtLeast(0L))}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
