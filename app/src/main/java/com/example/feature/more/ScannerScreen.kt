package com.example.feature.more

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.library.data.ScanStatus
import com.example.core.library.data.db.ScanChangeType
import com.example.core.library.data.db.ScanReportEntity
import com.example.core.library.data.db.ScanReportItemEntity
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.ui.FormatUtils
import com.example.core.ui.StatTile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    scanSettings: ScanSettings,
    scanStatus: ScanStatus,
    onBack: () -> Unit,
    onRunScan: () -> Unit,
    onRespectNoMediaChange: (Boolean) -> Unit,
    onMinDurationChange: (Int) -> Unit,
    onMinSizeKbChange: (Int) -> Unit,
    onAddIncluded: (String) -> Unit,
    onRemoveIncluded: (String) -> Unit,
    onAddExcluded: (String) -> Unit,
    onRemoveExcluded: (String) -> Unit,
    onReset: () -> Unit
) {
    BackHandler(onBack = onBack)

    val includePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.lastPathSegment?.substringAfter(':')?.takeIf { it.isNotBlank() }?.let(onAddIncluded)
    }

    val excludePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri?.lastPathSegment?.substringAfter(':')?.takeIf { it.isNotBlank() }?.let(onAddExcluded)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scanner_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("scanner_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back_cd))
                    }
                },
                actions = {
                    TextButton(onClick = onReset) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.settings_reset_section))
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Button(
                        onClick = onRunScan,
                        enabled = !scanStatus.isScanning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scanner_run_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (scanStatus.isScanning) stringResource(R.string.home_scanning)
                            else stringResource(R.string.scanner_run)
                        )
                    }
                }

                if (scanStatus.isScanning) {
                    item {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }

                item {
                    ToggleRowCard(
                        title = stringResource(R.string.scanner_nomedia),
                        description = stringResource(R.string.scanner_nomedia_desc),
                        checked = scanSettings.respectNoMedia,
                        onCheckedChange = onRespectNoMediaChange,
                        testTag = "scanner_nomedia_toggle"
                    )
                }

                item {
                    SliderRowCard(
                        title = stringResource(R.string.scanner_min_duration),
                        valueLabel = "${scanSettings.minDurationSeconds}s",
                        value = scanSettings.minDurationSeconds.toFloat(),
                        range = 0f..120f,
                        onValueChange = { onMinDurationChange(it.toInt()) }
                    )
                }

                item {
                    SliderRowCard(
                        title = stringResource(R.string.scanner_min_size),
                        valueLabel = "${scanSettings.minFileSizeKb} KB",
                        value = scanSettings.minFileSizeKb.toFloat(),
                        range = 0f..1024f,
                        onValueChange = { onMinSizeKbChange(it.toInt()) }
                    )
                }

                item {
                    FolderListCard(
                        title = stringResource(R.string.scanner_included),
                        emptyText = stringResource(R.string.scanner_all_folders),
                        folders = scanSettings.includedFolders.toList().sorted(),
                        addButtonLabel = stringResource(R.string.scanner_add_included),
                        onAdd = { includePicker.launch(null) },
                        onRemove = onRemoveIncluded
                    )
                }

                item {
                    FolderListCard(
                        title = stringResource(R.string.scanner_excluded),
                        emptyText = "None",
                        folders = scanSettings.excludedFolders.toList().sorted(),
                        addButtonLabel = stringResource(R.string.scanner_add_excluded),
                        onAdd = { excludePicker.launch(null) },
                        onRemove = onRemoveExcluded
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderListCard(
    title: String,
    emptyText: String,
    folders: List<String>,
    addButtonLabel: String,
    onAdd: () -> Unit,
    onRemove: (String) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (folders.isEmpty()) {
                Text(
                    emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                folders.forEach { path ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Folder,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            path,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        IconButton(onClick = { onRemove(path) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove folder", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            OutlinedButton(onClick = onAdd) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(addButtonLabel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanReportScreen(
    report: ScanReportEntity?,
    items: List<ScanReportItemEntity>,
    onBack: () -> Unit,
    onRunScan: () -> Unit
) {
    BackHandler(onBack = onBack)
    var selectedFilter by remember { mutableStateOf<String?>(null) }

    val filteredItems = remember(items, selectedFilter) {
        if (selectedFilter == null) items else items.filter { it.changeType == selectedFilter }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.report_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("report_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back_cd))
                    }
                },
                actions = {
                    IconButton(onClick = onRunScan) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.home_scan_now))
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
            if (report == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(R.string.report_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            stringResource(
                                R.string.home_last_scan_fmt,
                                FormatUtils.formatTimestamp(report.finishedAtMs)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile(report.addedCount.toString(), stringResource(R.string.report_added), Modifier.weight(1f))
                            StatTile(report.movedCount.toString(), stringResource(R.string.report_moved), Modifier.weight(1f))
                            StatTile(report.missingCount.toString(), stringResource(R.string.report_missing), Modifier.weight(1f))
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatTile(report.changedCount.toString(), stringResource(R.string.report_changed), Modifier.weight(1f))
                            StatTile(report.unreadableCount.toString(), stringResource(R.string.report_unreadable), Modifier.weight(1f))
                            StatTile(report.totalIndexed.toString(), "Indexed", Modifier.weight(1f))
                        }
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedFilter == null,
                                    onClick = { selectedFilter = null },
                                    label = { Text("All (${items.size})") }
                                )
                            }
                            items(ScanChangeType.entries) { type ->
                                FilterChip(
                                    selected = selectedFilter == type.value,
                                    onClick = { selectedFilter = type.value },
                                    label = {
                                        Text(
                                            when (type) {
                                                ScanChangeType.ADDED -> stringResource(R.string.report_added)
                                                ScanChangeType.CHANGED -> stringResource(R.string.report_changed)
                                                ScanChangeType.MOVED -> stringResource(R.string.report_moved)
                                                ScanChangeType.MISSING -> stringResource(R.string.report_missing)
                                                ScanChangeType.UNREADABLE -> stringResource(R.string.report_unreadable)
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }
                    items(filteredItems, key = { it.id }) { row ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(row.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text(row.changeType.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                if (row.detail.isNotBlank()) {
                                    Text(row.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(row.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ToggleRowCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
private fun SliderRowCard(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(valueLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Slider(value = value, onValueChange = onValueChange, valueRange = range)
        }
    }
}
