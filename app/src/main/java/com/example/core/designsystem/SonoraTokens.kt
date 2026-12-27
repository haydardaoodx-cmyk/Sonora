package com.example.core.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.json.JSONObject

/**
 * Single source of truth for Sonora's Material 3 Expressive visual tokens:
 * spacing, motion intensity, 20 bold palettes, 6 palette styles, 10 font presets,
 * 36 expressive shapes across 9 separate targets, layouts, seek styles, gestures & visualizers.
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

enum class ExpressiveIntensity(
    val id: String,
    val label: String,
    val damping: Float,
    val stiffness: Float,
    val pressScale: Float,
    val staggerDelayMs: Int,
    val kickPx: Float
) {
    CALM("calm", "Calm", Spring.DampingRatioNoBouncy, Spring.StiffnessMedium, 0.96f, 20, 6f),
    EXPRESSIVE("expressive", "Expressive", Spring.DampingRatioMediumBouncy, Spring.StiffnessMediumLow, 0.92f, 38, 12f),
    WILD("wild", "Wild", Spring.DampingRatioLowBouncy, Spring.StiffnessLow, 0.87f, 52, 20f);

    companion object {
        fun fromId(id: String): ExpressiveIntensity =
            entries.firstOrNull { it.id == id } ?: EXPRESSIVE
    }
}

@Immutable
data class SonoraMotion(
    val speedMultiplier: Float = 1f,
    val reduceMotion: Boolean = false,
    val intensity: ExpressiveIntensity = ExpressiveIntensity.EXPRESSIVE
) {
    fun <T> expressiveSpring(
        dampingRatio: Float = intensity.damping,
        stiffness: Float = intensity.stiffness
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

    val effectivePressScale: Float
        get() = if (reduceMotion || speedMultiplier <= 0.05f) 1f else intensity.pressScale

    val effectiveKickPx: Float
        get() = if (reduceMotion || speedMultiplier <= 0.05f) 0f else intensity.kickPx

    val effectiveStaggerMs: Int
        get() = if (reduceMotion || speedMultiplier <= 0.05f) 0 else intensity.staggerDelayMs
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

enum class PaletteStyle(val id: String, val label: String) {
    TONAL("tonal", "Tonal"),
    VIBRANT("vibrant", "Vibrant"),
    EXPRESSIVE("expressive", "Expressive"),
    FIDELITY("fidelity", "Fidelity"),
    RAINBOW("rainbow", "Rainbow"),
    MONOCHROME("monochrome", "Monochrome");

    companion object {
        fun fromId(id: String): PaletteStyle =
            entries.firstOrNull { it.id == id } ?: EXPRESSIVE
    }
}

enum class FontPreset(
    val id: String,
    val label: String,
    val pairDescription: String,
    val supportsWidth: Boolean = false,
    val supportsRoundness: Boolean = false,
    val defaultDisplayWeight: Int = 700,
    val defaultDisplayWidth: Float = 100f
) {
    GOOGLE_SANS_FLEX(
        id = "google_sans_flex",
        label = "Google Sans Flex",
        pairDescription = "Google Sans Flex + Readex Pro",
        supportsWidth = true,
        supportsRoundness = true,
        defaultDisplayWeight = 700,
        defaultDisplayWidth = 100f
    ),
    ROBOTO_FLEX(
        id = "roboto_flex",
        label = "Roboto Flex Wide",
        pairDescription = "Roboto Flex + Alexandria",
        supportsWidth = true,
        supportsRoundness = false,
        defaultDisplayWeight = 800,
        defaultDisplayWidth = 118f
    ),
    UNBOUNDED(
        id = "unbounded",
        label = "Unbounded",
        pairDescription = "Unbounded + Figtree + Changa",
        defaultDisplayWeight = 700
    ),
    BRICOLAGE(
        id = "bricolage",
        label = "Bricolage Grotesque",
        pairDescription = "Bricolage + DM Sans + Cairo",
        supportsWidth = true,
        defaultDisplayWeight = 700
    ),
    FRAUNCES(
        id = "fraunces",
        label = "Fraunces Editorial",
        pairDescription = "Fraunces + Nunito + El Messiri",
        defaultDisplayWeight = 700
    ),
    SYNE(
        id = "syne",
        label = "Syne Kinetic",
        pairDescription = "Syne + Outfit + Tajawal",
        defaultDisplayWeight = 800
    ),
    SPACE_GROTESK(
        id = "space_grotesk",
        label = "Space Grotesk",
        pairDescription = "Space Grotesk + Jakarta + IBM Arabic",
        defaultDisplayWeight = 700
    ),
    BALOO(
        id = "baloo",
        label = "Baloo Bhaijaan 2",
        pairDescription = "Baloo + Nunito + Baloo Arabic",
        defaultDisplayWeight = 700
    ),
    RUBIK(
        id = "rubik",
        label = "Rubik Lexend",
        pairDescription = "Rubik + Lexend + Rubik Arabic",
        defaultDisplayWeight = 700
    ),
    LALEZAR(
        id = "lalezar",
        label = "Lalezar Poster",
        pairDescription = "Lalezar + Sora + Almarai",
        defaultDisplayWeight = 700
    );

    companion object {
        fun fromId(id: String): FontPreset =
            entries.firstOrNull { it.id == id } ?: GOOGLE_SANS_FLEX
    }
}

enum class SonoraShapeId(val id: String, val label: String) {
    CIRCLE("circle", "Circle"),
    SQUARE("square", "Square"),
    SLANTED("slanted", "Slanted"),
    ARCH("arch", "Arch"),
    FAN("fan", "Fan"),
    ARROW("arrow", "Arrow"),
    SEMI_CIRCLE("semi_circle", "Semi"),
    OVAL("oval", "Oval"),
    PILL("pill", "Pill"),
    TRIANGLE("triangle", "Triangle"),
    DIAMOND("diamond", "Diamond"),
    CLAM_SHELL("clam_shell", "Clamshell"),
    PENTAGON("pentagon", "Pentagon"),
    GEM("gem", "Gem"),
    SUNNY("sunny", "Sunny"),
    VERY_SUNNY("very_sunny", "Very Sunny"),
    COOKIE_4("cookie_4", "Cookie 4"),
    COOKIE_6("cookie_6", "Cookie 6"),
    COOKIE_7("cookie_7", "Cookie 7"),
    COOKIE_9("cookie_9", "Cookie 9"),
    COOKIE_12("cookie_12", "Cookie 12"),
    GHOSTISH("ghostish", "Ghost"),
    CLOVER_4("clover_4", "Clover 4"),
    CLOVER_8("clover_8", "Clover 8"),
    BURST("burst", "Burst"),
    SOFT_BURST("soft_burst", "Soft Burst"),
    BOOM("boom", "Boom"),
    SOFT_BOOM("soft_boom", "Soft Boom"),
    FLOWER("flower", "Flower"),
    PUFFY("puffy", "Puffy"),
    PUFFY_DIAMOND("puffy_diamond", "Puffy Gem"),
    PIXEL_CIRCLE("pixel_circle", "Pixel Circle"),
    PIXEL_TRIANGLE("pixel_triangle", "Pixel Tri"),
    BUN("bun", "Bun"),
    HEART("heart", "Heart"),
    STAR("star", "Star");

    companion object {
        fun fromId(id: String): SonoraShapeId =
            entries.firstOrNull { it.id == id } ?: COOKIE_9
    }
}

@Immutable
data class ShapeTargets(
    val globalPreset: SonoraShapeId = SonoraShapeId.COOKIE_9,
    val albumArt: SonoraShapeId = SonoraShapeId.COOKIE_9,
    val artistImage: SonoraShapeId = SonoraShapeId.FLOWER,
    val playButton: SonoraShapeId = SonoraShapeId.COOKIE_7,
    val playerButtons: SonoraShapeId = SonoraShapeId.PILL,
    val miniPlayerArt: SonoraShapeId = SonoraShapeId.COOKIE_6,
    val listRows: SonoraShapeId = SonoraShapeId.SQUARE,
    val tabs: SonoraShapeId = SonoraShapeId.PILL,
    val badges: SonoraShapeId = SonoraShapeId.PILL,
    val cards: SonoraShapeId = SonoraShapeId.SQUARE,
    val randomPerSong: Boolean = false,
    val rotateWhilePlaying: Boolean = true
) {
    fun applyGlobal(preset: SonoraShapeId): ShapeTargets = copy(
        globalPreset = preset,
        albumArt = preset,
        artistImage = preset,
        playButton = preset,
        playerButtons = preset,
        miniPlayerArt = preset,
        tabs = preset,
        badges = preset
    )

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("globalPreset", globalPreset.id)
        put("albumArt", albumArt.id)
        put("artistImage", artistImage.id)
        put("playButton", playButton.id)
        put("playerButtons", playerButtons.id)
        put("miniPlayerArt", miniPlayerArt.id)
        put("listRows", listRows.id)
        put("tabs", tabs.id)
        put("badges", badges.id)
        put("cards", cards.id)
        put("randomPerSong", randomPerSong)
        put("rotateWhilePlaying", rotateWhilePlaying)
    }

    companion object {
        fun fromJsonObject(o: JSONObject?): ShapeTargets {
            if (o == null) return ShapeTargets()
            return ShapeTargets(
                globalPreset = SonoraShapeId.fromId(o.optString("globalPreset", SonoraShapeId.COOKIE_9.id)),
                albumArt = SonoraShapeId.fromId(o.optString("albumArt", SonoraShapeId.COOKIE_9.id)),
                artistImage = SonoraShapeId.fromId(o.optString("artistImage", SonoraShapeId.FLOWER.id)),
                playButton = SonoraShapeId.fromId(o.optString("playButton", SonoraShapeId.COOKIE_7.id)),
                playerButtons = SonoraShapeId.fromId(o.optString("playerButtons", SonoraShapeId.PILL.id)),
                miniPlayerArt = SonoraShapeId.fromId(o.optString("miniPlayerArt", SonoraShapeId.COOKIE_6.id)),
                listRows = SonoraShapeId.fromId(o.optString("listRows", SonoraShapeId.SQUARE.id)),
                tabs = SonoraShapeId.fromId(o.optString("tabs", SonoraShapeId.PILL.id)),
                badges = SonoraShapeId.fromId(o.optString("badges", SonoraShapeId.PILL.id)),
                cards = SonoraShapeId.fromId(o.optString("cards", SonoraShapeId.SQUARE.id)),
                randomPerSong = o.optBoolean("randomPerSong", false),
                rotateWhilePlaying = o.optBoolean("rotateWhilePlaying", true)
            )
        }
    }
}

enum class SongCardStyle(val id: String, val label: String) {
    STANDARD("standard", "Standard"),
    COMPACT("compact", "Compact"),
    ARTWORK_LARGE("artwork_large", "Large Art"),
    MINIMAL("minimal", "Minimal"),
    CARD_ELEVATED("card_elevated", "Elevated"),
    EDITORIAL("editorial", "Editorial"),
    TRACK_NUMBERED("track_numbered", "Numbered"),
    WAVEFORM_STRIP("waveform_strip", "Waveform");

    companion object {
        fun fromId(id: String): SongCardStyle =
            entries.firstOrNull { it.id == id } ?: STANDARD
    }
}

@Immutable
data class SongCardConfig(
    val style: SongCardStyle = SongCardStyle.STANDARD,
    val artworkSizeDp: Float = 50f,
    val showArtwork: Boolean = true,
    val showArtist: Boolean = true,
    val showAlbum: Boolean = true,
    val showDuration: Boolean = true,
    val showYear: Boolean = false,
    val showQualityBadge: Boolean = true,
    val showBitrate: Boolean = false,
    val showTrackNumber: Boolean = false,
    val showFavorite: Boolean = false,
    val showAccentBar: Boolean = true,
    val showDivider: Boolean = false
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("style", style.id)
        put("artworkSizeDp", artworkSizeDp.toDouble())
        put("showArtwork", showArtwork)
        put("showArtist", showArtist)
        put("showAlbum", showAlbum)
        put("showDuration", showDuration)
        put("showYear", showYear)
        put("showQualityBadge", showQualityBadge)
        put("showBitrate", showBitrate)
        put("showTrackNumber", showTrackNumber)
        put("showFavorite", showFavorite)
        put("showAccentBar", showAccentBar)
        put("showDivider", showDivider)
    }

    companion object {
        fun fromJsonObject(o: JSONObject?): SongCardConfig {
            if (o == null) return SongCardConfig()
            return SongCardConfig(
                style = SongCardStyle.fromId(o.optString("style", SongCardStyle.STANDARD.id)),
                artworkSizeDp = o.optDouble("artworkSizeDp", 50.0).toFloat().coerceIn(36f, 76f),
                showArtwork = o.optBoolean("showArtwork", true),
                showArtist = o.optBoolean("showArtist", true),
                showAlbum = o.optBoolean("showAlbum", true),
                showDuration = o.optBoolean("showDuration", true),
                showYear = o.optBoolean("showYear", false),
                showQualityBadge = o.optBoolean("showQualityBadge", true),
                showBitrate = o.optBoolean("showBitrate", false),
                showTrackNumber = o.optBoolean("showTrackNumber", false),
                showFavorite = o.optBoolean("showFavorite", false),
                showAccentBar = o.optBoolean("showAccentBar", true),
                showDivider = o.optBoolean("showDivider", false)
            )
        }
    }
}

enum class BackgroundLayerStyle(val id: String, val label: String) {
    SOLID("solid", "Solid"),
    ART_GRADIENT("art_gradient", "Art Gradient"),
    AURORA("aurora", "Aurora"),
    LIQUID_MESH("liquid_mesh", "Liquid Mesh"),
    VINYL_GROOVES("vinyl_grooves", "Vinyl Grooves"),
    NEBULA("nebula", "Nebula"),
    EQUALIZER_GLOW("equalizer_glow", "EQ Glow"),
    STARFIELD("starfield", "Starfield"),
    PRISM_WAVES("prism_waves", "Prism Waves"),
    GRAIN_PAPER("grain_paper", "Grain Paper"),
    BOKEH_LIGHTS("bokeh_lights", "Bokeh"),
    TOPOGRAPHY("topography", "Topography"),
    RADAR_RIPPLES("radar_ripples", "Sonar"),
    KALEIDO_SHAPES("kaleido_shapes", "Kaleido");

    companion object {
        fun fromId(id: String): BackgroundLayerStyle =
            entries.firstOrNull { it.id == id } ?: ART_GRADIENT
    }
}

enum class BlurStyle(
    val id: String,
    val label: String,
    val radiusScale: Float,
    val tintBoost: Float,
    val showGrain: Boolean = false,
    val showRimBorder: Boolean = false
) {
    NONE("none", "Crisp", 0f, 0.94f),
    SOFT_FROST("soft_frost", "Soft Frost", 0.7f, 0.76f),
    DEEP_GLASS("deep_glass", "Deep Glass", 1.35f, 0.60f),
    ACRYLIC("acrylic", "Acrylic", 1.1f, 0.68f, showGrain = true),
    DARK_SMOKE("dark_smoke", "Smoke", 1.0f, 0.84f),
    TINTED_CHROMA("tinted_chroma", "Chroma", 0.95f, 0.66f),
    CRYSTAL_EDGE("crystal_edge", "Crystal", 0.85f, 0.64f, showRimBorder = true),
    ADAPTIVE_HALO("adaptive_halo", "Halo", 1.5f, 0.70f);

    companion object {
        fun fromId(id: String): BlurStyle =
            entries.firstOrNull { it.id == id } ?: SOFT_FROST
    }
}

enum class NowPlayingLayout(val id: String, val label: String) {
    CLASSIC("classic", "Classic"),
    IMMERSIVE("immersive", "Immersive"),
    VINYL("vinyl", "Vinyl"),
    CASSETTE("cassette", "Cassette"),
    MINIMAL("minimal", "Minimal"),
    LYRICS_FIRST("lyrics_first", "Lyrics"),
    SPLIT_CARD("split_card", "Split Card"),
    POSTER_EDITORIAL("poster_editorial", "Poster"),
    CIRCLE_DIAL("circle_dial", "Circle Dial"),
    QUEUE_PEEK("queue_peek", "Queue Peek"),
    WAVEFORM_HERO("waveform_hero", "Waveform"),
    FLOATING_DOCK("floating_dock", "Float Dock");

    companion object {
        fun fromId(id: String): NowPlayingLayout =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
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

/**
 * 20 bold, saturated expressive palettes (preserving original 6 enum IDs for compatibility).
 */
