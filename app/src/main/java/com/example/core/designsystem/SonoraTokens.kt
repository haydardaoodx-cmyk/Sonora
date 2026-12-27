package com.example.core.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Calm blue fallback seed used only when no album art exists and dynamic color is unavailable.
 */
val SonoraCalmBlueSeed = Color(0xFF3B6EA5)

/**
 * Theme appearance choices — intentionally limited to System, Light, and Dark.
 */
enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SYSTEM
    }
}

/**
 * Single source of truth for Sonora's 4dp spacing grid.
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
    val cardOuterCorner: Dp = 24.dp,
    val cardInnerCorner: Dp = 8.dp,
    val cardGap: Dp = 4.dp,
    val touchTarget: Dp = 48.dp
)

@Immutable
data class SonoraMotion(
    val reduceMotion: Boolean = false
) {
    fun <T> expressiveSpring(
        dampingRatio: Float = Spring.DampingRatioMediumBouncy,
        stiffness: Float = Spring.StiffnessMediumLow
    ) = if (reduceMotion) {
        spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    } else {
        spring<T>(dampingRatio = dampingRatio, stiffness = stiffness)
    }

    fun <T> snappySpring() = if (reduceMotion) {
        spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessHigh)
    } else {
        spring<T>(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
    }

    val effectivePressScale: Float
        get() = if (reduceMotion) 1f else 0.94f
}

/**
 * Focused appearance configuration exposed through CompositionLocal.
 */
@Immutable
data class ThemeConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val particlesEnabled: Boolean = true,
    val reduceMotion: Boolean = false
) {
    fun toJson(): String = org.json.JSONObject().apply {
        put("themeMode", themeMode.id)
        put("particlesEnabled", particlesEnabled)
    }.toString()

    companion object {
        fun fromJson(json: String): ThemeConfig {
            val obj = runCatching { org.json.JSONObject(json) }.getOrNull() ?: return ThemeConfig()
            return ThemeConfig(
                themeMode = ThemeMode.fromId(obj.optString("themeMode", ThemeMode.SYSTEM.id)),
                particlesEnabled = obj.optBoolean("particlesEnabled", true)
            )
        }
    }
}

@Immutable
data class SonoraVisualTokens(
    val spacing: SonoraSpacing = SonoraSpacing(),
    val motion: SonoraMotion = SonoraMotion(),
    val themeConfig: ThemeConfig = ThemeConfig(),
    val isDark: Boolean = false,
    val canBlur: Boolean = false
)
