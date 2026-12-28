package com.example.core.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.GlassSurface
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.searchButtonShape
import com.example.core.designsystem.segmentedCardShape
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
 * Upgraded Expressive Floating Bottom Bar:
 * - Zero muddy grey shadows or halos — clipped strictly to shape with a 1dp light edge highlight via [GlassSurface]
 * - Taller, bolder pill (72dp) with large animated icons & labels and morphing selection pill
 * - Re-tapping the active tab triggers [onRetapTab] to scroll back to top
 * - Long-pressing opens the Edit Tabs sheet
 * - Search button respects the user's selected shape configuration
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
    modifier: Modifier = Modifier,
    onRetapTab: (NavTab) -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    val motion = SonoraTheme.tokens.motion
    val shapes = SonoraTheme.tokens.themeConfig.shapes
    val searchShape = remember(shapes) { shapes.searchButtonShape() }
    val barShape = RoundedCornerShape(36.dp)
    val cs = MaterialTheme.colorScheme

    val scrollState = rememberScrollState()
    val tabBounds = remember { mutableStateMapOf<String, Pair<Int, Int>>() } // tabId -> (leftPx, widthPx)
    var viewportWidthPx by remember { mutableIntStateOf(0) }

    // Keep the selected tab visible whenever the selection or tab list changes.
    LaunchedEffect(selectedTab, visibleTabs, viewportWidthPx) {
        val bounds = tabBounds[selectedTab.id] ?: return@LaunchedEffect
        val (left, width) = bounds
        if (viewportWidthPx <= 0) return@LaunchedEffect
        val desired = (left + width / 2 - viewportWidthPx / 2).coerceIn(0, scrollState.maxValue)
        scrollState.animateScrollTo(desired)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        cs.surface.copy(alpha = 0.65f),
                        cs.surface.copy(alpha = 0.94f)
                    )
                )
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center
            ) {
                GlassSurface(
                    shape = barShape,
                    tintColor = cs.surfaceContainerHigh,
                    allowLens = true,
                    modifier = Modifier
                        .wrapContentWidth()
                        .height(68.dp)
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
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .onSizeChanged { viewportWidthPx = it.width }
                        .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        .drawWithContent {
                            drawContent()
                            val fadePx = 18.dp.toPx()
                            if (scrollState.value > 2) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Transparent, Color.Black),
                                        startX = 0f,
                                        endX = fadePx
                                    ),
                                    size = Size(fadePx, size.height),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                            if (scrollState.value < scrollState.maxValue - 2) {
                                drawRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(Color.Black, Color.Transparent),
                                        startX = size.width - fadePx,
                                        endX = size.width
                                    ),
                                    topLeft = Offset(size.width - fadePx, 0f),
                                    size = Size(fadePx, size.height),
                                    blendMode = BlendMode.DstIn
                                )
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxHeight()
                            .horizontalScroll(scrollState)
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = !isSearchSelected && selectedTab == tab
                            val contentColor by animateColorAsState(
                                targetValue = if (selected) cs.onPrimary else cs.onSurfaceVariant,
                                animationSpec = motion.snappySpring(),
                                label = "nav_fg_${tab.id}"
                            )
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.08f else 1.0f,
                                animationSpec = motion.expressiveSpring(),
                                label = "nav_icon_scale_${tab.id}"
                            )
                            val hPad by animateDpAsState(
                                targetValue = if (selected) 16.dp else 13.dp,
                                animationSpec = motion.expressiveSpring(),
                                label = "nav_pad_${tab.id}"
                            )
                            val interaction = remember { MutableInteractionSource() }

                            val tabModifier = Modifier
                                .height(54.dp)
                                .onGloballyPositioned { coords ->
                                    tabBounds[tab.id] = coords.positionInParent().x.toInt() to coords.size.width
                                }
                                .squishyPress(interaction)
                                .testTag("nav_tab_${tab.id}")

                            if (selected) {
                                // Clean solid M3 Expressive pill inside the glass bar (NO nested drawBackdrop!)
                                Surface(
                                    shape = CircleShape,
                                    color = cs.primary,
                                    shadowElevation = 0.dp,
                                    modifier = tabModifier
                                        .clip(CircleShape)
                                        .combinedClickable(
                                            interactionSource = interaction,
                                            indication = ripple(),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onRetapTab(tab)
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onLongPressEditTabs()
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxHeight()
                                            .padding(horizontal = hPad),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = tab.icon(true),
                                            contentDescription = tab.label,
                                            tint = cs.onPrimary,
                                            modifier = Modifier
                                                .size(22.dp)
                                                .graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                }
                                        )
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = cs.onPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                Box(
                                    modifier = tabModifier
                                        .clip(CircleShape)
                                        .combinedClickable(
                                            interactionSource = interaction,
                                            indication = ripple(),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSelectTab(tab)
                                            },
                                            onLongClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                onLongPressEditTabs()
                                            }
                                        )
                                        .padding(horizontal = hPad),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = tab.icon(false),
                                        contentDescription = tab.label,
                                        tint = contentColor,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                    }
                }
            }
            }

            // Crisp M3 Expressive Search button harmonized with primary/secondary palette (no muddy tint).
            val searchInteraction = remember { MutableInteractionSource() }
            val searchBg by animateColorAsState(
                targetValue = if (isSearchSelected) cs.primary else cs.secondaryContainer,
                animationSpec = motion.snappySpring(),
                label = "search_bg"
            )
            val searchFg by animateColorAsState(
                targetValue = if (isSearchSelected) cs.onPrimary else cs.onSecondaryContainer,
                animationSpec = motion.snappySpring(),
                label = "search_fg"
            )
            Surface(
                shape = searchShape,
                color = searchBg,
                shadowElevation = 0.dp,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    Color.White.copy(alpha = if (SonoraTheme.tokens.isDark) 0.16f else 0.55f)
                ),
                modifier = Modifier
                    .size(64.dp)
                    .aspectRatio(1f)
                    .squishyPress(searchInteraction)
                    .clip(searchShape)
                    .combinedClickable(
                        interactionSource = searchInteraction,
                        indication = ripple(),
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenSearch()
                        }
                    )
                    .testTag("nav_search_button")
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search library",
                        tint = searchFg,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }
    }
}

