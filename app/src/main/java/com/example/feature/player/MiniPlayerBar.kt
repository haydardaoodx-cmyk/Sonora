package com.example.feature.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.designsystem.SonoraTheme
import com.example.core.ui.SonoraArtwork

/**
 * Floating frosted/tonal Mini Player resting above the NavigationBar.
 * Supports tap or swipe-up to expand into Now Playing (with shared-element art/title transition)
 * and horizontal swipe to skip previous/next.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MiniPlayerBar(
    playback: PlaybackUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope,
    onExpand: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onAccentColor: (Color?) -> Unit,
    modifier: Modifier = Modifier
) {
    val item = playback.currentItem ?: return
    val motion = SonoraTheme.tokens.motion
    var dragH by remember { mutableFloatStateOf(0f) }
    var dragV by remember { mutableFloatStateOf(0f) }
    val progress = if (playback.durationMs > 0L) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val playCorner by animateDpAsState(
        targetValue = if (playback.isPlaying) 12.dp else 24.dp,
        animationSpec = motion.expressiveSpring(),
        label = "mini_play_corner"
    )

    with(sharedTransitionScope) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(
                alpha = if (SonoraTheme.tokens.canBlur) 0.92f else 0.98f
            ),
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            shape = MaterialTheme.shapes.large,
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .clip(MaterialTheme.shapes.large)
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
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    trackColor = Color.Transparent
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SonoraArtwork(
                        contentUri = item.contentUri,
                        filePath = item.filePath,
                        albumId = item.albumId,
                        contentDescription = item.album.ifBlank { item.title },
                        shape = MaterialTheme.shapes.small,
                        iconSize = 22.dp,
                        maxDecodePx = 256,
                        onAccentColor = onAccentColor,
                        modifier = Modifier
                            .size(48.dp)
                            .sharedElement(
                                sharedContentState = rememberSharedContentState(key = "artwork_${item.instanceId}"),
                                animatedVisibilityScope = animatedVisibilityScope
                            )
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.titleSmall,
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

                    // Morphing Play/Pause control
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(playCorner))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("mini_player_play_pause"),
                        contentAlignment = Alignment.Center
                    ) {
                        AnimatedContent(
                            targetState = playback.isPlaying,
                            transitionSpec = {
                                scaleIn(motion.expressiveSpring()) togetherWith scaleOut(motion.expressiveSpring())
                            },
                            label = "mini_play_icon"
                        ) { playing ->
                            Icon(
                                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(if (playing) R.string.np_pause else R.string.np_play),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onNext,
                        modifier = Modifier.testTag("mini_player_next")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = stringResource(R.string.np_next),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }
    }
}
