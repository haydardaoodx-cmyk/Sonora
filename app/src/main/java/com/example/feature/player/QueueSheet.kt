package com.example.feature.player

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.SonoraSortPill
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Play queue sheet with silky, handle-only drag reordering:
 * - Drag ONLY from the drag handle (`draggableHandle`).
 * - Stable keys (`item.instanceId`) — only displaced neighbors move with a spring.
 * - Freezes external queue updates and auto-follow during an active drag.
 * - Commits the move ONLY on drop (no thrashing ExoPlayer mid-drag!).
 * - Tactile haptic feedback on both pick-up and drop.
 */
@OptIn(ExperimentalMaterial3Api::class)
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
    val elementShapes = SonoraTheme.tokens.themeConfig.shapes
    val artShape = remember(elementShapes) {
        elementShapes.listArtShape()
    }

    var localQueue by remember { mutableStateOf(queue) }
    var isDraggingAny by remember { mutableStateOf(false) }
    var dragStartIndex by remember { mutableIntStateOf(-1) }
    var dragCurrentIndex by remember { mutableIntStateOf(-1) }
    val activeInstanceId = queue.getOrNull(currentIndex)?.instanceId

    // Freeze external queue updates while the user is actively dragging a card.
    LaunchedEffect(queue, isDraggingAny) {
        if (!isDraggingAny) {
            localQueue = queue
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
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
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
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${localQueue.size} tracks · drag handles to reorder",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    .heightIn(max = 480.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(
                    items = localQueue,
                    key = { _, item -> item.instanceId }
                ) { index, item ->
                    val isCurrent = item.instanceId == activeInstanceId
                    ReorderableItem(
                        state = reorderState,
                        key = item.instanceId,
                        enabled = true
                    ) { isDragging ->
                        val cardScale by animateFloatAsState(
                            targetValue = if (isDragging) 1.035f else 1f,
                            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
                            label = "queue_drag_scale"
                        )
                        Surface(
                            shape = if (isCurrent) CircleShape
                            else segmentedCardShape(index, localQueue.size, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = when {
                                isDragging -> MaterialTheme.colorScheme.secondaryContainer
                                isCurrent -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceContainer
                            },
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
                                .clickable(enabled = !isDraggingAny) {
                                    val realIdx = queue.indexOfFirst { it.instanceId == item.instanceId }
                                    if (realIdx >= 0) onSelectIndex(realIdx)
                                }
                                .testTag("queue_item_$index")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                // Handle-ONLY drag target: card follows finger, neighbors spring cleanly.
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
                                        tint = if (isDragging) MaterialTheme.colorScheme.onSecondaryContainer
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.artist.ifBlank { "Unknown artist" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f)
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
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
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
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
