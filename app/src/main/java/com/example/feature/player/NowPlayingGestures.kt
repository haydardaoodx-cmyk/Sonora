package com.example.feature.player

import android.content.ContentValues
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.audio.playback.QueueItem
import com.example.core.designsystem.AlbumArtGestureAction
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.SonoraTheme
import com.example.core.ui.SonoraArtwork
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class CoverFlipMode { NONE, LYRICS, INFO }

/**
 * Wraps the Now Playing album art with:
 * - Single tap, double tap, and long press actions driven by user [GestureConfig]
 * - Horizontal drag-to-skip with live finger tracking & spring settle
 * - Smooth 3D flip back-face (Lyrics preview or Technical Info card)
 * - Heart burst, play/pause ripple, and light haptic feedback
 */
@Composable
fun GestureAwareArtworkBox(
    item: QueueItem,
    shape: Shape,
    flipMode: CoverFlipMode,
    lyricSnippet: String?,
    genre: String,
    controlsEnabled: Boolean,
    onAction: (AlbumArtGestureAction) -> Unit,
    onHorizontalDragOffsetChange: (Float) -> Unit,
    onSwipeCommitNext: () -> Unit,
    onSwipeCommitPrev: () -> Unit,
    modifier: Modifier = Modifier,
    heartBurstCounter: Int = 0,
    rippleCounter: Int = 0,
    content: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val gestures = SonoraTheme.tokens.themeConfig.gestures
    val reduceMotion = SonoraTheme.tokens.motion.reduceMotion

    val flipRotation by animateFloatAsState(
        targetValue = if (flipMode == CoverFlipMode.NONE) 0f else 180f,
        animationSpec = if (reduceMotion) tween(0) else spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "art_3d_flip"
    )

    val dragAnim = remember { Animatable(0f) }
    LaunchedEffect(dragAnim.value) {
        onHorizontalDragOffsetChange(dragAnim.value)
    }

    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }
    LaunchedEffect(heartBurstCounter) {
        if (heartBurstCounter > 0) {
            heartScale.snapTo(0.4f)
            heartAlpha.snapTo(1f)
            launch { heartScale.animateTo(1.35f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium)) }
            delay(180)
            heartAlpha.animateTo(0f, tween(340))
        }
    }

    val rippleScale = remember { Animatable(0.6f) }
    val rippleAlpha = remember { Animatable(0f) }
    LaunchedEffect(rippleCounter) {
        if (rippleCounter > 0) {
            rippleScale.snapTo(0.55f)
            rippleAlpha.snapTo(0.55f)
            launch { rippleScale.animateTo(1.18f, tween(360)) }
            rippleAlpha.animateTo(0f, tween(380))
        }
    }

    Box(
        modifier = modifier
            .pointerInput(controlsEnabled, gestures, flipMode) {
                if (!controlsEnabled) return@pointerInput
                detectTapGestures(
                    onTap = {
                        if (flipMode != CoverFlipMode.NONE) {
                            onAction(if (flipMode == CoverFlipMode.LYRICS) AlbumArtGestureAction.LYRICS else AlbumArtGestureAction.FLIP_INFO_CARD)
                        } else if (gestures.singleTap != AlbumArtGestureAction.DO_NOTHING) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAction(gestures.singleTap)
                        }
                    },
                    onDoubleTap = {
                        if (gestures.doubleTap != AlbumArtGestureAction.DO_NOTHING) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onAction(gestures.doubleTap)
                        }
                    },
                    onLongPress = {
                        if (gestures.longPress != AlbumArtGestureAction.DO_NOTHING) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAction(gestures.longPress)
                        }
                    }
                )
            }
            .pointerInput(controlsEnabled) {
                if (!controlsEnabled) return@pointerInput
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { totalDrag = 0f },
                    onDragEnd = {
                        val threshold = size.width * 0.28f
                        when {
                            totalDrag <= -threshold -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwipeCommitNext()
                            }
                            totalDrag >= threshold -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSwipeCommitPrev()
                            }
                        }
                        scope.launch {
                            dragAnim.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium))
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            dragAnim.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium))
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        change.consume()
                        totalDrag += dragAmount
                        scope.launch { dragAnim.snapTo(totalDrag.coerceIn(-size.width * 0.65f, size.width * 0.65f)) }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        if (flipRotation <= 90f) {
            Box(
                modifier = Modifier.graphicsLayer {
                    rotationY = flipRotation
                    cameraDistance = 14f * density
                }
            ) {
                content()
            }
        } else {
            // Back face: Lyrics snippet or Technical info card
            Surface(
                shape = shape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        rotationY = flipRotation - 180f
                        cameraDistance = 14f * density
                    }
            ) {
                if (flipMode == CoverFlipMode.LYRICS) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Lyrics preview", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = lyricSnippet?.takeIf { it.isNotBlank() } ?: "No lyrics found for this track yet.\nTap to flip back.",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            maxLines = 7,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Track details", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = MaterialTheme.colorScheme.primary)
                        InfoFlipRow("Format", item.formatExtension.uppercase().ifBlank { "Audio" })
                        InfoFlipRow("Bitrate", item.bitrateKbps?.let { "$it kbps" } ?: "—")
                        InfoFlipRow("Sample rate", item.sampleRateHz?.let { "${"%.1f".format(it / 1000f)} kHz" } ?: "—")
                        InfoFlipRow("Year", item.year?.takeIf { it > 0 }?.toString() ?: "—")
                        InfoFlipRow("Genre", genre.ifBlank { "—" })
                        Spacer(Modifier.height(4.dp))
                        Text("Tap cover to flip back", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Play/Pause tap ripple feedback
        if (rippleAlpha.value > 0.01f) {
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .graphicsLayer {
                        scaleX = rippleScale.value
                        scaleY = rippleScale.value
                        alpha = rippleAlpha.value
                    }
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.40f))
            )
        }

        // Double-tap favorite heart burst
        if (heartAlpha.value > 0.01f) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = Color(0xFFFF4D7D),
                modifier = Modifier
                    .size(88.dp)
                    .graphicsLayer {
                        scaleX = heartScale.value
                        scaleY = heartScale.value
                        alpha = heartAlpha.value
                    }
            )
        }
    }
}

