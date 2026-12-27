package com.example.core.designsystem

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val LIQUID_MESH_AGSL = """
uniform float2 resolution;
uniform float time;
uniform half4 colorA;
uniform half4 colorB;
uniform half4 colorC;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(resolution, float2(1.0));
    float w1 = sin(uv.x * 3.8 + time * 1.1) * cos(uv.y * 3.2 - time * 0.7);
    float w2 = cos((uv.x + uv.y) * 4.5 - time * 0.9);
    float m1 = smoothstep(-0.7, 0.9, w1);
    float m2 = smoothstep(-0.6, 0.85, w2);
    half4 mix1 = mix(colorA, colorB, half(m1));
    return mix(mix1, colorC, half(m2 * 0.55));
}
"""

/**
 * Stage D: 14 animated AGSL/Canvas background layers + 8 Blur/Glass treatments.
 * Respects reduceMotion and animationSpeed, uses real AGSL RuntimeShader on API 33+
 * for LIQUID_MESH, and real RenderEffect blur on API 31+ with safe fallback below.
 */
@Composable
fun SonoraAnimatedBackground(
    style: BackgroundLayerStyle,
    blurStyle: BlurStyle,
    isPlaying: Boolean,
    blurRadiusDp: Float = 18f,
    tintAlpha: Float = 0.72f,
    grainAmount: Float = 0.08f,
    canBlur: Boolean = false,
    reduceMotion: Boolean = false,
    animationSpeed: Float = 1f,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    background: Color,
    modifier: Modifier = Modifier,
    underlay: (@Composable () -> Unit)? = null
) {
    val activeMotion = !reduceMotion && animationSpeed > 0.05f && style != BackgroundLayerStyle.SOLID
    val cycleMs = (14000f / animationSpeed.coerceIn(0.3f, 2f)).toInt().coerceAtLeast(3000)

    val phase = if (activeMotion) {
        val inf = rememberInfiniteTransition(label = "sonora_bg_phase")
        val anim by inf.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(cycleMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "sonora_bg_rad"
        )
        if (isPlaying) anim else anim * 0.35f
    } else 0.75f

    val effectiveBlurDp = (blurRadiusDp * blurStyle.radiusScale).coerceIn(0f, 36f)
    val shouldHardwareBlur = canBlur &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        blurStyle != BlurStyle.NONE &&
        effectiveBlurDp > 0.5f

    val underlayModifier = if (shouldHardwareBlur) {
        Modifier.fillMaxSize().blur(effectiveBlurDp.dp)
    } else {
        Modifier.fillMaxSize()
    }

    val scrimAlpha = ((tintAlpha * 0.5f) + (blurStyle.tintBoost * 0.5f)).coerceIn(0.28f, 0.96f)
    val scrimTint = when (blurStyle) {
        BlurStyle.DARK_SMOKE -> Color.Black.copy(alpha = scrimAlpha)
        BlurStyle.TINTED_CHROMA -> primary.copy(alpha = (scrimAlpha * 0.42f).coerceIn(0.18f, 0.55f))
        BlurStyle.ADAPTIVE_HALO -> background.copy(alpha = (scrimAlpha * 0.85f).coerceIn(0.3f, 0.9f))
        else -> background.copy(alpha = scrimAlpha)
    }

    Box(modifier = modifier.fillMaxSize().background(background)) {
        if (underlay != null) {
            Box(modifier = underlayModifier) { underlay() }
        }

        // Animated layer (AGSL on API 33+ for LIQUID_MESH, rich Compose Canvas for all 14 styles)
        if (style == BackgroundLayerStyle.LIQUID_MESH && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val shader = remember {
                runCatching { RuntimeShader(LIQUID_MESH_AGSL) }.getOrNull()
            }
            if (shader != null) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    shader.setFloatUniform("resolution", size.width, size.height)
                    shader.setFloatUniform("time", phase)
                    shader.setColorUniform("colorA", primary.copy(alpha = 0.48f).toArgbCompat())
                    shader.setColorUniform("colorB", secondary.copy(alpha = 0.42f).toArgbCompat())
                    shader.setColorUniform("colorC", tertiary.copy(alpha = 0.40f).toArgbCompat())
                    drawRect(brush = ShaderBrush(shader))
                }
            } else {
                CanvasBackgroundLayer(style, phase, primary, secondary, tertiary, background)
            }
        } else {
            CanvasBackgroundLayer(style, phase, primary, secondary, tertiary, background)
        }

        // Blur/Glass scrim overlay (always guarantees high contrast foreground text!)
        val scrimBrush = if (blurStyle == BlurStyle.ADAPTIVE_HALO) {
            Brush.radialGradient(
                listOf(
                    primary.copy(alpha = 0.14f),
                    background.copy(alpha = scrimAlpha * 0.92f)
                )
            )
        } else {
            Brush.verticalGradient(
                listOf(
                    scrimTint.copy(alpha = (scrimAlpha * 0.82f).coerceIn(0.18f, 0.95f)),
                    scrimTint.copy(alpha = (scrimAlpha * 0.65f).coerceIn(0.16f, 0.92f)),
                    background.copy(alpha = 0.96f)
                )
            )
        }
        Box(modifier = Modifier.fillMaxSize().background(scrimBrush))

        // Subtle grain texture for GRAIN_PAPER or ACRYLIC blur style
        if (style == BackgroundLayerStyle.GRAIN_PAPER || blurStyle.showGrain || grainAmount > 0.12f) {
            val alpha = (grainAmount.coerceIn(0.03f, 0.22f))
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cols = 22
                val rows = 36
                val cw = size.width / cols
                val ch = size.height / rows
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        val h = ((r * 73 + c * 151) % 19) / 19f
                        if (h > 0.45f) {
                            drawCircle(
                                color = if ((r + c) % 2 == 0) Color.White.copy(alpha = alpha * 0.55f)
                                else Color.Black.copy(alpha = alpha * 0.45f),
                                radius = 1.4f + h * 1.4f,
                                center = Offset(c * cw + h * cw, r * ch + (1f - h) * ch)
                            )
                        }
                    }
                }
            }
        }

        // Specular rim border for CRYSTAL_EDGE glass style
        if (blurStyle.showRimBorder) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.28f),
                                Color.Transparent,
                                primary.copy(alpha = 0.25f)
                            )
                        ),
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(0.dp)
                    )
            )
        }
    }
}

