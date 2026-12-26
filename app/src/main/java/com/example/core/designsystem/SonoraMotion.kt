package com.example.core.designsystem

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Squash-on-press + bouncy spring release + subtle corner morph + tactile haptics.
 * Always keeps at least 48dp minimum interactive component size and respects reduceMotion.
 */
fun Modifier.expressivePress(
    interactionSource: MutableInteractionSource,
    enableHaptics: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val tokens = SonoraTheme.tokens
    val motion = tokens.motion
    val haptics = LocalHapticFeedback.current
    val scale by animateFloatAsState(
        targetValue = if (pressed) motion.effectivePressScale else 1f,
        animationSpec = motion.expressiveSpring(),
        label = "expressive_press_scale"
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = {
                if (enableHaptics && tokens.themeConfig.hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
        )
}

/**
 * Staggered entrance animation for list rows and grid cards.
 * Caps delay so long lists stay snappy and always disables cleanly when reduceMotion is active.
 */
@Composable
fun ExpressiveStaggerItem(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val motion = SonoraTheme.tokens.motion
    if (motion.reduceMotion || motion.effectiveStaggerMs == 0 || index > 14) {
        Box(modifier = modifier) { content() }
        return
    }
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay((index.coerceAtMost(10) * motion.effectiveStaggerMs).toLong())
        visible = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = motion.spatialDurationMs.coerceAtLeast(120)),
        label = "stagger_alpha"
    )
    val offsetY by animateFloatAsState(
        targetValue = if (visible) 0f else 28f,
        animationSpec = motion.expressiveSpring(),
        label = "stagger_y"
    )
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationY = offsetY
        }
    ) {
        content()
    }
}

/**
 * High-contrast morphing Play/Pause button using real MaterialShapes / Morph,
 * vibrant primary/onPrimary contrast, press squash, and optional slow rotation while playing.
 */
