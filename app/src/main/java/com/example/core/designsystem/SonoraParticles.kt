package com.example.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pre-allocated pooled ambient particle state — mutated in place, ZERO per-frame allocations.
 */
private class PooledParticle(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var sizeFrac: Float,
    var phase: Float,
    var speedMult: Float,
    var alpha: Float,
    var colorSlot: Int,
    var aux: Float
)

private class AmbientParticlePool(maxCount: Int = 96) {
    val items: Array<PooledParticle>
    val scratchPath: Path = Path()

    init {
        val rng = Random(42_026)
        items = Array(maxCount) { idx ->
            PooledParticle(
                x = rng.nextFloat(),
                y = rng.nextFloat(),
                vx = (rng.nextFloat() - 0.5f) * 0.08f,
                vy = 0.04f + rng.nextFloat() * 0.14f,
                sizeFrac = 0.005f + rng.nextFloat() * 0.014f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                speedMult = 0.55f + rng.nextFloat() * 0.95f,
                alpha = 0.14f + rng.nextFloat() * 0.34f,
                colorSlot = idx % 3,
                aux = rng.nextFloat()
            )
        }
    }
}

/**
 * Unified single-Canvas ambient effect renderer supporting all 14 effects with pooled objects.
 * Never consumes pointer events. Automatically pauses when disabled, backgrounded/off-screen,
 * in battery saver mode, or when system "remove animations" is enabled.
 */
