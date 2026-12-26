package com.example.core.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/**
 * Single source of truth for Sonora's visual tokens:
 * spacing, shapes, motion, theme modes, palettes, layouts, seek styles, gestures & visualizers.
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
    AMOLED("amoled", "AMOLED"),
    SCHEDULED("scheduled", "Scheduled")
}

enum class ColorSource(val id: String, val label: String) {
    SYSTEM("system", "System"),
    ALBUM_ART("album_art", "Album Art"),
    PALETTE("palette", "Palette"),
    CUSTOM("custom", "Custom")
}

enum class NowPlayingLayout(val id: String, val label: String) {
    CLASSIC("classic", "Classic"),
    IMMERSIVE("immersive", "Immersive"),
    VINYL("vinyl", "Vinyl"),
    CASSETTE("cassette", "Cassette"),
    MINIMAL("minimal", "Minimal"),
    LYRICS_FIRST("lyrics_first", "Lyrics")
}

enum class SeekBarStyle(val id: String, val label: String) {
    WAVY("wavy", "Wavy"),
    WAVEFORM("waveform", "Waveform"),
    PILL("pill", "Thick Pill"),
    THIN("thin", "Thin Line")
}

enum class VisualizerMode(val id: String, val label: String) {
    OFF("off", "Off"),
    BARS("bars", "Spectrum"),
    WAVEFORM("waveform", "Waveform"),
    CIRCULAR("circular", "Circular"),
    PARTICLES("particles", "Particles"),
    LIQUID("liquid", "Liquid"),
    GLOW("glow", "Art Glow")
}

enum class GestureAction(val id: String, val label: String) {
    NONE("none", "None"),
    NEXT_PREV("next_prev", "Skip Track"),
    SEEK_10("seek_10", "Seek ±10s"),
    COLLAPSE("collapse", "Collapse"),
    OPEN_QUEUE("open_queue", "Open Queue"),
    OPEN_LYRICS("open_lyrics", "Open Lyrics"),
    FAVORITE("favorite", "Favorite"),
    QUICK_INFO("quick_info", "Track Info")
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
    val useDynamicColor: Boolean = true,
    val colorSource: ColorSource = ColorSource.SYSTEM,
    val seedPalette: SeedPalette = SeedPalette.TERRACOTTA,
    val customSeedArgb: Long = 0xFFFF9B66,
    val cornerScale: Float = 1.0f,
    val densityScale: Float = 1.0f,
    val blurStrengthDp: Float = 18f,
    val blurTintAlpha: Float = 0.72f,
    val blurSaturation: Float = 1.0f,
    val blurGrain: Float = 0.08f,
    val animationSpeed: Float = 1.0f,
    val reduceMotion: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val nowPlayingLayout: NowPlayingLayout = NowPlayingLayout.CLASSIC,
    val seekBarStyle: SeekBarStyle = SeekBarStyle.WAVY,
    val visualizerMode: VisualizerMode = VisualizerMode.BARS,
    val visualizerSensitivity: Float = 1.0f,
    val hiddenNpElements: Set<String> = emptySet(),
    val gestureSwipeArt: GestureAction = GestureAction.NEXT_PREV,
    val gestureSwipeDown: GestureAction = GestureAction.COLLAPSE,
    val gestureSwipeUp: GestureAction = GestureAction.OPEN_QUEUE,
    val gestureDoubleTapSides: GestureAction = GestureAction.SEEK_10,
    val gestureLongPressArt: GestureAction = GestureAction.QUICK_INFO
) {
    fun toJson(): String = JSONObject().apply {
        put("themeMode", themeMode.id)
        put("useDynamicColor", useDynamicColor)
        put("colorSource", colorSource.id)
        put("seedPalette", seedPalette.id)
        put("customSeedArgb", customSeedArgb)
        put("cornerScale", cornerScale.toDouble())
        put("densityScale", densityScale.toDouble())
        put("blurStrengthDp", blurStrengthDp.toDouble())
        put("blurTintAlpha", blurTintAlpha.toDouble())
        put("blurSaturation", blurSaturation.toDouble())
        put("blurGrain", blurGrain.toDouble())
        put("animationSpeed", animationSpeed.toDouble())
        put("reduceMotion", reduceMotion)
        put("hapticsEnabled", hapticsEnabled)
        put("nowPlayingLayout", nowPlayingLayout.id)
        put("seekBarStyle", seekBarStyle.id)
        put("visualizerMode", visualizerMode.id)
        put("visualizerSensitivity", visualizerSensitivity.toDouble())
        put("hiddenNpElements", hiddenNpElements.joinToString(","))
        put("gestureSwipeArt", gestureSwipeArt.id)
        put("gestureSwipeDown", gestureSwipeDown.id)
        put("gestureSwipeUp", gestureSwipeUp.id)
        put("gestureDoubleTapSides", gestureDoubleTapSides.id)
        put("gestureLongPressArt", gestureLongPressArt.id)
    }.toString(2)

    companion object {
        fun fromJson(raw: String): ThemeConfig? = runCatching {
            val o = JSONObject(raw)
            ThemeConfig(
                themeMode = ThemeMode.entries.firstOrNull { it.id == o.optString("themeMode") } ?: ThemeMode.DARK,
                useDynamicColor = o.optBoolean("useDynamicColor", true),
                colorSource = ColorSource.entries.firstOrNull { it.id == o.optString("colorSource") } ?: ColorSource.SYSTEM,
                seedPalette = SeedPalette.fromId(o.optString("seedPalette")),
                customSeedArgb = o.optLong("customSeedArgb", 0xFFFF9B66),
                cornerScale = o.optDouble("cornerScale", 1.0).toFloat().coerceIn(0.4f, 1.5f),
                densityScale = o.optDouble("densityScale", 1.0).toFloat().coerceIn(0.85f, 1.2f),
                blurStrengthDp = o.optDouble("blurStrengthDp", 18.0).toFloat().coerceIn(0f, 32f),
                blurTintAlpha = o.optDouble("blurTintAlpha", 0.72).toFloat().coerceIn(0.3f, 0.95f),
                blurSaturation = o.optDouble("blurSaturation", 1.0).toFloat().coerceIn(0f, 1.5f),
                blurGrain = o.optDouble("blurGrain", 0.08).toFloat().coerceIn(0f, 0.3f),
                animationSpeed = o.optDouble("animationSpeed", 1.0).toFloat().coerceIn(0f, 1.5f),
                reduceMotion = o.optBoolean("reduceMotion", false),
                hapticsEnabled = o.optBoolean("hapticsEnabled", true),
                nowPlayingLayout = NowPlayingLayout.entries.firstOrNull { it.id == o.optString("nowPlayingLayout") } ?: NowPlayingLayout.CLASSIC,
                seekBarStyle = SeekBarStyle.entries.firstOrNull { it.id == o.optString("seekBarStyle") } ?: SeekBarStyle.WAVY,
                visualizerMode = VisualizerMode.entries.firstOrNull { it.id == o.optString("visualizerMode") } ?: VisualizerMode.BARS,
                visualizerSensitivity = o.optDouble("visualizerSensitivity", 1.0).toFloat().coerceIn(0.4f, 2.0f),
                hiddenNpElements = o.optString("hiddenNpElements", "").split(",").filter { it.isNotBlank() }.toSet(),
                gestureSwipeArt = GestureAction.entries.firstOrNull { it.id == o.optString("gestureSwipeArt") } ?: GestureAction.NEXT_PREV,
                gestureSwipeDown = GestureAction.entries.firstOrNull { it.id == o.optString("gestureSwipeDown") } ?: GestureAction.COLLAPSE,
                gestureSwipeUp = GestureAction.entries.firstOrNull { it.id == o.optString("gestureSwipeUp") } ?: GestureAction.OPEN_QUEUE,
                gestureDoubleTapSides = GestureAction.entries.firstOrNull { it.id == o.optString("gestureDoubleTapSides") } ?: GestureAction.SEEK_10,
                gestureLongPressArt = GestureAction.entries.firstOrNull { it.id == o.optString("gestureLongPressArt") } ?: GestureAction.QUICK_INFO
            )
        }.getOrNull()
    }
}

@Immutable
data class SonoraVisualTokens(
    val spacing: SonoraSpacing = SonoraSpacing(),
    val motion: SonoraMotion = SonoraMotion(),
    val themeConfig: ThemeConfig = ThemeConfig(),
    val isDark: Boolean = true,
    val isAmoled: Boolean = false,
    val canBlur: Boolean = false
)
