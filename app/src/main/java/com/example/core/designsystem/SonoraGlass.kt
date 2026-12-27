package com.example.core.designsystem

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.skydoves.cloudy.Sky
import com.skydoves.cloudy.cloudy
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.random.Random

/**
 * Shared backdrop providers registered by main scrolling content containers so every
 * translucent bar, mini player, search button, and sort panel renders real blur with zero halos.
 */
val LocalSonoraHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalSonoraBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
val LocalSonoraSky = staticCompositionLocalOf<Sky?> { null }

/**
 * Deterministic subtle noise points for the Acrylic with grain surface — allocated once.
 */
private val AcrylicGrainPoints: FloatArray = FloatArray(160) { idx ->
    val r = Random(918273L + idx * 31L)
    r.nextFloat()
}

fun effectiveGlassStyle(requested: GlassStyle, apiLevel: Int = Build.VERSION.SDK_INT): GlassStyle {
    return if (requested.requiresApi31 && apiLevel < Build.VERSION_CODES.S) {
        GlassStyle.SOLID_TONAL
    } else {
        requested
    }
}

fun glassFallbackExplanation(requested: GlassStyle, apiLevel: Int = Build.VERSION.SDK_INT): String? {
    return if (requested.requiresApi31 && apiLevel < Build.VERSION_CODES.S) {
        "${requested.label} needs Android 12+ (API 31) RenderEffect blur. Showing Solid tonal on Android API $apiLevel."
    } else {
        null
    }
}

/**
 * One unified glass surface modifier for the entire app:
 * - Strictly clipped to [shape] so zero grey halos or bleeding shadows appear.
 * - Uses a crisp 1dp light edge highlight border instead of muddy drop elevation.
 * - Supports all 7 user-selectable styles backed by Haze, Backdrop, Cloudy, Acrylic grain, Clear, and Solid tonal.
 */
