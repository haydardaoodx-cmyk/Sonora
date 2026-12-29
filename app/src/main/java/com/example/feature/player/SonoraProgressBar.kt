package com.example.feature.player

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.ProgressBarStyleId
import com.example.core.designsystem.SonoraColorEngine
import com.example.core.designsystem.SonoraTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Unified interactive progress / seek bar supporting all 12 selectable styles,
 * bookmark moment dots, and A-B loop segment highlights across every Now Playing design.
 */
@Composable
fun SonoraProgressBar(
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    style: ProgressBarStyleId = SonoraTheme.tokens.themeConfig.progressBarStyle,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f),
    thumbColor: Color = activeColor,
    isPlaying: Boolean = true,
    enabled: Boolean = true,
    interactive: Boolean = true,
    height: Dp = 48.dp,
    bookmarkFractions: List<Float> = emptyList(),
    loopStartFraction: Float? = null,
    loopEndFraction: Float? = null,
    testTag: String = "np_seek_bar"
) {
    val reduceMotion = SonoraTheme.tokens.motion.reduceMotion
    val clampedValue = value.coerceIn(0f, 1f)
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(clampedValue) }
    val displayFraction = if (isDragging) dragFraction else clampedValue

    val waveAnimated = (style == ProgressBarStyleId.WAVY_PILL || style == ProgressBarStyleId.SQUIGGLE_GLOW) &&
        isPlaying && !reduceMotion && interactive
    val phase = if (waveAnimated) {
        val infinite = rememberInfiniteTransition(label = "sonora_progress_wave")
        val p by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        )
        p
    } else {
        0f
    }

    val accentGlow = remember(activeColor, thumbColor) {
        SonoraColorEngine.lerpOklab(activeColor, thumbColor, 0.45f)
    }

    val gestureModifier = if (interactive && enabled) {
        Modifier
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onValueChange(frac)
                    onValueChangeFinished?.invoke()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange(dragFraction)
                    },
                    onDragEnd = {
                        isDragging = false
                        onValueChangeFinished?.invoke()
                    },
                    onDragCancel = {
                        isDragging = false
                        onValueChangeFinished?.invoke()
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                        onValueChange(dragFraction)
                    }
                )
            }
    } else {
        Modifier
    }

    val reusablePath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .testTag(testTag)
            .semantics {
                if (interactive) {
                    contentDescription = "Playback progress"
                    progressBarRangeInfo = ProgressBarRangeInfo(displayFraction, 0f..1f)
                    if (enabled) {
                        setProgress { target ->
                            onValueChange(target.coerceIn(0f, 1f))
                            onValueChangeFinished?.invoke()
                            true
                        }
                    }
                }
            }
            .then(gestureModifier),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            val w = size.width
            val h = size.height
            val pad = if (interactive) 8.dp.toPx() else 3.dp.toPx()
            val trackStart = pad
            val trackEnd = (w - pad).coerceAtLeast(trackStart + 1f)
            val trackW = trackEnd - trackStart
            val cy = h / 2f
            val thumbX = trackStart + trackW * displayFraction
            val thumbBoost = if (isDragging) 1.25f else 1f

            // Highlight A-B loop segment underneath when active
            if (loopStartFraction != null && loopEndFraction != null && loopEndFraction > loopStartFraction) {
                val lx1 = trackStart + trackW * loopStartFraction.coerceIn(0f, 1f)
                val lx2 = trackStart + trackW * loopEndFraction.coerceIn(0f, 1f)
                drawRoundRect(
                    color = accentGlow.copy(alpha = 0.28f),
                    topLeft = Offset(lx1, cy - 11.dp.toPx()),
                    size = Size((lx2 - lx1).coerceAtLeast(4f), 22.dp.toPx()),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }

            when (style) {
                ProgressBarStyleId.WAVY_PILL -> {
                    val strokeW = (if (interactive) 5.dp else 3.5.dp).toPx()
                    val amp = (if (isPlaying && !reduceMotion) 3.8.dp else 1.2.dp).toPx()
                    val gap = (if (interactive) 10.dp else 5.dp).toPx()
                    val activeEnd = (thumbX - gap).coerceAtLeast(trackStart)
                    if (activeEnd > trackStart + 1f) {
                        reusablePath.reset()
                        val steps = 36
                        for (i in 0..steps) {
                            val t = i.toFloat() / steps
                            val x = trackStart + (activeEnd - trackStart) * t
                            val y = cy + sin((x / 22.dp.toPx()) * PI.toFloat() - phase) * amp
                            if (i == 0) reusablePath.moveTo(x, y) else reusablePath.lineTo(x, y)
                        }
                        drawPath(reusablePath, activeColor, style = Stroke(strokeW, cap = StrokeCap.Round))
                    }
                    val restStart = (thumbX + gap).coerceAtMost(trackEnd)
                    if (restStart < trackEnd) {
                        drawLine(inactiveColor, Offset(restStart, cy), Offset(trackEnd, cy), strokeW * 0.85f, StrokeCap.Round)
                    }
                    drawLine(
                        color = thumbColor,
                        start = Offset(thumbX, cy - 11.dp.toPx() * thumbBoost),
                        end = Offset(thumbX, cy + 11.dp.toPx() * thumbBoost),
                        strokeWidth = 3.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                ProgressBarStyleId.THICK_CAPSULE -> {
                    val barH = (if (interactive) 14.dp else 9.dp).toPx()
                    val r = barH / 2f
                    val gap = (if (interactive) 7.dp else 4.dp).toPx()
                    val activeW = (thumbX - gap - trackStart).coerceAtLeast(0f)
                    if (activeW > 1f) {
                        drawRoundRect(activeColor, Offset(trackStart, cy - r), Size(activeW, barH), CornerRadius(r, r))
                    }
                    val restStart = (thumbX + gap).coerceAtMost(trackEnd)
                    val restW = (trackEnd - restStart).coerceAtLeast(0f)
                    if (restW > 1f) {
                        drawRoundRect(inactiveColor, Offset(restStart, cy - r), Size(restW, barH), CornerRadius(r, r))
                    }
                    drawRoundRect(
                        color = thumbColor,
                        topLeft = Offset(thumbX - 2.dp.toPx(), cy - (if (interactive) 15.dp else 10.dp).toPx() * thumbBoost),
                        size = Size(4.dp.toPx(), (if (interactive) 30.dp else 20.dp).toPx() * thumbBoost),
                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                    )
                }

                ProgressBarStyleId.MINIMAL_LINE -> {
                    val strokeW = (if (interactive) 3.dp else 2.dp).toPx()
                    drawLine(inactiveColor, Offset(trackStart, cy), Offset(trackEnd, cy), strokeW, StrokeCap.Round)
                    drawLine(activeColor, Offset(trackStart, cy), Offset(thumbX, cy), strokeW, StrokeCap.Round)
                    drawCircle(thumbColor.copy(alpha = 0.25f), radius = (if (interactive) 11.dp else 7.dp).toPx() * thumbBoost, center = Offset(thumbX, cy))
                    drawCircle(thumbColor, radius = (if (interactive) 5.5.dp else 4.dp).toPx() * thumbBoost, center = Offset(thumbX, cy))
                }

                ProgressBarStyleId.DASHED_BEATS -> {
                    val count = if (interactive) 20 else 12
                    val slotW = trackW / count
                    val dashW = slotW * 0.62f
                    val barH = (if (interactive) 9.dp else 6.dp).toPx()
                    for (i in 0 until count) {
                        val x = trackStart + i * slotW + (slotW - dashW) * 0.5f
                        val frac = (i + 0.5f) / count
                        val col = if (frac <= displayFraction) activeColor else inactiveColor
                        drawRoundRect(col, Offset(x, cy - barH / 2f), Size(dashW, barH), CornerRadius(barH / 2f, barH / 2f))
                    }
                    drawCircle(thumbColor, radius = (if (interactive) 6.dp else 4.dp).toPx() * thumbBoost, center = Offset(thumbX, cy))
                }

                ProgressBarStyleId.SQUIGGLE_GLOW -> {
                    val amp = (if (isPlaying && !reduceMotion) 4.6.dp else 2.2.dp).toPx()
                    reusablePath.reset()
                    val steps = 42
                    for (i in 0..steps) {
                        val t = i.toFloat() / steps
                        val x = trackStart + trackW * t
                        val env = sin(t * PI.toFloat()).coerceIn(0.15f, 1f)
                        val y = cy + sin(t * 18f - phase) * amp * env
                        if (i == 0) reusablePath.moveTo(x, y) else reusablePath.lineTo(x, y)
                    }
                    drawPath(reusablePath, inactiveColor, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
                    if (displayFraction > 0.01f) {
                        val activePath = Path()
                        val aSteps = (steps * displayFraction).roundToInt().coerceAtLeast(2)
                        for (i in 0..aSteps) {
                            val t = (i.toFloat() / aSteps) * displayFraction
                            val x = trackStart + trackW * t
                            val env = sin(t * PI.toFloat()).coerceIn(0.15f, 1f)
                            val y = cy + sin(t * 18f - phase) * amp * env
                            if (i == 0) activePath.moveTo(x, y) else activePath.lineTo(x, y)
                        }
                        drawPath(activePath, activeColor.copy(alpha = 0.28f), style = Stroke(11.dp.toPx(), cap = StrokeCap.Round))
                        drawPath(activePath, activeColor, style = Stroke(3.8.dp.toPx(), cap = StrokeCap.Round))
                    }
                    drawCircle(thumbColor, radius = (if (interactive) 6.dp else 4.dp).toPx() * thumbBoost, center = Offset(thumbX, cy))
                }

                ProgressBarStyleId.EQUALIZER_BARS -> {
                    val bars = if (interactive) 28 else 16
                    val slotW = trackW / bars
                    val barW = (slotW * 0.54f).coerceAtLeast(2.dp.toPx())
                    val maxH = (if (interactive) 22.dp else 14.dp).toPx()
                    for (i in 0 until bars) {
                        val frac = i.toFloat() / (bars - 1).coerceAtLeast(1)
                        val pattern = 0.30f + 0.70f * abs(sin(i * 1.17f + cos(i * 0.63f)))
                        val bh = (maxH * pattern).coerceAtLeast(4.dp.toPx())
                        val x = trackStart + i * slotW + (slotW - barW) * 0.5f
                        drawRoundRect(
                            color = if (frac <= displayFraction) activeColor else inactiveColor,
                            topLeft = Offset(x, cy - bh / 2f),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                        )
                    }
                }

                ProgressBarStyleId.STEPPED_BLOCKS -> {
                    val blocks = if (interactive) 14 else 9
                    val slotW = trackW / blocks
                    val blockW = slotW * 0.78f
                    val bh = (if (interactive) 10.dp else 7.dp).toPx()
                    for (i in 0 until blocks) {
                        val x = trackStart + i * slotW + (slotW - blockW) * 0.5f
                        val startFrac = i.toFloat() / blocks
                        val endFrac = (i + 1f) / blocks
                        drawRoundRect(inactiveColor, Offset(x, cy - bh / 2f), Size(blockW, bh), CornerRadius(3.dp.toPx(), 3.dp.toPx()))
                        if (displayFraction > startFrac) {
                            val local = ((displayFraction - startFrac) / (endFrac - startFrac)).coerceIn(0f, 1f)
                            drawRoundRect(activeColor, Offset(x, cy - bh / 2f), Size(blockW * local, bh), CornerRadius(3.dp.toPx(), 3.dp.toPx()))
                        }
                    }
                }

                ProgressBarStyleId.DIAMOND_SCATTER -> {
                    val strokeW = (if (interactive) 3.5.dp else 2.5.dp).toPx()
                    drawLine(inactiveColor, Offset(trackStart, cy), Offset(trackEnd, cy), strokeW, StrokeCap.Round)
                    drawLine(activeColor, Offset(trackStart, cy), Offset(thumbX, cy), strokeW, StrokeCap.Round)
                    val dR = (if (interactive) 8.dp else 5.5.dp).toPx() * thumbBoost
                    reusablePath.reset()
                    reusablePath.moveTo(thumbX, cy - dR)
                    reusablePath.lineTo(thumbX + dR, cy)
                    reusablePath.lineTo(thumbX, cy + dR)
                    reusablePath.lineTo(thumbX - dR, cy)
                    reusablePath.close()
                    drawPath(reusablePath, thumbColor)
                    for (q in 1..3) {
                        val qx = trackStart + trackW * (q / 4f)
                        drawCircle(if (q / 4f <= displayFraction) thumbColor else inactiveColor, radius = 2.dp.toPx(), center = Offset(qx, cy))
                    }
                }

                ProgressBarStyleId.GRADIENT_RIBBON -> {
                    val barH = (if (interactive) 11.dp else 7.dp).toPx()
                    val r = barH / 2f
                    drawRoundRect(inactiveColor, Offset(trackStart, cy - r), Size(trackW, barH), CornerRadius(r, r))
                    val activeW = (thumbX - trackStart).coerceAtLeast(barH * 0.6f)
                    if (displayFraction > 0.005f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                listOf(activeColor, accentGlow, thumbColor),
                                startX = trackStart,
                                endX = (trackStart + activeW).coerceAtLeast(trackStart + 1f)
                            ),
                            topLeft = Offset(trackStart, cy - r),
                            size = Size(activeW.coerceAtMost(trackW), barH),
                            cornerRadius = CornerRadius(r, r)
                        )
                    }
                    drawCircle(Color.White.copy(alpha = 0.25f), radius = (if (interactive) 10.dp else 6.dp).toPx() * thumbBoost, center = Offset(thumbX, cy))
                    drawCircle(thumbColor, radius = (if (interactive) 6.dp else 4.dp).toPx() * thumbBoost, center = Offset(thumbX, cy))
                }

                ProgressBarStyleId.DUAL_MIRROR -> {
                    val bars = if (interactive) 30 else 16
                    val slotW = trackW / bars
                    val barW = (slotW * 0.5f).coerceAtLeast(1.8.dp.toPx())
                    val maxHalf = (if (interactive) 11.dp else 7.dp).toPx()
                    for (i in 0 until bars) {
                        val frac = i.toFloat() / (bars - 1).coerceAtLeast(1)
                        val wave = 0.22f + 0.78f * abs(sin(i * 0.55f + 0.6f))
                        val half = (maxHalf * wave).coerceAtLeast(2.dp.toPx())
                        val x = trackStart + i * slotW + (slotW - barW) * 0.5f
                        val c = if (frac <= displayFraction) activeColor else inactiveColor
                        drawRoundRect(c, Offset(x, cy - half), Size(barW, half * 2f), CornerRadius(barW / 2f, barW / 2f))
                    }
                }

                ProgressBarStyleId.TAPE_REEL -> {
                    val hTrack = (if (interactive) 8.dp else 5.dp).toPx()
                    drawRoundRect(inactiveColor, Offset(trackStart, cy - hTrack / 2f), Size(trackW, hTrack), CornerRadius(2.dp.toPx(), 2.dp.toPx()))
                    drawRoundRect(activeColor, Offset(trackStart, cy - hTrack / 2f), Size((thumbX - trackStart).coerceAtLeast(0f), hTrack), CornerRadius(2.dp.toPx(), 2.dp.toPx()))
                    val sprockets = if (interactive) 16 else 10
                    for (i in 0..sprockets) {
                        val sx = trackStart + trackW * (i.toFloat() / sprockets)
                        drawCircle(Color.Black.copy(alpha = 0.22f), radius = 1.4.dp.toPx(), center = Offset(sx, cy))
                    }
                    // Tape head marker
                    reusablePath.reset()
                    reusablePath.moveTo(thumbX - 5.dp.toPx(), cy - 11.dp.toPx())
                    reusablePath.lineTo(thumbX + 5.dp.toPx(), cy - 11.dp.toPx())
                    reusablePath.lineTo(thumbX + 1.5.dp.toPx(), cy + 11.dp.toPx())
                    reusablePath.lineTo(thumbX - 1.5.dp.toPx(), cy + 11.dp.toPx())
                    reusablePath.close()
                    drawPath(reusablePath, thumbColor)
                }

                ProgressBarStyleId.TICK_RULER -> {
                    val ticks = if (interactive) 28 else 16
                    for (i in 0..ticks) {
                        val frac = i.toFloat() / ticks
                        val tx = trackStart + trackW * frac
                        val major = i % 4 == 0
                        val half = (if (major) 9.dp else 4.5.dp).toPx() * (if (interactive) 1f else 0.72f)
                        drawLine(
                            color = if (frac <= displayFraction) activeColor else inactiveColor,
                            start = Offset(tx, cy - half),
                            end = Offset(tx, cy + half),
                            strokeWidth = (if (major) 2.2.dp else 1.3.dp).toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    drawLine(
                        color = thumbColor,
                        start = Offset(thumbX, cy - 14.dp.toPx() * thumbBoost),
                        end = Offset(thumbX, cy + 14.dp.toPx() * thumbBoost),
                        strokeWidth = 3.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Bookmark moment dots along the seek bar
            if (bookmarkFractions.isNotEmpty() && interactive) {
                bookmarkFractions.forEach { bf ->
                    val bx = trackStart + trackW * bf.coerceIn(0f, 1f)
                    drawCircle(color = Color.White, radius = 4.2.dp.toPx(), center = Offset(bx, cy + 13.dp.toPx()))
                    drawCircle(color = activeColor, radius = 2.8.dp.toPx(), center = Offset(bx, cy + 13.dp.toPx()))
                }
            }
        }
    }
}
