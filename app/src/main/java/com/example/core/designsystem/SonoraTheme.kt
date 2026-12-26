package com.example.core.designsystem

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

val LocalSonoraTokens = staticCompositionLocalOf { SonoraVisualTokens() }

object SonoraTheme {
    val tokens: SonoraVisualTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSonoraTokens.current
}

/**
 * Pure-Kotlin vivid Material 3 Expressive tonal palette generator supporting:
 * - 6 PaletteStyle modes (TONAL, VIBRANT, EXPRESSIVE, FIDELITY, RAINBOW, MONOCHROME)
 * - Light, Dark, and pure-black AMOLED surfaces
 * - Contrast slider (0f..1f) with WCAG luminance-verified foreground colors (>= 4.5:1)
 * - ZERO flat translucent beige containers; every container is a rich solid tonal surface.
 */
object SonoraColorEngine {

    private data class StyleParams(
        val pSat: Float,
        val sHueShift: Float,
        val sSat: Float,
        val tHueShift: Float,
        val tSat: Float,
        val neutralSat: Float
    )

    fun relativeLuminance(color: Color): Double {
        fun channel(c: Float): Double {
            val v = c.toDouble().coerceIn(0.0, 1.0)
            return if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
    }

    fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val hi = max(l1, l2)
        val lo = min(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun rgbToHsl(c: Color): FloatArray {
        val r = c.red
        val g = c.green
        val b = c.blue
        val mx = max(r, max(g, b))
        val mn = min(r, min(g, b))
        val delta = mx - mn
        val l = (mx + mn) / 2f
        val s = if (delta == 0f) 0f else delta / (1f - kotlin.math.abs(2f * l - 1f)).coerceAtLeast(1e-5f)
        val h = when {
            delta == 0f -> 0f
            mx == r -> 60f * (((g - b) / delta) % 6f)
            mx == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        return floatArrayOf((h + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
    }

    private fun hslToColor(h: Float, s: Float, l: Float): Color {
        val hue = ((h % 360f) + 360f) % 360f
        val sat = s.coerceIn(0f, 1f)
        val lig = l.coerceIn(0f, 1f)
        val c = (1f - kotlin.math.abs(2f * lig - 1f)) * sat
        val x = c * (1f - kotlin.math.abs((hue / 60f) % 2f - 1f))
        val m = lig - c / 2f
        val (r1, g1, b1) = when {
            hue < 60f -> Triple(c, x, 0f)
            hue < 120f -> Triple(x, c, 0f)
            hue < 180f -> Triple(0f, c, x)
            hue < 240f -> Triple(0f, x, c)
            hue < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(
            red = (r1 + m).coerceIn(0f, 1f),
            green = (g1 + m).coerceIn(0f, 1f),
            blue = (b1 + m).coerceIn(0f, 1f),
            alpha = 1f
        )
    }

    /** Pick crisp, high-contrast foreground color guaranteed >= 4.5:1 when possible. */
    fun bestOnColor(bg: Color, darkCandidate: Color, lightCandidate: Color): Color {
        val dc = contrastRatio(darkCandidate, bg)
        val lc = contrastRatio(lightCandidate, bg)
        if (dc >= lc && dc >= 4.5) return darkCandidate
        if (lc >= dc && lc >= 4.5) return lightCandidate
        val whiteC = contrastRatio(Color.White, bg)
        val blackC = contrastRatio(Color.Black, bg)
        return if (whiteC >= blackC) Color.White else Color.Black
    }

    fun generateScheme(
        seed: Color,
        style: PaletteStyle,
        isDark: Boolean,
        amoled: Boolean,
        contrastLevel: Float
    ): ColorScheme {
        val cLevel = contrastLevel.coerceIn(0f, 1f)
        val hsl = rgbToHsl(seed)
        val baseHue = hsl[0]
        val baseSat = hsl[1].coerceAtLeast(0.18f)

        val styleParams = when (style) {
            PaletteStyle.TONAL -> StyleParams(baseSat.coerceIn(0.45f, 0.72f), 18f, 0.42f, 68f, 0.48f, 0.10f)
            PaletteStyle.VIBRANT -> StyleParams(0.95f, 28f, 0.78f, 138f, 0.80f, 0.12f)
            PaletteStyle.EXPRESSIVE -> StyleParams(0.92f, 118f, 0.70f, 212f, 0.82f, 0.14f)
            PaletteStyle.FIDELITY -> StyleParams(baseSat.coerceIn(0.60f, 0.96f), 12f, (baseSat * 0.65f).coerceIn(0.30f, 0.70f), 55f, (baseSat * 0.75f).coerceIn(0.40f, 0.82f), 0.10f)
            PaletteStyle.RAINBOW -> StyleParams(0.96f, 65f, 0.85f, 185f, 0.88f, 0.10f)
            PaletteStyle.MONOCHROME -> StyleParams(0.06f, 0f, 0.04f, 0f, 0.05f, 0.02f)
        }
        val (pSat, sHueShift, sSat, tHueShift, tSat, neutralSat) = styleParams

        val secHue = (baseHue + sHueShift) % 360f
        val terHue = (baseHue + tHueShift) % 360f

        return if (isDark) {
            val primary = hslToColor(baseHue, pSat, 0.70f + cLevel * 0.08f)
            val primaryContainer = hslToColor(baseHue, (pSat * 0.72f).coerceAtMost(0.85f), 0.25f + cLevel * 0.04f)
            val secondary = hslToColor(secHue, sSat, 0.74f + cLevel * 0.06f)
            val secondaryContainer = hslToColor(secHue, (sSat * 0.68f).coerceAtMost(0.80f), 0.23f + cLevel * 0.04f)
            val tertiary = hslToColor(terHue, tSat, 0.72f + cLevel * 0.06f)
            val tertiaryContainer = hslToColor(terHue, (tSat * 0.70f).coerceAtMost(0.82f), 0.24f + cLevel * 0.04f)

            val bg = if (amoled) Color(0xFF000000) else hslToColor(baseHue, neutralSat, 0.065f)
            val lowest = if (amoled) Color(0xFF000000) else hslToColor(baseHue, neutralSat, 0.045f)
            val low = if (amoled) Color(0xFF0A0A0D) else hslToColor(baseHue, neutralSat * 1.1f, 0.105f)
            val container = if (amoled) Color(0xFF131218) else hslToColor(baseHue, neutralSat * 1.25f, 0.145f)
            val high = if (amoled) Color(0xFF1D1B24) else hslToColor(baseHue, neutralSat * 1.35f, 0.195f)
            val highest = if (amoled) Color(0xFF282532) else hslToColor(baseHue, neutralSat * 1.45f, 0.250f)

            val onSurface = hslToColor(baseHue, neutralSat * 0.4f, 0.96f)
            val onSurfaceVariant = hslToColor(baseHue, neutralSat * 0.5f, 0.75f + cLevel * 0.10f)
            val onPrimary = bestOnColor(primary, hslToColor(baseHue, 0.9f, 0.10f), Color.White)
            val onSecondary = bestOnColor(secondary, hslToColor(secHue, 0.85f, 0.10f), Color.White)
            val onTertiary = bestOnColor(tertiary, hslToColor(terHue, 0.85f, 0.10f), Color.White)
            val onPrimaryContainer = bestOnColor(primaryContainer, Color(0xFF100B14), hslToColor(baseHue, 0.9f, 0.92f))
            val onSecondaryContainer = bestOnColor(secondaryContainer, Color(0xFF100B14), hslToColor(secHue, 0.85f, 0.92f))
            val onTertiaryContainer = bestOnColor(tertiaryContainer, Color(0xFF100B14), hslToColor(terHue, 0.85f, 0.92f))

            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                tertiary = tertiary,
                onTertiary = onTertiary,
                tertiaryContainer = tertiaryContainer,
                onTertiaryContainer = onTertiaryContainer,
                background = bg,
                onBackground = onSurface,
                surface = bg,
                onSurface = onSurface,
                surfaceVariant = container,
                onSurfaceVariant = onSurfaceVariant,
                surfaceContainerLowest = lowest,
                surfaceContainerLow = low,
                surfaceContainer = container,
                surfaceContainerHigh = high,
                surfaceContainerHighest = highest,
                outline = hslToColor(baseHue, neutralSat, 0.55f + cLevel * 0.12f),
                outlineVariant = hslToColor(baseHue, neutralSat * 1.1f, 0.27f + cLevel * 0.08f),
                error = Color(0xFFFFB4AB),
                onError = Color(0xFF690005),
                errorContainer = Color(0xFF93000A),
                onErrorContainer = Color(0xFFFFDAD6)
            )
        } else {
            val primary = hslToColor(baseHue, pSat, 0.39f - cLevel * 0.08f)
            val primaryContainer = hslToColor(baseHue, (pSat * 0.78f).coerceAtMost(0.90f), 0.88f - cLevel * 0.04f)
            val secondary = hslToColor(secHue, sSat, 0.36f - cLevel * 0.06f)
            val secondaryContainer = hslToColor(secHue, (sSat * 0.65f).coerceAtMost(0.85f), 0.87f - cLevel * 0.03f)
            val tertiary = hslToColor(terHue, tSat, 0.35f - cLevel * 0.06f)
            val tertiaryContainer = hslToColor(terHue, (tSat * 0.70f).coerceAtMost(0.85f), 0.88f - cLevel * 0.03f)

            val bg = hslToColor(baseHue, neutralSat * 0.9f, 0.975f)
            val lowest = Color(0xFFFFFFFF)
            val low = hslToColor(baseHue, neutralSat * 1.1f, 0.945f)
            val container = hslToColor(baseHue, neutralSat * 1.2f, 0.915f)
            val high = hslToColor(baseHue, neutralSat * 1.3f, 0.88f)
            val highest = hslToColor(baseHue, neutralSat * 1.4f, 0.84f)

            val onSurface = hslToColor(baseHue, neutralSat * 0.5f, 0.09f)
            val onSurfaceVariant = hslToColor(baseHue, neutralSat * 0.6f, 0.30f - cLevel * 0.09f)
            val onPrimary = bestOnColor(primary, Color(0xFF0A0A0D), Color.White)
            val onSecondary = bestOnColor(secondary, Color(0xFF0A0A0D), Color.White)
            val onTertiary = bestOnColor(tertiary, Color(0xFF0A0A0D), Color.White)
            val onPrimaryContainer = bestOnColor(primaryContainer, hslToColor(baseHue, 0.9f, 0.14f), Color.White)
            val onSecondaryContainer = bestOnColor(secondaryContainer, hslToColor(secHue, 0.85f, 0.14f), Color.White)
            val onTertiaryContainer = bestOnColor(tertiaryContainer, hslToColor(terHue, 0.85f, 0.14f), Color.White)

            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                tertiary = tertiary,
                onTertiary = onTertiary,
                tertiaryContainer = tertiaryContainer,
                onTertiaryContainer = onTertiaryContainer,
                background = bg,
                onBackground = onSurface,
                surface = bg,
                onSurface = onSurface,
                surfaceVariant = container,
                onSurfaceVariant = onSurfaceVariant,
                surfaceContainerLowest = lowest,
                surfaceContainerLow = low,
                surfaceContainer = container,
                surfaceContainerHigh = high,
                surfaceContainerHighest = highest,
                outline = hslToColor(baseHue, neutralSat, 0.44f - cLevel * 0.12f),
                outlineVariant = hslToColor(baseHue, neutralSat * 1.0f, 0.76f - cLevel * 0.08f),
                error = Color(0xFFBA1A1A),
                onError = Color.White,
                errorContainer = Color(0xFFFFDAD6),
                onErrorContainer = Color(0xFF410002)
            )
        }
    }
}

private fun buildShapes(cornerScale: Float): Shapes {
    val s = cornerScale.coerceIn(0.4f, 1.5f)
    return Shapes(
        extraSmall = RoundedCornerShape((8f * s).dp),
        small = RoundedCornerShape((14f * s).dp),
        medium = RoundedCornerShape((20f * s).dp),
        large = RoundedCornerShape((26f * s).dp),
        extraLarge = RoundedCornerShape((34f * s).dp)
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SonoraTheme(
    config: ThemeConfig = ThemeConfig(),
    albumArtAccent: Color? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val hourOfDay = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    val isDark = when (config.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.SCHEDULED -> hourOfDay >= 19 || hourOfDay < 7
    }
    val isAmoled = config.themeMode == ThemeMode.AMOLED

    val effectiveUseDynamic = config.colorSource == ColorSource.SYSTEM &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val resolvedSeed: Color = when (config.colorSource) {
        ColorSource.CUSTOM -> Color(config.customSeedArgb.toInt())
        ColorSource.ALBUM_ART -> albumArtAccent ?: config.seedPalette.seedColor
        ColorSource.PALETTE -> config.seedPalette.seedColor
        ColorSource.SYSTEM -> albumArtAccent ?: config.seedPalette.seedColor
    }

    val targetScheme: ColorScheme = when {
        effectiveUseDynamic -> {
            val base = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isAmoled) {
                base.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceContainerLowest = Color.Black
                )
            } else base
        }
        else -> SonoraColorEngine.generateScheme(
            seed = resolvedSeed,
            style = config.paletteStyle,
            isDark = isDark,
            amoled = isAmoled,
            contrastLevel = config.contrastLevel
        )
    }

    val colorAnimSpec = if (config.reduceMotion) tween<Color>(0) else tween<Color>(420)
    val animatedPrimary by animateColorAsState(targetScheme.primary, colorAnimSpec, label = "primary")
    val animatedOnPrimary by animateColorAsState(targetScheme.onPrimary, colorAnimSpec, label = "onPrimary")
    val animatedPrimaryContainer by animateColorAsState(targetScheme.primaryContainer, colorAnimSpec, label = "primaryContainer")
    val animatedSecondary by animateColorAsState(targetScheme.secondary, colorAnimSpec, label = "secondary")
    val animatedSecondaryContainer by animateColorAsState(targetScheme.secondaryContainer, colorAnimSpec, label = "secondaryContainer")
    val animatedTertiary by animateColorAsState(targetScheme.tertiary, colorAnimSpec, label = "tertiary")
    val animatedTertiaryContainer by animateColorAsState(targetScheme.tertiaryContainer, colorAnimSpec, label = "tertiaryContainer")
    val animatedBackground by animateColorAsState(targetScheme.background, colorAnimSpec, label = "background")
    val animatedSurface by animateColorAsState(targetScheme.surface, colorAnimSpec, label = "surface")

    val colorScheme = targetScheme.copy(
        primary = animatedPrimary,
        onPrimary = animatedOnPrimary,
        primaryContainer = animatedPrimaryContainer,
        secondary = animatedSecondary,
        secondaryContainer = animatedSecondaryContainer,
        tertiary = animatedTertiary,
        tertiaryContainer = animatedTertiaryContainer,
        background = animatedBackground,
        surface = animatedSurface
    )

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && config.blurStrengthDp > 0.5f

    val motionScheme = if (config.reduceMotion || config.animationSpeed <= 0.05f) {
        MotionScheme.standard()
    } else {
        MotionScheme.expressive()
    }

    val tokens = SonoraVisualTokens(
        spacing = SonoraSpacing(),
        motion = SonoraMotion(
            speedMultiplier = config.animationSpeed,
            reduceMotion = config.reduceMotion,
            intensity = config.intensity
        ),
        themeConfig = config,
        isDark = isDark,
        isAmoled = isAmoled,
        canBlur = canBlur
    )

    CompositionLocalProvider(LocalSonoraTokens provides tokens) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motionScheme,
            shapes = buildShapes(config.cornerScale),
            typography = sonoraTypography(
                isRtl = isRtl,
                preset = config.fontPreset,
                fontScale = config.fontScale,
                weightOffset = config.fontWeightOffset,
                width = config.fontWidth,
                roundness = config.fontRoundness
            ),
            content = content
        )
    }
}
