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

val LocalSonoraTokens = staticCompositionLocalOf { SonoraVisualTokens() }

object SonoraTheme {
    val tokens: SonoraVisualTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSonoraTokens.current
}

// Curated Obsidian Vinyl Dark surfaces (warm charcoal-violet, pure black only in AMOLED mode)
private val ObsidianBackground = Color(0xFF0F0E13)
private val ObsidianSurfaceLowest = Color(0xFF0A090D)
private val ObsidianSurfaceLow = Color(0xFF17151C)
private val ObsidianSurfaceContainer = Color(0xFF1E1B24)
private val ObsidianSurfaceHigh = Color(0xFF282430)
private val ObsidianSurfaceHighest = Color(0xFF332E3C)
private val ObsidianOnSurface = Color(0xFFF3EFF6)
private val ObsidianOnSurfaceVariant = Color(0xFFC1B9C9)
private val ObsidianOutline = Color(0xFF8C8496)
private val ObsidianOutlineVariant = Color(0xFF3D3746)

// Warm Ivory Studio Light surfaces
private val IvoryBackground = Color(0xFFF9F6F2)
private val IvorySurfaceLowest = Color(0xFFFFFFFF)
private val IvorySurfaceLow = Color(0xFFF3EEE8)
private val IvorySurfaceContainer = Color(0xFFECE6DF)
private val IvorySurfaceHigh = Color(0xFFE5DDD4)
private val IvorySurfaceHighest = Color(0xFFDCD3C8)
private val IvoryOnSurface = Color(0xFF1C191E)
private val IvoryOnSurfaceVariant = Color(0xFF534C57)
private val IvoryOutline = Color(0xFF817985)
private val IvoryOutlineVariant = Color(0xFFD3C9BF)

private fun buildDarkScheme(primary: Color, secondary: Color, tertiary: Color, amoled: Boolean): ColorScheme {
    val bg = if (amoled) Color(0xFF000000) else ObsidianBackground
    val low = if (amoled) Color(0xFF0B0A0E) else ObsidianSurfaceLow
    val container = if (amoled) Color(0xFF131118) else ObsidianSurfaceContainer
    val high = if (amoled) Color(0xFF1D1A24) else ObsidianSurfaceHigh
    val highest = if (amoled) Color(0xFF272330) else ObsidianSurfaceHighest

    return darkColorScheme(
        primary = primary,
        onPrimary = Color(0xFF1F130D),
        primaryContainer = primary.copy(alpha = 0.22f),
        onPrimaryContainer = primary,
        secondary = secondary,
        onSecondary = Color(0xFF261C17),
        secondaryContainer = secondary.copy(alpha = 0.18f),
        onSecondaryContainer = ObsidianOnSurface,
        tertiary = tertiary,
        onTertiary = Color(0xFF22200D),
        tertiaryContainer = tertiary.copy(alpha = 0.20f),
        onTertiaryContainer = tertiary,
        background = bg,
        onBackground = ObsidianOnSurface,
        surface = bg,
        onSurface = ObsidianOnSurface,
        surfaceVariant = container,
        onSurfaceVariant = ObsidianOnSurfaceVariant,
        surfaceContainerLowest = if (amoled) Color(0xFF000000) else ObsidianSurfaceLowest,
        surfaceContainerLow = low,
        surfaceContainer = container,
        surfaceContainerHigh = high,
        surfaceContainerHighest = highest,
        outline = ObsidianOutline,
        outlineVariant = ObsidianOutlineVariant,
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF531B1A),
        onErrorContainer = Color(0xFFFFDAD6)
    )
}

private fun buildLightScheme(primary: Color, secondary: Color, tertiary: Color): ColorScheme = lightColorScheme(
    primary = primary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = primary.copy(alpha = 0.13f),
    onPrimaryContainer = primary,
    secondary = secondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = secondary.copy(alpha = 0.14f),
    onSecondaryContainer = IvoryOnSurface,
    tertiary = tertiary,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = tertiary.copy(alpha = 0.14f),
    onTertiaryContainer = tertiary,
    background = IvoryBackground,
    onBackground = IvoryOnSurface,
    surface = IvoryBackground,
    onSurface = IvoryOnSurface,
    surfaceVariant = IvorySurfaceContainer,
    onSurfaceVariant = IvoryOnSurfaceVariant,
    surfaceContainerLowest = IvorySurfaceLowest,
    surfaceContainerLow = IvorySurfaceLow,
    surfaceContainer = IvorySurfaceContainer,
    surfaceContainerHigh = IvorySurfaceHigh,
    surfaceContainerHighest = IvorySurfaceHighest,
    outline = IvoryOutline,
    outlineVariant = IvoryOutlineVariant,
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private fun buildShapes(cornerScale: Float): Shapes {
    val s = cornerScale.coerceIn(0.4f, 1.5f)
    return Shapes(
        extraSmall = RoundedCornerShape((8f * s).dp),
        small = RoundedCornerShape((12f * s).dp),
        medium = RoundedCornerShape((18f * s).dp),
        large = RoundedCornerShape((24f * s).dp),
        extraLarge = RoundedCornerShape((32f * s).dp)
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

    val effectiveUseDynamic = (config.colorSource == ColorSource.SYSTEM || config.useDynamicColor) &&
        config.colorSource != ColorSource.CUSTOM &&
        config.colorSource != ColorSource.PALETTE &&
        config.colorSource != ColorSource.ALBUM_ART

    val resolvedSeedPrimary: Color = when (config.colorSource) {
        ColorSource.CUSTOM -> Color(config.customSeedArgb.toInt())
        ColorSource.ALBUM_ART -> albumArtAccent ?: if (isDark) config.seedPalette.primaryDark else config.seedPalette.primaryLight
        ColorSource.PALETTE -> if (isDark) config.seedPalette.primaryDark else config.seedPalette.primaryLight
        ColorSource.SYSTEM -> albumArtAccent ?: if (isDark) config.seedPalette.primaryDark else config.seedPalette.primaryLight
    }

    val targetScheme: ColorScheme = when {
        effectiveUseDynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isAmoled) {
                base.copy(
                    background = Color.Black,
                    surface = Color.Black,
                    surfaceContainerLowest = Color.Black
                )
            } else base
        }
        isDark -> buildDarkScheme(
            primary = resolvedSeedPrimary,
            secondary = config.seedPalette.secondaryDark,
            tertiary = config.seedPalette.tertiaryDark,
            amoled = isAmoled
        )
        else -> buildLightScheme(
            primary = resolvedSeedPrimary,
            secondary = config.seedPalette.secondaryLight,
            tertiary = config.seedPalette.tertiaryLight
        )
    }

    val colorAnimSpec = if (config.reduceMotion) tween<Color>(0) else tween<Color>(450)
    val animatedPrimary by animateColorAsState(targetScheme.primary, colorAnimSpec, label = "primary")
    val animatedPrimaryContainer by animateColorAsState(targetScheme.primaryContainer, colorAnimSpec, label = "primaryContainer")
    val animatedBackground by animateColorAsState(targetScheme.background, colorAnimSpec, label = "background")
    val animatedSurface by animateColorAsState(targetScheme.surface, colorAnimSpec, label = "surface")

    val colorScheme = targetScheme.copy(
        primary = animatedPrimary,
        primaryContainer = animatedPrimaryContainer,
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
            reduceMotion = config.reduceMotion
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
            typography = sonoraTypography(isRtl = isRtl),
            content = content
        )
    }
}
