package com.example.feature.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.companion.HomeMix
import com.example.core.designsystem.SonoraTheme
import com.example.core.library.data.ScanStatus
import com.example.core.library.data.db.LibraryCounts
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.ui.AudioPermissions
import com.example.core.ui.FormatUtils
import com.example.core.ui.StatTile
import com.example.core.ui.TrackInfoSheet
import com.example.core.ui.TrackListItem
import com.example.core.ui.VinylSonicEmblem

@Composable
fun HomeScreen(
    settings: SonoraSettings,
    counts: LibraryCounts,
    scanStatus: ScanStatus,
    recentlyAdded: List<TrackEntity>,
    homeMixes: List<HomeMix>,
    currentTrackId: Long?,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onTriggerScan: () -> Unit,
    onAddIncludedFolder: (String) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpenAudioEngine: () -> Unit,
    onOpenScanReport: () -> Unit,
    onOpenScannerSettings: () -> Unit,
    onOpenCarMode: () -> Unit = {},
    onOpenStats: () -> Unit = {},
    onOpenTagEditor: () -> Unit = {},
    onOpenSmartBuilder: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasPermission by remember { mutableStateOf(AudioPermissions.hasAudioPermission(context)) }
    var inspectedTrack by remember { mutableStateOf<TrackEntity?>(null) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        if (granted) onTriggerScan()
    }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.lastPathSegment?.let { seg ->
            val cleanPath = seg.substringAfter(':', seg)
            if (cleanPath.isNotBlank()) {
                onAddIncludedFolder(cleanPath)
                if (hasPermission) onTriggerScan()
            }
        }
    }

    val sp = SonoraTheme.tokens.spacing

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(
                start = sp.screenHorizontal,
                end = sp.screenHorizontal,
                top = sp.md,
                bottom = 148.dp
            ),
            verticalArrangement = Arrangement.spacedBy(sp.md)
        ) {
            // Editorial header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = stringResource(R.string.home_phase_badge).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.home_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    VinylSonicEmblem(size = 64.dp)
                }
            }

            // Hero status card with live scan progress
            item {
                Surface(
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        MaterialTheme.colorScheme.surfaceContainer
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (!hasPermission) stringResource(R.string.home_perm_banner_title)
                                        else if (counts.trackCount == 0) stringResource(R.string.home_empty_title)
                                        else stringResource(R.string.home_greeting),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (!hasPermission) stringResource(R.string.home_perm_banner_body)
                                        else if (settings.scanSettings.lastScanEpochMs > 0L) {
                                            stringResource(
                                                R.string.home_last_scan_fmt,
                                                FormatUtils.formatTimestamp(settings.scanSettings.lastScanEpochMs)
                                            )
                                        } else stringResource(R.string.home_never_scanned),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            AnimatedVisibility(visible = scanStatus.isScanning) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val prog = scanStatus.progress
                                    if (prog != null && prog.total > 0) {
                                        LinearProgressIndicator(
                                            progress = { (prog.scanned.toFloat() / prog.total).coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(CircleShape)
                                        )
                                        Text(
                                            text = "${prog.scanned}/${prog.total} · ${prog.currentLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(CircleShape)
                                        )
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (!hasPermission) {
                                    Button(
                                        onClick = { permLauncher.launch(AudioPermissions.audioPermission) },
                                        modifier = Modifier.testTag("home_grant_permission_button")
                                    ) {
                                        Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.onboard_perm_grant))
                                    }
                                } else {
                                    Button(
                                        onClick = onTriggerScan,
                                        enabled = !scanStatus.isScanning,
                                        modifier = Modifier.testTag("home_scan_button")
                                    ) {
                                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            if (scanStatus.isScanning) stringResource(R.string.home_scanning)
                                            else stringResource(R.string.home_scan_now)
                                        )
                                    }
                                }

                                FilledTonalButton(
                                    onClick = { folderPickerLauncher.launch(null) },
                                    modifier = Modifier.testTag("home_add_folder_button")
                                ) {
                                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.home_add_folder))
                                }
                            }
                        }
                    }
                }
            }

            // Real Room library statistics
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatTile(counts.trackCount.toString(), stringResource(R.string.home_stat_tracks), Modifier.weight(1f))
                    StatTile(counts.albumCount.toString(), stringResource(R.string.home_stat_albums), Modifier.weight(1f))
                    StatTile(counts.artistCount.toString(), stringResource(R.string.home_stat_artists), Modifier.weight(1f))
                    StatTile(counts.folderCount.toString(), stringResource(R.string.home_stat_folders), Modifier.weight(1f))
                }
            }

            // Quick Studio Tools grid
            item {
                Text(
                    text = stringResource(R.string.home_quick_tools),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ToolCard(
                            icon = Icons.Rounded.GraphicEq,
                            title = stringResource(R.string.home_audio_engine),
                            subtitle = "DSP · Hardware",
                            onClick = onOpenAudioEngine,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_audio_engine")
                        )
                        ToolCard(
                            icon = Icons.Rounded.Palette,
                            title = stringResource(R.string.home_theme_studio),
                            subtitle = settings.themeConfig.seedPalette.displayName,
                            onClick = onOpenThemeStudio,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_theme_studio")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ToolCard(
                            icon = Icons.Rounded.Assessment,
                            title = stringResource(R.string.home_scan_report),
                            subtitle = "Added · Moved · Missing",
                            onClick = onOpenScanReport,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_scan_report")
                        )
                        ToolCard(
                            icon = Icons.Rounded.LibraryMusic,
                            title = stringResource(R.string.scanner_title),
                            subtitle = ".nomedia · Thresholds",
                            onClick = onOpenScannerSettings,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_scanner")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ToolCard(
                            icon = Icons.Rounded.Backup,
                            title = "Stats & Backup",
                            subtitle = "Recap · JSON · CSV",
                            onClick = onOpenStats,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_stats")
                        )
                        ToolCard(
                            icon = Icons.Rounded.Edit,
                            title = "Tag Editor",
                            subtitle = "Repair · Health · Undo",
                            onClick = onOpenTagEditor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_tags")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ToolCard(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Smart Playlists",
                            subtitle = "AND / OR / NOT Rules",
                            onClick = onOpenSmartBuilder,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_smart")
                        )
                        ToolCard(
                            icon = Icons.Rounded.DirectionsCar,
                            title = "Car Mode",
                            subtitle = "Large Safe Controls",
                            onClick = onOpenCarMode,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_car")
                        )
                    }
                }
            }

            // Personalized offline Home Mixes
            if (homeMixes.isNotEmpty()) {
                item {
                    Text(
                        text = "Your Offline Mixes",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(homeMixes, key = { it.id }) { mix ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                                shape = MaterialTheme.shapes.large,
                                modifier = Modifier
                                    .width(200.dp)
                                    .clip(MaterialTheme.shapes.large)
                                    .clickable {
                                        if (mix.tracks.isNotEmpty()) onPlayFromList(mix.tracks, 0)
                                    }
                                    .testTag("home_mix_${mix.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = mix.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play ${mix.title}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Text(
                                        text = "${mix.subtitle} · ${mix.tracks.size} tracks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recently added or honest empty state
            item {
                Text(
                    text = stringResource(R.string.home_recently_added),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (recentlyAdded.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = stringResource(R.string.home_empty_title),
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = stringResource(R.string.home_empty_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                val recentSlice = recentlyAdded.take(10)
                itemsIndexed(recentSlice, key = { _, track -> track.id }) { idx, track ->
                    TrackListItem(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        onPlayClick = { onPlayFromList(recentSlice, idx) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onShowInfo = { inspectedTrack = track }
                    )
                }
            }
        }
    }

    inspectedTrack?.let { track ->
        TrackInfoSheet(track = track, onDismiss = { inspectedTrack = null })
    }
}

@Composable
private fun ToolCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        tonalElevation = 1.dp,
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
