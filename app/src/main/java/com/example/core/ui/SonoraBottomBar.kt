package com.example.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.segmentedCardShape
import com.example.core.designsystem.sonoraHazeSurface
import com.example.core.library.data.prefs.NavTab
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

fun NavTab.icon(selected: Boolean): ImageVector = when (this) {
    NavTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
    NavTab.SONGS -> if (selected) Icons.Rounded.LibraryMusic else Icons.Outlined.LibraryMusic
    NavTab.ALBUMS -> if (selected) Icons.Rounded.Album else Icons.Outlined.Album
    NavTab.ARTISTS -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
    NavTab.PLAYLISTS -> if (selected) Icons.Rounded.QueueMusic else Icons.Outlined.QueueMusic
    NavTab.LIKED -> if (selected) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder
    NavTab.GENRES -> if (selected) Icons.Rounded.Category else Icons.Outlined.Category
    NavTab.FOLDERS -> if (selected) Icons.Rounded.Folder else Icons.Outlined.Folder
}

/**
 * Phase 5 Floating Bottom Bar:
 * - Haze-blurred floating pill container holding visible library tabs (horizontally scrollable if >4)
 * - Selected tab in tonal pill (icon + label)
 * - Separate scalloped Search button beside it
 * - Long-press bar to open "Edit tabs" sheet with drag handles & show/hide switches
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SonoraFloatingBottomBar(
    visibleTabs: List<NavTab>,
    selectedTab: NavTab,
    isSearchSelected: Boolean,
    onSelectTab: (NavTab) -> Unit,
    onOpenSearch: () -> Unit,
    onLongPressEditTabs: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val motion = SonoraTheme.tokens.motion

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            shadowElevation = 8.dp,
            modifier = Modifier
                .weight(1f)
                .height(64.dp)
                .clip(CircleShape)
                .sonoraHazeSurface(
                    blurRadius = 24.dp,
                    tintColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    tintAlpha = 0.72f,
                    fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                    onLongClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onLongPressEditTabs()
                    }
                )
                .testTag("floating_bottom_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                visibleTabs.forEach { tab ->
                    val selected = !isSearchSelected && selectedTab == tab
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = motion.snappySpring(),
                        label = "nav_pill_${tab.id}"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = motion.snappySpring(),
                        label = "nav_fg_${tab.id}"
                    )
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .height(52.dp)
                            .clip(CircleShape)
                            .background(pillColor)
                            .squishyPress(interaction)
                            .combinedClickable(
                                interactionSource = interaction,
                                indication = androidx.compose.material3.ripple(),
                                onClick = { onSelectTab(tab) },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onLongPressEditTabs()
                                }
                            )
                            .padding(horizontal = if (selected) 16.dp else 14.dp)
                            .testTag("nav_tab_${tab.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = tab.icon(selected),
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            if (selected) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = contentColor,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Separate scalloped Search button
        val searchInteraction = remember { MutableInteractionSource() }
        Surface(
            shape = SonoraExpressiveShapes.Cookie9Shape,
            color = if (isSearchSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiaryContainer,
            shadowElevation = 6.dp,
            onClick = onOpenSearch,
            interactionSource = searchInteraction,
            modifier = Modifier
                .size(62.dp)
                .squishyPress(searchInteraction)
                .testTag("nav_search_button")
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search library",
                    tint = if (isSearchSelected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

/**
 * Edit tabs bottom sheet with real drag handles (`sh.calvin.reorderable`) and show/hide switches.
 * Enforces minimum 2 visible tabs and persists immediately on every change.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTabsSheet(
    tabOrder: List<NavTab>,
    visibleIds: Set<String>,
    onSave: (List<NavTab>, Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var order by remember(tabOrder) { mutableStateOf(tabOrder) }
    var visible by remember(visibleIds) { mutableStateOf(visibleIds) }
    val lazyListState = rememberLazyListState()
    val haptic = LocalHapticFeedback.current

    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        order = order.toMutableList().apply {
            add(to.index, removeAt(from.index))
        }
        onSave(order, visible)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Edit tabs",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Drag to reorder. Keep at least 2 tabs visible.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
            )

            LazyColumn(
                state = lazyListState,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(order, key = { _, tab -> tab.id }) { idx, tab ->
                    val isOn = tab.id in visible
                    val disableToggle = isOn && visible.size <= 2
                    ReorderableItem(reorderState, key = tab.id) { isDragging ->
                        Surface(
                            shape = segmentedCardShape(idx, order.size, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = if (isDragging) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            tonalElevation = if (isDragging) 6.dp else 0.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {},
                                    modifier = Modifier.draggableHandle(
                                        onDragStarted = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                    )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DragHandle,
                                        contentDescription = "Reorder ${tab.label}",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = tab.icon(isOn),
                                    contentDescription = null,
                                    tint = if (isOn) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = isOn,
                                    enabled = !disableToggle,
                                    onCheckedChange = { checked ->
                                        val next = if (checked) visible + tab.id else visible - tab.id
                                        if (next.size >= 2) {
                                            visible = next
                                            onSave(order, next)
                                        }
                                    },
                                    modifier = Modifier.testTag("edit_tab_switch_${tab.id}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