enum class SeedPalette(
    val id: String,
    val displayName: String,
    val seedColor: Color,
    val primaryDark: Color,
    val secondaryDark: Color,
    val tertiaryDark: Color,
    val primaryLight: Color,
    val secondaryLight: Color,
    val tertiaryLight: Color
) {
    TERRACOTTA(
        "terracotta", "Electric Coral", Color(0xFFFF5A36),
        Color(0xFFFF7A59), Color(0xFFFFB27D), Color(0xFF4CE0B3),
        Color(0xFFD63B1F), Color(0xFF9C4D27), Color(0xFF007D5B)
    ),
    COBALT(
        "cobalt", "Hyper Cobalt", Color(0xFF2D6BFF),
        Color(0xFF6B9BFF), Color(0xFF9AD0FF), Color(0xFFFF7AA2),
        Color(0xFF1A52E0), Color(0xFF39619E), Color(0xFFC23069)
    ),
    EMERALD(
        "emerald", "Emerald Pulse", Color(0xFF00C27A),
        Color(0xFF3FE8A2), Color(0xFF7CE8D8), Color(0xFFFFC847),
        Color(0xFF008051), Color(0xFF006D63), Color(0xFFA06400)
    ),
    ROSE(
        "rose", "Neon Magenta", Color(0xFFFF2E7E),
        Color(0xFFFF6BA3), Color(0xFFFFB0C9), Color(0xFF6CE5FF),
        Color(0xFFC70F5A), Color(0xFF944267), Color(0xFF006C8A)
    ),
    OCHRE(
        "ochre", "Solar Amber", Color(0xFFFFA800),
        Color(0xFFFFC142), Color(0xFFFFDF7A), Color(0xFF8C7BFF),
        Color(0xFF9E6200), Color(0xFF7C5A00), Color(0xFF5138C7)
    ),
    SLATE(
        "slate", "Deep Indigo", Color(0xFF5B55FF),
        Color(0xFF9691FF), Color(0xFFC1B9FF), Color(0xFFFF88B8),
        Color(0xFF4139D9), Color(0xFF534E9E), Color(0xFFAD2E6F)
    ),
    ACID_LIME(
        "acid_lime", "Acid Lime", Color(0xFF8BE000),
        Color(0xFFA8F229), Color(0xFF5FE8A8), Color(0xFFFF6BE8),
        Color(0xFF467800), Color(0xFF006D49), Color(0xFFA61F93)
    ),
    PLASMA_VIOLET(
        "plasma_violet", "Plasma Violet", Color(0xFF9D2BFF),
        Color(0xFFC178FF), Color(0xFFFF86D5), Color(0xFF48E5FF),
        Color(0xFF7400CC), Color(0xFF9E2C7E), Color(0xFF006B82)
    ),
    CRIMSON(
        "crimson", "Crimson Velvet", Color(0xFFE5193B),
        Color(0xFFFF6477), Color(0xFFFFA885), Color(0xFF66D1FF),
        Color(0xFFB8002A), Color(0xFF9A3C26), Color(0xFF006996)
    ),
    CYBER_CYAN(
        "cyber_cyan", "Cyber Cyan", Color(0xFF00B8D4),
        Color(0xFF4AE8FF), Color(0xFF7CC4FF), Color(0xFFFF8A5B),
        Color(0xFF006E82), Color(0xFF1F5D99), Color(0xFFB84319)
    ),
    SUNSET_TANGERINE(
        "sunset_tangerine", "Sunset Tangerine", Color(0xFFFF6D00),
        Color(0xFFFF9547), Color(0xFFFFC95C), Color(0xFF5CA4FF),
        Color(0xFFB84600), Color(0xFF8C5C00), Color(0xFF1E5CB8)
    ),
    MINT_SHOCK(
        "mint_shock", "Mint Shock", Color(0xFF00E5B0),
        Color(0xFF5CF2CC), Color(0xFF7AD9FF), Color(0xFFFF7BAC),
        Color(0xFF00785B), Color(0xFF00658F), Color(0xFFB82B63)
    ),
    ROYAL_BERRY(
        "royal_berry", "Royal Berry", Color(0xFFC2185B),
        Color(0xFFFF6BA3), Color(0xFFD69BFF), Color(0xFFFFCF5C),
        Color(0xFF940D46), Color(0xFF7235A8), Color(0xFF8A5D00)
    ),
    LASER_GOLD(
        "laser_gold", "Laser Gold", Color(0xFFFFC400),
        Color(0xFFFFD84D), Color(0xFFFFAB5C), Color(0xFF52E5B7),
        Color(0xFF876400), Color(0xFF9E4B00), Color(0xFF007352)
    ),
    MIDNIGHT_TEAL(
        "midnight_teal", "Midnight Teal", Color(0xFF009688),
        Color(0xFF4DE0CF), Color(0xFF81D4FA), Color(0xFFFF9E7A),
        Color(0xFF00695C), Color(0xFF00638C), Color(0xFFB34722)
    ),
    LAVA_ORANGE(
        "lava_orange", "Lava Orange", Color(0xFFFF3D00),
        Color(0xFFFF784E), Color(0xFFFFB74D), Color(0xFF40E0D0),
        Color(0xFFBF2B00), Color(0xFF995100), Color(0xFF007067)
    ),
    ORCHID_POP(
        "orchid_pop", "Orchid Pop", Color(0xFFE040FB),
        Color(0xFFEA80FC), Color(0xFFFF80AB), Color(0xFF69F0AE),
        Color(0xFF9C00BA), Color(0xFFAD1457), Color(0xFF00733F)
    ),
    SAPPHIRE_WAVE(
        "sapphire_wave", "Sapphire Wave", Color(0xFF0055FF),
        Color(0xFF699EFF), Color(0xFF40E0FF), Color(0xFFFFC14D),
        Color(0xFF003DC2), Color(0xFF006782), Color(0xFF8F5D00)
    ),
    MATCHA_VOLT(
        "matcha_volt", "Matcha Volt", Color(0xFF43A047),
        Color(0xFF7BE880), Color(0xFFC0F05C), Color(0xFFFF7AA8),
        Color(0xFF25752A), Color(0xFF537500), Color(0xFFB02C60)
    ),
    ROSE_QUARTZ(
        "rose_quartz", "Rose Quartz", Color(0xFFFF4D8D),
        Color(0xFFFF82B2), Color(0xFFFFC2A3), Color(0xFF77B5FF),
        Color(0xFFC21E5E), Color(0xFF964F31), Color(0xFF1E5CB8)
    );

    companion object {
        fun fromId(id: String): SeedPalette = entries.firstOrNull { it.id == id } ?: TERRACOTTA
    }
}

