package com.example.feature.library

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.example.core.library.data.db.TrackEntity
import com.example.core.ui.SonoraArtwork
import java.io.File

/**
 * Dynamic playlist cover artwork:
 * - Renders the user-picked custom photo if set (local internal copy or content URI)
 * - Otherwise auto-generates a crisp 2x2 collage from the first 4 songs (1 = full, 2 = vertical split,
 *   3 = hero left + 2 stacked right, 4+ = 2x2 grid)
 * - Falls back to an expressive icon badge when the playlist has no tracks yet.
 */
@Composable
fun PlaylistCoverArt(
    coverTracks: List<TrackEntity>,
    customCoverPath: String?,
    contentDescription: String,
    shape: Shape,
    modifier: Modifier = Modifier,
    isSmart: Boolean = false,
    fallbackIcon: ImageVector = if (isSmart) Icons.Rounded.AutoAwesome else Icons.Rounded.QueueMusic,
    iconSize: Dp = 26.dp,
    maxDecodePx: Int = 256
) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val customModel = customCoverPath?.takeIf { it.isNotBlank() }?.let { raw ->
        if (raw.startsWith("/")) File(raw).takeIf { it.exists() } else Uri.parse(raw)
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(if (isSmart) cs.primaryContainer else cs.secondaryContainer),
        contentAlignment = Alignment.Center
    ) {
        when {
            customModel != null -> {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(customModel)
                        .crossfade(220)
                        .build(),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            coverTracks.isEmpty() -> {
                Icon(
                    imageVector = fallbackIcon,
                    contentDescription = contentDescription,
                    tint = if (isSmart) cs.onPrimaryContainer else cs.onSecondaryContainer,
                    modifier = Modifier.size(iconSize)
                )
            }
            coverTracks.size == 1 -> {
                val t = coverTracks[0]
                SonoraArtwork(
                    contentUri = t.contentUri,
                    filePath = t.filePath,
                    albumId = t.albumId,
                    contentDescription = contentDescription,
                    shape = RectangleShape,
                    maxDecodePx = maxDecodePx,
                    modifier = Modifier.fillMaxSize()
                )
            }
            coverTracks.size == 2 -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    coverTracks.take(2).forEach { t ->
                        SonoraArtwork(
                            contentUri = t.contentUri,
                            filePath = t.filePath,
                            albumId = t.albumId,
                            contentDescription = null,
                            shape = RectangleShape,
                            maxDecodePx = maxDecodePx / 2,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
            coverTracks.size == 3 -> {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    val t0 = coverTracks[0]
                    SonoraArtwork(
                        contentUri = t0.contentUri,
                        filePath = t0.filePath,
                        albumId = t0.albumId,
                        contentDescription = null,
                        shape = RectangleShape,
                        maxDecodePx = maxDecodePx / 2,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(1.5.dp)
                    ) {
                        coverTracks.drop(1).take(2).forEach { t ->
                            SonoraArtwork(
                                contentUri = t.contentUri,
                                filePath = t.filePath,
                                albumId = t.albumId,
                                contentDescription = null,
                                shape = RectangleShape,
                                maxDecodePx = maxDecodePx / 2,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    }
                }
            }
            else -> {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                    ) {
                        coverTracks.take(2).forEach { t ->
                            SonoraArtwork(
                                contentUri = t.contentUri,
                                filePath = t.filePath,
                                albumId = t.albumId,
                                contentDescription = null,
                                shape = RectangleShape,
                                maxDecodePx = maxDecodePx / 2,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                    ) {
                        coverTracks.drop(2).take(2).forEach { t ->
                            SonoraArtwork(
                                contentUri = t.contentUri,
                                filePath = t.filePath,
                                albumId = t.albumId,
                                contentDescription = null,
                                shape = RectangleShape,
                                maxDecodePx = maxDecodePx / 2,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                }
            }
        }
    }
}