private fun Color.toArgbCompat(): Int {
    val a = (alpha * 255f + 0.5f).toInt().coerceIn(0, 255)
    val r = (red * 255f + 0.5f).toInt().coerceIn(0, 255)
    val g = (green * 255f + 0.5f).toInt().coerceIn(0, 255)
    val b = (blue * 255f + 0.5f).toInt().coerceIn(0, 255)
    return (a shl 24) or (r shl 16) or (g shl 8) or b
}

@Composable
private fun CanvasBackgroundLayer(
    style: BackgroundLayerStyle,
    phase: Float,
    primary: Color,
    secondary: Color,
    tertiary: Color,
    background: Color
) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val cy = h / 2f
        val minDim = minOf(w, h)

        when (style) {
            BackgroundLayerStyle.SOLID -> drawRect(background)

            BackgroundLayerStyle.ART_GRADIENT -> {
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(primary.copy(alpha = 0.55f), background, tertiary.copy(alpha = 0.42f)),
                        start = Offset(cx + cos(phase) * w * 0.35f, 0f),
                        end = Offset(cx - cos(phase) * w * 0.35f, h)
                    )
                )
            }

            BackgroundLayerStyle.AURORA -> {
                val p = Path()
                listOf(primary to 0.28f, secondary to 0.48f, tertiary to 0.68f).forEachIndexed { idx, (c, yBase) ->
                    p.reset()
                    p.moveTo(0f, h * yBase)
                    val steps = 16
                    for (i in 0..steps) {
                        val x = w * i / steps
                        val y = h * yBase + sin(i * 0.65f + phase + idx * 1.4f) * h * 0.08f
                        p.lineTo(x, y)
                    }
                    p.lineTo(w, h)
                    p.lineTo(0f, h)
                    p.close()
                    drawPath(p, c.copy(alpha = 0.26f))
                }
            }

            BackgroundLayerStyle.LIQUID_MESH -> {
                drawCircle(
                    Brush.radialGradient(listOf(primary.copy(alpha = 0.55f), Color.Transparent)),
                    radius = minDim * 0.72f,
                    center = Offset(cx + sin(phase) * w * 0.26f, h * 0.28f + cos(phase) * h * 0.1f)
                )
                drawCircle(
                    Brush.radialGradient(listOf(secondary.copy(alpha = 0.48f), Color.Transparent)),
                    radius = minDim * 0.65f,
                    center = Offset(cx - cos(phase) * w * 0.28f, h * 0.62f + sin(phase) * h * 0.12f)
                )
                drawCircle(
                    Brush.radialGradient(listOf(tertiary.copy(alpha = 0.42f), Color.Transparent)),
                    radius = minDim * 0.55f,
                    center = Offset(cx + sin(phase * 1.3f) * w * 0.2f, h * 0.85f)
                )
            }

            BackgroundLayerStyle.VINYL_GROOVES -> {
                rotate(degrees = (phase * 180f / PI.toFloat()) * 0.5f, pivot = Offset(cx, cy)) {
                    for (i in 1..14) {
                        val r = minDim * (0.14f + i * 0.06f)
                        val col = if (i % 3 == 0) primary else secondary
                        drawCircle(
                            color = col.copy(alpha = 0.14f + (i % 2) * 0.08f),
                            radius = r,
                            center = Offset(cx, cy),
                            style = Stroke(width = 2.5f)
                        )
                    }
                }
            }

            BackgroundLayerStyle.NEBULA -> {
                listOf(
                    Triple(primary, 0.22f, 0.25f),
                    Triple(tertiary, 0.78f, 0.38f),
                    Triple(secondary, 0.42f, 0.72f),
                    Triple(primary, 0.82f, 0.82f)
                ).forEachIndexed { idx, (c, xf, yf) ->
                    val dx = sin(phase + idx * 1.7f) * w * 0.09f
                    val dy = cos(phase * 0.8f + idx * 1.2f) * h * 0.06f
                    drawCircle(
                        Brush.radialGradient(listOf(c.copy(alpha = 0.45f), Color.Transparent)),
                        radius = minDim * (0.5f + (idx % 2) * 0.18f),
                        center = Offset(w * xf + dx, h * yf + dy)
                    )
                }
            }

            BackgroundLayerStyle.EQUALIZER_GLOW -> {
                val pulse = 0.72f + 0.28f * kotlin.math.abs(sin(phase * 2f))
                drawCircle(
                    Brush.radialGradient(listOf(primary.copy(alpha = 0.45f * pulse), Color.Transparent)),
                    radius = minDim * 0.8f * pulse,
                    center = Offset(cx, cy * 0.85f)
                )
                val barCount = 12
                val bw = w / (barCount * 1.5f)
                for (i in 0 until barCount) {
                    val mag = 0.2f + 0.8f * kotlin.math.abs(sin(phase * 1.5f + i * 0.55f))
                    val bh = h * 0.32f * mag
                    val bx = (i + 0.25f) * (w / barCount)
                    drawRect(
                        color = (if (i % 2 == 0) secondary else tertiary).copy(alpha = 0.22f),
                        topLeft = Offset(bx, h - bh),
                        size = androidx.compose.ui.geometry.Size(bw, bh)
                    )
                }
            }

            BackgroundLayerStyle.STARFIELD -> {
                for (i in 0 until 54) {
                    val sx = ((i * 197 + 41) % 100) / 100f * w
                    val baseY = ((i * 131 + 17) % 100) / 100f * h
                    val drift = ((phase / (2f * PI.toFloat())) * h * 0.18f * (0.5f + (i % 3) * 0.3f))
                    val sy = (baseY + drift) % h
                    val twinkle = 0.25f + 0.65f * kotlin.math.abs(sin(phase + i * 0.8f))
                    val col = when (i % 3) {
                        0 -> Color.White
                        1 -> primary
                        else -> tertiary
                    }
                    drawCircle(col.copy(alpha = twinkle * 0.55f), radius = 1.6f + (i % 4), center = Offset(sx, sy))
                }
            }

            BackgroundLayerStyle.PRISM_WAVES -> {
                val waves = listOf(primary, secondary, tertiary, primary.copy(alpha = 0.7f))
                waves.forEachIndexed { idx, col ->
                    val p = Path()
                    val yOff = h * (0.2f + idx * 0.18f)
                    p.moveTo(0f, yOff)
                    for (i in 0..24) {
                        val x = w * i / 24f
                        val y = yOff + sin(i * 0.45f + phase * (1f + idx * 0.15f) + idx) * h * 0.05f
                        p.lineTo(x, y)
                    }
                    drawPath(p, col.copy(alpha = 0.35f), style = Stroke(width = 16f - idx * 2f))
                }
            }

            BackgroundLayerStyle.GRAIN_PAPER -> {
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            primary.copy(alpha = 0.32f),
                            secondary.copy(alpha = 0.22f),
                            background
                        )
                    )
                )
            }

            BackgroundLayerStyle.BOKEH_LIGHTS -> {
                for (i in 0 until 14) {
                    val bx = ((i * 73 + 29) % 100) / 100f * w + sin(phase + i) * 28f
                    val by = ((i * 47 + 13) % 100) / 100f * h + cos(phase * 0.7f + i) * 28f
                    val br = minDim * (0.06f + (i % 4) * 0.045f)
                    val col = when (i % 3) { 0 -> primary; 1 -> secondary; else -> tertiary }
                    drawCircle(col.copy(alpha = 0.18f), radius = br, center = Offset(bx, by))
                    drawCircle(col.copy(alpha = 0.22f), radius = br, center = Offset(bx, by), style = Stroke(2f))
                }
            }

            BackgroundLayerStyle.TOPOGRAPHY -> {
                for (ring in 1..10) {
                    val p = Path()
                    val baseR = minDim * (0.12f + ring * 0.075f)
                    for (step in 0..36) {
                        val a = step * 2.0 * PI / 36.0
                        val wobble = sin(a * 3 + phase + ring * 0.45f) * 18f + cos(a * 5 - phase) * 10f
                        val r = baseR + wobble
                        val px = cx + (cos(a) * r).toFloat()
                        val py = cy + (sin(a) * r * 1.25f).toFloat()
                        if (step == 0) p.moveTo(px, py) else p.lineTo(px, py)
                    }
                    p.close()
                    drawPath(
                        p,
                        (if (ring % 2 == 0) primary else tertiary).copy(alpha = 0.22f),
                        style = Stroke(width = 2.2f)
                    )
                }
            }

            BackgroundLayerStyle.RADAR_RIPPLES -> {
                val frac = (phase / (2f * PI.toFloat()))
                for (i in 0 until 5) {
                    val t = (frac + i / 5f) % 1f
                    val r = minDim * 0.95f * t
                    drawCircle(
                        color = (if (i % 2 == 0) primary else secondary).copy(alpha = (1f - t) * 0.45f),
                        radius = r,
                        center = Offset(cx, cy * 0.85f),
                        style = Stroke(width = 4f)
                    )
                }
            }

            BackgroundLayerStyle.KALEIDO_SHAPES -> {
                val deg = phase * 180f / PI.toFloat()
                listOf(primary to 0.72f, secondary to 0.54f, tertiary to 0.36f).forEachIndexed { idx, (col, scale) ->
                    rotate(degrees = if (idx % 2 == 0) deg else -deg * 0.7f, pivot = Offset(cx, cy)) {
                        val half = minDim * scale * 0.5f
                        drawRoundRect(
                            color = col.copy(alpha = 0.24f),
                            topLeft = Offset(cx - half, cy - half),
                            size = androidx.compose.ui.geometry.Size(half * 2f, half * 2f),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(half * 0.42f, half * 0.42f)
                        )
                    }
                }
            }
        }
    }
}
