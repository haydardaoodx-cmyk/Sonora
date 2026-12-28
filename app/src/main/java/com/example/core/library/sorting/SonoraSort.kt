package com.example.core.library.sorting

import com.example.core.audio.playback.QueueItem
import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.FolderSummary
import com.example.core.library.data.db.GroupSummary
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.TrackEntity

enum class SortField(val id: String, val label: String) {
    TITLE("title", "Title"),
    ARTIST("artist", "Artist"),
    ALBUM("album", "Album"),
    YEAR("year", "Year"),
    ARTIST_YEAR("artist_year", "Artist & Year"),
    DURATION("duration", "Duration"),
    DATE_ADDED("date_added", "Date added"),
    DATE_MODIFIED("date_modified", "Date modified"),
    TRACK_COUNT("track_count", "Song count"),
    CUSTOM("custom", "Custom order");

    companion object {
        fun fromId(id: String?): SortField =
            entries.firstOrNull { it.id == id } ?: TITLE
    }
}

data class ListSortOption(
    val field: SortField = SortField.TITLE,
    val ascending: Boolean = true
) {
    fun encode(): String = "${field.id}:${if (ascending) "asc" else "desc"}"

    companion object {
        fun decode(raw: String?, default: ListSortOption = ListSortOption()): ListSortOption {
            if (raw.isNullOrBlank()) return default
            val parts = raw.split(":")
            val field = SortField.fromId(parts.getOrNull(0))
            val asc = when (parts.getOrNull(1)) {
                "desc" -> false
                "asc" -> true
                else -> default.ascending
            }
            return ListSortOption(field, asc)
        }
    }
}

/**
 * Stable DataStore list keys so every screen remembers its own sort field and direction independently.
 */
object SortListKeys {
    const val SONGS = "songs"
    const val ALBUMS = "albums"
    const val ARTISTS = "artists"
    const val GENRES = "genres"
    const val FOLDERS = "folders"
    const val PLAYLISTS = "playlists"
    const val LIKED = "liked"
    const val SEARCH = "search"
    const val QUEUE = "queue"
    fun playlist(id: Long): String = "playlist:$id"
    fun album(name: String): String = "album:$name"
    fun artist(name: String): String = "artist:$name"
    fun genre(name: String): String = "genre:$name"
    fun folder(path: String): String = "folder:$path"
    fun systemCollection(id: String): String = "sys:$id"

    fun availableFieldsFor(listKey: String): List<SortField> = when {
        listKey == QUEUE || listKey.startsWith("playlist:") || listKey.startsWith("sys:") -> listOf(
            SortField.CUSTOM,
            SortField.TITLE,
            SortField.ARTIST,
            SortField.ALBUM,
            SortField.YEAR,
            SortField.ARTIST_YEAR,
            SortField.DURATION,
            SortField.DATE_ADDED,
            SortField.DATE_MODIFIED
        )
        listKey == ALBUMS -> listOf(
            SortField.TITLE,
            SortField.ARTIST,
            SortField.YEAR,
            SortField.ARTIST_YEAR,
            SortField.DURATION
        )
        listKey == PLAYLISTS -> listOf(
            SortField.CUSTOM,
            SortField.TITLE,
            SortField.TRACK_COUNT,
            SortField.DATE_ADDED,
            SortField.DATE_MODIFIED
        )
        listKey == ARTISTS || listKey == GENRES || listKey == FOLDERS -> listOf(
            SortField.TITLE
        )
        else -> listOf(
            SortField.TITLE,
            SortField.ARTIST,
            SortField.ALBUM,
            SortField.YEAR,
            SortField.ARTIST_YEAR,
            SortField.DURATION,
            SortField.DATE_ADDED,
            SortField.DATE_MODIFIED
        )
    }

    fun defaultOptionFor(listKey: String): ListSortOption = when {
        listKey == QUEUE || listKey == PLAYLISTS || listKey.startsWith("playlist:") -> ListSortOption(SortField.CUSTOM, true)
        listKey == "sys:recently_added" -> ListSortOption(SortField.DATE_ADDED, false)
        listKey.startsWith("sys:") && listKey != "sys:favorites" -> ListSortOption(SortField.CUSTOM, true)
        listKey == ALBUMS -> ListSortOption(SortField.TITLE, true)
        listKey == SONGS -> ListSortOption(SortField.TITLE, true)
        else -> ListSortOption(SortField.TITLE, true)
    }
}

object SonoraSorter {

