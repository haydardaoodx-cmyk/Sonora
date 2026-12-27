package com.example.feature.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AssistChip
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.PlaylistFolderEntity
import com.example.core.library.data.db.PlaylistMetaEntity
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.playlists.PlaylistFileFormat
import com.example.core.ui.FormatUtils
import com.example.core.ui.SonoraArtwork
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlbumDetailSheet(
    album: AlbumSummary,
    albumTracks: List<TrackEntity>,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onMetadataClick: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sorted = remember(albumTracks) {
        albumTracks.sortedWith(compareBy({ it.discNumber ?: 1 }, { it.trackNumber ?: 999 }, { it.title }))
    }
    val byDisc = remember(sorted) { sorted.groupBy { it.discNumber ?: 1 } }
    val rep = sorted.firstOrNull()
    val formats = remember(sorted) { sorted.map { it.formatExtension.uppercase() }.distinct().filter { it.isNotBlank() } }
    val genres = remember(sorted) { sorted.map { it.genre }.distinct().filter { it.isNotBlank() }.take(4) }
    val tokens = SonoraTheme.tokens
    val artShape = remember(tokens.themeConfig.shapeTargets.albumArt, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(tokens.themeConfig.shapeTargets.albumArt, tokens.themeConfig.cornerScale)
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SonoraArtwork(
                    contentUri = rep?.contentUri,
                    filePath = rep?.filePath,
                    albumId = rep?.albumId,
                    contentDescription = album.album,
                    shape = artShape,
                    iconSize = 36.dp,
                    maxDecodePx = 384,
                    modifier = Modifier.size(92.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(album.album, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    val artistText = album.albumArtist.ifBlank { "Various Artists" }
                    Text(
                        artistText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (onMetadataClick != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = if (onMetadataClick != null) Modifier.clickable { onDismiss(); onMetadataClick(artistText) } else Modifier
                    )
                    Text(
                        listOfNotNull(
                            album.maxYear?.toString(),
                            "${sorted.size} tracks",
                            FormatUtils.formatDuration(album.totalDurationMs),
                            formats.joinToString("/")
                        ).filter { it.isNotBlank() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (onMetadataClick != null && (genres.isNotEmpty() || album.maxYear != null || formats.isNotEmpty())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    album.maxYear?.let { y ->
                        AssistChip(onClick = { onDismiss(); onMetadataClick(y.toString()) }, label = { Text(y.toString()) })
                    }
                    genres.forEach { g ->
                        AssistChip(onClick = { onDismiss(); onMetadataClick(g) }, label = { Text(g) })
                    }
                    formats.forEach { f ->
                        AssistChip(onClick = { onDismiss(); onMetadataClick(f) }, label = { Text(f) })
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { onPlayFromList(sorted, 0); onDismiss() },
                    modifier = Modifier.weight(1f).testTag("album_play_all")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Play All")
                }
                OutlinedButton(
                    onClick = { onPlayFromList(sorted.shuffled(), 0); onDismiss() },
                    modifier = Modifier.weight(1f).testTag("album_shuffle")
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }
            HorizontalDivider()
            LazyColumn(
                modifier = Modifier.fillMaxWidth().height(320.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                byDisc.forEach { (disc, list) ->
                    if (byDisc.size > 1) {
                        item(key = "disc_$disc") {
                            Text(
                                "Disc $disc",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
                            )
                        }
                    }
                    itemsIndexed(list, key = { _, t -> t.id }) { _, track ->
                        val globalIdx = sorted.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.small)
                                .clickable { onPlayFromList(sorted, globalIdx); onDismiss() }
                                .padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = (track.trackNumber ?: (globalIdx + 1)).toString().padStart(2, '0'),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(30.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(track.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (track.artist.isNotBlank() && track.artist != album.albumArtist) {
                                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                }
                            }
                            Text(
                                FormatUtils.formatDuration(track.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ArtistDetailSheet(
    artist: ArtistSummary,
    artistTracks: List<TrackEntity>,
    personalByFp: Map<String, TrackPersonalStateEntity> = emptyMap(),
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onMetadataClick: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokens = SonoraTheme.tokens
    val artistShape = remember(tokens.themeConfig.shapeTargets.artistImage, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(tokens.themeConfig.shapeTargets.artistImage, tokens.themeConfig.cornerScale)
    }
    val albums = remember(artistTracks) {
        artistTracks.groupBy { it.album.ifBlank { "Singles" } }.entries.sortedBy { it.key.lowercase() }
    }
    val totalDurationMs = remember(artistTracks) { artistTracks.sumOf { it.durationMs } }
    val totalPlays = remember(artistTracks, personalByFp) {
        artistTracks.sumOf { personalByFp[it.fingerprint]?.playCount ?: 0 }
    }
    val yearRange = remember(artistTracks) {
        val years = artistTracks.mapNotNull { it.year }.filter { it > 0 }
        when {
            years.isEmpty() -> null
            years.min() == years.max() -> years.min().toString()
            else -> "${years.min()}–${years.max()}"
        }
    }
    val genres = remember(artistTracks) {
        artistTracks.map { it.genre }.filter { it.isNotBlank() }.distinct().take(5)
    }
    val formats = remember(artistTracks) {
        artistTracks.map { it.formatExtension.uppercase() }.filter { it.isNotBlank() }.distinct().take(4)
    }
    val topTracks = remember(artistTracks, personalByFp) {
        artistTracks.sortedByDescending { personalByFp[it.fingerprint]?.playCount ?: 0 }.take(5)
    }
    val rep = artistTracks.firstOrNull()

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Rich Hero Header
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    SonoraArtwork(
                        contentUri = rep?.contentUri,
                        filePath = rep?.filePath,
                        albumId = rep?.albumId,
                        contentDescription = artist.name,
                        shape = artistShape,
                        iconSize = 36.dp,
                        maxDecodePx = 320,
                        modifier = Modifier.size(86.dp)
                    )
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(artist.name, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(
                                "${albums.size} albums",
                                "${artistTracks.size} tracks",
                                yearRange
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Stats Strip
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    ArtistStatPill("Runtime", FormatUtils.formatDuration(totalDurationMs), Modifier.weight(1f))
                    ArtistStatPill("Plays", totalPlays.toString(), Modifier.weight(1f))
                    ArtistStatPill("Formats", formats.joinToString("/").ifBlank { "–" }, Modifier.weight(1f))
                }
            }

            // Tappable genre / format chips
            if (onMetadataClick != null && (genres.isNotEmpty() || formats.isNotEmpty())) {
                item {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        genres.forEach { g ->
                            AssistChip(onClick = { onDismiss(); onMetadataClick(g) }, label = { Text(g) })
                        }
                        formats.forEach { f ->
                            AssistChip(onClick = { onDismiss(); onMetadataClick(f) }, label = { Text(f) })
                        }
                    }
                }
            }

            // Actions
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onPlayFromList(artistTracks, 0); onDismiss() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Play All")
                    }
                    OutlinedButton(
                        onClick = { onPlayFromList(artistTracks.shuffled(), 0); onDismiss() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Shuffle")
                    }
                }
            }

            if (totalPlays > 0 && topTracks.isNotEmpty()) {
                item {
                    Text("Top Played", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                items(topTracks, key = { "top_${it.id}" }) { track ->
                    val idx = artistTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                    val plays = personalByFp[track.fingerprint]?.playCount ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onPlayFromList(artistTracks, idx); onDismiss() }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.album.ifBlank { "Single" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Text("$plays plays", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            albums.forEach { (albumName, tracks) ->
                val albumRep = tracks.firstOrNull()
                item(key = "hdr_$albumName") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clickable {
                                    if (onMetadataClick != null) { onDismiss(); onMetadataClick(albumName) }
                                    else onPlayFromList(tracks, 0)
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SonoraArtwork(
                                contentUri = albumRep?.contentUri,
                                filePath = albumRep?.filePath,
                                albumId = albumRep?.albumId,
                                contentDescription = albumName,
                                shape = MaterialTheme.shapes.small,
                                iconSize = 18.dp,
                                maxDecodePx = 144,
                                modifier = Modifier.size(40.dp)
                            )
                            Column(Modifier.weight(1f)) {
                                Text(albumName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${tracks.size} tracks · ${FormatUtils.formatDuration(tracks.sumOf { it.durationMs })}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                items(tracks, key = { it.id }) { track ->
                    val idx = artistTracks.indexOfFirst { it.id == track.id }.coerceAtLeast(0)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable { onPlayFromList(artistTracks, idx); onDismiss() }
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(track.title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(FormatUtils.formatDuration(track.durationMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(value, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f), maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailSheet(
    playlist: PlaylistSummary,
    meta: PlaylistMetaEntity?,
    folders: List<PlaylistFolderEntity>,
    playlistTracks: List<TrackEntity>,
    allTracks: List<TrackEntity>,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onUpdateDetails: (name: String, desc: String, pinned: Boolean, colorArgb: Long, folderId: Long?) -> Unit,
    onAddTracks: (List<TrackEntity>, (Int, Int) -> Unit) -> Unit,
    onRemoveTrack: (String) -> Unit,
    onExportFormat: suspend (PlaylistFileFormat, Boolean) -> String,
    onDeletePlaylist: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember(playlist.id) { mutableStateOf(playlist.name) }
    var desc by remember(playlist.id) { mutableStateOf(playlist.description) }
    var pinned by remember(playlist.id) { mutableStateOf(playlist.isPinned) }
    var colorArgb by remember(meta) { mutableLongStateOf(meta?.coverColorArgb ?: 0xFFFF9B66) }
    var folderId by remember(meta) { mutableStateOf(meta?.folderId) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var pendingFormat by remember { mutableStateOf(PlaylistFileFormat.M3U8) }
    var showAddPicker by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val content = onExportFormat(pendingFormat, false)
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                }.onSuccess { statusMsg = "Exported ${pendingFormat.label}" }
                    .onFailure { statusMsg = "Export failed" }
            }
        }
    }

    val swatches = listOf(0xFFFF9B66L, 0xFF9CC0FFL, 0xFF83D9A6L, 0xFFFFB1C4L, 0xFFF2C86BL, 0xFFC4C8DEL)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            contentPadding = PaddingValues(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(36.dp).clip(CircleShape).background(Color(colorArgb)))
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Playlist name") }, singleLine = true, modifier = Modifier.weight(1f))
                    IconButton(onClick = { pinned = !pinned }) {
                        Icon(
                            Icons.Rounded.PushPin,
                            contentDescription = "Pin playlist",
                            tint = if (pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            item {
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), maxLines = 2)
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Cover", style = MaterialTheme.typography.labelSmall)
                    swatches.forEach { c ->
                        Box(
                            Modifier.size(if (c == colorArgb) 30.dp else 24.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .clickable { colorArgb = c }
                        )
                    }
                }
            }
            if (folders.isNotEmpty()) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = folderId == null, onClick = { folderId = null }, label = { Text("No folder") })
                        folders.forEach { f ->
                            FilterChip(selected = folderId == f.id, onClick = { folderId = f.id }, label = { Text(f.name) })
                        }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { onUpdateDetails(name, desc, pinned, colorArgb, folderId); statusMsg = "Saved" },
                        modifier = Modifier.weight(1f)
                    ) { Text("Save Details") }
                    OutlinedButton(onClick = { onPlayFromList(playlistTracks, 0); onDismiss() }, enabled = playlistTracks.isNotEmpty()) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Play")
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { showAddPicker = !showAddPicker }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(if (showAddPicker) "Hide Picker" else "Add Tracks")
                    }
                    TextButton(onClick = { onDeletePlaylist(); onDismiss() }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Export:", style = MaterialTheme.typography.labelSmall)
                    PlaylistFileFormat.entries.forEach { fmt ->
                        AssistChip(
                            onClick = {
                                pendingFormat = fmt
                                exportLauncher.launch("${name.ifBlank { "playlist" }}.${fmt.extension}")
                            },
                            label = { Text(fmt.label) }
                        )
                    }
                }
            }
            statusMsg?.let { msg ->
                item { Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
            }
            if (showAddPicker) {
                item { Text("Tap a track to add (duplicates skipped):", style = MaterialTheme.typography.labelMedium) }
                items(allTracks.take(40), key = { "add_${it.id}" }) { t ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable {
                            onAddTracks(listOf(t)) { added, skipped ->
                                statusMsg = if (skipped > 0) "Already in playlist (skipped duplicate)" else "Added ${t.title}"
                            }
                        }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = "Add", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            item { HorizontalDivider() }
            if (playlistTracks.isEmpty()) {
                item { Text("No tracks in this playlist yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            } else {
                itemsIndexed(playlistTracks, key = { idx, t -> "${t.id}_$idx" }) { idx, t ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { onPlayFromList(playlistTracks, idx); onDismiss() }.padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(t.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                        IconButton(onClick = { onRemoveTrack(t.fingerprint) }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabOrderSheet(
    tabOrder: List<String>,
    hiddenTabs: Set<String>,
    labelFor: (String) -> String,
    onApply: (newOrder: List<String>, newHidden: Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var order by remember { mutableStateOf(tabOrder) }
    var hidden by remember { mutableStateOf(hiddenTabs) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Customize Library Tabs", style = MaterialTheme.typography.titleLarge)
            Text("Reorder or hide tabs. Keep at least one visible.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(Modifier.height(340.dp)) {
                itemsIndexed(order, key = { _, key -> key }) { idx, key ->
                    val isHidden = key in hidden
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(labelFor(key), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), color = if (isHidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                        IconButton(
                            onClick = {
                                if (idx > 0) {
                                    val m = order.toMutableList()
                                    val tmp = m[idx - 1]; m[idx - 1] = m[idx]; m[idx] = tmp
                                    order = m
                                }
                            },
                            enabled = idx > 0
                        ) { Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up") }
                        IconButton(
                            onClick = {
                                if (idx < order.lastIndex) {
                                    val m = order.toMutableList()
                                    val tmp = m[idx + 1]; m[idx + 1] = m[idx]; m[idx] = tmp
                                    order = m
                                }
                            },
                            enabled = idx < order.lastIndex
                        ) { Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down") }
                        IconButton(
                            onClick = {
                                hidden = if (isHidden) hidden - key
                                else if (order.size - hidden.size > 1) hidden + key else hidden
                            }
                        ) {
                            Icon(if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle visibility")
                        }
                    }
                }
            }
            Button(onClick = { onApply(order, hidden); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                Text("Save Tab Layout")
            }
        }
    }
}

/**
 * Compact draggable fast scroller showing a floating letter bubble while scrubbing large lists.
 */
@Composable
fun FastScrollerOverlay(
    itemsCount: Int,
    letterAt: (Int) -> String,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    if (itemsCount < 20) return
    val scope = rememberCoroutineScope()
    var activeLetter by remember { mutableStateOf<String?>(null) }

    Box(modifier = modifier.fillMaxHeight().width(34.dp), contentAlignment = Alignment.CenterEnd) {
        activeLetter?.let { ch ->
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = CircleShape,
                shadowElevation = 4.dp,
                modifier = Modifier.padding(end = 36.dp).size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(ch, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(24.dp)
                .pointerInput(itemsCount) {
                    detectVerticalDragGestures(
                        onDragEnd = { activeLetter = null },
                        onDragCancel = { activeLetter = null },
                        onVerticalDrag = { change, _ ->
                            val frac = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val target = (frac * (itemsCount - 1)).toInt().coerceIn(0, itemsCount - 1)
                            activeLetter = letterAt(target).ifBlank { "#" }
                            scope.launch { listState.scrollToItem(target) }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.width(4.dp).height(64.dp).clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            )
        }
    }
}
