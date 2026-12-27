package com.example.feature.library

import com.example.core.library.data.db.AlbumSummary
import com.example.core.library.data.db.ArtistSummary
import com.example.core.library.data.db.GroupSummary
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import java.util.Locale

/**
 * Stage B catalog of 30 real, data-backed library tabs plus sticky per-tab
 * sorting (field + ascending/descending) and pure-Kotlin grouping helpers.
 */
enum class LibraryTab(
    val displayLabel: String,
    val category: String,
    val isTrackFeed: Boolean = false
) {
    // Core browsing (1–12)
    SONGS("Songs", "Core", isTrackFeed = true),
    ALBUMS("Albums", "Core"),
    ARTISTS("Artists", "Core"),
    ALBUM_ARTISTS("Album Artists", "Core"),
    GENRES("Genres", "Core"),
    COMPOSERS("Composers", "Core"),
    YEARS("Years", "Core"),
    DECADES("Decades", "Core"),
    FOLDERS("Folders", "Core"),
    FOLDER_PATHS("Folder Paths", "Core"),
    PLAYLISTS("Playlists", "Core"),
    SMART_PLAYLISTS("Smart Lists", "Core"),

    // Personal & Listening History (13–19)
    FAVORITES("Favorites", "Personal", isTrackFeed = true),
    TOP_RATED("Top Rated", "Personal", isTrackFeed = true),
    UNRATED("Unrated", "Personal", isTrackFeed = true),
    MOST_PLAYED("Most Played", "Personal", isTrackFeed = true),
    RECENTLY_PLAYED("Recent Plays", "Personal", isTrackFeed = true),
    RECENTLY_ADDED("Recently Added", "Personal", isTrackFeed = true),
    NEVER_PLAYED("Never Played", "Personal", isTrackFeed = true),

    // Technical & Quality (20–26)
    LONG_TRACKS("Long ≥6m", "Quality", isTrackFeed = true),
    SHORT_TRACKS("Short <2m", "Quality", isTrackFeed = true),
    LOSSLESS("Lossless", "Quality", isTrackFeed = true),
    HI_RES("Hi-Res", "Quality", isTrackFeed = true),
    FORMATS("Formats", "Quality"),
    BITRATE_TIERS("Bitrate Tiers", "Quality"),
    SAMPLE_RATES("Sample Rates", "Quality"),

    // Tags, Moods & Structure (27–30)
    MOODS("Moods", "Curated"),
    TAGS("Tags", "Curated"),
    NOTED("With Notes", "Curated", isTrackFeed = true),
    MULTI_DISC("Multi-Disc", "Curated", isTrackFeed = true)
}

val LOSSLESS_EXTENSIONS: Set<String> = setOf("flac", "wav", "aiff", "aif", "alac", "dsf", "dff", "wv", "ape", "tta")

data class SortSpec(
    val field: String = "title",
    val ascending: Boolean = true
) {
    fun encode(): String = "$field:${if (ascending) "asc" else "desc"}"

    companion object {
        val AVAILABLE_FIELDS: List<Pair<String, String>> = listOf(
            "title" to "Title",
            "artist" to "Artist",
            "album" to "Album",
            "year" to "Year",
            "added" to "Date Added",
            "duration" to "Duration",
            "plays" to "Play Count",
            "rating" to "Rating",
            "bitrate" to "Bitrate",
            "size" to "File Size",
            "track_number" to "Track #"
        )

        fun decode(raw: String?, fallbackField: String = "title"): SortSpec {
            if (raw.isNullOrBlank()) return SortSpec(fallbackField, defaultAscending(fallbackField))
            val parts = raw.split(":")
            val field = parts.getOrNull(0)?.takeIf { f -> AVAILABLE_FIELDS.any { it.first == f } } ?: fallbackField
            val asc = when (parts.getOrNull(1)) {
                "asc" -> true
                "desc" -> false
                else -> defaultAscending(field)
            }
            return SortSpec(field, asc)
        }

        fun defaultAscending(field: String): Boolean = when (field) {
            "year", "added", "duration", "plays", "rating", "bitrate", "size" -> false
            else -> true
        }
    }
}

