package com.example.feature.splash

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class NoteParticle(
    val startAngleRad: Float,
    val startDistFactor: Float,
    val controlAngleOffset: Float,
    val sizeDp: Float,
    val startRotation: Float,
    val isBeamed: Boolean
)

/**
 * Phase 9 cold-start splash overlay:
 * Musical notes drift along smooth Bezier curves and converge into the Sonora emblem + wordmark.
 * Plays ~1.2s once on cold launch, tap anywhere to skip, respects system remove-animations.
 */
@Composable
fun SplashOverlay(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val motion = SonoraTheme.tokens.motion
    val progress = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }

    val notes = remember {
        listOf(
            NoteParticle(0.15f, 0.72f, 0.55f, 16f, -26f, false),
            NoteParticle(0.82f, 0.85f, -0.45f, 22f, 22f, true),
            NoteParticle(1.55f, 0.68f, 0.6f, 14f, -18f, false),
            NoteParticle(2.25f, 0.88f, -0.5f, 20f, 28f, true),
            NoteParticle(2.95f, 0.75f, 0.4f, 15f, -32f, false),
            NoteParticle(3.75f, 0.82f, -0.6f, 19f, 16f, true),
            NoteParticle(4.45f, 0.70f, 0.5f, 13f, -22f, false),
            NoteParticle(5.25f, 0.84f, -0.4f, 21f, 30f, false),
            NoteParticle(5.85f, 0.65f, 0.45f, 16f, -14f, true)
        )
    }

    LaunchedEffect(motion.reduceMotion) {
        if (motion.reduceMotion) {
            progress.snapTo(1f)
            delay(320L)
            onFinished()
        } else {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 980, easing = FastOutSlowInEasing)
            )
            delay(180L)
            exitAlpha.animateTo(0f, animationSpec = tween(durationMillis = 220))
            onFinished()
        }
    }

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val bgTop = MaterialTheme.colorScheme.surfaceContainerLowest
    val bgBottom = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val wordmarkProgress = ((progress.value - 0.35f) / 0.65f).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .alpha(exitAlpha.value)
            .background(Brush.verticalGradient(listOf(bgTop, bgBottom)))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .testTag("splash_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f - 32.dp.toPx())
            val maxRadius = minOf(size.width, size.height) * 0.56f
            val t = progress.value

            notes.forEachIndexed { idx, note ->
                val localT = ((t - idx * 0.025f) / 0.78f).coerceIn(0f, 1f)
                val eased = 1f - (1f - localT) * (1f - localT) * (1f - localT)
                val startR = maxRadius * note.startDistFactor
                val p0 = Offset(
                    center.x + cos(note.startAngleRad) * startR,
                    center.y + sin(note.startAngleRad) * startR
                )
                val controlAngle = note.startAngleRad + note.controlAngleOffset
                val p1 = Offset(
                    center.x + cos(controlAngle) * (startR * 0.58f),
                    center.y + sin(controlAngle) * (startR * 0.58f)
                )
                val p2 = center

                val inv = 1f - eased
                val pos = Offset(
                    x = inv * inv * p0.x + 2f * inv * eased * p1.x + eased * eased * p2.x,
                    y = inv * inv * p0.y + 2f * inv * eased * p1.y + eased * eased * p2.y
                )

                val noteAlpha = (sin(localT * PI).toFloat() * 0.9f).coerceIn(0f, 0.9f)
                val noteColor = when (idx % 3) {
                    0 -> primary
                    1 -> secondary
                    else -> tertiary
                }.copy(alpha = noteAlpha)

                val rot = note.startRotation * (1f - eased)
                val pxSize = note.sizeDp.dp.toPx() * (0.7f + 0.35f * (1f - eased))
                if (noteAlpha > 0.02f) {
                    drawMusicNote(pos, pxSize, rot, noteColor, note.isBeamed)
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier
                .padding(bottom = 24.dp)
                .graphicsLayer {
                    val s = 0.76f + 0.24f * wordmarkProgress
                    scaleX = s
                    scaleY = s
                    alpha = wordmarkProgress
                }
        ) {
            Surface(
                shape = SonoraExpressiveShapes.Cookie9Shape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 10.dp,
                modifier = Modifier.size(92.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Canvas(modifier = Modifier.size(44.dp)) {
                        drawMusicNote(
                            center = Offset(size.width * 0.5f, size.height * 0.52f),
                            sizePx = size.width * 0.48f,
                            rotationDeg = -6f,
                            color = Color.White,
                            beamed = true
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

private fun DrawScope.drawMusicNote(
    center: Offset,
    sizePx: Float,
    rotationDeg: Float,
    color: Color,
    beamed: Boolean
) {
    rotate(degrees = rotationDeg, pivot = center) {
        val headR = sizePx * 0.24f
        if (beamed) {
            val leftHead = Offset(center.x - sizePx * 0.30f, center.y + sizePx * 0.28f)
            val rightHead = Offset(center.x + sizePx * 0.24f, center.y + sizePx * 0.16f)
            drawCircle(color = color, radius = headR, center = leftHead)
            drawCircle(color = color, radius = headR, center = rightHead)
            val stemW = sizePx * 0.10f
            drawLine(
                color = color,
                start = Offset(leftHead.x + headR * 0.7f, leftHead.y),
                end = Offset(leftHead.x + headR * 0.7f, leftHead.y - sizePx * 0.72f),
                strokeWidth = stemW
            )
            drawLine(
                color = color,
                start = Offset(rightHead.x + headR * 0.7f, rightHead.y),
                end = Offset(rightHead.x + headR * 0.7f, rightHead.y - sizePx * 0.68f),
                strokeWidth = stemW
            )
            drawLine(
                color = color,
                start = Offset(leftHead.x + headR * 0.7f, leftHead.y - sizePx * 0.70f),
                end = Offset(rightHead.x + headR * 0.7f, rightHead.y - sizePx * 0.66f),
                strokeWidth = stemW * 1.45f
            )
        } else {
            val head = Offset(center.x - sizePx * 0.08f, center.y + sizePx * 0.24f)
            drawCircle(color = color, radius = headR * 1.08f, center = head)
            val stemX = head.x + headR * 0.78f
            val stemTop = head.y - sizePx * 0.78f
            drawLine(
                color = color,
                start = Offset(stemX, head.y),
                end = Offset(stemX, stemTop),
                strokeWidth = sizePx * 0.11f
            )
            val flag = Path().apply {
                moveTo(stemX, stemTop)
                quadraticTo(
                    stemX + sizePx * 0.42f, stemTop + sizePx * 0.16f,
                    stemX + sizePx * 0.28f, stemTop + sizePx * 0.48f
                )
            }
            drawPath(path = flag, color = color, style = androidx.compose.ui.graphics.drawscope.Stroke(width = sizePx * 0.11f))
        }
    }
}
