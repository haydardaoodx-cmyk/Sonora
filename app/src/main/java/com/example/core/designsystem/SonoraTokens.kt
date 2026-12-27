package com.example.core.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/**
 * Fallback seed used when no album art exists and dynamic color is unavailable.
 */
val SonoraCalmBlueSeed = Color(0xFF4F6DF5)

enum class ThemeMode(val id: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromId(id: String?): ThemeMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SYSTEM
    }
}

enum class VibrantPaletteChoice(val id: String, val label: String) {
    VIBRANT("vibrant", "Vibrant"),
    EXPRESSIVE("expressive", "Expressive");

    companion object {
        fun fromId(id: String?): VibrantPaletteChoice =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: VIBRANT
    }
}

enum class GlassStyle(
    val id: String,
    val label: String,
    val subtitle: String,
    val requiresApi31: Boolean,
    val supportsNoise: Boolean
) {
    FROSTED("frosted", "Frosted (Haze)", "Crisp frosted backdrop blur", true, true),
    LIQUID_GLASS("liquid_glass", "Liquid glass", "Refractive lens glass (Backdrop)", true, false),
    SOFT_BLUR("soft_blur", "Soft blur (Cloudy)", "Smooth diffused Gaussian blur", false, false),
    PROGRESSIVE_FADE("progressive_fade", "Progressive fade", "Gradient-faded Haze blur", true, true),
    ACRYLIC_GRAIN("acrylic_grain", "Acrylic with grain", "Frosted acrylic + tactile noise", true, true),
    CLEAR_GLASS("clear_glass", "Clear glass", "Ultra-light transparent glass edge", false, false),
    SOLID_TONAL("solid_tonal", "Solid tonal", "Clean opaque Material tonal surface", false, false);

    companion object {
        fun fromId(id: String?): GlassStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: FROSTED
    }
}

@Immutable
data class GlassConfig(
    val style: GlassStyle = GlassStyle.FROSTED,
    val radiusDp: Float = 22f,
    val tintAlpha: Float = 0.62f,
    val noiseAmount: Float = 0.06f
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("style", style.id)
        put("radiusDp", radiusDp.toDouble())
        put("tintAlpha", tintAlpha.toDouble())
        put("noiseAmount", noiseAmount.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject?): GlassConfig {
            if (obj == null) return GlassConfig()
            return GlassConfig(
                style = GlassStyle.fromId(obj.optString("style", GlassStyle.FROSTED.id)),
                radiusDp = obj.optDouble("radiusDp", 22.0).toFloat().coerceIn(4f, 40f),
                tintAlpha = obj.optDouble("tintAlpha", 0.62).toFloat().coerceIn(0.10f, 0.96f),
                noiseAmount = obj.optDouble("noiseAmount", 0.06).toFloat().coerceIn(0f, 0.25f)
            )
        }
    }
}

enum class FontPresetId(
    val id: String,
    val label: String,
    val displayLabel: String,
    val bodyLabel: String
) {
    GOOGLE_SANS_FLEX("google_sans_flex", "Google Sans Flex", "Google Sans Flex", "Google Sans Flex"),
    UNBOUNDED_MANROPE("unbounded_manrope", "Unbounded + Manrope", "Unbounded", "Manrope"),
    SYNE_INTER("syne_inter", "Syne + Inter", "Syne", "Inter"),
    BRICOLAGE_DM_SANS("bricolage_dm_sans", "Bricolage + DM Sans", "Bricolage Grotesque", "DM Sans"),
    OUTFIT("outfit", "Outfit", "Outfit", "Outfit"),
    SORA_FIGTREE("sora_figtree", "Sora + Figtree", "Sora", "Figtree"),
    SPACE_GROTESK("space_grotesk", "Space Grotesk", "Space Grotesk", "Space Grotesk"),
    FRAUNCES_PLUS_JAKARTA("fraunces_plus_jakarta", "Fraunces + Jakarta", "Fraunces", "Plus Jakarta Sans"),
    URBANIST("urbanist", "Urbanist", "Urbanist", "Urbanist"),
    LEXEND_NUNITO("lexend_nunito", "Lexend + Nunito", "Lexend", "Nunito");

    companion object {
        fun fromId(id: String?): FontPresetId =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GOOGLE_SANS_FLEX
    }
}

