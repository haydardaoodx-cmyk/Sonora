package com.example.core.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.core.designsystem.listArtShape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.sorting.subtitleLine
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Runtime permission helpers for local music, album art, folder scanning, and notifications.
 */
object AudioPermissions {
    val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    val visualMediaPermissions: Array<String>
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_IMAGES, Manifest.permission.READ_MEDIA_VIDEO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    fun hasAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED

    fun hasVisualMediaPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }

    fun hasAllFilesPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            android.os.Environment.isExternalStorageManager()
        } else {
            true
        }

    fun hasRequiredPermissions(context: Context): Boolean =
        hasAudioPermission(context) && hasVisualMediaPermission(context) && hasAllFilesPermission()

    fun hasNotificationPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

    fun openAllFilesAccessSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(intent) }.onFailure {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            }
        }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return if (mins >= 60L) {
        val hrs = mins / 60L
        "%d:%02d:%02d".format(hrs, mins % 60L, secs)
    } else {
        "%d:%02d".format(mins, secs)
    }
}

/**
 * Expressive squish + haptic feedback modifier reacting immediately on press.
 */
@Composable
fun Modifier.squishyPress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = SonoraTheme.tokens.motion.effectivePressScale
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current
    val motion = SonoraTheme.tokens.motion
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = motion.expressiveSpring(),
        label = "squish_scale"
    )
    LaunchedEffect(pressed) {
        if (pressed && !motion.reduceMotion) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * M3 Expressive grouped segmented track row:
 * - Outer corners 24dp, inner corners 8dp (animating smoothly to full pill when playing!)
 * - 56dp scalloped "cookie" artwork mask powered by Coil 3
 * - 18sp medium title, 14sp "artist • album" supporting text
 * - Overflow menu inside a tonal pill (>= 48dp touch target)
 * - ZERO MP3 clutter badges, ZERO stagger delays on scroll.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SonoraTrackRow(
    track: TrackEntity,
    index: Int,
    count: Int,
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onLocate: (() -> Unit)? = null,
    onEditTags: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    isFavorite: Boolean = false
) {
    val interactionSource = remember { MutableInteractionSource() }
    val motion = SonoraTheme.tokens.motion
    val haptic = LocalHapticFeedback.current
    var menuExpanded by remember { mutableStateOf(false) }

    val targetTop = when {
        isPlaying || isSelected -> 28.dp
        index == 0 -> 24.dp
        else -> 6.dp
    }
    val targetBottom = when {
        isPlaying || isSelected -> 28.dp
        index == count - 1 -> 24.dp
        else -> 6.dp
    }
    val topCorner by animateDpAsState(targetTop, motion.expressiveSpring(), label = "row_top_corner")
    val bottomCorner by animateDpAsState(targetBottom, motion.expressiveSpring(), label = "row_bottom_corner")
    val shape = RoundedCornerShape(
        topStart = topCorner,
        topEnd = topCorner,
        bottomStart = bottomCorner,
        bottomEnd = bottomCorner
    )

    val cs = MaterialTheme.colorScheme
    val bgColor by animateColorAsState(
        targetValue = when {
            isSelected -> cs.secondaryContainer
            isPlaying -> cs.primaryContainer
            else -> cs.surfaceContainer.copy(alpha = 0.88f)
        },
        animationSpec = motion.snappySpring(),
        label = "row_bg"
    )
    val titleColor = when {
        isSelected -> cs.onSecondaryContainer
        isPlaying -> cs.onPrimaryContainer
        else -> cs.onSurface
    }
    val subtitleColor = when {
        isSelected -> cs.onSecondaryContainer.copy(alpha = 0.78f)
        isPlaying -> cs.onPrimaryContainer.copy(alpha = 0.80f)
        else -> cs.onSurfaceVariant
    }

    Surface(
        shape = shape,
        color = bgColor,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .squishyPress(interactionSource, pressedScale = 0.985f)
            .clip(shape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(),
                onClick = onClick,
                onLongClick = onLongClick?.let { longAction ->
                    {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        longAction()
                    }
                }
            )
            .then(
                if (isSelected) Modifier.border(1.5.dp, cs.primary, shape)
                else Modifier
            )
            .testTag("track_row_${track.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val artShapes = SonoraTheme.tokens.themeConfig.shapes
            val listArtShape = remember(artShapes) { artShapes.listArtShape() }
            Box(modifier = Modifier.size(56.dp)) {
                SonoraArtwork(
                    contentUri = track.contentUri,
                    filePath = track.filePath,
                    albumId = track.albumId,
                    contentDescription = track.title,
                    shape = listArtShape,
                    iconSize = 22.dp,
                    maxDecodePx = 168,
                    modifier = Modifier.matchParentSize()
                )
                if (isSelected) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(listArtShape)
                            .background(cs.primary.copy(alpha = 0.76f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = cs.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = track.title.ifBlank { track.displayName },
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = track.subtitleLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subtitleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSelectionMode) {
                Box(
                    modifier = Modifier
                        .size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) cs.primary else Color.Transparent)
                            .border(
                                width = 2.dp,
                                color = if (isSelected) cs.primary else cs.onSurfaceVariant.copy(alpha = 0.6f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = cs.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            } else {
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("track_menu_${track.id}")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isPlaying) cs.primary.copy(alpha = 0.18f)
                                    else cs.surfaceContainerHighest.copy(alpha = 0.85f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Track options",
                                tint = if (isPlaying) cs.onPrimaryContainer else cs.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false }
                    ) {
                        onPlayNext?.let { action ->
                            DropdownMenuItem(
                                text = { Text("Play next") },
                                onClick = { menuExpanded = false; action() }
                            )
                        }
                        onAddToQueue?.let { action ->
                            DropdownMenuItem(
                                text = { Text("Add to queue") },
                                onClick = { menuExpanded = false; action() }
                            )
                        }
                        onToggleFavorite?.let { action ->
                            DropdownMenuItem(
                                text = { Text(if (isFavorite) "Remove from Liked" else "Like song") },
                                onClick = { menuExpanded = false; action() }
                            )
                        }
                        onLocate?.let { action ->
                            DropdownMenuItem(
                                text = { Text("File details") },
                                onClick = { menuExpanded = false; action() }
                            )
                        }
                        onEditTags?.let { action ->
                            DropdownMenuItem(
                                text = { Text("Edit tags") },
                                onClick = { menuExpanded = false; action() }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Draggable fast scroller displaying a live letter bubble while dragging.
 */
@Composable
fun SonoraFastScroller(
    listState: LazyListState,
    itemCount: Int,
    labelProvider: (Int) -> String,
    modifier: Modifier = Modifier
) {
    if (itemCount < 18) return
    val scope = rememberCoroutineScope()
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }

    val currentFraction = if (isDragging) dragFraction else {
        (listState.firstVisibleItemIndex.toFloat() / (itemCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
    }
    val activeIdx = (currentFraction * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
    val bubbleText = remember(activeIdx, itemCount) {
        labelProvider(activeIdx).trim().firstOrNull()?.uppercaseChar()?.toString() ?: "#"
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxHeight()
            .width(36.dp)
            .pointerInput(itemCount) {
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val frac = (offset.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        dragFraction = frac
                        val idx = (frac * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
                        scope.launch { listState.scrollToItem(idx) }
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        val frac = (change.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                        dragFraction = frac
                        val idx = (frac * (itemCount - 1)).roundToInt().coerceIn(0, itemCount - 1)
                        scope.launch { listState.scrollToItem(idx) }
                    }
                )
            }
    ) {
        val trackHeightPx = constraints.maxHeight.coerceAtLeast(1)
        val thumbOffsetY = ((trackHeightPx - 96) * currentFraction).roundToInt().coerceAtLeast(0)

        // Subtle thumb pill
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(end = 4.dp)
                .offset { IntOffset(0, thumbOffsetY) }
                .width(if (isDragging) 10.dp else 6.dp)
                .height(36.dp)
                .clip(CircleShape)
                .background(
                    if (isDragging) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                )
        )

        if (isDragging) {
            Surface(
                shape = SonoraExpressiveShapes.Cookie7Shape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset { IntOffset(-130, (thumbOffsetY - 24).coerceAtLeast(0)) }
                    .size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = bubbleText,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun SonoraEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(SonoraExpressiveShapes.Cookie9Shape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(38.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (action != null) {
            Spacer(modifier = Modifier.height(6.dp))
            action()
        }
    }
}

@Composable
fun SonoraEmptyState(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector = androidx.compose.material.icons.Icons.Rounded.LibraryMusic
) {
    SonoraEmptyState(
        icon = icon,
        title = title,
        body = subtitle,
        modifier = modifier,
        action = if (actionLabel != null && onAction != null) {
            {
                androidx.compose.material3.Button(
                    onClick = onAction,
                    shape = CircleShape
                ) {
                    Text(actionLabel)
                }
            }
        } else null
    )
}

object FormatUtils {
    fun formatDuration(ms: Long): String = com.example.core.ui.formatDuration(ms)
}

@Composable
fun VinylSonicEmblem(size: Dp = 104.dp, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val container = MaterialTheme.colorScheme.primaryContainer
    val tertiary = MaterialTheme.colorScheme.tertiary
    Canvas(modifier = modifier.size(size)) {
        val r = this.size.minDimension / 2f
        drawCircle(color = container, radius = r)
        drawCircle(color = primary.copy(alpha = 0.25f), radius = r * 0.80f, style = Stroke(width = 2.5f))
        drawCircle(color = primary.copy(alpha = 0.35f), radius = r * 0.62f, style = Stroke(width = 2f))
        drawCircle(color = primary, radius = r * 0.34f)
        drawCircle(color = tertiary, radius = r * 0.12f)
    }
}
