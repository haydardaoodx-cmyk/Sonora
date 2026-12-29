package com.example.core.library.tags

import androidx.compose.runtime.Immutable
import com.example.core.library.data.db.TrackEntity

@Immutable
data class ArtistAlbumGroup(
    val albumName: String,
    val latestTrack: TrackEntity,
    val tracks: List<TrackEntity>,
    val year: Int?
)

@Immutable
data class ArtistEntry(
    val key: String,
    val displayName: String,
    val latestArtTrack: TrackEntity?,
    val tracks: List<TrackEntity>,
    val albums: List<ArtistAlbumGroup>,
    val genres: List<String>,
    val years: List<Int>,
    val totalDurationMs: Long
) {
    val trackCount: Int get() = tracks.size
    val albumCount: Int get() = albums.size
}

/**
 * Pre-indexed artist catalog computed off the main thread whenever library tracks
 * or multi-value splitting rules change. Gives O(1) instant lookup for Artists tab
 * thumbnails (latest song's album art) and full Artist Detail pages.
 */
@Immutable
class ArtistIndex(
    val byKey: Map<String, ArtistEntry> = emptyMap(),
    val entries: List<ArtistEntry> = emptyList(),
    val tracksByGenre: Map<String, List<TrackEntity>> = emptyMap(),
    val tracksByComposer: Map<String, List<TrackEntity>> = emptyMap(),
    val tracksByYear: Map<String, List<TrackEntity>> = emptyMap(),
    val tracksByAlbum: Map<String, List<TrackEntity>> = emptyMap()
) {
    fun lookup(rawArtistName: String, config: MultiValueConfig = MultiValueConfig()): ArtistEntry? {
        val trimmed = rawArtistName.trim()
        if (trimmed.isEmpty()) return byKey[UNKNOWN_KEY]
        byKey[normalizeKey(trimmed)]?.let { return it }
        // If caller passed a combined string like "Artist A, Artist B", fall back to the first split name.
        val firstSplit = MultiValueSplitter.split(trimmed, config).firstOrNull()
        if (firstSplit != null) {
            byKey[normalizeKey(firstSplit)]?.let { return it }
        }
        return null
    }

    fun lookupGenre(raw: String, config: MultiValueConfig = MultiValueConfig()): List<TrackEntity>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("Unknown", true)) return tracksByGenre[UNKNOWN_GENRE_KEY]
        tracksByGenre[normalizeKey(trimmed)]?.let { return it }
        val first = MultiValueSplitter.split(trimmed, config).firstOrNull() ?: return null
        return tracksByGenre[normalizeKey(first)]
    }

    fun lookupComposer(raw: String, config: MultiValueConfig = MultiValueConfig()): List<TrackEntity>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("Unknown", true)) return tracksByComposer[UNKNOWN_COMPOSER_KEY]
        tracksByComposer[normalizeKey(trimmed)]?.let { return it }
        val first = MultiValueSplitter.split(trimmed, config).firstOrNull() ?: return null
        return tracksByComposer[normalizeKey(first)]
    }

    fun lookupYear(raw: String): List<TrackEntity>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("Unknown", true)) return tracksByYear[UNKNOWN_YEAR_KEY]
        return tracksByYear[trimmed]
    }

    fun lookupAlbum(raw: String): List<TrackEntity>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("Unknown", true) || trimmed.equals("Unknown album", true)) {
            return tracksByAlbum[UNKNOWN_ALBUM_KEY]
        }
        return tracksByAlbum[normalizeKey(trimmed)]
    }

    companion object {
        const val UNKNOWN_KEY = "__unknown_artist__"
        const val UNKNOWN_GENRE_KEY = "__unknown_genre__"
        const val UNKNOWN_COMPOSER_KEY = "__unknown_composer__"
        const val UNKNOWN_YEAR_KEY = "__unknown_year__"
        const val UNKNOWN_ALBUM_KEY = "__unknown_album__"
        val Empty = ArtistIndex()

        fun normalizeKey(raw: String): String =
            raw.trim().replace(Regex("""\s+"""), " ").lowercase()

        fun build(tracks: List<TrackEntity>, config: MultiValueConfig): ArtistIndex {
            if (tracks.isEmpty()) return Empty
            val trackBuckets = LinkedHashMap<String, LinkedHashSet<TrackEntity>>()
            val canonicalNames = LinkedHashMap<String, String>()
            val genreBuckets = HashMap<String, MutableList<TrackEntity>>()
            val composerBuckets = HashMap<String, MutableList<TrackEntity>>()
            val yearBuckets = HashMap<String, MutableList<TrackEntity>>()
            val albumBuckets = HashMap<String, MutableList<TrackEntity>>()

            for (track in tracks) {
                val rawArtistNames = buildList {
                    if (track.artist.isNotBlank()) addAll(MultiValueSplitter.split(track.artist, config))
                    if (track.albumArtist.isNotBlank()) addAll(MultiValueSplitter.split(track.albumArtist, config))
                }.filter { it.isNotBlank() && !it.all(Char::isDigit) }

                if (rawArtistNames.isEmpty()) {
                    canonicalNames.putIfAbsent(UNKNOWN_KEY, "Unknown artist")
                    trackBuckets.getOrPut(UNKNOWN_KEY) { LinkedHashSet() }.add(track)
                } else {
                    for (name in rawArtistNames) {
                        val key = normalizeKey(name)
                        if (key.isEmpty()) continue
                        canonicalNames.putIfAbsent(key, name.trim())
                        trackBuckets.getOrPut(key) { LinkedHashSet() }.add(track)
                    }
                }

                // Pre-index genres
                if (track.genre.isBlank()) {
                    genreBuckets.getOrPut(UNKNOWN_GENRE_KEY) { mutableListOf() }.add(track)
                } else {
                    val splitGenres = MultiValueSplitter.split(track.genre, config)
                        .map { normalizeKey(it) }.filter { it.isNotEmpty() }.distinct()
                    if (splitGenres.isEmpty()) {
                        genreBuckets.getOrPut(UNKNOWN_GENRE_KEY) { mutableListOf() }.add(track)
                    } else {
                        splitGenres.forEach { gk -> genreBuckets.getOrPut(gk) { mutableListOf() }.add(track) }
                    }
                    // Also allow exact unsplit genre lookup
                    val fullGk = normalizeKey(track.genre)
                    if (fullGk.isNotEmpty() && fullGk !in splitGenres) {
                        genreBuckets.getOrPut(fullGk) { mutableListOf() }.add(track)
                    }
                }

                // Pre-index composers
                if (track.composer.isBlank()) {
                    composerBuckets.getOrPut(UNKNOWN_COMPOSER_KEY) { mutableListOf() }.add(track)
                } else {
                    val splitComp = MultiValueSplitter.split(track.composer, config)
                        .map { normalizeKey(it) }.filter { it.isNotEmpty() }.distinct()
                    splitComp.forEach { ck -> composerBuckets.getOrPut(ck) { mutableListOf() }.add(track) }
                }

                // Pre-index years
                val y = track.year
                if (y == null || y <= 0) {
                    yearBuckets.getOrPut(UNKNOWN_YEAR_KEY) { mutableListOf() }.add(track)
                } else {
                    yearBuckets.getOrPut(y.toString()) { mutableListOf() }.add(track)
                }

                // Pre-index albums
                if (track.album.isBlank()) {
                    albumBuckets.getOrPut(UNKNOWN_ALBUM_KEY) { mutableListOf() }.add(track)
                } else {
                    albumBuckets.getOrPut(normalizeKey(track.album)) { mutableListOf() }.add(track)
                }
            }

            val map = LinkedHashMap<String, ArtistEntry>(trackBuckets.size)
            for ((key, trackSet) in trackBuckets) {
                val list = trackSet.sortedWith(
                    compareByDescending<TrackEntity> { it.dateAddedEpochSec }
                        .thenByDescending { it.year ?: 0 }
                )
                val latestArtTrack = list.firstOrNull {
                    (it.albumId ?: 0L) > 0L || it.contentUri.isNotBlank() || it.filePath.isNotBlank()
                } ?: list.firstOrNull()

                val albums = list
                    .filter { it.album.isNotBlank() }
                    .groupBy { normalizeKey(it.album) }
                    .values
                    .map { albTracks ->
                        val sortedAlb = albTracks.sortedWith(
                            compareBy<TrackEntity> { it.discNumber ?: 1 }
                                .thenBy { it.trackNumber ?: 9999 }
                                .thenBy { it.title.lowercase() }
                        )
                        val latestInAlb = sortedAlb.maxByOrNull { it.dateAddedEpochSec } ?: sortedAlb.first()
                        val maxYear = sortedAlb.mapNotNull { it.year?.takeIf { y -> y > 0 } }.maxOrNull()
                        ArtistAlbumGroup(
                            albumName = sortedAlb.first().album.trim(),
                            latestTrack = latestInAlb,
                            tracks = sortedAlb,
                            year = maxYear
                        )
                    }
                    .sortedWith(
                        compareByDescending<ArtistAlbumGroup> { it.year ?: 0 }
                            .thenByDescending { it.latestTrack.dateAddedEpochSec }
                    )

                val genres = list
                    .flatMap { MultiValueSplitter.split(it.genre, config) }
                    .filter { it.isNotBlank() }
                    .distinctBy { normalizeKey(it) }
                    .take(8)

                val years = list
                    .mapNotNull { it.year?.takeIf { y -> y > 1900 && y < 2100 } }
                    .distinct()
                    .sortedDescending()
                    .take(8)

                map[key] = ArtistEntry(
                    key = key,
                    displayName = canonicalNames[key] ?: "Unknown artist",
                    latestArtTrack = latestArtTrack,
                    tracks = list,
                    albums = albums,
                    genres = genres,
                    years = years,
                    totalDurationMs = list.sumOf { it.durationMs }
                )
            }

            val sortedEntries = map.values.sortedBy { it.displayName.lowercase() }
            return ArtistIndex(
                byKey = map,
                entries = sortedEntries,
                tracksByGenre = genreBuckets,
                tracksByComposer = composerBuckets,
                tracksByYear = yearBuckets,
                tracksByAlbum = albumBuckets
            )
        }
    }
}
