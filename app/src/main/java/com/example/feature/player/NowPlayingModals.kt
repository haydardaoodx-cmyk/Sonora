package com.example.feature.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.StarHalf
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.designsystem.GlassSurface
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackPlayStatsSummary
import com.example.core.library.tags.TagLibHelper
import com.example.core.library.tags.TagLibSongDetails
import com.example.core.ui.formatDuration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun SonoraRepeatMode.icon(): ImageVector = when (this) {
    SonoraRepeatMode.OFF -> Icons.Rounded.Repeat
    SonoraRepeatMode.ALL -> Icons.Rounded.Repeat
    SonoraRepeatMode.ONE -> Icons.Rounded.RepeatOne
    SonoraRepeatMode.REPEAT_N -> Icons.Rounded.Replay
    SonoraRepeatMode.STOP_AFTER_TRACK -> Icons.Rounded.StopCircle
    SonoraRepeatMode.STOP_AFTER_QUEUE -> Icons.Rounded.PlaylistPlay
}

private fun formatDateTime(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "Never"
    val fmt = SimpleDateFormat("MMM d, yyyy · h:mm a", Locale.getDefault())
    return fmt.format(Date(epochMs))
}

private fun formatTotalListen(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return when {
        h > 0 -> "${h}h ${m}m"
        m > 0 -> "${m}m ${s}s"
        else -> "${s}s"
    }
}

/**
 * Centered spring scale-in Track Stats Popup showing play count, first played,
 * last played, total listening time, and every timestamped play event from Room.
 */
