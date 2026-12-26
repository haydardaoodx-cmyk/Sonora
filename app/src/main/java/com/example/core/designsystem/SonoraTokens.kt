package com.example.core.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Single source of truth for Sonora's visual tokens:
 * spacing, shapes, motion, theme modes, and curated seed palettes.
 */
@Immutable
data class SonoraSpacing(
    val xxs: Dp = 4.dp,
    val xs: Dp = 8.dp,
    val sm: Dp = 12.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    val xxl: Dp = 48.dp,
    val screenHorizontal: Dp = 16.dp,
    val touchTarget: Dp = 48.dp
)

@Immutable
data class SonoraMotion(
    val speedMultiplier: Float = 1f,
    val reduceMotion: Boolean = false
) {
    fun <T> expressiveSpring(
        dampingRatio: Float = Spring.DampingRatioMediumBouncy,
        stiffness: Float = Spring.StiffnessMediumLow
    ) = if (reduceMotion || speedMultiplier <= 0.05f) {
        spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    } else {
        spring<T>(
            dampingRatio = dampingRatio,
            stiffness = stiffness * speedMultiplier.coerceIn(0.4f, 1.5f)
        )
    }

    val spatialDurationMs: Int
        get() = if (reduceMotion || speedMultiplier <= 0.05f) 0
        else (280f / speedMultiplier.coerceIn(0.4f, 1.5f)).toInt()
}

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark"),
    AMOLED("amoled", "AMOLED")
}

enum class SeedPalette(
    val id: String,
    val displayName: String,
    val primaryDark: Color,
    val secondaryDark: Color,
    val tertiaryDark: Color,
    val primaryLight: Color,
    val secondaryLight: Color,
    val tertiaryLight: Color
) {
    TERRACOTTA(
        id = "terracotta",
        displayName = "Amber Vinyl",
        primaryDark = Color(0xFFFF9B66),
        secondaryDark = Color(0xFFE6BEAA),
        tertiaryDark = Color(0xFFCBBF86),
        primaryLight = Color(0xFF9F4314),
        secondaryLight = Color(0xFF775749),
        tertiaryLight = Color(0xFF665F2D)
    ),
    COBALT(
        id = "cobalt",
        displayName = "Studio Cobalt",
        primaryDark = Color(0xFF9CC0FF),
        secondaryDark = Color(0xFFB9C7E0),
        tertiaryDark = Color(0xFFDABDE8),
        primaryLight = Color(0xFF285EA7),
        secondaryLight = Color(0xFF545F71),
        tertiaryLight = Color(0xFF6D5676)
    ),
    EMERALD(
        id = "emerald",
        displayName = "Acoustic Sage",
        primaryDark = Color(0xFF83D9A6),
        secondaryDark = Color(0xFFB4CCB9),
        tertiaryDark = Color(0xFFA2CDDC),
        primaryLight = Color(0xFF136B42),
        secondaryLight = Color(0xFF4F6355),
        tertiaryLight = Color(0xFF3A6472)
    ),
    ROSE(
        id = "rose",
        displayName = "Velvet Rose",
        primaryDark = Color(0xFFFFB1C4),
        secondaryDark = Color(0xFFE3BDC5),
        tertiaryDark = Color(0xFFF0BC92),
        primaryLight = Color(0xFF98405C),
        secondaryLight = Color(0xFF74565D),
        tertiaryLight = Color(0xFF7C5635)
    ),
    OCHRE(
        id = "ochre",
        displayName = "Desert Brass",
        primaryDark = Color(0xFFF2C86B),
        secondaryDark = Color(0xFFD8C4A0),
        tertiaryDark = Color(0xFFA9D0A8),
        primaryLight = Color(0xFF7A5900),
        secondaryLight = Color(0xFF6C5D3F),
        tertiaryLight = Color(0xFF4B664A)
    ),
    SLATE(
        id = "slate",
        displayName = "Graphite",
        primaryDark = Color(0xFFC4C8DE),
        secondaryDark = Color(0xFFBDC2CE),
        tertiaryDark = Color(0xFFE2B8C9),
        primaryLight = Color(0xFF4B526E),
        secondaryLight = Color(0xFF5B5E68),
        tertiaryLight = Color(0xFF755261)
    );

    companion object {
        fun fromId(id: String): SeedPalette = entries.firstOrNull { it.id == id } ?: TERRACOTTA
    }
}

@Immutable
data class ThemeConfig(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val useDynamicColor: Boolean = false,
    val seedPalette: SeedPalette = SeedPalette.TERRACOTTA,
    val cornerScale: Float = 1.0f,
    val blurStrengthDp: Float = 18f,
    val animationSpeed: Float = 1.0f,
    val reduceMotion: Boolean = false,
    val hapticsEnabled: Boolean = true
)

@Immutable
data class SonoraVisualTokens(
    val spacing: SonoraSpacing = SonoraSpacing(),
    val motion: SonoraMotion = SonoraMotion(),
    val themeConfig: ThemeConfig = ThemeConfig(),
    val isDark: Boolean = true,
    val isAmoled: Boolean = false,
    val canBlur: Boolean = false
)
