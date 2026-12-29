package com.example.feature.more

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.library.scanner.ExplorerFolderEntry
import com.example.core.library.scanner.FileSystemMusicScanner

/**
 * In-app mini file explorer displaying only internal-storage folders that contain music
 * files (directly or nested). Powered by `MANAGE_EXTERNAL_STORAGE` with an inline prompt
 * to grant All Files Access right inside the sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicFolderExplorerSheet(
    selectedFolders: Set<String>,
    isInclusiveMode: Boolean,
    onToggleFolder: (String) -> Unit,
    onApplyAndScan: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val rootPath = remember { FileSystemMusicScanner.storageRoot().absolutePath.trimEnd('/') }
    var hasAccess by remember { mutableStateOf(FileSystemMusicScanner.hasAllFilesAccess()) }
    var loading by remember { mutableStateOf(true) }
    var explorerIndex by remember { mutableStateOf<Map<String, List<ExplorerFolderEntry>>>(emptyMap()) }
    var currentPath by remember { mutableStateOf(rootPath) }
    var refreshTick by remember { mutableStateOf(0) }

    LaunchedEffect(hasAccess, refreshTick) {
        hasAccess = FileSystemMusicScanner.hasAllFilesAccess()
        if (!hasAccess) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        explorerIndex = FileSystemMusicScanner.buildExplorerIndex(respectNoMedia = false)
        loading = false
    }

    val breadcrumbs = remember(currentPath, rootPath) {
        val list = mutableListOf(rootPath to "Storage")
        if (currentPath != rootPath && currentPath.startsWith(rootPath)) {
            val rel = currentPath.removePrefix(rootPath).trim('/')
            var acc = rootPath
            rel.split('/').filter { it.isNotBlank() }.forEach { seg ->
                acc = "$acc/$seg"
                list.add(acc to seg)
            }
        }
        list
    }

    val entries = remember(explorerIndex, currentPath) {
        explorerIndex[currentPath].orEmpty()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 640.dp)
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (currentPath != rootPath) {
                        IconButton(onClick = {
                            currentPath = currentPath.substringBeforeLast('/', missingDelimiterValue = rootPath)
                                .ifBlank { rootPath }
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Up folder")
                        }
                    }
                    Column {
                        Text(
                            text = "Music Folder Explorer",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Tick folders to scan (includes subfolders)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close explorer")
                }
            }

            if (!hasAccess) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Security,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Allow All Files Access",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Grants direct browsing of internal storage music folders, fast indexing, sidecar .lrc lyrics discovery, and the Music/.thumbnail artwork cache.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        val intent = Intent(
                                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        )
                                        runCatching { context.startActivity(intent) }.onFailure {
                                            runCatching {
                                                context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("explorer_grant_all_files_btn")
                            ) {
                                Text("Open Settings")
                            }
                            FilledTonalButton(onClick = {
                                hasAccess = FileSystemMusicScanner.hasAllFilesAccess()
                                refreshTick++
                            }) {
                                Text("Refresh")
                            }
                        }
                    }
                }
                return@Column
            }

            // Breadcrumbs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                breadcrumbs.forEachIndexed { idx, (path, label) ->
                    Surface(
                        shape = CircleShape,
                        color = if (idx == breadcrumbs.lastIndex) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = { currentPath = path }
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (idx == breadcrumbs.lastIndex) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            maxLines = 1
                        )
                    }
                    if (idx < breadcrumbs.lastIndex) {
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Folder list
            Box(modifier = Modifier.weight(1f, fill = true).fillMaxWidth()) {
                when {
                    loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator()
                            Text("Finding music folders…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    entries.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("No music subfolders here", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { refreshTick++ }) { Text("Rescan storage") }
                        }
                    }
                    else -> AnimatedContent(
                        targetState = currentPath to entries,
                        transitionSpec = {
                            (slideInHorizontally(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)) { it / 4 } + fadeIn())
                                .togetherWith(slideOutHorizontally { -it / 4 } + fadeOut())
                        },
                        label = "explorer_path"
                    ) { (_, list) ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            itemsIndexed(list, key = { _, e -> e.path }) { idx, entry ->
                                val relDisplay = ScanSettings.displayRelativePath(entry.path).ifBlank { entry.path }
                                val entryKey = ScanSettings.canonicalRelativePath(entry.path)
                                val isChecked = selectedFolders.any { sel ->
                                    val sk = ScanSettings.canonicalRelativePath(sel)
                                    sk.isNotBlank() && (entryKey == sk || entryKey.startsWith("$sk/"))
                                }
                                Surface(
                                    shape = segmentedCardShape(idx, list.size, 20.dp, 6.dp),
                                    color = if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    onClick = {
                                        if (entry.hasMusicSubfolders) currentPath = entry.path
                                        else onToggleFolder(relDisplay)
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { onToggleFolder(relDisplay) }
                                        )
                                        Icon(
                                            imageVector = if (entry.hasMusicSubfolders) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                        Spacer(Modifier.width(2.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = entry.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val meta = buildString {
                                                append("${entry.totalAudioCount} ${if (entry.totalAudioCount == 1) "song" else "songs"}")
                                                if (entry.directAudioCount > 0 && entry.hasMusicSubfolders) {
                                                    append(" (${entry.directAudioCount} here)")
                                                }
                                                if (entry.hasNoMedia) append(" • .nomedia")
                                            }
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                        if (entry.hasMusicSubfolders) {
                                            IconButton(onClick = { currentPath = entry.path }) {
                                                Icon(
                                                    Icons.Rounded.ChevronRight,
                                                    contentDescription = "Open ${entry.name}"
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

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${selectedFolders.size} selected",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onApplyAndScan()
                        onDismiss()
                    },
                    shape = CircleShape,
                    modifier = Modifier.testTag("explorer_apply_scan_btn")
                ) {
                    Text("Apply & Scan")
                }
            }
        }
    }
}
