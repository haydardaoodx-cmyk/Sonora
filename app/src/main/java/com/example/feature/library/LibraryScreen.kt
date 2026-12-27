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
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mood
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewHeadline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import com.example.core.designsystem.ExpressiveScreenHeader
import com.example.core.designsystem.ExpressiveStaggerItem
import com.example.core.designsystem.ExpressiveTonalChip
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.SonoraTheme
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
import com.example.feature.tags.SwipeMoodTaggingSheet
import com.example.ui.SonoraViewModel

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
    onMetadataSearch: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playlistFolders by viewModel.hub.playlistFolders.collectAsStateWithLifecycle()
    val playlistMeta by viewModel.hub.playlistMeta.collectAsStateWithLifecycle()
    val trackTags by viewModel.hub.trackTags.collectAsStateWithLifecycle()
    val trackMoods by viewModel.hub.trackMoods.collectAsStateWithLifecycle()
    val personalStates by viewModel.hub.personalStates.collectAsStateWithLifecycle()
    val allNotes by viewModel.hub.allNotes.collectAsStateWithLifecycle()

    val personalByFp = remember(personalStates) { personalStates.associateBy { it.fingerprint } }
    val notedTrackKeys = remember(allNotes) {
        allNotes.filter { it.targetType == "track" }.map { it.targetKey }.toSet()
    }

    val orderedTabs = remember(settings.companion.libraryTabOrder, settings.companion.hiddenLibraryTabs) {
        LibraryTabEngine.resolveOrderedTabs(settings.companion.libraryTabOrder, settings.companion.hiddenLibraryTabs)
    }
    var selectedTab by remember { mutableStateOf(orderedTabs.first()) }
    if (selectedTab !in orderedTabs) selectedTab = orderedTabs.first()

    val activeSortSpec = remember(settings.companion.sortByTab, selectedTab, sortField) {
        SortSpec.decode(settings.companion.sortByTab[selectedTab.name], sortField)
    }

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

    val sortedTracks = remember(tracks, selectedTab, activeSortSpec, personalByFp, notedTrackKeys) {
        val filtered = if (selectedTab.isTrackFeed) {
            LibraryTabEngine.filterTracksForTab(selectedTab, tracks, personalByFp, notedTrackKeys)
        } else tracks
        LibraryTabEngine.sortTracks(filtered, activeSortSpec, personalByFp)
    }
    val sortedAlbums = remember(albums, activeSortSpec) { LibraryTabEngine.sortAlbums(albums, activeSortSpec) }
    val sortedArtists = remember(artists, activeSortSpec) { LibraryTabEngine.sortArtists(artists, activeSortSpec) }
    val sortedAlbumArtists = remember(albumArtists, activeSortSpec) { LibraryTabEngine.sortArtists(albumArtists, activeSortSpec) }

    val songsListState = rememberLazyListState()
    val tokens = SonoraTheme.tokens
    val shapesCfg = tokens.themeConfig.shapeTargets
    val artistShape = remember(shapesCfg.artistImage, tokens.themeConfig.cornerScale) {
        SonoraShapes.shapeFor(shapesCfg.artistImage, tokens.themeConfig.cornerScale)
    }

    fun applySort(spec: SortSpec) {
        viewModel.setSortForTab(selectedTab.name, spec.encode())
        onSortFieldChange(spec.field)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (selectedTab == LibraryTab.PLAYLISTS || selectedTab == LibraryTab.SMART_PLAYLISTS) {
                FloatingActionButton(
                    onClick = { if (selectedTab == LibraryTab.SMART_PLAYLISTS) onOpenSmartBuilder() else showNewPlaylistDialog = true },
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
                Surface(color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { selectedTrackIds = emptySet() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear selection")
                        }
                        Text("${selectedTrackIds.size} selected", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        val picked = remember(selectedTrackIds, sortedTracks) { sortedTracks.filter { it.id in selectedTrackIds } }
                        IconButton(onClick = { onPlayFromList(picked, 0); selectedTrackIds = emptySet() }) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Play selected")
                        }
                        IconButton(onClick = { picked.forEach(onAddToQueue); selectedTrackIds = emptySet() }) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Queue selected")
                        }
                        IconButton(onClick = { onOpenTagEditor(picked); selectedTrackIds = emptySet() }) {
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
                    subtitle = "${tracks.size} tracks · ${LibraryTab.entries.size} tabs",
                    modifier = Modifier.padding(start = 16.dp, end = 4.dp),
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { showTabEditor = true }, modifier = Modifier.testTag("library_tabs_config")) {
                                Icon(Icons.Rounded.Tune, contentDescription = "Customize 30 tabs")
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
                                    SortSpec.AVAILABLE_FIELDS.forEach { (key, label) ->
                                        val isActive = activeSortSpec.field == key
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (isActive) "$label (${if (activeSortSpec.ascending) "↑" else "↓"})" else label
                                                )
                                            },
                                            onClick = {
                                                val nextSpec = if (isActive) activeSortSpec.copy(ascending = !activeSortSpec.ascending)
                                                else SortSpec(key, SortSpec.defaultAscending(key))
                                                applySort(nextSpec)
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

            // 30-tab expressive horizontal scroller
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(orderedTabs, key = { it.name }) { tab ->
                    ExpressiveTonalChip(
                        label = tab.displayLabel,
                        selected = tab == selectedTab,
                        onClick = { selectedTab = tab },
                        modifier = Modifier.testTag("lib_tab_${tab.name.lowercase()}")
                    )
                }
            }

            // Sticky per-tab sort + ASC/DESC direction bar
            val activeSortLabel = SortSpec.AVAILABLE_FIELDS.firstOrNull { it.first == activeSortSpec.field }?.second ?: "Title"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${selectedTab.category} · ${selectedTab.displayLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { showSortMenu = true }) {
                        Text(activeSortLabel, style = MaterialTheme.typography.labelMedium)
                    }
                    IconButton(
                        onClick = { applySort(activeSortSpec.copy(ascending = !activeSortSpec.ascending)) },
                        modifier = Modifier.testTag("library_sort_direction")
                    ) {
                        Icon(
                            imageVector = if (activeSortSpec.ascending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                            contentDescription = if (activeSortSpec.ascending) "Ascending" else "Descending",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (selectedTab.isTrackFeed) {
                if (sortedTracks.isEmpty()) {
                    EmptyLibraryNotice("No tracks match ${selectedTab.displayLabel} yet.")
                } else if (viewMode == "grid") {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 156.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 148.dp),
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
                                        isCurrent -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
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
                        LazyColumn(state = songsListState, contentPadding = PaddingValues(top = 2.dp, bottom = 148.dp, end = 20.dp)) {
                            itemsIndexed(sortedTracks, key = { _, track -> track.id }) { idx, track ->
                                val isSelected = track.id in selectedTrackIds
                                val isFav = personalByFp[track.fingerprint]?.isFavorite == true
                                ExpressiveStaggerItem(index = idx) {
                                    Box(Modifier.background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f) else Color.Transparent)) {
                                        TrackListItem(
                                            track = track,
                                            compact = viewMode == "compact",
                                            isCurrent = track.id == currentTrackId,
                                            isFavorite = isFav,
                                            onToggleFavorite = { viewModel.hub.setFavorite(track.fingerprint, !isFav) },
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
            } else {
                when (selectedTab) {
                    LibraryTab.ALBUMS -> {
                        val albumRepTracks = remember(tracks) { tracks.groupBy { it.album }.mapValues { it.value.firstOrNull() } }
                        if (sortedAlbums.isEmpty()) EmptyLibraryNotice("No albums found yet.")
                        else LazyColumn(contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(sortedAlbums, key = { it.album }) { item ->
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
                        if (sortedArtists.isEmpty()) EmptyLibraryNotice("No artists found yet.")
                        else LazyColumn(contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(sortedArtists, key = { it.name }) { item ->
                                GroupRowCard(Icons.Rounded.Person, item.name, "${item.albumCount} albums", item.trackCount, artistShape) { selectedArtist = item }
                            }
                        }
                    }

                    LibraryTab.ALBUM_ARTISTS -> {
                        if (sortedAlbumArtists.isEmpty()) EmptyLibraryNotice("No album artists found yet.")
                        else LazyColumn(contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(sortedAlbumArtists, key = { it.name }) { item ->
                                GroupRowCard(Icons.Rounded.Person, item.name, "${item.albumCount} albums", item.trackCount, artistShape) { selectedArtist = item }
                            }
                        }
                    }

                    LibraryTab.GENRES -> ClickableGroupList(LibraryTabEngine.sortGroups(genres, activeSortSpec), Icons.AutoMirrored.Rounded.Label, "Genres") { g ->
                        tracks.filter { it.genre == g.name }.takeIf { it.isNotEmpty() }?.let { onPlayFromList(it, 0) }
                    }

                    LibraryTab.COMPOSERS -> ClickableGroupList(LibraryTabEngine.sortGroups(composers, activeSortSpec), Icons.Rounded.Person, "Composers") { g ->
                        tracks.filter { it.composer == g.name }.takeIf { it.isNotEmpty() }?.let { onPlayFromList(it, 0) }
                    }

                    LibraryTab.YEARS -> ClickableGroupList(LibraryTabEngine.sortGroups(years, activeSortSpec), Icons.Rounded.CalendarMonth, "Years") { g ->
                        val yr = g.name.toIntOrNull()
                        tracks.filter { it.year == yr }.takeIf { it.isNotEmpty() }?.let { onPlayFromList(it, 0) }
                    }

                    LibraryTab.DECADES -> {
                        val groups = remember(tracks, activeSortSpec) { LibraryTabEngine.sortGroups(LibraryTabEngine.groupDecades(tracks), activeSortSpec) }
                        ClickableGroupList(groups, Icons.Rounded.CalendarMonth, "Decades") { g ->
                            tracks.filter { LibraryTabEngine.decadeOf(it.year) == g.name }.takeIf { it.isNotEmpty() }?.let { onPlayFromList(it, 0) }
                        }
                    }

                    LibraryTab.FOLDERS -> {
                        if (folders.isEmpty()) EmptyLibraryNotice("No folders found yet.")
                        else LazyColumn(contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(folders, key = { it.folderPath }) { folder ->
                                GroupRowCard(Icons.Rounded.Folder, folder.folderName, folder.folderPath, folder.trackCount) {
                                    tracks.filter { it.folderPath == folder.folderPath }.takeIf { it.isNotEmpty() }?.let { onPlayFromList(it, 0) }
                                }
                            }
                        }
                    }

                    LibraryTab.FOLDER_PATHS -> {
                        val groups = remember(tracks, activeSortSpec) { LibraryTabEngine.sortGroups(LibraryTabEngine.groupFolderPaths(tracks), activeSortSpec) }
                        ClickableGroupList(groups, Icons.Rounded.Folder, "Folder Paths") { g ->
                            tracks.filter { it.folderPath.ifBlank { "/" } == g.name }.takeIf { it.isNotEmpty() }?.let { onPlayFromList(it, 0) }
                        }
                    }

                    LibraryTab.FORMATS -> {
                        val groups = remember(tracks, activeSortSpec) { LibraryTabEngine.sortGroups(LibraryTabEngine.groupFormats(tracks), activeSortSpec) }
                        ClickableGroupList(groups, Icons.Rounded.AudioFile, "Formats") { g ->
                            tracks.filter { it.formatExtension.uppercase().ifBlank { "OTHER" } == g.name }.takeIf { it.isNotEmpty() }?.let { onPlayFromList(it, 0) }
                        }
                    }

                    LibraryTab.BITRATE_TIERS -> {
                        val groups = remember(tracks, activeSortSpec) { LibraryTabEngine.sortGroups(LibraryTabEngine.groupBitrateTiers(tracks), activeSortSpec) }
                        ClickableGroupList(groups, Icons.Rounded.Speed, "Bitrate Tiers") { g ->
                            tracks.filter { LibraryTabEngine.bitrateTierOf(it.bitrateKbps) == g.name }.takeIf { it.isNotEmpty() }?.let { onPlayFromList(it, 0) }
                        }
                    }

                    LibraryTab.SAMPLE_RATES -> {
                        val groups = remember(tracks, activeSortSpec) { LibraryTabEngine.sortGroups(LibraryTabEngine.groupSampleRates(tracks), activeSortSpec) }
                        ClickableGroupList(groups, Icons.Rounded.HighQuality, "Sample Rates") { g ->
                            tracks.filter { LibraryTabEngine.sampleRateLabelOf(it.sampleRateHz) == g.name }.takeIf { it.isNotEmpty() }?.let { onPlayFromList(it, 0) }
                        }
                    }

                    LibraryTab.PLAYLISTS, LibraryTab.SMART_PLAYLISTS -> {
                        val visiblePlaylists = remember(playlists, selectedTab) {
                            if (selectedTab == LibraryTab.SMART_PLAYLISTS) playlists.filter { it.isSmart } else playlists
                        }
                        val metaMap = remember(playlistMeta) { playlistMeta.associateBy { it.playlistId } }
                        LazyColumn(contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            item {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistChip(onClick = onOpenSmartBuilder, label = { Text("Smart Builder") }, leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, null, Modifier.size(16.dp)) })
                                    AssistChip(onClick = { showNewFolderDialog = true }, label = { Text("New Folder") }, leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, null, Modifier.size(16.dp)) })
                                    AssistChip(onClick = { importPlaylistLauncher.launch(arrayOf("*/*")) }, label = { Text("Import") }, leadingIcon = { Icon(Icons.Rounded.FileUpload, null, Modifier.size(16.dp)) })
                                }
                            }
                            importFeedback?.let { msg -> item { Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) } }
                            if (playlistFolders.isNotEmpty() && selectedTab == LibraryTab.PLAYLISTS) {
                                item {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(playlistFolders, key = { it.id }) { f ->
                                            AssistChip(onClick = {}, label = { Text(f.name) }, leadingIcon = { Icon(Icons.Rounded.Folder, null, Modifier.size(14.dp)) })
                                        }
                                    }
                                }
                            }
                            if (visiblePlaylists.isEmpty()) {
                                item { EmptyLibraryNotice(if (selectedTab == LibraryTab.SMART_PLAYLISTS) "Tap + to build a rule-based Smart Playlist." else "Tap + to create a playlist or import M3U/PLS/XSPF.") }
                            }
                            items(visiblePlaylists, key = { it.id }) { pl ->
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
                        LazyColumn(contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        else LazyColumn(contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(tags, key = { it.id }) { tag ->
                                val fps = trackTags.filter { it.tagId == tag.id }.map { it.fingerprint }.toSet()
                                val tagTracks = tracks.filter { it.fingerprint in fps }
                                GroupRowCard(Icons.AutoMirrored.Rounded.Label, tag.name, tag.groupName, tagTracks.size) {
                                    if (tagTracks.isNotEmpty()) onPlayFromList(tagTracks, 0)
                                }
                            }
                        }
                    }

                    else -> EmptyLibraryNotice("No items in ${selectedTab.displayLabel}.")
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
            labelFor = { key -> LibraryTab.entries.firstOrNull { it.name == key }?.let { "${it.displayLabel} · ${it.category}" } ?: key },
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
            onMetadataClick = onMetadataSearch,
            onDismiss = { selectedAlbum = null }
        )
    }

    selectedArtist?.let { artist ->
        ArtistDetailSheet(
            artist = artist,
            artistTracks = tracks.filter { it.artist == artist.name || it.albumArtist == artist.name },
            personalByFp = personalByFp,
            onPlayFromList = onPlayFromList,
            onMetadataClick = onMetadataSearch,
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
        TrackInfoSheet(
            track = track,
            onMetadataClick = onMetadataSearch,
            onDismiss = { inspectedTrack = null }
        )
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
        EmptyLibraryNotice("No $label found yet.")
    } else {
        LazyColumn(contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 148.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