@Immutable
data class ThemeConfig(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val useDynamicColor: Boolean = false,
    val colorSource: ColorSource = ColorSource.PALETTE,
    val paletteStyle: PaletteStyle = PaletteStyle.EXPRESSIVE,
    val seedPalette: SeedPalette = SeedPalette.PLASMA_VIOLET,
    val customSeedArgb: Long = 0xFFFF5A36,
    val contrastLevel: Float = 0.45f,
    val fontPreset: FontPreset = FontPreset.GOOGLE_SANS_FLEX,
    val fontScale: Float = 1.0f,
    val fontWeightOffset: Int = 0,
    val fontWidth: Float = 100f,
    val fontRoundness: Float = 40f,
    val intensity: ExpressiveIntensity = ExpressiveIntensity.EXPRESSIVE,
    val shapeTargets: ShapeTargets = ShapeTargets(),
    val cornerScale: Float = 1.0f,
    val densityScale: Float = 1.0f,
    val blurStrengthDp: Float = 18f,
    val blurTintAlpha: Float = 0.72f,
    val blurSaturation: Float = 1.15f,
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
    val gestureLongPressArt: GestureAction = GestureAction.QUICK_INFO,
    val songCardConfig: SongCardConfig = SongCardConfig(),
    val backgroundLayer: BackgroundLayerStyle = BackgroundLayerStyle.ART_GRADIENT,
    val blurStyle: BlurStyle = BlurStyle.SOFT_FROST
) {
    fun toJson(): String = JSONObject().apply {
        put("themeMode", themeMode.id)
        put("useDynamicColor", useDynamicColor)
        put("colorSource", colorSource.id)
        put("paletteStyle", paletteStyle.id)
        put("seedPalette", seedPalette.id)
        put("customSeedArgb", customSeedArgb)
        put("contrastLevel", contrastLevel.toDouble())
        put("fontPreset", fontPreset.id)
        put("fontScale", fontScale.toDouble())
        put("fontWeightOffset", fontWeightOffset)
        put("fontWidth", fontWidth.toDouble())
        put("fontRoundness", fontRoundness.toDouble())
        put("intensity", intensity.id)
        put("shapeTargets", shapeTargets.toJsonObject())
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
        put("songCardConfig", songCardConfig.toJsonObject())
        put("backgroundLayer", backgroundLayer.id)
        put("blurStyle", blurStyle.id)
    }.toString(2)

    companion object {
        fun fromJson(raw: String): ThemeConfig? = runCatching {
            val o = JSONObject(raw)
            ThemeConfig(
                themeMode = ThemeMode.entries.firstOrNull { it.id == o.optString("themeMode") } ?: ThemeMode.DARK,
                useDynamicColor = o.optBoolean("useDynamicColor", false),
                colorSource = ColorSource.entries.firstOrNull { it.id == o.optString("colorSource") } ?: ColorSource.PALETTE,
                paletteStyle = PaletteStyle.fromId(o.optString("paletteStyle", PaletteStyle.EXPRESSIVE.id)),
                seedPalette = SeedPalette.fromId(o.optString("seedPalette")),
                customSeedArgb = o.optLong("customSeedArgb", 0xFFFF5A36),
                contrastLevel = o.optDouble("contrastLevel", 0.45).toFloat().coerceIn(0f, 1f),
                fontPreset = FontPreset.fromId(o.optString("fontPreset", FontPreset.GOOGLE_SANS_FLEX.id)),
                fontScale = o.optDouble("fontScale", 1.0).toFloat().coerceIn(0.85f, 1.3f),
                fontWeightOffset = o.optInt("fontWeightOffset", 0).coerceIn(-200, 300),
                fontWidth = o.optDouble("fontWidth", 100.0).toFloat().coerceIn(75f, 125f),
                fontRoundness = o.optDouble("fontRoundness", 40.0).toFloat().coerceIn(0f, 100f),
                intensity = ExpressiveIntensity.fromId(o.optString("intensity", ExpressiveIntensity.EXPRESSIVE.id)),
                shapeTargets = ShapeTargets.fromJsonObject(o.optJSONObject("shapeTargets")),
                cornerScale = o.optDouble("cornerScale", 1.0).toFloat().coerceIn(0.4f, 1.5f),
                densityScale = o.optDouble("densityScale", 1.0).toFloat().coerceIn(0.85f, 1.2f),
                blurStrengthDp = o.optDouble("blurStrengthDp", 18.0).toFloat().coerceIn(0f, 32f),
                blurTintAlpha = o.optDouble("blurTintAlpha", 0.72).toFloat().coerceIn(0.3f, 0.95f),
                blurSaturation = o.optDouble("blurSaturation", 1.15).toFloat().coerceIn(0f, 1.5f),
                blurGrain = o.optDouble("blurGrain", 0.08).toFloat().coerceIn(0f, 0.3f),
                animationSpeed = o.optDouble("animationSpeed", 1.0).toFloat().coerceIn(0f, 1.5f),
                reduceMotion = o.optBoolean("reduceMotion", false),
                hapticsEnabled = o.optBoolean("hapticsEnabled", true),
                nowPlayingLayout = NowPlayingLayout.fromId(o.optString("nowPlayingLayout", NowPlayingLayout.CLASSIC.id)),
                seekBarStyle = SeekBarStyle.entries.firstOrNull { it.id == o.optString("seekBarStyle") } ?: SeekBarStyle.WAVY,
                visualizerMode = VisualizerMode.entries.firstOrNull { it.id == o.optString("visualizerMode") } ?: VisualizerMode.BARS,
                visualizerSensitivity = o.optDouble("visualizerSensitivity", 1.0).toFloat().coerceIn(0.4f, 2.0f),
                hiddenNpElements = o.optString("hiddenNpElements", "").split(",").filter { it.isNotBlank() }.toSet(),
                gestureSwipeArt = GestureAction.entries.firstOrNull { it.id == o.optString("gestureSwipeArt") } ?: GestureAction.NEXT_PREV,
                gestureSwipeDown = GestureAction.entries.firstOrNull { it.id == o.optString("gestureSwipeDown") } ?: GestureAction.COLLAPSE,
                gestureSwipeUp = GestureAction.entries.firstOrNull { it.id == o.optString("gestureSwipeUp") } ?: GestureAction.OPEN_QUEUE,
                gestureDoubleTapSides = GestureAction.entries.firstOrNull { it.id == o.optString("gestureDoubleTapSides") } ?: GestureAction.SEEK_10,
                gestureLongPressArt = GestureAction.entries.firstOrNull { it.id == o.optString("gestureLongPressArt") } ?: GestureAction.QUICK_INFO,
                songCardConfig = SongCardConfig.fromJsonObject(o.optJSONObject("songCardConfig")),
                backgroundLayer = BackgroundLayerStyle.fromId(o.optString("backgroundLayer", BackgroundLayerStyle.ART_GRADIENT.id)),
                blurStyle = BlurStyle.fromId(o.optString("blurStyle", BlurStyle.SOFT_FROST.id))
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
