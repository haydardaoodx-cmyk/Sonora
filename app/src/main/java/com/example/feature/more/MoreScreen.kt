package com.example.feature.more

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ExpressiveConnectedButtonGroup
import com.example.core.designsystem.ExpressiveScreenHeader
import com.example.core.designsystem.ExpressiveStaggerItem
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.expressivePress
import com.example.core.library.data.prefs.SonoraSettings

enum class SubDestination {
    NONE,
    AUDIO_ENGINE,
    THEME_STUDIO,
    SCANNER,
    SCAN_REPORT,
    TAG_EDITOR,
    SMART_BUILDER,
    LYRICS,
    STATS_BACKUP,
    CAR_MODE,
    ALARMS,
    SCROBBLE_AUTOMATION,
    ABOUT
}

private data class SettingsSectionEntry(
    val id: String,
    val titleRes: Int? = null,
    val titleText: String? = null,
    val summary: String,
    val icon: ImageVector,
    val advancedOnly: Boolean = false,
    val target: SubDestination
)

@Composable
fun MoreScreen(
    settings: SonoraSettings,
    onToggleAdvancedMode: (Boolean) -> Unit,
    onNavigate: (SubDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    val tokens = SonoraTheme.tokens
    val listState = rememberLazyListState()
    val collapseFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 160f).coerceIn(0f, 1f)
        }
    }

    val sections = remember {
        listOf(
            SettingsSectionEntry("appearance", titleRes = R.string.settings_sec_appearance, summary = "20 palettes, 10 fonts, 36 shapes, motion & blur", icon = Icons.Rounded.Palette, target = SubDestination.THEME_STUDIO),
            SettingsSectionEntry("audio", titleRes = R.string.settings_sec_audio, summary = "EQ, AutoEq, DSP, spatial, reverb, limiter & USB DAC", icon = Icons.Rounded.GraphicEq, target = SubDestination.AUDIO_ENGINE),
            SettingsSectionEntry("playback", titleRes = R.string.settings_sec_playback, summary = "Gapless, crossfade curves, ReplayGain, speed & pitch", icon = Icons.Rounded.PlayCircle, target = SubDestination.AUDIO_ENGINE),
            SettingsSectionEntry("library", titleRes = R.string.settings_sec_library, summary = "Folders, .nomedia rules & scan thresholds", icon = Icons.Rounded.LibraryMusic, target = SubDestination.SCANNER),
            SettingsSectionEntry("report", titleRes = R.string.report_title, summary = "Added, changed, moved, missing & unreadable files", icon = Icons.Rounded.Assessment, target = SubDestination.SCAN_REPORT),
            SettingsSectionEntry("tag_editor", titleText = "Tag Editor & Health", summary = "Safe metadata edits, Arabic repair, duplicates & undo", icon = Icons.Rounded.Edit, target = SubDestination.TAG_EDITOR),
            SettingsSectionEntry("smart_playlists", titleText = "Smart Playlist Builder", summary = "Nested AND/OR/NOT rules with live library preview", icon = Icons.Rounded.AutoAwesome, target = SubDestination.SMART_BUILDER),
            SettingsSectionEntry("now_playing", titleRes = R.string.settings_sec_now_playing, summary = "Layouts, seek bar styles, visualizers & element editor", icon = Icons.Rounded.Tune, target = SubDestination.THEME_STUDIO),
            SettingsSectionEntry("gestures", titleRes = R.string.settings_sec_gestures, summary = "Remappable swipes, double-tap & haptics", icon = Icons.Rounded.Gesture, advancedOnly = true, target = SubDestination.THEME_STUDIO),
            SettingsSectionEntry("lyrics", titleRes = R.string.settings_sec_lyrics, summary = "Synced LRC, RTL, translations & tap-to-sync editor", icon = Icons.Rounded.Lyrics, target = SubDestination.LYRICS),
            SettingsSectionEntry("car_mode", titleText = "Car Mode", summary = "High-contrast oversized controls for safe driving", icon = Icons.Rounded.DirectionsCar, target = SubDestination.CAR_MODE),
            SettingsSectionEntry("alarms", titleText = "Playlist Alarms", summary = "Scheduled wake-up playback with gradual fade-in", icon = Icons.Rounded.Alarm, target = SubDestination.ALARMS),
            SettingsSectionEntry("scrobble", titleText = "Scrobbling & Automation", summary = "Offline queue (off by default) & Tasker intents", icon = Icons.Rounded.Notifications, advancedOnly = true, target = SubDestination.SCROBBLE_AUTOMATION),
            SettingsSectionEntry("backup", titleRes = R.string.settings_sec_backup, summary = "Listening stats, recaps, CSV/JSON & full backup", icon = Icons.Rounded.Backup, target = SubDestination.STATS_BACKUP),
            SettingsSectionEntry("privacy", titleRes = R.string.settings_sec_privacy, summary = "Offline-first, zero ads, network features off by default", icon = Icons.Rounded.Security, target = SubDestination.ABOUT),
            SettingsSectionEntry("about", titleRes = R.string.settings_sec_about, summary = "Architecture status & honest limitations", icon = Icons.Rounded.Info, target = SubDestination.ABOUT)
        )
    }

    val visibleSections = remember(sections, searchQuery, settings.advancedMode) {
        val q = searchQuery.trim().lowercase()
        sections.filter { entry ->
            (!entry.advancedOnly || settings.advancedMode || q.isNotEmpty()) &&
                (q.isEmpty() || entry.id.contains(q) || entry.summary.lowercase().contains(q))
        }
    }

    val cardShape = remember(tokens.themeConfig.shapeTargets.cards, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(tokens.themeConfig.shapeTargets.cards, tokens.themeConfig.cornerScale)
    }
    val iconShape = remember(tokens.themeConfig.shapeTargets.badges, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(tokens.themeConfig.shapeTargets.badges, tokens.themeConfig.cornerScale)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 148.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ExpressiveScreenHeader(
                    title = stringResource(R.string.more_title),
                    collapseFraction = collapseFraction
                )
            }

            item {
                TextField(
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
                    shape = RoundedCornerShape(28.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_search_input")
                )
            }

            item {
                val simpleLabel = stringResource(R.string.settings_mode_simple)
                val advLabel = stringResource(R.string.settings_mode_advanced)
                ExpressiveConnectedButtonGroup(
                    options = listOf(false, true),
                    selectedOption = settings.advancedMode,
                    labelFor = { if (it) advLabel else simpleLabel },
                    onSelect = onToggleAdvancedMode,
                    modifier = Modifier.testTag("settings_mode_group")
                )
            }

            itemsIndexed(visibleSections, key = { _, it -> it.id }) { idx, item ->
                val interaction = remember { MutableInteractionSource() }
                val (badgeBg, badgeFg) = when (idx % 3) {
                    0 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                    1 -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                    else -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                }
                ExpressiveStaggerItem(index = idx) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = cardShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .expressivePress(interaction) { onNavigate(item.target) }
                            .testTag("settings_item_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(iconShape)
                                    .background(badgeBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = badgeFg,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.titleRes?.let { stringResource(it) } ?: item.titleText.orEmpty(),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = item.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
