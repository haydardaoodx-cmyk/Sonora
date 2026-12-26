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
import com.example.core.designsystem.SeedPalette
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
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
    val replayGainMode: String = "smart", // off, track, album, smart
    val resamplerQuality: String = "high", // standard, high, ultra
    val usbBitPerfectEnabled: Boolean = false
)

data class SonoraSettings(
    val onboardingCompleted: Boolean = false,
    val advancedMode: Boolean = false,
    val themeConfig: ThemeConfig = ThemeConfig(),
    val scanSettings: ScanSettings = ScanSettings(),
    val audioPreferences: AudioPreferences = AudioPreferences(),
    val libraryViewMode: String = "list", // list, grid, compact
    val librarySortField: String = "title"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val ADVANCED_MODE = booleanPreferencesKey("advanced_mode")

        // Appearance / Theme Studio
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val SEED_PALETTE = stringPreferencesKey("seed_palette")
        val CORNER_SCALE = floatPreferencesKey("corner_scale")
        val BLUR_STRENGTH = floatPreferencesKey("blur_strength")
        val ANIMATION_SPEED = floatPreferencesKey("animation_speed")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")

        // Scanner
        val INCLUDED_FOLDERS = stringSetPreferencesKey("included_folders")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val RESPECT_NOMEDIA = booleanPreferencesKey("respect_nomedia")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val MIN_FILE_SIZE_KB = intPreferencesKey("min_file_size_kb")
        val LAST_SCAN_MS = longPreferencesKey("last_scan_ms")

        // Audio Preferences
        val GAPLESS = booleanPreferencesKey("audio_gapless")
        val CROSSFADE_MS = intPreferencesKey("audio_crossfade_ms")
        val REPLAYGAIN_MODE = stringPreferencesKey("audio_replaygain_mode")
        val RESAMPLER_QUALITY = stringPreferencesKey("audio_resampler_quality")
        val USB_BIT_PERFECT = booleanPreferencesKey("audio_usb_bit_perfect")

        // Library UI
        val LIBRARY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val LIBRARY_SORT_FIELD = stringPreferencesKey("library_sort_field")
    }

    val settingsFlow: Flow<SonoraSettings> = context.sonoraDataStore.data.map { prefs ->
        val themeModeId = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.id
        val themeMode = ThemeMode.entries.firstOrNull { it.id == themeModeId } ?: ThemeMode.DARK
        SonoraSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            advancedMode = prefs[Keys.ADVANCED_MODE] ?: false,
            themeConfig = ThemeConfig(
                themeMode = themeMode,
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
                seedPalette = SeedPalette.fromId(prefs[Keys.SEED_PALETTE] ?: SeedPalette.TERRACOTTA.id),
                cornerScale = prefs[Keys.CORNER_SCALE] ?: 1.0f,
                blurStrengthDp = prefs[Keys.BLUR_STRENGTH] ?: 18f,
                animationSpeed = prefs[Keys.ANIMATION_SPEED] ?: 1.0f,
                reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true
            ),
            scanSettings = ScanSettings(
                includedFolders = prefs[Keys.INCLUDED_FOLDERS] ?: emptySet(),
                excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
                respectNoMedia = prefs[Keys.RESPECT_NOMEDIA] ?: true,
                minDurationSeconds = prefs[Keys.MIN_DURATION_SEC] ?: 15,
                minFileSizeKb = prefs[Keys.MIN_FILE_SIZE_KB] ?: 64,
                lastScanEpochMs = prefs[Keys.LAST_SCAN_MS] ?: 0L
            ),
            audioPreferences = AudioPreferences(
                gaplessEnabled = prefs[Keys.GAPLESS] ?: true,
                crossfadeMs = prefs[Keys.CROSSFADE_MS] ?: 0,
                replayGainMode = prefs[Keys.REPLAYGAIN_MODE] ?: "smart",
                resamplerQuality = prefs[Keys.RESAMPLER_QUALITY] ?: "high",
                usbBitPerfectEnabled = prefs[Keys.USB_BIT_PERFECT] ?: false
            ),
            libraryViewMode = prefs[Keys.LIBRARY_VIEW_MODE] ?: "list",
            librarySortField = prefs[Keys.LIBRARY_SORT_FIELD] ?: "title"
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
            val current = ThemeConfig(
                themeMode = ThemeMode.entries.firstOrNull { it.id == prefs[Keys.THEME_MODE] } ?: ThemeMode.DARK,
                useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
                seedPalette = SeedPalette.fromId(prefs[Keys.SEED_PALETTE] ?: SeedPalette.TERRACOTTA.id),
                cornerScale = prefs[Keys.CORNER_SCALE] ?: 1.0f,
                blurStrengthDp = prefs[Keys.BLUR_STRENGTH] ?: 18f,
                animationSpeed = prefs[Keys.ANIMATION_SPEED] ?: 1.0f,
                reduceMotion = prefs[Keys.REDUCE_MOTION] ?: false,
                hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true
            )
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.id
            prefs[Keys.USE_DYNAMIC_COLOR] = updated.useDynamicColor
            prefs[Keys.SEED_PALETTE] = updated.seedPalette.id
            prefs[Keys.CORNER_SCALE] = updated.cornerScale
            prefs[Keys.BLUR_STRENGTH] = updated.blurStrengthDp
            prefs[Keys.ANIMATION_SPEED] = updated.animationSpeed
            prefs[Keys.REDUCE_MOTION] = updated.reduceMotion
            prefs[Keys.HAPTICS_ENABLED] = updated.hapticsEnabled
        }
    }

    suspend fun resetAppearance() {
        context.sonoraDataStore.edit { prefs ->
            prefs.remove(Keys.THEME_MODE)
            prefs.remove(Keys.USE_DYNAMIC_COLOR)
            prefs.remove(Keys.SEED_PALETTE)
            prefs.remove(Keys.CORNER_SCALE)
            prefs.remove(Keys.BLUR_STRENGTH)
            prefs.remove(Keys.ANIMATION_SPEED)
            prefs.remove(Keys.REDUCE_MOTION)
            prefs.remove(Keys.HAPTICS_ENABLED)
        }
    }

    suspend fun updateScanSettings(transform: (ScanSettings) -> ScanSettings) {
        context.sonoraDataStore.edit { prefs ->
            val current = ScanSettings(
                includedFolders = prefs[Keys.INCLUDED_FOLDERS] ?: emptySet(),
                excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
                respectNoMedia = prefs[Keys.RESPECT_NOMEDIA] ?: true,
                minDurationSeconds = prefs[Keys.MIN_DURATION_SEC] ?: 15,
                minFileSizeKb = prefs[Keys.MIN_FILE_SIZE_KB] ?: 64,
                lastScanEpochMs = prefs[Keys.LAST_SCAN_MS] ?: 0L
            )
            val updated = transform(current)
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
            val current = AudioPreferences(
                gaplessEnabled = prefs[Keys.GAPLESS] ?: true,
                crossfadeMs = prefs[Keys.CROSSFADE_MS] ?: 0,
                replayGainMode = prefs[Keys.REPLAYGAIN_MODE] ?: "smart",
                resamplerQuality = prefs[Keys.RESAMPLER_QUALITY] ?: "high",
                usbBitPerfectEnabled = prefs[Keys.USB_BIT_PERFECT] ?: false
            )
            val updated = transform(current)
            prefs[Keys.GAPLESS] = updated.gaplessEnabled
            prefs[Keys.CROSSFADE_MS] = updated.crossfadeMs
            prefs[Keys.REPLAYGAIN_MODE] = updated.replayGainMode
            prefs[Keys.RESAMPLER_QUALITY] = updated.resamplerQuality
            prefs[Keys.USB_BIT_PERFECT] = updated.usbBitPerfectEnabled
        }
    }

    suspend fun resetAudioPreferences() {
        context.sonoraDataStore.edit { prefs ->
            prefs.remove(Keys.GAPLESS)
            prefs.remove(Keys.CROSSFADE_MS)
            prefs.remove(Keys.REPLAYGAIN_MODE)
            prefs.remove(Keys.RESAMPLER_QUALITY)
            prefs.remove(Keys.USB_BIT_PERFECT)
        }
    }

    suspend fun setLibraryViewMode(mode: String) {
        context.sonoraDataStore.edit { it[Keys.LIBRARY_VIEW_MODE] = mode }
    }

    suspend fun setLibrarySortField(field: String) {
        context.sonoraDataStore.edit { it[Keys.LIBRARY_SORT_FIELD] = field }
    }
}