object LibraryTabEngine {

    fun isLossless(track: TrackEntity): Boolean =
        track.formatExtension.lowercase(Locale.US) in LOSSLESS_EXTENSIONS

    fun isHiRes(track: TrackEntity): Boolean =
        (track.sampleRateHz ?: 0) >= 88_200 || (track.bitDepth ?: 0) >= 24

    fun filterTracksForTab(
        tab: LibraryTab,
        tracks: List<TrackEntity>,
        personalByFp: Map<String, TrackPersonalStateEntity>,
        notedTrackKeys: Set<String>
    ): List<TrackEntity> = when (tab) {
        LibraryTab.SONGS -> tracks
        LibraryTab.FAVORITES -> tracks.filter { personalByFp[it.fingerprint]?.isFavorite == true }
        LibraryTab.TOP_RATED -> tracks.filter { (personalByFp[it.fingerprint]?.ratingHalfStars ?: 0) >= 8 }
        LibraryTab.UNRATED -> tracks.filter { (personalByFp[it.fingerprint]?.ratingHalfStars ?: 0) == 0 }
        LibraryTab.MOST_PLAYED -> tracks
            .filter { (personalByFp[it.fingerprint]?.playCount ?: 0) > 0 }
            .sortedByDescending { personalByFp[it.fingerprint]?.playCount ?: 0 }
        LibraryTab.RECENTLY_PLAYED -> tracks
            .filter { (personalByFp[it.fingerprint]?.lastPlayedAtMs ?: 0L) > 0L }
            .sortedByDescending { personalByFp[it.fingerprint]?.lastPlayedAtMs ?: 0L }
        LibraryTab.RECENTLY_ADDED -> tracks.sortedByDescending { it.dateAddedEpochSec }
        LibraryTab.NEVER_PLAYED -> tracks.filter { (personalByFp[it.fingerprint]?.playCount ?: 0) == 0 }
        LibraryTab.LONG_TRACKS -> tracks.filter { it.durationMs >= 6 * 60_000L }
        LibraryTab.SHORT_TRACKS -> tracks.filter { it.durationMs in 1L until 2 * 60_000L }
        LibraryTab.LOSSLESS -> tracks.filter(::isLossless)
        LibraryTab.HI_RES -> tracks.filter(::isHiRes)
        LibraryTab.NOTED -> tracks.filter { it.fingerprint in notedTrackKeys }
        LibraryTab.MULTI_DISC -> {
            val multiAlbums = tracks.groupBy { it.album }
                .filter { (album, list) ->
                    album.isNotBlank() && list.mapNotNull { it.discNumber }.distinct().size > 1
                }.keys
            tracks.filter { it.album in multiAlbums || (it.discNumber ?: 1) > 1 }
        }
        else -> tracks
    }

    fun sortTracks(
        tracks: List<TrackEntity>,
        spec: SortSpec,
        personalByFp: Map<String, TrackPersonalStateEntity> = emptyMap()
    ): List<TrackEntity> {
        val sorted = when (spec.field) {
            "artist" -> tracks.sortedBy { it.artist.lowercase(Locale.US) }
            "album" -> tracks.sortedWith(compareBy({ it.album.lowercase(Locale.US) }, { it.discNumber ?: 1 }, { it.trackNumber ?: 999 }))
            "year" -> tracks.sortedBy { it.year ?: 0 }
            "added" -> tracks.sortedBy { it.dateAddedEpochSec }
            "duration" -> tracks.sortedBy { it.durationMs }
            "plays" -> tracks.sortedBy { personalByFp[it.fingerprint]?.playCount ?: 0 }
            "rating" -> tracks.sortedBy { personalByFp[it.fingerprint]?.ratingHalfStars ?: 0 }
            "bitrate" -> tracks.sortedBy { it.bitrateKbps ?: 0 }
            "size" -> tracks.sortedBy { it.sizeBytes }
            "track_number" -> tracks.sortedWith(compareBy({ it.discNumber ?: 1 }, { it.trackNumber ?: 999 }, { it.title.lowercase(Locale.US) }))
            else -> tracks.sortedBy { it.title.lowercase(Locale.US) }
        }
        return if (spec.ascending) sorted else sorted.reversed()
    }

