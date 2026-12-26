package com.example.feature.more

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.library.data.prefs.SonoraSettings

enum class SubDestination {
    NONE,
    AUDIO_ENGINE,
    THEME_STUDIO,
    SCANNER,
    SCAN_REPORT,
    ABOUT
}

private data class SettingsSectionEntry(
    val id: String,
    val titleRes: Int,
    val summary: String,
    val icon: ImageVector,
    val advancedOnly: Boolean = false,
    val target: SubDestination? = null,
    val phaseTag: String? = null
)

@Composable
fun MoreScreen(
    settings: SonoraSettings,
    onToggleAdvancedMode: (Boolean) -> Unit,
    onNavigate: (SubDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }

    val sections = remember {
        listOf(
            SettingsSectionEntry("audio", R.string.settings_sec_audio, "Sample rate, USB bit-perfect check & DSP math", Icons.Rounded.GraphicEq, target = SubDestination.AUDIO_ENGINE),
            SettingsSectionEntry("playback", R.string.settings_sec_playback, "Gapless, crossfade & ReplayGain preferences", Icons.Rounded.PlayCircle, target = SubDestination.AUDIO_ENGINE, phaseTag = "Phase 2/5"),
            SettingsSectionEntry("library", R.string.settings_sec_library, "Folders, .nomedia rules & scan thresholds", Icons.Rounded.LibraryMusic, target = SubDestination.SCANNER),
            SettingsSectionEntry("report", R.string.report_title, "Added, changed, moved, missing & unreadable files", Icons.Rounded.Assessment, target = SubDestination.SCAN_REPORT),
            SettingsSectionEntry("appearance", R.string.settings_sec_appearance, "Palette, AMOLED, corners, blur & motion", Icons.Rounded.Palette, target = SubDestination.THEME_STUDIO),
            SettingsSectionEntry("now_playing", R.string.settings_sec_now_playing, "Layouts, seek bar style & editor", Icons.Rounded.Tune, phaseTag = "Phase 2/6"),
            SettingsSectionEntry("gestures", R.string.settings_sec_gestures, "Remappable swipes, double-tap & haptics", Icons.Rounded.Gesture, advancedOnly = true, phaseTag = "Phase 6"),
            SettingsSectionEntry("lyrics", R.string.settings_sec_lyrics, "Synced LRC, RTL & offset tools", Icons.Rounded.Lyrics, phaseTag = "Phase 7"),
            SettingsSectionEntry("notifications", R.string.settings_sec_notifications, "Lock screen controls & home widgets", Icons.Rounded.Notifications, phaseTag = "Phase 2/7"),
            SettingsSectionEntry("backup", R.string.settings_sec_backup, "Single-file backup & restore with preview", Icons.Rounded.Backup, advancedOnly = true, phaseTag = "Phase 7"),
            SettingsSectionEntry("privacy", R.string.settings_sec_privacy, "Offline-only, zero ads, zero tracking", Icons.Rounded.Security, target = SubDestination.ABOUT),
            SettingsSectionEntry("about", R.string.settings_sec_about, "Roadmap, architecture & build info", Icons.Rounded.Info, target = SubDestination.ABOUT)
        )
    }

    val visibleSections = remember(sections, searchQuery, settings.advancedMode) {
        val q = searchQuery.trim().lowercase()
        sections.filter { entry ->
            (!entry.advancedOnly || settings.advancedMode || q.isNotEmpty()) &&
                (q.isEmpty() || entry.id.contains(q) || entry.summary.lowercase().contains(q))
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.more_title),
                    style = MaterialTheme.typography.headlineLarge
                )
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.settings_search_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.search_clear))
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_input")
                )
            }

            item {
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    SegmentedButton(
                        selected = !settings.advancedMode,
                        onClick = { onToggleAdvancedMode(false) },
                        shape = SegmentedButtonDefaults.itemShape(0, 2),
                        modifier = Modifier.testTag("settings_mode_simple")
                    ) {
                        Text(stringResource(R.string.settings_mode_simple))
                    }
                    SegmentedButton(
                        selected = settings.advancedMode,
                        onClick = { onToggleAdvancedMode(true) },
                        shape = SegmentedButtonDefaults.itemShape(1, 2),
                        modifier = Modifier.testTag("settings_mode_advanced")
                    ) {
                        Text(stringResource(R.string.settings_mode_advanced))
                    }
                }
            }

            items(visibleSections, key = { it.id }) { item ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .clickable(enabled = item.target != null) {
                            item.target?.let(onNavigate)
                        }
                        .testTag("settings_item_${item.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(MaterialTheme.shapes.small)
                                .background(
                                    if (item.target != null) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = if (item.target != null) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(item.titleRes),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                item.phaseTag?.let { tag ->
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = item.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.target != null) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
