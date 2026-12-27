package com.example.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.segmentedCardShape
import com.example.core.designsystem.sonoraHazeSurface
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys

private fun SortField.icon(): ImageVector = when (this) {
    SortField.TITLE -> Icons.Rounded.SortByAlpha
    SortField.ARTIST -> Icons.Rounded.Person
    SortField.ALBUM -> Icons.Rounded.Album
    SortField.YEAR -> Icons.Rounded.CalendarMonth
    SortField.ARTIST_YEAR -> Icons.Rounded.Person
    SortField.DURATION -> Icons.Rounded.Timer
    SortField.DATE_ADDED -> Icons.Rounded.Schedule
    SortField.DATE_MODIFIED -> Icons.Rounded.Update
    SortField.CUSTOM -> Icons.Rounded.DragIndicator
}

/**
 * Universal Sort Pill button + Haze-blurred spring container-transform panel:
 * - Pill displays active sort field + rotating arrow
 * - Top card toggles Ascending / Descending with animated arrow rotation
 * - Below: segmented radio rows limited to relevant fields for [listKey]
 */
@Composable
fun SonoraSortPill(
    listKey: String,
    currentOption: ListSortOption,
    onSelectOption: (ListSortOption) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    val motion = SonoraTheme.tokens.motion
    val arrowRotation by animateFloatAsState(
        targetValue = if (currentOption.ascending) 0f else 180f,
        animationSpec = motion.expressiveSpring(),
        label = "sort_arrow_rot"
    )
    val availableFields = remember(listKey) { SortListKeys.availableFieldsFor(listKey) }

    Box(modifier = modifier) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            onClick = { expanded = !expanded },
            modifier = Modifier.testTag("sort_pill_$listKey")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = if (currentOption.ascending) "Ascending" else "Descending",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = arrowRotation }
                )
                Text(
                    text = currentOption.field.label,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1
                )
            }
        }

        if (expanded) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, 128),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true)
            ) {
                AnimatedVisibility(
                    visible = true,
                    enter = fadeIn() + scaleIn(
                        initialScale = 0.72f,
                        transformOrigin = TransformOrigin(0.92f, 0f),
                        animationSpec = motion.expressiveSpring()
                    ),
                    exit = fadeOut() + scaleOut(
                        targetScale = 0.8f,
                        transformOrigin = TransformOrigin(0.92f, 0f)
                    )
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = Color.Transparent,
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .width(268.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .sonoraHazeSurface(
                                blurRadius = 24.dp,
                                tintColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                tintAlpha = 0.76f,
                                fallbackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            // Top Ascending / Descending toggle card
                            val dirArrowRot by animateFloatAsState(
                                targetValue = if (currentOption.ascending) 0f else 180f,
                                animationSpec = motion.expressiveSpring(),
                                label = "panel_dir_rot"
                            )
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                onClick = {
                                    onSelectOption(currentOption.copy(ascending = !currentOption.ascending))
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("sort_direction_toggle")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column {
                                        Text(
                                            text = "Order",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                                        )
                                        Text(
                                            text = if (currentOption.ascending) "Ascending" else "Descending",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Surface(
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Rounded.ArrowUpward,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier
                                                    .size(22.dp)
                                                    .graphicsLayer { rotationZ = dirArrowRot }
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            availableFields.forEachIndexed { idx, field ->
                                val selected = field == currentOption.field
                                Surface(
                                    shape = segmentedCardShape(idx, availableFields.size, outerCorner = 20.dp, innerCorner = 8.dp),
                                    color = if (selected) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.72f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onSelectOption(currentOption.copy(field = field))
                                            expanded = false
                                        }
                                        .testTag("sort_field_${field.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = field.icon(),
                                            contentDescription = null,
                                            tint = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = field.label,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = if (selected) MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        RadioButton(
                                            selected = selected,
                                            onClick = {
                                                onSelectOption(currentOption.copy(field = field))
                                                expanded = false
                                            }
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
}
