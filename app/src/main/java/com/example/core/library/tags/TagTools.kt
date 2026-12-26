package com.example.core.library.tags

import com.example.core.library.data.db.TrackEntity
import java.nio.charset.Charset
import java.util.Locale

data class TagEditDraft(
    val title: String? = null,
    val artist: String? = null,
    val albumArtist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val composer: String? = null,
    val year: Int? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null
)

data class LibraryHealthReport(
    val missingArtist: List<TrackEntity> = emptyList(),
    val missingAlbum: List<TrackEntity> = emptyList(),
    val missingGenre: List<TrackEntity> = emptyList(),
    val missingYear: List<TrackEntity> = emptyList(),
    val lowBitrateLossy: List<TrackEntity> = emptyList(),
    val duplicateGroups: List<List<TrackEntity>> = emptyList(),
    val inconsistentArtists: List<Pair<String, List<String>>> = emptyList()
)

/**
 * Pure tag editing, filename pattern parsing, Arabic encoding repair (Mojibake fix),
 * and non-destructive library health & duplicate detection.
 */
object TagTools {

    fun cleanupWhitespaceAndCase(input: String, titleCase: Boolean = false): String {
        val clean = input.replace('_', ' ').trim().replace(Regex("\\s+"), " ")
        if (!titleCase || clean.isEmpty()) return clean
        return clean.split(" ").joinToString(" ") { word ->
            if (word.any { it in '\u0600'..'\u06FF' }) word
            else word.lowercase(Locale.ROOT).replaceFirstChar { it.titlecase(Locale.ROOT) }
        }
    }

    /**
     * Parses filename against a pattern such as "%track% - %artist% - %title%"
     * or "%artist% - %title%" without touching the underlying file.
     */
    fun parseFilenameToTags(fileNameOrPath: String, pattern: String): TagEditDraft? {
        val base = fileNameOrPath.substringAfterLast('/').substringBeforeLast('.')
        val tokenRegex = Regex("%(artist|title|album|track|year|genre|albumartist)%")
        val tokens = tokenRegex.findAll(pattern).map { it.groupValues[1] }.toList()
        if (tokens.isEmpty()) return null

        val regexStr = buildString {
            append("^")
            var cursor = 0
            tokenRegex.findAll(pattern).forEach { m ->
                append(Regex.escape(pattern.substring(cursor, m.range.first)))
                when (m.groupValues[1]) {
                    "track", "year" -> append("(\\d+)")
                    else -> append("(.+?)")
                }
                cursor = m.range.last + 1
            }
            append(Regex.escape(pattern.substring(cursor)))
            append("$")
        }
        val match = Regex(regexStr, RegexOption.IGNORE_CASE).matchEntire(base.trim()) ?: return null
        var title: String? = null
        var artist: String? = null
        var album: String? = null
        var albumArtist: String? = null
        var genre: String? = null
        var year: Int? = null
        var track: Int? = null

        tokens.forEachIndexed { idx, tok ->
            val v = match.groupValues[idx + 1].trim()
            when (tok) {
                "title" -> title = v
                "artist" -> artist = v
                "album" -> album = v
                "albumartist" -> albumArtist = v
                "genre" -> genre = v
                "year" -> year = v.toIntOrNull()
                "track" -> track = v.toIntOrNull()
            }
        }
        return TagEditDraft(
            title = title,
            artist = artist,
            albumArtist = albumArtist,
            album = album,
            genre = genre,
            year = year,
            trackNumber = track
        )
    }

    /**
     * Formats a preview filename from tags using pattern tokens like "%track% - %artist% - %title%".
     */
    fun formatTagsToFilename(track: TrackEntity, pattern: String): String {
        val ext = track.formatExtension.ifBlank { "flac" }
        val formatted = pattern
            .replace("%title%", sanitizeFileName(track.title))
            .replace("%artist%", sanitizeFileName(track.artist.ifBlank { "Unknown" }))
            .replace("%albumartist%", sanitizeFileName(track.albumArtist.ifBlank { track.artist.ifBlank { "Unknown" } }))
            .replace("%album%", sanitizeFileName(track.album.ifBlank { "Unknown" }))
            .replace("%genre%", sanitizeFileName(track.genre))
            .replace("%year%", track.year?.toString().orEmpty())
            .replace("%track%", track.trackNumber?.let { String.format(Locale.US, "%02d", it) }.orEmpty())
            .trim(' ', '-', '_')
        return "$formatted.$ext"
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()

    /**
     * Repairs garbled Arabic text decoded incorrectly as ISO-8859-1 / Windows-1252 instead of Windows-1256.
     * Returns the candidate string only if decoding genuinely increases Arabic Unicode characters.
     */
    fun repairArabicMojibake(garbled: String): String {
        if (garbled.isBlank()) return garbled
        val origArabic = garbled.count { it in '\u0600'..'\u06FF' }
        val candidates = listOf("ISO-8859-1", "windows-1252").mapNotNull { src ->
            runCatching {
                val rawBytes = garbled.toByteArray(Charset.forName(src))
                String(rawBytes, Charset.forName("windows-1256"))
            }.getOrNull()
        }
        val best = candidates.maxByOrNull { cand -> cand.count { it in '\u0600'..'\u06FF' } } ?: return garbled
        return if (best.count { it in '\u0600'..'\u06FF' } > origArabic) best else garbled
    }

    /**
     * Computes a non-destructive health & duplicates report over the active library.
     * Nothing is ever auto-deleted.
     */
    fun analyzeHealth(tracks: List<TrackEntity>): LibraryHealthReport {
        val lossyFormats = setOf("mp3", "aac", "m4a", "ogg", "wma", "opus")
        val missingArtist = tracks.filter { it.artist.isBlank() || it.artist.equals("Unknown artist", ignoreCase = true) }
        val missingAlbum = tracks.filter { it.album.isBlank() }
        val missingGenre = tracks.filter { it.genre.isBlank() }
        val missingYear = tracks.filter { it.year == null || it.year <= 0 }
        val lowBitrate = tracks.filter {
            val br = it.bitrateKbps ?: return@filter false
            it.formatExtension.lowercase() in lossyFormats && br in 1..127
        }

        // Group exact duplicates by fingerprint, or near-duplicates by normalized title+artist+2s duration bucket
        val dupes = tracks.groupBy {
            if (it.fingerprint.isNotBlank()) it.fingerprint
            else "${it.title.lowercase().trim()}|${it.artist.lowercase().trim()}|${it.durationMs / 2000L}"
        }.values.filter { it.size > 1 }.toList()

        // Detect inconsistent artist spellings differing only by case/spacing
        val artistBuckets = tracks
            .mapNotNull { it.artist.takeIf(String::isNotBlank) }
            .distinct()
            .groupBy { it.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "") }
            .filter { it.value.size > 1 }
            .map { (key, variants) -> key to variants.sorted() }

        return LibraryHealthReport(
            missingArtist = missingArtist,
            missingAlbum = missingAlbum,
            missingGenre = missingGenre,
            missingYear = missingYear,
            lowBitrateLossy = lowBitrate,
            duplicateGroups = dupes,
            inconsistentArtists = artistBuckets
        )
    }
}
