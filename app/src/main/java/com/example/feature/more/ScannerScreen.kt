package com.example.feature.more

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.ScanStatus
import com.example.core.library.data.prefs.MusicSourceMode
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.library.scanner.DiscoveredFolder
import com.example.core.ui.AudioPermissions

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
    onToggleFolder: (String) -> Unit,
    onSetSelectedFolders: (Set<String>) -> Unit = {},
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
    var hasAudioPerm by remember { mutableStateOf(AudioPermissions.hasAudioPermission(context)) }
    var hasAllFiles by remember { mutableStateOf(AudioPermissions.hasAllFilesPermission()) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAudioPerm = AudioPermissions.hasAudioPermission(context)
                hasAllFiles = AudioPermissions.hasAllFilesPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (discoveredFolders.isEmpty()) onRefreshFolders()
    }

    val isAllMode = scanSettings.musicSourceMode == MusicSourceMode.ALL_DEVICE_MUSIC
    val isSelectedMode = scanSettings.musicSourceMode == MusicSourceMode.SELECTED_FOLDERS
    val selectedKeys = remember(scanSettings.selectedFolders) {
        scanSettings.selectedFolders.map { ScanSettings.canonicalRelativePath(it) }.filter { it.isNotBlank() }.toSet()
    }
    val allSelected = isSelectedMode && discoveredFolders.isNotEmpty() && discoveredFolders.all { f ->
        val key = ScanSettings.canonicalRelativePath(f.folderPath)
        selectedKeys.any { sel -> key == sel || key.startsWith("$sel/") }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Music source & filters") },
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (scanStatus.isScanning) {
                    item(key = "scan_progress") {
                        val p = scanStatus.progress
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (p != null && p.total > 0) "Scanning ${p.scanned} / ${p.total}"
                                    else "Scanning library…",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                LinearProgressIndicator(
                                    progress = {
                                        if (p != null && p.total > 0) (p.scanned.toFloat() / p.total.toFloat()).coerceIn(0f, 1f)
                                        else 0.3f
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (!p?.currentLabel.isNullOrBlank()) {
                                    Text(
                                        text = p?.currentLabel.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.MiddleEllipsis
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "music_source_cards") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "Music source",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )

                        // Scan all device music — no include/exclude folders UI or text
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = if (isAllMode) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = if (isAllMode) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            onClick = { onSetMusicSourceMode(MusicSourceMode.ALL_DEVICE_MUSIC) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scanner_mode_all_device")
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isAllMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.LibraryMusic,
                                            contentDescription = null,
                                            tint = if (isAllMode) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Scan all device music",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isAllMode) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Every audio file on this phone",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                        color = if (isAllMode) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isAllMode) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (isAllMode) "Selected" else "Not selected",
                                    tint = if (isAllMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Select folders
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = if (isSelectedMode) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            border = if (isSelectedMode) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                            onClick = { onSetMusicSourceMode(MusicSourceMode.SELECTED_FOLDERS) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scanner_mode_selected_folders")
                        ) {
                            Row(
                                modifier = Modifier.padding(20.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = if (isSelectedMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.FolderOpen,
                                            contentDescription = null,
                                            tint = if (isSelectedMode) MaterialTheme.colorScheme.onPrimary
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Select folders",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (isSelectedMode) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Only the folders you pick",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                        color = if (isSelectedMode) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isSelectedMode) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                    contentDescription = if (isSelectedMode) "Selected" else "Not selected",
                                    tint = if (isSelectedMode) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Tip row directly under Select folders
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("scanner_folders_tip_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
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
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }

                        if (!hasAudioPerm || !hasAllFiles) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (!hasAllFiles) "All files access is needed for folders and lyrics."
                                        else "Audio permission is required to scan music.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(onClick = {
                                        if (!hasAllFiles) AudioPermissions.openAllFilesAccessSettings(context)
                                        else AudioPermissions.openAppSettings(context)
                                    }) {
                                        Text("Allow")
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "scan_filters") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Filters",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                        )
                        Surface(
                            shape = segmentedCardShape(0, 4, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Hide voice notes and recordings", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Skips call logs, WhatsApp & Recorder paths",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = scanSettings.hideRecordings, onCheckedChange = onSetHideRecordings)
                            }
                        }
                        Surface(
                            shape = segmentedCardShape(1, 4, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Hide clips under ${scanSettings.minDurationSeconds}s", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Ignore short notification & UI sounds",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = scanSettings.hideShortClips, onCheckedChange = onSetHideShortClips)
                            }
                        }
                        Surface(
                            shape = segmentedCardShape(2, 4, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Respect .nomedia files", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Skip folders hidden by Android media rules",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(checked = scanSettings.respectNoMedia, onCheckedChange = onRespectNoMediaChange)
                            }
                        }
                        Surface(
                            shape = segmentedCardShape(3, 4, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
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
                            .height(56.dp)
                            .testTag("scanner_run_button")
                    ) {
                        Text(if (scanStatus.isScanning) "Scanning…" else "Rescan library")
                    }
                }

                // Folder selection UI appears ONLY in Select folders mode
                if (isSelectedMode) {
                    item(key = "folders_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { showExplorer = true },
                                shape = CircleShape,
                                modifier = Modifier.testTag("scanner_open_explorer_btn")
                            ) {
                                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Browse")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${scanSettings.selectedFolders.size} folders selected",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                TextButton(
                                    onClick = {
                                        if (allSelected) {
                                            onSetSelectedFolders(emptySet())
                                        } else {
                                            val allPaths = discoveredFolders.map {
                                                ScanSettings.displayRelativePath(it.folderPath).ifBlank { it.folderPath }
                                            }.toSet()
                                            onSetSelectedFolders(allPaths)
                                        }
                                    },
                                    enabled = discoveredFolders.isNotEmpty()
                                ) {
                                    Text(if (allSelected) "Clear" else "Select all")
                                }
                            }
                        }
                    }

                    if (scanSettings.selectedFolders.isEmpty()) {
                        item(key = "empty_warning") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("scanner_empty_selected_warning")
                            ) {
                                Text(
                                    text = "Tick at least one folder to show songs in your library.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    }

                    when {
                        isDiscoveringFolders -> item(key = "folders_loading") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                        discoveredFolders.isEmpty() -> item(key = "folders_empty") {
                            Text(
                                text = "No music folders found yet. Tap refresh after granting permissions.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                        else -> itemsIndexed(
                            items = discoveredFolders,
                            key = { idx, f -> "scanner_folder_${f.folderPath}_$idx" }
                        ) { idx, folder ->
                            val relDisplay = ScanSettings.displayRelativePath(folder.folderPath)
                                .ifBlank { folder.folderPath }
                            val key = ScanSettings.canonicalRelativePath(folder.folderPath)
                            val checked = selectedKeys.any { sel -> key == sel || key.startsWith("$sel/") }

                            Surface(
                                shape = segmentedCardShape(idx, discoveredFolders.size, outerCorner = 24.dp, innerCorner = 8.dp),
                                color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 72.dp)
                                    .clickable { onToggleFolder(relDisplay) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { onToggleFolder(relDisplay) }
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = folder.folderName,
                                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${folder.trackCount} tracks · $relDisplay",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.MiddleEllipsis
                                        )
                                    }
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
            isInclusiveMode = true,
            onToggleFolder = onToggleFolder,
            onApplyAndScan = onRunScan,
            onDismiss = {
                showExplorer = false
                onRefreshFolders()
            }
        )
    }
}
