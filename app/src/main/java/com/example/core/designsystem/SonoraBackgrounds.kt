package com.example.core.designsystem

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.SideEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.audio.dsp.SonoraAudioMeter
import com.example.core.ui.SonoraArtwork
import dev.chrisbanes.haze.HazeDefaults
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import io.github.om252345.composemeshgradient.MeshGradient
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private const val AURORA_AGSL_SHADER = """
uniform float2 uRes;
uniform float uTime;
uniform float uIntensity;
layout(color) uniform half4 uBase;
layout(color) uniform half4 uRibbon1;
layout(color) uniform half4 uRibbon2;
layout(color) uniform half4 uRibbon3;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453123);
}

float noise(float2 p) {
    float2 i = floor(p);
    float2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + float2(1.0, 0.0));
    float c = hash(i + float2(0.0, 1.0));
    float d = hash(i + float2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

half4 main(float2 frag) {
    float2 uv = frag / max(uRes, float2(1.0));
    float n1 = noise(float2(uv.x * 2.8 + uTime * 0.14, uTime * 0.08));
    float n2 = noise(float2(uv.x * 3.5 - uTime * 0.11, 4.1 + uTime * 0.07));
    float n3 = noise(float2(uv.x * 2.2 + uTime * 0.09, 9.7 - uTime * 0.06));

    float r1 = smoothstep(0.32, 0.0, abs(uv.y - (0.30 + (n1 - 0.5) * 0.24))) * smoothstep(0.0, 0.28, uv.y) * smoothstep(1.0, 0.50, uv.y);
    float r2 = smoothstep(0.28, 0.0, abs(uv.y - (0.44 + (n2 - 0.5) * 0.28))) * smoothstep(0.05, 0.32, uv.y) * smoothstep(1.0, 0.55, uv.y);
    float r3 = smoothstep(0.26, 0.0, abs(uv.y - (0.58 + (n3 - 0.5) * 0.22))) * smoothstep(0.10, 0.40, uv.y) * smoothstep(1.0, 0.62, uv.y);

    half4 col = uBase;
    col = mix(col, uRibbon1, half(clamp(r1 * uIntensity * 0.68, 0.0, 0.85)));
    col = mix(col, uRibbon2, half(clamp(r2 * uIntensity * 0.60, 0.0, 0.80)));
    col = mix(col, uRibbon3, half(clamp(r3 * uIntensity * 0.52, 0.0, 0.72)));
    return col;
}
"""

private const val LIQUID_WARP_AGSL_SHADER = """
uniform shader content;
uniform float2 uRes;
uniform float uTime;
uniform float uIntensity;

half4 main(float2 frag) {
    float2 uv = frag / max(uRes, float2(1.0));
    float t = uTime * 0.35;
    float w = 0.045 * uIntensity;
    float2 warp = float2(
        sin(uv.y * 5.2 + t * 1.3 + cos(uv.x * 3.1 - t)) * w,
        cos(uv.x * 4.8 - t * 1.1 + sin(uv.y * 3.6 + t * 0.8)) * w
    );
    float2 samplePos = clamp(uv + warp, float2(0.02), float2(0.98)) * uRes;
    return content.eval(samplePos);
}
"""

private const val GRAIN_GRADIENT_AGSL_SHADER = """
uniform float2 uRes;
uniform float uTime;
uniform float uIntensity;
layout(color) uniform half4 uBase;
layout(color) uniform half4 uColorA;
layout(color) uniform half4 uColorB;

float grain(float2 p) {
    return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453) - 0.5;
}

half4 main(float2 frag) {
    float2 uv = frag / max(uRes, float2(1.0));
    float2 c1 = float2(0.28 + 0.14 * sin(uTime * 0.25), 0.25 + 0.12 * cos(uTime * 0.19));
    float2 c2 = float2(0.74 + 0.16 * cos(uTime * 0.21), 0.72 + 0.14 * sin(uTime * 0.23));
    float d1 = exp(-2.5 * distance(uv, c1));
    float d2 = exp(-2.3 * distance(uv, c2));
    half4 col = uBase;
    col = mix(col, uColorA, half(d1 * uIntensity * 0.75));
    col = mix(col, uColorB, half(d2 * uIntensity * 0.65));
    float g = grain(frag + float2(fract(uTime * 7.0) * 100.0, 0.0)) * 0.055;
    return half4(clamp(col.rgb + half3(g), 0.0, 1.0), 1.0);
}
"""

