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
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SortListKeys
import com.example.core.library.tags.MultiValueConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sonoraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "sonora_settings"
)

enum class MusicSourceMode(val id: String, val label: String) {
    ALL_DEVICE_MUSIC("all_device_music", "Scan all device music"),
    SELECTED_FOLDERS("selected_folders", "Select folders");

    companion object {
        fun fromId(id: String?): MusicSourceMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: ALL_DEVICE_MUSIC
    }
}

enum class FolderFilterMode(val id: String, val label: String) {
    INCLUSIVE("inclusive", "Include selected folders"),
    EXCLUSIVE("exclusive", "Exclude selected folders");

    companion object {
        fun fromId(id: String?): FolderFilterMode =
            entries.firstOrNull { it.id == id } ?: EXCLUSIVE
    }
}

enum class HeadphoneBehavior(val id: String, val label: String) {
    PAUSE_ON_UNPLUG("pause_on_unplug", "Pause when unplugged"),
    IGNORE("ignore", "Keep playing");

    companion object {
        fun fromId(id: String?): HeadphoneBehavior =
            entries.firstOrNull { it.id == id } ?: PAUSE_ON_UNPLUG
    }
}

/**
 * Navigation tabs displayed inside the floating bottom bar.
 */
enum class NavTab(val id: String, val label: String) {
    HOME("HOME", "Home"),
    SONGS("SONGS", "Songs"),
    ALBUMS("ALBUMS", "Albums"),
    ARTISTS("ARTISTS", "Artists"),
    PLAYLISTS("PLAYLISTS", "Playlists"),
    LIKED("LIKED", "Liked"),
    GENRES("GENRES", "Genres"),
    FOLDERS("FOLDERS", "Folders");

    companion object {
        val DEFAULT_ORDER: List<NavTab> = listOf(
            HOME, SONGS, ALBUMS, ARTISTS, PLAYLISTS, LIKED, GENRES, FOLDERS
        )
        val DEFAULT_VISIBLE: Set<String> = setOf(
            HOME.id, SONGS.id, ALBUMS.id, PLAYLISTS.id
        )

        fun fromId(id: String): NavTab? = entries.firstOrNull { it.id.equals(id, ignoreCase = true) }

        fun parseOrder(raw: String?): List<NavTab> {
            val parsed = raw.orEmpty()
                .split(",")
                .mapNotNull { fromId(it.trim()) }
                .distinct()
            val missing = DEFAULT_ORDER.filterNot { it in parsed }
            return (parsed + missing).ifEmpty { DEFAULT_ORDER }
        }

        fun normalizeVisible(visible: Set<String>): Set<String> {
            val valid = visible.mapNotNull { fromId(it)?.id }.toSet()
            return if (valid.size >= 2) valid else DEFAULT_VISIBLE
        }
    }
}