@Composable
private fun InfoFlipRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = SonoraMonoFont, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * Centered options menu invoked by the OPTIONS_MENU album art gesture.
 * Includes on-demand WRITE_SETTINGS ringtone assignment and delete confirmation.
 */
@Composable
fun NowPlayingOptionsDialog(
    item: QueueItem,
    onAddToPlaylist: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onGoToAlbum: () -> Unit,
    onGoToArtist: () -> Unit,
    onGoToFolder: () -> Unit,
    onEditTags: () -> Unit,
    onSongInfo: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onDeleteConfirmed: () -> Unit,
    onFeedback: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var showDeleteConfirm by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete song?") },
            text = { Text("Remove \"${item.title}\" from your library? The audio file stays safe unless deleted by your system file manager.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteConfirmed()
                    onDismiss()
                }) { Text("Remove", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 380.dp)
                .testTag("np_options_dialog")
        ) {
            Column(
                modifier = Modifier
                    .padding(vertical = 14.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                OptionRow(Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist") { onDismiss(); onAddToPlaylist() }
                OptionRow(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next") { onDismiss(); onPlayNext() }
                OptionRow(Icons.Rounded.QueueMusic, "Add to queue") { onDismiss(); onAddToQueue() }
                OptionRow(Icons.Rounded.Album, "Go to album") { onDismiss(); onGoToAlbum() }
                OptionRow(Icons.Rounded.Person, "Go to artist") { onDismiss(); onGoToArtist() }
                OptionRow(Icons.Rounded.FolderOpen, "Go to folder") { onDismiss(); onGoToFolder() }
                OptionRow(Icons.Rounded.Edit, "Edit tags & notes") { onDismiss(); onEditTags() }
                OptionRow(Icons.Rounded.Info, "Song info") { onDismiss(); onSongInfo() }
                OptionRow(Icons.Rounded.Share, "Share") {
                    runCatching {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "audio/*"
                            putExtra(Intent.EXTRA_STREAM, Uri.parse(item.contentUri))
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share ${item.title}"))
                    }.onFailure { onFeedback("Couldn't share file") }
                    onDismiss()
                }
                OptionRow(Icons.Rounded.Bedtime, "Sleep timer") { onDismiss(); onOpenSleepTimer() }
                OptionRow(Icons.Rounded.NotificationsActive, "Set as ringtone") {
                    if (!Settings.System.canWrite(context)) {
                        runCatching {
                            val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            context.startActivity(intent)
                        }
                        onFeedback("Allow modify system settings to set ringtone")
                    } else {
                        val ok = runCatching {
                            val uri = Uri.parse(item.contentUri)
                            context.contentResolver.update(
                                uri,
                                ContentValues().apply { put(MediaStore.Audio.Media.IS_RINGTONE, true) },
                                null,
                                null
                            )
                            RingtoneManager.setActualDefaultRingtoneUri(context, RingtoneManager.TYPE_RINGTONE, uri)
                        }.isSuccess
                        onFeedback(if (ok) "Ringtone updated" else "Couldn't set ringtone")
                    }
                    onDismiss()
                }
                OptionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    label = "Delete from library",
                    tint = MaterialTheme.colorScheme.error
                ) {
                    showDeleteConfirm = true
                }
            }
        }
    }
}

@Composable
private fun OptionRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold), color = tint)
    }
}

/**
 * Full-screen artwork viewer with pinch-to-zoom and pan gestures.
 */
@Composable
fun FullscreenArtworkDialog(
    item: QueueItem,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = nextScale
                        offset = if (nextScale > 1f) offset + pan else Offset.Zero
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            scale = if (scale > 1.2f) 1f else 2.2f
                            offset = Offset.Zero
                        },
                        onTap = { if (scale <= 1.05f) onDismiss() }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            SonoraArtwork(
                contentUri = item.contentUri,
                filePath = item.filePath,
                albumId = item.albumId,
                contentDescription = item.title,
                songId = item.trackId,
                lastModifiedMs = item.lastModifiedMs,
                skipThumbnailCache = true,
                shape = RoundedCornerShape(18.dp),
                iconSize = 96.dp,
                maxDecodePx = 1024,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(20.dp)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close artwork", tint = Color.White)
            }
        }
    }
}

/**
 * Brief floating pill confirmation shown after an album art gesture fires.
 */
@Composable
fun GestureConfirmationPill(
    message: String?,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !message.isNullOrBlank(),
        enter = fadeIn(tween(140)) + scaleIn(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)),
        exit = fadeOut(tween(180)) + scaleOut(tween(160)),
        modifier = modifier
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.92f),
            tonalElevation = 6.dp
        ) {
            Text(
                text = message.orEmpty(),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.inverseOnSurface,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            )
        }
    }
}