@Composable
fun SonoraAmbientParticles(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    dotCount: Int = 22,
    effectOverride: AmbientEffectId? = null,
    effectsOverride: List<AmbientEffectId>? = null,
    densityOverride: Float? = null,
    speedOverride: Float? = null,
    isPreview: Boolean = false,
    edgeFractions: FloatArray = DefaultWalkEdges
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val themeConfig = SonoraTheme.tokens.themeConfig
    val reduceMotion = SonoraTheme.tokens.motion.reduceMotion
    val activeEffects = remember(effectsOverride, effectOverride, themeConfig.activeAmbientEffects, themeConfig.ambientEffect) {
        when {
            effectsOverride != null -> effectsOverride.distinct().take(3)
            effectOverride != null -> listOf(effectOverride)
            else -> themeConfig.effectiveAmbientEffects
        }
    }
    val density = (densityOverride ?: themeConfig.ambientDensity).coerceIn(0.2f, 2.0f)
    val speed = (speedOverride ?: themeConfig.ambientSpeed).coerceIn(0.2f, 2.0f)

    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_START
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val powerSave = remember(context, isResumed) { isPowerSaveModeEnabled(context) }

    if ((!enabled && !isPreview) || reduceMotion || (!isPreview && powerSave) || activeEffects.isEmpty()) return

    // One pre-allocated pool per simultaneous slot (max 3), zero per-frame allocations!
    val pools = remember { Array(3) { AmbientParticlePool(maxCount = 56) } }

    var tickMs by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isResumed, activeEffects) {
        if (!isResumed) return@LaunchedEffect
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                tickMs = (now - startNanos) / 1_000_000L
            }
        }
    }

    val c0 = MaterialTheme.colorScheme.primary
    val c1 = MaterialTheme.colorScheme.secondary
    val c2 = MaterialTheme.colorScheme.tertiary
    val onBg = MaterialTheme.colorScheme.onBackground
    val palette: List<Color> = remember(c0, c1, c2) { listOf(c0, c1, c2) }
    val warmLeaves: List<Color> = remember {
        listOf(Color(0xFFE06D3B), Color(0xFFD99B2B), Color(0xFFB8472F))
    }
    val petals: List<Color> = remember {
        listOf(Color(0xFFFFB7C5), Color(0xFFFF8FAB), Color(0xFFFFD6E0))
    }

    // Slight density trim when stacking 2 or 3 effects so the canvas stays tasteful and crisp.
    val stackScale = when (activeEffects.size) {
        1 -> 1.0f
        2 -> 0.78f
        else -> 0.64f
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = (tickMs * 0.001f) * speed
        val w = size.width
        val h = size.height
        val minDim = size.minDimension.coerceAtLeast(1f)

        activeEffects.forEachIndexed { slotIdx, effect ->
            val pool = pools[slotIdx.coerceIn(0, 2)]
            val slotTime = t + slotIdx * 1.73f
            val baseCount = when (effect) {
                AmbientEffectId.RAIN -> 44
                AmbientEffectId.SNOW -> 40
                AmbientEffectId.SNOWFLAKES -> 20
                AmbientEffectId.TWINKLING_STARS -> 34
                AmbientEffectId.FIREFLIES -> 18
                AmbientEffectId.BUBBLES -> 18
                AmbientEffectId.FLYING_BIRDS -> 9
                AmbientEffectId.WALKING_CHARACTERS -> 5
                AmbientEffectId.FIREWORKS -> 4
                AmbientEffectId.SHOOTING_STARS -> 5
                AmbientEffectId.FALLING_PETALS -> 22
                AmbientEffectId.AUTUMN_LEAVES -> 16
                AmbientEffectId.MUSIC_NOTES -> 14
                AmbientEffectId.PARTICLES -> dotCount
            }
            val activeCount = (baseCount * density * stackScale).toInt().coerceIn(2, pool.items.size)

            when (effect) {
                AmbientEffectId.PARTICLES -> drawParticles(pool, activeCount, slotTime, w, h, minDim, palette)
                AmbientEffectId.FIREWORKS -> drawFireworks(pool, activeCount, slotTime, w, h, minDim, palette)
                AmbientEffectId.TWINKLING_STARS -> drawTwinklingStars(pool, activeCount, slotTime, w, h, minDim, palette, onBg)
                AmbientEffectId.FLYING_BIRDS -> drawFlyingBirds(pool, activeCount, slotTime, w, h, minDim, onBg)
                AmbientEffectId.WALKING_CHARACTERS -> drawWalkingSprites(pool, activeCount, slotTime, w, h, minDim, c0, onBg, edgeFractions)
                AmbientEffectId.SNOW -> drawSnow(pool, activeCount, slotTime, w, h, minDim, onBg)
                AmbientEffectId.SNOWFLAKES -> drawSnowflakes(pool, activeCount, slotTime, w, h, minDim, onBg, c1)
                AmbientEffectId.RAIN -> drawRain(pool, activeCount, slotTime, w, h, minDim, c0, onBg)
                AmbientEffectId.BUBBLES -> drawBubbles(pool, activeCount, slotTime, w, h, minDim, palette)
                AmbientEffectId.FIREFLIES -> drawFireflies(pool, activeCount, slotTime, w, h, minDim, palette)
                AmbientEffectId.FALLING_PETALS -> drawPetals(pool, activeCount, slotTime, w, h, minDim, petals)
                AmbientEffectId.AUTUMN_LEAVES -> drawLeaves(pool, activeCount, slotTime, w, h, minDim, warmLeaves)
                AmbientEffectId.MUSIC_NOTES -> drawMusicNotes(pool, activeCount, slotTime, w, h, minDim, palette)
                AmbientEffectId.SHOOTING_STARS -> drawShootingStars(pool, activeCount, slotTime, w, h, minDim, c0, onBg)
            }
        }
    }
}

private val DefaultWalkEdges = floatArrayOf(0.84f, 0.91f)

private fun wrap01(v: Float): Float {
    val m = v % 1f
    return if (m < 0f) m + 1f else m
}

private fun DrawScope.drawParticles(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    palette: List<Color>
) {
    for (i in 0 until count) {
        val p = pool.items[i]
        val x = (p.x + sin(t * 0.35f * p.speedMult + p.phase) * 0.035f) * w
        val y = (p.y + cos(t * 0.28f * p.speedMult + p.phase * 1.3f) * 0.045f) * h
        drawCircle(
            color = palette[p.colorSlot].copy(alpha = (p.alpha * 0.55f).coerceIn(0.06f, 0.28f)),
            radius = (p.sizeFrac * minDim * 0.72f).coerceIn(2.5f, 11f),
            center = Offset(x, y)
        )
    }
}

