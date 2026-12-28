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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.blur
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.ui.SonoraArtwork
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val MESH_AGSL_SHADER = """
uniform float2 uRes;
uniform float uTime;
uniform float uIntensity;
layout(color) uniform half4 uColorA;
layout(color) uniform half4 uColorB;
layout(color) uniform half4 uColorC;
layout(color) uniform half4 uBase;

half4 main(float2 frag) {
    float2 uv = frag / max(uRes, float2(1.0));
    float2 p1 = float2(0.28 + 0.22 * sin(uTime * 0.7), 0.30 + 0.18 * cos(uTime * 0.5));
    float2 p2 = float2(0.75 + 0.20 * cos(uTime * 0.6), 0.42 + 0.22 * sin(uTime * 0.8));
    float2 p3 = float2(0.48 + 0.25 * sin(uTime * 0.4 + 1.5), 0.78 + 0.16 * cos(uTime * 0.65));

    float d1 = exp(-3.4 * distance(uv, p1));
    float d2 = exp(-3.2 * distance(uv, p2));
    float d3 = exp(-3.6 * distance(uv, p3));

    half4 col = uBase;
    col = mix(col, uColorA, half(d1 * uIntensity * 0.85));
    col = mix(col, uColorB, half(d2 * uIntensity * 0.80));
    col = mix(col, uColorC, half(d3 * uIntensity * 0.75));
    return col;
}
"""

private const val INK_AGSL_SHADER = """
uniform float2 uRes;
uniform float uTime;
uniform float uIntensity;
layout(color) uniform half4 uColorA;
layout(color) uniform half4 uColorB;
layout(color) uniform half4 uBase;

half4 main(float2 frag) {
    float2 uv = (frag / max(uRes, float2(1.0))) * 2.0 - 1.0;
    float t = uTime * 0.55;
    float r = length(uv);
    float angle = atan(uv.y, uv.x);
    float swirl = sin(r * 5.0 - t * 2.2 + sin(angle * 3.0 + t)) * 0.5 + 0.5;
    float ribbon = smoothstep(0.25, 0.85, swirl);
    half4 ink = mix(uColorA, uColorB, half(0.5 + 0.5 * sin(angle * 2.0 - t)));
    return mix(uBase, ink, half(ribbon * uIntensity * 0.72));
}
"""

private val ConstellationSeeds = List(28) { i ->
    val r = Random(7711L + i * 97L)
    floatArrayOf(r.nextFloat(), r.nextFloat(), (r.nextFloat() - 0.5f) * 0.16f, (r.nextFloat() - 0.5f) * 0.16f, r.nextFloat())
}

private val BokehSeeds = List(16) { i ->
    val r = Random(4421L + i * 53L)
    floatArrayOf(r.nextFloat(), r.nextFloat(), 0.08f + r.nextFloat() * 0.16f, r.nextFloat())
}

/**
 * Independent animated background layer colored from the active artwork theme.
 * Automatically pauses when the lifecycle stops, power-saver is active, or reduce-motion is enabled.
 */
