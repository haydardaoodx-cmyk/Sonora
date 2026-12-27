package com.example.core.library.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.designsystem.BackgroundLayerStyle
import com.example.core.designsystem.BlurStyle
import com.example.core.designsystem.ColorSource
import com.example.core.designsystem.ExpressiveIntensity
import com.example.core.designsystem.FontPreset
import com.example.core.designsystem.GestureAction
import com.example.core.designsystem.NowPlayingLayout
import com.example.core.designsystem.PaletteStyle
import com.example.core.designsystem.SeedPalette
import com.example.core.designsystem.SeekBarStyle
import com.example.core.designsystem.ShapeTargets
import com.example.core.designsystem.SongCardConfig
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.VisualizerMode
import org.json.JSONObject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sonoraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sonora_settings"
)

data class ScanSettings(
    val includedFolders: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
    val respectNoMedia: Boolean = true,
    val minDurationSeconds: Int = 15,
    val minFileSizeKb: Int = 64,
    val lastScanEpochMs: Long = 0L
)

data class AudioPreferences(
    val gaplessEnabled: Boolean = true,
    val crossfadeMs: Int = 0,
    val crossfadeCurve: String = "equal_power", // linear, equal_power, exp
    val replayGainMode: String = "smart", // off, track, album, smart
    val resamplerQuality: String = "high", // standard, high, ultra
    val ditherEnabled: Boolean = false,
    val ditherBits: Int = 16,
    val usbBitPerfectEnabled: Boolean = false,
    val speed: Float = 1.0f,
    val pitchSemitones: Float = 0.0f,
    val linkSpeedAndPitch: Boolean = false,
    val dspStateJson: String = ""
)

data class CompanionPreferences(
    val privateSession: Boolean = false,
    val onlineLookupEnabled: Boolean = false,
    val lyricsOnlineEnabled: Boolean = false,
    val scrobbleEnabled: Boolean = false,
    val scrobbleService: String = "listenbrainz", // listenbrainz, lastfm
    val scrobbleEndpoint: String = "",
    val libraryTabOrder: String = "SONGS,ALBUMS,ARTISTS,ALBUM_ARTISTS,GENRES,COMPOSERS,YEARS,FOLDERS,PLAYLISTS,MOODS,TAGS",
    val hiddenLibraryTabs: Set<String> = emptySet(),
    val sortByTab: Map<String, String> = emptyMap(),
    val lectureModeEnabled: Boolean = false,
    val autoMixEnabled: Boolean = false
)

