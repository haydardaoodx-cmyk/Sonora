package com.example.feature.more

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FontDownload
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LinearScale
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.crash.SonoraCrashHandler
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.prefs.AudioPreferences
import com.example.core.library.data.prefs.HeadphoneBehavior
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.tags.MultiValueConfig
import java.text.DateFormat
import java.util.Date

/**
 * Clean Phase 10 Settings screen containing ONLY working options in M3 Expressive segmented cards:
 * Appearance, Library, Playback, Tabs, and About (+ crash log shortcut if a crash occurred).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: SonoraSettings,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetParticlesEnabled: (Boolean) -> Unit,
    onSetHideRecordings: (Boolean) -> Unit,
    onSetHideShortClips: (Boolean) -> Unit,
    onSetGaplessEnabled: (Boolean) -> Unit,
    onSetResumeOnRestart: (Boolean) -> Unit,
    onSetHeadphoneBehavior: (HeadphoneBehavior) -> Unit,
    onRescanLibrary: () -> Unit,
    onOpenFolders: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    onOpenEditTabs: () -> Unit,
    onOpenAbout: () -> Unit,
    onBack: () -> Unit,
    onUpdateThemeConfig: ((ThemeConfig) -> ThemeConfig) -> Unit = {},
    onUpdateMultiValueConfig: (MultiValueConfig) -> Unit = {},
    backupStatusMessage: String? = null,
    onSelectBackupFolder: (String) -> Unit = {},
    onSetAutoBackupEnabled: (Boolean) -> Unit = {},
    onRunBackupNow: () -> Unit = {},
    onRestoreBackupUri: (Uri) -> Unit = {},
    onUpdateAudioPreferences: ((AudioPreferences) -> AudioPreferences) -> Unit = {},
    onSetPreferLrcOverEmbedded: (Boolean) -> Unit = {},
    onSetPreferSyncedLyrics: (Boolean) -> Unit = {},
    onReplayTour: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val hasCrashLog = remember { SonoraCrashHandler.readPendingCrashLog(context) != null }
    var showGlassSheet by remember { mutableStateOf(false) }
    var showColorsSheet by remember { mutableStateOf(false) }
    var showFontsSheet by remember { mutableStateOf(false) }
    var showShapesSheet by remember { mutableStateOf(false) }
    var showNowPlayingSheet by remember { mutableStateOf(false) }
    var showAmbientSheet by remember { mutableStateOf(false) }
    var showProgressBarsSheet by remember { mutableStateOf(false) }
    var showGesturesSheet by remember { mutableStateOf(false) }
    var showMultiValueSheet by remember { mutableStateOf(false) }

    val backupFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onSelectBackupFolder(uri.toString())
        }
    }

    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreBackupUri(uri)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Appearance Studio
                item(key = "sec_appearance") {
                    val tc = settings.themeConfig
                    SettingsSection(title = "Appearance") {
                        Surface(
                            shape = segmentedCardShape(0, 9, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Theme", style = MaterialTheme.typography.titleMedium)
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    val modes = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
                                    modes.forEachIndexed { idx, mode ->
                                        SegmentedButton(
                                            selected = settings.themeMode == mode,
                                            onClick = { onSetThemeMode(mode) },
                                            shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                                            label = { Text(mode.label) },
                                            modifier = Modifier.testTag("settings_theme_${mode.id}")
                                        )
                                    }
                                }
                            }
                        }
                        SettingsActionRow(
                            title = "Glass & blur",
                            subtitle = "${tc.glass.style.label} • ${tc.glass.radiusDp.toInt()}dp radius",
                            icon = Icons.Rounded.BlurOn,
                            index = 1,
                            count = 9,
                            onClick = { showGlassSheet = true },
                            testTag = "settings_glass_row"
                        )
                        SettingsActionRow(
                            title = "Colors, backgrounds & transitions",
                            subtitle = "${tc.paletteChoice.label} • ${tc.backgroundStyle.label} • ${tc.trackTransition.label}",
                            icon = Icons.Rounded.Palette,
                            index = 2,
                            count = 9,
                            onClick = { showColorsSheet = true },
                            testTag = "settings_colors_row"
                        )
                        SettingsActionRow(
                            title = "Fonts (10 collections)",
                            subtitle = "${tc.fontPreset.label} + Cairo Arabic",
                            icon = Icons.Rounded.FontDownload,
                            index = 3,
                            count = 9,
                            onClick = { showFontsSheet = true },
                            testTag = "settings_fonts_row"
                        )
                        SettingsActionRow(
                            title = "Element shapes",
                            subtitle = "${tc.shapes.preset.label} • 24 shapes · 10 mixed presets",
                            icon = Icons.Rounded.AutoAwesome,
                            index = 4,
                            count = 9,
                            onClick = { showShapesSheet = true },
                            testTag = "settings_shapes_row"
                        )
                        SettingsActionRow(
                            title = "Now Playing designs (10)",
                            subtitle = tc.nowPlayingDesign.label,
                            icon = Icons.Rounded.PlayCircle,
                            index = 5,
                            count = 9,
                            onClick = { showNowPlayingSheet = true },
                            testTag = "settings_np_design_row"
                        )
                        SettingsActionRow(
                            title = "Progress bar styles (${com.example.core.designsystem.ProgressBarStyleId.entries.size})",
                            subtitle = "${tc.progressBarStyle.label} • Applies to all Now Playing designs",
                            icon = Icons.Rounded.LinearScale,
                            index = 6,
                            count = 9,
                            onClick = { showProgressBarsSheet = true },
                            testTag = "settings_progress_bars_row"
                        )
                        SettingsActionRow(
                            title = "Gestures",
                            subtitle = "Tap: ${tc.gestures.singleTap.label} • Double: ${tc.gestures.doubleTap.label}",
                            icon = Icons.Rounded.TouchApp,
                            index = 7,
                            count = 9,
                            onClick = { showGesturesSheet = true },
                            testTag = "settings_gestures_row"
                        )
                        SettingsActionRow(
                            title = "Ambient effects (14)",
                            subtitle = if (settings.particlesEnabled) {
                                "${tc.ambientEffect.label} • ${(tc.ambientDensity * 100).toInt()}% density • ${"%.1f".format(tc.ambientSpeed)}×"
                            } else "Off • Tap to preview & enable",
                            icon = Icons.Rounded.AutoAwesome,
                            index = 8,
                            count = 9,
                            onClick = { showAmbientSheet = true },
                            testTag = "settings_ambient_effects_row"
                        )
                    }
                }

                // Library
                item(key = "sec_library") {
                    SettingsSection(title = "Library") {
                        SettingsActionRow(
                            title = "Folders & filters",
                            subtitle = "${settings.scanSettings.folderMode.label} • ${settings.scanSettings.selectedFolders.size} selected",
                            icon = Icons.Rounded.Folder,
                            index = 0,
                            count = 6,
                            onClick = onOpenFolders,
                            testTag = "settings_folders_row"
                        )
                        SettingsActionRow(
                            title = "Multi-value splitting",
                            subtitle = if (settings.multiValueConfig.enabled) "${settings.multiValueConfig.separators.size} separators • ${settings.multiValueConfig.exceptions.size} exceptions" else "Disabled",
                            icon = Icons.Rounded.Tune,
                            index = 1,
                            count = 6,
                            onClick = { showMultiValueSheet = true },
                            testTag = "settings_multivalue_row"
                        )
                        SettingsSwitchRow(
                            title = "Hide recordings & voice notes",
                            subtitle = "Skip call logs and voice recorder folders",
                            checked = settings.scanSettings.hideRecordings,
                            onCheckedChange = onSetHideRecordings,
                            index = 2,
                            count = 6
                        )
                        SettingsSwitchRow(
                            title = "Hide short clips",
                            subtitle = "Ignore clips shorter than ${settings.scanSettings.minDurationSeconds}s",
                            checked = settings.scanSettings.hideShortClips,
                            onCheckedChange = onSetHideShortClips,
                            index = 3,
                            count = 7
                        )
                        Surface(
                            shape = segmentedCardShape(4, 7, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Preferred lyrics source", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Choose which source opens first when both .lrc files and embedded tags exist.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    SegmentedButton(
                                        selected = settings.preferLrcOverEmbedded,
                                        onClick = { onSetPreferLrcOverEmbedded(true) },
                                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                                        label = { Text(".lrc files") },
                                        modifier = Modifier.testTag("settings_lyrics_prefer_lrc")
                                    )
                                    SegmentedButton(
                                        selected = !settings.preferLrcOverEmbedded,
                                        onClick = { onSetPreferLrcOverEmbedded(false) },
                                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                                        label = { Text("Embedded tags") },
                                        modifier = Modifier.testTag("settings_lyrics_prefer_embedded")
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = segmentedCardShape(5, 7, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Preferred lyrics style", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Automatically falls back to the other style if unavailable.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    SegmentedButton(
                                        selected = settings.preferSyncedLyrics,
                                        onClick = { onSetPreferSyncedLyrics(true) },
                                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                                        label = { Text("Synced") },
                                        modifier = Modifier.testTag("settings_lyrics_style_synced")
                                    )
                                    SegmentedButton(
                                        selected = !settings.preferSyncedLyrics,
                                        onClick = { onSetPreferSyncedLyrics(false) },
                                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                                        label = { Text("Normal") },
                                        modifier = Modifier.testTag("settings_lyrics_style_normal")
                                    )
                                }
                            }
                        }
                        SettingsActionRow(
                            title = "Rescan library",
                            subtitle = "Check device storage for added or removed tracks",
                            icon = Icons.Rounded.Refresh,
                            index = 6,
                            count = 7,
                            onClick = onRescanLibrary,
                            testTag = "settings_rescan_row"
                        )
                    }
                }

                // Playback
                item(key = "sec_playback") {
                    val ap = settings.audioPreferences
                    SettingsSection(title = "Playback") {
                        SettingsSwitchRow(
                            title = "Gapless playback",
                            subtitle = "Seamless transitions between album tracks",
                            checked = ap.gaplessEnabled,
                            onCheckedChange = onSetGaplessEnabled,
                            index = 0,
                            count = 5
                        )
                        SettingsSwitchRow(
                            title = "Resume queue on restart",
                            subtitle = "Restore last track and playback position",
                            checked = ap.resumeOnRestart,
                            onCheckedChange = onSetResumeOnRestart,
                            index = 1,
                            count = 5
                        )
                        Surface(
                            shape = segmentedCardShape(2, 5, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Headphone unplug", style = MaterialTheme.typography.titleMedium)
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    HeadphoneBehavior.entries.forEachIndexed { idx, behavior ->
                                        SegmentedButton(
                                            selected = ap.headphoneBehavior == behavior,
                                            onClick = { onSetHeadphoneBehavior(behavior) },
                                            shape = SegmentedButtonDefaults.itemShape(idx, HeadphoneBehavior.entries.size),
                                            label = { Text(if (behavior == HeadphoneBehavior.PAUSE_ON_UNPLUG) "Pause" else "Keep playing") }
                                        )
                                    }
                                }
                            }
                        }
                        Surface(
                            shape = segmentedCardShape(3, 5, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Listen threshold (count a play)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Seeking never counts toward listened time.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                val modes = listOf("either" to "Either", "seconds" to "Seconds", "percent" to "Percent")
                                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                    modes.forEachIndexed { idx, (id, label) ->
                                        SegmentedButton(
                                            selected = ap.listenThresholdMode == id,
                                            onClick = { onUpdateAudioPreferences { it.copy(listenThresholdMode = id) } },
                                            shape = SegmentedButtonDefaults.itemShape(idx, modes.size),
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("settings_listen_mode_$id")
                                        )
                                    }
                                }
                                if (ap.listenThresholdMode != "percent") {
                                    Text("After ${ap.listenThresholdSeconds} seconds", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = ap.listenThresholdSeconds.toFloat(),
                                        onValueChange = { s -> onUpdateAudioPreferences { it.copy(listenThresholdSeconds = s.toInt()) } },
                                        valueRange = 5f..300f,
                                        modifier = Modifier.testTag("settings_listen_seconds_slider")
                                    )
                                }
                                if (ap.listenThresholdMode != "seconds") {
                                    Text("After ${ap.listenThresholdPercent}% of song", style = MaterialTheme.typography.labelLarge)
                                    Slider(
                                        value = ap.listenThresholdPercent.toFloat(),
                                        onValueChange = { p -> onUpdateAudioPreferences { it.copy(listenThresholdPercent = p.toInt()) } },
                                        valueRange = 10f..100f,
                                        modifier = Modifier.testTag("settings_listen_percent_slider")
                                    )
                                }
                            }
                        }
                        SettingsActionRow(
                            title = "Equalizer, transitions & audio engine",
                            subtitle = "EQ, crossfade, DJ filter fade, sleep fade & speed",
                            icon = Icons.Rounded.GraphicEq,
                            index = 4,
                            count = 5,
                            onClick = onOpenAudioEngine,
                            testTag = "settings_audio_engine_row"
                        )
                    }
                }

                // Tabs
                item(key = "sec_tabs") {
                    SettingsSection(title = "Navigation") {
                        SettingsActionRow(
                            title = "Edit tabs",
                            subtitle = "Reorder and show or hide bottom bar tabs",
                            icon = Icons.Rounded.ViewCarousel,
                            index = 0,
                            count = 1,
                            onClick = onOpenEditTabs,
                            testTag = "settings_edit_tabs_row"
                        )
                    }
                }

                // Backup & restore (tags, moods, notes, bookmarks, ratings, playlists, lyrics, stats)
                item(key = "sec_backup") {
                    val hasFolder = settings.backupFolderTreeUri.isNotBlank()
                    val lastBackupText = if (settings.lastBackupMs > 0L) {
                        "Last backup: ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(settings.lastBackupMs))}"
                    } else if (hasFolder) {
                        "Folder ready • No backup written yet"
                    } else {
                        "Pick a folder for automatic daily backups"
                    }
                    SettingsSection(title = "Backup & restore") {
                        SettingsActionRow(
                            title = "Backup folder",
                            subtitle = if (hasFolder) "SAF folder connected • Tap to change" else "Choose a folder to save automatic backups",
                            icon = Icons.Rounded.Folder,
                            index = 0,
                            count = 4,
                            onClick = { backupFolderLauncher.launch(null) },
                            testTag = "settings_backup_folder_row"
                        )
                        SettingsSwitchRow(
                            title = "Automatic daily backup",
                            subtitle = if (hasFolder) "Saves newest 5 backups automatically" else "Select a backup folder first",
                            checked = settings.autoBackupEnabled && hasFolder,
                            onCheckedChange = { checked ->
                                if (checked && !hasFolder) {
                                    backupFolderLauncher.launch(null)
                                } else {
                                    onSetAutoBackupEnabled(checked)
                                }
                            },
                            index = 1,
                            count = 4
                        )
                        SettingsActionRow(
                            title = "Back up now",
                            subtitle = backupStatusMessage ?: lastBackupText,
                            icon = Icons.Rounded.Backup,
                            index = 2,
                            count = 4,
                            onClick = {
                                if (!hasFolder) backupFolderLauncher.launch(null)
                                else onRunBackupNow()
                            },
                            testTag = "settings_backup_now_row"
                        )
                        SettingsActionRow(
                            title = "Restore from backup",
                            subtitle = "Restore tags, moods, notes, bookmarks & ratings",
                            icon = Icons.Rounded.Restore,
                            index = 3,
                            count = 4,
                            onClick = { restoreFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            testTag = "settings_restore_backup_row"
                        )
                    }
                }

                // About
                item(key = "sec_about") {
                    SettingsSection(title = "About") {
                        SettingsActionRow(
                            title = "Replay app tour",
                            subtitle = "Walk through gestures, designs, lyrics & folders",
                            icon = Icons.Rounded.AutoAwesome,
                            index = 0,
                            count = 2,
                            onClick = onReplayTour,
                            testTag = "settings_replay_tour_row"
                        )
                        SettingsActionRow(
                            title = "About Sonora",
                            subtitle = if (hasCrashLog) "Version ${BuildConfig.VERSION_NAME} • Crash report saved"
                            else "Version ${BuildConfig.VERSION_NAME} • Offline-first",
                            icon = if (hasCrashLog) Icons.Rounded.BugReport else Icons.Rounded.Info,
                            index = 1,
                            count = 2,
                            onClick = onOpenAbout,
                            testTag = "settings_about_row"
                        )
                    }
                }
            }
        }
    }

    if (showGlassSheet) {
        GlassStudioSheet(
            current = settings.themeConfig.glass,
            onUpdate = { g -> onUpdateThemeConfig { it.copy(glass = g) } },
            onDismiss = { showGlassSheet = false }
        )
    }
    if (showColorsSheet) {
        ColorsAndMotionStudioSheet(
            config = settings.themeConfig,
            onUpdate = onUpdateThemeConfig,
            onDismiss = { showColorsSheet = false }
        )
    }
    if (showFontsSheet) {
        FontsStudioSheet(
            current = settings.themeConfig.fontPreset,
            onSelect = { f -> onUpdateThemeConfig { it.copy(fontPreset = f) } },
            onDismiss = { showFontsSheet = false }
        )
    }
    if (showShapesSheet) {
        ShapesStudioSheet(
            current = settings.themeConfig.shapes,
            onUpdate = { s -> onUpdateThemeConfig { it.copy(shapes = s) } },
            onDismiss = { showShapesSheet = false }
        )
    }
    if (showNowPlayingSheet) {
        NowPlayingDesignsSheet(
            current = settings.themeConfig.nowPlayingDesign,
            onSelect = { d -> onUpdateThemeConfig { it.copy(nowPlayingDesign = d) } },
            onDismiss = { showNowPlayingSheet = false }
        )
    }
    if (showAmbientSheet) {
        AmbientEffectsStudioSheet(
            enabled = settings.particlesEnabled,
            config = settings.themeConfig,
            onToggleEnabled = onSetParticlesEnabled,
            onUpdate = onUpdateThemeConfig,
            onDismiss = { showAmbientSheet = false }
        )
    }
    if (showProgressBarsSheet) {
        ProgressBarStylesSheet(
            current = settings.themeConfig.progressBarStyle,
            onSelect = { style -> onUpdateThemeConfig { it.copy(progressBarStyle = style) } },
            onDismiss = { showProgressBarsSheet = false }
        )
    }
    if (showGesturesSheet) {
        GesturesSettingsSheet(
            current = settings.themeConfig.gestures,
            onUpdate = { g -> onUpdateThemeConfig { it.copy(gestures = g) } },
            onDismiss = { showGesturesSheet = false }
        )
    }
    if (showMultiValueSheet) {
        MultiValueSplittingSheet(
            config = settings.multiValueConfig,
            onUpdate = onUpdateMultiValueConfig,
            onRescan = onRescanLibrary,
            onDismiss = { showMultiValueSheet = false }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
        )
        content()
    }
}

@Composable
private fun SettingsActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    index: Int,
    count: Int,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = segmentedCardShape(index, count, outerCorner = 24.dp, innerCorner = 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    index: Int,
    count: Int
) {
    Surface(
        shape = segmentedCardShape(index, count, outerCorner = 24.dp, innerCorner = 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.size(8.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