@Composable
fun MorphingPlayPauseButton(
    isPlaying: Boolean,
    size: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    baseShape: SonoraShapeId? = null,
    playingShape: SonoraShapeId = SonoraShapeId.CIRCLE,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    iconSize: Dp = size * 0.50f,
    rotateWhilePlaying: Boolean? = null
) {
    val tokens = SonoraTheme.tokens
    val motion = tokens.motion
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val idleShape = baseShape ?: tokens.themeConfig.shapeTargets.playButton
    val shouldRotate = rotateWhilePlaying ?: tokens.themeConfig.shapeTargets.rotateWhilePlaying

    val inf = rememberInfiniteTransition(label = "play_btn_spin")
    val spinDeg by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(18000, easing = LinearEasing), RepeatMode.Restart),
        label = "play_btn_angle"
    )
    val activeSpin = if (isPlaying && shouldRotate && !motion.reduceMotion) spinDeg else 0f

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) motion.effectivePressScale * 0.96f else 1f,
        animationSpec = motion.expressiveSpring(),
        label = "play_press_scale"
    )

    val morphShape = rememberMorphingShape(
        fromShape = idleShape,
        toShape = playingShape,
        morphed = isPlaying,
        rotationDeg = activeSpin
    )

    val bg by animateColorAsState(
        targetValue = containerColor,
        animationSpec = tween(if (motion.reduceMotion) 0 else 220),
        label = "play_bg"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(morphShape)
            .background(bg)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (tokens.themeConfig.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isPlaying,
            transitionSpec = {
                scaleIn(motion.expressiveSpring()) togetherWith scaleOut(motion.expressiveSpring())
            },
            label = "morph_play_icon"
        ) { playing ->
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playing) "Pause" else "Play",
                tint = contentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Skip Next / Previous icon button that kicks sharply in its direction with spring snap-back.
 */
@Composable
fun SkipKickIconButton(
    isNext: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    iconSize: Dp = 28.dp,
    tint: Color = MaterialTheme.colorScheme.onSurface
) {
    val tokens = SonoraTheme.tokens
    val motion = tokens.motion
    val haptics = LocalHapticFeedback.current
    var kicking by remember { mutableStateOf(false) }

    LaunchedEffect(kicking) {
        if (kicking) {
            delay(110)
            kicking = false
        }
    }

    val kickX by animateFloatAsState(
        targetValue = if (kicking) (if (isNext) motion.effectiveKickPx else -motion.effectiveKickPx) else 0f,
        animationSpec = motion.expressiveSpring(),
        label = "skip_kick"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (kicking) 0.9f else 1f,
        animationSpec = motion.expressiveSpring(),
        label = "skip_scale"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(size)
            .clickable {
                kicking = true
                if (tokens.themeConfig.hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (isNext) Icons.Rounded.SkipNext else Icons.Rounded.SkipPrevious,
            contentDescription = if (isNext) "Next" else "Previous",
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .offset { IntOffset(kickX.roundToInt(), 0) }
                .scale(pressScale)
        )
    }
}

/**
 * Favorite heart button with spring burst + radiating dots animation.
 */
@Composable
fun FavoriteBurstButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconSize: Dp = 28.dp
) {
    val tokens = SonoraTheme.tokens
    val motion = tokens.motion
    val haptics = LocalHapticFeedback.current
    var bursting by remember { mutableStateOf(false) }
    var burstProgress by remember { mutableFloatStateOf(0f) }

    val animProgress by animateFloatAsState(
        targetValue = if (bursting) 1f else 0f,
        animationSpec = tween(if (motion.reduceMotion) 0 else 420),
        label = "fav_burst_progress"
    )
    LaunchedEffect(bursting) {
        if (bursting) {
            delay(430)
            bursting = false
        }
    }
    burstProgress = animProgress

    val scale by animateFloatAsState(
        targetValue = if (bursting) 1.32f else 1f,
        animationSpec = motion.expressiveSpring(),
        label = "fav_scale"
    )
    val tint by animateColorAsState(
        targetValue = if (isFavorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "fav_tint"
    )

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clickable {
                if (!isFavorite) bursting = true
                if (tokens.themeConfig.hapticsEnabled) {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        if (bursting && !motion.reduceMotion) {
            val dotColor = MaterialTheme.colorScheme.tertiary
            val dotColor2 = MaterialTheme.colorScheme.primary
            Canvas(modifier = Modifier.size(48.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val r = (size.minDimension * 0.24f) + burstProgress * (size.minDimension * 0.26f)
                val alpha = (1f - burstProgress).coerceIn(0f, 1f)
                val count = 8
                for (i in 0 until count) {
                    val ang = (2.0 * PI * i / count)
                    val px = cx + cos(ang).toFloat() * r
                    val py = cy + sin(ang).toFloat() * r
                    drawCircle(
                        color = (if (i % 2 == 0) dotColor else dotColor2).copy(alpha = alpha),
                        radius = (4.5f * (1f - burstProgress * 0.4f)).coerceAtLeast(1.5f),
                        center = Offset(px, py)
                    )
                }
            }
        }
        Icon(
            imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Favorite",
            tint = tint,
            modifier = Modifier
                .size(iconSize)
                .scale(scale)
        )
    }
}

/**
 * Expressive filled tonal chip using the user's tab shape target (no thin webby outlines!).
 * Squashes on press, springs on release, high-contrast selected vs unselected roles.
 */
@Composable
fun ExpressiveTonalChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    selectedContainerColor: Color = MaterialTheme.colorScheme.primary,
    selectedContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    unselectedContainerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    unselectedContentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val tokens = SonoraTheme.tokens
    val motion = tokens.motion
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (pressed) motion.effectivePressScale else 1f,
        animationSpec = motion.expressiveSpring(),
        label = "chip_scale"
    )
    val corner by animateDpAsState(
        targetValue = when {
            pressed -> 10.dp
            selected -> 24.dp
            else -> 14.dp
        },
        animationSpec = motion.expressiveSpring(),
        label = "chip_corner"
    )
    val bg by animateColorAsState(
        targetValue = if (selected) selectedContainerColor else unselectedContainerColor,
        animationSpec = tween(if (motion.reduceMotion) 0 else 180),
        label = "chip_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) selectedContentColor else unselectedContentColor,
        animationSpec = tween(if (motion.reduceMotion) 0 else 180),
        label = "chip_fg"
    )

    Surface(
        color = bg,
        contentColor = fg,
        shape = RoundedCornerShape(corner),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(corner))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (tokens.themeConfig.hapticsEnabled) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onClick()
                }
            )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            leadingIcon?.invoke()
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Connected Material 3 Expressive ButtonGroup where pressed buttons widen while neighbors shrink.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ExpressiveConnectedButtonGroup(
    options: List<T>,
    selectedOption: T,
    labelFor: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    ButtonGroup(
        overflowIndicator = {},
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)
    ) {
        options.forEachIndexed { index, option ->
            val checked = option == selectedOption
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = checked,
                        onCheckedChange = { if (it) onSelect(option) },
                        shapes = when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                        colors = ToggleButtonDefaults.colors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            checkedContainerColor = MaterialTheme.colorScheme.primary,
                            checkedContentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = labelFor(option),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                menuContent = {}
            )
        }
    }
}

/**
 * Expressive bold title header that collapses smoothly on scroll, keeping top space tight.
 */
@Composable
fun ExpressiveScreenHeader(
    title: String,
    subtitle: String? = null,
    collapseFraction: Float = 0f,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    val f = collapseFraction.coerceIn(0f, 1f)
    val scale = 1f - 0.18f * f
    val topPad = (6f - 2f * f).dp
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topPad, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
                },
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank() && f < 0.7f) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.graphicsLayer { alpha = (1f - f / 0.7f).coerceIn(0f, 1f) }
                )
            }
        }
        trailing?.invoke()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveLoadingOrb(
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    LoadingIndicator(
        modifier = modifier.size(size),
        color = color
    )
}