@Composable
fun TrackStatsPopup(
    item: QueueItem,
    stats: TrackPlayStatsSummary,
    events: List<PlayEventEntity>,
    onDismiss: () -> Unit
) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.78f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "stats_popup_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "stats_popup_alpha"
    )

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            ),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .heightIn(max = 580.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = alpha
                }
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Track statistics",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close stats")
                    }
                }

                // 2x2 summary grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatTile("Plays", stats.playCount.toString(), Modifier.weight(1f))
                    StatTile("Listening time", formatTotalListen(stats.totalListenMs), Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatTile("First played", formatDateTime(stats.firstPlayedAtMs), Modifier.weight(1f))
                    StatTile("Last played", formatDateTime(stats.lastPlayedAtMs), Modifier.weight(1f))
                }

                Text(
                    text = "Play history (counted at 50% or 4 min)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )

                if (events.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = "No completed plays logged yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(events, key = { _, e -> e.id }) { idx, event ->
                            Surface(
                                shape = segmentedCardShape(idx, events.size, 18.dp, 6.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = formatDateTime(event.playedAtMs),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatDuration(event.durationPlayedMs),
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = SonoraMonoFont),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.76f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Long-press Repeat Mode picker offering all 6 modes + stepper for Repeat N times.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepeatModeSheet(
    currentMode: SonoraRepeatMode,
    repeatNCount: Int,
    repeatRemaining: Int,
    onSelectMode: (SonoraRepeatMode) -> Unit,
    onChangeN: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Repeat & stop mode",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            SonoraRepeatMode.entries.forEachIndexed { idx, mode ->
                val selected = mode == currentMode
                Surface(
                    shape = segmentedCardShape(idx, SonoraRepeatMode.entries.size, 22.dp, 8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { onSelectMode(mode) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = mode.icon(),
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurface
                            )
                            if (mode == SonoraRepeatMode.REPEAT_N && selected) {
                                Text(
                                    text = "$repeatRemaining remaining of $repeatNCount",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                )
                            }
                        }
                        if (selected) {
                            Icon(Icons.Rounded.Check, contentDescription = "Active", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Stepper for N times
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Repeat count (N)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = { onChangeN((repeatNCount - 1).coerceAtLeast(2)) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease repeat count")
                        }
                        Text(
                            text = repeatNCount.toString(),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = SonoraMonoFont),
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        IconButton(onClick = { onChangeN((repeatNCount + 1).coerceAtMost(99)) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase repeat count")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Organize Sheet: timestamped bookmarks (jump on tap), tags, notes, moods,
 * half-star rating, A-B loop, sleep timer, and JSON backup shortcut.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizeTrackSheet(
    item: QueueItem,
    playback: PlaybackUiState,
    rating: Float,
    bookmarks: List<BookmarkEntity>,
    allTags: List<TagEntity>,
    assignedTagIds: Set<Long>,
    allMoods: List<MoodEntity>,
    assignedMoodIds: Set<Long>,
    notes: List<NoteEntity>,
    onSetRating: (Float) -> Unit,
    onAddBookmark: (Long, String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleTag: (Long) -> Unit,
    onCreateTag: (String) -> Unit,
    onToggleMood: (Long) -> Unit,
    onAddNote: (String, Long?) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onSetLoopA: () -> Unit,
    onSetLoopB: () -> Unit,
    onClearLoop: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenBackup: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var bookmarkLabel by remember { mutableStateOf("") }
    var noteInput by remember { mutableStateOf("") }
    var tagInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Organize",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Half-star rating
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Rating", style = MaterialTheme.typography.titleSmall)
                        Text("${String.format(Locale.US, "%.1f", rating)} / 5.0", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        for (star in 1..5) {
                            val icon = when {
                                rating >= star -> Icons.Rounded.Star
                                rating >= star - 0.5f -> Icons.Rounded.StarHalf
                                else -> Icons.Rounded.StarBorder
                            }
                            IconButton(
                                onClick = {
                                    val next = when {
                                        rating == star.toFloat() -> star - 0.5f
                                        rating == star - 0.5f -> 0f
                                        else -> star.toFloat()
                                    }
                                    onSetRating(next)
                                }
                            ) {
                                Icon(icon, contentDescription = "Rate $star stars", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                            }
                        }
                    }
                }
            }

            // A-B Loop & Sleep timer quick bar
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Loop, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Text("A-B Loop", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(modifier = Modifier.weight(1f))
                        val aLabel = playback.loopStartMs?.let(::formatDuration) ?: "--:--"
                        val bLabel = playback.loopEndMs?.let(::formatDuration) ?: "--:--"
                        Text("$aLabel → $bLabel", style = MaterialTheme.typography.labelMedium.copy(fontFamily = SonoraMonoFont))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(onClick = onSetLoopA, modifier = Modifier.weight(1f)) { Text("Set A") }
                        FilledTonalButton(onClick = onSetLoopB, modifier = Modifier.weight(1f)) { Text("Set B") }
                        TextButton(onClick = onClearLoop) { Text("Clear") }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { onDismiss(); onOpenSleepTimer() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sleep timer")
                        }
                        FilledTonalButton(
                            onClick = { onDismiss(); onOpenBackup() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("JSON Backup")
                        }
                    }
                }
            }

            // Timestamped Bookmarks (jump on tap)
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bookmarks (${formatDuration(playback.positionMs)})", style = MaterialTheme.typography.titleSmall)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bookmarkLabel,
                            onValueChange = { bookmarkLabel = it },
                            placeholder = { Text("Chorus, solo, quote...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = {
                            onAddBookmark(playback.positionMs, bookmarkLabel.ifBlank { "Bookmark" })
                            bookmarkLabel = ""
                        }) {
                            Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save bookmark")
                        }
                    }
                    bookmarks.forEach { bm ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeekTo(bm.positionMs) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatDuration(bm.positionMs),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = SonoraMonoFont),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = bm.note,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteBookmark(bm.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete bookmark", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }

            // Moods
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Moods", style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    allMoods.forEach { mood ->
                        FilterChip(
                            selected = mood.id in assignedMoodIds,
                            onClick = { onToggleMood(mood.id) },
                            label = { Text(mood.name) }
                        )
                    }
                }
            }

            // Tags
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tags", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = tagInput,
                        onValueChange = { tagInput = it },
                        placeholder = { Text("Add tag") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(onClick = {
                        if (tagInput.isNotBlank()) {
                            onCreateTag(tagInput.trim())
                            tagInput = ""
                        }
                    }) { Text("Add") }
                }
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    allTags.forEach { tag ->
                        FilterChip(
                            selected = tag.id in assignedTagIds,
                            onClick = { onToggleTag(tag.id) },
                            label = { Text(tag.name) }
                        )
                    }
                }
            }

            // Timestamped Notes
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Notes", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it },
                            placeholder = { Text("Note at ${formatDuration(playback.positionMs)}") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = {
                            if (noteInput.isNotBlank()) {
                                onAddNote(noteInput.trim(), playback.positionMs)
                                noteInput = ""
                            }
                        }) { Text("Save") }
                    }
                    notes.forEach { note ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = note.timestampMs != null) {
                                    note.timestampMs?.let(onSeekTo)
                                }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                note.timestampMs?.let {
                                    Text(formatDuration(it), style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont), color = MaterialTheme.colorScheme.primary)
                                }
                                Text(note.body, style = MaterialTheme.typography.bodyMedium)
                            }
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Song Info Sheet backed directly by TagLib (`io.github.kyant0:taglib`).
 * Tapping Artist, Album, Year, Genre, Mood, or Composer jumps straight to its library page.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongInfoTagLibSheet(
    item: QueueItem,
    genre: String,
    composer: String,
    assignedMoodNames: List<String>,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenYear: (Int) -> Unit,
    onOpenGenre: (String) -> Unit,
    onOpenComposer: (String) -> Unit,
    onOpenMood: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var details by remember(item.contentUri) { mutableStateOf<TagLibSongDetails?>(null) }

    LaunchedEffect(item.contentUri) {
        details = TagLibHelper.readDetails(context, item.contentUri, item.formatExtension)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Song info (TagLib)",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Quick tappable taxonomy chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (item.artist.isNotBlank()) {
                    FilterChip(selected = true, onClick = { onDismiss(); onOpenArtist(item.artist) }, label = { Text("Artist: ${item.artist}") })
                }
                if (item.album.isNotBlank()) {
                    FilterChip(selected = true, onClick = { onDismiss(); onOpenAlbum(item.album) }, label = { Text("Album: ${item.album}") })
                }
                item.year?.takeIf { it > 0 }?.let { y ->
                    FilterChip(selected = true, onClick = { onDismiss(); onOpenYear(y) }, label = { Text("Year: $y") })
                }
                if (genre.isNotBlank()) {
                    FilterChip(selected = true, onClick = { onDismiss(); onOpenGenre(genre) }, label = { Text("Genre: $genre") })
                }
                if (composer.isNotBlank()) {
                    FilterChip(selected = true, onClick = { onDismiss(); onOpenComposer(composer) }, label = { Text("Composer: $composer") })
                }
                assignedMoodNames.forEach { mood ->
                    FilterChip(selected = true, onClick = { onDismiss(); onOpenMood(mood) }, label = { Text("Mood: $mood") })
                }
            }

            // Technical Audio Properties from TagLib
            val d = details
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Audio properties", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    InfoRow("Format", d?.mimeType ?: item.formatExtension.uppercase().ifBlank { "Audio" })
                    InfoRow("Bitrate", "${d?.bitrateKbps ?: item.bitrateKbps ?: 0} kbps")
                    InfoRow("Sample rate", "${d?.sampleRateHz ?: item.sampleRateHz ?: 0} Hz")
                    InfoRow("Channels", "${d?.channels ?: 2}")
                    InfoRow("Duration", d?.durationSec?.let { formatDuration(it * 1000L) } ?: formatDuration(item.durationMs))
                    d?.fileSizeBytes?.let { bytes ->
                        InfoRow("File size", String.format(Locale.US, "%.2f MB", bytes / (1024f * 1024f)))
                    }
                    InfoRow("Embedded cover", if (d?.hasEmbeddedCover == true) "Yes" else "No")
                    if (item.filePath.isNotBlank()) {
                        InfoRow("Path", item.filePath)
                    }
                }
            }

            // Complete raw TagLib metadata map
            Text("Embedded tags", style = MaterialTheme.typography.titleSmall)
            if (d == null) {
                Text("Reading file tags via TagLib...", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else if (d.tags.isEmpty()) {
                Text(d.errorMessage ?: "No embedded tags reported by TagLib.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                d.tags.forEachIndexed { idx, (k, v) ->
                    Surface(
                        shape = segmentedCardShape(idx, d.tags.size, 18.dp, 6.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    when (k.lowercase()) {
                                        "artist", "albumartist", "album artist" -> { onDismiss(); onOpenArtist(v) }
                                        "album" -> { onDismiss(); onOpenAlbum(v) }
                                        "genre" -> { onDismiss(); onOpenGenre(v) }
                                        "composer" -> { onDismiss(); onOpenComposer(v) }
                                        "date", "year" -> v.take(4).toIntOrNull()?.let { onDismiss(); onOpenYear(it) }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(k, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(v, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f))
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = SonoraMonoFont, fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