enum class ShapeChoice(val id: String, val label: String) {
    CIRCLE("circle", "Circle"),
    SQUARE("square", "Square"),
    SLANTED("slanted", "Slanted"),
    ARCH("arch", "Arch"),
    FAN("fan", "Fan"),
    ARROW("arrow", "Arrow"),
    SEMI_CIRCLE("semi_circle", "Semi-circle"),
    OVAL("oval", "Oval"),
    PILL("pill", "Pill"),
    TRIANGLE("triangle", "Triangle"),
    DIAMOND("diamond", "Diamond"),
    CLAM_SHELL("clam_shell", "Clam shell"),
    PENTAGON("pentagon", "Pentagon"),
    GEM("gem", "Gem"),
    SUNNY("sunny", "Sunny"),
    VERY_SUNNY("very_sunny", "Very sunny"),
    COOKIE_4("cookie_4", "Cookie 4"),
    COOKIE_6("cookie_6", "Cookie 6"),
    COOKIE_7("cookie_7", "Cookie 7"),
    COOKIE_9("cookie_9", "Cookie 9"),
    COOKIE_12("cookie_12", "Cookie 12"),
    CLOVER_4("clover_4", "Clover 4"),
    CLOVER_8("clover_8", "Clover 8"),
    BURST("burst", "Burst"),
    SOFT_BURST("soft_burst", "Soft burst"),
    FLOWER("flower", "Flower"),
    PUFFY("puffy", "Puffy"),
    PUFFY_DIAMOND("puffy_diamond", "Puffy diamond"),
    GHOSTISH("ghostish", "Ghostish"),
    BUN("bun", "Bun"),
    HEART("heart", "Heart"),
    SOFT_SQUARE("soft_square", "Soft square"),
    SQUIRCLE("squircle", "Squircle");

    companion object {
        fun fromId(id: String?): ShapeChoice =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SQUIRCLE
    }
}

enum class ShapePresetId(val id: String, val label: String) {
    COOKIE("cookie", "Cookie"),
    CLOVER("clover", "Clover"),
    SUNNY("sunny", "Sunny"),
    PILL("pill", "Pill"),
    SQUIRCLE("squircle", "Squircle"),
    ARCH("arch", "Arch"),
    GEM("gem", "Gem"),
    FLOWER("flower", "Flower"),
    SOFT_SQUARE("soft_square", "Soft square"),
    CIRCLE("circle", "Circle"),
    CUSTOM("custom", "Custom");

    companion object {
        fun fromId(id: String?): ShapePresetId =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: COOKIE
    }
}

