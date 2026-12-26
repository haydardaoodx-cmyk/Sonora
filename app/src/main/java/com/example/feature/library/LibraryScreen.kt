package com.example.feature.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.FolderSummary
import com.example.core.library.data.db.GroupSummary
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.ui.FormatUtils
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.TrackInfoSheet
import com.example.core.ui.TrackListItem

private enum class LibraryTab(val labelRes: Int) {
    SONGS(R.string.lib_tab_songs),
    ALBUMS(R.string.lib_tab_albums),
    ARTISTS(R.string.lib_tab_artists),
    ALBUM_ARTISTS(R.string.lib_tab_album_artists),
    GENRES(R.string.lib_tab_genres),
    COMPOSERS(R.string.lib_tab_composers),
    YEARS(R.string.lib_tab_years),
    FOLDERS(R.string.lib_tab_folders),
    PLAYLISTS(R.string.lib_tab_playlists),
    MOODS(R.string.lib_tab_moods),
    TAGS(R.string.lib_tab_tags)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LibraryScreen(
    tracks: List<TrackEntity>,
    albums: List<AlbumSummary>,
    artists: List<ArtistSummary>,
    albumArtists: List<ArtistSummary>,
    genres: List<GroupSummary>,
    composers: List<GroupSummary>,
    years: List<GroupSummary>,
    folders: List<FolderSummary>,
    playlists: List<PlaylistSummary>,
    moods: List<MoodEntity>,
    tags: List<TagEntity>,
    currentTrackId: Long?,
    viewMode: String,
    sortField: String,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onViewModeChange: (String) -> Unit,
    onSortFieldChange: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTabIndex by remember { mutableIntStateOf(0) }
    val selectedTab = LibraryTab.entries[selectedTabIndex]
    var showSortMenu by remember { mutableStateOf(false) }
    var inspectedTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    val sortedTracks = remember(tracks, sortField) {
        when (sortField) {
            "artist" -> tracks.sortedBy { it.artist.lowercase() }
            "album" -> tracks.sortedBy { it.album.lowercase() }
            "year" -> tracks.sortedByDescending { it.year ?: 0 }
            "added" -> tracks.sortedByDescending { it.dateAddedEpochSec }
            "duration" -> tracks.sortedByDescending { it.durationMs }
            else -> tracks.sortedBy { it.title.lowercase() }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            if (selectedTab == LibraryTab.PLAYLISTS) {
                FloatingActionButton(
                    onClick = { showNewPlaylistDialog = true },
                    modifier = Modifier
                        .padding(bottom = 8.dp)
                        .testTag("library_new_playlist_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.lib_new_playlist))
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Top bar with title + view/sort controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.lib_title),
                    style = MaterialTheme.typography.headlineLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        val next = when (viewMode) {
                            "list" -> "grid"
                            "grid" -> "compact"
                            else -> "list"
                        }
                        onViewModeChange(next)
                    },
                    modifier = Modifier.testTag("library_view_toggle")
                ) {
                    Icon(
                        imageVector = when (viewMode) {
                            "grid" -> Icons.Rounded.GridView
                            "compact" -> Icons.Rounded.ViewHeadline
                            else -> Icons.AutoMirrored.Rounded.ViewList
                        },
                        contentDescription = viewMode
                    )
                }
                Box {
                    IconButton(
                        onClick = { showSortMenu = true },
                        modifier = Modifier.testTag("library_sort_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                    }
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        listOf(
                            "title" to R.string.lib_sort_title,
                            "artist" to R.string.lib_sort_artist,
                            "album" to R.string.lib_sort_album,
                            "year" to R.string.lib_sort_year,
                            "added" to R.string.lib_sort_added,
                            "duration" to R.string.lib_sort_duration
                        ).forEach { (key, labelRes) ->
                            DropdownMenuItem(
                                text = { Text(stringResource(labelRes)) },
                                onClick = {
                                    onSortFieldChange(key)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // 11 scrollable library category tabs
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(LibraryTab.entries.size) { idx ->
                    val tab = LibraryTab.entries[idx]
                    FilterChip(
                        selected = idx == selectedTabIndex,
                        onClick = { selectedTabIndex = idx },
                        label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                        modifier = Modifier.testTag("lib_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (selectedTab) {
                LibraryTab.SONGS -> {
                    if (sortedTracks.isEmpty()) {
                        EmptyLibraryNotice(stringResource(R.string.lib_empty_songs))
                    } else if (viewMode == "grid") {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 156.dp),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 148.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            itemsIndexed(sortedTracks, key = { _, track -> track.id }) { idx, track ->
                                val isCurrent = track.id == currentTrackId
                                var menuOpen by remember { mutableStateOf(false) }
                                Box {
                                    Surface(
                                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                        else MaterialTheme.colorScheme.surfaceContainerLow,
                                        shape = MaterialTheme.shapes.large,
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.large)
                                            .combinedClickable(
                                                onClick = { onPlayFromList(sortedTracks, idx) },
                                                onLongClick = { menuOpen = true }
                                            )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .aspectRatio(1f)
                                            ) {
                                                SonoraArtwork(
                                                    contentUri = track.contentUri,
                                                    filePath = track.filePath,
                                                    albumId = track.albumId,
                                                    contentDescription = track.album.ifBlank { track.title },
                                                    shape = MaterialTheme.shapes.medium,
                                                    iconSize = 36.dp,
                                                    maxDecodePx = 384,
                                                    modifier = Modifier.fillMaxSize()
                                                )
                                                if (isCurrent) {
                                                    Box(
                                                        modifier = Modifier
                                                            .matchParentSize()
                                                            .clip(MaterialTheme.shapes.medium)
                                                            .background(Color.Black.copy(alpha = 0.42f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.GraphicEq,
                                                            contentDescription = stringResource(R.string.np_now_playing),
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(30.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                track.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                track.artist.ifBlank { track.folderName },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = menuOpen,
                                        onDismissRequest = { menuOpen = false }
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.menu_play)) },
                                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                onPlayFromList(sortedTracks, idx)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.menu_play_next)) },
                                            leadingIcon = { Icon(Icons.Rounded.SkipNext, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                onPlayNext(track)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.menu_add_to_queue)) },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                onAddToQueue(track)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text(stringResource(R.string.menu_info)) },
                                            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                            onClick = {
                                                menuOpen = false
                                                inspectedTrack = track
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 4.dp, bottom = 148.dp)
                        ) {
                            itemsIndexed(sortedTracks, key = { _, track -> track.id }) { idx, track ->
                                TrackListItem(
                                    track = track,
                                    compact = viewMode == "compact",
                                    isCurrent = track.id == currentTrackId,
                                    onPlayClick = { onPlayFromList(sortedTracks, idx) },
                                    onPlayNext = { onPlayNext(track) },
                                    onAddToQueue = { onAddToQueue(track) },
                                    onShowInfo = { inspectedTrack = track }
                                )
                            }
                        }
                    }
                }

                LibraryTab.ALBUMS -> {
                    val albumRepTracks = remember(tracks) {
                        tracks.groupBy { it.album }.mapValues { it.value.firstOrNull() }
                    }
                    if (albums.isEmpty()) EmptyLibraryNotice(stringResource(R.string.lib_empty_group, stringResource(R.string.lib_tab_albums)))
                    else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(albums, key = { it.album }) { item ->
                            val rep = albumRepTracks[item.album]
                            val albumTracks = tracks.filter { it.album == item.album }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .clickable(enabled = albumTracks.isNotEmpty()) {
                                        onPlayFromList(albumTracks, 0)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    SonoraArtwork(
                                        contentUri = rep?.contentUri,
                                        filePath = rep?.filePath,
                                        albumId = rep?.albumId,
                                        contentDescription = item.album,
                                        shape = MaterialTheme.shapes.small,
                                        iconSize = 22.dp,
                                        maxDecodePx = 192,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            item.album,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${item.albumArtist.ifBlank { "Various" }} · ${FormatUtils.formatDuration(item.totalDurationMs)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        item.trackCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                LibraryTab.ARTISTS -> {
                    if (artists.isEmpty()) EmptyLibraryNotice(stringResource(R.string.lib_empty_group, stringResource(R.string.lib_tab_artists)))
                    else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 104.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(artists, key = { it.name }) { item ->
                            GroupRowCard(Icons.Rounded.Person, item.name, "${item.albumCount} albums", item.trackCount)
                        }
                    }
                }

                LibraryTab.ALBUM_ARTISTS -> {
                    if (albumArtists.isEmpty()) EmptyLibraryNotice(stringResource(R.string.lib_empty_group, stringResource(R.string.lib_tab_album_artists)))
                    else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 104.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(albumArtists, key = { it.name }) { item ->
                            GroupRowCard(Icons.Rounded.Person, item.name, "${item.albumCount} albums", item.trackCount)
                        }
                    }
                }

                LibraryTab.GENRES -> SimpleGroupList(genres, Icons.AutoMirrored.Rounded.Label, stringResource(R.string.lib_tab_genres))
                LibraryTab.COMPOSERS -> SimpleGroupList(composers, Icons.Rounded.Person, stringResource(R.string.lib_tab_composers))
                LibraryTab.YEARS -> SimpleGroupList(years, Icons.Rounded.Album, stringResource(R.string.lib_tab_years))

                LibraryTab.FOLDERS -> {
                    if (folders.isEmpty()) EmptyLibraryNotice(stringResource(R.string.lib_empty_group, stringResource(R.string.lib_tab_folders)))
                    else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 104.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(folders, key = { it.folderPath }) { folder ->
                            GroupRowCard(Icons.Rounded.Folder, folder.folderName, folder.folderPath, folder.trackCount)
                        }
                    }
                }

                LibraryTab.PLAYLISTS -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                stringResource(R.string.lib_phase_note_playlists),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(playlists, key = { it.id }) { pl ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.PlaylistPlay,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(pl.name, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            stringResource(R.string.lib_tracks_count_fmt, pl.trackCount),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete playlist",
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryTab.MOODS -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Text(
                                stringResource(R.string.lib_phase_note_moods),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        items(moods, key = { it.id }) { mood ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(Color(mood.colorArgb).copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.Mood,
                                            contentDescription = null,
                                            tint = Color(mood.colorArgb),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(mood.name, style = MaterialTheme.typography.titleSmall)
                                }
                            }
                        }
                    }
                }

                LibraryTab.TAGS -> {
                    if (tags.isEmpty()) EmptyLibraryNotice(stringResource(R.string.lib_phase_note_tags))
                    else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 104.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(tags, key = { it.id }) { tag ->
                            GroupRowCard(Icons.AutoMirrored.Rounded.Label, tag.name, tag.groupName, 0)
                        }
                    }
                }
            }
        }
    }

    if (showNewPlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showNewPlaylistDialog = false },
            title = { Text(stringResource(R.string.lib_new_playlist)) },
            text = {
                OutlinedTextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    label = { Text(stringResource(R.string.lib_playlist_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.testTag("playlist_name_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newPlaylistName.isNotBlank()) {
                            onCreatePlaylist(newPlaylistName)
                            newPlaylistName = ""
                            showNewPlaylistDialog = false
                        }
                    },
                    modifier = Modifier.testTag("playlist_create_confirm")
                ) {
                    Text(stringResource(R.string.lib_create))
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewPlaylistDialog = false }) {
                    Text(stringResource(R.string.lib_cancel))
                }
            }
        )
    }

    inspectedTrack?.let { track ->
        TrackInfoSheet(track = track, onDismiss = { inspectedTrack = null })
    }
}

@Composable
private fun SimpleGroupList(itemsList: List<GroupSummary>, icon: ImageVector, label: String) {
    if (itemsList.isEmpty()) {
        EmptyLibraryNotice(stringResource(R.string.lib_empty_group, label))
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 104.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(itemsList, key = { it.name }) { item ->
                GroupRowCard(icon, item.name, "", item.trackCount)
            }
        }
    }
}

@Composable
private fun GroupRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    count: Int
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (count > 0) {
                Text(
                    count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryNotice(message: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(24.dp)
            )
        }
    }
}