@Composable
fun Modifier.sonoraGlass(
    shape: Shape,
    config: GlassConfig = SonoraTheme.tokens.themeConfig.glass,
    tintColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    hazeState: HazeState? = LocalSonoraHazeState.current,
    layerBackdrop: LayerBackdrop? = LocalSonoraBackdrop.current,
    sky: Sky? = LocalSonoraSky.current,
    progressiveTopToBottom: Boolean = false
): Modifier {
    val tokens = SonoraTheme.tokens
    val isDark = tokens.isDark
    val effectiveStyle = if (!tokens.canBlur && config.style.requiresApi31) {
        GlassStyle.SOLID_TONAL
    } else {
        effectiveGlassStyle(config.style, tokens.apiLevel)
    }

    val radiusDp = config.radiusDp.coerceIn(4f, 40f)
    val tintAlpha = config.tintAlpha.coerceIn(0.10f, 0.96f)
    val noise = config.noiseAmount.coerceIn(0f, 0.25f)

    // Crisp 1dp top-left light edge highlight replaces muddy elevation shadows.
    val edgeBrush = Brush.linearGradient(
        colors = if (isDark) {
            listOf(
                Color.White.copy(alpha = 0.26f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.04f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.35f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            )
        },
        start = Offset.Zero,
        end = Offset(600f, 600f)
    )

    val clipped = this.clip(shape)

    val surfaceModifier = when (effectiveStyle) {
        GlassStyle.FROSTED -> {
            if (hazeState != null && tokens.canBlur) {
                clipped.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tintColor,
                        tint = HazeTint(tintColor.copy(alpha = tintAlpha)),
                        blurRadius = radiusDp.dp,
                        noiseFactor = noise.coerceIn(0f, 0.2f)
                    )
                )
            } else {
                clipped.background(tintColor.copy(alpha = tintAlpha.coerceAtLeast(0.86f)))
            }
        }

        GlassStyle.LIQUID_GLASS -> {
            if (layerBackdrop != null && tokens.canBlur) {
                clipped.drawBackdrop(
                    backdrop = layerBackdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        blur(radiusDp.dp.toPx() * 0.75f)
                        lens(
                            refractionHeight = (radiusDp * 0.65f).dp.toPx(),
                            refractionAmount = (radiusDp * 0.95f).dp.toPx(),
                            depthEffect = true,
                            chromaticAberration = false
                        )
                    },
                    highlight = { Highlight.Default },
                    shadow = { null },
                    innerShadow = { null },
                    onDrawSurface = {
                        drawRect(color = tintColor.copy(alpha = (tintAlpha * 0.55f).coerceIn(0.12f, 0.68f)))
                    }
                )
            } else if (hazeState != null && tokens.canBlur) {
                clipped.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tintColor,
                        tint = HazeTint(tintColor.copy(alpha = tintAlpha * 0.72f)),
                        blurRadius = radiusDp.dp,
                        noiseFactor = 0.01f
                    )
                )
            } else {
                clipped.background(tintColor.copy(alpha = tintAlpha.coerceAtLeast(0.82f)))
            }
        }

        GlassStyle.SOFT_BLUR -> {
            if (sky != null) {
                clipped.cloudy(
                    sky = sky,
                    radius = radiusDp.toInt().coerceIn(4, 25),
                    tint = tintColor.copy(alpha = (tintAlpha * 0.72f).coerceIn(0.18f, 0.85f)),
                    shape = shape
                )
            } else if (hazeState != null && tokens.canBlur) {
                clipped.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tintColor,
                        tint = HazeTint(tintColor.copy(alpha = tintAlpha)),
                        blurRadius = (radiusDp * 1.15f).dp,
                        noiseFactor = 0f
                    )
                )
            } else {
                clipped.background(tintColor.copy(alpha = tintAlpha.coerceAtLeast(0.85f)))
            }
        }

        GlassStyle.PROGRESSIVE_FADE -> {
            if (hazeState != null && tokens.canBlur) {
                clipped.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tintColor,
                        tint = HazeTint(tintColor.copy(alpha = tintAlpha)),
                        blurRadius = radiusDp.dp,
                        noiseFactor = noise.coerceIn(0f, 0.12f)
                    )
                ) {
                    progressive = if (progressiveTopToBottom) {
                        HazeProgressive.verticalGradient(
                            startIntensity = 1f,
                            endIntensity = 0.18f
                        )
                    } else {
                        HazeProgressive.verticalGradient(
                            startIntensity = 0.28f,
                            endIntensity = 1f
                        )
                    }
                }
            } else {
                val gradient = if (progressiveTopToBottom) {
                    Brush.verticalGradient(listOf(tintColor.copy(alpha = 0.94f), tintColor.copy(alpha = 0.65f)))
                } else {
                    Brush.verticalGradient(listOf(tintColor.copy(alpha = 0.65f), tintColor.copy(alpha = 0.94f)))
                }
                clipped.background(gradient)
            }
        }

        GlassStyle.ACRYLIC_GRAIN -> {
            val base = if (hazeState != null && tokens.canBlur) {
                clipped.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tintColor,
                        tint = HazeTint(tintColor.copy(alpha = tintAlpha)),
                        blurRadius = radiusDp.dp,
                        noiseFactor = noise.coerceIn(0.03f, 0.25f)
                    )
                )
            } else {
                clipped.background(tintColor.copy(alpha = tintAlpha.coerceAtLeast(0.86f)))
            }
            if (noise > 0.005f) {
                base.drawWithContent {
                    drawContent()
                    val dotColor = if (isDark) Color.White else Color.Black
                    val alpha = (noise * 0.42f).coerceIn(0.01f, 0.12f)
                    val count = AcrylicGrainPoints.size / 2
                    for (i in 0 until count) {
                        val x = AcrylicGrainPoints[i * 2] * size.width
                        val y = AcrylicGrainPoints[i * 2 + 1] * size.height
                        drawCircle(
                            color = dotColor.copy(alpha = alpha),
                            radius = 1.15f,
                            center = Offset(x, y)
                        )
                    }
                }
            } else {
                base
            }
        }

        GlassStyle.CLEAR_GLASS -> {
            val clearTint = (tintAlpha * 0.42f).coerceIn(0.14f, 0.48f)
            val base = if (hazeState != null && tokens.canBlur) {
                clipped.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = Color.Transparent,
                        tint = HazeTint(tintColor.copy(alpha = clearTint)),
                        blurRadius = (radiusDp * 0.55f).dp,
                        noiseFactor = 0f
                    )
                )
            } else {
                clipped.background(tintColor.copy(alpha = clearTint.coerceAtLeast(0.45f)))
            }
            base
        }

        GlassStyle.SOLID_TONAL -> {
            clipped.background(tintColor)
        }
    }

    return if (effectiveStyle == GlassStyle.SOLID_TONAL) {
        surfaceModifier.border(
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
            shape
        )
    } else {
        surfaceModifier.border(BorderStroke(1.dp, edgeBrush), shape)
    }
}

/**
 * Shared glass container with strict clipping, zero muddy grey elevation shadows,
 * and a crisp 1dp light edge highlight border.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    config: GlassConfig = SonoraTheme.tokens.themeConfig.glass,
    tintColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    progressiveTopToBottom: Boolean = false,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.sonoraGlass(
            shape = shape,
            config = config,
            tintColor = tintColor,
            progressiveTopToBottom = progressiveTopToBottom
        ),
        content = content
    )
}