@Immutable
data class ElementShapeConfig(
    val preset: ShapePresetId = ShapePresetId.COOKIE,
    val listArt: ShapeChoice = ShapeChoice.SQUIRCLE,
    val gridArt: ShapeChoice = ShapeChoice.SOFT_SQUARE,
    val nowPlayingArt: ShapeChoice = ShapeChoice.COOKIE_9,
    val playButton: ShapeChoice = ShapeChoice.COOKIE_7,
    val skipButtons: ShapeChoice = ShapeChoice.PILL,
    val miniPlayerArt: ShapeChoice = ShapeChoice.COOKIE_6,
    val searchButton: ShapeChoice = ShapeChoice.CLOVER_4
) {
    fun resolved(): ElementShapeConfig = when (preset) {
        ShapePresetId.CUSTOM -> this
        ShapePresetId.COOKIE -> copy(
            listArt = ShapeChoice.COOKIE_6,
            gridArt = ShapeChoice.COOKIE_7,
            nowPlayingArt = ShapeChoice.COOKIE_9,
            playButton = ShapeChoice.COOKIE_7,
            skipButtons = ShapeChoice.PILL,
            miniPlayerArt = ShapeChoice.COOKIE_6,
            searchButton = ShapeChoice.COOKIE_12
        )
        ShapePresetId.CLOVER -> copy(
            listArt = ShapeChoice.CLOVER_4,
            gridArt = ShapeChoice.CLOVER_4,
            nowPlayingArt = ShapeChoice.CLOVER_8,
            playButton = ShapeChoice.CLOVER_4,
            skipButtons = ShapeChoice.SOFT_SQUARE,
            miniPlayerArt = ShapeChoice.CLOVER_4,
            searchButton = ShapeChoice.CLOVER_8
        )
        ShapePresetId.SUNNY -> copy(
            listArt = ShapeChoice.SOFT_BURST,
            gridArt = ShapeChoice.SUNNY,
            nowPlayingArt = ShapeChoice.VERY_SUNNY,
            playButton = ShapeChoice.SUNNY,
            skipButtons = ShapeChoice.PILL,
            miniPlayerArt = ShapeChoice.SUNNY,
            searchButton = ShapeChoice.SOFT_BURST
        )
        ShapePresetId.PILL -> copy(
            listArt = ShapeChoice.SOFT_SQUARE,
            gridArt = ShapeChoice.SQUIRCLE,
            nowPlayingArt = ShapeChoice.PILL,
            playButton = ShapeChoice.PILL,
            skipButtons = ShapeChoice.CIRCLE,
            miniPlayerArt = ShapeChoice.PILL,
            searchButton = ShapeChoice.PILL
        )
        ShapePresetId.SQUIRCLE -> copy(
            listArt = ShapeChoice.SQUIRCLE,
            gridArt = ShapeChoice.SQUIRCLE,
            nowPlayingArt = ShapeChoice.SQUIRCLE,
            playButton = ShapeChoice.SQUIRCLE,
            skipButtons = ShapeChoice.SOFT_SQUARE,
            miniPlayerArt = ShapeChoice.SQUIRCLE,
            searchButton = ShapeChoice.SQUIRCLE
        )
        ShapePresetId.ARCH -> copy(
            listArt = ShapeChoice.ARCH,
            gridArt = ShapeChoice.ARCH,
            nowPlayingArt = ShapeChoice.ARCH,
            playButton = ShapeChoice.FAN,
            skipButtons = ShapeChoice.SEMI_CIRCLE,
            miniPlayerArt = ShapeChoice.ARCH,
            searchButton = ShapeChoice.ARCH
        )
        ShapePresetId.GEM -> copy(
            listArt = ShapeChoice.GEM,
            gridArt = ShapeChoice.DIAMOND,
            nowPlayingArt = ShapeChoice.GEM,
            playButton = ShapeChoice.PENTAGON,
            skipButtons = ShapeChoice.SLANTED,
            miniPlayerArt = ShapeChoice.GEM,
            searchButton = ShapeChoice.PUFFY_DIAMOND
        )
        ShapePresetId.FLOWER -> copy(
            listArt = ShapeChoice.FLOWER,
            gridArt = ShapeChoice.PUFFY,
            nowPlayingArt = ShapeChoice.FLOWER,
            playButton = ShapeChoice.FLOWER,
            skipButtons = ShapeChoice.BUN,
            miniPlayerArt = ShapeChoice.FLOWER,
            searchButton = ShapeChoice.PUFFY
        )
        ShapePresetId.SOFT_SQUARE -> copy(
            listArt = ShapeChoice.SOFT_SQUARE,
            gridArt = ShapeChoice.SOFT_SQUARE,
            nowPlayingArt = ShapeChoice.SOFT_SQUARE,
            playButton = ShapeChoice.SOFT_SQUARE,
            skipButtons = ShapeChoice.SOFT_SQUARE,
            miniPlayerArt = ShapeChoice.SOFT_SQUARE,
            searchButton = ShapeChoice.SOFT_SQUARE
        )
        ShapePresetId.CIRCLE -> copy(
            listArt = ShapeChoice.CIRCLE,
            gridArt = ShapeChoice.CIRCLE,
            nowPlayingArt = ShapeChoice.CIRCLE,
            playButton = ShapeChoice.CIRCLE,
            skipButtons = ShapeChoice.CIRCLE,
            miniPlayerArt = ShapeChoice.CIRCLE,
            searchButton = ShapeChoice.CIRCLE
        )
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("preset", preset.id)
        put("listArt", listArt.id)
        put("gridArt", gridArt.id)
        put("nowPlayingArt", nowPlayingArt.id)
        put("playButton", playButton.id)
        put("skipButtons", skipButtons.id)
        put("miniPlayerArt", miniPlayerArt.id)
        put("searchButton", searchButton.id)
    }

    companion object {
        fun fromJson(obj: JSONObject?): ElementShapeConfig {
            if (obj == null) return ElementShapeConfig()
            return ElementShapeConfig(
                preset = ShapePresetId.fromId(obj.optString("preset", ShapePresetId.COOKIE.id)),
                listArt = ShapeChoice.fromId(obj.optString("listArt", ShapeChoice.SQUIRCLE.id)),
                gridArt = ShapeChoice.fromId(obj.optString("gridArt", ShapeChoice.SOFT_SQUARE.id)),
                nowPlayingArt = ShapeChoice.fromId(obj.optString("nowPlayingArt", ShapeChoice.COOKIE_9.id)),
                playButton = ShapeChoice.fromId(obj.optString("playButton", ShapeChoice.COOKIE_7.id)),
                skipButtons = ShapeChoice.fromId(obj.optString("skipButtons", ShapeChoice.PILL.id)),
                miniPlayerArt = ShapeChoice.fromId(obj.optString("miniPlayerArt", ShapeChoice.COOKIE_6.id)),
                searchButton = ShapeChoice.fromId(obj.optString("searchButton", ShapeChoice.CLOVER_4.id))
            )
        }
    }
}

