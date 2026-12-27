package com.example.core.library.tags

import androidx.compose.runtime.Immutable
import com.example.core.library.data.db.TrackEntity
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class MultiValueConfig(
    val enabled: Boolean = true,
    val separators: List<String> = DEFAULT_SEPARATORS,
    val exceptions: List<String> = DEFAULT_EXCEPTIONS
) {
    fun toJson(): String = JSONObject().apply {
        put("enabled", enabled)
        put("separators", JSONArray(separators))
        put("exceptions", JSONArray(exceptions))
    }.toString()

    companion object {
        val DEFAULT_SEPARATORS = listOf(",", ";", ".", "/", "&", "feat.", "ft.", " and ")
        val DEFAULT_EXCEPTIONS = listOf(
            "Simon & Garfunkel",
            "AC/DC",
            "R.E.M.",
            "Florence + The Machine",
            "Hall & Oates",
            "Earth, Wind & Fire",
            "Crosby, Stills & Nash",
            "Mumford & Sons",
            "Tyler, The Creator"
        )

        fun fromJson(raw: String?): MultiValueConfig {
            if (raw.isNullOrBlank()) return MultiValueConfig()
            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: return MultiValueConfig()
            val sepArr = obj.optJSONArray("separators")
            val excArr = obj.optJSONArray("exceptions")
            val seps = if (sepArr != null) {
                (0 until sepArr.length()).mapNotNull { sepArr.optString(it).takeIf { s -> s.isNotEmpty() } }
            } else {
                DEFAULT_SEPARATORS
            }
            val excs = if (excArr != null) {
                (0 until excArr.length()).mapNotNull { excArr.optString(it).takeIf { s -> s.isNotBlank() } }
            } else {
                DEFAULT_EXCEPTIONS
            }
            return MultiValueConfig(
                enabled = obj.optBoolean("enabled", true),
                separators = seps.ifEmpty { DEFAULT_SEPARATORS },
                exceptions = excs
            )
        }
    }
}

/**
 * Splits multi-value artist/genre/composer metadata while respecting exceptions and
 * ignoring dots inside initials (e.g. "R.E.M.", "J. D.", "Dr.", "St.").
 */
object MultiValueSplitter {
    private val initialsPattern = Regex("""\b(?:[A-Za-z]\.|Dr\.|Mr\.|Mrs\.|Ms\.|St\.|Jr\.|Sr\.|Vol\.|Pt\.)""", RegexOption.IGNORE_CASE)

    fun split(raw: String, config: MultiValueConfig = MultiValueConfig()): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (!config.enabled || config.separators.isEmpty()) return listOf(trimmed)

        // Exact exception match returns the whole name untouched.
        if (config.exceptions.any { it.equals(trimmed, ignoreCase = true) }) {
            return listOf(trimmed)
        }

        // Mask exception phrases and dotted initials before splitting.
        val placeholders = mutableMapOf<String, String>()
        var working = trimmed
        var tokenIndex = 0

        config.exceptions
            .filter { it.isNotBlank() }
            .sortedByDescending { it.length }
            .forEach { exception ->
                var searchFrom = 0
                while (true) {
                    val idx = working.indexOf(exception, startIndex = searchFrom, ignoreCase = true)
                    if (idx < 0) break
                    val token = "\uE000${tokenIndex++}\uE001"
                    val original = working.substring(idx, idx + exception.length)
                    placeholders[token] = original
                    working = working.replaceRange(idx, idx + exception.length, token)
                    searchFrom = idx + token.length
                }
            }

        working = initialsPattern.replace(working) { match ->
            val token = "\uE000${tokenIndex++}\uE001"
            placeholders[token] = match.value
            token
        }

        // Split by longest separator first so "feat." / "ft." match before "."
        val orderedSeps = config.separators
            .filter { it.isNotEmpty() }
            .sortedByDescending { it.length }

        var parts = listOf(working)
        for (sep in orderedSeps) {
            val regex = when {
                sep.any { it.isLetter() } -> {
                    val cleanSep = sep.trim()
                    if (cleanSep.isEmpty()) continue
                    val leftBound = if (cleanSep.first().isLetterOrDigit()) """(?<![\p{L}\p{N}])""" else ""
                    val rightBound = if (cleanSep.last().isLetterOrDigit()) """(?![\p{L}\p{N}])""" else ""
                    Regex("""\s*$leftBound${Regex.escape(cleanSep)}$rightBound\s*""", RegexOption.IGNORE_CASE)
                }
                sep == "." -> Regex("""\s*\.\s+""")
                else -> Regex("""\s*${Regex.escape(sep)}\s*""")
            }
            parts = parts.flatMap { chunk -> regex.split(chunk) }
        }

        return parts
            .map { chunk ->
                var restored = chunk
                placeholders.forEach { (k, v) -> restored = restored.replace(k, v) }
                restored.trim()
            }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .ifEmpty { listOf(trimmed) }
    }

    /**
     * Picks the representative artist track: the artist's MOST RECENTLY ADDED song
     * that has an albumId or valid contentUri/filePath so embedded artwork resolves first.
     */
    fun artistHeaderTrack(artistName: String, tracks: List<TrackEntity>, config: MultiValueConfig): TrackEntity? {
        val needle = artistName.trim().lowercase()
        val matching = tracks
            .asSequence()
            .filter { track ->
                split(track.artist, config).any { it.equals(needle, ignoreCase = true) } ||
                    split(track.albumArtist, config).any { it.equals(needle, ignoreCase = true) }
            }
            .sortedByDescending { it.dateAddedEpochSec }
            .toList()
        return matching.firstOrNull { (it.albumId ?: 0L) > 0L || it.contentUri.isNotBlank() }
            ?: matching.firstOrNull()
    }

    /**
     * Picks the representative artist artwork URI: embedded art from the artist's
     * MOST RECENTLY ADDED song that actually has artwork.
     */
    fun artistHeaderArtUri(artistName: String, tracks: List<TrackEntity>, config: MultiValueConfig): String? {
        val track = artistHeaderTrack(artistName, tracks, config) ?: return null
        return track.contentUri.takeIf { it.isNotBlank() }
            ?: track.albumId?.takeIf { it > 0L }?.let { "content://media/external/audio/albumart/$it" }
    }
}
