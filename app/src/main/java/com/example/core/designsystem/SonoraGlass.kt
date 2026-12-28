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
 * translucent bar, mini player, search button, menu, sheet, and sort panel renders
 * real blur sampled strictly from background layers behind the glass.
 */
val LocalSonoraHazeState = staticCompositionLocalOf<HazeState?> { null }
val LocalSonoraBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }
val LocalSonoraSky = staticCompositionLocalOf<Sky?> { null }

/**
 * Deterministic tactile grain points for the Acrylic with grain surface — allocated once.
 */
private val AcrylicGrainPoints: FloatArray = FloatArray(360) { idx ->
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
 * - Never clips before [drawBackdrop] so Liquid Glass edge refraction & specular highlights stay crisp.
 * - Zero muddy grey elevation shadows or halos.
 * - Each named [GlassStyle] has an unmistakably distinct optical profile even at default sliders.
 */
@Composable
fun Modifier.sonoraGlass(
    shape: Shape,
    config: GlassConfig = SonoraTheme.tokens.themeConfig.glass,
    tintColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    hazeState: HazeState? = LocalSonoraHazeState.current,
    layerBackdrop: LayerBackdrop? = LocalSonoraBackdrop.current,
    sky: Sky? = LocalSonoraSky.current,
    progressiveTopToBottom: Boolean = false,
    allowBackdrop: Boolean = true,
    allowLens: Boolean = true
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
    val canUseLiquidBackdrop = allowBackdrop &&
        layerBackdrop != null &&
        tokens.canBlur &&
        tokens.apiLevel >= Build.VERSION_CODES.TIRAMISU

    // Crisp 1dp top-left light edge highlight replaces muddy drop shadows.
    val edgeBrush = when (effectiveStyle) {
        GlassStyle.CLEAR_GLASS -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.52f else 0.95f),
                Color.White.copy(alpha = if (isDark) 0.14f else 0.45f),
                Color.White.copy(alpha = if (isDark) 0.28f else 0.70f)
            ),
            start = Offset.Zero,
            end = Offset(500f, 500f)
        )
        GlassStyle.ACRYLIC_GRAIN -> Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDark) 0.34f else 0.88f),
                Color.White.copy(alpha = if (isDark) 0.10f else 0.40f),
                MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
            ),
            start = Offset.Zero,
            end = Offset(600f, 600f)
        )
        else -> Brush.linearGradient(
            colors = if (isDark) {
                listOf(
                    Color.White.copy(alpha = 0.28f),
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
    }

    return when (effectiveStyle) {
        GlassStyle.FROSTED -> {
            val base = this.clip(shape).background(tintColor.copy(alpha = (tintAlpha * 0.38f).coerceIn(0.24f, 0.62f)))
            val blurred = if (hazeState != null && tokens.canBlur) {
                base.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tintColor,
                        tint = HazeTint(tintColor.copy(alpha = (tintAlpha * 0.72f).coerceIn(0.24f, 0.84f))),
                        blurRadius = radiusDp.dp,
                        noiseFactor = noise.coerceIn(0f, 0.08f)
                    )
                )
            } else {
                base.background(tintColor.copy(alpha = tintAlpha.coerceAtLeast(0.84f)))
            }
            blurred.border(BorderStroke(1.dp, edgeBrush), shape)
        }

        GlassStyle.LIQUID_GLASS -> {
            if (canUseLiquidBackdrop && layerBackdrop != null) {
                // Do NOT pre-clip before drawBackdrop so refraction & specular rim render cleanly.
                // Guard lens strictly to API 33+ and clamp refraction to prevent RenderNode/AGSL crashes.
                val safeBlurDp = (radiusDp * 0.34f).coerceIn(3f, 14f)
                val safeRefractionHeightDp = (radiusDp * 0.52f).coerceIn(7f, 16f)
                val safeRefractionAmountDp = (radiusDp * 1.15f).coerceIn(12f, 26f)
                val surfaceTintAlpha = (tintAlpha * 0.24f).coerceIn(0.08f, 0.34f)
                this.drawBackdrop(
                    backdrop = layerBackdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        blur(safeBlurDp.dp.toPx())
                        if (allowLens && size.minDimension >= safeRefractionHeightDp.dp.toPx() * 2.1f) {
                            lens(
                                refractionHeight = safeRefractionHeightDp.dp.toPx(),
                                refractionAmount = safeRefractionAmountDp.dp.toPx(),
                                depthEffect = true,
                                chromaticAberration = size.minDimension >= 44.dp.toPx()
                            )
                        }
                    },
                    highlight = { Highlight.Default },
                    shadow = { null },
                    innerShadow = { null },
                    onDrawSurface = {
                        // Subtle translucent glass tint + crisp specular top-edge sheen so glass never looks hollow
                        drawRect(color = tintColor.copy(alpha = surfaceTintAlpha))
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = if (isDark) 0.16f else 0.38f),
                                    Color.Transparent,
                                    Color.White.copy(alpha = if (isDark) 0.06f else 0.18f)
                                )
                            )
                        )
                    }
                ).border(BorderStroke(1.dp, edgeBrush), shape)
            } else if (hazeState != null && tokens.canBlur && allowBackdrop) {
                this.clip(shape)
                    .background(tintColor.copy(alpha = (tintAlpha * 0.36f).coerceIn(0.22f, 0.56f)))
                    .hazeEffect(
                        state = hazeState,
                        style = HazeStyle(
                            backgroundColor = tintColor.copy(alpha = 0.26f),
                            tint = HazeTint(tintColor.copy(alpha = (tintAlpha * 0.38f).coerceIn(0.18f, 0.54f))),
                            blurRadius = (radiusDp * 0.68f).dp,
                            noiseFactor = 0f
                        )
                    )
                    .border(BorderStroke(1.dp, edgeBrush), shape)
            } else {
                this.clip(shape)
                    .background(tintColor.copy(alpha = tintAlpha.coerceAtLeast(0.84f)))
                    .border(BorderStroke(1.dp, edgeBrush), shape)
            }
        }

        GlassStyle.SOFT_BLUR -> {
            val base = this.clip(shape)
            val blurred = if (sky != null) {
                base.cloudy(
                    sky = sky,
                    radius = (radiusDp * 1.1f).toInt().coerceIn(8, 25),
                    tint = tintColor.copy(alpha = (tintAlpha * 0.58f).coerceIn(0.16f, 0.72f)),
                    shape = shape
                )
            } else if (hazeState != null && tokens.canBlur) {
                base.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tintColor,
                        tint = HazeTint(tintColor.copy(alpha = (tintAlpha * 0.58f).coerceIn(0.16f, 0.72f))),
                        blurRadius = (radiusDp * 1.35f).dp,
                        noiseFactor = 0f
                    )
                )
            } else {
                base.background(tintColor.copy(alpha = tintAlpha.coerceAtLeast(0.82f)))
            }
            blurred.border(BorderStroke(0.75.dp, edgeBrush), shape)
        }

        GlassStyle.PROGRESSIVE_FADE -> {
            val base = this.clip(shape)
            val blurred = if (hazeState != null && tokens.canBlur) {
                base.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tintColor,
                        tint = HazeTint(tintColor.copy(alpha = (tintAlpha * 0.78f).coerceIn(0.24f, 0.88f))),
                        blurRadius = (radiusDp * 1.1f).dp,
                        noiseFactor = noise.coerceIn(0f, 0.10f)
                    )
                ) {
                    progressive = if (progressiveTopToBottom) {
                        HazeProgressive.verticalGradient(
                            startIntensity = 1f,
                            endIntensity = 0.06f
                        )
                    } else {
                        HazeProgressive.verticalGradient(
                            startIntensity = 0.08f,
                            endIntensity = 1f
                        )
                    }
                }
            } else {
                val gradient = if (progressiveTopToBottom) {
                    Brush.verticalGradient(listOf(tintColor.copy(alpha = 0.94f), tintColor.copy(alpha = 0.25f)))
                } else {
                    Brush.verticalGradient(listOf(tintColor.copy(alpha = 0.25f), tintColor.copy(alpha = 0.94f)))
                }
                base.background(gradient)
            }
            blurred.border(BorderStroke(1.dp, edgeBrush), shape)
        }

        GlassStyle.ACRYLIC_GRAIN -> {
            val effectiveNoise = noise.coerceIn(0.08f, 0.25f)
            val base = this.clip(shape)
            val blurred = if (hazeState != null && tokens.canBlur) {
                base.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tintColor,
                        tint = HazeTint(tintColor.copy(alpha = (tintAlpha * 0.84f).coerceIn(0.32f, 0.90f))),
                        blurRadius = (radiusDp * 0.92f).dp,
                        noiseFactor = effectiveNoise
                    )
                )
            } else {
                base.background(tintColor.copy(alpha = tintAlpha.coerceAtLeast(0.86f)))
            }
            blurred
                .drawWithContent {
                    drawContent()
                    val dotColor = if (isDark) Color.White else Color.Black
                    val alpha = (effectiveNoise * 0.58f).coerceIn(0.04f, 0.16f)
                    val count = AcrylicGrainPoints.size / 2
                    for (i in 0 until count) {
                        val x = AcrylicGrainPoints[i * 2] * size.width
                        val y = AcrylicGrainPoints[i * 2 + 1] * size.height
                        drawCircle(
                            color = dotColor.copy(alpha = alpha),
                            radius = 1.35f,
                            center = Offset(x, y)
                        )
                    }
                }
                .border(BorderStroke(1.dp, edgeBrush), shape)
        }

        GlassStyle.CLEAR_GLASS -> {
            val clearTint = (tintAlpha * 0.24f).coerceIn(0.10f, 0.30f)
            val base = this.clip(shape).background(tintColor.copy(alpha = clearTint * 0.85f))
            val blurred = if (hazeState != null && tokens.canBlur) {
                base.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(
                        backgroundColor = tintColor.copy(alpha = 0.16f),
                        tint = HazeTint(tintColor.copy(alpha = clearTint)),
                        blurRadius = (radiusDp * 0.32f).coerceAtLeast(3f).dp,
                        noiseFactor = 0f
                    )
                )
            } else {
                base.background(tintColor.copy(alpha = clearTint.coerceAtLeast(0.28f)))
            }
            blurred.border(BorderStroke(1.25.dp, edgeBrush), shape)
        }

        GlassStyle.SOLID_TONAL -> {
            this.clip(shape)
                .background(tintColor)
                .border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)),
                    shape
                )
        }
    }
}

/**
 * Shared glass container with zero muddy grey elevation shadows and strict shape fidelity.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    config: GlassConfig = SonoraTheme.tokens.themeConfig.glass,
    tintColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    progressiveTopToBottom: Boolean = false,
    allowBackdrop: Boolean = true,
    allowLens: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier.sonoraGlass(
            shape = shape,
            config = config,
            tintColor = tintColor,
            progressiveTopToBottom = progressiveTopToBottom,
            allowBackdrop = allowBackdrop,
            allowLens = allowLens
        ),
        content = content
    )
}