enum class NowPlayingDesignId(
    val id: String,
    val label: String,
    val subtitle: String
) {
    EXPRESSIVE("expressive", "Expressive", "Bold morphing art & expressive controls"),
    MINIMAL("minimal", "Minimal", "Airy, calm, essential controls"),
    FULL_COVER("full_cover", "Full cover", "Edge-to-edge art with floating glass deck"),
    VINYL_TURNTABLE("vinyl_turntable", "Vinyl turntable", "Spinning LP record & tonearm"),
    CASSETTE("cassette", "Cassette", "Dual-reel retro tape deck"),
    CARD_STACK("card_stack", "Card stack", "Layered peeking album cards"),
    BIG_TYPOGRAPHY("big_typography", "Big typography", "Poster-scale display title & controls"),
    LYRICS_FIRST("lyrics_first", "Lyrics first", "Synced lyrics stage with compact art"),
    GESTURE_ONLY("gesture_only", "Gesture only", "Clean canvas — tap, swipe & hold"),
    SPLIT_CONTROLS("split_controls", "Split controls", "One-handed bottom thumb layout");

    companion object {
        fun fromId(id: String?): NowPlayingDesignId =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: EXPRESSIVE
    }
}

enum class BackgroundStyleId(val id: String, val label: String) {
    DEFAULT("default", "Default"),
    MESH_GRADIENT("mesh_gradient", "Flowing mesh"),
    AURORA("aurora", "Aurora"),
    LIQUID_WAVES("liquid_waves", "Liquid waves"),
    SYNTHWAVE_HORIZON("synthwave_horizon", "Synthwave horizon"),
    FIREWORKS("fireworks", "Fireworks"),
    SPECTRUM_RINGS("spectrum_rings", "Spectrum rings"),
    CONSTELLATION("constellation", "Constellation"),
    BOKEH("bokeh", "Bokeh"),
    INK_SWIRL("ink_swirl", "Ink swirl"),
    BLURRED_ART("blurred_art", "Moving artwork");

    companion object {
        fun fromId(id: String?): BackgroundStyleId =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEFAULT
    }
}