private fun DrawScope.drawFireworks(
    pool: AmbientParticlePool,
    burstCount: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    palette: List<Color>
) {
    val spokes = 14
    for (i in 0 until burstCount) {
        val p = pool.items[i]
        val cycleDur = 3.2f + p.aux * 1.6f
        val local = ((t + p.phase * 2f) % cycleDur) / cycleDur
        val cx = (0.16f + ((p.x * 0.68f + (t / cycleDur).toInt() * 0.37f) % 0.68f)) * w
        val cy = (0.16f + (p.y * 0.42f)) * h
        val color = palette[p.colorSlot]
        if (local < 0.28f) {
            val rise = local / 0.28f
            val ry = h - (h - cy) * (rise * rise * 0.9f + 0.1f * rise)
            drawCircle(color.copy(alpha = 0.6f), radius = 3.5f, center = Offset(cx, ry))
        } else {
            val exp = ((local - 0.28f) / 0.72f).coerceIn(0f, 1f)
            val radius = exp * minDim * 0.22f
            val fade = (1f - exp) * (1f - exp)
            val drop = exp * exp * minDim * 0.06f
            for (s in 0 until spokes) {
                val angle = (s.toFloat() / spokes) * 2f * PI.toFloat() + p.phase * 0.2f
                val dx = cos(angle) * radius
                val dy = sin(angle) * radius + drop
                drawLine(
                    color = color.copy(alpha = fade * 0.62f),
                    start = Offset(cx + dx * 0.65f, cy + dy * 0.65f),
                    end = Offset(cx + dx, cy + dy),
                    strokeWidth = 2.6f,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = Color.White.copy(alpha = fade * 0.45f),
                    radius = 2.4f,
                    center = Offset(cx + dx, cy + dy)
                )
            }
        }
    }
}

