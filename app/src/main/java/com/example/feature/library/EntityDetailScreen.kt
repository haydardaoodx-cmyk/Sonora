package com.example.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.GlassSurface
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.gridArtShape
import com.example.core.designsystem.listArtShape
import com.example.core.designsystem.segmentedCardShape
import com.example.core.designsystem.sonoraAmbientBackground
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import com.example.core.library.tags.MultiValueConfig
import com.example.core.library.tags.MultiValueSplitter
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.SonoraSortPill
import com.example.core.ui.formatDuration

enum class EntityKind(val label: String) {
    ARTIST("Artist"),
    ALBUM("Album"),
    GENRE("Genre"),
    YEAR("Year"),
    COMPOSER("Composer"),
    MOOD("Mood")
}

data class EntityPageTarget(
    val kind: EntityKind,
    val name: String
)

/**
 * Dedicated rich page for Artist, Album, Genre, Year, Composer, or Mood:
 * - Header artwork (for artists, uses embedded art of their most recently added song that has art!)
 * - Stats chips (tracks, albums, total duration)
 * - Albums carousel (when browsing an artist or genre)
 * - Sortable songs list
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntityDetailScreen(
    target: EntityPageTarget,
    allTracks: List<TrackEntity>,
    multiValueConfig: MultiValueConfig,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var sortOption by remember(target) {
        mutableStateOf(
            if (target.kind == EntityKind.ALBUM) ListSortOption(SortField.TITLE, true)
            else ListSortOption(SortField.DATE_ADDED, false)
        )
    }

    val matchedTracks = remember(target, allTracks, multiValueConfig) {
        val rawName = target.name.trim()
        val needle = rawName.lowercase()
        val isUnknown = rawName.isEmpty() || rawName.equals("Unknown", ignoreCase = true) ||
            rawName.equals("Unknown artist", ignoreCase = true) || rawName.equals("Unknown album", ignoreCase = true)
        allTracks.filter { track ->
            when (target.kind) {
                EntityKind.ARTIST -> if (isUnknown) {
                    track.artist.isBlank() && track.albumArtist.isBlank()
                } else {
                    MultiValueSplitter.split(track.artist, multiValueConfig).any { it.lowercase() == needle } ||
                        MultiValueSplitter.split(track.albumArtist, multiValueConfig).any { it.lowercase() == needle } ||
                        track.artist.trim().lowercase() == needle
                }
                EntityKind.ALBUM -> if (isUnknown) track.album.isBlank() else track.album.trim().equals(rawName, ignoreCase = true)
                EntityKind.GENRE -> if (isUnknown) track.genre.isBlank() else (
                    MultiValueSplitter.split(track.genre, multiValueConfig).any { it.lowercase() == needle } ||
                        track.genre.trim().lowercase() == needle
                    )
                EntityKind.YEAR -> if (isUnknown) track.year == null || track.year <= 0 else track.year?.toString() == rawName
                EntityKind.COMPOSER -> if (isUnknown) track.composer.isBlank() else (
                    MultiValueSplitter.split(track.composer, multiValueConfig).any { it.lowercase() == needle } ||
                        track.composer.trim().lowercase() == needle
                    )
                EntityKind.MOOD -> true
            }
        }
    }

    val sortedTracks = remember(matchedTracks, sortOption) {
        SonoraSorter.sortTracks(matchedTracks, sortOption)
    }

    val albums = remember(matchedTracks) {
        matchedTracks
            .filter { it.album.isNotBlank() }
            .groupBy { it.album.trim().lowercase() }
            .values
            .map { list -> list.first().album to list }
            .sortedByDescending { (_, list) -> list.maxOfOrNull { it.year ?: 0 } ?: 0 }
    }

    // Artist header image = embedded art of the artist's MOST RECENTLY ADDED song that has artwork!
    val headerTrack = remember(target, matchedTracks, allTracks, multiValueConfig) {
        if (target.kind == EntityKind.ARTIST) {
            MultiValueSplitter.artistHeaderTrack(target.name, allTracks, multiValueConfig)
        } else {
            val sorted = matchedTracks.sortedByDescending { it.dateAddedEpochSec }
            sorted.firstOrNull { (it.albumId ?: 0L) > 0L || it.contentUri.isNotBlank() }
                ?: sorted.firstOrNull()
        }
    }

    val totalDurationMs = remember(matchedTracks) { matchedTracks.sumOf { it.durationMs } }
    val shapes = SonoraTheme.tokens.themeConfig.shapes
    val listArtShape = remember(shapes) { shapes.listArtShape() }
    val gridArtShape = remember(shapes) { shapes.gridArtShape() }
    val displayTitle = target.name.trim().ifBlank { "Unknown ${target.kind.label.lowercase()}" }

    Scaffold(
        modifier = modifier.fillMaxSize().sonoraAmbientBackground(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = { Text(target.kind.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    SonoraSortPill(
                        listKey = SortListKeys.SONGS,
                        currentOption = sortOption,
                        onSelectOption = { sortOption = it }
                    )
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 160.dp, top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Hero header card — intentionally uses tonal translucent surface instead of self-sampling backdrop!
            item(key = "entity_hero") {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(modifier = Modifier.size(104.dp)) {
                            SonoraArtwork(
                                contentUri = headerTrack?.contentUri,
                                filePath = headerTrack?.filePath,
                                albumId = headerTrack?.albumId,
                                contentDescription = displayTitle,
                                shape = gridArtShape,
                                iconSize = 42.dp,
                                maxDecodePx = 384,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append("${matchedTracks.size} songs")
                                    if (target.kind != EntityKind.ALBUM && albums.isNotEmpty()) {
                                        append(" · ${albums.size} albums")
                                    }
                                    append(" · ${formatDuration(totalDurationMs)}")
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = SonoraMonoFont),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    enabled = sortedTracks.isNotEmpty(),
                                    onClick = { onPlayTracks(sortedTracks, 0) }
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Play")
                                }
                                FilledTonalButton(
                                    enabled = sortedTracks.isNotEmpty(),
                                    onClick = {
                                        val shuffled = sortedTracks.shuffled()
                                        onPlayTracks(shuffled, 0)
                                    }
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Shuffle")
                                }
                            }
                        }
                    }
                }
            }

            // Albums row for Artists / Genres / Years / Composers
            if (target.kind != EntityKind.ALBUM && albums.isNotEmpty()) {
                item(key = "entity_albums_title") {
                    Text("Albums", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                item(key = "entity_albums_row") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        itemsIndexed(albums, key = { idx, pair -> "alb_${idx}_${pair.first.lowercase()}" }) { _, (albumName, tracks) ->
                            val first = tracks.first()
                            Column(
                                modifier = Modifier
                                    .width(126.dp)
                                    .clickable { onOpenAlbum(albumName) },
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                SonoraArtwork(
                                    contentUri = first.contentUri,
                                    filePath = first.filePath,
                                    albumId = first.albumId,
                                    contentDescription = albumName,
                                    shape = gridArtShape,
                                    maxDecodePx = 280,
                                    modifier = Modifier.size(126.dp)
                                )
                                Text(albumName, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${tracks.size} tracks" + (first.year?.takeIf { it > 0 }?.let { " · $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            item(key = "entity_songs_title") {
                Text("Songs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }

            itemsIndexed(sortedTracks, key = { _, t -> t.id }) { idx, track ->
                Surface(
                    shape = segmentedCardShape(idx, sortedTracks.size, 22.dp, 8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f),
                    onClick = { onPlayTracks(sortedTracks, idx) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SonoraArtwork(
                            contentUri = track.contentUri,
                            filePath = track.filePath,
                            albumId = track.albumId,
                            contentDescription = track.title,
                            shape = listArtShape,
                            maxDecodePx = 140,
                            modifier = Modifier.size(48.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = listOfNotNull(
                                    track.artist.takeIf { it.isNotBlank() },
                                    track.album.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable(enabled = track.artist.isNotBlank()) { onOpenArtist(track.artist) }
                            )
                        }
                        Text(
                            formatDuration(track.durationMs),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = SonoraMonoFont),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