    fun sortTracks(tracks: List<TrackEntity>, option: ListSortOption): List<TrackEntity> {
        if (option.field == SortField.CUSTOM || tracks.size <= 1) return tracks
        val comparator: Comparator<TrackEntity> = when (option.field) {
            SortField.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.ARTIST -> compareBy<TrackEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.displayArtist }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy { it.trackNumber ?: Int.MAX_VALUE }
            SortField.ALBUM -> compareBy<TrackEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy { it.discNumber ?: 1 }
                .thenBy { it.trackNumber ?: Int.MAX_VALUE }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.YEAR -> compareBy<TrackEntity> { it.year ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy { it.trackNumber ?: Int.MAX_VALUE }
            SortField.ARTIST_YEAR -> compareBy<TrackEntity, String>(String.CASE_INSENSITIVE_ORDER) { it.displayArtist }
                .thenBy { it.year ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy { it.trackNumber ?: Int.MAX_VALUE }
            SortField.DURATION -> compareBy<TrackEntity> { it.durationMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DATE_ADDED -> compareBy<TrackEntity> { it.dateAddedEpochSec }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DATE_MODIFIED -> compareBy<TrackEntity> { it.lastModifiedMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.TRACK_COUNT, SortField.CUSTOM -> return tracks
        }
        return tracks.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortQueueItems(items: List<QueueItem>, option: ListSortOption): List<QueueItem> {
        if (option.field == SortField.CUSTOM || items.size <= 1) return items
        val comparator: Comparator<QueueItem> = when (option.field) {
            SortField.TITLE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.ARTIST -> compareBy<QueueItem, String>(String.CASE_INSENSITIVE_ORDER) {
                it.artist.ifBlank { "Unknown artist" }
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.ALBUM -> compareBy<QueueItem, String>(String.CASE_INSENSITIVE_ORDER) { it.album }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.YEAR -> compareBy<QueueItem> { it.year ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SortField.ARTIST_YEAR -> compareBy<QueueItem, String>(String.CASE_INSENSITIVE_ORDER) {
                it.artist.ifBlank { "Unknown artist" }
            }.thenBy { it.year ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DURATION -> compareBy<QueueItem> { it.durationMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DATE_ADDED -> compareBy<QueueItem> { it.dateAddedEpochSec }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.DATE_MODIFIED -> compareBy<QueueItem> { it.lastModifiedMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.title }
            SortField.TRACK_COUNT, SortField.CUSTOM -> return items
        }
        return items.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortAlbums(albums: List<AlbumSummary>, option: ListSortOption): List<AlbumSummary> {
        if (albums.size <= 1) return albums
        val comparator: Comparator<AlbumSummary> = when (option.field) {
            SortField.ARTIST -> compareBy<AlbumSummary, String>(String.CASE_INSENSITIVE_ORDER) {
                it.albumArtist.ifBlank { "Unknown artist" }
            }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SortField.YEAR -> compareBy<AlbumSummary> { it.maxYear ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SortField.ARTIST_YEAR -> compareBy<AlbumSummary, String>(String.CASE_INSENSITIVE_ORDER) {
                it.albumArtist.ifBlank { "Unknown artist" }
            }.thenBy { it.maxYear ?: 0 }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            SortField.DURATION -> compareBy<AlbumSummary> { it.totalDurationMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.album }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.album }
        }
        return albums.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortArtists(artists: List<ArtistSummary>, option: ListSortOption): List<ArtistSummary> {
        if (artists.size <= 1) return artists
        val comparator = compareBy<ArtistSummary, String>(String.CASE_INSENSITIVE_ORDER) {
            it.name.ifBlank { "Unknown artist" }
        }
        return artists.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortGroups(groups: List<GroupSummary>, option: ListSortOption): List<GroupSummary> {
        if (groups.size <= 1) return groups
        val comparator = compareBy<GroupSummary, String>(String.CASE_INSENSITIVE_ORDER) { it.name }
        return groups.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortFolders(folders: List<FolderSummary>, option: ListSortOption): List<FolderSummary> {
        if (folders.size <= 1) return folders
        val comparator = compareBy<FolderSummary, String>(String.CASE_INSENSITIVE_ORDER) { it.folderName }
        return folders.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }

    fun sortPlaylists(
        playlists: List<PlaylistSummary>,
        option: ListSortOption,
        customOrderIds: List<Long> = emptyList(),
        resolvedCounts: Map<Long, Int> = emptyMap()
    ): List<PlaylistSummary> {
        if (playlists.size <= 1) return playlists
        if (option.field == SortField.CUSTOM) {
            if (customOrderIds.isEmpty()) return playlists
            val rank = customOrderIds.withIndex().associate { (i, id) -> id to i }
            return playlists.sortedWith(
                compareBy<PlaylistSummary> { rank[it.id] ?: Int.MAX_VALUE }
                    .thenByDescending { it.isPinned }
                    .thenByDescending { it.updatedAtMs }
            )
        }
        val comparator: Comparator<PlaylistSummary> = when (option.field) {
            SortField.TRACK_COUNT -> compareBy<PlaylistSummary> { resolvedCounts[it.id] ?: it.trackCount }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.DATE_ADDED -> compareBy<PlaylistSummary> { it.createdAtMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortField.DATE_MODIFIED -> compareBy<PlaylistSummary> { it.updatedAtMs }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            else -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }
        return playlists.sortedWith(if (option.ascending) comparator else comparator.reversed())
    }
}

val TrackEntity.displayArtist: String
    get() = artist.takeIf { it.isNotBlank() && !it.all(Char::isDigit) && !it.equals("<unknown>", true) }
        ?: "Unknown artist"

val TrackEntity.displayAlbum: String
    get() = album.takeIf { it.isNotBlank() && !it.equals("<unknown>", true) }
        ?: "Unknown album"

val TrackEntity.subtitleLine: String
    get() = "$displayArtist • $displayAlbum"
