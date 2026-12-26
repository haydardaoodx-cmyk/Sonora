package com.example.feature.tags

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.library.data.db.TagEditHistoryEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.tags.TagEditDraft
import com.example.core.library.tags.TagTools

/**
 * Phase 4 Safe Tag Editor (single & batch with preview, filename↔tag patterns,
 * whitespace/case cleanup, Arabic Mojibake repair, undo history) + Library Health & Duplicates.
 * Original audio files are NEVER modified destructively — edits persist in Sonora's database.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagEditorAndHealthScreen(
    allTracks: List<TrackEntity>,
    initialSelection: List<TrackEntity>,
    history: List<TagEditHistoryEntity>,
    onApplyEdits: (List<Pair<TrackEntity, TagEditDraft>>, () -> Unit) -> Unit,
    onUndoBatch: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val targets = remember(initialSelection, allTracks) {
        if (initialSelection.isNotEmpty()) initialSelection else allTracks.take(1)
    }
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Editor, 1 = Health, 2 = Undo
    val first = targets.firstOrNull()

    var title by remember(first) { mutableStateOf(if (targets.size == 1) first?.title.orEmpty() else "") }
    var artist by remember(first) { mutableStateOf(if (targets.size == 1) first?.artist.orEmpty() else "") }
    var album by remember(first) { mutableStateOf(if (targets.size == 1) first?.album.orEmpty() else "") }
    var genre by remember(first) { mutableStateOf(if (targets.size == 1) first?.genre.orEmpty() else "") }
    var yearStr by remember(first) { mutableStateOf(if (targets.size == 1) first?.year?.toString().orEmpty() else "") }
    var pattern by remember { mutableStateOf("%track% - %artist% - %title%") }
    var feedback by remember { mutableStateOf<String?>(null) }

    val health = remember(allTracks) { TagTools.analyzeHealth(allTracks) }
    val historyBatches = remember(history) { history.groupBy { it.batchId }.entries.sortedByDescending { it.key } }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Tag Editor & Health") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tag_editor_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = activeTab == 0, onClick = { activeTab = 0 }, label = { Text("Edit (${targets.size})") })
                FilterChip(selected = activeTab == 1, onClick = { activeTab = 1 }, label = { Text("Health") })
                FilterChip(selected = activeTab == 2, onClick = { activeTab = 2 }, label = { Text("Undo (${historyBatches.size})") })
            }
            Spacer(Modifier.height(8.dp))

            when (activeTab) {
                0 -> LazyColumn(contentPadding = PaddingValues(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f), shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                "Safe editing mode: changes are stored in Sonora's database with full undo history. Original audio files on disk are never overwritten.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    if (targets.isEmpty()) {
                        item { Text("No tracks indexed yet. Run a scan first.", style = MaterialTheme.typography.bodyMedium) }
                    } else {
                        item {
                            Text(
                                if (targets.size == 1) "Editing: ${targets.first().displayName}"
                                else "Batch editing ${targets.size} selected tracks (blank fields remain unchanged)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        item { OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(artist, { artist = it }, label = { Text("Artist") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(album, { album = it }, label = { Text("Album") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(genre, { genre = it }, label = { Text("Genre") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(yearStr, { yearStr = it }, label = { Text("Year") }, singleLine = true, modifier = Modifier.width(100.dp))
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                AssistChip(
                                    onClick = {
                                        title = TagTools.cleanupWhitespaceAndCase(title, titleCase = true)
                                        artist = TagTools.cleanupWhitespaceAndCase(artist, titleCase = true)
                                        album = TagTools.cleanupWhitespaceAndCase(album, titleCase = true)
                                        feedback = "Cleaned whitespace & title case (preview ready)"
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null) },
                                    label = { Text("Clean Case") }
                                )
                                AssistChip(
                                    onClick = {
                                        title = TagTools.repairArabicMojibake(title)
                                        artist = TagTools.repairArabicMojibake(artist)
                                        album = TagTools.repairArabicMojibake(album)
                                        feedback = "Applied Arabic Windows-1256 repair check"
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Translate, null) },
                                    label = { Text("Fix Arabic") }
                                )
                            }
                        }
                        item { HorizontalDivider() }
                        item {
                            OutlinedTextField(
                                value = pattern,
                                onValueChange = { pattern = it },
                                label = { Text("Filename ↔ Tag pattern") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val parsed = targets.firstOrNull()?.let { TagTools.parseFilenameToTags(it.filePath, pattern) }
                                        if (parsed != null) {
                                            parsed.title?.let { title = it }
                                            parsed.artist?.let { artist = it }
                                            parsed.album?.let { album = it }
                                            parsed.genre?.let { genre = it }
                                            parsed.year?.let { yearStr = it.toString() }
                                            feedback = "Extracted fields from filename into preview"
                                        } else {
                                            feedback = "Pattern did not match filename"
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Filename → Tags") }
                                OutlinedButton(
                                    onClick = {
                                        val preview = targets.firstOrNull()?.let { TagTools.formatTagsToFilename(it, pattern) }
                                        feedback = preview?.let { "Preview name: $it" }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Tags → Preview") }
                            }
                        }
                        feedback?.let { msg ->
                            item { Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                        }
                        item {
                            Button(
                                onClick = {
                                    val draft = TagEditDraft(
                                        title = title.takeIf { it.isNotBlank() },
                                        artist = artist.takeIf { it.isNotBlank() },
                                        album = album.takeIf { it.isNotBlank() },
                                        genre = genre.takeIf { it.isNotBlank() },
                                        year = yearStr.toIntOrNull()
                                    )
                                    onApplyEdits(targets.map { it to draft }) {
                                        feedback = "Saved safely to ${targets.size} track(s). Undo available in Undo tab."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("tag_apply_button")
                            ) { Text("Apply Safely to ${targets.size} Track(s)") }
                        }
                    }
                }

                1 -> LazyColumn(contentPadding = PaddingValues(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { HealthCard("Missing Artist", "${health.missingArtist.size} tracks") }
                    item { HealthCard("Missing Album", "${health.missingAlbum.size} tracks") }
                    item { HealthCard("Missing Genre", "${health.missingGenre.size} tracks") }
                    item { HealthCard("Missing Year", "${health.missingYear.size} tracks") }
                    item { HealthCard("Low-Bitrate Lossy (<128 kbps)", "${health.lowBitrateLossy.size} tracks") }
                    item { HealthCard("Duplicate Groups (never auto-deleted)", "${health.duplicateGroups.size} groups") }
                    if (health.inconsistentArtists.isNotEmpty()) {
                        item {
                            Text("Inconsistent Artist Spellings", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        items(health.inconsistentArtists) { (_, variants) ->
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                                Text(variants.joinToString("  /  "), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                            }
                        }
                    }
                    if (health.duplicateGroups.isNotEmpty()) {
                        item { Text("Duplicates Preview", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary) }
                        items(health.duplicateGroups.take(15)) { group ->
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${group.size} copies: ${group.first().title}", style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    group.forEach { g ->
                                        Text(g.filePath.ifBlank { g.displayName }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> LazyColumn(contentPadding = PaddingValues(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (historyBatches.isEmpty()) {
                        item { Text("No tag edits yet. Undoable batches appear here after editing.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(historyBatches, key = { it.key }) { (batchId, items) ->
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("${items.size} track(s) edited", style = MaterialTheme.typography.titleSmall)
                                        Text("Prev: ${items.first().prevTitle}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    }
                                    OutlinedButton(onClick = { onUndoBatch(batchId) }) {
                                        Icon(Icons.AutoMirrored.Rounded.Undo, null)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Undo")
                                    }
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
private fun HealthCard(label: String, value: String) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.HealthAndSafety, null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
}
