package com.example.feature.player

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.designsystem.MorphingPlayPauseButton
import com.example.core.designsystem.SkipKickIconButton
import com.example.core.designsystem.SonoraShapeId
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.ui.SonoraArtwork

/**
 * Material 3 Expressive floating Mini Player resting above the NavigationBar.
 * Features: high-contrast primary/onPrimary morphing play/pause button,
 * live LinearWavyProgressIndicator, shaped artwork (zero ghost rectangles),
 * directional skip kick, swipe gestures, and shared-element transition to Now Playing.
 */
@OptIn(ExperimentalSharedTransitionApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MiniPlayerBar(
    playback: PlaybackUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onAccentColor: (Color?) -> Unit,
    modifier: Modifier = Modifier
) {
    val item = playback.currentItem ?: return
    val tokens = SonoraTheme.tokens
    val shapesCfg = tokens.themeConfig.shapeTargets
    var dragH by remember { mutableFloatStateOf(0f) }
    var dragV by remember { mutableFloatStateOf(0f) }
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val artShapeId = remember(shapesCfg.miniPlayerArt, shapesCfg.randomPerSong, item.trackId) {
        SonoraShapes.resolveForTrack(shapesCfg.miniPlayerArt, shapesCfg.randomPerSong, item.trackId)
    }
    val artShape = remember(artShapeId, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(artShapeId, tokens.themeConfig.cornerScale)
    }

    with(sharedTransitionScope) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHighest,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = 10.dp,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .clip(MaterialTheme.shapes.extraLarge)
                .pointerInput(item.instanceId) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragH = 0f },
                        onHorizontalDrag = { _, amount -> dragH += amount },
                        onDragEnd = {
                            if (dragH < -90f) onNext()
                            else if (dragH > 90f) onPrevious()
                            dragH = 0f
                        }
                    )
                }
                .pointerInput(item.instanceId) {
                    detectVerticalDragGestures(
                        onDragStart = { dragV = 0f },
                        onVerticalDrag = { _, amount -> dragV += amount },
                        onDragEnd = {
                            if (dragV < -60f) onExpand()
                            dragV = 0f
                        }
                    )
                }
                .clickable(onClick = onExpand)
                .testTag("mini_player_bar")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                LinearWavyProgressIndicator(
                    progress = { progress },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    amplitude = { if (playback.isPlaying && !tokens.motion.reduceMotion) 1f else 0f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .padding(horizontal = 16.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 8.dp, top = 4.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SonoraArtwork(
                        contentUri = item.contentUri,
                        filePath = item.filePath,
                        albumId = item.albumId,
                        contentDescription = item.album.ifBlank { item.title },
                        shape = artShape,
                        iconSize = 22.dp,
                        maxDecodePx = 256,
                        onAccentColor = onAccentColor,
                        modifier = Modifier
                            .size(50.dp)
                            .sharedElement(
                                sharedContentState = rememberSharedContentState(key = "artwork_${item.instanceId}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier
                                .basicMarquee()
                                .sharedBounds(
                                    sharedContentState = rememberSharedContentState(key = "title_${item.instanceId}"),
                                    animatedVisibilityScope = animatedVisibilityScope
                                )
                        )
                        Text(
                            text = item.artist.ifBlank { item.album.ifBlank { item.formatExtension.uppercase() } },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "artist_${item.instanceId}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    MorphingPlayPauseButton(
                        isPlaying = playback.isPlaying,
                        size = 48.dp,
                        iconSize = 26.dp,
                        baseShape = shapesCfg.playButton,
                        playingShape = SonoraShapeId.CIRCLE,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = onTogglePlayPause,
                        modifier = Modifier.testTag("mini_player_play_pause")
                    )

                    SkipKickIconButton(
                        isNext = true,
                        onClick = onNext,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("mini_player_next")
                    )
                }
            }
        }
    }
}
