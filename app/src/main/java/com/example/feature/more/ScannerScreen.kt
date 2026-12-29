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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.FilledTonalButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ui.AudioPermissions
import com.example.core.ui.ThumbnailDiskCache
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.ScanStatus
import com.example.core.library.data.prefs.FolderFilterMode
import com.example.core.library.data.prefs.MusicSourceMode
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.library.scanner.DiscoveredFolder

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    scanSettings: ScanSettings,
    discoveredFolders: List<DiscoveredFolder>,
    isDiscoveringFolders: Boolean,
    scanStatus: ScanStatus,
    onRefreshFolders: () -> Unit,
    onBack: () -> Unit,
    onRunScan: () -> Unit,
    onSetFolderMode: (FolderFilterMode) -> Unit,
    onToggleFolder: (String) -> Unit,
    onSetHideRecordings: (Boolean) -> Unit,
    onSetHideShortClips: (Boolean) -> Unit,
    onRespectNoMediaChange: (Boolean) -> Unit,
    onMinDurationChange: (Int) -> Unit,
    onReset: () -> Unit,
    onSetMusicSourceMode: (MusicSourceMode) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var showExplorer by remember { mutableStateOf(false) }
    val hasAudioPerm = remember(discoveredFolders) { AudioPermissions.hasAudioPermission(context) }
    val hasAllFiles = remember(discoveredFolders, showExplorer) {
        ThumbnailDiskCache.hasAllFilesAccess()
    }
    val cacheLabel = remember(hasAllFiles) { ThumbnailDiskCache.cacheLocationLabel(context) }

    LaunchedEffect(Unit) {
        if (discoveredFolders.isEmpty()) onRefreshFolders()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Folders & filters") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("scanner_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshFolders) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh folders")
                    }
                    TextButton(onClick = onReset) {
                        Text("Reset")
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (scanStatus.isScanning) {
                    item(key = "scan_progress") {
                        val p = scanStatus.progress
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (p != null && p.total > 0) "Scanning ${p.scanned} / ${p.total}"
                                    else "Scanning library…",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                LinearProgressIndicator(
                                    progress = {
                                        if (p != null && p.total > 0) (p.scanned.toFloat() / p.total.toFloat()).coerceIn(0f, 1f)
                                        else 0.3f
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                item(key = "music_source_cards") {
                    val isAllMode = scanSettings.musicSourceMode == MusicSourceMode.ALL_DEVICE_MUSIC
                    val isSelectedMode = scanSettings.musicSourceMode == MusicSourceMode.SELECTED_FOLDERS
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Music source", style = MaterialTheme.typography.titleMedium)

                        // Option 1: Scan all device music
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = if (isAllMode) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            onClick = { onSetMusicSourceMode(MusicSourceMode.ALL_DEVICE_MUSIC) },
                            modifier = Modifier.fillMaxWidth().testTag("scanner_mode_all_device")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LibraryMusic,
                                        contentDescription = null,
                                        tint = if (isAllMode) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Scan all device music",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isAllMode) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Uses standard audio permission & MediaStore. You can still include or exclude folders below without extra permissions.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isAllMode) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isAllMode) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (isAllMode) "Selected" else "Not selected",
                                        tint = if (isAllMode) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isAllMode && !hasAudioPerm) {
                                    FilledTonalButton(
                                        onClick = { AudioPermissions.openAppSettings(context) },
                                        modifier = Modifier.testTag("scanner_open_audio_settings_btn")
                                    ) {
                                        Text("Audio permission needed · Open Settings")
                                    }
                                }
                            }
                        }

                        // Option 2: Select folders (All Files Access)
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = if (isSelectedMode) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            onClick = { onSetMusicSourceMode(MusicSourceMode.SELECTED_FOLDERS) },
                            modifier = Modifier.fillMaxWidth().testTag("scanner_mode_selected_folders")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Security,
                                        contentDescription = null,
                                        tint = if (isSelectedMode) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Select folders",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = if (isSelectedMode) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = if (hasAllFiles)
                                                "All Files Access active. Scans only ticked folders, direct .lrc lyrics & $cacheLabel cache."
                                            else
                                                "Needs All Files Access so Sonora can browse your folder tree, read sidecar .lrc lyrics, and scan only the folders you tick.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (isSelectedMode) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = if (isSelectedMode) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (isSelectedMode) "Selected" else "Not selected",
                                        tint = if (isSelectedMode) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!hasAllFiles && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        Button(
                                            onClick = {
                                                val intent = Intent(
                                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                                    Uri.parse("package:${context.packageName}")
                                                )
                                                runCatching { context.startActivity(intent) }.onFailure {
                                                    runCatching {
                                                        context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                                                    }
                                                }
                                            },
                                            modifier = Modifier.testTag("scanner_grant_all_files_btn")
                                        ) {
                                            Text("Grant access")
                                        }
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            onSetMusicSourceMode(MusicSourceMode.SELECTED_FOLDERS)
                                            showExplorer = true
                                        },
                                        modifier = Modifier.testTag("scanner_open_explorer_btn")
                                    ) {
                                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.size(6.dp))
                                        Text("Choose folders")
                                    }
                                }
                            }
                        }

                        // Exact Material tip card directly under Option 2
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.fillMaxWidth().testTag("scanner_folders_tip_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Tip: Select folders is better and faster.",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }

                        if (isSelectedMode && scanSettings.selectedFolders.isEmpty()) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth().testTag("scanner_empty_selected_warning")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "No folders ticked — your library stays empty until you choose at least one folder.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = { showExplorer = true }) {
                                        Text("Choose folders")
                                    }
                                }
                            }
                        }
                    }
                }

                if (scanSettings.musicSourceMode == MusicSourceMode.ALL_DEVICE_MUSIC) {
                    item(key = "scan_mode") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Folder filter", style = MaterialTheme.typography.titleMedium)
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                FolderFilterMode.entries.forEachIndexed { idx, mode ->
                                    SegmentedButton(
                                        selected = scanSettings.folderMode == mode,
                                        onClick = { onSetFolderMode(mode) },
                                        shape = SegmentedButtonDefaults.itemShape(idx, FolderFilterMode.entries.size),
                                        label = { Text(if (mode == FolderFilterMode.INCLUSIVE) "Include only" else "Exclude selected") }
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "scan_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Filters", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                        Surface(
                            shape = segmentedCardShape(0, 4, outerCorner = 22.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Hide recordings & voice notes", style = MaterialTheme.typography.bodyLarge)
                                    Text("Skips call logs, WhatsApp & Recorder paths", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = scanSettings.hideRecordings, onCheckedChange = onSetHideRecordings)
                            }
                        }
                        Surface(
                            shape = segmentedCardShape(1, 4, outerCorner = 22.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Hide short clips", style = MaterialTheme.typography.bodyLarge)
                                    Text("Ignore tracks below the minimum duration", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = scanSettings.hideShortClips, onCheckedChange = onSetHideShortClips)
                            }
                        }
                        Surface(
                            shape = segmentedCardShape(2, 4, outerCorner = 22.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Respect .nomedia files", style = MaterialTheme.typography.bodyLarge)
                                    Text("Skip folders hidden by Android media rules", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = scanSettings.respectNoMedia, onCheckedChange = onRespectNoMediaChange)
                            }
                        }
                        Surface(
                            shape = segmentedCardShape(3, 4, outerCorner = 22.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                                Text("Minimum duration: ${scanSettings.minDurationSeconds}s", style = MaterialTheme.typography.bodyLarge)
                                Slider(
                                    value = scanSettings.minDurationSeconds.toFloat(),
                                    onValueChange = { onMinDurationChange(it.toInt()) },
                                    valueRange = 0f..120f
                                )
                            }
                        }
                    }
                }

                item(key = "scan_button") {
                    Button(
                        onClick = onRunScan,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("scanner_run_button")
                    ) {
                        Text(if (scanStatus.isScanning) "Scanning…" else "Apply & rescan library")
                    }
                }

                item(key = "folders_header") {
                    val isIncl = scanSettings.musicSourceMode == MusicSourceMode.SELECTED_FOLDERS ||
                        scanSettings.folderMode == FolderFilterMode.INCLUSIVE
                    Text(
                        text = if (isIncl)
                            "Folders to include (${scanSettings.selectedFolders.size})"
                        else "Folders to exclude (${scanSettings.selectedFolders.size})",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                when {
                    isDiscoveringFolders -> item(key = "folders_loading") {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                    discoveredFolders.isEmpty() -> item(key = "folders_empty") {
                        Text(
                            text = "No folders discovered. Tap refresh after granting audio permission.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                    else -> itemsIndexed(
                        items = discoveredFolders,
                        key = { idx, f -> "scanner_folder_${f.folderPath}_$idx" }
                    ) { idx, folder ->
                        val checked = folder.folderPath in scanSettings.selectedFolders
                        Surface(
                            shape = segmentedCardShape(idx, discoveredFolders.size, outerCorner = 22.dp, innerCorner = 8.dp),
                            color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            onClick = { onToggleFolder(folder.folderPath) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Checkbox(checked = checked, onCheckedChange = { onToggleFolder(folder.folderPath) })
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.folderName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${folder.trackCount} tracks • ${folder.folderPath}",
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
        }
    }

    if (showExplorer) {
        MusicFolderExplorerSheet(
            selectedFolders = scanSettings.selectedFolders,
            isInclusiveMode = scanSettings.musicSourceMode == MusicSourceMode.SELECTED_FOLDERS ||
                scanSettings.folderMode == FolderFilterMode.INCLUSIVE,
            onToggleFolder = onToggleFolder,
            onApplyAndScan = onRunScan,
            onDismiss = {
                showExplorer = false
                onRefreshFolders()
            }
        )
    }
}
