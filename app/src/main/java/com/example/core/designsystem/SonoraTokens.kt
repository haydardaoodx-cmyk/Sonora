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
    ROUNDED_BOLD("rounded_bold", "Nunito Rounded (Default)", "Nunito ExtraBold", "Quicksand"),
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
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ROUNDED_BOLD
    }
}

enum class ShapeChoice(val id: String, val label: String) {
    CIRCLE("circle", "Circle"),
    RECTANGLE("rectangle", "Rectangle"),
    ROUNDED_SQUARE("rounded_square", "Rounded square"),
    SQUIRCLE("squircle", "Squircle"),
    PILL("pill", "Pill"),
    TRIANGLE("triangle", "Triangle"),
    DIAMOND("diamond", "Diamond"),
    PENTAGON("pentagon", "Pentagon"),
    HEXAGON("hexagon", "Hexagon"),
    OCTAGON("octagon", "Octagon"),
    STAR("star", "Star"),
    BURST("burst", "Burst"),
    HEART("heart", "Heart"),
    ARCH("arch", "Arch"),
    SEMICIRCLE("semicircle", "Semicircle"),
    DROP("drop", "Drop"),
    LEAF("leaf", "Leaf"),
    TICKET("ticket", "Ticket"),
    SLANTED_SQUARE("slanted_square", "Slanted square"),
    COOKIE("cookie", "Cookie"),
    CLOVER("clover", "Clover"),
    FLOWER("flower", "Flower"),
    GEM("gem", "Gem"),
    SHIELD("shield", "Shield");

    companion object {
        fun fromId(id: String?): ShapeChoice = when (id?.lowercase()) {
            "square", "soft_square" -> ROUNDED_SQUARE
            "slanted" -> SLANTED_SQUARE
            "semi_circle" -> SEMICIRCLE
            "cookie_4", "cookie_6", "cookie_7", "cookie_9", "cookie_12" -> COOKIE
            "clover_4", "clover_8" -> CLOVER
            "soft_burst", "sunny", "very_sunny" -> BURST
            "puffy", "bun", "fan", "oval", "arrow", "clam_shell", "ghostish", "puffy_diamond" -> FLOWER
            else -> entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SQUIRCLE
        }
    }
}

enum class ShapePresetId(val id: String, val label: String, val subtitle: String) {
    PLAYFUL_MIX("playful_mix", "Playful mix", "Circle art · Pill play · Star skip"),
    EDITORIAL_SHARP("editorial_sharp", "Editorial", "Ticket art · Rect play · Diamond skip"),
    BOTANICAL("botanical", "Botanical", "Leaf art · Drop play · Clover skip"),
    RETRO_POP("retro_pop", "Retro pop", "Cookie art · Arch play · Burst skip"),
    COSMIC("cosmic", "Cosmic", "Octagon art · Gem play · Star skip"),
    BOLD_GEO("bold_geo", "Bold geo", "Hexagon art · Slanted play · Triangle skip"),
    SOFT_ARC("soft_arc", "Soft arc", "Semicircle art · Pill play · Heart skip"),
    ROYAL("royal", "Royal", "Shield art · Flower play · Pentagon skip"),
    CLEAN_MODERN("clean_modern", "Clean modern", "Squircle art · Rounded play · Circle skip"),
    CRYSTAL("crystal", "Crystal", "Diamond art · Ticket play · Gem skip"),
    CUSTOM("custom", "Custom", "Pick a shape for every element");

    companion object {
        fun fromId(id: String?): ShapePresetId = when (id?.lowercase()) {
            "cookie" -> RETRO_POP
            "clover" -> BOTANICAL
            "sunny" -> PLAYFUL_MIX
            "pill" -> SOFT_ARC
            "squircle", "soft_square", "circle" -> CLEAN_MODERN
            "arch" -> SOFT_ARC
            "gem" -> CRYSTAL
            "flower" -> ROYAL
            else -> entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PLAYFUL_MIX
        }
    }
}

