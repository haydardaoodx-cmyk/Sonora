package com.example.core.designsystem

import android.content.Context
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.materialkolor.PaletteStyle
import com.materialkolor.material3.rememberDynamicColorScheme

val LocalSonoraTokens = staticCompositionLocalOf { SonoraVisualTokens() }

object SonoraTheme {
    val tokens: SonoraVisualTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalSonoraTokens.current
}

private val SonoraBaseShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

internal fun isSystemReduceMotionEnabled(context: Context): Boolean = runCatching {
    val scale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    )
    scale <= 0.01f
}.getOrDefault(false)

internal fun isPowerSaveModeEnabled(context: Context): Boolean = runCatching {
    context.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
}.getOrDefault(false)

/**
 * Material 3 Expressive theme for Sonora:
 * - Tonal color scheme generated from current album art via MaterialKolor, animated between tracks
 * - Fallback chain: album art seed -> system dynamic color (API 31+) -> calm blue seed (#3B6EA5)
 * - Appearance options: System, Light, Dark only
 * - Single bundled rounded geometric font (Google Sans Flex)
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SonoraTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    particlesEnabled: Boolean = true,
    albumArtAccent: Color? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val systemReduceMotion = remember(context) { isSystemReduceMotionEnabled(context) }
    val powerSave = remember(context) { isPowerSaveModeEnabled(context) }
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !powerSave

    val targetScheme: ColorScheme = when {
        albumArtAccent != null -> rememberDynamicColorScheme(
            seedColor = albumArtAccent,
            isDark = isDark,
            style = PaletteStyle.TonalSpot
        )
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> rememberDynamicColorScheme(
            seedColor = SonoraCalmBlueSeed,
            isDark = isDark,
            style = PaletteStyle.TonalSpot
        )
    }

    val colorAnimSpec = if (systemReduceMotion) tween<Color>(0) else tween<Color>(450)
    val primary by animateColorAsState(targetScheme.primary, colorAnimSpec, label = "primary")
    val onPrimary by animateColorAsState(targetScheme.onPrimary, colorAnimSpec, label = "onPrimary")
    val primaryContainer by animateColorAsState(targetScheme.primaryContainer, colorAnimSpec, label = "primaryContainer")
    val onPrimaryContainer by animateColorAsState(targetScheme.onPrimaryContainer, colorAnimSpec, label = "onPrimaryContainer")
    val secondary by animateColorAsState(targetScheme.secondary, colorAnimSpec, label = "secondary")
    val secondaryContainer by animateColorAsState(targetScheme.secondaryContainer, colorAnimSpec, label = "secondaryContainer")
    val tertiary by animateColorAsState(targetScheme.tertiary, colorAnimSpec, label = "tertiary")
    val tertiaryContainer by animateColorAsState(targetScheme.tertiaryContainer, colorAnimSpec, label = "tertiaryContainer")
    val background by animateColorAsState(targetScheme.background, colorAnimSpec, label = "background")
    val surface by animateColorAsState(targetScheme.surface, colorAnimSpec, label = "surface")
    val surfaceContainerLow by animateColorAsState(targetScheme.surfaceContainerLow, colorAnimSpec, label = "surfaceLow")
    val surfaceContainer by animateColorAsState(targetScheme.surfaceContainer, colorAnimSpec, label = "surfaceContainer")
    val surfaceContainerHigh by animateColorAsState(targetScheme.surfaceContainerHigh, colorAnimSpec, label = "surfaceHigh")

    val colorScheme = targetScheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        secondaryContainer = secondaryContainer,
        tertiary = tertiary,
        tertiaryContainer = tertiaryContainer,
        background = background,
        surface = surface,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh
    )

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val motionScheme = if (systemReduceMotion) MotionScheme.standard() else MotionScheme.expressive()
    val tokens = SonoraVisualTokens(
        spacing = SonoraSpacing(),
        motion = SonoraMotion(reduceMotion = systemReduceMotion),
        themeConfig = ThemeConfig(
            themeMode = themeMode,
            particlesEnabled = particlesEnabled,
            reduceMotion = systemReduceMotion
        ),
        isDark = isDark,
        canBlur = canBlur
    )

    CompositionLocalProvider(LocalSonoraTokens provides tokens) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motionScheme,
            shapes = SonoraBaseShapes,
            typography = sonoraTypography(isRtl = isRtl),
            content = content
        )
    }
}