@Composable
fun SonoraAnimatedBackground(
    style: BackgroundStyleId,
    modifier: Modifier = Modifier,
    intensity: Float = SonoraTheme.tokens.themeConfig.backgroundIntensity,
    speed: Float = SonoraTheme.tokens.themeConfig.backgroundSpeed,
    artUri: String? = null,
    artFilePath: String? = null,
    artAlbumId: Long? = null,
    isPlaying: Boolean = true,
    spectrumBands: FloatArray = FloatArray(0),
    active: Boolean = true
) {
    val cs = MaterialTheme.colorScheme
    val tokens = SonoraTheme.tokens
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isStarted by remember { mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isStarted = event.targetState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val powerSave = remember(context, isStarted) { isPowerSaveModeEnabled(context) }
    val shouldAnimate = active && isStarted && !tokens.motion.reduceMotion && !powerSave && style != BackgroundStyleId.DEFAULT
    val clampedIntensity = intensity.coerceIn(0f, 1f)
    val clampedSpeed = speed.coerceIn(0.1f, 2f)

    val phase = if (shouldAnimate) {
        val infinite = rememberInfiniteTransition(label = "sonora_bg_phase")
        val durationMs = (16000f / clampedSpeed).toInt().coerceIn(3200, 48000)
        val animated by infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = durationMs, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "bg_t"
        )
        animated
    } else {
        0.85f
    }

    val baseColor = if (tokens.isDark) cs.surfaceContainerLowest else cs.surfaceContainerLow
    val cA = cs.primaryContainer
    val cB = cs.tertiaryContainer
    val cC = cs.secondaryContainer
    val accentA = cs.primary
    val accentB = cs.tertiary

    if (style == BackgroundStyleId.BLURRED_ART && !artUri.isNullOrBlank()) {
        Box(modifier = modifier.fillMaxSize().background(baseColor)) {
            val scale = 1.18f + 0.10f * sin(phase)
            val tx = 28f * sin(phase * 0.7f) * clampedIntensity
            val ty = 22f * cos(phase * 0.5f) * clampedIntensity
            SonoraArtwork(
                contentUri = artUri,
                filePath = artFilePath,
                albumId = artAlbumId,
                contentDescription = null,
                shape = androidx.compose.ui.graphics.RectangleShape,
                maxDecodePx = 512,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = tx
                        translationY = ty
                        alpha = (0.35f + clampedIntensity * 0.45f).coerceIn(0.25f, 0.85f)
                    }
                    .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(46.dp) else Modifier)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                baseColor.copy(alpha = 0.25f),
                                baseColor.copy(alpha = 0.58f),
                                baseColor.copy(alpha = 0.88f)
                            )
                        )
                    )
            )
        }
        return
    }

    // Use real AGSL shaders on API 33+ for Mesh Gradient & Ink Swirl.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        (style == BackgroundStyleId.MESH_GRADIENT || style == BackgroundStyleId.INK_SWIRL)
    ) {
        val shader = remember(style) {
            runCatching {
                RuntimeShader(if (style == BackgroundStyleId.MESH_GRADIENT) MESH_AGSL_SHADER else INK_AGSL_SHADER)
            }.getOrNull()
        }
        if (shader != null) {
            Canvas(modifier = modifier.fillMaxSize()) {
                shader.setFloatUniform("uRes", size.width, size.height)
                shader.setFloatUniform("uTime", phase * 2.2f)
                shader.setFloatUniform("uIntensity", clampedIntensity)
                shader.setColorUniform("uBase", baseColor.toArgb())
                shader.setColorUniform("uColorA", accentA.toArgb())
                shader.setColorUniform("uColorB", accentB.toArgb())
                if (style == BackgroundStyleId.MESH_GRADIENT) {
                    shader.setColorUniform("uColorC", cC.toArgb())
                }
                drawRect(brush = ShaderBrush(shader))
            }
            return
        }
    }

    val reusablePath = remember { Path() }
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(baseColor)
        val w = size.width
        val h = size.height
        val alphaBoost = (0.30f + clampedIntensity * 0.55f).coerceIn(0.18f, 0.90f)

        when (style) {
            BackgroundStyleId.DEFAULT -> {
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(cA.copy(alpha = 0.45f), baseColor, cB.copy(alpha = 0.35f)),
                        start = Offset.Zero,
                        end = Offset(w, h)
                    )
                )
            }

            BackgroundStyleId.MESH_GRADIENT -> {
                val p1 = Offset(w * (0.25f + 0.22f * sin(phase)), h * (0.24f + 0.16f * cos(phase * 0.8f)))
                val p2 = Offset(w * (0.78f + 0.18f * cos(phase * 0.9f)), h * (0.45f + 0.20f * sin(phase)))
                val p3 = Offset(w * (0.45f + 0.25f * sin(phase + 1.8f)), h * (0.78f + 0.14f * cos(phase * 0.7f)))
                drawCircle(Brush.radialGradient(listOf(accentA.copy(alpha = alphaBoost * 0.65f), Color.Transparent), p1, w * 0.85f), w * 0.85f, p1)
                drawCircle(Brush.radialGradient(listOf(accentB.copy(alpha = alphaBoost * 0.60f), Color.Transparent), p2, w * 0.80f), w * 0.80f, p2)
                drawCircle(Brush.radialGradient(listOf(cC.copy(alpha = alphaBoost * 0.70f), Color.Transparent), p3, w * 0.85f), w * 0.85f, p3)
            }

            BackgroundStyleId.AURORA -> {
                for (band in 0..2) {
                    val yBase = h * (0.24f + band * 0.19f)
                    reusablePath.reset()
                    reusablePath.moveTo(0f, yBase)
                    val steps = 12
                    for (s in 0..steps) {
                        val x = w * (s.toFloat() / steps)
                        val wave = sin(s * 0.65f + phase + band * 1.4f) * h * 0.08f * (0.6f + clampedIntensity * 0.5f)
                        reusablePath.lineTo(x, yBase + wave)
                    }
                    reusablePath.lineTo(w, h)
                    reusablePath.lineTo(0f, h)
                    reusablePath.close()
                    val color = when (band) {
                        0 -> accentA
                        1 -> accentB
                        else -> cs.secondary
                    }
                    drawPath(
                        path = reusablePath,
                        brush = Brush.verticalGradient(
                            colors = listOf(color.copy(alpha = alphaBoost * 0.42f), Color.Transparent),
                            startY = yBase - h * 0.12f,
                            endY = yBase + h * 0.34f
                        )
                    )
                }
            }

            BackgroundStyleId.LIQUID_WAVES -> {
                val stepX = (w / 20f).coerceAtLeast(1f)
                for (i in 0..3) {
                    val level = h * (0.48f + i * 0.11f)
                    reusablePath.reset()
                    reusablePath.moveTo(0f, h)
                    reusablePath.lineTo(0f, level)
                    var x = 0f
                    while (x <= w + 24f) {
                        val y = level + sin((x / w) * 2f * PI.toFloat() * (1.2f + i * 0.25f) + phase * (1f + i * 0.2f)) * 34f * (0.4f + clampedIntensity)
                        reusablePath.lineTo(x, y)
                        x += stepX
                    }
                    reusablePath.lineTo(w, h)
                    reusablePath.close()
                    val tint = if (i % 2 == 0) cA else cB
                    drawPath(reusablePath, tint.copy(alpha = (0.24f + i * 0.08f) * clampedIntensity.coerceAtLeast(0.25f)))
                }
            }

            BackgroundStyleId.SYNTHWAVE_HORIZON -> {
                val horizonY = h * 0.54f
                drawRect(
                    Brush.verticalGradient(
                        listOf(cB.copy(alpha = alphaBoost * 0.72f), accentA.copy(alpha = alphaBoost * 0.48f), baseColor),
                        0f, horizonY
                    )
                )
                val sunR = w * 0.24f
                drawCircle(
                    brush = Brush.verticalGradient(listOf(accentA, accentB)),
                    radius = sunR,
                    center = Offset(w * 0.5f, horizonY - sunR * 0.3f),
                    alpha = alphaBoost
                )
                val gridColor = accentA.copy(alpha = alphaBoost * 0.48f)
                for (i in -5..5) {
                    drawLine(gridColor, Offset(w * 0.5f + i * w * 0.04f, horizonY), Offset(w * 0.5f + i * w * 0.28f, h), strokeWidth = 2f)
                }
                val offset = (phase / (2f * PI.toFloat()))
                for (i in 0..8) {
                    val t = ((i + offset) / 9f)
                    val y = horizonY + t * t * (h - horizonY)
                    drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 2f)
                }
            }

            BackgroundStyleId.FIREWORKS -> {
                val bursts = 4
                for (b in 0 until bursts) {
                    val localT = ((phase / (2f * PI.toFloat())) + b * 0.27f) % 1f
                    val cx = w * (0.20f + ((b * 0.23f) % 0.65f))
                    val cy = h * (0.22f + ((b * 0.19f) % 0.42f))
                    val maxR = w * 0.28f * (0.5f + clampedIntensity * 0.6f)
                    val color = if (b % 2 == 0) accentA else accentB
                    val fade = (1f - localT).coerceIn(0f, 1f)
                    for (r in 0..13) {
                        val a = (r.toFloat() / 14f) * 2f * PI.toFloat()
                        val d = maxR * localT
                        drawCircle(
                            color = color.copy(alpha = fade * alphaBoost * 0.9f),
                            radius = 3.5f + 2f * fade,
                            center = Offset(cx + cos(a) * d, cy + sin(a) * d)
                        )
                    }
                }
            }

            BackgroundStyleId.SPECTRUM_RINGS -> {
                val cx = w * 0.5f
                val cy = h * 0.42f
                val minDim = minOf(w, h)
                val pulse = if (isPlaying) (0.5f + 0.5f * sin(phase * 3f)) else 0.18f
                for (ring in 0..5) {
                    val band = if (spectrumBands.isNotEmpty()) spectrumBands[ring % spectrumBands.size] else pulse
                    val radius = minDim * (0.14f + ring * 0.085f + band * 0.05f * clampedIntensity)
                    drawCircle(
                        color = (if (ring % 2 == 0) accentA else accentB).copy(alpha = (0.45f - ring * 0.05f) * alphaBoost),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 3f + band * 4f)
                    )
                }
            }

            BackgroundStyleId.CONSTELLATION -> {
                val pts = ConstellationSeeds.map { seed ->
                    val x = ((seed[0] + sin(phase + seed[4] * 6f) * 0.07f + 1f) % 1f) * w
                    val y = ((seed[1] + cos(phase * 0.85f + seed[4] * 5f) * 0.07f + 1f) % 1f) * h
                    Offset(x, y)
                }
                val maxDist = minOf(w, h) * 0.28f
                for (i in pts.indices) {
                    for (j in i + 1 until pts.size) {
                        val dx = pts[i].x - pts[j].x
                        val dy = pts[i].y - pts[j].y
                        val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                        if (dist < maxDist) {
                            drawLine(
                                color = accentA.copy(alpha = (1f - dist / maxDist) * alphaBoost * 0.52f),
                                start = pts[i],
                                end = pts[j],
                                strokeWidth = 1.6f,
                                cap = StrokeCap.Round
                            )
                        }
                    }
                    drawCircle(accentB.copy(alpha = alphaBoost * 0.78f), radius = 4f, center = pts[i])
                }
            }

            BackgroundStyleId.BOKEH -> {
                BokehSeeds.forEachIndexed { idx, s ->
                    val x = ((s[0] + 0.08f * sin(phase + idx)) % 1f) * w
                    val y = ((s[1] + 0.06f * cos(phase * 0.8f + idx * 0.7f)) % 1f) * h
                    val r = minOf(w, h) * s[2] * (0.7f + clampedIntensity * 0.45f)
                    val color = if (idx % 3 == 0) accentA else if (idx % 3 == 1) accentB else cs.secondary
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = alphaBoost * 0.34f), Color.Transparent),
                            center = Offset(x, y),
                            radius = r
                        ),
                        radius = r,
                        center = Offset(x, y)
                    )
                }
            }

            BackgroundStyleId.INK_SWIRL -> {
                val cx = w * 0.5f
                val cy = h * 0.46f
                for (k in 0..4) {
                    val a = phase + k * 1.25f
                    val ox = cx + cos(a) * w * 0.22f
                    val oy = cy + sin(a * 1.2f) * h * 0.16f
                    val r = w * (0.44f + 0.08f * sin(phase + k))
                    val col = if (k % 2 == 0) accentA else accentB
                    drawCircle(
                        brush = Brush.radialGradient(listOf(col.copy(alpha = alphaBoost * 0.50f), Color.Transparent), Offset(ox, oy), r),
                        radius = r,
                        center = Offset(ox, oy)
                    )
                }
            }

            BackgroundStyleId.BLURRED_ART -> {
                drawRect(
                    Brush.linearGradient(
                        listOf(cA.copy(alpha = alphaBoost * 0.65f), baseColor, cB.copy(alpha = alphaBoost * 0.55f)),
                        Offset.Zero, Offset(w, h)
                    )
                )
            }
        }
    }
}
