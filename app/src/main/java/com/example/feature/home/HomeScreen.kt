package com.example.feature.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.companion.HomeMix
import com.example.core.designsystem.ExpressiveScreenHeader
import com.example.core.designsystem.ExpressiveStaggerItem
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.expressivePress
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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

    val tokens = SonoraTheme.tokens
    val sp = tokens.spacing
    val listState = rememberLazyListState()
    val collapseFraction by remember {
        derivedStateOf {
            if (listState.firstVisibleItemIndex > 0) 1f
            else (listState.firstVisibleItemScrollOffset / 180f).coerceIn(0f, 1f)
        }
    }
    val cardShape = remember(tokens.themeConfig.shapeTargets.cards, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(tokens.themeConfig.shapeTargets.cards, tokens.themeConfig.cornerScale)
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
            contentPadding = PaddingValues(
                top = 4.dp,
                bottom = 148.dp
            ),
            verticalArrangement = Arrangement.spacedBy(sp.sm)
        ) {
            // Tight collapsing expressive header
            item {
                ExpressiveScreenHeader(
                    title = stringResource(R.string.app_name),
                    subtitle = stringResource(R.string.home_subtitle),
                    collapseFraction = collapseFraction,
                    modifier = Modifier.padding(horizontal = sp.screenHorizontal),
                    trailing = {
                        VinylSonicEmblem(
                            size = 54.dp,
                            accent = MaterialTheme.colorScheme.primary,
                            surfaceTint = MaterialTheme.colorScheme.primaryContainer
                        )
                    }
                )
            }

            // Vivid saturated hero status card with wavy scan progress
            item {
                ExpressiveStaggerItem(index = 0) {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = sp.screenHorizontal)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primaryContainer,
                                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.78f)
                                        )
                                    )
                                )
                                .padding(20.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        text = if (!hasPermission) stringResource(R.string.home_perm_banner_title)
                                        else if (counts.trackCount == 0) stringResource(R.string.home_empty_title)
                                        else stringResource(R.string.home_greeting),
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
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
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }

                                AnimatedVisibility(visible = scanStatus.isScanning) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        val prog = scanStatus.progress
                                        if (prog != null && prog.total > 0) {
                                            LinearWavyProgressIndicator(
                                                progress = { (prog.scanned.toFloat() / prog.total).coerceIn(0f, 1f) },
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                            Text(
                                                text = "${prog.scanned}/${prog.total} · ${prog.currentLabel}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        } else {
                                            LinearWavyProgressIndicator(
                                                color = MaterialTheme.colorScheme.primary,
                                                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.18f),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (!hasPermission) {
                                        Button(
                                            onClick = { permLauncher.launch(AudioPermissions.audioPermission) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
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
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.primary,
                                                contentColor = MaterialTheme.colorScheme.onPrimary
                                            ),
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
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            contentColor = MaterialTheme.colorScheme.onSurface
                                        ),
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
            }

            // Color-coded expressive library stats using all 3 tonal containers
            item {
                ExpressiveStaggerItem(index = 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = sp.screenHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatTile(
                            counts.trackCount.toString(),
                            stringResource(R.string.home_stat_tracks),
                            Modifier.weight(1f),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        StatTile(
                            counts.albumCount.toString(),
                            stringResource(R.string.home_stat_albums),
                            Modifier.weight(1f),
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        StatTile(
                            counts.artistCount.toString(),
                            stringResource(R.string.home_stat_artists),
                            Modifier.weight(1f),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                        StatTile(
                            counts.folderCount.toString(),
                            stringResource(R.string.home_stat_folders),
                            Modifier.weight(1f),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Quick Studio Tools grid with primary/secondary/tertiary accents & expressive press
            item {
                Text(
                    text = stringResource(R.string.home_quick_tools),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = sp.screenHorizontal, vertical = 2.dp)
                )
            }
            item {
                Column(
                    modifier = Modifier.padding(horizontal = sp.screenHorizontal),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ToolCard(
                            icon = Icons.Rounded.Palette,
                            title = stringResource(R.string.home_theme_studio),
                            subtitle = settings.themeConfig.seedPalette.displayName,
                            accentBg = MaterialTheme.colorScheme.primaryContainer,
                            accentFg = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onOpenThemeStudio,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_theme_studio")
                        )
                        ToolCard(
                            icon = Icons.Rounded.GraphicEq,
                            title = stringResource(R.string.home_audio_engine),
                            subtitle = "DSP · Hardware",
                            accentBg = MaterialTheme.colorScheme.tertiaryContainer,
                            accentFg = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = onOpenAudioEngine,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_audio_engine")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ToolCard(
                            icon = Icons.Rounded.Assessment,
                            title = stringResource(R.string.home_scan_report),
                            subtitle = "Added · Moved",
                            accentBg = MaterialTheme.colorScheme.secondaryContainer,
                            accentFg = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = onOpenScanReport,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_scan_report")
                        )
                        ToolCard(
                            icon = Icons.Rounded.LibraryMusic,
                            title = stringResource(R.string.scanner_title),
                            subtitle = ".nomedia · Rules",
                            accentBg = MaterialTheme.colorScheme.primaryContainer,
                            accentFg = MaterialTheme.colorScheme.onPrimaryContainer,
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
                            subtitle = "Recap · JSON",
                            accentBg = MaterialTheme.colorScheme.tertiaryContainer,
                            accentFg = MaterialTheme.colorScheme.onTertiaryContainer,
                            onClick = onOpenStats,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_stats")
                        )
                        ToolCard(
                            icon = Icons.Rounded.Edit,
                            title = "Tag Editor",
                            subtitle = "Repair · Undo",
                            accentBg = MaterialTheme.colorScheme.secondaryContainer,
                            accentFg = MaterialTheme.colorScheme.onSecondaryContainer,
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
                            subtitle = "AND / OR / NOT",
                            accentBg = MaterialTheme.colorScheme.primaryContainer,
                            accentFg = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onOpenSmartBuilder,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_tool_smart")
                        )
                        ToolCard(
                            icon = Icons.Rounded.DirectionsCar,
                            title = "Car Mode",
                            subtitle = "Safe Controls",
                            accentBg = MaterialTheme.colorScheme.tertiaryContainer,
                            accentFg = MaterialTheme.colorScheme.onTertiaryContainer,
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
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(horizontal = sp.screenHorizontal, vertical = 2.dp)
                    )
                }
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = sp.screenHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(homeMixes, key = { it.id }) { mix ->
                            val interaction = remember { MutableInteractionSource() }
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                shape = cardShape,
                                modifier = Modifier
                                    .width(206.dp)
                                    .clip(cardShape)
                                    .expressivePress(interaction) {
                                        if (mix.tracks.isNotEmpty()) onPlayFromList(mix.tracks, 0)
                                    }
                                    .testTag("home_mix_${mix.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = mix.title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play ${mix.title}",
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                    Text(
                                        text = "${mix.subtitle} · ${mix.tracks.size} tracks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Recently added with staggered entry
            item {
                Text(
                    text = stringResource(R.string.home_recently_added),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = sp.screenHorizontal, vertical = 2.dp)
                )
            }

            if (recentlyAdded.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = sp.screenHorizontal)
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
                    ExpressiveStaggerItem(index = idx) {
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
    accentBg: Color,
    accentFg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = SonoraTheme.tokens
    val interaction = remember { MutableInteractionSource() }
    val cardShape = remember(tokens.themeConfig.shapeTargets.cards, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(tokens.themeConfig.shapeTargets.cards, tokens.themeConfig.cornerScale)
    }
    val iconShape = remember(tokens.themeConfig.shapeTargets.badges, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(tokens.themeConfig.shapeTargets.badges, tokens.themeConfig.cornerScale)
    }
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = cardShape,
        modifier = modifier
            .clip(cardShape)
            .expressivePress(interaction, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(iconShape)
                    .background(accentBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentFg,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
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