data class SonoraSettings(
    val onboardingCompleted: Boolean = false,
    val advancedMode: Boolean = false,
    val themeConfig: ThemeConfig = ThemeConfig(),
    val scanSettings: ScanSettings = ScanSettings(),
    val audioPreferences: AudioPreferences = AudioPreferences(),
    val companion: CompanionPreferences = CompanionPreferences(),
    val libraryViewMode: String = "list", // list, grid, compact
    val librarySortField: String = "title"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val ADVANCED_MODE = booleanPreferencesKey("advanced_mode")

        // Appearance / Theme Studio (Phase 6)
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val COLOR_SOURCE = stringPreferencesKey("color_source")
        val PALETTE_STYLE = stringPreferencesKey("palette_style")
        val SEED_PALETTE = stringPreferencesKey("seed_palette")
        val CUSTOM_SEED_ARGB = longPreferencesKey("custom_seed_argb")
        val CONTRAST_LEVEL = floatPreferencesKey("contrast_level")
        val FONT_PRESET = stringPreferencesKey("font_preset")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val FONT_WEIGHT_OFFSET = intPreferencesKey("font_weight_offset")
        val FONT_WIDTH = floatPreferencesKey("font_width")
        val FONT_ROUNDNESS = floatPreferencesKey("font_roundness")
        val MOTION_INTENSITY = stringPreferencesKey("motion_intensity")
        val SHAPE_TARGETS_JSON = stringPreferencesKey("shape_targets_json")
        val CORNER_SCALE = floatPreferencesKey("corner_scale")
        val DENSITY_SCALE = floatPreferencesKey("density_scale")
        val BLUR_STRENGTH = floatPreferencesKey("blur_strength")
        val BLUR_TINT = floatPreferencesKey("blur_tint")
        val BLUR_SAT = floatPreferencesKey("blur_sat")
        val BLUR_GRAIN = floatPreferencesKey("blur_grain")
        val ANIMATION_SPEED = floatPreferencesKey("animation_speed")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val NP_LAYOUT = stringPreferencesKey("np_layout")
        val SEEK_STYLE = stringPreferencesKey("seek_style")
        val VISUALIZER_MODE = stringPreferencesKey("visualizer_mode")
        val VISUALIZER_SENS = floatPreferencesKey("visualizer_sens")
        val HIDDEN_NP_ELEMENTS = stringSetPreferencesKey("hidden_np_elements")
        val GESTURE_SWIPE_ART = stringPreferencesKey("gesture_swipe_art")
        val GESTURE_SWIPE_DOWN = stringPreferencesKey("gesture_swipe_down")
        val GESTURE_SWIPE_UP = stringPreferencesKey("gesture_swipe_up")
        val GESTURE_DOUBLE_TAP = stringPreferencesKey("gesture_double_tap")
        val GESTURE_LONG_PRESS = stringPreferencesKey("gesture_long_press")
        val SONG_CARD_JSON = stringPreferencesKey("song_card_json")
        val BACKGROUND_LAYER = stringPreferencesKey("background_layer")
        val BLUR_STYLE = stringPreferencesKey("blur_style")

        // Scanner
        val INCLUDED_FOLDERS = stringSetPreferencesKey("included_folders")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val RESPECT_NOMEDIA = booleanPreferencesKey("respect_nomedia")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val MIN_FILE_SIZE_KB = intPreferencesKey("min_file_size_kb")
        val LAST_SCAN_MS = longPreferencesKey("last_scan_ms")

        // Audio Preferences (Phase 5)
        val GAPLESS = booleanPreferencesKey("audio_gapless")
        val CROSSFADE_MS = intPreferencesKey("audio_crossfade_ms")
        val CROSSFADE_CURVE = stringPreferencesKey("audio_crossfade_curve")
        val REPLAYGAIN_MODE = stringPreferencesKey("audio_replaygain_mode")
        val RESAMPLER_QUALITY = stringPreferencesKey("audio_resampler_quality")
        val DITHER_ENABLED = booleanPreferencesKey("audio_dither_enabled")
        val DITHER_BITS = intPreferencesKey("audio_dither_bits")
        val USB_BIT_PERFECT = booleanPreferencesKey("audio_usb_bit_perfect")
        val SPEED = floatPreferencesKey("audio_speed")
        val PITCH_SEMI = floatPreferencesKey("audio_pitch_semi")
        val LINK_SPEED_PITCH = booleanPreferencesKey("audio_link_speed_pitch")
        val DSP_STATE_JSON = stringPreferencesKey("audio_dsp_state_json")

        // Library UI (Phase 3)
        val LIBRARY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val LIBRARY_SORT_FIELD = stringPreferencesKey("library_sort_field")
        val LIBRARY_TAB_ORDER = stringPreferencesKey("library_tab_order")
        val HIDDEN_LIBRARY_TABS = stringSetPreferencesKey("hidden_library_tabs")
        val SORT_BY_TAB = stringPreferencesKey("sort_by_tab")

        // Companion / Privacy / Extras (Phases 7-8)
        val PRIVATE_SESSION = booleanPreferencesKey("private_session")
        val ONLINE_LOOKUP = booleanPreferencesKey("online_lookup")
        val LYRICS_ONLINE = booleanPreferencesKey("lyrics_online")
        val SCROBBLE_ENABLED = booleanPreferencesKey("scrobble_enabled")
        val SCROBBLE_SERVICE = stringPreferencesKey("scrobble_service")
        val SCROBBLE_ENDPOINT = stringPreferencesKey("scrobble_endpoint")
        val LECTURE_MODE = booleanPreferencesKey("lecture_mode")
        val AUTO_MIX = booleanPreferencesKey("auto_mix")
    }

    val settingsFlow: Flow<SonoraSettings> = context.sonoraDataStore.data.map { prefs ->
        SonoraSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            advancedMode = prefs[Keys.ADVANCED_MODE] ?: false,
            themeConfig = readThemeConfig(prefs),
            scanSettings = readScanSettings(prefs),
            audioPreferences = readAudioPreferences(prefs),
            companion = readCompanionPreferences(prefs),
            libraryViewMode = prefs[Keys.LIBRARY_VIEW_MODE] ?: "list",
            librarySortField = prefs[Keys.LIBRARY_SORT_FIELD] ?: "title"
        )
    }

    private fun readThemeConfig(prefs: Preferences): ThemeConfig {
        val rawShapes = prefs[Keys.SHAPE_TARGETS_JSON]
        val parsedShapes = if (!rawShapes.isNullOrBlank()) {
            runCatching { ShapeTargets.fromJsonObject(JSONObject(rawShapes)) }.getOrDefault(ShapeTargets())
        } else ShapeTargets()
        return ThemeConfig(
            themeMode = ThemeMode.entries.firstOrNull { it.id == prefs[Keys.THEME_MODE] } ?: ThemeMode.DARK,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            colorSource = ColorSource.entries.firstOrNull { it.id == prefs[Keys.COLOR_SOURCE] } ?: ColorSource.PALETTE,
            paletteStyle = PaletteStyle.fromId(prefs[Keys.PALETTE_STYLE] ?: PaletteStyle.EXPRESSIVE.id),
            seedPalette = SeedPalette.fromId(prefs[Keys.SEED_PALETTE] ?: SeedPalette.PLASMA_VIOLET.id),
            customSeedArgb = prefs[Keys.CUSTOM_SEED_ARGB] ?: 0xFFFF5A36,
            contrastLevel = prefs[Keys.CONTRAST_LEVEL] ?: 0.45f,
            fontPreset = FontPreset.fromId(prefs[Keys.FONT_PRESET] ?: FontPreset.GOOGLE_SANS_FLEX.id),
            fontScale = prefs[Keys.FONT_SCALE] ?: 1.0f,
            fontWeightOffset = prefs[Keys.FONT_WEIGHT_OFFSET] ?: 0,
            fontWidth = prefs[Keys.FONT_WIDTH] ?: 100f,
            fontRoundness = prefs[Keys.FONT_ROUNDNESS] ?: 40f,
            intensity = ExpressiveIntensity.fromId(prefs[Keys.MOTION_INTENSITY] ?: ExpressiveIntensity.EXPRESSIVE.id),
            shapeTargets = parsedShapes,
            cornerScale = prefs[Keys.CORNER_SCALE] ?: 1.0f,
            densityScale = prefs[Keys.DENSITY_SCALE] ?: 1.0f,
            blurStrengthDp = prefs[Keys.BLUR_STRENGTH] ?: 18f,
            blurTintAlpha = prefs[Keys.BLUR_TINT] ?: 0.72f,
            blurSaturation = prefs[Keys.BLUR_SAT] ?: 1.15f,
            blurGrain = prefs[Keys.BLUR_GRAIN] ?: 0.08f,
            animationSpeed = prefs[Keys.ANIMATION_SPEED] ?: 1.0f,
            reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            nowPlayingLayout = NowPlayingLayout.entries.firstOrNull { it.id == prefs[Keys.NP_LAYOUT] } ?: NowPlayingLayout.CLASSIC,
            seekBarStyle = SeekBarStyle.entries.firstOrNull { it.id == prefs[Keys.SEEK_STYLE] } ?: SeekBarStyle.WAVY,
            visualizerMode = VisualizerMode.entries.firstOrNull { it.id == prefs[Keys.VISUALIZER_MODE] } ?: VisualizerMode.BARS,
            visualizerSensitivity = prefs[Keys.VISUALIZER_SENS] ?: 1.0f,
            hiddenNpElements = prefs[Keys.HIDDEN_NP_ELEMENTS] ?: emptySet(),
            gestureSwipeArt = GestureAction.entries.firstOrNull { it.id == prefs[Keys.GESTURE_SWIPE_ART] } ?: GestureAction.NEXT_PREV,
            gestureSwipeDown = GestureAction.entries.firstOrNull { it.id == prefs[Keys.GESTURE_SWIPE_DOWN] } ?: GestureAction.COLLAPSE,
            gestureSwipeUp = GestureAction.entries.firstOrNull { it.id == prefs[Keys.GESTURE_SWIPE_UP] } ?: GestureAction.OPEN_QUEUE,
            gestureDoubleTapSides = GestureAction.entries.firstOrNull { it.id == prefs[Keys.GESTURE_DOUBLE_TAP] } ?: GestureAction.SEEK_10,
            gestureLongPressArt = GestureAction.entries.firstOrNull { it.id == prefs[Keys.GESTURE_LONG_PRESS] } ?: GestureAction.QUICK_INFO,
            songCardConfig = prefs[Keys.SONG_CARD_JSON]?.takeIf { it.isNotBlank() }?.let { raw ->
                runCatching { SongCardConfig.fromJsonObject(JSONObject(raw)) }.getOrNull()
            } ?: SongCardConfig(),
            backgroundLayer = BackgroundLayerStyle.fromId(prefs[Keys.BACKGROUND_LAYER] ?: BackgroundLayerStyle.ART_GRADIENT.id),
            blurStyle = BlurStyle.fromId(prefs[Keys.BLUR_STYLE] ?: BlurStyle.SOFT_FROST.id)
        )
    }

    private fun readScanSettings(prefs: Preferences): ScanSettings = ScanSettings(
        includedFolders = prefs[Keys.INCLUDED_FOLDERS] ?: emptySet(),
        excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
        respectNoMedia = prefs[Keys.RESPECT_NOMEDIA] ?: true,
        minDurationSeconds = prefs[Keys.MIN_DURATION_SEC] ?: 15,
        minFileSizeKb = prefs[Keys.MIN_FILE_SIZE_KB] ?: 64,
        lastScanEpochMs = prefs[Keys.LAST_SCAN_MS] ?: 0L
    )

    private fun readAudioPreferences(prefs: Preferences): AudioPreferences = AudioPreferences(
        gaplessEnabled = prefs[Keys.GAPLESS] ?: true,
        crossfadeMs = prefs[Keys.CROSSFADE_MS] ?: 0,
        crossfadeCurve = prefs[Keys.CROSSFADE_CURVE] ?: "equal_power",
        replayGainMode = prefs[Keys.REPLAYGAIN_MODE] ?: "smart",
        resamplerQuality = prefs[Keys.RESAMPLER_QUALITY] ?: "high",
        ditherEnabled = prefs[Keys.DITHER_ENABLED] ?: false,
        ditherBits = prefs[Keys.DITHER_BITS] ?: 16,
        usbBitPerfectEnabled = prefs[Keys.USB_BIT_PERFECT] ?: false,
        speed = prefs[Keys.SPEED] ?: 1.0f,
        pitchSemitones = prefs[Keys.PITCH_SEMI] ?: 0.0f,
        linkSpeedAndPitch = prefs[Keys.LINK_SPEED_PITCH] ?: false,
        dspStateJson = prefs[Keys.DSP_STATE_JSON] ?: ""
    )

    private fun readCompanionPreferences(prefs: Preferences): CompanionPreferences {
        val rawMap = prefs[Keys.SORT_BY_TAB].orEmpty()
        val sortMap = rawMap.split(";")
            .mapNotNull { pair ->
                val parts = pair.split("=")
                if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) parts[0] to parts[1] else null
            }
            .toMap()
        return CompanionPreferences(
            privateSession = prefs[Keys.PRIVATE_SESSION] ?: false,
            onlineLookupEnabled = prefs[Keys.ONLINE_LOOKUP] ?: false,
            lyricsOnlineEnabled = prefs[Keys.LYRICS_ONLINE] ?: false,
            scrobbleEnabled = prefs[Keys.SCROBBLE_ENABLED] ?: false,
            scrobbleService = prefs[Keys.SCROBBLE_SERVICE] ?: "listenbrainz",
            scrobbleEndpoint = prefs[Keys.SCROBBLE_ENDPOINT] ?: "",
            libraryTabOrder = prefs[Keys.LIBRARY_TAB_ORDER]
                ?: "SONGS,ALBUMS,ARTISTS,ALBUM_ARTISTS,GENRES,COMPOSERS,YEARS,FOLDERS,PLAYLISTS,MOODS,TAGS",
            hiddenLibraryTabs = prefs[Keys.HIDDEN_LIBRARY_TABS] ?: emptySet(),
            sortByTab = sortMap,
            lectureModeEnabled = prefs[Keys.LECTURE_MODE] ?: false,
            autoMixEnabled = prefs[Keys.AUTO_MIX] ?: false
        )
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.sonoraDataStore.edit { it[Keys.ONBOARDING_DONE] = completed }
    }

    suspend fun setAdvancedMode(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.ADVANCED_MODE] = enabled }
    }

    suspend fun updateThemeConfig(transform: (ThemeConfig) -> ThemeConfig) {
        context.sonoraDataStore.edit { prefs ->
            val updated = transform(readThemeConfig(prefs))
            prefs[Keys.THEME_MODE] = updated.themeMode.id
            prefs[Keys.USE_DYNAMIC_COLOR] = updated.useDynamicColor
            prefs[Keys.COLOR_SOURCE] = updated.colorSource.id
            prefs[Keys.PALETTE_STYLE] = updated.paletteStyle.id
            prefs[Keys.SEED_PALETTE] = updated.seedPalette.id
            prefs[Keys.CUSTOM_SEED_ARGB] = updated.customSeedArgb
            prefs[Keys.CONTRAST_LEVEL] = updated.contrastLevel
            prefs[Keys.FONT_PRESET] = updated.fontPreset.id
            prefs[Keys.FONT_SCALE] = updated.fontScale
            prefs[Keys.FONT_WEIGHT_OFFSET] = updated.fontWeightOffset
            prefs[Keys.FONT_WIDTH] = updated.fontWidth
            prefs[Keys.FONT_ROUNDNESS] = updated.fontRoundness
            prefs[Keys.MOTION_INTENSITY] = updated.intensity.id
            prefs[Keys.SHAPE_TARGETS_JSON] = updated.shapeTargets.toJsonObject().toString()
            prefs[Keys.CORNER_SCALE] = updated.cornerScale
            prefs[Keys.DENSITY_SCALE] = updated.densityScale
            prefs[Keys.BLUR_STRENGTH] = updated.blurStrengthDp
            prefs[Keys.BLUR_TINT] = updated.blurTintAlpha
            prefs[Keys.BLUR_SAT] = updated.blurSaturation
            prefs[Keys.BLUR_GRAIN] = updated.blurGrain
            prefs[Keys.ANIMATION_SPEED] = updated.animationSpeed
            prefs[Keys.REDUCE_MOTION] = updated.reduceMotion
            prefs[Keys.HAPTICS_ENABLED] = updated.hapticsEnabled
            prefs[Keys.NP_LAYOUT] = updated.nowPlayingLayout.id
            prefs[Keys.SEEK_STYLE] = updated.seekBarStyle.id
            prefs[Keys.VISUALIZER_MODE] = updated.visualizerMode.id
            prefs[Keys.VISUALIZER_SENS] = updated.visualizerSensitivity
            prefs[Keys.HIDDEN_NP_ELEMENTS] = updated.hiddenNpElements
            prefs[Keys.GESTURE_SWIPE_ART] = updated.gestureSwipeArt.id
            prefs[Keys.GESTURE_SWIPE_DOWN] = updated.gestureSwipeDown.id
            prefs[Keys.GESTURE_SWIPE_UP] = updated.gestureSwipeUp.id
            prefs[Keys.GESTURE_DOUBLE_TAP] = updated.gestureDoubleTapSides.id
            prefs[Keys.GESTURE_LONG_PRESS] = updated.gestureLongPressArt.id
            prefs[Keys.SONG_CARD_JSON] = updated.songCardConfig.toJsonObject().toString()
            prefs[Keys.BACKGROUND_LAYER] = updated.backgroundLayer.id
            prefs[Keys.BLUR_STYLE] = updated.blurStyle.id
        }
    }

    suspend fun resetAppearance() {
        context.sonoraDataStore.edit { prefs ->
            listOf(
                Keys.THEME_MODE, Keys.USE_DYNAMIC_COLOR, Keys.COLOR_SOURCE, Keys.PALETTE_STYLE,
                Keys.SEED_PALETTE, Keys.CUSTOM_SEED_ARGB, Keys.CONTRAST_LEVEL,
                Keys.FONT_PRESET, Keys.FONT_SCALE, Keys.FONT_WEIGHT_OFFSET,
                Keys.FONT_WIDTH, Keys.FONT_ROUNDNESS, Keys.MOTION_INTENSITY,
                Keys.SHAPE_TARGETS_JSON, Keys.CORNER_SCALE, Keys.DENSITY_SCALE, Keys.BLUR_STRENGTH,
                Keys.BLUR_TINT, Keys.BLUR_SAT, Keys.BLUR_GRAIN, Keys.ANIMATION_SPEED,
                Keys.REDUCE_MOTION, Keys.HAPTICS_ENABLED, Keys.NP_LAYOUT, Keys.SEEK_STYLE,
                Keys.VISUALIZER_MODE, Keys.VISUALIZER_SENS, Keys.HIDDEN_NP_ELEMENTS,
                Keys.GESTURE_SWIPE_ART, Keys.GESTURE_SWIPE_DOWN, Keys.GESTURE_SWIPE_UP,
                Keys.GESTURE_DOUBLE_TAP, Keys.GESTURE_LONG_PRESS,
                Keys.SONG_CARD_JSON, Keys.BACKGROUND_LAYER, Keys.BLUR_STYLE
            ).forEach { prefs.remove(it) }
        }
    }

    suspend fun updateScanSettings(transform: (ScanSettings) -> ScanSettings) {
        context.sonoraDataStore.edit { prefs ->
            val updated = transform(readScanSettings(prefs))
            prefs[Keys.INCLUDED_FOLDERS] = updated.includedFolders
            prefs[Keys.EXCLUDED_FOLDERS] = updated.excludedFolders
            prefs[Keys.RESPECT_NOMEDIA] = updated.respectNoMedia
            prefs[Keys.MIN_DURATION_SEC] = updated.minDurationSeconds
            prefs[Keys.MIN_FILE_SIZE_KB] = updated.minFileSizeKb
            prefs[Keys.LAST_SCAN_MS] = updated.lastScanEpochMs
        }
    }

    suspend fun resetScanSettings() {
        context.sonoraDataStore.edit { prefs ->
            prefs.remove(Keys.INCLUDED_FOLDERS)
            prefs.remove(Keys.EXCLUDED_FOLDERS)
            prefs.remove(Keys.RESPECT_NOMEDIA)
            prefs.remove(Keys.MIN_DURATION_SEC)
            prefs.remove(Keys.MIN_FILE_SIZE_KB)
        }
    }

    suspend fun updateAudioPreferences(transform: (AudioPreferences) -> AudioPreferences) {
        context.sonoraDataStore.edit { prefs ->
            val updated = transform(readAudioPreferences(prefs))
            prefs[Keys.GAPLESS] = updated.gaplessEnabled
            prefs[Keys.CROSSFADE_MS] = updated.crossfadeMs
            prefs[Keys.CROSSFADE_CURVE] = updated.crossfadeCurve
            prefs[Keys.REPLAYGAIN_MODE] = updated.replayGainMode
            prefs[Keys.RESAMPLER_QUALITY] = updated.resamplerQuality
            prefs[Keys.DITHER_ENABLED] = updated.ditherEnabled
            prefs[Keys.DITHER_BITS] = updated.ditherBits
            prefs[Keys.USB_BIT_PERFECT] = updated.usbBitPerfectEnabled
            prefs[Keys.SPEED] = updated.speed
            prefs[Keys.PITCH_SEMI] = updated.pitchSemitones
            prefs[Keys.LINK_SPEED_PITCH] = updated.linkSpeedAndPitch
            prefs[Keys.DSP_STATE_JSON] = updated.dspStateJson
        }
    }

    suspend fun resetAudioPreferences() {
        context.sonoraDataStore.edit { prefs ->
            listOf(
                Keys.GAPLESS, Keys.CROSSFADE_MS, Keys.CROSSFADE_CURVE, Keys.REPLAYGAIN_MODE,
                Keys.RESAMPLER_QUALITY, Keys.DITHER_ENABLED, Keys.DITHER_BITS,
                Keys.USB_BIT_PERFECT, Keys.SPEED, Keys.PITCH_SEMI, Keys.LINK_SPEED_PITCH,
                Keys.DSP_STATE_JSON
            ).forEach { prefs.remove(it) }
        }
    }

    suspend fun updateCompanion(transform: (CompanionPreferences) -> CompanionPreferences) {
        context.sonoraDataStore.edit { prefs ->
            val updated = transform(readCompanionPreferences(prefs))
            prefs[Keys.PRIVATE_SESSION] = updated.privateSession
            prefs[Keys.ONLINE_LOOKUP] = updated.onlineLookupEnabled
            prefs[Keys.LYRICS_ONLINE] = updated.lyricsOnlineEnabled
            prefs[Keys.SCROBBLE_ENABLED] = updated.scrobbleEnabled
            prefs[Keys.SCROBBLE_SERVICE] = updated.scrobbleService
            prefs[Keys.SCROBBLE_ENDPOINT] = updated.scrobbleEndpoint
            prefs[Keys.LIBRARY_TAB_ORDER] = updated.libraryTabOrder
            prefs[Keys.HIDDEN_LIBRARY_TABS] = updated.hiddenLibraryTabs
            prefs[Keys.SORT_BY_TAB] = updated.sortByTab.entries.joinToString(";") { "${it.key}=${it.value}" }
            prefs[Keys.LECTURE_MODE] = updated.lectureModeEnabled
            prefs[Keys.AUTO_MIX] = updated.autoMixEnabled
        }
    }

    suspend fun setLibraryViewMode(mode: String) {
        context.sonoraDataStore.edit { it[Keys.LIBRARY_VIEW_MODE] = mode }
    }

    suspend fun setLibrarySortField(field: String) {
        context.sonoraDataStore.edit { it[Keys.LIBRARY_SORT_FIELD] = field }
    }
}
