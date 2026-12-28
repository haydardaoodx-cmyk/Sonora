package com.example.feature.player

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.core.audio.playback.QueueItem
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.listArtShape
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import com.example.core.ui.ConfirmRemoveSongsDialog
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.SonoraSelectionActionBar
import com.example.core.ui.SonoraSortPill
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Play queue sheet with silky, handle-only drag reordering AND long-press multi-select:
 * - Drag ONLY from the drag handle (`draggableHandle`).
 * - Stable keys (`item.instanceId`) — only displaced neighbors move with a spring.
 * - Freezes external queue updates and auto-follow during an active drag.
 * - Commits the move ONLY on drop (no thrashing ExoPlayer mid-drag!).
 * - Long-press any queue row to multi-select, share, play, or remove selected items with confirmation.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun QueueSheet(
    queue: List<QueueItem>,
    currentIndex: Int,
    canUndo: Boolean,
    sortOption: ListSortOption,
    onSortChange: (ListSortOption) -> Unit,
    onSelectIndex: (Int) -> Unit,
    onMoveItem: (Int, Int) -> Unit,
    onRemoveItem: (Int) -> Unit,
    onUndo: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val listState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val elementShapes = SonoraTheme.tokens.themeConfig.shapes
    val artShape = remember(elementShapes) {
        elementShapes.listArtShape()
    }
    val cs = MaterialTheme.colorScheme

    var localQueue by remember { mutableStateOf(queue) }
    var isDraggingAny by remember { mutableStateOf(false) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragCurrentIndex by remember { mutableIntStateOf(-1) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showConfirmRemove by remember { mutableStateOf(false) }
    val activeInstanceId = queue.getOrNull(currentIndex)?.instanceId
    val isSelectionMode = selectedIds.isNotEmpty()

    // Freeze external queue updates while the user is actively dragging a card.
    LaunchedEffect(queue, isDraggingAny) {
        if (!isDraggingAny) {
            localQueue = queue
            val validIds = queue.mapTo(HashSet()) { it.instanceId }
            selectedIds = selectedIds.intersect(validIds)
        }
    }

    // Auto-scroll to current song once on open (never during drag).
    LaunchedEffect(Unit) {
        if (currentIndex > 2 && currentIndex < queue.size) {
            listState.scrollToItem((currentIndex - 1).coerceAtLeast(0))
        }
    }

    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        if (dragStartIndex == -1) dragStartIndex = from.index
        dragCurrentIndex = to.index
        localQueue = localQueue.toMutableList().apply {
            add(to.index, removeAt(from.index))
        }
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = cs.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Queue",
                        style = MaterialTheme.typography.headlineSmall,
                        color = cs.onSurface
                    )
                    Text(
                        text = "${localQueue.size} tracks · drag handles · hold to select",
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (canUndo) {
                        TextButton(onClick = onUndo) {
                            Icon(Icons.Rounded.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text("Undo", modifier = Modifier.padding(start = 4.dp))
                        }
                    }
                    SonoraSortPill(
                        listKey = SortListKeys.QUEUE,
                        currentOption = sortOption,
                        onSelectOption = onSortChange
                    )
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(
                    items = localQueue,
                    key = { _, item -> item.instanceId }
                ) { index, item ->
                    val isCurrent = item.instanceId == activeInstanceId
                    val isSelected = item.instanceId in selectedIds
                    ReorderableItem(
                        state = reorderState,
                        key = item.instanceId,
                        enabled = !isSelectionMode
                    ) { isDragging ->
                        val cardScale by animateFloatAsState(
                            targetValue = if (isDragging) 1.035f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "queue_drag_scale"
                        )
                        Surface(
                            shape = if (isCurrent && !isSelected) CircleShape
                            else segmentedCardShape(index, localQueue.size, outerCorner = 24.dp, innerCorner = 6.dp),
                            color = when {
                                isDragging -> cs.secondaryContainer
                                isSelected -> cs.secondaryContainer
                                isCurrent -> cs.primaryContainer
                                else -> cs.surfaceContainer
                            },
                            border = if (isSelected) BorderStroke(1.5.dp, cs.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .zIndex(if (isDragging) 10f else 0f)
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                }
                                .then(
                                    if (!isDraggingAny && !isDragging) {
                                        Modifier.animateItem(
                                            placementSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        )
                                    } else Modifier
                                )
                                .combinedClickable(
                                    enabled = !isDraggingAny,
                                    onClick = {
                                        if (isSelectionMode) {
                                            selectedIds = if (isSelected) selectedIds - item.instanceId
                                            else selectedIds + item.instanceId
                                        } else {
                                            val realIdx = queue.indexOfFirst { it.instanceId == item.instanceId }
                                            if (realIdx >= 0) onSelectIndex(realIdx)
                                        }
                                    },
                                    onLongClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        selectedIds = if (isSelected) selectedIds - item.instanceId
                                        else selectedIds + item.instanceId
                                    }
                                )
                                .testTag("queue_item_$index")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Handle-ONLY drag target (hidden while multi-selecting)
                                if (!isSelectionMode) {
                                    IconButton(
                                        onClick = {},
                                        modifier = Modifier.draggableHandle(
                                            onDragStarted = {
                                                isDraggingAny = true
                                                dragStartIndex = index
                                                dragCurrentIndex = index
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            },
                                            onDragStopped = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                val from = dragStartIndex
                                                val to = dragCurrentIndex
                                                dragStartIndex = -1
                                                dragCurrentIndex = -1
                                                isDraggingAny = false
                                                if (from in queue.indices && to in localQueue.indices && from != to) {
                                                    if (sortOption.field != SortField.CUSTOM) {
                                                        onSortChange(sortOption.copy(field = SortField.CUSTOM))
                                                    }
                                                    onMoveItem(from, to)
                                                }
                                            }
                                        )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DragHandle,
                                            contentDescription = "Reorder ${item.title}",
                                            tint = if (isDragging) cs.onSecondaryContainer else cs.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier.size(48.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(26.dp)
                                                .clip(CircleShape)
                                                .background(if (isSelected) cs.primary else cs.surfaceContainerHighest),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = "Selected",
                                                    tint = cs.onPrimary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                SonoraArtwork(
                                    contentUri = item.contentUri,
                                    filePath = item.filePath,
                                    albumId = item.albumId,
                                    contentDescription = item.title,
                                    shape = artShape,
                                    iconSize = 18.dp,
                                    maxDecodePx = 128,
                                    modifier = Modifier.size(44.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = when {
                                            isSelected -> cs.onSecondaryContainer
                                            isCurrent -> cs.onPrimaryContainer
                                            else -> cs.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.artist.ifBlank { "Unknown artist" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = when {
                                            isSelected -> cs.onSecondaryContainer.copy(alpha = 0.8f)
                                            isCurrent -> cs.onPrimaryContainer.copy(alpha = 0.78f)
                                            else -> cs.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!isSelectionMode) {
                                    IconButton(
                                        enabled = !isDraggingAny,
                                        onClick = {
                                            val realIdx = queue.indexOfFirst { it.instanceId == item.instanceId }
                                            if (realIdx >= 0) onRemoveItem(realIdx)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove from queue",
                                            tint = cs.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(visible = isSelectionMode, enter = fadeIn(), exit = fadeOut()) {
                SonoraSelectionActionBar(
                    selectedCount = selectedIds.size,
                    totalCount = localQueue.size,
                    onClear = { selectedIds = emptySet() },
                    onSelectAll = { selectedIds = localQueue.mapTo(HashSet()) { it.instanceId } },
                    onPlayNow = {
                        val firstId = selectedIds.firstOrNull()
                        val idx = queue.indexOfFirst { it.instanceId == firstId }
                        if (idx >= 0) onSelectIndex(idx)
                        selectedIds = emptySet()
                    },
                    onShare = {
                        val items = queue.filter { it.instanceId in selectedIds }
                        if (items.isNotEmpty()) {
                            val text = items.take(25).mapIndexed { i, q ->
                                "${i + 1}. ${q.title}" + if (q.artist.isNotBlank()) " — ${q.artist}" else ""
                            }.joinToString("\n")
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, text)
                            }
                            runCatching { context.startActivity(Intent.createChooser(intent, "Share queue songs")) }
                        }
                        selectedIds = emptySet()
                    },
                    onRemove = { showConfirmRemove = true },
                    removeLabel = "Remove"
                )
            }
        }
    }

    if (showConfirmRemove && selectedIds.isNotEmpty()) {
        ConfirmRemoveSongsDialog(
            title = "Remove ${selectedIds.size} from queue?",
            message = "These songs will be removed from the current play queue. Your library files are unaffected.",
            confirmLabel = "Remove",
            onConfirm = {
                val indicesDesc = queue.indices.filter { queue[it].instanceId in selectedIds }.sortedDescending()
                indicesDesc.forEach { onRemoveItem(it) }
                selectedIds = emptySet()
            },
            onDismiss = { showConfirmRemove = false }
        )
    }
}
