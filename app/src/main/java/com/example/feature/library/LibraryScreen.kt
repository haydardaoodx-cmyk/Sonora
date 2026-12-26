package com.example.feature.library

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.FolderSummary
import com.example.core.library.data.db.GroupSummary
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.playlists.PlaylistFileFormat
import androidx.compose.foundation.layout.WindowInsets
import com.example.core.designsystem.ExpressiveScreenHeader
import com.example.core.designsystem.ExpressiveStaggerItem
import com.example.core.designsystem.ExpressiveTonalChip
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.ui.FormatUtils
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.TrackInfoSheet
import com.example.core.ui.TrackListItem
import com.example.feature.tags.SwipeMoodTaggingSheet
import com.example.ui.SonoraViewModel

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
    viewModel: SonoraViewModel,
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
    onOpenSmartBuilder: () -> Unit = {},
    onOpenTagEditor: (List<TrackEntity>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playlistFolders by viewModel.hub.playlistFolders.collectAsStateWithLifecycle()
    val playlistMeta by viewModel.hub.playlistMeta.collectAsStateWithLifecycle()
    val trackTags by viewModel.hub.trackTags.collectAsStateWithLifecycle()
    val trackMoods by viewModel.hub.trackMoods.collectAsStateWithLifecycle()

    val orderedTabs = remember(settings.companion.libraryTabOrder, settings.companion.hiddenLibraryTabs) {
        val allNames = LibraryTab.entries.map { it.name }
        val configured = settings.companion.libraryTabOrder.split(",").filter { it in allNames }
        val full = (configured + allNames.filterNot { it in configured })
        full.filterNot { it in settings.companion.hiddenLibraryTabs }
            .mapNotNull { n -> LibraryTab.entries.firstOrNull { it.name == n } }
            .ifEmpty { listOf(LibraryTab.SONGS) }
    }
    var selectedTab by remember { mutableStateOf(orderedTabs.first()) }
    if (selectedTab !in orderedTabs) selectedTab = orderedTabs.first()

    val activeTabSort = settings.companion.sortByTab[selectedTab.name] ?: sortField

    var showSortMenu by remember { mutableStateOf(false) }
    var showTabEditor by remember { mutableStateOf(false) }
    var inspectedTrack by remember { mutableStateOf<TrackEntity?>(null) }
    var selectedAlbum by remember { mutableStateOf<AlbumSummary?>(null) }
    var selectedArtist by remember { mutableStateOf<ArtistSummary?>(null) }
    var selectedPlaylist by remember { mutableStateOf<PlaylistSummary?>(null) }
    var showNewPlaylistDialog by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showSwipeMoods by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }
    var newFolderName by remember { mutableStateOf("") }
    var selectedTrackIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var importFeedback by remember { mutableStateOf<String?>(null) }

    val importPlaylistLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            }.onSuccess { text ->
                viewModel.hub.importPlaylistContent("Imported Playlist", text) { matched ->
                    importFeedback = "Imported playlist ($matched tracks matched)"
                }
            }.onFailure {
                importFeedback = "Failed to read playlist file"
            }
        }
    }

    val sortedTracks = remember(tracks, activeTabSort) {
        when (activeTabSort) {
            "artist" -> tracks.sortedBy { it.artist.lowercase() }
            "album" -> tracks.sortedBy { it.album.lowercase() }
            "year" -> tracks.sortedByDescending { it.year ?: 0 }
            "added" -> tracks.sortedByDescending { it.dateAddedEpochSec }
            "duration" -> tracks.sortedByDescending { it.durationMs }
            else -> tracks.sortedBy { it.title.lowercase() }
        }
    }

    val songsListState = rememberLazyListState()

    val tokens = SonoraTheme.tokens
    val shapesCfg = tokens.themeConfig.shapeTargets
    val artistShape = remember(shapesCfg.artistImage, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(shapesCfg.artistImage, tokens.themeConfig.cornerScale)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (selectedTab == LibraryTab.PLAYLISTS) {
                FloatingActionButton(
                    onClick = { showNewPlaylistDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = SonoraShapes.shapeFor(shapesCfg.playButton, tokens.themeConfig.cornerScale),
                    modifier = Modifier.padding(bottom = 8.dp).testTag("library_new_playlist_fab")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.lib_new_playlist))
                }
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (selectedTrackIds.isNotEmpty()) {
                // Multi-select batch action bar
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedTrackIds = emptySet() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                        Text(
                            "${selectedTrackIds.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f)
                        )
                        val picked = remember(selectedTrackIds, sortedTracks) {
                            sortedTracks.filter { it.id in selectedTrackIds }
                        }
                        IconButton(onClick = { onPlayFromList(picked, 0); selectedTrackIds = emptySet() }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play selected")
                        }
                        IconButton(onClick = {
                            picked.forEach(onAddToQueue)
                            selectedTrackIds = emptySet()
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Queue selected")
                        }
                        IconButton(onClick = {
                            onOpenTagEditor(picked)
                            selectedTrackIds = emptySet()
                        }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Batch edit tags")
                        }
                        IconButton(onClick = {
                            selectedTrackIds = if (selectedTrackIds.size == sortedTracks.size) emptySet()
                            else sortedTracks.map { it.id }.toSet()
                        }) {
                            Icon(Icons.Rounded.SelectAll, contentDescription = "Select all")
                        }
                    }
                }
            } else {
                ExpressiveScreenHeader(
                    title = stringResource(R.string.lib_title),
                    subtitle = "${tracks.size} tracks · ${albums.size} albums",
                    modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showTabEditor = true }, modifier = Modifier.testTag("library_tabs_config")) {
                                Icon(Icons.Rounded.Tune, contentDescription = "Customize tabs")
                            }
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
                                IconButton(onClick = { showSortMenu = true }, modifier = Modifier.testTag("library_sort_button")) {
                                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort")
                                }
                                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                    listOf(
                                        "title" to R.string.lib_sort_title,
                                        "artist" to R.string.lib_sort_artist,
                                        "album" to R.string.lib_sort_album,
                                        "year" to R.string.lib_sort_year,
                                        "added" to R.string.lib_sort_added,
                                        "duration" to R.string.lib_sort_duration
                                    ).forEach { (key, labelRes) ->
                                        DropdownMenuItem(
                                            text = { Text(stringResource(labelRes) + if (activeTabSort == key) "  •" else "") },
                                            onClick = {
                                                viewModel.setSortForTab(selectedTab.name, key)
                                                onSortFieldChange(key)
                                                showSortMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(orderedTabs, key = { it.name }) { tab ->
                    ExpressiveTonalChip(
                        label = stringResource(tab.labelRes),
                        selected = tab == selectedTab,
                        onClick = { selectedTab = tab },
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
                                val isSelected = track.id in selectedTrackIds
                                var menuOpen by remember { mutableStateOf(false) }
                                Box {
                                    Surface(
                                        color = when {
                                            isSelected -> MaterialTheme.colorScheme.secondaryContainer
                                            isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        shape = MaterialTheme.shapes.large,
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.large)
                                            .combinedClickable(
                                                onClick = {
                                                    if (selectedTrackIds.isNotEmpty()) {
                                                        selectedTrackIds = if (isSelected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                    } else onPlayFromList(sortedTracks, idx)
                                                },
                                                onLongClick = { menuOpen = true }
                                            )
                                    ) {
                                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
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
                                                if (isCurrent || isSelected) {
                                                    Box(
                                                        Modifier.matchParentSize().clip(MaterialTheme.shapes.medium)
                                                            .background(Color.Black.copy(alpha = 0.42f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.GraphicEq,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(30.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(track.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(track.artist.ifBlank { track.folderName }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_play)) }, leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) }, onClick = { menuOpen = false; onPlayFromList(sortedTracks, idx) })
                                        DropdownMenuItem(text = { Text("Select") }, leadingIcon = { Icon(Icons.Rounded.CheckCircle, null) }, onClick = { menuOpen = false; selectedTrackIds = selectedTrackIds + track.id })
                                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_play_next)) }, leadingIcon = { Icon(Icons.Rounded.SkipNext, null) }, onClick = { menuOpen = false; onPlayNext(track) })
                                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_add_to_queue)) }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, null) }, onClick = { menuOpen = false; onAddToQueue(track) })
                                        DropdownMenuItem(text = { Text(stringResource(R.string.menu_info)) }, leadingIcon = { Icon(Icons.Rounded.Info, null) }, onClick = { menuOpen = false; inspectedTrack = track })
                                    }
                                }
                            }
                        }
                    } else {
                        Box(Modifier.fillMaxSize()) {
                            LazyColumn(state = songsListState, contentPadding = PaddingValues(top = 4.dp, bottom = 148.dp, end = 20.dp)) {
                                itemsIndexed(sortedTracks, key = { _, track -> track.id }) { idx, track ->
                                    val isSelected = track.id in selectedTrackIds
                                    ExpressiveStaggerItem(index = idx) {
                                        Box(Modifier.background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f) else Color.Transparent)) {
                                            TrackListItem(
                                                track = track,
                                                compact = viewMode == "compact",
                                                isCurrent = track.id == currentTrackId,
                                                onPlayClick = {
                                                    if (selectedTrackIds.isNotEmpty()) {
                                                        selectedTrackIds = if (isSelected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                                    } else onPlayFromList(sortedTracks, idx)
                                                },
                                                onPlayNext = { onPlayNext(track) },
                                                onAddToQueue = { onAddToQueue(track) },
                                                onShowInfo = { inspectedTrack = track }
                                            )
                                        }
                                    }
                                }
                            }
                            FastScrollerOverlay(
                                itemsCount = sortedTracks.size,
                                letterAt = { i -> sortedTracks.getOrNull(i)?.title?.take(1)?.uppercase().orEmpty() },
                                listState = songsListState,
                                modifier = Modifier.align(Alignment.CenterEnd).padding(bottom = 148.dp)
                            )
                        }
                    }
                }

                LibraryTab.ALBUMS -> {
                    val albumRepTracks = remember(tracks) { tracks.groupBy { it.album }.mapValues { it.value.firstOrNull() } }
                    if (albums.isEmpty()) EmptyLibraryNotice(stringResource(R.string.lib_empty_group, stringResource(R.string.lib_tab_albums)))
                    else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(albums, key = { it.album }) { item ->
                            val rep = albumRepTracks[item.album]
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { selectedAlbum = item }
                            ) {
                                Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    val albumArtShapeId = remember(shapesCfg.albumArt, shapesCfg.randomPerSong, rep?.id) {
                                        SonoraShapes.resolveForTrack(shapesCfg.albumArt, shapesCfg.randomPerSong, rep?.id ?: 0L)
                                    }
                                    val albumArtShape = remember(albumArtShapeId, tokens.themeConfig.cornerScale) {
                                        SonoraShapes.shapeFor(albumArtShapeId, tokens.themeConfig.cornerScale)
                                    }
                                    SonoraArtwork(
                                        contentUri = rep?.contentUri,
                                        filePath = rep?.filePath,
                                        albumId = rep?.albumId,
                                        contentDescription = item.album,
                                        modifier = Modifier.size(50.dp),
                                        shape = albumArtShape,
                                        iconSize = 22.dp,
                                        maxDecodePx = 192
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(item.album, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${item.albumArtist.ifBlank { "Various" }} · ${FormatUtils.formatDuration(item.totalDurationMs)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(item.trackCount.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                LibraryTab.ARTISTS -> {
                    if (artists.isEmpty()) EmptyLibraryNotice(stringResource(R.string.lib_empty_group, stringResource(R.string.lib_tab_artists)))
                    else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(artists, key = { it.name }) { item ->
                            GroupRowCard(Icons.Rounded.Person, item.name, "${item.albumCount} albums", item.trackCount, artistShape) { selectedArtist = item }
                        }
                    }
                }

                LibraryTab.ALBUM_ARTISTS -> {
                    if (albumArtists.isEmpty()) EmptyLibraryNotice(stringResource(R.string.lib_empty_group, stringResource(R.string.lib_tab_album_artists)))
                    else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(albumArtists, key = { it.name }) { item ->
                            GroupRowCard(Icons.Rounded.Person, item.name, "${item.albumCount} albums", item.trackCount, artistShape) { selectedArtist = item }
                        }
                    }
                }

                LibraryTab.GENRES -> ClickableGroupList(genres, Icons.AutoMirrored.Rounded.Label, stringResource(R.string.lib_tab_genres)) { g ->
                    val list = tracks.filter { it.genre == g.name }
                    if (list.isNotEmpty()) onPlayFromList(list, 0)
                }

                LibraryTab.COMPOSERS -> ClickableGroupList(composers, Icons.Rounded.Person, stringResource(R.string.lib_tab_composers)) { g ->
                    val list = tracks.filter { it.composer == g.name }
                    if (list.isNotEmpty()) onPlayFromList(list, 0)
                }

                LibraryTab.YEARS -> ClickableGroupList(years, Icons.Rounded.Album, stringResource(R.string.lib_tab_years)) { g ->
                    val yr = g.name.toIntOrNull()
                    val list = tracks.filter { it.year == yr }
                    if (list.isNotEmpty()) onPlayFromList(list, 0)
                }

                LibraryTab.FOLDERS -> {
                    if (folders.isEmpty()) EmptyLibraryNotice(stringResource(R.string.lib_empty_group, stringResource(R.string.lib_tab_folders)))
                    else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(folders, key = { it.folderPath }) { folder ->
                            GroupRowCard(Icons.Rounded.Folder, folder.folderName, folder.folderPath, folder.trackCount) {
                                val list = tracks.filter { it.folderPath == folder.folderPath }
                                if (list.isNotEmpty()) onPlayFromList(list, 0)
                            }
                        }
                    }
                }

                LibraryTab.PLAYLISTS -> {
                    val metaMap = remember(playlistMeta) { playlistMeta.associateBy { it.playlistId } }
                    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AssistChip(onClick = onOpenSmartBuilder, label = { Text("Smart Builder") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, Modifier.size(16.dp)) })
                                AssistChip(onClick = { showNewFolderDialog = true }, label = { Text("New Folder") }, leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(16.dp)) })
                                AssistChip(onClick = { importPlaylistLauncher.launch(arrayOf("*/*")) }, label = { Text("Import") }, leadingIcon = { Icon(Icons.Rounded.FileUpload, null, Modifier.size(16.dp)) })
                            }
                        }
                        importFeedback?.let { msg ->
                            item { Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
                        }
                        if (playlistFolders.isNotEmpty()) {
                            item {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(playlistFolders, key = { it.id }) { f ->
                                        AssistChip(onClick = {}, label = { Text(f.name) }, leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(14.dp)) })
                                    }
                                }
                            }
                        }
                        if (playlists.isEmpty()) {
                            item { EmptyLibraryNotice("Tap + to create a manual playlist, use Smart Builder, or import M3U/PLS/XSPF.") }
                        }
                        items(playlists, key = { it.id }) { pl ->
                            val m = metaMap[pl.id]
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable { selectedPlaylist = pl }
                            ) {
                                Row(
                                    modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier.size(38.dp).clip(MaterialTheme.shapes.small)
                                            .background(Color(m?.coverColorArgb ?: 0xFFFF9B66).copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null, tint = Color(m?.coverColorArgb ?: 0xFFFF9B66))
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(pl.name, style = MaterialTheme.typography.titleSmall)
                                            if (pl.isPinned) Icon(Icons.Rounded.PushPin, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                        }
                                        Text(
                                            (if (pl.isSmart) "Smart · " else "") + stringResource(R.string.lib_tracks_count_fmt, pl.trackCount),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { onDeletePlaylist(pl.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete playlist", modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                LibraryTab.MOODS -> {
                    LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            AssistChip(
                                onClick = { showSwipeMoods = true },
                                label = { Text("Start Swipe Tagging Session") },
                                leadingIcon = { Icon(Icons.Rounded.Mood, null, Modifier.size(18.dp)) }
                            )
                        }
                        items(moods, key = { it.id }) { mood ->
                            val fps = trackMoods.filter { it.moodId == mood.id }.map { it.fingerprint }.toSet()
                            val moodTracks = tracks.filter { it.fingerprint in fps }
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).clickable(enabled = moodTracks.isNotEmpty()) { onPlayFromList(moodTracks, 0) }
                            ) {
                                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Box(Modifier.size(34.dp).clip(CircleShape).background(Color(mood.colorArgb).copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.Mood, contentDescription = null, tint = Color(mood.colorArgb), modifier = Modifier.size(18.dp))
                                    }
                                    Text(mood.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Text(moodTracks.size.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }

                LibraryTab.TAGS -> {
                    if (tags.isEmpty()) EmptyLibraryNotice("No custom tags yet. Open any track's details to create colored tags.")
                    else LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(tags, key = { it.id }) { tag ->
                            val fps = trackTags.filter { it.tagId == tag.id }.map { it.fingerprint }.toSet()
                            val tagTracks = tracks.filter { it.fingerprint in fps }
                            GroupRowCard(Icons.AutoMirrored.Rounded.Label, tag.name, tag.groupName, tagTracks.size) {
                                if (tagTracks.isNotEmpty()) onPlayFromList(tagTracks, 0)
                            }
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
                ) { Text(stringResource(R.string.lib_create)) }
            },
            dismissButton = { TextButton(onClick = { showNewPlaylistDialog = false }) { Text(stringResource(R.string.lib_cancel)) } }
        )
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("New Playlist Folder") },
            text = { OutlinedTextField(value = newFolderName, onValueChange = { newFolderName = it }, label = { Text("Folder name") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    if (newFolderName.isNotBlank()) {
                        viewModel.hub.createPlaylistFolder(newFolderName)
                        newFolderName = ""
                        showNewFolderDialog = false
                    }
                }) { Text(stringResource(R.string.lib_create)) }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text(stringResource(R.string.lib_cancel)) } }
        )
    }

    if (showTabEditor) {
        val allNames = LibraryTab.entries.map { it.name }
        val configured = settings.companion.libraryTabOrder.split(",").filter { it in allNames }
        val fullOrder = configured + allNames.filterNot { it in configured }
        TabOrderSheet(
            tabOrder = fullOrder,
            hiddenTabs = settings.companion.hiddenLibraryTabs,
            labelFor = { key -> LibraryTab.entries.firstOrNull { it.name == key }?.let { context.getString(it.labelRes) } ?: key },
            onApply = { newOrder, newHidden ->
                viewModel.updateCompanion {
                    it.copy(libraryTabOrder = newOrder.joinToString(","), hiddenLibraryTabs = newHidden)
                }
            },
            onDismiss = { showTabEditor = false }
        )
    }

    selectedAlbum?.let { album ->
        AlbumDetailSheet(
            album = album,
            albumTracks = tracks.filter { it.album == album.album },
            onPlayFromList = onPlayFromList,
            onDismiss = { selectedAlbum = null }
        )
    }

    selectedArtist?.let { artist ->
        ArtistDetailSheet(
            artist = artist,
            artistTracks = tracks.filter { it.artist == artist.name || it.albumArtist == artist.name },
            onPlayFromList = onPlayFromList,
            onDismiss = { selectedArtist = null }
        )
    }

    selectedPlaylist?.let { pl ->
        val refs by viewModel.hub.observePlaylistTrackRefs(pl.id).collectAsStateWithLifecycle(initialValue = emptyList())
        val byFp = remember(tracks) { tracks.associateBy { it.fingerprint } }
        val plTracks = remember(refs, byFp) { refs.mapNotNull { byFp[it.fingerprint] } }
        val meta = playlistMeta.firstOrNull { it.playlistId == pl.id }
        PlaylistDetailSheet(
            playlist = pl,
            meta = meta,
            folders = playlistFolders,
            playlistTracks = plTracks,
            allTracks = tracks,
            onPlayFromList = onPlayFromList,
            onUpdateDetails = { n, d, p, c, f -> viewModel.hub.updatePlaylistDetails(pl.id, n, d, p, c, f) },
            onAddTracks = { list, cb -> viewModel.hub.addTracksToPlaylist(pl.id, list, cb) },
            onRemoveTrack = { fp -> viewModel.hub.removeTrackFromPlaylist(pl.id, fp) },
            onExportFormat = { fmt, rel -> viewModel.hub.exportPlaylistString(pl.id, pl.name, fmt, rel) },
            onDeletePlaylist = { onDeletePlaylist(pl.id) },
            onDismiss = { selectedPlaylist = null }
        )
    }

    if (showSwipeMoods) {
        SwipeMoodTaggingSheet(
            tracks = sortedTracks,
            moods = moods,
            onApplyMood = { fp, moodId, intensity -> viewModel.hub.setTrackMood(fp, moodId, intensity) },
            onDismiss = { showSwipeMoods = false }
        )
    }

    inspectedTrack?.let { track ->
        TrackInfoSheet(track = track, onDismiss = { inspectedTrack = null })
    }
}

@Composable
private fun ClickableGroupList(
    itemsList: List<GroupSummary>,
    icon: ImageVector,
    label: String,
    onClick: (GroupSummary) -> Unit
) {
    if (itemsList.isEmpty()) {
        EmptyLibraryNotice(stringResource(R.string.lib_empty_group, label))
    } else {
        LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(itemsList, key = { it.name }) { item ->
                GroupRowCard(icon, item.name, "", item.trackCount) { onClick(item) }
            }
        }
    }
}

@Composable
private fun GroupRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    count: Int,
    badgeShape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.small,
    onClick: (() -> Unit)? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth().clip(MaterialTheme.shapes.medium).let { m ->
            if (onClick != null) m.clickable(onClick = onClick) else m
        }
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(44.dp).clip(badgeShape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (count > 0) {
                Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun EmptyLibraryNotice(message: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large) {
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
        }
    }
}