private fun DrawScope.drawTwinklingStars(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    palette: List<Color>,
    onBg: Color
) {
    for (i in 0 until count) {
        val p = pool.items[i]
        val pulse = 0.25f + 0.75f * abs(sin(t * p.speedMult * 1.1f + p.phase))
        val x = p.x * w
        val y = p.y * h
        val r = (p.sizeFrac * minDim * 0.55f).coerceIn(1.5f, 6.5f) * (0.6f + 0.5f * pulse)
        val col = if (i % 4 == 0) palette[p.colorSlot] else onBg
        drawCircle(col.copy(alpha = pulse * 0.55f), radius = r * 0.55f, center = Offset(x, y))
        if (i % 3 == 0 && pulse > 0.55f) {
            drawLine(col.copy(alpha = pulse * 0.42f), Offset(x - r * 1.5f, y), Offset(x + r * 1.5f, y), 1.4f, StrokeCap.Round)
            drawLine(col.copy(alpha = pulse * 0.42f), Offset(x, y - r * 1.5f), Offset(x, y + r * 1.5f), 1.4f, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawFlyingBirds(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    tint: Color
) {
    val path = pool.scratchPath
    val stroke = Stroke(width = 2.4f, cap = StrokeCap.Round)
    val birdColor = tint.copy(alpha = 0.42f)
    for (i in 0 until count) {
        val p = pool.items[i]
        val dir = if (i % 2 == 0) 1f else -1f
        val x = wrap01(p.x + dir * t * 0.065f * p.speedMult) * (w + 60f) - 30f
        val y = (0.10f + p.y * 0.62f + sin(t * 0.7f * p.speedMult + p.phase) * 0.025f) * h
        val span = (minDim * (0.024f + p.aux * 0.018f)).coerceIn(10f, 22f)
        val flap = sin(t * 7.5f * p.speedMult + p.phase) * span * 0.52f
        path.rewind()
        path.moveTo(x - span, y - flap)
        path.quadraticTo(x - span * 0.42f, y - span * 0.35f - flap * 0.45f, x, y)
        path.quadraticTo(x + span * 0.42f, y - span * 0.35f - flap * 0.45f, x + span, y - flap)
        drawPath(path, color = birdColor, style = stroke)
    }
}

/**
 * Small original silhouetted walkers strolling cleanly along the top edges of bars/cards.
 */
private fun DrawScope.drawWalkingSprites(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    accent: Color,
    tint: Color,
    edges: FloatArray
) {
    val scale = (minDim * 0.036f).coerceIn(14f, 24f)
    for (i in 0 until count) {
        val p = pool.items[i]
        val dir = if (i % 2 == 0) 1f else -1f
        val x = wrap01(p.x + dir * t * 0.048f * p.speedMult) * (w + scale * 3f) - scale * 1.5f
        val edgeY = edges[i % edges.size] * h
        val stride = sin(t * 6.5f * p.speedMult + p.phase)
        val bob = abs(cos(t * 6.5f * p.speedMult + p.phase)) * (scale * 0.14f)
        val footY = edgeY
        val hipY = footY - scale * 0.40f - bob
        val shoulderY = hipY - scale * 0.38f
        val headY = shoulderY - scale * 0.22f
        val bodyCol = (if (i % 3 == 0) accent else tint).copy(alpha = 0.62f)
        val sw = (scale * 0.14f).coerceAtLeast(2f)

        // Legs
        drawLine(bodyCol, Offset(x, hipY), Offset(x + stride * scale * 0.28f, footY), strokeWidth = sw, cap = StrokeCap.Round)
        drawLine(bodyCol, Offset(x, hipY), Offset(x - stride * scale * 0.28f, footY), strokeWidth = sw, cap = StrokeCap.Round)
        // Torso + subtle cape tilt
        drawLine(bodyCol, Offset(x - dir * scale * 0.04f, shoulderY), Offset(x, hipY), strokeWidth = sw * 1.45f, cap = StrokeCap.Round)
        // Swinging arm
        drawLine(bodyCol, Offset(x, shoulderY + scale * 0.06f), Offset(x - stride * scale * 0.22f, hipY), strokeWidth = sw * 0.9f, cap = StrokeCap.Round)
        // Head + tiny headphones arc
        drawCircle(bodyCol, radius = scale * 0.17f, center = Offset(x + dir * scale * 0.04f, headY))
        drawArc(
            color = accent.copy(alpha = 0.8f),
            startAngle = 190f,
            sweepAngle = 160f,
            useCenter = false,
            topLeft = Offset(x + dir * scale * 0.04f - scale * 0.21f, headY - scale * 0.21f),
            size = Size(scale * 0.42f, scale * 0.42f),
            style = Stroke(width = 1.8f, cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawSnow(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    onBg: Color
) {
    for (i in 0 until count) {
        val p = pool.items[i]
        val y = wrap01(p.y + t * (0.045f + p.vy * 0.55f) * p.speedMult) * h
        val x = wrap01(p.x + sin(t * 0.8f * p.speedMult + p.phase) * 0.025f) * w
        val r = (p.sizeFrac * minDim * 0.42f).coerceIn(2f, 6f)
        drawCircle(onBg.copy(alpha = (p.alpha * 0.85f).coerceIn(0.14f, 0.5f)), radius = r, center = Offset(x, y))
    }
}

private fun DrawScope.drawSnowflakes(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    onBg: Color,
    accent: Color
) {
    for (i in 0 until count) {
        val p = pool.items[i]
        val y = wrap01(p.y + t * (0.038f + p.vy * 0.42f) * p.speedMult) * (h + 24f) - 12f
        val x = wrap01(p.x + sin(t * 0.65f * p.speedMult + p.phase) * 0.03f) * w
        val r = (p.sizeFrac * minDim * 0.9f).coerceIn(5f, 11f)
        val deg = (t * 26f * p.speedMult + p.phase * 57f) % 360f
        val col = (if (i % 4 == 0) accent else onBg).copy(alpha = 0.36f)
        rotate(degrees = deg, pivot = Offset(x, y)) {
            for (k in 0..2) {
                val a = k * (PI.toFloat() / 3f)
                val dx = cos(a) * r
                val dy = sin(a) * r
                drawLine(col, Offset(x - dx, y - dy), Offset(x + dx, y + dy), strokeWidth = 1.6f, cap = StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.drawRain(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    accent: Color,
    onBg: Color
) {
    for (i in 0 until count) {
        val p = pool.items[i]
        val fall = t * (0.55f + p.vy * 2.1f) * p.speedMult
        val x = wrap01(p.x - fall * 0.14f) * (w + 40f) - 20f
        val y = wrap01(p.y + fall) * (h + 40f) - 20f
        val len = (minDim * (0.025f + p.aux * 0.025f)).coerceIn(12f, 28f)
        val col = (if (i % 3 == 0) accent else onBg).copy(alpha = (p.alpha * 0.58f).coerceIn(0.10f, 0.30f))
        drawLine(col, Offset(x, y), Offset(x - len * 0.18f, y + len), strokeWidth = 1.6f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawBubbles(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    palette: List<Color>
) {
    val ring = Stroke(width = 1.6f)
    for (i in 0 until count) {
        val p = pool.items[i]
        val y = wrap01(p.y - t * (0.04f + p.vy * 0.45f) * p.speedMult) * (h + 40f) - 20f
        val x = wrap01(p.x + sin(t * 0.7f * p.speedMult + p.phase) * 0.03f) * w
        val r = (p.sizeFrac * minDim * 1.4f).coerceIn(6f, 22f)
        val c = palette[p.colorSlot]
        drawCircle(c.copy(alpha = 0.08f), radius = r, center = Offset(x, y))
        drawCircle(c.copy(alpha = 0.34f), radius = r, center = Offset(x, y), style = ring)
        drawCircle(Color.White.copy(alpha = 0.38f), radius = r * 0.22f, center = Offset(x - r * 0.32f, y - r * 0.32f))
    }
}

private fun DrawScope.drawFireflies(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    palette: List<Color>
) {
    for (i in 0 until count) {
        val p = pool.items[i]
        val glow = 0.2f + 0.8f * (0.5f + 0.5f * sin(t * 1.8f * p.speedMult + p.phase))
        val x = wrap01(p.x + sin(t * 0.22f * p.speedMult + p.phase) * 0.08f) * w
        val y = wrap01(p.y + cos(t * 0.19f * p.speedMult + p.phase * 1.7f) * 0.08f) * h
        val r = (p.sizeFrac * minDim * 0.65f).coerceIn(3f, 8f)
        val c = if (i % 2 == 0) Color(0xFFFFE066) else palette[p.colorSlot]
        drawCircle(c.copy(alpha = glow * 0.18f), radius = r * 3.0f, center = Offset(x, y))
        drawCircle(c.copy(alpha = glow * 0.65f), radius = r * 0.72f, center = Offset(x, y))
    }
}

private fun DrawScope.drawPetals(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    colors: List<Color>
) {
    val path = pool.scratchPath
    for (i in 0 until count) {
        val p = pool.items[i]
        val y = wrap01(p.y + t * (0.045f + p.vy * 0.48f) * p.speedMult) * (h + 30f) - 15f
        val x = wrap01(p.x + sin(t * 0.9f * p.speedMult + p.phase) * 0.045f + t * 0.015f) * w
        val s = (p.sizeFrac * minDim * 0.95f).coerceIn(6f, 13f)
        val deg = (t * 48f * p.speedMult + p.phase * 57f) % 360f
        rotate(degrees = deg, pivot = Offset(x, y)) {
            path.rewind()
            path.moveTo(x, y - s)
            path.quadraticTo(x + s * 0.78f, y, x, y + s)
            path.quadraticTo(x - s * 0.78f, y, x, y - s)
            path.close()
            drawPath(path, colors[i % colors.size].copy(alpha = 0.56f))
        }
    }
}

private fun DrawScope.drawLeaves(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    colors: List<Color>
) {
    val path = pool.scratchPath
    for (i in 0 until count) {
        val p = pool.items[i]
        val y = wrap01(p.y + t * (0.055f + p.vy * 0.55f) * p.speedMult) * (h + 36f) - 18f
        val x = wrap01(p.x + sin(t * 1.15f * p.speedMult + p.phase) * 0.06f) * w
        val s = (p.sizeFrac * minDim * 1.15f).coerceIn(7f, 16f)
        val deg = (sin(t * 1.8f * p.speedMult + p.phase) * 52f) + (p.aux * 180f)
        val col = colors[i % colors.size].copy(alpha = 0.54f)
        rotate(degrees = deg, pivot = Offset(x, y)) {
            path.rewind()
            path.moveTo(x, y - s)
            path.cubicTo(x + s * 0.9f, y - s * 0.25f, x + s * 0.65f, y + s * 0.75f, x, y + s)
            path.cubicTo(x - s * 0.65f, y + s * 0.75f, x - s * 0.9f, y - s * 0.25f, x, y - s)
            path.close()
            drawPath(path, col)
            drawLine(col.copy(alpha = 0.78f), Offset(x, y - s * 0.75f), Offset(x, y + s * 1.15f), strokeWidth = 1.4f, cap = StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawMusicNotes(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    palette: List<Color>
) {
    for (i in 0 until count) {
        val p = pool.items[i]
        val y = wrap01(p.y - t * (0.042f + p.vy * 0.35f) * p.speedMult) * (h + 40f) - 20f
        val x = wrap01(p.x + sin(t * 0.75f * p.speedMult + p.phase) * 0.03f) * w
        val s = (p.sizeFrac * minDim * 0.95f).coerceIn(7f, 14f)
        val c = palette[p.colorSlot].copy(alpha = 0.36f)
        val headCenter = Offset(x, y)
        drawOval(
            color = c,
            topLeft = Offset(headCenter.x - s * 0.48f, headCenter.y - s * 0.32f),
            size = Size(s * 0.96f, s * 0.66f)
        )
        val stemX = headCenter.x + s * 0.40f
        drawLine(c, Offset(stemX, headCenter.y), Offset(stemX, headCenter.y - s * 1.75f), strokeWidth = 2.0f, cap = StrokeCap.Round)
        drawLine(c, Offset(stemX, headCenter.y - s * 1.75f), Offset(stemX + s * 0.68f, headCenter.y - s * 1.15f), strokeWidth = 2.0f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawShootingStars(
    pool: AmbientParticlePool,
    count: Int,
    t: Float,
    w: Float,
    h: Float,
    minDim: Float,
    accent: Color,
    onBg: Color
) {
    for (i in 0 until count) {
        val p = pool.items[i]
        val period = 4.2f + p.aux * 3.0f
        val local = ((t + p.phase * 2.2f) % period) / period
        if (local > 0.28f) continue
        val prog = local / 0.28f
        val alpha = sin(prog * PI.toFloat()) * 0.72f
        val sx = (p.x * 0.7f - 0.1f + prog * 0.72f) * w
        val sy = (p.y * 0.45f + prog * 0.32f) * h
        val len = minDim * 0.18f
        val dx = len * 0.85f
        val dy = len * 0.38f
        drawLine(
            color = (if (i % 2 == 0) accent else onBg).copy(alpha = alpha * 0.55f),
            start = Offset(sx - dx, sy - dy),
            end = Offset(sx, sy),
            strokeWidth = 2.2f,
            cap = StrokeCap.Round
        )
        drawCircle(
            color = Color.White.copy(alpha = alpha),
            radius = 3.2f,
            center = Offset(sx, sy)
        )
    }
}
