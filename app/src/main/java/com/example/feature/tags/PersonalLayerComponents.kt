package com.example.feature.tags

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.StarHalf
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.TrackTagCrossRef
import com.example.core.ui.FormatUtils
import com.example.core.ui.SonoraArtwork
import kotlin.math.roundToInt

/**
 * Interactive 0.0 to 5.0 half-star rating bar (stored internally as 0..10 half-stars).
 * Tap left edge to clear or tap stars to increment in 0.5-star steps.
 */
@Composable
fun HalfStarRatingBar(
    ratingHalfStars: Int,
    onRatingChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        for (star in 1..5) {
            val fullVal = star * 2
            val halfVal = fullVal - 1
            val icon = when {
                ratingHalfStars >= fullVal -> Icons.Rounded.Star
                ratingHalfStars == halfVal -> Icons.AutoMirrored.Rounded.StarHalf
                else -> Icons.Rounded.StarOutline
            }
            val tint = if (ratingHalfStars >= halfVal) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
            IconButton(
                onClick = {
                    val next = when (ratingHalfStars) {
                        fullVal -> halfVal
                        halfVal -> 0
                        else -> fullVal
                    }
                    onRatingChange(next)
                },
                modifier = Modifier.testTag("star_rating_$star")
            ) {
                Icon(icon, contentDescription = "Rate $star stars", tint = tint)
            }
        }
        Text(
            text = "${ratingHalfStars / 2.0}",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Unified personal-layer bottom sheet for a track: half-star rating, favorite,
 * colored custom tags, moods with intensity slider, and timestamped notes (tap timestamp to seek).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TrackPersonalSheet(
    track: TrackEntity,
    currentPositionMs: Long,
    personalState: TrackPersonalStateEntity?,
    allTags: List<TagEntity>,
    trackTags: List<TrackTagCrossRef>,
    allMoods: List<MoodEntity>,
    trackMoods: List<TrackMoodCrossRef>,
    notes: List<NoteEntity>,
    onToggleFavorite: (Boolean) -> Unit,
    onSetRating: (Int) -> Unit,
    onCreateTag: (String, String, Long) -> Unit,
    onToggleTag: (Long, Boolean) -> Unit,
    onSetMood: (Long, Int) -> Unit,
    onRemoveMood: (Long) -> Unit,
    onAddNote: (String, Long?) -> Unit,
    onDeleteNote: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val attachedTagIds = remember(trackTags, track.fingerprint) {
        trackTags.filter { it.fingerprint == track.fingerprint }.map { it.tagId }.toSet()
    }
    val attachedMoodMap = remember(trackMoods, track.fingerprint) {
        trackMoods.filter { it.fingerprint == track.fingerprint }.associate { it.moodId to it.intensity }
    }
    var newTagName by remember { mutableStateOf("") }
    var newTagColor by remember { mutableLongStateOf(0xFFFF9B66) }
    var newNoteBody by remember { mutableStateOf("") }
    var stampNow by remember { mutableStateOf(true) }
    var selectedMoodId by remember { mutableStateOf<Long?>(null) }
    var moodIntensity by remember { mutableFloatStateOf(70f) }

    val tagColors = listOf(0xFFFF9B66L, 0xFF83D9A6L, 0xFF9CC0FFL, 0xFFFFB1C4L, 0xFFF2C86BL)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(track.title, style = MaterialTheme.typography.titleLarge, maxLines = 1)
                        Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onToggleFavorite(!(personalState?.isFavorite ?: false)) }) {
                        Icon(
                            if (personalState?.isFavorite == true) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (personalState?.isFavorite == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                HalfStarRatingBar(
                    ratingHalfStars = personalState?.ratingHalfStars ?: 0,
                    onRatingChange = onSetRating
                )
            }
            item { HorizontalDivider() }
            item { Text("Moods & Intensity", style = MaterialTheme.typography.titleSmall) }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    allMoods.forEach { mood ->
                        val active = mood.id in attachedMoodMap
                        FilterChip(
                            selected = active,
                            onClick = {
                                if (active) {
                                    onRemoveMood(mood.id)
                                    if (selectedMoodId == mood.id) selectedMoodId = null
                                } else {
                                    selectedMoodId = mood.id
                                    moodIntensity = (attachedMoodMap[mood.id] ?: 70).toFloat()
                                    onSetMood(mood.id, moodIntensity.toInt())
                                }
                            },
                            label = {
                                val pct = attachedMoodMap[mood.id]
                                Text(if (pct != null) "${mood.name} $pct%" else mood.name)
                            }
                        )
                    }
                }
            }
            selectedMoodId?.let { mId ->
                item {
                    Column {
                        Text("Intensity: ${moodIntensity.toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = moodIntensity,
                            onValueChange = { moodIntensity = it },
                            onValueChangeFinished = { onSetMood(mId, moodIntensity.toInt()) },
                            valueRange = 10f..100f
                        )
                    }
                }
            }
            item { HorizontalDivider() }
            item { Text("Custom Tags", style = MaterialTheme.typography.titleSmall) }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    allTags.forEach { tag ->
                        val active = tag.id in attachedTagIds
                        FilterChip(
                            selected = active,
                            onClick = { onToggleTag(tag.id, active) },
                            leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(Color(tag.colorArgb))) },
                            label = { Text(tag.name) }
                        )
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newTagName,
                        onValueChange = { newTagName = it },
                        label = { Text("New tag") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    tagColors.take(3).forEach { c ->
                        Box(
                            Modifier.size(if (c == newTagColor) 26.dp else 20.dp)
                                .clip(CircleShape).background(Color(c)).clickable { newTagColor = c }
                        )
                    }
                    IconButton(onClick = {
                        if (newTagName.isNotBlank()) {
                            onCreateTag(newTagName, "Custom", newTagColor)
                            newTagName = ""
                        }
                    }) { Icon(Icons.Rounded.Add, contentDescription = "Add tag") }
                }
            }
            item { HorizontalDivider() }
            item { Text("Timestamped Notes", style = MaterialTheme.typography.titleSmall) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newNoteBody,
                        onValueChange = { newNoteBody = it },
                        label = { Text(if (stampNow) "Note @ ${FormatUtils.formatDuration(currentPositionMs)}" else "General note") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(selected = stampNow, onClick = { stampNow = !stampNow }, label = { Text("Time") })
                    IconButton(onClick = {
                        if (newNoteBody.isNotBlank()) {
                            onAddNote(newNoteBody, if (stampNow) currentPositionMs else null)
                            newNoteBody = ""
                        }
                    }) { Icon(Icons.Rounded.Add, contentDescription = "Save note") }
                }
            }
            items(notes, key = { it.id }) { note ->
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        note.timestampMs?.let { ts ->
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.clip(MaterialTheme.shapes.small).clickable { onSeekTo(ts) }
                            ) {
                                Text(
                                    FormatUtils.formatDuration(ts),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(note.body, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        IconButton(onClick = { onDeleteNote(note.id) }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

/**
 * Swipe-card tagging session: swipe right to apply the selected mood, swipe left to skip.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SwipeMoodTaggingSheet(
    tracks: List<TrackEntity>,
    moods: List<MoodEntity>,
    onApplyMood: (fingerprint: String, moodId: Long, intensity: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var index by remember { mutableIntStateOf(0) }
    var selectedMood by remember(moods) { mutableStateOf(moods.firstOrNull()) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var appliedCount by remember { mutableIntStateOf(0) }

    val current = tracks.getOrNull(index)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Swipe Mood Tagging", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                Text("$appliedCount tagged", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                moods.take(4).forEach { m ->
                    FilterChip(
                        selected = selectedMood?.id == m.id,
                        onClick = { selectedMood = m },
                        label = { Text(m.name, maxLines = 1) }
                    )
                }
            }
            if (current == null) {
                Text("Session complete! $appliedCount tracks tagged.", style = MaterialTheme.typography.bodyMedium)
                Button(onClick = onDismiss) { Text("Done") }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = MaterialTheme.shapes.extraLarge,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset { IntOffset(dragX.roundToInt(), 0) }
                        .pointerInput(index, selectedMood) {
                            detectHorizontalDragGestures(
                                onDragEnd = {
                                    val mood = selectedMood
                                    if (dragX > 140f && mood != null) {
                                        onApplyMood(current.fingerprint, mood.id, 75)
                                        appliedCount++
                                        index++
                                    } else if (dragX < -140f) {
                                        index++
                                    }
                                    dragX = 0f
                                },
                                onDragCancel = { dragX = 0f },
                                onHorizontalDrag = { _, delta -> dragX += delta }
                            )
                        }
                ) {
                    Column(
                        Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SonoraArtwork(
                            contentUri = current.contentUri,
                            filePath = current.filePath,
                            albumId = current.albumId,
                            contentDescription = current.title,
                            shape = MaterialTheme.shapes.large,
                            iconSize = 48.dp,
                            maxDecodePx = 384,
                            modifier = Modifier.size(160.dp)
                        )
                        Text(current.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(current.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        Text("← Skip   ·   Tag '${selectedMood?.name ?: "Mood"}' →", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { index++ }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Close, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Skip")
                    }
                    Button(
                        onClick = {
                            selectedMood?.let {
                                onApplyMood(current.fingerprint, it.id, 75)
                                appliedCount++
                            }
                            index++
                        },
                        enabled = selectedMood != null,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Tag ${selectedMood?.name ?: ""}")
                    }
                }
            }
        }
    }
}
