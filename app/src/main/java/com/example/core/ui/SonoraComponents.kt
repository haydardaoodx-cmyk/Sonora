package com.example.core.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.example.R
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.library.data.db.TrackEntity
import java.text.DateFormat
import java.util.Date
import java.util.Locale

object AudioPermissions {
    val audioPermission: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasAudioPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED

    fun hasNotificationPermission(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else true
}

object FormatUtils {
    fun formatDuration(durationMs: Long): String {
        val totalSec = (durationMs / 1000L).coerceAtLeast(0L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
        } else {
            String.format(Locale.US, "%d:%02d", mins, secs)
        }
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        val gb = mb / 1024.0
        return when {
            gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            else -> String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun formatTimestamp(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
            .format(Date(epochMs))
    }
}

/**
 * Signature Sonora vinyl + acoustic bars emblem rendered crisply via Compose Canvas.
 */
@Composable
fun VinylSonicEmblem(
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    accent: Color = MaterialTheme.colorScheme.primary,
    surfaceTint: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val radius = minOf(w, h) / 2f

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                center = Offset(cx, cy),
                radius = radius
            ),
            radius = radius,
            center = Offset(cx, cy)
        )

        drawCircle(
            color = surfaceTint,
            radius = radius * 0.86f,
            center = Offset(cx, cy)
        )

        listOf(0.76f, 0.67f, 0.58f).forEach { factor ->
            drawCircle(
                color = accent.copy(alpha = 0.16f),
                radius = radius * factor,
                center = Offset(cx, cy),
                style = Stroke(width = radius * 0.018f)
            )
        }

        drawCircle(
            brush = Brush.linearGradient(
                colors = listOf(accent, accent.copy(alpha = 0.76f)),
                start = Offset(cx - radius * 0.3f, cy - radius * 0.3f),
                end = Offset(cx + radius * 0.3f, cy + radius * 0.3f)
            ),
            radius = radius * 0.44f,
            center = Offset(cx, cy)
        )

