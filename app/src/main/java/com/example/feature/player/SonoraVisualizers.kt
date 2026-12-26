package com.example.feature.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.audio.dsp.SonoraDspRuntime
import com.example.core.designsystem.VisualizerMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real FFT-driven Compose visualizers powered directly by [SonoraDspRuntime].
 * Automatically enables/disables DSP telemetry extraction on mount/dispose so
 * background playback uses zero visualizer CPU/battery.
 */
@Composable
fun SonoraVisualizer(
    mode: VisualizerMode,
    sensitivity: Float = 1.0f,
    isPlaying: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    secondaryColor: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier
) {
    if (mode == VisualizerMode.OFF) return

    DisposableEffect(mode, isPlaying) {
        SonoraDspRuntime.visualizerActive = isPlaying
        onDispose {
            SonoraDspRuntime.visualizerActive = false
        }
    }

    val spectrum by SonoraDspRuntime.spectrum.collectAsStateWithLifecycle()
    val waveform by SonoraDspRuntime.waveform.collectAsStateWithLifecycle()

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val sens = sensitivity.coerceIn(0.4f, 2.0f)

        when (mode) {
            VisualizerMode.BARS -> {
                val count = spectrum.size.coerceAtLeast(1)
                val gap = 4f
                val barW = ((w - gap * (count - 1)) / count).coerceAtLeast(2f)
                for (i in 0 until count) {
                    val mag = (spectrum[i] * sens).coerceIn(0.04f, 1f)
                    val barH = mag * h * 0.9f
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(accentColor, secondaryColor.copy(alpha = 0.5f)),
                            startY = h - barH,
                            endY = h
                        ),
                        topLeft = Offset(i * (barW + gap), h - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f)
                    )
                }
            }

            VisualizerMode.WAVEFORM -> {
                if (waveform.size < 2) return@Canvas
                val path = Path()
                val midY = h / 2f
                val stepX = w / (waveform.size - 1)
                waveform.forEachIndexed { idx, s ->
                    val y = midY - (s * sens).coerceIn(-1f, 1f) * (h * 0.42f)
                    if (idx == 0) path.moveTo(0f, y) else path.lineTo(idx * stepX, y)
                }
                drawPath(
                    path = path,
                    color = accentColor,
                    style = Stroke(width = 4f, cap = StrokeCap.Round)
                )
            }

            VisualizerMode.CIRCULAR -> {
                val center = Offset(w / 2f, h / 2f)
                val baseR = minOf(w, h) * 0.28f
                val count = spectrum.size.coerceAtLeast(1)
                for (i in 0 until count) {
                    val angle = (2.0 * PI * i / count) - PI / 2.0
                    val mag = (spectrum[i] * sens).coerceIn(0.05f, 1f)
                    val inner = Offset(
                        center.x + (cos(angle) * baseR).toFloat(),
                        center.y + (sin(angle) * baseR).toFloat()
                    )
                    val outer = Offset(
                        center.x + (cos(angle) * (baseR + mag * baseR * 0.72f)).toFloat(),
                        center.y + (sin(angle) * (baseR + mag * baseR * 0.72f)).toFloat()
                    )
                    drawLine(
                        color = accentColor.copy(alpha = 0.55f + 0.45f * mag),
                        start = inner,
                        end = outer,
                        strokeWidth = 5f,
                        cap = StrokeCap.Round
                    )
                }
            }

            VisualizerMode.PARTICLES -> {
                val count = spectrum.size.coerceAtLeast(1)
                for (i in 0 until count) {
                    val mag = (spectrum[i] * sens).coerceIn(0f, 1f)
                    val x = (i + 0.5f) * (w / count)
                    val y = h * (0.85f - mag * 0.72f)
                    drawCircle(
                        color = (if (i % 2 == 0) accentColor else secondaryColor).copy(alpha = 0.45f + 0.5f * mag),
                        radius = 4f + mag * 10f,
                        center = Offset(x, y)
                    )
                }
            }

            VisualizerMode.LIQUID -> {
                val path = Path()
                path.moveTo(0f, h)
                val count = spectrum.size.coerceAtLeast(2)
                for (i in 0 until count) {
                    val x = i * (w / (count - 1))
                    val mag = (spectrum[i] * sens).coerceIn(0.04f, 1f)
                    val y = h * (0.88f - mag * 0.65f)
                    if (i == 0) path.lineTo(x, y)
                    else {
                        val prevX = (i - 1) * (w / (count - 1))
                        val midX = (prevX + x) / 2f
                        path.quadraticTo(prevX, y, midX, y)
                    }
                }
                path.lineTo(w, h)
                path.close()
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        listOf(accentColor.copy(alpha = 0.7f), secondaryColor.copy(alpha = 0.15f))
                    )
                )
            }

            VisualizerMode.GLOW -> {
                val bass = spectrum.take(6).average().toFloat().let { (it * sens).coerceIn(0.05f, 1f) }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(accentColor.copy(alpha = 0.25f + bass * 0.4f), Color.Transparent),
                        center = Offset(w / 2f, h / 2f),
                        radius = minOf(w, h) * (0.45f + bass * 0.35f)
                    ),
                    center = Offset(w / 2f, h / 2f),
                    radius = minOf(w, h) * (0.45f + bass * 0.35f)
                )
            }

            VisualizerMode.OFF -> Unit
        }
    }
}
