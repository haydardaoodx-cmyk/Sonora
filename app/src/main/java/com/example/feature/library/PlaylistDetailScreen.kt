package com.example.feature.library

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import com.example.core.library.sorting.subtitleLine
import com.example.core.ui.AddToPlaylistSheet
import com.example.core.ui.ConfirmRemoveSongsDialog
import com.example.core.ui.SonoraEmptyState
import com.example.core.ui.SonoraSelectionActionBar
import com.example.core.ui.SonoraSortPill
import com.example.core.ui.SonoraTrackRow
import com.example.core.ui.formatDuration
import com.example.core.ui.shareTracks
import com.example.ui.SonoraViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.io.File

/**
 * Target for the dedicated full-screen PlaylistDetailScreen.
 */
sealed interface PlaylistDetailTarget {
    data class User(val playlistId: Long) : PlaylistDetailTarget
    data class System(val id: String, val title: String) : PlaylistDetailTarget
}

/**
 * Dedicated full-screen Playlist page (never a cramped bottom sheet):
 * - Dynamic 2x2 album art collage of the first 4 songs OR user-picked gallery photo
 *   via Android Photo Picker (zero storage permissions; persisted in app internal storage)
 * - Live smart playlist evaluation badge & tracks
 * - Play / Shuffle controls, universal SonoraSortPill, drag-to-reorder for manual playlists
 * - Long-press multi-select + floating action bar + delete playlist confirmation
 */
