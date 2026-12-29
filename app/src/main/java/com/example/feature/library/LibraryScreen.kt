package com.example.feature.library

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.designsystem.LocalSonoraHazeState
import com.example.core.designsystem.SonoraAmbientParticles
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.listArtShape
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.FolderSummary
import com.example.core.library.data.db.GroupSummary
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.NavTab
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import com.example.core.library.sorting.subtitleLine
import com.example.core.library.tags.ArtistIndex
import com.example.core.library.tags.MultiValueSplitter
import com.example.core.ui.AddToPlaylistSheet
import com.example.core.ui.ConfirmRemoveSongsDialog
import com.example.core.ui.SonoraArtwork
import com.example.core.ui.SonoraEmptyState
import com.example.core.ui.SonoraFastScroller
import com.example.core.ui.SonoraSelectionActionBar
import com.example.core.ui.SonoraSortPill
import com.example.core.ui.SonoraTrackRow
import com.example.core.ui.formatDuration
import com.example.core.ui.shareTracks
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import com.example.ui.SonoraViewModel
import dev.chrisbanes.haze.hazeSource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

private sealed interface LibraryDetail {
    data class Album(val summary: AlbumSummary) : LibraryDetail
    data class Artist(val summary: ArtistSummary) : LibraryDetail
    data class Genre(val summary: GroupSummary) : LibraryDetail
    data class Folder(val summary: FolderSummary) : LibraryDetail
    data class Playlist(val summary: PlaylistSummary) : LibraryDetail
    data class SystemCollection(val id: String, val title: String, val tracks: List<TrackEntity>) : LibraryDetail
}

/**
 * Single-category Library view controlled by the floating bottom bar [activeTab].
 * - Zero top tab row (categories live inside the bottom bar)
 * - Universal Haze-blurred Sort Pill remembered per list
 * - Immediate rendering while scrolling (zero isScrollInProgress gating, zero stagger delays)
 * - Unique composite keys + contentType + draggable fast scroller with letter bubble
 * - Long-press multi-select + floating action bar across Songs, Liked, Playlists & details
 */