private val BokehLayerSeeds = List(21) { i ->
    val r = Random(5101L + i * 73L)
    val layer = i % 3 // 0 far, 1 mid, 2 near
    floatArrayOf(
        r.nextFloat(),
        r.nextFloat(),
        when (layer) {
            0 -> 0.055f + r.nextFloat() * 0.045f
            1 -> 0.095f + r.nextFloat() * 0.065f
            else -> 0.14f + r.nextFloat() * 0.08f
        },
        layer.toFloat(),
        r.nextFloat() * (2f * PI.toFloat())
    )
}

private val DustSeeds = List(42) { i ->
    val r = Random(9203L + i * 61L)
    floatArrayOf(
        r.nextFloat(),
        r.nextFloat(),
        0.008f + r.nextFloat() * 0.018f, // vertical speed
        1.8f + r.nextFloat() * 3.8f,     // radius dp
        r.nextFloat() * (2f * PI.toFloat())
    )
}

private val GrainDotSeeds = List(160) { i ->
    val r = Random(3119L + i * 29L)
    floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat())
}

/**
 * Full suite of 13 artwork-reactive, lifecycle-aware Now Playing backgrounds.
 * - Crossfades artwork palette colors smoothly over 800ms
 * - Slows gently to a stop when paused
 * - Falls back gracefully to app accent when artwork is missing/grayscale
 * - Uses API 33+ AGSL shaders with Canvas fallbacks, Haze frosted glass, Compose MeshGradient,
 *   SensorManager rotation vector tilt parallax, and lock-free Media3 PCM audio metering
 * - Respects reduceMotion, power-save mode, and off-screen active flag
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
    artworkPalette: SonoraArtworkPalette? = null,
    isPlaying: Boolean = true,
    spectrumBands: FloatArray = FloatArray(0),
    active: Boolean = true
) {
    val tokens = SonoraTheme.tokens
    val cs = MaterialTheme.colorScheme
    val isDark = tokens.isDark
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

    // Activate Media3 PCM audio metering only when an audio-reactive background is on screen
    val isAudioReactive = style == BackgroundStyleId.PARTICLE_DUST || style == BackgroundStyleId.AUDIO_WAVES
    DisposableEffect(isAudioReactive, active, isStarted) {
        val enable = isAudioReactive && active && isStarted
        if (enable) SonoraAudioMeter.backgroundActive = true
        onDispose {
            if (enable) SonoraAudioMeter.backgroundActive = false
        }
    }

    val powerSave = remember(context, isStarted) { isPowerSaveModeEnabled(context) }
    val reduceMotion = tokens.motion.reduceMotion
    val canAnimate = active && isStarted && !reduceMotion && !powerSave && style != BackgroundStyleId.SOLID_TONAL
    val clampedIntensity = intensity.coerceIn(0f, 1f)
    val clampedSpeed = speed.coerceIn(0.15f, 2f)

    // Smooth clock that decelerates gracefully to a stop when paused (zero per-frame recomposition via draw reads)
    val clockState = remember { mutableFloatStateOf(0.8f) }
    val audioRmsState = remember { mutableFloatStateOf(0f) }
    val audioBassState = remember { mutableFloatStateOf(0f) }
    val motionFactorState = remember { mutableFloatStateOf(if (isPlaying) 1f else 0f) }

    LaunchedEffect(canAnimate, isPlaying, clampedSpeed, isAudioReactive) {
        if (!canAnimate) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { nanos ->
                if (lastNanos != 0L) {
                    val dt = ((nanos - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    val targetFactor = if (isPlaying) 1f else 0f
                    motionFactorState.floatValue += (targetFactor - motionFactorState.floatValue) * (dt * 2.4f).coerceAtMost(1f)
                    val factor = motionFactorState.floatValue
                    if (factor > 0.005f) {
                        clockState.floatValue += dt * clampedSpeed * factor
                    }
                    if (isAudioReactive && isPlaying) {
                        audioRmsState.floatValue = SonoraAudioMeter.rmsLevel
                        audioBassState.floatValue = SonoraAudioMeter.bassLevel
                    } else if (isAudioReactive) {
                        audioRmsState.floatValue *= 0.90f
                        audioBassState.floatValue *= 0.90f
                    }
                }
                lastNanos = nanos
            }
        }
    }

    // Resolve palette with automatic fallback to app accent if artwork is missing/grayscale
    val palette = remember(artworkPalette, tokens.accentSeedColor) {
        if (artworkPalette != null && artworkPalette.isFromArtwork) artworkPalette
        else SonoraArtworkPalette.fromAccent(tokens.accentSeedColor)
    }

    // Dark base strictly in tone 6..12; light mode gets airy tonal base.
    val targetBase = remember(palette, isDark) {
        if (isDark) SonoraColorEngine.toneColor(palette.dominant, tone = 9f, chromaScale = 0.36f)
        else SonoraColorEngine.toneColor(palette.dominant, tone = 89f, chromaScale = 0.32f)
    }
    val targetC1 = remember(palette, isDark) {
        if (isDark) SonoraColorEngine.toneColor(palette.vibrant, tone = 28f, chromaScale = 0.85f)
        else SonoraColorEngine.toneColor(palette.vibrant, tone = 74f, chromaScale = 0.72f)
    }
    val targetC2 = remember(palette, isDark) {
        if (isDark) SonoraColorEngine.toneColor(palette.lightVibrant, tone = 34f, chromaScale = 0.78f)
        else SonoraColorEngine.toneColor(palette.lightVibrant, tone = 80f, chromaScale = 0.65f)
    }
    val targetC3 = remember(palette, isDark) {
        if (isDark) SonoraColorEngine.toneColor(palette.darkVibrant, tone = 19f, chromaScale = 0.74f)
        else SonoraColorEngine.toneColor(palette.muted, tone = 70f, chromaScale = 0.58f)
    }
    val targetC4 = remember(palette, isDark) {
        if (isDark) SonoraColorEngine.toneColor(palette.muted, tone = 24f, chromaScale = 0.62f)
        else SonoraColorEngine.toneColor(palette.lightMuted, tone = 84f, chromaScale = 0.46f)
    }

    // Dim artwork and light layers by ~45% in dark mode; keep bright & airy in light mode.
    val darkDim = if (isDark) 0.55f else 1.0f
    val effectiveIntensity = clampedIntensity * darkDim

    // Update instantly when light/dark theme flips; smoothly crossfade 800ms between tracks.
    var prevIsDark by remember { mutableStateOf(isDark) }
    val themeJustChanged = prevIsDark != isDark
    SideEffect { prevIsDark = isDark }
    val animSpec = if (reduceMotion || themeJustChanged) snap<Color>() else tween<Color>(800)
    val baseColor by animateColorAsState(targetBase, animSpec, label = "np_bg_base")
    val c1 by animateColorAsState(targetC1, animSpec, label = "np_bg_c1")
    val c2 by animateColorAsState(targetC2, animSpec, label = "np_bg_c2")
    val c3 by animateColorAsState(targetC3, animSpec, label = "np_bg_c3")
    val c4 by animateColorAsState(targetC4, animSpec, label = "np_bg_c4")

    val hasArt = !artUri.isNullOrBlank() || !artFilePath.isNullOrBlank() || (artAlbumId ?: 0L) > 0L

    when (style) {
        BackgroundStyleId.SOLID_TONAL -> {
            Box(modifier = modifier.fillMaxSize().background(baseColor))
        }

        BackgroundStyleId.ARTWORK_GLOW -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                drawRect(baseColor)
                val t = clockState.floatValue
                val w = size.width
                val h = size.height
                val screenBlend = if (isDark) BlendMode.Screen else BlendMode.SrcOver
                val alphaBoost = ((0.42f + clampedIntensity * 0.44f) * darkDim).coerceIn(0.18f, 0.86f)
                val blobs = listOf(
                    Triple(Offset(w * (0.24f + 0.22f * sin(t * 0.26f)), h * (0.22f + 0.16f * cos(t * 0.19f))), c1, maxOf(w, h) * 0.62f),
                    Triple(Offset(w * (0.78f + 0.18f * cos(t * 0.21f)), h * (0.34f + 0.20f * sin(t * 0.16f))), c2, maxOf(w, h) * 0.56f),
                    Triple(Offset(w * (0.32f + 0.24f * sin(t * 0.17f + 2.1f)), h * (0.72f + 0.16f * cos(t * 0.23f))), c3, maxOf(w, h) * 0.60f),
                    Triple(Offset(w * (0.74f + 0.16f * cos(t * 0.15f + 1.1f)), h * (0.78f + 0.14f * sin(t * 0.20f))), c4, maxOf(w, h) * 0.52f),
                    Triple(Offset(w * (0.50f + 0.18f * sin(t * 0.14f + 3.4f)), h * (0.48f + 0.18f * cos(t * 0.18f))), c1, maxOf(w, h) * 0.48f)
                )
                blobs.forEach { (center, col, radius) ->
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to col.copy(alpha = alphaBoost),
                            0.55f to col.copy(alpha = alphaBoost * 0.35f),
                            1f to Color.Transparent,
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center,
                        blendMode = screenBlend
                    )
                }
                // Subtle matte film grain overlay
                val grainAlpha = if (isDark) 0.04f else 0.025f
                GrainDotSeeds.forEach { seed ->
                    drawCircle(
                        color = (if (seed[2] > 0.5f) Color.White else Color.Black).copy(alpha = grainAlpha),
                        radius = 1.2f,
                        center = Offset(seed[0] * w, seed[1] * h)
                    )
                }
            }
        }

        BackgroundStyleId.BLURRED_ARTWORK -> {
            Box(modifier = modifier.fillMaxSize().background(baseColor)) {
                if (hasArt) {
                    SonoraArtwork(
                        contentUri = artUri,
                        filePath = artFilePath,
                        albumId = artAlbumId,
                        contentDescription = null,
                        shape = RectangleShape,
                        maxDecodePx = 320,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val t = clockState.floatValue
                                val z = 1.16f + 0.08f * sin(t * 0.22f)
                                scaleX = z
                                scaleY = z
                                translationX = 18f * sin(t * 0.15f)
                                translationY = 14f * cos(t * 0.12f)
                                alpha = ((0.50f + clampedIntensity * 0.42f) * darkDim).coerceIn(0.22f, 0.92f)
                            }
                            .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(48.dp) else Modifier)
                    )
                } else {
                    Canvas(Modifier.fillMaxSize()) {
                        drawRect(Brush.radialGradient(listOf(c1.copy(alpha = darkDim), baseColor)))
                    }
                }
                // Tonal scrim keeping contrast crisp in both dark & light modes
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                if (isDark) listOf(baseColor.copy(alpha = 0.56f), baseColor.copy(alpha = 0.72f), baseColor.copy(alpha = 0.86f))
                                else listOf(baseColor.copy(alpha = 0.42f), baseColor.copy(alpha = 0.58f), baseColor.copy(alpha = 0.76f))
                            )
                        )
                )
            }
        }

        BackgroundStyleId.FLUID_MESH -> {
            val meshColors = remember(baseColor, c1, c2, c3, c4) {
                arrayOf(
                    c3, c1, c4,
                    c2, baseColor, c1,
                    baseColor, c4, c2
                )
            }
            val t = if (canAnimate) clockState.floatValue else 0.5f
            val points = arrayOf(
                Offset(0f, 0f), Offset(0.5f + 0.12f * sin(t * 0.35f), 0f), Offset(1f, 0f),
                Offset(0f, 0.5f + 0.10f * cos(t * 0.30f)),
                Offset(0.5f + 0.18f * sin(t * 0.42f), 0.5f + 0.16f * cos(t * 0.38f)),
                Offset(1f, 0.5f + 0.12f * sin(t * 0.28f + 1.2f)),
                Offset(0f, 1f), Offset(0.5f + 0.14f * cos(t * 0.33f), 1f), Offset(1f, 1f)
            )
            Box(modifier = modifier.fillMaxSize()) {
                MeshGradient(
                    width = 3,
                    height = 3,
                    points = points,
                    colors = meshColors,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(baseColor.copy(alpha = if (isDark) 0.45f else 0.22f))
                )
            }
        }

        BackgroundStyleId.AURORA -> {
            val skyBase = if (isDark) SonoraColorEngine.toneColor(palette.dominant, 6f, 0.30f) else baseColor
            val shader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                remember { runCatching { RuntimeShader(AURORA_AGSL_SHADER) }.getOrNull() }
            } else null

            if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Canvas(modifier = modifier.fillMaxSize()) {
                    shader.setFloatUniform("uRes", size.width, size.height)
                    shader.setFloatUniform("uTime", clockState.floatValue)
                    shader.setFloatUniform("uIntensity", effectiveIntensity)
                    shader.setColorUniform("uBase", skyBase.toArgb())
                    shader.setColorUniform("uRibbon1", c1.toArgb())
                    shader.setColorUniform("uRibbon2", c2.toArgb())
                    shader.setColorUniform("uRibbon3", c3.toArgb())
                    drawRect(ShaderBrush(shader))
                }
            } else {
                val path = remember { Path() }
                Canvas(modifier = modifier.fillMaxSize()) {
                    drawRect(skyBase)
                    val w = size.width
                    val h = size.height
                    val t = clockState.floatValue
                    listOf(Triple(0.28f, c1, 0f), Triple(0.45f, c2, 1.9f), Triple(0.62f, c3, 3.7f)).forEach { (yFrac, col, off) ->
                        path.reset()
                        val midY = h * yFrac
                        path.moveTo(0f, midY)
                        for (i in 0..16) {
                            val fx = i / 16f
                            val y = midY + sin(fx * 5.2f + t * 0.55f + off) * h * 0.08f
                            path.lineTo(fx * w, y)
                        }
                        path.lineTo(w, midY + h * 0.24f)
                        path.lineTo(0f, midY + h * 0.24f)
                        path.close()
                        drawPath(
                            path,
                            Brush.verticalGradient(
                                listOf(Color.Transparent, col.copy(alpha = 0.42f * clampedIntensity), Color.Transparent),
                                startY = midY - h * 0.10f,
                                endY = midY + h * 0.24f
                            )
                        )
                    }
                }
            }
        }

        BackgroundStyleId.LIQUID_ARTWORK -> {
            val warpShader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                remember { runCatching { RuntimeShader(LIQUID_WARP_AGSL_SHADER) }.getOrNull() }
            } else null
            Box(modifier = modifier.fillMaxSize().background(baseColor)) {
                val layerMod = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (warpShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            warpShader.setFloatUniform("uRes", size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
                            warpShader.setFloatUniform("uTime", clockState.floatValue)
                            warpShader.setFloatUniform("uIntensity", clampedIntensity)
                            val agsl = RenderEffect.createRuntimeShaderEffect(warpShader, "content")
                            val blurred = RenderEffect.createBlurEffect(
                                56f, 56f, android.graphics.Shader.TileMode.MIRROR
                            )
                            renderEffect = RenderEffect.createChainEffect(agsl, blurred).asComposeRenderEffect()
                        } else {
                            val t = clockState.floatValue
                            scaleX = 1.24f + 0.08f * sin(t * 0.3f)
                            scaleY = 1.24f + 0.08f * cos(t * 0.25f)
                            rotationZ = 6f * sin(t * 0.18f)
                        }
                    }
                    .then(
                        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.S until Build.VERSION_CODES.TIRAMISU) {
                            Modifier.blur(44.dp)
                        } else Modifier
                    )

                if (hasArt) {
                    SonoraArtwork(
                        contentUri = artUri,
                        filePath = artFilePath,
                        albumId = artAlbumId,
                        contentDescription = null,
                        shape = RectangleShape,
                        maxDecodePx = 220,
                        modifier = layerMod.graphicsLayer { alpha = darkDim }
                    )
                } else {
                    Canvas(layerMod) {
                        drawRect(Brush.sweepGradient(listOf(c1, c2, c3, c4, c1)))
                    }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(baseColor.copy(alpha = if (isDark) 0.56f else 0.44f))
                )
            }
        }

        BackgroundStyleId.FROSTED_GLASS -> {
            val hazeState = remember { HazeState() }
            Box(modifier = modifier.fillMaxSize().background(baseColor)) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (tokens.canBlur) Modifier.hazeSource(state = hazeState) else Modifier)
                ) {
                    drawRect(baseColor)
                    val w = size.width
                    val h = size.height
                    val t = clockState.floatValue
                    drawCircle(c1.copy(alpha = 0.85f * darkDim), radius = w * 0.44f, center = Offset(w * (0.28f + 0.16f * sin(t * 0.3f)), h * (0.26f + 0.14f * cos(t * 0.22f))))
                    drawCircle(c2.copy(alpha = 0.80f * darkDim), radius = w * 0.38f, center = Offset(w * (0.76f + 0.14f * cos(t * 0.26f)), h * (0.58f + 0.16f * sin(t * 0.20f))))
                    drawCircle(c3.copy(alpha = 0.78f * darkDim), radius = w * 0.34f, center = Offset(w * (0.35f + 0.20f * sin(t * 0.19f + 2f)), h * (0.82f + 0.10f * cos(t * 0.25f))))
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (tokens.canBlur) {
                                Modifier.hazeEffect(
                                    state = hazeState,
                                    style = HazeDefaults.style(
                                        backgroundColor = baseColor.copy(alpha = 0.26f),
                                        blurRadius = 38.dp
                                    )
                                )
                            } else {
                                Modifier.background(baseColor.copy(alpha = 0.46f))
                            }
                        )
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color.White.copy(alpha = if (isDark) 0.08f else 0.22f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = if (isDark) 0.18f else 0.04f)
                                )
                            )
                        )
                )
            }
        }

        BackgroundStyleId.BOKEH_LIGHTS -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                drawRect(baseColor)
                val w = size.width
                val h = size.height
                val t = clockState.floatValue
                val colors = listOf(c1, c2, c3, c4)
                BokehLayerSeeds.forEachIndexed { i, seed ->
                    val layer = seed[3].toInt()
                    val speedMul = 0.10f + layer * 0.09f
                    val driftX = sin(t * speedMul + seed[4]) * w * (0.04f + layer * 0.025f)
                    val driftY = cos(t * speedMul * 0.8f + seed[4]) * h * (0.03f + layer * 0.02f)
                    val cx = seed[0] * w + driftX
                    val cy = seed[1] * h + driftY
                    val radius = minOf(w, h) * seed[2]
                    val col = colors[i % colors.size]
                    val layerAlpha = (0.14f + (2 - layer) * 0.07f) * (0.55f + clampedIntensity * 0.55f) * darkDim
                    drawCircle(
                        brush = Brush.radialGradient(
                            0f to col.copy(alpha = layerAlpha),
                            0.7f to col.copy(alpha = layerAlpha * 0.55f),
                            1f to Color.Transparent,
                            center = Offset(cx, cy),
                            radius = radius
                        ),
                        radius = radius,
                        center = Offset(cx, cy),
                        blendMode = if (isDark) BlendMode.Screen else BlendMode.SrcOver
                    )
                }
            }
        }

        BackgroundStyleId.PARTICLE_DUST -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                drawRect(
                    Brush.verticalGradient(
                        listOf(
                            SonoraColorEngine.lerpOklab(baseColor, c3, 0.35f),
                            baseColor
                        )
                    )
                )
                val w = size.width
                val h = size.height
                val t = clockState.floatValue
                val rmsBoost = 1f + audioRmsState.floatValue * 2.4f
                DustSeeds.forEachIndexed { i, seed ->
                    val xBase = seed[0] * w + sin(t * 0.45f + seed[4]) * w * 0.04f
                    val yFrac = ((seed[1] - t * seed[2] * rmsBoost) % 1f + 1f) % 1f
                    val y = yFrac * h
                    val r = seed[3].dp.toPx() * (0.85f + audioRmsState.floatValue * 0.55f)
                    val col = if (i % 2 == 0) c2 else c1
                    val twinkle = 0.45f + 0.55f * sin(t * 1.4f + seed[4])
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(col.copy(alpha = (0.55f * twinkle * effectiveIntensity).coerceIn(0.08f, 0.85f)), Color.Transparent),
                            center = Offset(xBase, y),
                            radius = r * 2.6f
                        ),
                        radius = r * 2.6f,
                        center = Offset(xBase, y),
                        blendMode = if (isDark) BlendMode.Screen else BlendMode.SrcOver
                    )
                }
            }
        }

        BackgroundStyleId.AUDIO_WAVES -> {
            val path = remember { Path() }
            Canvas(modifier = modifier.fillMaxSize()) {
                drawRect(baseColor)
                val w = size.width
                val h = size.height
                val t = clockState.floatValue
                val bass = audioBassState.floatValue
                val fallbackEnergy = if (spectrumBands.isNotEmpty()) spectrumBands.take(4).average().toFloat() else 0f
                val swell = (maxOf(bass, fallbackEnergy) * 0.14f + 0.03f) * (0.6f + clampedIntensity * 0.8f)

                listOf(
                    Triple(0.66f, c3.copy(alpha = 0.42f * darkDim), 0.0f),
                    Triple(0.74f, c1.copy(alpha = 0.52f * darkDim), 1.8f),
                    Triple(0.83f, c2.copy(alpha = 0.58f * darkDim), 3.2f)
                ).forEachIndexed { idx, (yBase, col, off) ->
                    path.reset()
                    val basePx = h * yBase
                    path.moveTo(0f, h)
                    path.lineTo(0f, basePx)
                    val steps = 24
                    for (i in 0..steps) {
                        val fx = i.toFloat() / steps
                        val wave = sin(fx * (3.2f + idx) * PI.toFloat() + t * (1.2f + idx * 0.3f) + off)
                        val env = 0.65f + 0.35f * sin(fx * PI.toFloat())
                        val y = basePx + wave * h * swell * env
                        path.lineTo(fx * w, y)
                    }
                    path.lineTo(w, h)
                    path.close()
                    drawPath(path, col)
                }
            }
        }

        BackgroundStyleId.SPOTLIGHT -> {
            Canvas(modifier = modifier.fillMaxSize()) {
                val edgeBase = if (isDark) SonoraColorEngine.toneColor(palette.dominant, 6f, 0.25f) else baseColor
                drawRect(edgeBase)
                val w = size.width
                val h = size.height
                val t = clockState.floatValue
                val sway = w * 0.04f * sin(t * 0.32f)
                val warmCone = SonoraColorEngine.lerpOklab(c2, Color(0xFFFFE5B8), if (isDark) 0.28f else 0.18f)
                drawRect(
                    brush = Brush.radialGradient(
                        0f to warmCone.copy(alpha = (0.48f * effectiveIntensity).coerceIn(0.12f, 0.65f)),
                        0.45f to c1.copy(alpha = 0.26f * effectiveIntensity),
                        1f to Color.Transparent,
                        center = Offset(w * 0.5f + sway, h * 0.18f),
                        radius = maxOf(w, h) * 0.72f
                    )
                )
                // Soft floor reflection below the cover
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(c1.copy(alpha = 0.22f * effectiveIntensity), Color.Transparent),
                        center = Offset(w * 0.5f, h * 0.74f),
                        radius = w * 0.52f
                    ),
                    radius = w * 0.52f,
                    center = Offset(w * 0.5f, h * 0.74f)
                )
            }
        }

        BackgroundStyleId.TILT_PARALLAX -> {
            val tilt = rememberTiltOffset(enabled = active && isStarted && !reduceMotion)
            Box(modifier = modifier.fillMaxSize().background(baseColor)) {
                val layers = listOf(Triple(1.22f, -26f, 0.42f), Triple(1.16f, 18f, 0.32f), Triple(1.28f, 36f, 0.24f))
                layers.forEachIndexed { idx, (scaleVal, travel, alphaVal) ->
                    if (hasArt) {
                        SonoraArtwork(
                            contentUri = artUri,
                            filePath = artFilePath,
                            albumId = artAlbumId,
                            contentDescription = null,
                            shape = RectangleShape,
                            maxDecodePx = 280,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = scaleVal
                                    scaleY = scaleVal
                                    translationX = tilt.first * travel
                                    translationY = tilt.second * travel
                                    alpha = alphaVal * (0.65f + clampedIntensity * 0.55f) * darkDim
                                }
                                .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur((30 + idx * 14).dp) else Modifier)
                        )
                    } else {
                        Canvas(
                            Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    translationX = tilt.first * travel
                                    translationY = tilt.second * travel
                                }
                        ) {
                            drawCircle(
                                color = listOf(c1, c2, c3)[idx].copy(alpha = alphaVal),
                                radius = size.width * 0.55f,
                                center = Offset(size.width * (0.3f + idx * 0.2f), size.height * (0.3f + idx * 0.18f))
                            )
                        }
                    }
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(baseColor.copy(alpha = if (isDark) 0.46f else 0.56f))
                )
            }
        }

        BackgroundStyleId.GRAIN_GRADIENT -> {
            val shader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                remember { runCatching { RuntimeShader(GRAIN_GRADIENT_AGSL_SHADER) }.getOrNull() }
            } else null

            if (shader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Canvas(modifier = modifier.fillMaxSize()) {
                    shader.setFloatUniform("uRes", size.width, size.height)
                    shader.setFloatUniform("uTime", clockState.floatValue)
                    shader.setFloatUniform("uIntensity", effectiveIntensity)
                    shader.setColorUniform("uBase", baseColor.toArgb())
                    shader.setColorUniform("uColorA", c1.toArgb())
                    shader.setColorUniform("uColorB", c2.toArgb())
                    drawRect(ShaderBrush(shader))
                }
            } else {
                Canvas(modifier = modifier.fillMaxSize()) {
                    drawRect(baseColor)
                    val w = size.width
                    val h = size.height
                    val t = clockState.floatValue
                    drawCircle(
                        Brush.radialGradient(listOf(c1.copy(alpha = 0.65f * effectiveIntensity), Color.Transparent)),
                        radius = maxOf(w, h) * 0.65f,
                        center = Offset(w * (0.3f + 0.12f * sin(t * 0.24f)), h * (0.28f + 0.10f * cos(t * 0.20f)))
                    )
                    drawCircle(
                        Brush.radialGradient(listOf(c2.copy(alpha = 0.55f * effectiveIntensity), Color.Transparent)),
                        radius = maxOf(w, h) * 0.60f,
                        center = Offset(w * (0.72f + 0.12f * cos(t * 0.22f)), h * (0.72f + 0.12f * sin(t * 0.18f)))
                    )
                    val gAlpha = if (isDark) 0.055f else 0.035f
                    GrainDotSeeds.forEach { seed ->
                        drawCircle(
                            color = (if (seed[2] > 0.5f) Color.White else Color.Black).copy(alpha = gAlpha),
                            radius = 1.4f,
                            center = Offset(seed[0] * w, seed[1] * h)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Listens to hardware rotation vector sensor for [BackgroundStyleId.TILT_PARALLAX],
 * safely falling back to (0f, 0f) when no sensor is present.
 */
@Composable
private fun rememberTiltOffset(enabled: Boolean): Pair<Float, Float> {
    val context = LocalContext.current
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(enabled, context) {
        if (!enabled) {
            tiltX = 0f
            tiltY = 0f
            return@DisposableEffect onDispose {}
        }
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        if (sensorManager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val targetX = (event.values.getOrNull(0) ?: 0f).coerceIn(-1f, 1f)
                val targetY = (event.values.getOrNull(1) ?: 0f).coerceIn(-1f, 1f)
                tiltX += (targetX - tiltX) * 0.14f
                tiltY += (targetY - tiltY) * 0.14f
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager.unregisterListener(listener) }
    }
    return tiltX to tiltY
}
