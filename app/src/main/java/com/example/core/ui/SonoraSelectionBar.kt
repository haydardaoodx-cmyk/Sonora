package com.example.core.ui

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.zIndex

/**
 * Overlay host provided at the app root ABOVE the mini player so hold-to-select
 * action bars never get hidden behind the mini player on any screen.
 */
val LocalSonoraSelectionOverlaySlot = compositionLocalOf<MutableState<(@Composable () -> Unit)?>?> { null }

/**
 * Floating M3 Expressive multi-select action bar that springs up over any list
 * (Songs, Liked, Playlists, System Collections, Artist/Album/Genre/Folder Details, Queue).
 */
@Composable
fun SonoraSelectionActionBar(
    selectedCount: Int,
    totalCount: Int,
    onClear: () -> Unit,
    onSelectAll: () -> Unit,
    onPlayNow: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onToggleFavorite: (() -> Unit)? = null,
    favoriteLabel: String = "Favorite",
    isAllFavorited: Boolean = false,
    onEditTags: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String = "Remove",
    modifier: Modifier = Modifier
) {
    val overlaySlot = LocalSonoraSelectionOverlaySlot.current
    val cs = MaterialTheme.colorScheme
    val content: @Composable (Modifier) -> Unit = { m ->
        AnimatedVisibility(
            visible = selectedCount > 0,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = m.zIndex(80f)
        ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerHighest,
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.5f)),
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .testTag("selection_action_bar")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = onClear,
                            modifier = Modifier.testTag("selection_clear_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear selection",
                                tint = cs.onSurface
                            )
                        }
                        Text(
                            text = "$selectedCount selected",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = cs.onSurface
                        )
                    }
                    TextButton(
                        onClick = if (selectedCount >= totalCount && totalCount > 0) onClear else onSelectAll,
                        modifier = Modifier.testTag("selection_select_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SelectAll,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (selectedCount >= totalCount && totalCount > 0) "Clear" else "Select all")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    onPlayNow?.let {
                        SelectionPill(
                            label = "Play",
                            icon = Icons.Rounded.PlayArrow,
                            emphasized = true,
                            onClick = it,
                            tag = "sel_play_now"
                        )
                    }
                    onPlayNext?.let {
                        SelectionPill(
                            label = "Play next",
                            icon = Icons.Rounded.QueuePlayNext,
                            onClick = it,
                            tag = "sel_play_next"
                        )
                    }
                    onAddToQueue?.let {
                        SelectionPill(
                            label = "Queue",
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            onClick = it,
                            tag = "sel_add_queue"
                        )
                    }
                    onAddToPlaylist?.let {
                        SelectionPill(
                            label = "Playlist",
                            icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                            onClick = it,
                            tag = "sel_add_playlist"
                        )
                    }
                    onToggleFavorite?.let {
                        SelectionPill(
                            label = favoriteLabel,
                            icon = if (isAllFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            onClick = it,
                            tag = "sel_toggle_fav"
                        )
                    }
                    onEditTags?.let {
                        SelectionPill(
                            label = "Tag / Edit",
                            icon = Icons.Rounded.Edit,
                            onClick = it,
                            tag = "sel_edit_tags"
                        )
                    }
                    onShare?.let {
                        SelectionPill(
                            label = "Share",
                            icon = Icons.Rounded.Share,
                            onClick = it,
                            tag = "sel_share"
                        )
                    }
                    onRemove?.let {
                        SelectionPill(
                            label = removeLabel,
                            icon = Icons.Rounded.DeleteOutline,
                            destructive = true,
                            onClick = it,
                            tag = "sel_remove"
                        )
                    }
                }
            }
        }
        }
    }

    if (overlaySlot != null && selectedCount > 0) {
        DisposableEffect(selectedCount, totalCount, favoriteLabel, isAllFavorited, removeLabel) {
            overlaySlot.value = { content(Modifier) }
            onDispose {
                overlaySlot.value = null
            }
        }
    } else if (overlaySlot == null) {
        content(modifier)
    }
}

@Composable
private fun SelectionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tag: String,
    emphasized: Boolean = false,
    destructive: Boolean = false
) {
    val cs = MaterialTheme.colorScheme
    val bg = when {
        destructive -> cs.errorContainer
        emphasized -> cs.primary
        else -> cs.secondaryContainer
    }
    val fg = when {
        destructive -> cs.onErrorContainer
        emphasized -> cs.onPrimary
        else -> cs.onSecondaryContainer
    }
    Surface(
        shape = CircleShape,
        color = bg,
        onClick = onClick,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
        }
    }
}

/**
 * Reusable sheet allowing users to pick an existing playlist OR create a brand new one
 * and add the selected songs immediately.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    playlists: List<PlaylistSummary>,
    songCount: Int,
    onPickPlaylist: (Long) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newName by remember { mutableStateOf("") }
    val manualPlaylists = remember(playlists) { playlists.filter { !it.isSmart } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Add $songCount ${if (songCount == 1) "song" else "songs"} to playlist",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("New playlist name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("add_to_pl_new_input")
                )
                FilledTonalButton(
                    enabled = newName.isNotBlank(),
                    onClick = {
                        onCreateAndAdd(newName.trim())
                        onDismiss()
                    },
                    modifier = Modifier.heightIn(min = 52.dp).testTag("add_to_pl_create_btn")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Create")
                }
            }

            if (manualPlaylists.isEmpty()) {
                Text(
                    text = "No manual playlists yet — create one above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(manualPlaylists, key = { _, p -> p.id }) { idx, pl ->
                        Surface(
                            shape = segmentedCardShape(idx, manualPlaylists.size, 20.dp, 6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            onClick = {
                                onPickPlaylist(pl.id)
                                onDismiss()
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = pl.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${pl.trackCount} tracks",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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

/**
 * Confirmation dialog for removing selected songs from a playlist, queue, or hiding them.
 */
@Composable
fun ConfirmRemoveSongsDialog(
    title: String,
    message: String,
    confirmLabel: String = "Remove",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            Button(
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                onClick = {
                    onConfirm()
                    onDismiss()
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

fun shareTracks(context: Context, tracks: List<TrackEntity>) {
    if (tracks.isEmpty()) return
    val text = buildString {
        if (tracks.size == 1) {
            val t = tracks.first()
            append(t.title.ifBlank { t.displayName })
            if (t.artist.isNotBlank()) append(" — ${t.artist}")
            if (t.album.isNotBlank()) append(" (${t.album})")
        } else {
            append("${tracks.size} songs from Sonora:\n")
            tracks.take(25).forEachIndexed { idx, t ->
                append("${idx + 1}. ${t.title.ifBlank { t.displayName }}")
                if (t.artist.isNotBlank()) append(" — ${t.artist}")
                append("\n")
            }
            if (tracks.size > 25) append("...and ${tracks.size - 25} more")
        }
    }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text.trim())
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Share songs"))
    }
}