/**
 * Edit tabs bottom sheet with real drag handles (`sh.calvin.reorderable`) and show/hide switches.
 * Enforces minimum 2 visible tabs and persists immediately on drop/toggle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditTabsSheet(
    tabOrder: List<NavTab>,
    visibleIds: Set<String>,
    homeTabId: String = NavTab.HOME.id,
    onSetHomeTab: (String) -> Unit = {},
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
                text = "Drag handles to reorder. Tap the home icon to pick your start screen. Keep at least 2 visible.",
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
                        val scale by animateFloatAsState(if (isDragging) 1.03f else 1f, label = "tab_drag_scale")
                        Surface(
                            shape = segmentedCardShape(idx, order.size, outerCorner = 24.dp, innerCorner = 8.dp),
                            color = if (isDragging) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                }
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
                                        },
                                        onDragStopped = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSave(order, visible)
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
                                if (isOn) {
                                    val isHome = tab.id == homeTabId
                                    IconButton(
                                        onClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSetHomeTab(tab.id)
                                        },
                                        modifier = Modifier.testTag("edit_tab_home_${tab.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isHome) Icons.Rounded.Home else Icons.Outlined.Home,
                                            contentDescription = if (isHome) "${tab.label} is Home screen" else "Set ${tab.label} as Home screen",
                                            tint = if (isHome) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Switch(
                                    checked = isOn,
                                    enabled = !disableToggle,
                                    onCheckedChange = { checked ->
                                        val next = if (checked) visible + tab.id else visible - tab.id
                                        if (next.size >= 2) {
                                            visible = next
                                            onSave(order, next)
                                            if (!checked && tab.id == homeTabId) {
                                                val fallback = order.firstOrNull { it.id in next }?.id ?: NavTab.HOME.id
                                                onSetHomeTab(fallback)
                                            }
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
