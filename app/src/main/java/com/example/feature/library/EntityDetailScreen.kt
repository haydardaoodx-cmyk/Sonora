package com.example.feature.library

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.gridArtShape
import com.example.core.designsystem.sonoraAmbientBackground
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import com.example.core.library.tags.ArtistIndex
import com.example.core.library.tags.MultiValueConfig
import com.example.core.library.tags.MultiValueSplitter
import com.example.core.ui.AddToPlaylistSheet
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.SonoraSelectionActionBar
import com.example.core.ui.SonoraSortPill
import com.example.core.ui.SonoraTrackRow
import com.example.core.ui.formatDuration
import com.example.core.ui.shareTracks

enum class EntityKind(val label: String) {
    ARTIST("Artist"),
    ALBUM("Album"),
    GENRE("Genre"),
    YEAR("Year"),
    COMPOSER("Composer"),
    MOOD("Mood"),
    FOLDER("Folder")
}

data class EntityPageTarget(
    val kind: EntityKind,
    val name: String
)

/**
 * Dedicated rich M3 Expressive page for Artist, Album, Genre, Year, Composer, or Mood:
 * - Instant O(1) lookup via pre-indexed [artistIndex] for split artists
 * - Artist hero artwork uses the embedded art of their most recently added song with art
 * - Genre & year quick chips, Albums carousel, Play / Shuffle / Add-to-Queue buttons
 * - Cohesive [SonoraTrackRow] list with full long-press multi-select & floating action bar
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
    modifier: Modifier = Modifier,
    artistIndex: ArtistIndex = ArtistIndex.Empty,
    playlists: List<PlaylistSummary> = emptyList(),
    favoriteFps: Set<String> = emptySet(),
    currentTrackId: Long? = null,
    bottomPadding: Dp = 180.dp,
    onOpenGenre: ((String) -> Unit)? = null,
    onPlayNext: ((TrackEntity) -> Unit)? = null,
    onAddToQueue: ((TrackEntity) -> Unit)? = null,
    onPlayNextBatch: ((List<TrackEntity>) -> Unit)? = null,
    onAddToQueueBatch: ((List<TrackEntity>) -> Unit)? = null,
    onToggleFavorite: ((TrackEntity) -> Unit)? = null,
    onToggleFavoriteBatch: ((List<TrackEntity>, Boolean) -> Unit)? = null,
    onAddTracksToPlaylist: ((Long, List<TrackEntity>) -> Unit)? = null,
    onCreatePlaylistAndAdd: ((String, List<TrackEntity>) -> Unit)? = null,
    onOpenTagEditor: ((List<TrackEntity>) -> Unit)? = null
) {
    val context = LocalContext.current
    var selectedIds by remember(target) { mutableStateOf<Set<Long>>(emptySet()) }
    var showAddToPlaylist by remember { mutableStateOf(false) }

    BackHandler {
        if (selectedIds.isNotEmpty()) {
            selectedIds = emptySet()
        } else {
            onBack()
        }
    }

    var sortOption by remember(target) {
        mutableStateOf(
            if (target.kind == EntityKind.ALBUM) ListSortOption(SortField.TITLE, true)
            else ListSortOption(SortField.DATE_ADDED, false)
        )
    }

    val artistEntry = remember(target, artistIndex, multiValueConfig) {
        if (target.kind == EntityKind.ARTIST) artistIndex.lookup(target.name, multiValueConfig) else null
    }

    val matchedTracks = remember(target, artistEntry, artistIndex, allTracks, multiValueConfig) {
        (if (target.kind == EntityKind.ARTIST && artistEntry != null) {
            artistEntry.tracks
        } else {
            when (target.kind) {
                EntityKind.GENRE -> artistIndex.lookupGenre(target.name, multiValueConfig)
                EntityKind.COMPOSER -> artistIndex.lookupComposer(target.name, multiValueConfig)
                EntityKind.YEAR -> artistIndex.lookupYear(target.name)
                EntityKind.ALBUM -> artistIndex.lookupAlbum(target.name)
                else -> null
            }
        }) ?: run {
            val rawName = target.name.trim()
            val needle = rawName.lowercase()
            val isUnknown = rawName.isEmpty() ||
                rawName.equals("Unknown", ignoreCase = true) ||
                rawName.equals("Unknown artist", ignoreCase = true) ||
                rawName.equals("Unknown album", ignoreCase = true)
            allTracks.filter { track ->
                when (target.kind) {
                    EntityKind.ARTIST -> if (isUnknown) {
                        track.artist.isBlank() && track.albumArtist.isBlank()
                    } else {
                        MultiValueSplitter.split(track.artist, multiValueConfig)
                            .any { it.equals(rawName, ignoreCase = true) } ||
                            MultiValueSplitter.split(track.albumArtist, multiValueConfig)
                                .any { it.equals(rawName, ignoreCase = true) } ||
                            track.artist.trim().lowercase() == needle
                    }
                    EntityKind.ALBUM -> if (isUnknown) {
                        track.album.isBlank()
                    } else {
                        track.album.trim().equals(rawName, ignoreCase = true)
                    }
                    EntityKind.GENRE -> if (isUnknown) {
                        track.genre.isBlank()
                    } else {
                        MultiValueSplitter.split(track.genre, multiValueConfig)
                            .any { it.equals(rawName, ignoreCase = true) } ||
                            track.genre.trim().lowercase() == needle
                    }
                    EntityKind.YEAR -> if (isUnknown) {
                        track.year == null || track.year <= 0
                    } else {
                        track.year?.toString() == rawName
                    }
                    EntityKind.COMPOSER -> if (isUnknown) {
                        track.composer.isBlank()
                    } else {
                        MultiValueSplitter.split(track.composer, multiValueConfig)
                            .any { it.equals(rawName, ignoreCase = true) } ||
                            track.composer.trim().lowercase() == needle
                    }
                    EntityKind.MOOD -> true
                    EntityKind.FOLDER -> {
                        val normTarget = rawName.trimEnd('/').lowercase()
                        val trackDir = track.filePath.substringBeforeLast('/', missingDelimiterValue = "").trimEnd('/').lowercase()
                        val relDir = track.folderPath.trimEnd('/').lowercase()
                        normTarget.isNotEmpty() && (trackDir == normTarget || relDir == normTarget || trackDir.endsWith("/$normTarget"))
                    }
                }
            }
        }
    }

    val sortedTracks = remember(matchedTracks, sortOption) {
        SonoraSorter.sortTracks(matchedTracks, sortOption)
    }

    val albums = remember(artistEntry, matchedTracks) {
        if (artistEntry != null) {
            artistEntry.albums.map { it.albumName to it.tracks }
        } else {
            matchedTracks
                .filter { it.album.isNotBlank() }
                .groupBy { ArtistIndex.normalizeKey(it.album) }
                .values
                .map { list ->
                    val sorted = list.sortedWith(
                        compareBy<TrackEntity> { it.discNumber ?: 1 }
                            .thenBy { it.trackNumber ?: 9999 }
                            .thenBy { it.title.lowercase() }
                    )
                    sorted.first().album.trim() to sorted
                }
                .sortedByDescending { (_, list) -> list.maxOfOrNull { it.year ?: 0 } ?: 0 }
        }
    }

    val headerTrack = remember(target, artistEntry, matchedTracks) {
        if (artistEntry?.latestArtTrack != null) {
            artistEntry.latestArtTrack
        } else {
            val sorted = matchedTracks.sortedWith(
                compareByDescending<TrackEntity> { it.dateAddedEpochSec }
                    .thenByDescending { it.year ?: 0 }
            )
            sorted.firstOrNull {
                (it.albumId ?: 0L) > 0L || it.contentUri.isNotBlank() || it.filePath.isNotBlank()
            } ?: sorted.firstOrNull()
        }
    }

    val genreChips = remember(artistEntry, matchedTracks, multiValueConfig) {
        artistEntry?.genres ?: matchedTracks
            .flatMap { MultiValueSplitter.split(it.genre, multiValueConfig) }
            .filter { it.isNotBlank() }
            .distinctBy { ArtistIndex.normalizeKey(it) }
            .take(6)
    }

    val yearSpanLabel = remember(artistEntry, matchedTracks) {
        val yrs = artistEntry?.years ?: matchedTracks
            .mapNotNull { it.year?.takeIf { y -> y in 1901..2099 } }
            .distinct()
            .sortedDescending()
        when {
            yrs.isEmpty() -> null
            yrs.size == 1 -> yrs.first().toString()
            else -> "${yrs.last()}–${yrs.first()}"
        }
    }

    val totalDurationMs = remember(artistEntry, matchedTracks) {
        artistEntry?.totalDurationMs ?: matchedTracks.sumOf { it.durationMs }
    }
    val shapes = SonoraTheme.tokens.themeConfig.shapes
    val gridArtShape = remember(shapes) { shapes.gridArtShape() }
    val displayTitle = (artistEntry?.displayName ?: target.name.trim())
        .ifBlank { "Unknown ${target.kind.label.lowercase()}" }
    val selectedTracks = remember(selectedIds, sortedTracks) {
        sortedTracks.filter { it.id in selectedIds }
    }
    val isSelectionMode = selectedIds.isNotEmpty()
    val allSelectedFav = selectedTracks.isNotEmpty() && selectedTracks.all { it.fingerprint in favoriteFps }
    val cs = MaterialTheme.colorScheme

    Scaffold(
        modifier = modifier.fillMaxSize().sonoraAmbientBackground(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    Text(
                        text = target.kind.label,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = cs.primary
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("entity_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = cs.onSurface
                        )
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
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (isSelectionMode) bottomPadding + 112.dp else bottomPadding,
                    top = 6.dp
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Hero header card with latest-song artwork, metadata chips, Play / Shuffle / Queue
                item(key = "entity_hero") {
                    Surface(
                        shape = RoundedCornerShape(30.dp),
                        color = cs.surfaceContainerHigh,
                        border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.35f)),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Box(modifier = Modifier.size(108.dp)) {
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
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = displayTitle,
                                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                        color = cs.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append("${matchedTracks.size} ${if (matchedTracks.size == 1) "song" else "songs"}")
                                            if (target.kind != EntityKind.ALBUM && albums.isNotEmpty()) {
                                                append(" · ${albums.size} ${if (albums.size == 1) "album" else "albums"}")
                                            }
                                            append(" · ${formatDuration(totalDurationMs)}")
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = SonoraMonoFont),
                                        color = cs.onSurfaceVariant
                                    )
                                    if (yearSpanLabel != null || genreChips.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            yearSpanLabel?.let { yr ->
                                                Surface(
                                                    shape = CircleShape,
                                                    color = cs.surfaceContainerHighest
                                                ) {
                                                    Text(
                                                        text = yr,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont),
                                                        color = cs.onSurfaceVariant,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                            genreChips.forEach { g ->
                                                Surface(
                                                    shape = CircleShape,
                                                    color = cs.secondaryContainer,
                                                    onClick = { onOpenGenre?.invoke(g) },
                                                    enabled = onOpenGenre != null && target.kind != EntityKind.GENRE
                                                ) {
                                                    Text(
                                                        text = g,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = cs.onSecondaryContainer,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    enabled = sortedTracks.isNotEmpty(),
                                    onClick = { onPlayTracks(sortedTracks, 0) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("entity_play_btn")
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Play all")
                                }
                                FilledTonalButton(
                                    enabled = sortedTracks.isNotEmpty(),
                                    onClick = { onPlayTracks(sortedTracks.shuffled(), 0) },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("entity_shuffle_btn")
                                ) {
                                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle")
                                }
                                if (onAddToQueueBatch != null) {
                                    FilledTonalIconButton(
                                        enabled = sortedTracks.isNotEmpty(),
                                        onClick = { onAddToQueueBatch(sortedTracks) },
                                        modifier = Modifier.size(48.dp).testTag("entity_queue_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                            contentDescription = "Add all to queue"
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Albums carousel for Artists / Genres / Years / Composers
                if (target.kind != EntityKind.ALBUM && albums.isNotEmpty()) {
                    item(key = "entity_albums_title") {
                        Text(
                            text = "Albums",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = cs.onSurface,
                            modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                        )
                    }
                    item(key = "entity_albums_row") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(bottom = 14.dp)
                        ) {
                            itemsIndexed(
                                albums,
                                key = { idx, pair -> "alb_${idx}_${pair.first.lowercase()}" }
                            ) { _, (albumName, tracks) ->
                                val latest = tracks.maxByOrNull { it.dateAddedEpochSec } ?: tracks.first()
                                val year = tracks.mapNotNull { it.year?.takeIf { y -> y > 0 } }.maxOrNull()
                                Column(
                                    modifier = Modifier
                                        .width(128.dp)
                                        .clickable { onOpenAlbum(albumName) },
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    SonoraArtwork(
                                        contentUri = latest.contentUri,
                                        filePath = latest.filePath,
                                        albumId = latest.albumId,
                                        contentDescription = albumName,
                                        shape = gridArtShape,
                                        maxDecodePx = 280,
                                        modifier = Modifier.size(128.dp)
                                    )
                                    Text(
                                        text = albumName,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = cs.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tracks.size} tracks" + (year?.let { " · $it" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                item(key = "entity_songs_title") {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Songs",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = cs.onSurface
                        )
                        AnimatedVisibility(visible = !isSelectionMode, enter = fadeIn(), exit = fadeOut()) {
                            Text(
                                text = "Hold to select",
                                style = MaterialTheme.typography.labelSmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                }

                if (sortedTracks.isEmpty()) {
                    item(key = "entity_empty") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = cs.surfaceContainer,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = "No matching songs found in your library.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = cs.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    itemsIndexed(
                        items = sortedTracks,
                        key = { _, t -> "ent_tr_${t.id}" },
                        contentType = { _, _ -> "track" }
                    ) { idx, track ->
                        val isSelected = track.id in selectedIds
                        val isFav = track.fingerprint in favoriteFps
                        SonoraTrackRow(
                            track = track,
                            index = idx,
                            count = sortedTracks.size,
                            isPlaying = track.id == currentTrackId,
                            isFavorite = isFav,
                            isSelectionMode = isSelectionMode,
                            isSelected = isSelected,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedIds = if (isSelected) selectedIds - track.id else selectedIds + track.id
                                } else {
                                    onPlayTracks(sortedTracks, idx)
                                }
                            },
                            onLongClick = {
                                selectedIds = if (isSelected) selectedIds - track.id else selectedIds + track.id
                            },
                            onPlayNext = onPlayNext?.let { fn -> { fn(track) } },
                            onAddToQueue = onAddToQueue?.let { fn -> { fn(track) } },
                            onToggleFavorite = onToggleFavorite?.let { fn -> { fn(track) } },
                            onEditTags = onOpenTagEditor?.let { fn -> { fn(listOf(track)) } }
                        )
                    }
                }
            }

            // Floating multi-select action bar
            SonoraSelectionActionBar(
                selectedCount = selectedTracks.size,
                totalCount = sortedTracks.size,
                onClear = { selectedIds = emptySet() },
                onSelectAll = { selectedIds = sortedTracks.mapTo(HashSet()) { it.id } },
                onPlayNow = {
                    if (selectedTracks.isNotEmpty()) onPlayTracks(selectedTracks, 0)
                    selectedIds = emptySet()
                },
                onPlayNext = onPlayNextBatch?.let { fn ->
                    {
                        fn(selectedTracks)
                        selectedIds = emptySet()
                    }
                },
                onAddToQueue = onAddToQueueBatch?.let { fn ->
                    {
                        fn(selectedTracks)
                        selectedIds = emptySet()
                    }
                },
                onAddToPlaylist = if (onAddTracksToPlaylist != null || onCreatePlaylistAndAdd != null) {
                    { showAddToPlaylist = true }
                } else null,
                onToggleFavorite = onToggleFavoriteBatch?.let { fn ->
                    {
                        fn(selectedTracks, !allSelectedFav)
                        selectedIds = emptySet()
                    }
                },
                favoriteLabel = if (allSelectedFav) "Unlike" else "Like",
                isAllFavorited = allSelectedFav,
                onEditTags = onOpenTagEditor?.let { fn ->
                    {
                        fn(selectedTracks)
                        selectedIds = emptySet()
                    }
                },
                onShare = {
                    shareTracks(context, selectedTracks)
                    selectedIds = emptySet()
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = (bottomPadding - 84.dp).coerceAtLeast(16.dp))
            )
        }
    }

    if (showAddToPlaylist && selectedTracks.isNotEmpty()) {
        AddToPlaylistSheet(
            playlists = playlists,
            songCount = selectedTracks.size,
            onPickPlaylist = { pid ->
                onAddTracksToPlaylist?.invoke(pid, selectedTracks)
                selectedIds = emptySet()
            },
            onCreateAndAdd = { name ->
                onCreatePlaylistAndAdd?.invoke(name, selectedTracks)
                selectedIds = emptySet()
            },
            onDismiss = { showAddToPlaylist = false }
        )
    }
}
