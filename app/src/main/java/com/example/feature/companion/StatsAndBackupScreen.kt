package com.example.feature.companion

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.companion.BackupPreview
import com.example.core.companion.ListeningStatsReport
import com.example.core.companion.StatsEngine
import com.example.core.designsystem.ThemeConfig
import com.example.core.library.data.db.PlayEventEntity
import kotlinx.coroutines.launch

/**
 * Combined Phase 7 Listening Statistics (totals, streaks, 28-day heatmap, 24h histogram,
 * format breakdown, recap card, private session, CSV/JSON export) and Single-File JSON
 * Backup & Restore with Preview.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsAndBackupScreen(
    stats: ListeningStatsReport,
    playEvents: List<PlayEventEntity>,
    privateSession: Boolean,
    themeConfig: ThemeConfig,
    onTogglePrivateSession: (Boolean) -> Unit,
    onClearStats: () -> Unit,
    onBuildBackupJson: suspend (ThemeConfig) -> String,
    onPreviewBackup: (String) -> BackupPreview?,
    onRestoreBackup: (String, (Boolean) -> Unit) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Stats, 1 = Backup
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }
    var pendingPreview by remember { mutableStateOf<BackupPreview?>(null) }
    var pendingExportFormat by remember { mutableStateOf("csv") }

    val exportStatsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) {
            val payload = if (pendingExportFormat == "json") StatsEngine.exportJson(playEvents) else StatsEngine.exportCsv(playEvents)
            runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(payload.toByteArray()) } }
                .onSuccess { statusMsg = "Exported stats as ${pendingExportFormat.uppercase()}" }
                .onFailure { statusMsg = "Export failed" }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val json = onBuildBackupJson(themeConfig)
                runCatching { context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } }
                    .onSuccess { statusMsg = "Backup saved to device" }
                    .onFailure { statusMsg = "Backup failed" }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching { context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty() }
                .onSuccess { raw ->
                    val prev = onPreviewBackup(raw)
                    if (prev != null) {
                        pendingRestoreJson = raw
                        pendingPreview = prev
                    } else statusMsg = "Invalid Sonora backup file"
                }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Stats & Backup") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("stats_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(activeTab == 0, { activeTab = 0 }, label = { Text("Listening Stats") })
                FilterChip(activeTab == 1, { activeTab = 1 }, label = { Text("Backup & Restore") })
            }
            statusMsg?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.height(8.dp))

            if (activeTab == 0) {
                LazyColumn(contentPadding = PaddingValues(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Private Session", style = MaterialTheme.typography.titleSmall)
                                    Text("Pause recording plays & history temporarily.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Switch(checked = privateSession, onCheckedChange = onTogglePrivateSession)
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            StatTile("Plays", stats.totalPlays.toString(), Modifier.weight(1f))
                            StatTile("Minutes", "${stats.totalListeningMs / 60_000L}", Modifier.weight(1f))
                            StatTile("Streak", "${stats.currentStreakDays}d", Modifier.weight(1f))
                            StatTile("Best", "${stats.longestStreakDays}d", Modifier.weight(1f))
                        }
                    }
                    item {
                        // 28-day heatmap (4 rows x 7 cols)
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Last 28 Days Heatmap", style = MaterialTheme.typography.titleSmall)
                                val maxCount = (stats.recent28DayCounts.maxOrNull() ?: 1).coerceAtLeast(1)
                                for (row in 0 until 4) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                                        for (col in 0 until 7) {
                                            val count = stats.recent28DayCounts.getOrElse(row * 7 + col) { 0 }
                                            val alpha = if (count == 0) 0.08f else (0.25f + 0.75f * count / maxCount)
                                            Box(
                                                Modifier.weight(1f).aspectRatio(1.4f)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item {
                        // 24-hour listening distribution bars
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Listening by Hour of Day", style = MaterialTheme.typography.titleSmall)
                                val maxH = (stats.byHourOfDay.maxOrNull() ?: 1).coerceAtLeast(1)
                                Row(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom) {
                                    stats.byHourOfDay.forEach { h ->
                                        val frac = (h.toFloat() / maxH).coerceAtLeast(0.06f)
                                        Box(Modifier.weight(1f).fillMaxHeight(frac).clip(RoundedCornerShape(2.dp)).background(MaterialTheme.colorScheme.primary))
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("00h", style = MaterialTheme.typography.labelSmall)
                                    Text("12h", style = MaterialTheme.typography.labelSmall)
                                    Text("23h", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                    if (stats.topArtists.isNotEmpty()) {
                        item { Text("Top Artists Recap", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                        items(stats.topArtists.take(5), key = { "artist_${it.label}" }) { item ->
                            val max = stats.topArtists.first().count.coerceAtLeast(1)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth()) {
                                    Text(item.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    Text("${item.count} plays", style = MaterialTheme.typography.labelSmall)
                                }
                                LinearProgressIndicator(progress = { item.count.toFloat() / max }, modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }
                    if (stats.formatBreakdown.isNotEmpty()) {
                        item { Text("Format Breakdown", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                        items(stats.formatBreakdown, key = { "fmt_${it.label}" }) { fmt ->
                            Row(Modifier.fillMaxWidth()) {
                                Text(fmt.label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Text("${fmt.count} plays", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { pendingExportFormat = "csv"; exportStatsLauncher.launch("sonora_stats.csv") }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Download, null)
                                Spacer(Modifier.width(4.dp))
                                Text("Export CSV")
                            }
                            OutlinedButton(onClick = { pendingExportFormat = "json"; exportStatsLauncher.launch("sonora_stats.json") }, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Download, null)
                                Spacer(Modifier.width(4.dp))
                                Text("Export JSON")
                            }
                        }
                    }
                    item {
                        OutlinedButton(onClick = { onClearStats(); statusMsg = "Cleared listening history" }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.DeleteOutline, null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(6.dp))
                            Text("Clear History", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Portable Single-File Backup", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Includes ratings, favorites, play counts, custom tags, timestamped notes, playlists, EQ presets, offline lyrics, stats, and theme settings—matched by audio fingerprint so data survives renamed files or new phones.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(onClick = { exportBackupLauncher.launch("sonora_backup.json") }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.Backup, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export Backup JSON")
                                }
                                OutlinedButton(onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Rounded.Restore, null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Select Backup to Preview & Restore")
                                }
                            }
                        }
                    }
                    pendingPreview?.let { prev ->
                        item {
                            Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("Backup Preview (v${prev.schemaVersion})", style = MaterialTheme.typography.titleSmall)
                                    Text("Personal states: ${prev.ratingsCount} · Tags: ${prev.tagsCount} · Notes: ${prev.notesCount}", style = MaterialTheme.typography.bodySmall)
                                    Text("Playlists: ${prev.playlistsCount} · EQ Presets: ${prev.eqPresetsCount} · Lyrics: ${prev.lyricsCount}", style = MaterialTheme.typography.bodySmall)
                                    Text("Play events: ${prev.playEventsCount} · Theme included: ${if (prev.hasTheme) "Yes" else "No"}", style = MaterialTheme.typography.bodySmall)
                                    HorizontalDivider()
                                    Button(
                                        onClick = {
                                            pendingRestoreJson?.let { raw ->
                                                onRestoreBackup(raw) { ok ->
                                                    statusMsg = if (ok) "Backup restored successfully!" else "Restore failed"
                                                    pendingPreview = null; pendingRestoreJson = null
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("Confirm Restore") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = modifier) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