enum class TrackTransitionId(val id: String, val label: String) {
    SLIDE("slide", "Slide"),
    CUBE("cube", "Cube"),
    FLIP("flip", "Flip"),
    SHAPE_MORPH("shape_morph", "Shape morph"),
    ZOOM_THROUGH("zoom_through", "Zoom through"),
    CARD_TOSS("card_toss", "Card toss"),
    VINYL_SWAP("vinyl_swap", "Vinyl swap"),
    DISSOLVE("dissolve", "Dissolve shader"),
    RANDOM("random", "Random");

    companion object {
        val concrete: List<TrackTransitionId>
            get() = entries.filter { it != RANDOM }

        fun fromId(id: String?): TrackTransitionId =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SLIDE
    }
}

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
 * Full appearance configuration persisted in DataStore and exposed through CompositionLocal.
 */
@Immutable
data class ThemeConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val paletteChoice: VibrantPaletteChoice = VibrantPaletteChoice.VIBRANT,
    val particlesEnabled: Boolean = true,
    val reduceMotion: Boolean = false,
    val glass: GlassConfig = GlassConfig(),
    val fontPreset: FontPresetId = FontPresetId.GOOGLE_SANS_FLEX,
    val shapes: ElementShapeConfig = ElementShapeConfig(),
    val nowPlayingDesign: NowPlayingDesignId = NowPlayingDesignId.EXPRESSIVE,
    val backgroundStyle: BackgroundStyleId = BackgroundStyleId.MESH_GRADIENT,
    val backgroundIntensity: Float = 0.72f,
    val backgroundSpeed: Float = 0.55f,
    val trackTransition: TrackTransitionId = TrackTransitionId.SLIDE
) {
    fun toJson(): String = JSONObject().apply {
        put("themeMode", themeMode.id)
        put("paletteChoice", paletteChoice.id)
        put("particlesEnabled", particlesEnabled)
        put("glass", glass.toJson())
        put("fontPreset", fontPreset.id)
        put("shapes", shapes.toJson())
        put("nowPlayingDesign", nowPlayingDesign.id)
        put("backgroundStyle", backgroundStyle.id)
        put("backgroundIntensity", backgroundIntensity.toDouble())
        put("backgroundSpeed", backgroundSpeed.toDouble())
        put("trackTransition", trackTransition.id)
    }.toString()

    companion object {
        fun fromJson(json: String): ThemeConfig {
            val obj = runCatching { JSONObject(json) }.getOrNull() ?: return ThemeConfig()
            return ThemeConfig(
                themeMode = ThemeMode.fromId(obj.optString("themeMode", ThemeMode.SYSTEM.id)),
                paletteChoice = VibrantPaletteChoice.fromId(obj.optString("paletteChoice", VibrantPaletteChoice.VIBRANT.id)),
                particlesEnabled = obj.optBoolean("particlesEnabled", true),
                glass = GlassConfig.fromJson(obj.optJSONObject("glass")),
                fontPreset = FontPresetId.fromId(obj.optString("fontPreset", FontPresetId.GOOGLE_SANS_FLEX.id)),
                shapes = ElementShapeConfig.fromJson(obj.optJSONObject("shapes")),
                nowPlayingDesign = NowPlayingDesignId.fromId(obj.optString("nowPlayingDesign", NowPlayingDesignId.EXPRESSIVE.id)),
                backgroundStyle = BackgroundStyleId.fromId(obj.optString("backgroundStyle", BackgroundStyleId.MESH_GRADIENT.id)),
                backgroundIntensity = obj.optDouble("backgroundIntensity", 0.72).toFloat().coerceIn(0f, 1f),
                backgroundSpeed = obj.optDouble("backgroundSpeed", 0.55).toFloat().coerceIn(0.1f, 2f),
                trackTransition = TrackTransitionId.fromId(obj.optString("trackTransition", TrackTransitionId.SLIDE.id))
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
    val canBlur: Boolean = false,
    val apiLevel: Int = 24
)