data class ScanSettings(
    val musicSourceMode: MusicSourceMode = MusicSourceMode.ALL_DEVICE_MUSIC,
    val folderMode: FolderFilterMode = FolderFilterMode.EXCLUSIVE,
    val selectedFolders: Set<String> = emptySet(),
    val includedFolders: Set<String> = emptySet(),
    val excludedFolders: Set<String> = emptySet(),
    val hideRecordings: Boolean = true,
    val hideShortClips: Boolean = true,
    val respectNoMedia: Boolean = true,
    val minDurationSeconds: Int = 15,
    val minFileSizeKb: Int = 64,
    val lastScanEpochMs: Long = 0L
) {
    fun effectiveIncludedFolders(): Set<String> = when {
        musicSourceMode == MusicSourceMode.SELECTED_FOLDERS -> selectedFolders
        folderMode == FolderFilterMode.INCLUSIVE -> selectedFolders
        else -> emptySet()
    }

    fun effectiveExcludedFolders(): Set<String> = when {
        musicSourceMode == MusicSourceMode.ALL_DEVICE_MUSIC -> emptySet()
        musicSourceMode == MusicSourceMode.SELECTED_FOLDERS -> emptySet()
        else -> emptySet()
    }

    /**
     * Strict folder filter check shared between scanner diff and live playback queue pruning.
     * - [MusicSourceMode.ALL_DEVICE_MUSIC]: ALWAYS allows every audio folder on the device.
     * - [MusicSourceMode.SELECTED_FOLDERS]: canonicalizes both relative ("Music/SongRadar")
     *   and absolute ("/storage/emulated/0/Music/SongRadar", "/sdcard/Music/SongRadar/") paths
     *   so MediaStore and direct filesystem scans always match cleanly, including subfolders.
     *   Returns false when 0 folders are ticked (never falls back to scanning all).
     */
    fun isFolderPathAllowed(folderOrFilePath: String): Boolean {
        if (musicSourceMode == MusicSourceMode.ALL_DEVICE_MUSIC) return true
        if (selectedFolders.isEmpty()) return false
        val norm = canonicalRelativePath(folderOrFilePath)
        if (norm.isEmpty()) return false
        return selectedFolders.any { inc ->
            val incNorm = canonicalRelativePath(inc)
            incNorm.isNotEmpty() && (norm == incNorm || norm.startsWith("$incNorm/"))
        }
    }

    companion object {
        /**
         * Converts any Android storage path (`/storage/emulated/0/Music/Rock/`, `/sdcard/Music/Rock`,
         * `Music\Rock\`) into a canonical lowercase relative path (`music/rock`) for rock-solid matching.
         */
        fun canonicalRelativePath(raw: String): String {
            var p = raw.trim().replace('\\', '/')
            while (p.contains("//")) p = p.replace("//", "/")
            p = p.trimEnd('/')
            val lower = p.lowercase()
            val stripped = when {
                lower.startsWith("/storage/emulated/0/") -> p.substring("/storage/emulated/0/".length)
                lower == "/storage/emulated/0" -> ""
                lower.startsWith("/storage/emulated/legacy/") -> p.substring("/storage/emulated/legacy/".length)
                lower.startsWith("/sdcard/") -> p.substring("/sdcard/".length)
                lower == "/sdcard" -> ""
                lower.startsWith("/mnt/sdcard/") -> p.substring("/mnt/sdcard/".length)
                lower.startsWith("/storage/") -> {
                    val after = p.removePrefix("/storage/")
                    val slash = after.indexOf('/')
                    if (slash >= 0) after.substring(slash + 1) else ""
                }
                else -> p.trimStart('/')
            }
            return stripped.trim('/').lowercase()
        }

        /**
         * Display-friendly relative path preserving original casing (e.g. `Music/SongRadar`).
         */
        fun displayRelativePath(raw: String): String {
            var p = raw.trim().replace('\\', '/')
            while (p.contains("//")) p = p.replace("//", "/")
            p = p.trimEnd('/')
            val lower = p.lowercase()
            val stripped = when {
                lower.startsWith("/storage/emulated/0/") -> p.substring("/storage/emulated/0/".length)
                lower == "/storage/emulated/0" -> ""
                lower.startsWith("/storage/emulated/legacy/") -> p.substring("/storage/emulated/legacy/".length)
                lower.startsWith("/sdcard/") -> p.substring("/sdcard/".length)
                lower == "/sdcard" -> ""
                lower.startsWith("/mnt/sdcard/") -> p.substring("/mnt/sdcard/".length)
                lower.startsWith("/storage/") -> {
                    val after = p.removePrefix("/storage/")
                    val slash = after.indexOf('/')
                    if (slash >= 0) after.substring(slash + 1) else ""
                }
                else -> p.trimStart('/')
            }
            return stripped.trim('/').ifBlank { "Internal storage" }
        }
    }
}

data class AudioPreferences(
    val gaplessEnabled: Boolean = true,
    val resumeOnRestart: Boolean = true,
    val headphoneBehavior: HeadphoneBehavior = HeadphoneBehavior.PAUSE_ON_UNPLUG,
    val crossfadeMs: Int = 0,
    val crossfadeCurve: String = "equal_power",
    val replayGainMode: String = "smart",
    val resamplerQuality: String = "high",
    val ditherEnabled: Boolean = false,
    val ditherBits: Int = 16,
    val usbBitPerfectEnabled: Boolean = false,
    val speed: Float = 1.0f,
    val pitchSemitones: Float = 0.0f,
    val linkSpeedAndPitch: Boolean = false,
    val dspStateJson: String = "",
    val transitionMode: String = "gapless", // "gapless", "crossfade", "dj_filter", "fade_only"
    val fadeOnPlayPauseSeek: Boolean = true,
    val fadeDurationMs: Int = 350,
    val sleepFadeSec: Int = 15,
    val listenThresholdMode: String = "either", // "either", "seconds", "percent"
    val listenThresholdSeconds: Int = 30,
    val listenThresholdPercent: Int = 50
)