@Immutable
data class ElementShapeConfig(
    val preset: ShapePresetId = ShapePresetId.RETRO_POP,
    val listArt: ShapeChoice = ShapeChoice.SQUIRCLE,
    val gridArt: ShapeChoice = ShapeChoice.ROUNDED_SQUARE,
    val nowPlayingArt: ShapeChoice = ShapeChoice.COOKIE,
    val playButton: ShapeChoice = ShapeChoice.PILL,
    val skipButtons: ShapeChoice = ShapeChoice.COOKIE,
    val miniPlayerArt: ShapeChoice = ShapeChoice.ROUNDED_SQUARE,
    val searchButton: ShapeChoice = ShapeChoice.CLOVER
) {
    fun resolved(): ElementShapeConfig = when (preset) {
        ShapePresetId.CUSTOM -> this
        ShapePresetId.PLAYFUL_MIX -> copy(
            listArt = ShapeChoice.CIRCLE,
            gridArt = ShapeChoice.ROUNDED_SQUARE,
            nowPlayingArt = ShapeChoice.CIRCLE,
            playButton = ShapeChoice.ROUNDED_SQUARE,
            skipButtons = ShapeChoice.STAR,
            miniPlayerArt = ShapeChoice.DROP,
            searchButton = ShapeChoice.FLOWER
        )
        ShapePresetId.EDITORIAL_SHARP -> copy(
            listArt = ShapeChoice.RECTANGLE,
            gridArt = ShapeChoice.TICKET,
            nowPlayingArt = ShapeChoice.TICKET,
            playButton = ShapeChoice.RECTANGLE,
            skipButtons = ShapeChoice.DIAMOND,
            miniPlayerArt = ShapeChoice.SLANTED_SQUARE,
            searchButton = ShapeChoice.HEXAGON
        )
        ShapePresetId.BOTANICAL -> copy(
            listArt = ShapeChoice.LEAF,
            gridArt = ShapeChoice.DROP,
            nowPlayingArt = ShapeChoice.LEAF,
            playButton = ShapeChoice.PILL,
            skipButtons = ShapeChoice.CLOVER,
            miniPlayerArt = ShapeChoice.ARCH,
            searchButton = ShapeChoice.DROP
        )
        ShapePresetId.RETRO_POP -> copy(
            listArt = ShapeChoice.SQUIRCLE,
            gridArt = ShapeChoice.COOKIE,
            nowPlayingArt = ShapeChoice.COOKIE,
            playButton = ShapeChoice.PILL,
            skipButtons = ShapeChoice.BURST,
            miniPlayerArt = ShapeChoice.COOKIE,
            searchButton = ShapeChoice.SLANTED_SQUARE
        )
        ShapePresetId.COSMIC -> copy(
            listArt = ShapeChoice.OCTAGON,
            gridArt = ShapeChoice.STAR,
            nowPlayingArt = ShapeChoice.OCTAGON,
            playButton = ShapeChoice.GEM,
            skipButtons = ShapeChoice.STAR,
            miniPlayerArt = ShapeChoice.HEXAGON,
            searchButton = ShapeChoice.BURST
        )
        ShapePresetId.BOLD_GEO -> copy(
            listArt = ShapeChoice.HEXAGON,
            gridArt = ShapeChoice.SLANTED_SQUARE,
            nowPlayingArt = ShapeChoice.HEXAGON,
            playButton = ShapeChoice.SLANTED_SQUARE,
            skipButtons = ShapeChoice.TRIANGLE,
            miniPlayerArt = ShapeChoice.PENTAGON,
            searchButton = ShapeChoice.OCTAGON
        )
        ShapePresetId.SOFT_ARC -> copy(
            listArt = ShapeChoice.ARCH,
            gridArt = ShapeChoice.SEMICIRCLE,
            nowPlayingArt = ShapeChoice.ARCH,
            playButton = ShapeChoice.PILL,
            skipButtons = ShapeChoice.HEART,
            miniPlayerArt = ShapeChoice.SEMICIRCLE,
            searchButton = ShapeChoice.CIRCLE
        )
        ShapePresetId.ROYAL -> copy(
            listArt = ShapeChoice.SHIELD,
            gridArt = ShapeChoice.FLOWER,
            nowPlayingArt = ShapeChoice.SHIELD,
            playButton = ShapeChoice.FLOWER,
            skipButtons = ShapeChoice.PENTAGON,
            miniPlayerArt = ShapeChoice.GEM,
            searchButton = ShapeChoice.SHIELD
        )
        ShapePresetId.CLEAN_MODERN -> copy(
            listArt = ShapeChoice.SQUIRCLE,
            gridArt = ShapeChoice.ROUNDED_SQUARE,
            nowPlayingArt = ShapeChoice.SQUIRCLE,
            playButton = ShapeChoice.PILL,
            skipButtons = ShapeChoice.CIRCLE,
            miniPlayerArt = ShapeChoice.ROUNDED_SQUARE,
            searchButton = ShapeChoice.SQUIRCLE
        )
        ShapePresetId.CRYSTAL -> copy(
            listArt = ShapeChoice.DIAMOND,
            gridArt = ShapeChoice.GEM,
            nowPlayingArt = ShapeChoice.DIAMOND,
            playButton = ShapeChoice.TICKET,
            skipButtons = ShapeChoice.GEM,
            miniPlayerArt = ShapeChoice.OCTAGON,
            searchButton = ShapeChoice.TRIANGLE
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
                preset = ShapePresetId.fromId(obj.optString("preset", ShapePresetId.RETRO_POP.id)),
                listArt = ShapeChoice.fromId(obj.optString("listArt", ShapeChoice.SQUIRCLE.id)),
                gridArt = ShapeChoice.fromId(obj.optString("gridArt", ShapeChoice.ROUNDED_SQUARE.id)),
                nowPlayingArt = ShapeChoice.fromId(obj.optString("nowPlayingArt", ShapeChoice.COOKIE.id)),
                playButton = ShapeChoice.fromId(obj.optString("playButton", ShapeChoice.PILL.id)),
                skipButtons = ShapeChoice.fromId(obj.optString("skipButtons", ShapeChoice.COOKIE.id)),
                miniPlayerArt = ShapeChoice.fromId(obj.optString("miniPlayerArt", ShapeChoice.ROUNDED_SQUARE.id)),
                searchButton = ShapeChoice.fromId(obj.optString("searchButton", ShapeChoice.CLOVER.id))
            )
        }
    }
}

