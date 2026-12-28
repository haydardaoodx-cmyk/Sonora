package com.example.feature.tags

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.db.TagEditHistoryEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.tags.LibraryHealthReport
import com.example.core.library.tags.TagEditDraft
import com.example.core.library.tags.TagTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Phase 4 Safe Tag Editor (single & batch with preview, filename↔tag patterns,
 * whitespace/case cleanup, Arabic Mojibake repair, undo history) + Library Health & Duplicates.
 * Health analysis runs lazily on Dispatchers.Default only when the Health tab is opened
 * so opening this screen is instantaneous with zero main-thread lag.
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

    // Lazy background health computation — never blocks screen open!
    var healthReport by remember { mutableStateOf<LibraryHealthReport?>(null) }
    var isAnalyzingHealth by remember { mutableStateOf(false) }
    LaunchedEffect(activeTab, allTracks) {
        if (activeTab == 1) {
            isAnalyzingHealth = true
            val result = withContext(Dispatchers.Default) {
                TagTools.analyzeHealth(allTracks)
            }
            healthReport = result
            isAnalyzingHealth = false
        }
    }

    val historyBatches = remember(history) {
        history.groupBy { it.batchId }.entries.sortedByDescending { it.key }
    }
    val cs = MaterialTheme.colorScheme

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text("Tag Editor & Health", color = cs.onSurface) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("tag_editor_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = cs.onSurface)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    label = { Text("Edit (${targets.size})") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    label = { Text("Health") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
                FilterChip(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    label = { Text("Undo (${historyBatches.size})") },
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
            Spacer(Modifier.height(10.dp))

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    val dir = if (targetState > initialState) 1 else -1
                    (slideInHorizontally(
                        initialOffsetX = { it / 6 * dir },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ) + fadeIn()) togetherWith (slideOutHorizontally(
                        targetOffsetX = { -it / 6 * dir }
                    ) + fadeOut())
                },
                label = "tag_editor_tabs"
            ) { tab ->
                when (tab) {
                    0 -> LazyColumn(
                        contentPadding = PaddingValues(bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Surface(
                                color = cs.secondaryContainer,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    "Safe editing mode: changes are stored in Sonora's database with full undo history. Original audio files on disk are never overwritten.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSecondaryContainer,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                        if (targets.isEmpty()) {
                            item {
                                Text(
                                    "No tracks indexed yet. Run a scan first.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = cs.onSurfaceVariant
                                )
                            }
                        } else {
                            item {
                                Text(
                                    if (targets.size == 1) "Editing: ${targets.first().displayName}"
                                    else "Batch editing ${targets.size} selected tracks (blank fields remain unchanged)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = cs.primary
                                )
                            }
                            item { OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                            item { OutlinedTextField(artist, { artist = it }, label = { Text("Artist") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                            item { OutlinedTextField(album, { album = it }, label = { Text("Album") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(genre, { genre = it }, label = { Text("Genre") }, singleLine = true, modifier = Modifier.weight(1f))
                                    OutlinedTextField(yearStr, { yearStr = it }, label = { Text("Year") }, singleLine = true, modifier = Modifier.width(104.dp))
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
                                        label = { Text("Clean Case") },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                    AssistChip(
                                        onClick = {
                                            title = TagTools.repairArabicMojibake(title)
                                            artist = TagTools.repairArabicMojibake(artist)
                                            album = TagTools.repairArabicMojibake(album)
                                            feedback = "Applied Arabic Windows-1256 repair check"
                                        },
                                        leadingIcon = { Icon(Icons.Rounded.Translate, null) },
                                        label = { Text("Fix Arabic") },
                                        modifier = Modifier.heightIn(min = 48.dp)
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
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) { Text("Filename → Tags") }
                                    OutlinedButton(
                                        onClick = {
                                            val preview = targets.firstOrNull()?.let { TagTools.formatTagsToFilename(it, pattern) }
                                            feedback = preview?.let { "Preview name: $it" }
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                    ) { Text("Tags → Preview") }
                                }
                            }
                            feedback?.let { msg ->
                                item { Text(msg, style = MaterialTheme.typography.labelMedium, color = cs.primary) }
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
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("tag_apply_button")
                                ) { Text("Apply Safely to ${targets.size} Track(s)") }
                            }
                        }
                    }

                    1 -> {
                        val health = healthReport
                        if (health == null || isAnalyzingHealth) {
                            Box(
                                modifier = Modifier.fillMaxSize().padding(bottom = 120.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = cs.surfaceContainerHigh
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.5.dp)
                                        Text("Scanning library health…", color = cs.onSurface)
                                    }
                                }
                            }
                        } else {
                            val summaryCards = listOf(
                                "Missing Artist" to "${health.missingArtist.size} tracks",
                                "Missing Album" to "${health.missingAlbum.size} tracks",
                                "Missing Genre" to "${health.missingGenre.size} tracks",
                                "Missing Year" to "${health.missingYear.size} tracks",
                                "Low-Bitrate Lossy (<128 kbps)" to "${health.lowBitrateLossy.size} tracks",
                                "Duplicate Groups (never auto-deleted)" to "${health.duplicateGroups.size} groups"
                            )
                            LazyColumn(
                                contentPadding = PaddingValues(bottom = 120.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                itemsIndexed(summaryCards) { idx, (label, value) ->
                                    HealthCard(
                                        label = label,
                                        value = value,
                                        shape = segmentedCardShape(idx, summaryCards.size, 22.dp, 6.dp)
                                    )
                                }
                                if (health.inconsistentArtists.isNotEmpty()) {
                                    item {
                                        Text(
                                            "Inconsistent Artist Spellings",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = cs.primary,
                                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                        )
                                    }
                                    itemsIndexed(health.inconsistentArtists) { idx, (_, variants) ->
                                        Surface(
                                            color = cs.surfaceContainer,
                                            shape = segmentedCardShape(idx, health.inconsistentArtists.size, 20.dp, 6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                variants.joinToString("  /  "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurface,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                    }
                                }
                                if (health.duplicateGroups.isNotEmpty()) {
                                    item {
                                        Text(
                                            "Duplicates Preview",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = cs.primary,
                                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                                        )
                                    }
                                    val dupes = health.duplicateGroups.take(15)
                                    itemsIndexed(dupes) { idx, group ->
                                        Surface(
                                            color = cs.surfaceContainer,
                                            shape = segmentedCardShape(idx, dupes.size, 20.dp, 6.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    "${group.size} copies: ${group.first().title}",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                    color = cs.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                group.forEach { g ->
                                                    Text(
                                                        g.filePath.ifBlank { g.displayName },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = cs.onSurfaceVariant,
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

                    2 -> LazyColumn(
                        contentPadding = PaddingValues(bottom = 120.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (historyBatches.isEmpty()) {
                            item {
                                Surface(
                                    color = cs.surfaceContainer,
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        "No tag edits yet. Undoable batches appear here after editing.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = cs.onSurfaceVariant,
                                        modifier = Modifier.padding(18.dp)
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(historyBatches, key = { _, e -> e.key }) { idx, (batchId, items) ->
                                Surface(
                                    color = cs.surfaceContainer,
                                    shape = segmentedCardShape(idx, historyBatches.size, 22.dp, 6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${items.size} track(s) edited",
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = cs.onSurface
                                            )
                                            Text(
                                                "Prev: ${items.first().prevTitle}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onUndoBatch(batchId) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Undo, null, modifier = Modifier.size(18.dp))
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
}

@Composable
private fun HealthCard(label: String, value: String, shape: androidx.compose.ui.graphics.Shape) {
    val cs = MaterialTheme.colorScheme
    Surface(color = cs.surfaceContainer, shape = shape, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.HealthAndSafety, null, tint = cs.primary)
            Spacer(Modifier.width(12.dp))
            Text(label, style = MaterialTheme.typography.bodyMedium, color = cs.onSurface, modifier = Modifier.weight(1f))
            Text(
                value,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = cs.primary
            )
        }
    }
}