@Composable
fun PlaylistDetailScreen(
    target: PlaylistDetailTarget,
    allTracks: List<TrackEntity>,
    playlists: List<PlaylistSummary>,
    resolvedSmartTracks: Map<Long, List<TrackEntity>>,
    playlistCoverTracks: Map<Long, List<TrackEntity>>,
    favoriteFps: Set<String>,
    settings: SonoraSettings,
    viewModel: SonoraViewModel,
    currentTrackId: Long?,
    bottomPadding: Dp,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onSetSort: (String, ListSortOption) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenTagEditor: (List<TrackEntity>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val isUser = target is PlaylistDetailTarget.User
    val userPlaylist = if (target is PlaylistDetailTarget.User) {
        playlists.firstOrNull { it.id == target.playlistId }
    } else null

    val personalStates by viewModel.hub.personalStates.collectAsStateWithLifecycle()
    val playEvents by viewModel.hub.playEvents.collectAsStateWithLifecycle()
    val trackByFp = remember(allTracks) { allTracks.associateBy { it.fingerprint } }

    val manualRefs by remember(target) {
        if (target is PlaylistDetailTarget.User) {
            viewModel.hub.observePlaylistTrackRefs(target.playlistId)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val baseTracks: List<TrackEntity> = when (target) {
        is PlaylistDetailTarget.User -> {
            if (userPlaylist?.isSmart == true) {
                resolvedSmartTracks[target.playlistId].orEmpty()
            } else {
                remember(manualRefs, trackByFp) {
                    manualRefs.sortedBy { it.position }.mapNotNull { trackByFp[it.fingerprint] }
                }
            }
        }
        is PlaylistDetailTarget.System -> when (target.id) {
            "favorites" -> remember(allTracks, favoriteFps) { allTracks.filter { it.fingerprint in favoriteFps } }
            "most_played" -> remember(personalStates, trackByFp) {
                personalStates.filter { it.playCount > 0 }
                    .sortedByDescending { it.playCount }
                    .mapNotNull { trackByFp[it.fingerprint] }
            }
            "history" -> remember(playEvents, trackByFp) {
                val seen = HashSet<String>()
                playEvents.sortedByDescending { it.playedAtMs }
                    .mapNotNull { ev -> if (seen.add(ev.fingerprint)) trackByFp[ev.fingerprint] else null }
            }
            "recently_added" -> remember(allTracks) { allTracks.sortedByDescending { it.dateAddedEpochSec } }
            else -> emptyList()
        }
    }

    val title = when (target) {
        is PlaylistDetailTarget.User -> userPlaylist?.name ?: "Playlist"
        is PlaylistDetailTarget.System -> target.title
    }
    val listKey = when (target) {
        is PlaylistDetailTarget.User -> SortListKeys.playlist(target.playlistId)
        is PlaylistDetailTarget.System -> SortListKeys.systemCollection(target.id)
    }
    val isSmart = userPlaylist?.isSmart == true
    val sortOption = settings.sortOptionFor(listKey)
    val displayTracks = remember(baseTracks, sortOption) {
        SonoraSorter.sortTracks(baseTracks, sortOption)
    }
    val isReorderUnlocked = settings.playlistReorderUnlocked
    val isCustomManual = target is PlaylistDetailTarget.User && !isSmart && sortOption.field == SortField.CUSTOM
    val canReorder = isCustomManual && isReorderUnlocked

    val customCoverPath = if (target is PlaylistDetailTarget.User) {
        settings.playlistCoverUris[target.playlistId]
    } else null

    val coverTracks = remember(target, playlistCoverTracks, displayTracks) {
        if (target is PlaylistDetailTarget.User) {
            playlistCoverTracks[target.playlistId].orEmpty().ifEmpty { displayTracks.take(4) }
        } else {
            displayTracks.distinctBy { it.albumId ?: it.contentUri }.take(4).ifEmpty { displayTracks.take(4) }
        }
    }

    val fallbackIcon: ImageVector = when (target) {
        is PlaylistDetailTarget.User -> if (isSmart) Icons.Rounded.AutoAwesome else Icons.Rounded.QueueMusic
        is PlaylistDetailTarget.System -> when (target.id) {
            "favorites" -> Icons.Rounded.Favorite
            "most_played" -> Icons.Rounded.TrendingUp
            "history" -> Icons.Rounded.History
            else -> Icons.Rounded.Schedule
        }
    }

    var selectedIds by remember(target) { mutableStateOf<Set<Long>>(emptySet()) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showConfirmRemove by remember { mutableStateOf(false) }
    var showConfirmDelete by remember { mutableStateOf(false) }
    val isSelectionMode = selectedIds.isNotEmpty()

    BackHandler(enabled = true) {
        if (isSelectionMode) selectedIds = emptySet() else onBack()
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null && target is PlaylistDetailTarget.User) {
            scope.launch {
                val savedPath = copyCoverImageToInternal(context, target.playlistId, uri)
                if (savedPath != null) {
                    viewModel.setPlaylistCoverUri(target.playlistId, savedPath)
                }
            }
        }
    }

    val scrollKey = "pl_$listKey"
    val (savedIdx, savedOffset) = remember(scrollKey) { viewModel.getScrollPosition(scrollKey) }
    val lazyListState = remember(scrollKey) {
        androidx.compose.foundation.lazy.LazyListState(
            firstVisibleItemIndex = savedIdx,
            firstVisibleItemScrollOffset = savedOffset
        )
    }
    androidx.compose.runtime.DisposableEffect(scrollKey, lazyListState) {
        onDispose {
            viewModel.saveScrollPosition(scrollKey, lazyListState.firstVisibleItemIndex, lazyListState.firstVisibleItemScrollOffset)
        }
    }
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        if (canReorder && target is PlaylistDetailTarget.User) {
            // Adjust for hero header item at index 0
            val fromIdx = from.index - 1
            val toIdx = to.index - 1
            if (fromIdx in displayTracks.indices && toIdx in displayTracks.indices) {
                val mutable = displayTracks.toMutableList()
                mutable.add(toIdx, mutable.removeAt(fromIdx))
                viewModel.hub.reorderPlaylistTracks(target.playlistId, mutable.map { it.fingerprint })
            }
        }
    }

    val cs = MaterialTheme.colorScheme
    val totalDurationMs = remember(displayTracks) { displayTracks.sumOf { it.durationMs } }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (isSelectionMode) selectedIds = emptySet() else onBack() },
                    modifier = Modifier.testTag("playlist_detail_back")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Spacer(modifier = Modifier.weight(1f))
                if (isCustomManual) {
                    IconButton(
                        onClick = { viewModel.setPlaylistReorderUnlocked(!isReorderUnlocked) },
                        modifier = Modifier.testTag("playlist_detail_reorder_lock")
                    ) {
                        Icon(
                            imageVector = if (isReorderUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = if (isReorderUnlocked) "Lock custom order" else "Unlock to drag reorder",
                            tint = if (isReorderUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                SonoraSortPill(
                    listKey = listKey,
                    currentOption = sortOption,
                    onSelectOption = { onSetSort(listKey, it) }
                )
                if (isUser) {
                    Spacer(modifier = Modifier.width(4.dp))
                    IconButton(
                        onClick = { showConfirmDelete = true },
                        modifier = Modifier.testTag("playlist_detail_delete")
                    ) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete playlist", tint = cs.error)
                    }
                }
            }

            LazyColumn(
                state = lazyListState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomPadding),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Hero cover & actions header
                item(key = "playlist_hero_header", contentType = "hero") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PlaylistCoverArt(
                            coverTracks = coverTracks,
                            customCoverPath = customCoverPath,
                            contentDescription = title,
                            shape = if (isSmart) SonoraExpressiveShapes.Cookie7Shape else RoundedCornerShape(30.dp),
                            isSmart = isSmart,
                            fallbackIcon = fallbackIcon,
                            iconSize = 60.dp,
                            maxDecodePx = 640,
                            modifier = Modifier.size(216.dp)
                        )

                        if (isUser) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.testTag("playlist_change_cover")
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (customCoverPath != null) "Change cover" else "Custom cover")
                                }
                                if (customCoverPath != null && target is PlaylistDetailTarget.User) {
                                    FilledTonalButton(
                                        onClick = {
                                            viewModel.setPlaylistCoverUri(target.playlistId, null)
                                        },
                                        shape = CircleShape,
                                        modifier = Modifier.testTag("playlist_reset_cover")
                                    ) {
                                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Collage")
                                    }
                                }
                            }
                        }

                        if (isSmart) {
                            Surface(
                                shape = CircleShape,
                                color = cs.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = cs.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        "Smart playlist • updates live",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = cs.onPrimaryContainer
                                    )
                                }
                            }
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${displayTracks.size} ${if (displayTracks.size == 1) "song" else "songs"} • ${formatDuration(totalDurationMs)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { if (displayTracks.isNotEmpty()) onPlayFromList(displayTracks, 0) },
                                enabled = displayTracks.isNotEmpty(),
                                shape = CircleShape,
                                modifier = Modifier.weight(1f).height(52.dp).testTag("playlist_play_all")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Play", fontWeight = FontWeight.Bold)
                            }
                            FilledTonalButton(
                                onClick = { if (displayTracks.isNotEmpty()) onPlayFromList(displayTracks.shuffled(), 0) },
                                enabled = displayTracks.isNotEmpty(),
                                shape = CircleShape,
                                modifier = Modifier.weight(1f).height(52.dp).testTag("playlist_shuffle_all")
                            ) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Shuffle", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (displayTracks.isEmpty()) {
                    item(key = "playlist_empty", contentType = "empty") {
                        SonoraEmptyState(
                            title = if (isSmart) "No matching songs yet" else "This playlist is empty",
                            subtitle = if (isSmart) {
                                "No tracks currently match this smart playlist's rules. Add tags, moods, or ratings to populate it automatically."
                            } else {
                                "Long-press songs anywhere in your library to add them here."
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp)
                        )
                    }
                } else {
                    itemsIndexed(
                        items = displayTracks,
                        key = { idx, t -> "${listKey}_${t.id}_$idx" },
                        contentType = { _, _ -> "playlist_track_row" }
                    ) { idx, track ->
                        val itemKey = "${listKey}_${track.id}_$idx"
                        if (canReorder) {
                            ReorderableItem(reorderState, key = itemKey) { isDragging ->
                                Surface(
                                    shape = segmentedCardShape(idx, displayTracks.size, outerCorner = 22.dp, innerCorner = 8.dp),
                                    color = if (isDragging) cs.primaryContainer else cs.surfaceContainerLow,
                                    onClick = { onPlayFromList(displayTracks, idx) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {},
                                            modifier = Modifier.draggableHandle(
                                                onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                                            )
                                        ) {
                                            Icon(Icons.Rounded.DragHandle, contentDescription = "Reorder ${track.title}")
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                track.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                track.subtitleLine,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = cs.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            formatDuration(track.durationMs),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = cs.onSurfaceVariant,
                                            modifier = Modifier.padding(end = 10.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            val isSel = track.id in selectedIds
                            SonoraTrackRow(
                                track = track,
                                index = idx,
                                count = displayTracks.size,
                                isPlaying = track.id == currentTrackId,
                                isFavorite = track.fingerprint in favoriteFps,
                                isSelectionMode = isSelectionMode,
                                isSelected = isSel,
                                onClick = {
                                    if (isSelectionMode) {
                                        selectedIds = if (isSel) selectedIds - track.id else selectedIds + track.id
                                    } else {
                                        onPlayFromList(displayTracks, idx)
                                    }
                                },
                                onLongClick = {
                                    selectedIds = if (isSel) selectedIds - track.id else selectedIds + track.id
                                },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) },
                                onEditTags = { onOpenTagEditor(listOf(track)) },
                                onToggleFavorite = {
                                    viewModel.hub.setFavorite(track.fingerprint, track.fingerprint !in favoriteFps)
                                }
                            )
                        }
                    }
                }
            }
        }

        val chosen = remember(selectedIds, displayTracks) { displayTracks.filter { it.id in selectedIds } }
        val allFav = chosen.isNotEmpty() && chosen.all { it.fingerprint in favoriteFps }
        SonoraSelectionActionBar(
            selectedCount = chosen.size,
            totalCount = displayTracks.size,
            onClear = { selectedIds = emptySet() },
            onSelectAll = { selectedIds = displayTracks.mapTo(HashSet()) { it.id } },
            onPlayNow = {
                if (chosen.isNotEmpty()) {
                    onPlayFromList(chosen, 0)
                    selectedIds = emptySet()
                }
            },
            onPlayNext = {
                viewModel.playNextBatch(chosen)
                selectedIds = emptySet()
            },
            onAddToQueue = {
                viewModel.addToQueueBatch(chosen)
                selectedIds = emptySet()
            },
            onAddToPlaylist = { showAddToPlaylist = true },
            onToggleFavorite = {
                viewModel.hub.setFavoriteBatch(chosen.map { it.fingerprint }, !allFav)
                selectedIds = emptySet()
            },
            favoriteLabel = if (allFav) "Unfavorite" else "Favorite",
            isAllFavorited = allFav,
            onEditTags = {
                val list = chosen
                selectedIds = emptySet()
                onOpenTagEditor(list)
            },
            onShare = {
                shareTracks(context, chosen)
                selectedIds = emptySet()
            },
            onRemove = if (target is PlaylistDetailTarget.User && !isSmart) {
                { showConfirmRemove = true }
            } else null,
            removeLabel = "Remove",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (bottomPadding - 8.dp).coerceAtLeast(16.dp))
        )
    }

    if (showAddToPlaylist) {
        val chosen = displayTracks.filter { it.id in selectedIds }
        AddToPlaylistSheet(
            playlists = playlists,
            songCount = chosen.size,
            onPickPlaylist = { plId ->
                viewModel.hub.addTracksToPlaylist(plId, chosen)
                selectedIds = emptySet()
            },
            onCreateAndAdd = { newName ->
                viewModel.hub.createPlaylistAndAddTracks(newName, chosen)
                selectedIds = emptySet()
            },
            onDismiss = { showAddToPlaylist = false }
        )
    }

    if (showConfirmRemove && target is PlaylistDetailTarget.User) {
        val chosen = displayTracks.filter { it.id in selectedIds }
        ConfirmRemoveSongsDialog(
            title = "Remove from $title?",
            message = "Remove ${chosen.size} selected ${if (chosen.size == 1) "song" else "songs"} from this playlist?",
            confirmLabel = "Remove",
            onConfirm = {
                viewModel.hub.removeTracksFromPlaylist(target.playlistId, chosen.map { it.fingerprint })
                selectedIds = emptySet()
            },
            onDismiss = { showConfirmRemove = false }
        )
    }

    if (showConfirmDelete && target is PlaylistDetailTarget.User) {
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            title = { Text("Delete playlist?") },
            text = { Text("Delete \"$title\"? Your music files will not be deleted.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = cs.error, contentColor = cs.onError),
                    onClick = {
                        showConfirmDelete = false
                        viewModel.setPlaylistCoverUri(target.playlistId, null)
                        onDeletePlaylist(target.playlistId)
                        onBack()
                    },
                    modifier = Modifier.testTag("playlist_confirm_delete")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDelete = false }) { Text("Cancel") }
            }
        )
    }
}

private suspend fun copyCoverImageToInternal(
    context: Context,
    playlistId: Long,
    sourceUri: Uri
): String? = withContext(Dispatchers.IO) {
    runCatching {
        val dir = File(context.filesDir, "playlist_covers").apply { mkdirs() }
        // Unique timestamp suffix ensures Coil invalidates cache immediately on cover change.
        val out = File(dir, "pl_${playlistId}_${System.currentTimeMillis()}.jpg")
        // Clean previous copies for this playlist ID.
        dir.listFiles()?.filter { it.name.startsWith("pl_${playlistId}_") }?.forEach { it.delete() }
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        } ?: return@withContext null
        out.absolutePath
    }.getOrNull()
}