        val barHeights = listOf(0.24f, 0.44f, 0.34f, 0.20f)
        val barWidth = radius * 0.10f
        val gap = radius * 0.06f
        val totalBarWidth = barHeights.size * barWidth + (barHeights.size - 1) * gap
        val startX = cx - totalBarWidth / 2f
        barHeights.forEachIndexed { idx, frac ->
            val bh = radius * frac
            drawRoundRect(
                color = Color.White.copy(alpha = 0.94f),
                topLeft = Offset(startX + idx * (barWidth + gap), cy - bh / 2f),
                size = Size(barWidth, bh),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

@Composable
fun QualityBadge(
    label: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val tokens = SonoraTheme.tokens
    val badgeShape = remember(tokens.themeConfig.shapeTargets.badges, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(tokens.themeConfig.shapeTargets.badges, tokens.themeConfig.cornerScale)
    }
    val container = if (highlight) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val content = if (highlight) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    Surface(
        modifier = modifier,
        color = container,
        shape = badgeShape
    ) {
        Text(
            text = label.uppercase(Locale.US),
            style = MaterialTheme.typography.labelSmall,
            color = content,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun StatTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSurface
) {
    val tokens = SonoraTheme.tokens
    val cardShape = remember(tokens.themeConfig.shapeTargets.cards, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(tokens.themeConfig.shapeTargets.cards, tokens.themeConfig.cornerScale)
    }
    Surface(
        modifier = modifier,
        color = containerColor,
        shape = cardShape
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmallMono(),
                color = contentColor,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun androidx.compose.material3.Typography.headlineSmallMono() =
    headlineMedium.copy(
        fontFamily = SonoraMonoFont,
        fontWeight = FontWeight.SemiBold,
        fontFeatureSettings = "tnum"
    )

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackListItem(
    track: TrackEntity,
    compact: Boolean = false,
    isCurrent: Boolean = false,
    onPlayClick: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onShowInfo: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val tokens = SonoraTheme.tokens
    val shapesCfg = tokens.themeConfig.shapeTargets
    val ext = track.formatExtension.lowercase(Locale.US)
    val isLossless = ext in setOf("flac", "wav", "aiff", "alac", "dsf", "dff", "wv", "ape")
    val isHiRes = (track.sampleRateHz ?: 0) >= 88200
    val showFormatBadge = isLossless || isHiRes

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) tokens.motion.effectivePressScale.coerceAtLeast(0.95f) else 1f,
        animationSpec = tokens.motion.expressiveSpring(),
        label = "row_press"
    )
    val rowShape = remember(shapesCfg.listRows, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(shapesCfg.listRows, tokens.themeConfig.cornerScale)
    }
    val artShapeId = remember(shapesCfg.miniPlayerArt, shapesCfg.randomPerSong, track.id) {
        SonoraShapes.resolveForTrack(shapesCfg.miniPlayerArt, shapesCfg.randomPerSong, track.id)
    }
    val artShape = remember(artShapeId, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(artShapeId, tokens.themeConfig.cornerScale)
    }

    Box(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(rowShape)
                .background(
                    if (isCurrent) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceContainerLow
                )
                .combinedClickable(
                    interactionSource = interaction,
                    indication = androidx.compose.material3.ripple(),
                    onClick = onPlayClick,
                    onLongClick = { menuExpanded = true }
                )
                .padding(
                    start = 10.dp,
                    end = 4.dp,
                    top = if (compact) 6.dp else 9.dp,
                    bottom = if (compact) 6.dp else 9.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!compact) {
                Box(modifier = Modifier.size(50.dp)) {
                    SonoraArtwork(
                        contentUri = track.contentUri,
                        filePath = track.filePath,
                        albumId = track.albumId,
                        contentDescription = track.album.ifBlank { track.title },
                        shape = artShape,
                        iconSize = 22.dp,
                        maxDecodePx = 192,
                        modifier = Modifier.size(50.dp)
                    )
                    if (isCurrent) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .clip(artShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = stringResource(R.string.np_now_playing),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = track.title,
                    style = if (compact) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.titleSmall,
                    color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = listOfNotNull(
                            track.artist.ifBlank { null },
                            track.album.ifBlank { null }
                        ).joinToString(" · ").ifBlank { track.folderName },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isCurrent) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (showFormatBadge) {
                        QualityBadge(
                            label = if (isHiRes) "HI-RES" else ext,
                            highlight = isHiRes
                        )
                    }
                }
            }

            Text(
                text = FormatUtils.formatDuration(track.durationMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 8.dp)
            )

            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.testTag("track_more_${track.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.menu_info),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Consistent action order per spec: Play, Play next, Add to queue, Info
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_play)) },
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onPlayClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_play_next)) },
                        leadingIcon = { Icon(Icons.Rounded.SkipNext, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onPlayNext()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_add_to_queue)) },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onAddToQueue()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.menu_info)) },
                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onShowInfo()
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackInfoSheet(
    track: TrackEntity,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist.ifBlank { track.folderName },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("track_info_close")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.info_close)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            InfoRow(stringResource(R.string.info_format), "${track.formatExtension.uppercase(Locale.US)} (${track.mimeType})")
            InfoRow(stringResource(R.string.info_duration), FormatUtils.formatDuration(track.durationMs))
            InfoRow(stringResource(R.string.info_size), FormatUtils.formatSize(track.sizeBytes))
            track.bitrateKbps?.let { InfoRow(stringResource(R.string.info_bitrate), "$it kbps") }
            track.sampleRateHz?.let { InfoRow(stringResource(R.string.info_sample_rate), "${it} Hz") }
            InfoRow(stringResource(R.string.info_path), track.filePath.ifBlank { track.contentUri })
            InfoRow(stringResource(R.string.info_fingerprint), track.fingerprint.take(16) + "…")
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = SonoraMonoFont),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