    fun sortAlbums(albums: List<AlbumSummary>, spec: SortSpec): List<AlbumSummary> {
        val sorted = when (spec.field) {
            "artist" -> albums.sortedBy { it.albumArtist.lowercase(Locale.US) }
            "year" -> albums.sortedBy { it.maxYear ?: 0 }
            "duration" -> albums.sortedBy { it.totalDurationMs }
            "track_number" -> albums.sortedBy { it.trackCount }
            else -> albums.sortedBy { it.album.lowercase(Locale.US) }
        }
        return if (spec.ascending) sorted else sorted.reversed()
    }

    fun sortArtists(artists: List<ArtistSummary>, spec: SortSpec): List<ArtistSummary> {
        val sorted = when (spec.field) {
            "album" -> artists.sortedBy { it.albumCount }
            "track_number", "plays" -> artists.sortedBy { it.trackCount }
            else -> artists.sortedBy { it.name.lowercase(Locale.US) }
        }
        return if (spec.ascending) sorted else sorted.reversed()
    }

    fun sortGroups(groups: List<GroupSummary>, spec: SortSpec): List<GroupSummary> {
        val sorted = when (spec.field) {
            "track_number", "plays" -> groups.sortedBy { it.trackCount }
            else -> groups.sortedBy { it.name.lowercase(Locale.US) }
        }
        return if (spec.ascending) sorted else sorted.reversed()
    }

    fun decadeOf(year: Int?): String? =
        if (year != null && year in 1900..2100) "${(year / 10) * 10}s" else null

    fun bitrateTierOf(kbps: Int?): String = when {
        kbps == null || kbps <= 0 -> "Unknown"
        kbps >= 900 -> "Lossless / 900+ kbps"
        kbps >= 300 -> "320 / HQ (300+)"
        kbps >= 192 -> "High (192–299)"
        kbps >= 128 -> "Standard (128–191)"
        else -> "Compact (<128)"
    }

    fun sampleRateLabelOf(hz: Int?): String = when {
        hz == null || hz <= 0 -> "Unknown"
        hz % 1000 == 0 -> "${hz / 1000} kHz"
        else -> String.format(Locale.US, "%.1f kHz", hz / 1000.0)
    }

    fun groupDecades(tracks: List<TrackEntity>): List<GroupSummary> =
        tracks.mapNotNull { decadeOf(it.year) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.key }
            .map { GroupSummary(it.key, it.value) }

    fun groupFormats(tracks: List<TrackEntity>): List<GroupSummary> =
        tracks.map { it.formatExtension.uppercase(Locale.US).ifBlank { "OTHER" } }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { GroupSummary(it.key, it.value) }

    fun groupBitrateTiers(tracks: List<TrackEntity>): List<GroupSummary> =
        tracks.map { bitrateTierOf(it.bitrateKbps) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { GroupSummary(it.key, it.value) }

    fun groupSampleRates(tracks: List<TrackEntity>): List<GroupSummary> =
        tracks.map { sampleRateLabelOf(it.sampleRateHz) }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { GroupSummary(it.key, it.value) }

    fun groupFolderPaths(tracks: List<TrackEntity>): List<GroupSummary> =
        tracks.map { it.folderPath.ifBlank { "/" } }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedBy { it.key.lowercase(Locale.US) }
            .map { GroupSummary(it.key, it.value) }

    fun resolveOrderedTabs(
        configuredOrderCsv: String,
        hiddenNames: Set<String>
    ): List<LibraryTab> {
        val allNames = LibraryTab.entries.map { it.name }
        val configured = configuredOrderCsv.split(",").filter { it in allNames }
        val full = configured + allNames.filterNot { it in configured }
        return full.filterNot { it in hiddenNames }
            .mapNotNull { name -> LibraryTab.entries.firstOrNull { it.name == name } }
            .ifEmpty { listOf(LibraryTab.SONGS) }
    }
}
