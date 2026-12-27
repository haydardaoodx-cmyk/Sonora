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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

private data class ParticleDot(
    val baseX: Float,
    val baseY: Float,
    val radiusFraction: Float,
    val speed: Float,
    val phase: Float,
    val driftX: Float,
    val driftY: Float,
    val alpha: Float,
    val colorSlot: Int
)

/**
 * Sparse, calm floating ambient dots for Library and Now Playing.
 * Automatically pauses when disabled, off-screen/backgrounded, in battery saver,
 * or when system "remove animations" is enabled.
 */
@Composable
fun SonoraAmbientParticles(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    dotCount: Int = 18
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reduceMotion = SonoraTheme.tokens.motion.reduceMotion
    val powerSave = remember(context) { isPowerSaveModeEnabled(context) }

    var isResumed by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            isResumed = event == Lifecycle.Event.ON_RESUME || event == Lifecycle.Event.ON_START
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!enabled || reduceMotion || powerSave) return

    val dots = remember(dotCount) {
        val rng = Random(42_026)
        List(dotCount) {
            ParticleDot(
                baseX = rng.nextFloat(),
                baseY = rng.nextFloat(),
                radiusFraction = 0.004f + rng.nextFloat() * 0.008f,
                speed = 0.12f + rng.nextFloat() * 0.18f,
                phase = rng.nextFloat() * (2f * PI.toFloat()),
                driftX = 0.015f + rng.nextFloat() * 0.03f,
                driftY = 0.02f + rng.nextFloat() * 0.04f,
                alpha = 0.10f + rng.nextFloat() * 0.16f,
                colorSlot = rng.nextInt(3)
            )
        }
    }

    var timeSec by remember { mutableLongStateOf(0L) }
    LaunchedEffect(isResumed) {
        if (!isResumed) return@LaunchedEffect
        val startNanos = withFrameNanos { it }
        while (true) {
            withFrameNanos { now ->
                timeSec = (now - startNanos) / 16_000_000L
            }
        }
    }

    val c0 = MaterialTheme.colorScheme.primary
    val c1 = MaterialTheme.colorScheme.secondary
    val c2 = MaterialTheme.colorScheme.tertiary
    val palette: List<Color> = remember(c0, c1, c2) { listOf(c0, c1, c2) }

    Canvas(modifier = modifier.fillMaxSize()) {
        val t = timeSec * 0.016f
        val minDim = size.minDimension
        for (dot in dots) {
            val x = (dot.baseX + sin(t * dot.speed + dot.phase) * dot.driftX) * size.width
            val y = (dot.baseY + sin(t * dot.speed * 0.7f + dot.phase * 1.3f) * dot.driftY) * size.height
            drawCircle(
                color = palette[dot.colorSlot].copy(alpha = dot.alpha),
                radius = (dot.radiusFraction * minDim).coerceIn(2f, 10f),
                center = Offset(x, y)
            )
        }
    }
}