enum class AmbientEffectId(val id: String, val label: String, val subtitle: String) {
    PARTICLES("particles", "Particles", "Soft floating dots"),
    FIREWORKS("fireworks", "Fireworks", "Gentle colorful bursts"),
    TWINKLING_STARS("twinkling_stars", "Twinkling stars", "Warm pulsing night sky"),
    FLYING_BIRDS("flying_birds", "Flying birds", "Single-color flapping silhouettes"),
    WALKING_CHARACTERS("walking_characters", "Walking sprites", "Tiny walkers along card & bar edges"),
    SNOW("snow", "Snow", "Soft drifting snow dots"),
    SNOWFLAKES("snowflakes", "Snowflakes", "Rotating crystalline flakes"),
    RAIN("rain", "Rain", "Diagonal falling streaks"),
    BUBBLES("bubbles", "Bubbles", "Rising translucent rings"),
    FIREFLIES("fireflies", "Fireflies", "Glowing wandering orbs"),
    FALLING_PETALS("falling_petals", "Falling petals", "Fluttering blossom petals"),
    AUTUMN_LEAVES("autumn_leaves", "Autumn leaves", "Tumbling warm leaves"),
    MUSIC_NOTES("music_notes", "Music notes", "Floating eighth notes"),
    SHOOTING_STARS("shooting_stars", "Shooting stars", "Occasional bright streaks");