@Composable
fun LibraryScreen(
    activeTab: NavTab,
    settings: SonoraSettings,
    viewModel: SonoraViewModel,
    tracks: List<TrackEntity>,
    likedTracks: List<TrackEntity>,
    albums: List<AlbumSummary>,
    artists: List<ArtistSummary>,
    genres: List<GroupSummary>,
    folders: List<FolderSummary>,
    playlists: List<PlaylistSummary>,
    currentTrackId: Long?,
    bottomPadding: Dp,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onSetSort: (String, ListSortOption) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onOpenSmartBuilder: () -> Unit,
    onOpenTagEditor: (List<TrackEntity>) -> Unit,
    onOpenFolders: () -> Unit,
    modifier: Modifier = Modifier,
    artistIndex: ArtistIndex = ArtistIndex.Empty,
    onOpenArtistPage: ((String) -> Unit)? = null,
    onOpenAlbumPage: ((String) -> Unit)? = null,
    onOpenGenrePage: ((String) -> Unit)? = null,
    onOpenPlaylistScreen: ((PlaylistDetailTarget) -> Unit)? = null
) {
    val context = LocalContext.current
    val hazeState = LocalSonoraHazeState.current
    val scrollKey = "lib_${activeTab.id}"
    val (savedIdx, savedOffset) = remember(scrollKey) { viewModel.getScrollPosition(scrollKey) }
    val listState = remember(scrollKey) {
        androidx.compose.foundation.lazy.LazyListState(
            firstVisibleItemIndex = savedIdx,
            firstVisibleItemScrollOffset = savedOffset
        )
    }
    androidx.compose.runtime.DisposableEffect(scrollKey, listState) {
        onDispose {
            viewModel.saveScrollPosition(scrollKey, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }
    var activeDetail by remember { mutableStateOf<LibraryDetail?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<PlaylistSummary?>(null) }
    var playlistToDelete by remember { mutableStateOf<PlaylistSummary?>(null) }
    var selectedTrackIds by remember(activeTab) { mutableStateOf<Set<Long>>(emptySet()) }
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    var showConfirmUnlike by remember { mutableStateOf(false) }
    val isSelectionMode = selectedTrackIds.isNotEmpty()
    BackHandler(enabled = isSelectionMode) { selectedTrackIds = emptySet() }

    val sortListKey = when (activeTab) {
        NavTab.SONGS -> SortListKeys.SONGS
        NavTab.ALBUMS -> SortListKeys.ALBUMS
        NavTab.ARTISTS -> SortListKeys.ARTISTS
        NavTab.PLAYLISTS -> SortListKeys.PLAYLISTS
        NavTab.LIKED -> SortListKeys.LIKED
        NavTab.GENRES -> SortListKeys.GENRES
        NavTab.FOLDERS -> SortListKeys.FOLDERS
        NavTab.HOME -> SortListKeys.SONGS
    }
    val currentSort = settings.sortOptionFor(sortListKey)

    val sortedTracks = remember(tracks, currentSort, activeTab) {
        if (activeTab == NavTab.SONGS) SonoraSorter.sortTracks(tracks, currentSort) else emptyList()
    }
    val sortedLiked = remember(likedTracks, currentSort, activeTab) {
        if (activeTab == NavTab.LIKED) SonoraSorter.sortTracks(likedTracks, currentSort) else emptyList()
    }
    val sortedAlbums = remember(albums, currentSort, activeTab) {
        if (activeTab == NavTab.ALBUMS) SonoraSorter.sortAlbums(albums, currentSort) else emptyList()
    }
    val sortedArtists = remember(artists, currentSort, activeTab) {
        if (activeTab == NavTab.ARTISTS) SonoraSorter.sortArtists(artists, currentSort) else emptyList()
    }
    val sortedGenres = remember(genres, currentSort, activeTab) {
        if (activeTab == NavTab.GENRES) SonoraSorter.sortGroups(genres, currentSort) else emptyList()
    }
    val sortedFolders = remember(folders, currentSort, activeTab) {
        if (activeTab == NavTab.FOLDERS) SonoraSorter.sortFolders(folders, currentSort) else emptyList()
    }
    val resolvedSmartTracks by viewModel.resolvedSmartPlaylistTracks.collectAsStateWithLifecycle()
    val playlistCoverTracks by viewModel.playlistCoverTracks.collectAsStateWithLifecycle()
    val resolvedPlaylistCounts = remember(playlists, resolvedSmartTracks) {
        playlists.associate { pl ->
            pl.id to if (pl.isSmart) resolvedSmartTracks[pl.id]?.size ?: 0 else pl.trackCount
        }
    }
    val sortedPlaylists = remember(playlists, currentSort, activeTab, settings.playlistOrderIds, resolvedPlaylistCounts) {
        if (activeTab == NavTab.PLAYLISTS) {
            SonoraSorter.sortPlaylists(
                playlists = playlists,
                option = currentSort,
                customOrderIds = settings.playlistOrderIds,
                resolvedCounts = resolvedPlaylistCounts
            )
        } else emptyList()
    }
    val haptic = LocalHapticFeedback.current
    val isReorderUnlocked = settings.playlistReorderUnlocked
    val canReorderPlaylists = activeTab == NavTab.PLAYLISTS &&
        currentSort.field == SortField.CUSTOM &&
        isReorderUnlocked &&
        sortedPlaylists.size > 1
    val playlistReorderState = rememberReorderableLazyListState(listState) { from, to ->
        if (canReorderPlaylists) {
            // Item 0 is playlists_system_grid header
            val fromIdx = from.index - 1
            val toIdx = to.index - 1
            if (fromIdx in sortedPlaylists.indices && toIdx in sortedPlaylists.indices) {
                val reordered = sortedPlaylists.toMutableList()
                reordered.add(toIdx, reordered.removeAt(fromIdx))
                viewModel.setPlaylistOrderIds(reordered.map { it.id })
            }
        }
    }

    val elementShapes = SonoraTheme.tokens.themeConfig.shapes
    val listArtShape = remember(elementShapes) { elementShapes.listArtShape() }
    val albumRepTrackById = remember(tracks) {
        val map = HashMap<Long, TrackEntity>()
        for (t in tracks) {
            val id = t.albumId
            if (id != null && id > 0L && !map.containsKey(id)) {
                map[id] = t
            }
        }
        map
    }
    val albumRepTrackByName = remember(tracks) {
        val map = HashMap<String, TrackEntity>()
        for (t in tracks) {
            val key = t.album.trim().lowercase()
            if (key.isNotEmpty() && !map.containsKey(key)) {
                map[key] = t
            }
        }
        map
    }

    val personalStates by viewModel.hub.personalStates.collectAsStateWithLifecycle()
    val playEvents by viewModel.hub.playEvents.collectAsStateWithLifecycle()
    val favoriteFps = remember(personalStates) {
        personalStates.filter { it.isFavorite }.mapTo(HashSet()) { it.fingerprint }
    }
    val trackByFp = remember(tracks) { tracks.associateBy { it.fingerprint } }
    val favCollection = remember(tracks, favoriteFps) {
        tracks.filter { it.fingerprint in favoriteFps }
    }
    val mostPlayedCollection = remember(personalStates, trackByFp) {
        personalStates
            .filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }
            .mapNotNull { trackByFp[it.fingerprint] }
    }
    val historyCollection = remember(playEvents, trackByFp) {
        val seen = HashSet<String>()
        playEvents
            .sortedByDescending { it.playedAtMs }
            .mapNotNull { ev ->
                if (seen.add(ev.fingerprint)) trackByFp[ev.fingerprint] else null
            }
    }
    val recentlyAddedCollection = remember(tracks) {
        tracks.sortedByDescending { it.dateAddedEpochSec }
    }

    val (itemCount, labelProvider) = when (activeTab) {
        NavTab.SONGS -> sortedTracks.size to { idx: Int -> sortedTracks.getOrNull(idx)?.title.orEmpty() }
        NavTab.LIKED -> sortedLiked.size to { idx: Int -> sortedLiked.getOrNull(idx)?.title.orEmpty() }
        NavTab.ALBUMS -> sortedAlbums.size to { idx: Int -> sortedAlbums.getOrNull(idx)?.album.orEmpty() }
        NavTab.ARTISTS -> sortedArtists.size to { idx: Int -> sortedArtists.getOrNull(idx)?.name.orEmpty() }
        NavTab.GENRES -> sortedGenres.size to { idx: Int -> sortedGenres.getOrNull(idx)?.name.orEmpty() }
        NavTab.FOLDERS -> sortedFolders.size to { idx: Int -> sortedFolders.getOrNull(idx)?.folderName.orEmpty() }
        NavTab.PLAYLISTS -> sortedPlaylists.size to { idx: Int -> sortedPlaylists.getOrNull(idx)?.name.orEmpty() }
        NavTab.HOME -> 0 to { _: Int -> "" }
    }

    val tokens = com.example.core.designsystem.SonoraTheme.tokens
    val heavyWeight = com.example.core.designsystem.sonoraHeavyWeight(tokens.themeConfig.fontPreset)

    Box(modifier = modifier.fillMaxSize()) {
        com.example.core.designsystem.SonoraTopLeftGlowBackdrop(
            collapseProgressProvider = { 0f },
            modifier = Modifier.align(Alignment.TopStart)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
        ) {
            // Header row with ~40sp heavy left-aligned title and universal Sort Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeTab.label,
                        style = MaterialTheme.typography.displayLarge.copy(
                            fontSize = 38.sp,
                            lineHeight = 42.sp,
                            fontWeight = heavyWeight,
                            letterSpacing = (-1.0).sp
                        ),
                        color = tokens.headerTitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$itemCount items",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeTab == NavTab.PLAYLISTS) {
                        FilledTonalIconButton(
                            onClick = onOpenSmartBuilder,
                            modifier = Modifier.testTag("library_smart_playlist_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = "New smart playlist")
                        }
                        FilledTonalIconButton(
                            onClick = { showCreatePlaylistDialog = true },
                            modifier = Modifier.testTag("library_create_playlist_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "New playlist")
                        }
                    }
                    SonoraSortPill(
                        listKey = sortListKey,
                        currentOption = currentSort,
                        onSelectOption = { onSetSort(sortListKey, it) }
                    )
                }
            }

            if (itemCount == 0 && activeTab != NavTab.PLAYLISTS) {
                val (emptyTitle, emptySub, ctaLabel, ctaAction) = when (activeTab) {
                    NavTab.LIKED -> listOf("No liked tracks yet", "Tap the heart in Now Playing to save favorites.", null, null)
                    else -> listOf("Nothing here yet", "Choose folders and scan your device to load your library.", "Choose folders", onOpenFolders)
                }
                @Suppress("UNCHECKED_CAST")
                SonoraEmptyState(
                    title = emptyTitle as String,
                    subtitle = emptySub as String,
                    actionLabel = ctaLabel as String?,
                    onAction = ctaAction as (() -> Unit)?,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = if (itemCount >= 18) 28.dp else 16.dp,
                            top = 4.dp,
                            bottom = bottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        when (activeTab) {
                            NavTab.SONGS -> {
                                itemsIndexed(
                                    items = sortedTracks,
                                    key = { idx, t -> "song_${t.id}_$idx" },
                                    contentType = { _, _ -> "track_row" }
                                ) { idx, track ->
                                    val selected = track.id in selectedTrackIds
                                    SonoraTrackRow(
                                        track = track,
                                        index = idx,
                                        count = sortedTracks.size,
                                        isPlaying = track.id == currentTrackId,
                                        isFavorite = track.fingerprint in favoriteFps,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = selected,
                                        onClick = {
                                            if (isSelectionMode) {
                                                selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                            } else {
                                                onPlayFromList(sortedTracks, idx)
                                            }
                                        },
                                        onLongClick = {
                                            selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                        },
                                        onPlayNext = { onPlayNext(track) },
                                        onAddToQueue = { onAddToQueue(track) },
                                        onEditTags = { onOpenTagEditor(listOf(track)) },
                                        onToggleFavorite = {
                                            viewModel.hub.setFavorite(track.fingerprint, track.fingerprint !in favoriteFps)
                                        }
                                    )
                                }
                            }
                            NavTab.LIKED -> {
                                itemsIndexed(
                                    items = sortedLiked,
                                    key = { idx, t -> "liked_${t.id}_$idx" },
                                    contentType = { _, _ -> "track_row" }
                                ) { idx, track ->
                                    val selected = track.id in selectedTrackIds
                                    SonoraTrackRow(
                                        track = track,
                                        index = idx,
                                        count = sortedLiked.size,
                                        isPlaying = track.id == currentTrackId,
                                        isFavorite = true,
                                        isSelectionMode = isSelectionMode,
                                        isSelected = selected,
                                        onClick = {
                                            if (isSelectionMode) {
                                                selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                            } else {
                                                onPlayFromList(sortedLiked, idx)
                                            }
                                        },
                                        onLongClick = {
                                            selectedTrackIds = if (selected) selectedTrackIds - track.id else selectedTrackIds + track.id
                                        },
                                        onPlayNext = { onPlayNext(track) },
                                        onAddToQueue = { onAddToQueue(track) },
                                        onEditTags = { onOpenTagEditor(listOf(track)) },
                                        onToggleFavorite = {
                                            viewModel.hub.setFavorite(track.fingerprint, false)
                                        }
                                    )
                                }
                            }
                            NavTab.ALBUMS -> {
                                itemsIndexed(
                                    items = sortedAlbums,
                                    key = { idx, a -> "album_${a.album}_${a.albumId}_$idx" },
                                    contentType = { _, _ -> "album_row" }
                                ) { idx, album ->
                                    val repTrack = albumRepTrackById[album.albumId]
                                        ?: albumRepTrackByName[album.album.trim().lowercase()]
                                    GroupRowCard(
                                        title = album.album.ifBlank { "Unknown album" },
                                        subtitle = "${album.albumArtist.ifBlank { "Unknown artist" }} • ${album.trackCount} tracks",
                                        index = idx,
                                        count = sortedAlbums.size,
                                        leading = {
                                            SonoraArtwork(
                                                contentUri = repTrack?.contentUri,
                                                filePath = repTrack?.filePath,
                                                albumId = album.albumId ?: repTrack?.albumId,
                                                contentDescription = album.album,
                                                shape = listArtShape,
                                                maxDecodePx = 168,
                                                modifier = Modifier.size(56.dp)
                                            )
                                        },
                                        onClick = {
                                            if (onOpenAlbumPage != null && album.album.isNotBlank()) {
                                                onOpenAlbumPage(album.album)
                                            } else {
                                                activeDetail = LibraryDetail.Album(album)
                                            }
                                        }
                                    )
                                }
                            }
                            NavTab.ARTISTS -> {
                                itemsIndexed(
                                    items = sortedArtists,
                                    key = { idx, a -> "artist_${a.name}_$idx" },
                                    contentType = { _, _ -> "artist_row" }
                                ) { idx, artist ->
                                    val cleanName = artist.name.takeIf { it.isNotBlank() && !it.all(Char::isDigit) }
                                        ?: "Unknown artist"
                                    val indexedEntry = artistIndex.lookup(cleanName, settings.multiValueConfig)
                                    val artTrack = indexedEntry?.latestArtTrack
                                    val displayTrackCount = indexedEntry?.trackCount ?: artist.trackCount
                                    val displayAlbumCount = indexedEntry?.albumCount ?: artist.albumCount
                                    GroupRowCard(
                                        title = cleanName,
                                        subtitle = "$displayAlbumCount ${if (displayAlbumCount == 1) "album" else "albums"} • $displayTrackCount ${if (displayTrackCount == 1) "track" else "tracks"}",
                                        index = idx,
                                        count = sortedArtists.size,
                                        leading = {
                                            SonoraArtwork(
                                                contentUri = artTrack?.contentUri,
                                                filePath = artTrack?.filePath,
                                                albumId = artTrack?.albumId,
                                                contentDescription = cleanName,
                                                shape = SonoraExpressiveShapes.Cookie7Shape,
                                                iconSize = 24.dp,
                                                maxDecodePx = 168,
                                                modifier = Modifier.size(56.dp)
                                            )
                                        },
                                        onClick = {
                                            if (onOpenArtistPage != null) {
                                                onOpenArtistPage(cleanName)
                                            } else {
                                                activeDetail = LibraryDetail.Artist(artist)
                                            }
                                        }
                                    )
                                }
                            }
                            NavTab.GENRES -> {
                                itemsIndexed(
                                    items = sortedGenres,
                                    key = { idx, g -> "genre_${g.name}_$idx" },
                                    contentType = { _, _ -> "genre_row" }
                                ) { idx, genre ->
                                    GroupRowCard(
                                        title = genre.name.ifBlank { "Unknown genre" },
                                        subtitle = "${genre.trackCount} tracks",
                                        index = idx,
                                        count = sortedGenres.size,
                                        leading = { IconBadge(Icons.Rounded.Category) },
                                        onClick = {
                                            if (onOpenGenrePage != null && genre.name.isNotBlank()) {
                                                onOpenGenrePage(genre.name)
                                            } else {
                                                activeDetail = LibraryDetail.Genre(genre)
                                            }
                                        }
                                    )
                                }
                            }
                            NavTab.FOLDERS -> {
                                itemsIndexed(
                                    items = sortedFolders,
                                    key = { idx, f -> "folder_${f.folderPath}_$idx" },
                                    contentType = { _, _ -> "folder_row" }
                                ) { idx, folder ->
                                    GroupRowCard(
                                        title = folder.folderName,
                                        subtitle = "${folder.trackCount} tracks • ${folder.folderPath}",
                                        index = idx,
                                        count = sortedFolders.size,
                                        leading = { IconBadge(Icons.Rounded.Folder) },
                                        onClick = { activeDetail = LibraryDetail.Folder(folder) }
                                    )
                                }
                            }
                            NavTab.PLAYLISTS -> {
                                item(key = "playlists_system_grid", contentType = "system_grid") {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            SystemPlaylistCard(
                                                title = "Favorites",
                                                count = favCollection.size,
                                                icon = Icons.Rounded.Favorite,
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                onClick = {
                                                    if (onOpenPlaylistScreen != null) {
                                                        onOpenPlaylistScreen(PlaylistDetailTarget.System("favorites", "Favorites"))
                                                    } else {
                                                        activeDetail = LibraryDetail.SystemCollection("favorites", "Favorites", favCollection)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).testTag("playlist_sys_favorites")
                                            )
                                            SystemPlaylistCard(
                                                title = "Most Played",
                                                count = mostPlayedCollection.size,
                                                icon = Icons.Rounded.TrendingUp,
                                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                onClick = {
                                                    if (onOpenPlaylistScreen != null) {
                                                        onOpenPlaylistScreen(PlaylistDetailTarget.System("most_played", "Most Played"))
                                                    } else {
                                                        activeDetail = LibraryDetail.SystemCollection("most_played", "Most Played", mostPlayedCollection)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).testTag("playlist_sys_most_played")
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            SystemPlaylistCard(
                                                title = "History",
                                                count = historyCollection.size,
                                                icon = Icons.Rounded.History,
                                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                                onClick = {
                                                    if (onOpenPlaylistScreen != null) {
                                                        onOpenPlaylistScreen(PlaylistDetailTarget.System("history", "History"))
                                                    } else {
                                                        activeDetail = LibraryDetail.SystemCollection("history", "History", historyCollection)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).testTag("playlist_sys_history")
                                            )
                                            SystemPlaylistCard(
                                                title = "Recently Added",
                                                count = recentlyAddedCollection.size,
                                                icon = Icons.Rounded.Schedule,
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                contentColor = MaterialTheme.colorScheme.onSurface,
                                                onClick = {
                                                    if (onOpenPlaylistScreen != null) {
                                                        onOpenPlaylistScreen(PlaylistDetailTarget.System("recently_added", "Recently Added"))
                                                    } else {
                                                        activeDetail = LibraryDetail.SystemCollection("recently_added", "Recently Added", recentlyAddedCollection)
                                                    }
                                                },
                                                modifier = Modifier.weight(1f).testTag("playlist_sys_recently_added")
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().padding(start = 4.dp, top = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "Your playlists",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (currentSort.field == SortField.CUSTOM && sortedPlaylists.size > 1) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (isReorderUnlocked) MaterialTheme.colorScheme.primaryContainer
                                                    else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    onClick = { viewModel.setPlaylistReorderUnlocked(!isReorderUnlocked) },
                                                    modifier = Modifier.testTag("playlists_reorder_lock_toggle")
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isReorderUnlocked) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                                            contentDescription = if (isReorderUnlocked) "Lock order" else "Unlock to reorder",
                                                            tint = if (isReorderUnlocked) MaterialTheme.colorScheme.onPrimaryContainer
                                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                        Text(
                                                            text = if (isReorderUnlocked) "Unlocked" else "Locked",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = if (isReorderUnlocked) MaterialTheme.colorScheme.onPrimaryContainer
                                                            else MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                                if (sortedPlaylists.isEmpty()) {
                                    item(key = "playlists_empty_user", contentType = "empty_hint") {
                                        Surface(
                                            shape = RoundedCornerShape(24.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            onClick = { showCreatePlaylistDialog = true },
                                            modifier = Modifier.fillMaxWidth().testTag("playlists_empty_create_card")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                IconBadge(Icons.Rounded.Add)
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text("No custom playlists yet", style = MaterialTheme.typography.titleMedium)
                                                    Text(
                                                        "Tap to create a manual playlist or use the sparkle icon for a smart one.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    itemsIndexed(
                                        items = sortedPlaylists,
                                        key = { _, p -> "playlist_${p.id}" },
                                        contentType = { _, _ -> "playlist_row" }
                                    ) { idx, playlist ->
                                        val liveCount = resolvedPlaylistCounts[playlist.id] ?: playlist.trackCount
                                        val coverTracks = playlistCoverTracks[playlist.id].orEmpty()
                                        val customCover = settings.playlistCoverUris[playlist.id]
                                        val itemKey = "playlist_${playlist.id}"
                                        ReorderableItem(playlistReorderState, key = itemKey) { isDragging ->
                                            GroupRowCard(
                                                title = playlist.name,
                                                subtitle = "${if (playlist.isSmart) "Smart • " else ""}$liveCount ${if (liveCount == 1) "song" else "songs"}",
                                                index = idx,
                                                count = sortedPlaylists.size,
                                                leading = {
                                                    PlaylistCoverArt(
                                                        coverTracks = coverTracks,
                                                        customCoverPath = customCover,
                                                        contentDescription = playlist.name,
                                                        shape = if (playlist.isSmart) SonoraExpressiveShapes.Cookie7Shape else listArtShape,
                                                        isSmart = playlist.isSmart,
                                                        iconSize = 24.dp,
                                                        maxDecodePx = 168,
                                                        modifier = Modifier.size(56.dp)
                                                    )
                                                },
                                                trailing = {
                                                    var menuExpanded by remember { mutableStateOf(false) }
                                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                                        if (canReorderPlaylists) {
                                                            IconButton(
                                                                onClick = {},
                                                                modifier = Modifier.draggableHandle(
                                                                    onDragStarted = {
                                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                                    }
                                                                )
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.DragHandle,
                                                                    contentDescription = "Reorder ${playlist.name}",
                                                                    tint = if (isDragging) MaterialTheme.colorScheme.primary
                                                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                        }
                                                        Box {
                                                            IconButton(
                                                                onClick = { menuExpanded = true },
                                                                modifier = Modifier.testTag("playlist_more_${playlist.id}")
                                                            ) {
                                                                Icon(
                                                                    Icons.Rounded.MoreVert,
                                                                    contentDescription = "Options for ${playlist.name}",
                                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                                )
                                                            }
                                                            DropdownMenu(
                                                                expanded = menuExpanded,
                                                                onDismissRequest = { menuExpanded = false }
                                                            ) {
                                                                val tracksForAction = if (playlist.isSmart) {
                                                                    resolvedSmartTracks[playlist.id].orEmpty()
                                                                } else {
                                                                    coverTracks
                                                                }
                                                                DropdownMenuItem(
                                                                    text = { Text("Play") },
                                                                    leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) },
                                                                    enabled = tracksForAction.isNotEmpty(),
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        onPlayFromList(tracksForAction, 0)
                                                                    }
                                                                )
                                                                DropdownMenuItem(
                                                                    text = { Text("Shuffle play") },
                                                                    leadingIcon = { Icon(Icons.Rounded.Shuffle, null) },
                                                                    enabled = tracksForAction.isNotEmpty(),
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        onPlayFromList(tracksForAction.shuffled(), 0)
                                                                    }
                                                                )
                                                                DropdownMenuItem(
                                                                    text = { Text("Add to queue") },
                                                                    leadingIcon = { Icon(Icons.Rounded.QueueMusic, null) },
                                                                    enabled = tracksForAction.isNotEmpty(),
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        viewModel.addToQueueBatch(tracksForAction)
                                                                    }
                                                                )
                                                                DropdownMenuItem(
                                                                    text = { Text("Open details") },
                                                                    leadingIcon = { Icon(Icons.Rounded.OpenInNew, null) },
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        if (onOpenPlaylistScreen != null) {
                                                                            onOpenPlaylistScreen(PlaylistDetailTarget.User(playlist.id))
                                                                        } else {
                                                                            activeDetail = LibraryDetail.Playlist(playlist)
                                                                        }
                                                                    }
                                                                )
                                                                HorizontalDivider()
                                                                DropdownMenuItem(
                                                                    text = { Text("Rename") },
                                                                    leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        playlistToRename = playlist
                                                                    }
                                                                )
                                                                DropdownMenuItem(
                                                                    text = { Text(if (playlist.isPinned) "Unpin" else "Pin to top") },
                                                                    leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        viewModel.setPlaylistPinned(playlist.id, !playlist.isPinned)
                                                                    }
                                                                )
                                                                if (customCover != null) {
                                                                    DropdownMenuItem(
                                                                        text = { Text("Reset cover to collage") },
                                                                        leadingIcon = { Icon(Icons.Rounded.Restore, null) },
                                                                        onClick = {
                                                                            menuExpanded = false
                                                                            viewModel.setPlaylistCoverUri(playlist.id, null)
                                                                        }
                                                                    )
                                                                }
                                                                DropdownMenuItem(
                                                                    text = { Text("Share tracklist") },
                                                                    leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                                                    enabled = tracksForAction.isNotEmpty(),
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        shareTracks(context, tracksForAction)
                                                                    }
                                                                )
                                                                HorizontalDivider()
                                                                DropdownMenuItem(
                                                                    text = { Text("Delete playlist", color = MaterialTheme.colorScheme.error) },
                                                                    leadingIcon = {
                                                                        Icon(Icons.Rounded.Delete, null, tint = MaterialTheme.colorScheme.error)
                                                                    },
                                                                    onClick = {
                                                                        menuExpanded = false
                                                                        playlistToDelete = playlist
                                                                    }
                                                                )
                                                            }
                                                        }
                                                    }
                                                },
                                                onClick = {
                                                    if (onOpenPlaylistScreen != null) {
                                                        onOpenPlaylistScreen(PlaylistDetailTarget.User(playlist.id))
                                                    } else {
                                                        activeDetail = LibraryDetail.Playlist(playlist)
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            NavTab.HOME -> Unit
                        }
                    }

                    SonoraFastScroller(
                        listState = listState,
                        itemCount = itemCount,
                        labelProvider = labelProvider,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .padding(end = 2.dp, bottom = bottomPadding)
                    )
                }
            }
        }

        // Floating multi-select action bar for Songs & Liked tabs
        val selectableList = if (activeTab == NavTab.LIKED) sortedLiked else sortedTracks
        val selectedTracks = remember(selectedTrackIds, selectableList) {
            selectableList.filter { it.id in selectedTrackIds }
        }
        val allFavSelected = selectedTracks.isNotEmpty() && selectedTracks.all { it.fingerprint in favoriteFps }
        SonoraSelectionActionBar(
            selectedCount = selectedTracks.size,
            totalCount = selectableList.size,
            onClear = { selectedTrackIds = emptySet() },
            onSelectAll = { selectedTrackIds = selectableList.mapTo(HashSet()) { it.id } },
            onPlayNow = {
                if (selectedTracks.isNotEmpty()) {
                    onPlayFromList(selectedTracks, 0)
                    selectedTrackIds = emptySet()
                }
            },
            onPlayNext = {
                viewModel.playNextBatch(selectedTracks)
                selectedTrackIds = emptySet()
            },
            onAddToQueue = {
                viewModel.addToQueueBatch(selectedTracks)
                selectedTrackIds = emptySet()
            },
            onAddToPlaylist = { showAddToPlaylistSheet = true },
            onToggleFavorite = {
                viewModel.hub.setFavoriteBatch(selectedTracks.map { it.fingerprint }, !allFavSelected)
                selectedTrackIds = emptySet()
            },
            favoriteLabel = if (allFavSelected) "Unfavorite" else "Favorite",
            isAllFavorited = allFavSelected,
            onEditTags = {
                val chosen = selectedTracks
                selectedTrackIds = emptySet()
                onOpenTagEditor(chosen)
            },
            onShare = {
                shareTracks(context, selectedTracks)
                selectedTrackIds = emptySet()
            },
            onRemove = if (activeTab == NavTab.LIKED) { { showConfirmUnlike = true } } else null,
            removeLabel = "Unlike",
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = (bottomPadding - 8.dp).coerceAtLeast(16.dp))
        )
    }

    if (showAddToPlaylistSheet) {
        val selectableList = if (activeTab == NavTab.LIKED) sortedLiked else sortedTracks
        val chosen = selectableList.filter { it.id in selectedTrackIds }
        AddToPlaylistSheet(
            playlists = playlists,
            songCount = chosen.size,
            onPickPlaylist = { plId ->
                viewModel.hub.addTracksToPlaylist(plId, chosen)
                selectedTrackIds = emptySet()
            },
            onCreateAndAdd = { newName ->
                viewModel.hub.createPlaylistAndAddTracks(newName, chosen)
                selectedTrackIds = emptySet()
            },
            onDismiss = { showAddToPlaylistSheet = false }
        )
    }

    playlistToRename?.let { target ->
        var nameInput by remember(target) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { playlistToRename = null },
            title = { Text("Rename playlist") },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("rename_playlist_input")
                )
            },
            confirmButton = {
                Button(
                    enabled = nameInput.isNotBlank(),
                    onClick = {
                        viewModel.renamePlaylist(target.id, nameInput)
                        playlistToRename = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { playlistToRename = null }) { Text("Cancel") }
            }
        )
    }

    playlistToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = { Text("Delete playlist?") },
            text = { Text("“${target.name}” will be removed. Your songs and personal tags will stay safe.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    onClick = {
                        onDeletePlaylist(target.id)
                        playlistToDelete = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { playlistToDelete = null }) { Text("Cancel") }
            }
        )
    }

    if (showConfirmUnlike) {
        val chosen = sortedLiked.filter { it.id in selectedTrackIds }
        ConfirmRemoveSongsDialog(
            title = "Remove from Liked?",
            message = "Remove ${chosen.size} selected ${if (chosen.size == 1) "song" else "songs"} from Liked?",
            confirmLabel = "Remove",
            onConfirm = {
                viewModel.hub.setFavoriteBatch(chosen.map { it.fingerprint }, false)
                selectedTrackIds = emptySet()
            },
            onDismiss = { showConfirmUnlike = false }
        )
    }

    if (showCreatePlaylistDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("create_playlist_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onCreatePlaylist(name.trim())
                            showCreatePlaylistDialog = false
                        }
                    },
                    modifier = Modifier.testTag("create_playlist_confirm")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }

    activeDetail?.let { detail ->
        LibraryDetailModal(
            detail = detail,
            allTracks = tracks,
            playlists = playlists,
            favoriteFps = favoriteFps,
            artistIndex = artistIndex,
            settings = settings,
            viewModel = viewModel,
            currentTrackId = currentTrackId,
            onPlayFromList = onPlayFromList,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onOpenTagEditor = onOpenTagEditor,
            onSetSort = onSetSort,
            onDismiss = { activeDetail = null }
        )
    }
}

@Composable
private fun IconBadge(icon: androidx.compose.ui.graphics.vector.ImageVector) {
    Surface(
        shape = SonoraExpressiveShapes.Cookie7Shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.size(52.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
private fun GroupRowCard(
    title: String,
    subtitle: String,
    index: Int,
    count: Int,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Surface(
        shape = segmentedCardShape(index, count, outerCorner = 24.dp, innerCorner = 8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            leading()
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            trailing?.invoke()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LibraryDetailModal(
    detail: LibraryDetail,
    allTracks: List<TrackEntity>,
    playlists: List<PlaylistSummary>,
    favoriteFps: Set<String>,
    artistIndex: ArtistIndex,
    settings: SonoraSettings,
    viewModel: SonoraViewModel,
    currentTrackId: Long?,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onOpenTagEditor: (List<TrackEntity>) -> Unit,
    onSetSort: (String, ListSortOption) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptic = LocalHapticFeedback.current
    var selectedIds by remember(detail) { mutableStateOf<Set<Long>>(emptySet()) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    var showConfirmRemove by remember { mutableStateOf(false) }
    val isSelectionMode = selectedIds.isNotEmpty()

    val (title, listKey, baseTracks, playlistId) = when (detail) {
        is LibraryDetail.Album -> DetailData(
            detail.summary.album.ifBlank { "Unknown album" },
            SortListKeys.album(detail.summary.album),
            remember(allTracks, detail) { allTracks.filter { it.album.trim().equals(detail.summary.album.trim(), ignoreCase = true) } },
            null
        )
        is LibraryDetail.Artist -> DetailData(
            detail.summary.name.takeIf { it.isNotBlank() && !it.all(Char::isDigit) } ?: "Unknown artist",
            SortListKeys.artist(detail.summary.name),
            remember(artistIndex, detail, settings.multiValueConfig) {
                artistIndex.lookup(detail.summary.name, settings.multiValueConfig)?.tracks.orEmpty()
            },
            null
        )
        is LibraryDetail.Genre -> DetailData(
            detail.summary.name.ifBlank { "Unknown genre" },
            SortListKeys.genre(detail.summary.name),
            remember(allTracks, detail, settings.multiValueConfig) {
                val needle = detail.summary.name.trim().lowercase()
                allTracks.filter { t ->
                    MultiValueSplitter.split(t.genre, settings.multiValueConfig).any { it.lowercase() == needle } ||
                        t.genre.trim().lowercase() == needle
                }
            },
            null
        )
        is LibraryDetail.Folder -> DetailData(
            detail.summary.folderName,
            SortListKeys.folder(detail.summary.folderPath),
            remember(allTracks, detail) { allTracks.filter { it.folderPath == detail.summary.folderPath } },
            null
        )
        is LibraryDetail.Playlist -> {
            val smartTracksMap by viewModel.resolvedSmartPlaylistTracks.collectAsStateWithLifecycle()
            val refs by viewModel.hub.observePlaylistTrackRefs(detail.summary.id)
                .collectAsStateWithLifecycle(initialValue = emptyList())
            val ordered = if (detail.summary.isSmart) {
                smartTracksMap[detail.summary.id].orEmpty()
            } else {
                remember(refs, allTracks) {
                    val byFp = allTracks.associateBy { it.fingerprint }
                    refs.sortedBy { it.position }.mapNotNull { byFp[it.fingerprint] }
                }
            }
            DetailData(detail.summary.name, SortListKeys.playlist(detail.summary.id), ordered, if (detail.summary.isSmart) null else detail.summary.id)
        }
        is LibraryDetail.SystemCollection -> DetailData(
            title = detail.title,
            listKey = SortListKeys.systemCollection(detail.id),
            tracks = detail.tracks,
            playlistId = null
        )
    }

    val sortOption = settings.sortOptionFor(listKey)
    val displayTracks = remember(baseTracks, sortOption) { SonoraSorter.sortTracks(baseTracks, sortOption) }
    val canReorder = playlistId != null && sortOption.field == SortField.CUSTOM
    val lazyListState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(lazyListState) { from, to ->
        if (playlistId != null && canReorder) {
            val mutable = displayTracks.toMutableList()
            mutable.add(to.index, mutable.removeAt(from.index))
            viewModel.hub.reorderPlaylistTracks(playlistId, mutable.map { it.fingerprint })
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${displayTracks.size} tracks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                SonoraSortPill(
                    listKey = listKey,
                    currentOption = sortOption,
                    onSelectOption = { onSetSort(listKey, it) }
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { if (displayTracks.isNotEmpty()) onPlayFromList(displayTracks, 0) },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play")
                }
                FilledTonalButton(
                    onClick = { if (displayTracks.isNotEmpty()) onPlayFromList(displayTracks.shuffled(), 0) },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Shuffle")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                state = lazyListState,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                itemsIndexed(
                    items = displayTracks,
                    key = { idx, t -> "${listKey}_${t.id}_$idx" }
                ) { idx, track ->
                    if (canReorder) {
                        ReorderableItem(reorderState, key = "${listKey}_${track.id}_$idx") { isDragging ->
                            Surface(
                                shape = segmentedCardShape(idx, displayTracks.size, outerCorner = 22.dp, innerCorner = 8.dp),
                                color = if (isDragging) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainer,
                                onClick = { onPlayFromList(displayTracks, idx) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = {},
                                        modifier = Modifier.draggableHandle(
                                            onDragStarted = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                                        )
                                    ) {
                                        Icon(Icons.Rounded.DragHandle, contentDescription = "Reorder track")
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(track.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(track.subtitleLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Text(formatDuration(track.durationMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp))
                                }
                            }
                        }
                    } else {
                        val isSel = track.id in selectedIds
                        SonoraTrackRow(
                            track = track,
                            index = idx,
                            count = displayTracks.size,
                            isPlaying = track.id == currentTrackId,
                            isFavorite = track.fingerprint in favoriteFps,
                            isSelectionMode = isSelectionMode,
                            isSelected = isSel,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedIds = if (isSel) selectedIds - track.id else selectedIds + track.id
                                } else {
                                    onPlayFromList(displayTracks, idx)
                                }
                            },
                            onLongClick = {
                                selectedIds = if (isSel) selectedIds - track.id else selectedIds + track.id
                            },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onEditTags = { onDismiss(); onOpenTagEditor(listOf(track)) },
                            onToggleFavorite = {
                                viewModel.hub.setFavorite(track.fingerprint, track.fingerprint !in favoriteFps)
                            }
                        )
                    }
                }
            }

            // Floating multi-select bar inside playlist/system/album/folder detail sheets
            val chosen = remember(selectedIds, displayTracks) { displayTracks.filter { it.id in selectedIds } }
            val allFav = chosen.isNotEmpty() && chosen.all { it.fingerprint in favoriteFps }
            SonoraSelectionActionBar(
                selectedCount = chosen.size,
                totalCount = displayTracks.size,
                onClear = { selectedIds = emptySet() },
                onSelectAll = { selectedIds = displayTracks.mapTo(HashSet()) { it.id } },
                onPlayNow = {
                    if (chosen.isNotEmpty()) {
                        onPlayFromList(chosen, 0)
                        selectedIds = emptySet()
                    }
                },
                onPlayNext = {
                    viewModel.playNextBatch(chosen)
                    selectedIds = emptySet()
                },
                onAddToQueue = {
                    viewModel.addToQueueBatch(chosen)
                    selectedIds = emptySet()
                },
                onAddToPlaylist = { showAddToPlaylist = true },
                onToggleFavorite = {
                    viewModel.hub.setFavoriteBatch(chosen.map { it.fingerprint }, !allFav)
                    selectedIds = emptySet()
                },
                favoriteLabel = if (allFav) "Unfavorite" else "Favorite",
                isAllFavorited = allFav,
                onEditTags = {
                    val list = chosen
                    selectedIds = emptySet()
                    onDismiss()
                    onOpenTagEditor(list)
                },
                onShare = {
                    shareTracks(context, chosen)
                    selectedIds = emptySet()
                },
                onRemove = if (playlistId != null) { { showConfirmRemove = true } } else null,
                removeLabel = "Remove",
                modifier = Modifier.padding(top = 10.dp)
            )
        }
    }

    if (showAddToPlaylist) {
        val chosen = displayTracks.filter { it.id in selectedIds }
        AddToPlaylistSheet(
            playlists = playlists,
            songCount = chosen.size,
            onPickPlaylist = { plId ->
                viewModel.hub.addTracksToPlaylist(plId, chosen)
                selectedIds = emptySet()
            },
            onCreateAndAdd = { newName ->
                viewModel.hub.createPlaylistAndAddTracks(newName, chosen)
                selectedIds = emptySet()
            },
            onDismiss = { showAddToPlaylist = false }
        )
    }

    if (showConfirmRemove && playlistId != null) {
        val chosen = displayTracks.filter { it.id in selectedIds }
        ConfirmRemoveSongsDialog(
            title = "Remove from $title?",
            message = "Remove ${chosen.size} selected ${if (chosen.size == 1) "song" else "songs"} from this playlist?",
            confirmLabel = "Remove",
            onConfirm = {
                viewModel.hub.removeTracksFromPlaylist(playlistId, chosen.map { it.fingerprint })
                selectedIds = emptySet()
            },
            onDismiss = { showConfirmRemove = false }
        )
    }
}

@Composable
private fun SystemPlaylistCard(
    title: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        onClick = onClick,
        modifier = modifier.heightIn(min = 96.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = SonoraExpressiveShapes.Cookie7Shape,
                color = contentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = contentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$count tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.8f),
                    maxLines = 1
                )
            }
        }
    }
}

private data class DetailData(
    val title: String,
    val listKey: String,
    val tracks: List<TrackEntity>,
    val playlistId: Long?
)
