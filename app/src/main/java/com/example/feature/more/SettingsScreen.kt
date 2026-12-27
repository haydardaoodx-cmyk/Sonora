package com.example.feature.more

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ViewCarousel
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.crash.SonoraCrashHandler
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.prefs.HeadphoneBehavior
import com.example.core.library.data.prefs.SonoraSettings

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
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val hasCrashLog = remember { SonoraCrashHandler.readPendingCrashLog(context) != null }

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
                // Appearance
                item(key = "sec_appearance") {
                    SettingsSection(title = "Appearance") {
                        Surface(
                            shape = segmentedCardShape(0, 2, outerCorner = 24.dp, innerCorner = 8.dp),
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
                        Surface(
                            shape = segmentedCardShape(1, 2, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Ambient particles", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Sparse slow drift on lists and player (auto-paused in battery saver)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = settings.particlesEnabled,
                                    onCheckedChange = onSetParticlesEnabled,
                                    modifier = Modifier.testTag("settings_particles_switch")
                                )
                            }
                        }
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
                            count = 4,
                            onClick = onOpenFolders,
                            testTag = "settings_folders_row"
                        )
                        SettingsSwitchRow(
                            title = "Hide recordings & voice notes",
                            subtitle = "Skip call logs and voice recorder folders",
                            checked = settings.scanSettings.hideRecordings,
                            onCheckedChange = onSetHideRecordings,
                            index = 1,
                            count = 4
                        )
                        SettingsSwitchRow(
                            title = "Hide short clips",
                            subtitle = "Ignore clips shorter than ${settings.scanSettings.minDurationSeconds}s",
                            checked = settings.scanSettings.hideShortClips,
                            onCheckedChange = onSetHideShortClips,
                            index = 2,
                            count = 4
                        )
                        SettingsActionRow(
                            title = "Rescan library",
                            subtitle = "Check device storage for added or removed tracks",
                            icon = Icons.Rounded.Refresh,
                            index = 3,
                            count = 4,
                            onClick = onRescanLibrary,
                            testTag = "settings_rescan_row"
                        )
                    }
                }

                // Playback
                item(key = "sec_playback") {
                    SettingsSection(title = "Playback") {
                        SettingsSwitchRow(
                            title = "Gapless playback",
                            subtitle = "Seamless transitions between album tracks",
                            checked = settings.audioPreferences.gaplessEnabled,
                            onCheckedChange = onSetGaplessEnabled,
                            index = 0,
                            count = 4
                        )
                        SettingsSwitchRow(
                            title = "Resume queue on restart",
                            subtitle = "Restore last track and playback position",
                            checked = settings.audioPreferences.resumeOnRestart,
                            onCheckedChange = onSetResumeOnRestart,
                            index = 1,
                            count = 4
                        )
                        Surface(
                            shape = segmentedCardShape(2, 4, outerCorner = 24.dp, innerCorner = 8.dp),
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
                                            selected = settings.audioPreferences.headphoneBehavior == behavior,
                                            onClick = { onSetHeadphoneBehavior(behavior) },
                                            shape = SegmentedButtonDefaults.itemShape(idx, HeadphoneBehavior.entries.size),
                                            label = { Text(if (behavior == HeadphoneBehavior.PAUSE_ON_UNPLUG) "Pause" else "Keep playing") }
                                        )
                                    }
                                }
                            }
                        }
                        SettingsActionRow(
                            title = "Equalizer & audio engine",
                            subtitle = "EQ, preamp, spatial width & playback speed",
                            icon = Icons.Rounded.GraphicEq,
                            index = 3,
                            count = 4,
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

                // About
                item(key = "sec_about") {
                    SettingsSection(title = "About") {
                        SettingsActionRow(
                            title = "About Sonora",
                            subtitle = if (hasCrashLog) "Version ${BuildConfig.VERSION_NAME} • Crash report saved"
                            else "Version ${BuildConfig.VERSION_NAME} • Offline-first",
                            icon = if (hasCrashLog) Icons.Rounded.BugReport else Icons.Rounded.Info,
                            index = 0,
                            count = 1,
                            onClick = onOpenAbout,
                            testTag = "settings_about_row"
                        )
                    }
                }
            }
        }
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
