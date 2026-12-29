package com.example.core.designsystem

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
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
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp)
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

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Kept for compatibility with any caller needing a solid brush matching the new flat main canvas.
 */
@Composable
fun sonoraAmbientGradientBrush(): Brush {
    val flat = SonoraTheme.tokens.flatBackgroundColor
    return remember(flat) { Brush.verticalGradient(listOf(flat, flat)) }
}

/**
 * Flat solid main background derived from the active accent hue at very low saturation:
 * tone 96 in day mode, tone 10 in night mode.
 */
@Composable
fun Modifier.sonoraAmbientBackground(): Modifier =
    this.background(SonoraTheme.tokens.flatBackgroundColor)

/**
 * Material 3 Expressive theme for Sonora:
 * - Vibrant / Expressive color schemes generated via MaterialKolor from current album art
 * - Flat Oklab solid background + tonal top-left header glow tokens with >= 4.5:1 WCAG contrast
 * - Animated transitions between tracks
 * - System bar icon contrast synchronized with day/night mode
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SonoraTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    albumArtAccent: Color? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeConfig.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val systemReduceMotion = remember(context) { isSystemReduceMotionEnabled(context) }
    val powerSave = remember(context) { isPowerSaveModeEnabled(context) }
    val canBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !powerSave

    val paletteStyle = when (themeConfig.paletteChoice) {
        VibrantPaletteChoice.VIBRANT -> PaletteStyle.Vibrant
        VibrantPaletteChoice.EXPRESSIVE -> PaletteStyle.Expressive
    }

    val resolvedSeed: Color = when {
        albumArtAccent != null && !SonoraColorEngine.isGrayscale(albumArtAccent) -> albumArtAccent
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            base.primary
        }
        else -> SonoraCalmBlueSeed
    }

    val targetScheme: ColorScheme = rememberDynamicColorScheme(
        seedColor = resolvedSeed,
        isDark = isDark,
        style = paletteStyle
    )

    val targetFlatBg = remember(resolvedSeed, isDark) {
        SonoraColorEngine.mainFlatBackground(resolvedSeed, isDark)
    }
    val targetGlow = remember(resolvedSeed, isDark) {
        SonoraColorEngine.headerGlowColor(resolvedSeed, isDark)
    }
    val targetHeaderTitle = remember(resolvedSeed, targetFlatBg, targetGlow, isDark) {
        SonoraColorEngine.headerTitleColor(resolvedSeed, targetFlatBg, targetGlow, isDark)
    }

    var lastIsDark by remember { mutableStateOf(isDark) }
    val themeJustChanged = lastIsDark != isDark
    SideEffect { lastIsDark = isDark }
    val colorAnimSpec = if (systemReduceMotion || themeJustChanged) snap<Color>() else tween<Color>(450)
    val primary by animateColorAsState(targetScheme.primary, colorAnimSpec, label = "primary")
    val onPrimary by animateColorAsState(targetScheme.onPrimary, colorAnimSpec, label = "onPrimary")
    val primaryContainer by animateColorAsState(targetScheme.primaryContainer, colorAnimSpec, label = "primaryContainer")
    val onPrimaryContainer by animateColorAsState(targetScheme.onPrimaryContainer, colorAnimSpec, label = "onPrimaryContainer")
    val secondary by animateColorAsState(targetScheme.secondary, colorAnimSpec, label = "secondary")
    val onSecondary by animateColorAsState(targetScheme.onSecondary, colorAnimSpec, label = "onSecondary")
    val secondaryContainer by animateColorAsState(targetScheme.secondaryContainer, colorAnimSpec, label = "secondaryContainer")
    val onSecondaryContainer by animateColorAsState(targetScheme.onSecondaryContainer, colorAnimSpec, label = "onSecondaryContainer")
    val tertiary by animateColorAsState(targetScheme.tertiary, colorAnimSpec, label = "tertiary")
    val onTertiary by animateColorAsState(targetScheme.onTertiary, colorAnimSpec, label = "onTertiary")
    val tertiaryContainer by animateColorAsState(targetScheme.tertiaryContainer, colorAnimSpec, label = "tertiaryContainer")
    val onTertiaryContainer by animateColorAsState(targetScheme.onTertiaryContainer, colorAnimSpec, label = "onTertiaryContainer")
    val flatBg by animateColorAsState(targetFlatBg, colorAnimSpec, label = "flatBg")
    val glowColor by animateColorAsState(targetGlow, colorAnimSpec, label = "headerGlow")
    val headerTitle by animateColorAsState(targetHeaderTitle, colorAnimSpec, label = "headerTitle")
    val background by animateColorAsState(targetFlatBg, colorAnimSpec, label = "background")
    val onBackground by animateColorAsState(targetScheme.onBackground, colorAnimSpec, label = "onBackground")
    val surface by animateColorAsState(targetFlatBg, colorAnimSpec, label = "surface")
    val onSurface by animateColorAsState(targetScheme.onSurface, colorAnimSpec, label = "onSurface")
    val surfaceVariant by animateColorAsState(targetScheme.surfaceVariant, colorAnimSpec, label = "surfaceVariant")
    val onSurfaceVariant by animateColorAsState(targetScheme.onSurfaceVariant, colorAnimSpec, label = "onSurfaceVariant")
    val surfaceContainerLowest by animateColorAsState(targetScheme.surfaceContainerLowest, colorAnimSpec, label = "surfaceLowest")
    val surfaceContainerLow by animateColorAsState(targetScheme.surfaceContainerLow, colorAnimSpec, label = "surfaceLow")
    val surfaceContainer by animateColorAsState(targetScheme.surfaceContainer, colorAnimSpec, label = "surfaceContainer")
    val surfaceContainerHigh by animateColorAsState(targetScheme.surfaceContainerHigh, colorAnimSpec, label = "surfaceHigh")
    val surfaceContainerHighest by animateColorAsState(targetScheme.surfaceContainerHighest, colorAnimSpec, label = "surfaceHighest")
    val outline by animateColorAsState(targetScheme.outline, colorAnimSpec, label = "outline")
    val outlineVariant by animateColorAsState(targetScheme.outlineVariant, colorAnimSpec, label = "outlineVariant")
    val inverseSurface by animateColorAsState(targetScheme.inverseSurface, colorAnimSpec, label = "inverseSurface")
    val inverseOnSurface by animateColorAsState(targetScheme.inverseOnSurface, colorAnimSpec, label = "inverseOnSurface")
    val inversePrimary by animateColorAsState(targetScheme.inversePrimary, colorAnimSpec, label = "inversePrimary")
    val error by animateColorAsState(targetScheme.error, colorAnimSpec, label = "error")
    val onError by animateColorAsState(targetScheme.onError, colorAnimSpec, label = "onError")
    val errorContainer by animateColorAsState(targetScheme.errorContainer, colorAnimSpec, label = "errorContainer")
    val onErrorContainer by animateColorAsState(targetScheme.onErrorContainer, colorAnimSpec, label = "onErrorContainer")

    val colorScheme = targetScheme.copy(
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
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = outline,
        outlineVariant = outlineVariant,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        inversePrimary = inversePrimary,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer
    )

    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isStatusBarContrastEnforced = false
                window.isNavigationBarContrastEnforced = false
            }
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val motionScheme = if (systemReduceMotion) MotionScheme.standard() else MotionScheme.expressive()
    val tokens = SonoraVisualTokens(
        spacing = SonoraSpacing(),
        motion = SonoraMotion(reduceMotion = systemReduceMotion),
        themeConfig = themeConfig.copy(reduceMotion = systemReduceMotion),
        isDark = isDark,
        canBlur = canBlur,
        apiLevel = Build.VERSION.SDK_INT,
        accentSeedColor = resolvedSeed,
        flatBackgroundColor = flatBg,
        headerGlowColor = glowColor,
        headerTitleColor = headerTitle
    )

    CompositionLocalProvider(LocalSonoraTokens provides tokens) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motionScheme,
            shapes = SonoraBaseShapes,
            typography = sonoraTypography(preset = themeConfig.fontPreset, isRtl = isRtl),
            content = content
        )
    }
}

@Composable
fun SonoraTheme(
    themeMode: ThemeMode,
    particlesEnabled: Boolean = true,
    albumArtAccent: Color? = null,
    content: @Composable () -> Unit
) = SonoraTheme(
    themeConfig = ThemeConfig(themeMode = themeMode, particlesEnabled = particlesEnabled),
    albumArtAccent = albumArtAccent,
    content = content
)