data class CompanionPreferences(
    val privateSession: Boolean = false,
    val onlineLookupEnabled: Boolean = false,
    val lyricsOnlineEnabled: Boolean = false,
    val scrobbleEnabled: Boolean = false,
    val scrobbleService: String = "listenbrainz",
    val scrobbleEndpoint: String = "",
    val libraryTabOrder: String = NavTab.DEFAULT_ORDER.joinToString(",") { it.id },
    val hiddenLibraryTabs: Set<String> = emptySet(),
    val sortByTab: Map<String, String> = emptyMap(),
    val lectureModeEnabled: Boolean = false,
    val autoMixEnabled: Boolean = false
)

data class SonoraSettings(
    val onboardingCompleted: Boolean = false,
    val advancedMode: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val particlesEnabled: Boolean = true,
    val tabOrder: List<NavTab> = NavTab.DEFAULT_ORDER,
    val visibleTabs: Set<String> = NavTab.DEFAULT_VISIBLE,
    val sortByList: Map<String, ListSortOption> = emptyMap(),
    val themeConfig: ThemeConfig = ThemeConfig(),
    val multiValueConfig: MultiValueConfig = MultiValueConfig(),
    val perOutputDspProfilesJson: String = "",
    val lyricsFolderTreeUri: String = "",
    val backupFolderTreeUri: String = "",
    val autoBackupEnabled: Boolean = false,
    val lastBackupMs: Long = 0L,
    val homeTabId: String = NavTab.HOME.id,
    val preferLrcOverEmbedded: Boolean = true,
    val preferSyncedLyrics: Boolean = true,
    val playlistOrderIds: List<Long> = emptyList(),
    val playlistCoverUris: Map<Long, String> = emptyMap(),
    val playlistReorderUnlocked: Boolean = false,
    val hasSeenTour: Boolean = false,
    val scanSettings: ScanSettings = ScanSettings(),
    val audioPreferences: AudioPreferences = AudioPreferences(),
    val companion: CompanionPreferences = CompanionPreferences(),
    val libraryViewMode: String = "list",
    val librarySortField: String = "title"
) {
    fun effectiveHomeTab(): NavTab {
        val visible = visibleOrderedTabs()
        return visible.firstOrNull { it.id.equals(homeTabId, ignoreCase = true) } ?: visible.first()
    }
    fun sortOptionFor(listKey: String): ListSortOption =
        sortByList[listKey] ?: SortListKeys.defaultOptionFor(listKey)

    fun visibleOrderedTabs(): List<NavTab> {
        val visible = tabOrder.filter { it.id in visibleTabs }
        return if (visible.size >= 2) visible else NavTab.DEFAULT_ORDER.filter { it.id in NavTab.DEFAULT_VISIBLE }
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_CONFIG_JSON = stringPreferencesKey("theme_config_json")
        val MULTI_VALUE_JSON = stringPreferencesKey("multi_value_config_json")
        val PER_OUTPUT_DSP_JSON = stringPreferencesKey("per_output_dsp_profiles_json")
        val LYRICS_FOLDER_URI = stringPreferencesKey("lyrics_folder_tree_uri")
        val BACKUP_FOLDER_URI = stringPreferencesKey("backup_folder_tree_uri")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val LAST_BACKUP_MS = longPreferencesKey("last_backup_ms")
        val PARTICLES_ENABLED = booleanPreferencesKey("particles_enabled")

        // Phase 5 Navigation tabs
        val NAV_TAB_ORDER = stringPreferencesKey("nav_tab_order")
        val NAV_VISIBLE_TABS = stringSetPreferencesKey("nav_visible_tabs")
        val HOME_TAB_ID = stringPreferencesKey("home_tab_id")
        val PREFER_LRC_OVER_EMBEDDED = booleanPreferencesKey("prefer_lrc_over_embedded")
        val PREFER_SYNCED_LYRICS = booleanPreferencesKey("prefer_synced_lyrics")
        val PLAYLIST_ORDER_IDS = stringPreferencesKey("playlist_order_ids")
        val PLAYLIST_COVER_URIS = stringPreferencesKey("playlist_cover_uris")
        val PLAYLIST_REORDER_UNLOCKED = booleanPreferencesKey("playlist_reorder_unlocked")
        val HAS_SEEN_TOUR = booleanPreferencesKey("has_seen_tour")

        // Phase 7 Per-list sorting ("listKey=field:asc;listKey2=field:desc")
        val SORT_BY_LIST = stringPreferencesKey("sort_by_list")

        // Phase 8 Folder & library filter settings
        val MUSIC_SOURCE_MODE = stringPreferencesKey("music_source_mode")
        val FOLDER_MODE = stringPreferencesKey("folder_mode")
        val SELECTED_FOLDERS = stringSetPreferencesKey("selected_folders")
        val INCLUDED_FOLDERS = stringSetPreferencesKey("included_folders")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val HIDE_RECORDINGS = booleanPreferencesKey("hide_recordings")
        val HIDE_SHORT_CLIPS = booleanPreferencesKey("hide_short_clips")
        val RESPECT_NOMEDIA = booleanPreferencesKey("respect_nomedia")
        val MIN_DURATION_SEC = intPreferencesKey("min_duration_sec")
        val MIN_FILE_SIZE_KB = intPreferencesKey("min_file_size_kb")
        val LAST_SCAN_MS = longPreferencesKey("last_scan_ms")

        // Playback preferences
        val GAPLESS = booleanPreferencesKey("audio_gapless")
        val RESUME_ON_RESTART = booleanPreferencesKey("audio_resume_on_restart")
        val HEADPHONE_BEHAVIOR = stringPreferencesKey("audio_headphone_behavior")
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
        val TRANSITION_MODE = stringPreferencesKey("audio_transition_mode")
        val FADE_ON_PLAY_PAUSE_SEEK = booleanPreferencesKey("audio_fade_on_play_pause_seek")
        val FADE_DURATION_MS = intPreferencesKey("audio_fade_duration_ms")
        val SLEEP_FADE_SEC = intPreferencesKey("audio_sleep_fade_sec")
        val LISTEN_THRESHOLD_MODE = stringPreferencesKey("listen_threshold_mode")
        val LISTEN_THRESHOLD_SECONDS = intPreferencesKey("listen_threshold_seconds")
        val LISTEN_THRESHOLD_PERCENT = intPreferencesKey("listen_threshold_percent")

        // Legacy view keys preserved for seamless upgrades
        val LIBRARY_VIEW_MODE = stringPreferencesKey("library_view_mode")
        val LIBRARY_SORT_FIELD = stringPreferencesKey("library_sort_field")
        val SORT_BY_TAB = stringPreferencesKey("sort_by_tab")
        val PRIVATE_SESSION = booleanPreferencesKey("private_session")
        val SCROBBLE_ENABLED = booleanPreferencesKey("scrobble_enabled")
        val SCROBBLE_SERVICE = stringPreferencesKey("scrobble_service")
        val SCROBBLE_ENDPOINT = stringPreferencesKey("scrobble_endpoint")
        val LECTURE_MODE = booleanPreferencesKey("lecture_mode")
        val AUTO_MIX = booleanPreferencesKey("auto_mix")
    }

    val settingsFlow: Flow<SonoraSettings> = context.sonoraDataStore.data.map { prefs ->
        val themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE])
        val particles = prefs[Keys.PARTICLES_ENABLED] ?: true
        val tabOrder = NavTab.parseOrder(prefs[Keys.NAV_TAB_ORDER])
        val visibleTabs = NavTab.normalizeVisible(prefs[Keys.NAV_VISIBLE_TABS] ?: NavTab.DEFAULT_VISIBLE)
        val sortByList = decodeSortMap(prefs[Keys.SORT_BY_LIST])

        val rawThemeJson = prefs[Keys.THEME_CONFIG_JSON]
        val themeConfig = if (!rawThemeJson.isNullOrBlank()) {
            ThemeConfig.fromJson(rawThemeJson).copy(themeMode = themeMode, particlesEnabled = particles)
        } else {
            ThemeConfig(themeMode = themeMode, particlesEnabled = particles)
        }
        val multiValue = MultiValueConfig.fromJson(prefs[Keys.MULTI_VALUE_JSON])

        SonoraSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            advancedMode = false,
            themeMode = themeMode,
            particlesEnabled = particles,
            tabOrder = tabOrder,
            visibleTabs = visibleTabs,
            sortByList = sortByList,
            themeConfig = themeConfig,
            multiValueConfig = multiValue,
            perOutputDspProfilesJson = prefs[Keys.PER_OUTPUT_DSP_JSON] ?: "",
            lyricsFolderTreeUri = prefs[Keys.LYRICS_FOLDER_URI] ?: "",
            backupFolderTreeUri = prefs[Keys.BACKUP_FOLDER_URI] ?: "",
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            lastBackupMs = prefs[Keys.LAST_BACKUP_MS] ?: 0L,
            homeTabId = prefs[Keys.HOME_TAB_ID] ?: NavTab.HOME.id,
            preferLrcOverEmbedded = prefs[Keys.PREFER_LRC_OVER_EMBEDDED] ?: true,
            preferSyncedLyrics = prefs[Keys.PREFER_SYNCED_LYRICS] ?: true,
            playlistOrderIds = decodeLongList(prefs[Keys.PLAYLIST_ORDER_IDS]),
            playlistCoverUris = decodePlaylistCoverMap(prefs[Keys.PLAYLIST_COVER_URIS]),
            playlistReorderUnlocked = prefs[Keys.PLAYLIST_REORDER_UNLOCKED] ?: false,
            hasSeenTour = prefs[Keys.HAS_SEEN_TOUR] ?: false,
            scanSettings = readScanSettings(prefs),
            audioPreferences = readAudioPreferences(prefs),
            companion = readCompanionPreferences(prefs),
            libraryViewMode = prefs[Keys.LIBRARY_VIEW_MODE] ?: "list",
            librarySortField = prefs[Keys.LIBRARY_SORT_FIELD] ?: "title"
        )
    }

    private fun readScanSettings(prefs: Preferences): ScanSettings {
        val legacyIncluded = prefs[Keys.INCLUDED_FOLDERS] ?: emptySet()
        val legacyExcluded = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet()
        val rawMode = prefs[Keys.FOLDER_MODE]
        val mode = if (rawMode != null) {
            FolderFilterMode.fromId(rawMode)
        } else if (legacyIncluded.isNotEmpty()) {
            FolderFilterMode.INCLUSIVE
        } else {
            FolderFilterMode.EXCLUSIVE
        }
        val selected = prefs[Keys.SELECTED_FOLDERS]
            ?: if (mode == FolderFilterMode.INCLUSIVE) legacyIncluded else legacyExcluded

        return ScanSettings(
            musicSourceMode = MusicSourceMode.fromId(prefs[Keys.MUSIC_SOURCE_MODE]),
            folderMode = mode,
            selectedFolders = selected,
            includedFolders = if (mode == FolderFilterMode.INCLUSIVE) selected else emptySet(),
            excludedFolders = if (mode == FolderFilterMode.EXCLUSIVE) selected else emptySet(),
            hideRecordings = prefs[Keys.HIDE_RECORDINGS] ?: true,
            hideShortClips = prefs[Keys.HIDE_SHORT_CLIPS] ?: true,
            respectNoMedia = prefs[Keys.RESPECT_NOMEDIA] ?: true,
            minDurationSeconds = prefs[Keys.MIN_DURATION_SEC] ?: 15,
            minFileSizeKb = prefs[Keys.MIN_FILE_SIZE_KB] ?: 64,
            lastScanEpochMs = prefs[Keys.LAST_SCAN_MS] ?: 0L
        )
    }

    private fun readAudioPreferences(prefs: Preferences): AudioPreferences = AudioPreferences(
        gaplessEnabled = prefs[Keys.GAPLESS] ?: true,
        resumeOnRestart = prefs[Keys.RESUME_ON_RESTART] ?: true,
        headphoneBehavior = HeadphoneBehavior.fromId(prefs[Keys.HEADPHONE_BEHAVIOR]),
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
        dspStateJson = prefs[Keys.DSP_STATE_JSON] ?: "",
        transitionMode = prefs[Keys.TRANSITION_MODE] ?: if ((prefs[Keys.CROSSFADE_MS] ?: 0) > 0) "crossfade" else "gapless",
        fadeOnPlayPauseSeek = prefs[Keys.FADE_ON_PLAY_PAUSE_SEEK] ?: true,
        fadeDurationMs = (prefs[Keys.FADE_DURATION_MS] ?: 350).coerceIn(100, 2000),
        sleepFadeSec = (prefs[Keys.SLEEP_FADE_SEC] ?: 15).coerceIn(5, 60),
        listenThresholdMode = prefs[Keys.LISTEN_THRESHOLD_MODE] ?: "either",
        listenThresholdSeconds = (prefs[Keys.LISTEN_THRESHOLD_SECONDS] ?: 30).coerceIn(5, 300),
        listenThresholdPercent = (prefs[Keys.LISTEN_THRESHOLD_PERCENT] ?: 50).coerceIn(10, 100)
    )

    private fun readCompanionPreferences(prefs: Preferences): CompanionPreferences = CompanionPreferences(
        privateSession = prefs[Keys.PRIVATE_SESSION] ?: false,
        scrobbleEnabled = prefs[Keys.SCROBBLE_ENABLED] ?: false,
        scrobbleService = prefs[Keys.SCROBBLE_SERVICE] ?: "listenbrainz",
        scrobbleEndpoint = prefs[Keys.SCROBBLE_ENDPOINT] ?: "",
        sortByTab = emptyMap(),
        lectureModeEnabled = prefs[Keys.LECTURE_MODE] ?: false,
        autoMixEnabled = prefs[Keys.AUTO_MIX] ?: false
    )

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.sonoraDataStore.edit { it[Keys.ONBOARDING_DONE] = completed }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.sonoraDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }

    suspend fun setParticlesEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { it[Keys.PARTICLES_ENABLED] = enabled }
    }

    suspend fun saveNavTabs(order: List<NavTab>, visibleIds: Set<String>) {
        val cleanVisible = NavTab.normalizeVisible(visibleIds)
        val cleanOrder = (order.distinct() + NavTab.DEFAULT_ORDER.filterNot { it in order })
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.NAV_TAB_ORDER] = cleanOrder.joinToString(",") { it.id }
            prefs[Keys.NAV_VISIBLE_TABS] = cleanVisible
            val curHome = prefs[Keys.HOME_TAB_ID] ?: NavTab.HOME.id
            if (curHome !in cleanVisible) {
                prefs[Keys.HOME_TAB_ID] = cleanOrder.firstOrNull { it.id in cleanVisible }?.id ?: NavTab.HOME.id
            }
        }
    }

    suspend fun setHomeTabId(tabId: String) {
        val valid = NavTab.fromId(tabId)?.id ?: return
        context.sonoraDataStore.edit { prefs ->
            val visible = NavTab.normalizeVisible(prefs[Keys.NAV_VISIBLE_TABS] ?: NavTab.DEFAULT_VISIBLE)
            if (valid in visible) {
                prefs[Keys.HOME_TAB_ID] = valid
            }
        }
    }

    suspend fun setPreferLrcOverEmbedded(preferLrc: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.PREFER_LRC_OVER_EMBEDDED] = preferLrc
        }
    }

    suspend fun setPreferSyncedLyrics(preferSynced: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.PREFER_SYNCED_LYRICS] = preferSynced
        }
    }

    suspend fun setPlaylistOrderIds(ids: List<Long>) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.PLAYLIST_ORDER_IDS] = ids.distinct().joinToString(",")
        }
    }

    suspend fun setPlaylistCoverUri(playlistId: Long, uri: String?) {
        context.sonoraDataStore.edit { prefs ->
            val map = decodePlaylistCoverMap(prefs[Keys.PLAYLIST_COVER_URIS]).toMutableMap()
            if (uri.isNullOrBlank()) map.remove(playlistId) else map[playlistId] = uri
            prefs[Keys.PLAYLIST_COVER_URIS] = encodePlaylistCoverMap(map)
        }
    }

    suspend fun setPlaylistReorderUnlocked(unlocked: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.PLAYLIST_REORDER_UNLOCKED] = unlocked
        }
    }

    suspend fun setHasSeenTour(seen: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_TOUR] = seen
        }
    }

    suspend fun setSortForList(listKey: String, option: ListSortOption) {
        context.sonoraDataStore.edit { prefs ->
            val current = decodeSortMap(prefs[Keys.SORT_BY_LIST]).toMutableMap()
            current[listKey] = option
            prefs[Keys.SORT_BY_LIST] = encodeSortMap(current)
        }
    }

    suspend fun updateScanSettings(transform: (ScanSettings) -> ScanSettings) {
        context.sonoraDataStore.edit { prefs ->
            val updated = transform(readScanSettings(prefs))
            prefs[Keys.MUSIC_SOURCE_MODE] = updated.musicSourceMode.id
            prefs[Keys.FOLDER_MODE] = updated.folderMode.id
            prefs[Keys.SELECTED_FOLDERS] = updated.selectedFolders
            prefs[Keys.INCLUDED_FOLDERS] = updated.effectiveIncludedFolders()
            prefs[Keys.EXCLUDED_FOLDERS] = updated.effectiveExcludedFolders()
            prefs[Keys.HIDE_RECORDINGS] = updated.hideRecordings
            prefs[Keys.HIDE_SHORT_CLIPS] = updated.hideShortClips
            prefs[Keys.RESPECT_NOMEDIA] = updated.respectNoMedia
            prefs[Keys.MIN_DURATION_SEC] = updated.minDurationSeconds
            prefs[Keys.MIN_FILE_SIZE_KB] = updated.minFileSizeKb
            prefs[Keys.LAST_SCAN_MS] = updated.lastScanEpochMs
        }
    }

    suspend fun updateAudioPreferences(transform: (AudioPreferences) -> AudioPreferences) {
        context.sonoraDataStore.edit { prefs ->
            val updated = transform(readAudioPreferences(prefs))
            prefs[Keys.GAPLESS] = updated.gaplessEnabled
            prefs[Keys.RESUME_ON_RESTART] = updated.resumeOnRestart
            prefs[Keys.HEADPHONE_BEHAVIOR] = updated.headphoneBehavior.id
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
            prefs[Keys.TRANSITION_MODE] = updated.transitionMode
            prefs[Keys.FADE_ON_PLAY_PAUSE_SEEK] = updated.fadeOnPlayPauseSeek
            prefs[Keys.FADE_DURATION_MS] = updated.fadeDurationMs.coerceIn(100, 2000)
            prefs[Keys.SLEEP_FADE_SEC] = updated.sleepFadeSec.coerceIn(5, 60)
            prefs[Keys.LISTEN_THRESHOLD_MODE] = updated.listenThresholdMode
            prefs[Keys.LISTEN_THRESHOLD_SECONDS] = updated.listenThresholdSeconds.coerceIn(5, 300)
            prefs[Keys.LISTEN_THRESHOLD_PERCENT] = updated.listenThresholdPercent.coerceIn(10, 100)
        }
    }

    suspend fun updateThemeConfig(transform: (ThemeConfig) -> ThemeConfig) {
        context.sonoraDataStore.edit { prefs ->
            val raw = prefs[Keys.THEME_CONFIG_JSON]
            val current = if (!raw.isNullOrBlank()) {
                ThemeConfig.fromJson(raw).copy(
                    themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
                    particlesEnabled = prefs[Keys.PARTICLES_ENABLED] ?: true
                )
            } else {
                ThemeConfig(
                    themeMode = ThemeMode.fromId(prefs[Keys.THEME_MODE]),
                    particlesEnabled = prefs[Keys.PARTICLES_ENABLED] ?: true
                )
            }
            val updated = transform(current)
            prefs[Keys.THEME_MODE] = updated.themeMode.id
            prefs[Keys.PARTICLES_ENABLED] = updated.particlesEnabled
            prefs[Keys.THEME_CONFIG_JSON] = updated.toJson()
        }
    }

    suspend fun updateMultiValueConfig(transform: (MultiValueConfig) -> MultiValueConfig) {
        context.sonoraDataStore.edit { prefs ->
            val current = MultiValueConfig.fromJson(prefs[Keys.MULTI_VALUE_JSON])
            prefs[Keys.MULTI_VALUE_JSON] = transform(current).toJson()
        }
    }

    suspend fun setPerOutputDspProfilesJson(json: String) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.PER_OUTPUT_DSP_JSON] = json
        }
    }

    suspend fun setLyricsFolderTreeUri(uri: String) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.LYRICS_FOLDER_URI] = uri
        }
    }

    suspend fun setBackupFolderTreeUri(uri: String) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.BACKUP_FOLDER_URI] = uri
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.AUTO_BACKUP_ENABLED] = enabled
        }
    }

    suspend fun setLastBackupMs(epochMs: Long) {
        context.sonoraDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_MS] = epochMs
        }
    }

    suspend fun updateCompanion(transform: (CompanionPreferences) -> CompanionPreferences) {
        context.sonoraDataStore.edit { prefs ->
            val updated = transform(readCompanionPreferences(prefs))
            prefs[Keys.PRIVATE_SESSION] = updated.privateSession
            prefs[Keys.SCROBBLE_ENABLED] = updated.scrobbleEnabled
            prefs[Keys.SCROBBLE_SERVICE] = updated.scrobbleService
            prefs[Keys.SCROBBLE_ENDPOINT] = updated.scrobbleEndpoint
            prefs[Keys.LECTURE_MODE] = updated.lectureModeEnabled
            prefs[Keys.AUTO_MIX] = updated.autoMixEnabled
        }
    }

    suspend fun resetScanSettings() {
        context.sonoraDataStore.edit { prefs ->
            listOf(
                Keys.FOLDER_MODE, Keys.SELECTED_FOLDERS, Keys.INCLUDED_FOLDERS,
                Keys.EXCLUDED_FOLDERS, Keys.HIDE_RECORDINGS, Keys.HIDE_SHORT_CLIPS,
                Keys.RESPECT_NOMEDIA, Keys.MIN_DURATION_SEC, Keys.MIN_FILE_SIZE_KB
            ).forEach { prefs.remove(it) }
        }
    }

    companion object {
        internal fun encodeSortMap(map: Map<String, ListSortOption>): String =
            map.entries.joinToString(";") { (k, v) -> "$k=${v.encode()}" }

        internal fun decodeSortMap(raw: String?): Map<String, ListSortOption> {
            if (raw.isNullOrBlank()) return emptyMap()
            return raw.split(";")
                .mapNotNull { entry ->
                    val idx = entry.indexOf('=')
                    if (idx <= 0 || idx >= entry.lastIndex) return@mapNotNull null
                    val key = entry.substring(0, idx)
                    val value = entry.substring(idx + 1)
                    key to ListSortOption.decode(value, SortListKeys.defaultOptionFor(key))
                }
                .toMap()
        }

        internal fun decodeLongList(raw: String?): List<Long> =
            raw.orEmpty().split(",").mapNotNull { it.trim().toLongOrNull() }.distinct()

        internal fun encodePlaylistCoverMap(map: Map<Long, String>): String =
            map.entries.joinToString("\n") { (id, uri) -> "$id\t$uri" }

        internal fun decodePlaylistCoverMap(raw: String?): Map<Long, String> {
            if (raw.isNullOrBlank()) return emptyMap()
            return raw.lineSequence()
                .mapNotNull { line ->
                    val tab = line.indexOf('\t')
                    if (tab <= 0 || tab >= line.lastIndex) return@mapNotNull null
                    val id = line.substring(0, tab).toLongOrNull() ?: return@mapNotNull null
                    val uri = line.substring(tab + 1).takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    id to uri
                }
                .toMap()
        }
    }
}