    companion object {
        fun fromId(id: String?): AmbientEffectId =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: PARTICLES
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

enum class ProgressBarStyleId(
    val id: String,
    val label: String,
    val subtitle: String
) {
    WAVY_PILL("wavy_pill", "Expressive wave", "Animated undulating wave track"),
    THICK_CAPSULE("thick_capsule", "Thick capsule", "Chunky rounded bar with crisp handle"),
    MINIMAL_LINE("minimal_line", "Minimal line", "Clean hairline track with glowing dot"),
    DASHED_BEATS("dashed_beats", "Dashed beats", "Evenly spaced rhythmic segments"),
    SQUIGGLE_GLOW("squiggle_glow", "Glowing ribbon", "Soft glowing waveform ribbon"),
    EQUALIZER_BARS("equalizer_bars", "Equalizer bars", "Rising rhythm bars across track"),
    STEPPED_BLOCKS("stepped_blocks", "Stepped blocks", "Bold geometric brick blocks"),
    DIAMOND_SCATTER("diamond_scatter", "Diamond track", "Faceted diamond thumb & guide"),
    GRADIENT_RIBBON("gradient_ribbon", "Oklab ribbon", "Smooth tonal gradient capsule"),
    DUAL_MIRROR("dual_mirror", "Mirror pulse", "Symmetric dual-sided sound bars"),
    TAPE_REEL("tape_reel", "Cassette tape", "Sprocket line with tape-head needle"),
    TICK_RULER("tick_ruler", "Studio ruler", "Precision tick marks & needle");

    companion object {
        fun fromId(id: String?): ProgressBarStyleId =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: THICK_CAPSULE
    }
}

enum class AlbumArtGestureAction(
    val id: String,
    val label: String,
    val subtitle: String
) {
    OPTIONS_MENU("options_menu", "Options menu", "Playlists, queue, tags, share, ringtone"),
    SONG_STATS("song_stats", "Song stats", "Plays, skips, listening time, dates"),
    ADD_TO_PLAYLIST("add_to_playlist", "Add to playlist", "Pick a playlist or create new"),
    FAVORITE("favorite", "Favorite", "Toggle favorite with heart burst"),
    PLAY_PAUSE("play_pause", "Play / Pause", "Toggle playback with ripple"),
    LYRICS("lyrics", "Lyrics", "Flip cover 3D to synced lyrics"),
    NOTES_AND_MOOD("notes_and_mood", "Song notes & mood", "Edit moods, tags & note"),
    FLIP_INFO_CARD("flip_info_card", "Flip card", "Format, bitrate, sample rate, year, genre"),
    BOOKMARK_MOMENT("bookmark_moment", "Bookmark moment", "Drop a seek-bar bookmark dot"),
    AB_REPEAT("ab_repeat", "A-B repeat", "Set A, set B, or clear loop"),
    SLEEP_AFTER_SONG("sleep_after_song", "Sleep after this song", "Pause when this track ends"),
    FULLSCREEN_ARTWORK("fullscreen_artwork", "Full-screen artwork", "Open cover with pinch to zoom"),
    DO_NOTHING("do_nothing", "Do nothing", "Disable this gesture");

    companion object {
        fun fromId(id: String?): AlbumArtGestureAction =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DO_NOTHING
    }
}

@Immutable
data class GestureConfig(
    val singleTap: AlbumArtGestureAction = AlbumArtGestureAction.PLAY_PAUSE,
    val doubleTap: AlbumArtGestureAction = AlbumArtGestureAction.FAVORITE,
    val longPress: AlbumArtGestureAction = AlbumArtGestureAction.OPTIONS_MENU
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("singleTap", singleTap.id)
        put("doubleTap", doubleTap.id)
        put("longPress", longPress.id)
    }

    companion object {
        fun fromJson(obj: JSONObject?): GestureConfig {
            if (obj == null) return GestureConfig()
            return GestureConfig(
                singleTap = AlbumArtGestureAction.fromId(obj.optString("singleTap", AlbumArtGestureAction.PLAY_PAUSE.id)),
                doubleTap = AlbumArtGestureAction.fromId(obj.optString("doubleTap", AlbumArtGestureAction.FAVORITE.id)),
                longPress = AlbumArtGestureAction.fromId(obj.optString("longPress", AlbumArtGestureAction.OPTIONS_MENU.id))
            )
        }
    }
}

enum class BackgroundStyleId(
    val id: String,
    val label: String,
    val subtitle: String = ""
) {
    ARTWORK_GLOW("artwork_glow", "Artwork glow", "Soft drifting palette blobs over deep base"),
    BLURRED_ARTWORK("blurred_artwork", "Blurred artwork", "Heavily blurred cover with slow zoom"),
    SOLID_TONAL("solid_tonal", "Solid tonal", "Clean flat color derived from artwork"),
    FLUID_MESH("fluid_mesh", "Fluid mesh", "Flowing 3×3 multi-color mesh gradient"),
    AURORA("aurora", "Aurora", "Wavy light ribbons over near-black sky"),
    LIQUID_ARTWORK("liquid_artwork", "Liquid artwork", "Swirled warped artwork shader"),
    FROSTED_GLASS("frosted_glass", "Frosted glass", "Floating shapes behind frosted glass pane"),
    BOKEH_LIGHTS("bokeh_lights", "Bokeh lights", "Three depth layers of soft light orbs"),
    PARTICLE_DUST("particle_dust", "Particle dust", "Glowing specks reacting to loud parts"),
    AUDIO_WAVES("audio_waves", "Audio waves", "Layered waves swelling with bass"),
    SPOTLIGHT("spotlight", "Spotlight", "Warm overhead cone with soft reflection"),
    TILT_PARALLAX("tilt_parallax", "Tilt parallax", "Multi-layer cover depth via tilt sensor"),
    GRAIN_GRADIENT("grain_gradient", "Grain gradient", "Matte color fields with fine film grain");

    companion object {
        fun fromId(id: String?): BackgroundStyleId = when (id?.lowercase()) {
            "default" -> ARTWORK_GLOW
            "mesh_gradient" -> FLUID_MESH
            "blurred_art" -> BLURRED_ARTWORK
            "liquid_waves", "ink_swirl" -> LIQUID_ARTWORK
            "bokeh" -> BOKEH_LIGHTS
            "fireworks", "constellation" -> PARTICLE_DUST
            "spectrum_rings" -> AUDIO_WAVES
            "synthwave_horizon" -> GRAIN_GRADIENT
            else -> entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ARTWORK_GLOW
        }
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
    val fontPreset: FontPresetId = FontPresetId.ROUNDED_BOLD,
    val shapes: ElementShapeConfig = ElementShapeConfig(),
    val nowPlayingDesign: NowPlayingDesignId = NowPlayingDesignId.EXPRESSIVE,
    val backgroundStyle: BackgroundStyleId = BackgroundStyleId.ARTWORK_GLOW,
    val backgroundIntensity: Float = 0.72f,
    val backgroundSpeed: Float = 0.55f,
    val progressBarStyle: ProgressBarStyleId = ProgressBarStyleId.THICK_CAPSULE,
    val gestures: GestureConfig = GestureConfig(),
    val trackTransition: TrackTransitionId = TrackTransitionId.SLIDE,
    val ambientEffect: AmbientEffectId = AmbientEffectId.PARTICLES,
    val activeAmbientEffects: List<AmbientEffectId> = listOf(AmbientEffectId.PARTICLES),
    val ambientDensity: Float = 1.0f,
    val ambientSpeed: Float = 1.0f,
    val expressiveBgSaturation: Float = 0.92f,
    val expressiveBgBrightness: Float = 0.62f,
    val expressiveBgStrength: Float = 0.88f
) {
    val effectiveAmbientEffects: List<AmbientEffectId>
        get() = activeAmbientEffects.distinct().take(3).ifEmpty { listOf(ambientEffect) }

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
        put("progressBarStyle", progressBarStyle.id)
        put("gestures", gestures.toJson())
        put("trackTransition", trackTransition.id)
        put("ambientEffect", effectiveAmbientEffects.first().id)
        put("activeAmbientEffects", org.json.JSONArray(effectiveAmbientEffects.map { it.id }))
        put("ambientDensity", ambientDensity.toDouble())
        put("ambientSpeed", ambientSpeed.toDouble())
        put("expressiveBgSaturation", expressiveBgSaturation.toDouble())
        put("expressiveBgBrightness", expressiveBgBrightness.toDouble())
        put("expressiveBgStrength", expressiveBgStrength.toDouble())
    }.toString()

    companion object {
        fun fromJson(json: String): ThemeConfig {
            val obj = runCatching { JSONObject(json) }.getOrNull() ?: return ThemeConfig()
            val single = AmbientEffectId.fromId(obj.optString("ambientEffect", AmbientEffectId.PARTICLES.id))
            val multiArr = obj.optJSONArray("activeAmbientEffects")
            val multi = if (multiArr != null && multiArr.length() > 0) {
                (0 until multiArr.length())
                    .map { AmbientEffectId.fromId(multiArr.optString(it)) }
                    .distinct()
                    .take(3)
            } else {
                listOf(single)
            }
            return ThemeConfig(
                themeMode = ThemeMode.fromId(obj.optString("themeMode", ThemeMode.SYSTEM.id)),
                paletteChoice = VibrantPaletteChoice.fromId(obj.optString("paletteChoice", VibrantPaletteChoice.VIBRANT.id)),
                particlesEnabled = obj.optBoolean("particlesEnabled", true),
                glass = GlassConfig.fromJson(obj.optJSONObject("glass")),
                fontPreset = FontPresetId.fromId(obj.optString("fontPreset", FontPresetId.ROUNDED_BOLD.id)),
                shapes = ElementShapeConfig.fromJson(obj.optJSONObject("shapes")),
                nowPlayingDesign = NowPlayingDesignId.fromId(obj.optString("nowPlayingDesign", NowPlayingDesignId.EXPRESSIVE.id)),
                backgroundStyle = BackgroundStyleId.fromId(obj.optString("backgroundStyle", BackgroundStyleId.ARTWORK_GLOW.id)),
                backgroundIntensity = obj.optDouble("backgroundIntensity", 0.72).toFloat().coerceIn(0f, 1f),
                backgroundSpeed = obj.optDouble("backgroundSpeed", 0.55).toFloat().coerceIn(0.1f, 2f),
                progressBarStyle = ProgressBarStyleId.fromId(obj.optString("progressBarStyle", ProgressBarStyleId.THICK_CAPSULE.id)),
                gestures = GestureConfig.fromJson(obj.optJSONObject("gestures")),
                trackTransition = TrackTransitionId.fromId(obj.optString("trackTransition", TrackTransitionId.SLIDE.id)),
                ambientEffect = multi.firstOrNull() ?: single,
                activeAmbientEffects = multi,
                ambientDensity = obj.optDouble("ambientDensity", 1.0).toFloat().coerceIn(0.2f, 2f),
                ambientSpeed = obj.optDouble("ambientSpeed", 1.0).toFloat().coerceIn(0.2f, 2f),
                expressiveBgSaturation = obj.optDouble("expressiveBgSaturation", 0.92).toFloat().coerceIn(0.1f, 1.5f),
                expressiveBgBrightness = obj.optDouble("expressiveBgBrightness", 0.62).toFloat().coerceIn(0.25f, 0.95f),
                expressiveBgStrength = obj.optDouble("expressiveBgStrength", 0.88).toFloat().coerceIn(0.1f, 1.0f)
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
    val apiLevel: Int = 24,
    val accentSeedColor: Color = SonoraCalmBlueSeed,
    val flatBackgroundColor: Color = Color(0xFFF3F4F8),
    val headerGlowColor: Color = Color(0xFFDDE3FF),
    val headerTitleColor: Color = Color(0xFF1B2447)
)
