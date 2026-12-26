package com.example.core.library.search

import kotlin.math.min

/**
 * Arabic & multilingual text normalization, typo-tolerant matching,
 * and structured query syntax parsing (e.g. `mood:calm year:>2015 format:flac fairuz`).
 */
object TextNormalizer {

    // Arabic diacritics (tashkeel: U+064B..U+065F, U+0670) and tatweel (U+0640)
    private val ARABIC_DIACRITICS_REGEX = Regex("[\\u064B-\\u065F\\u0670\\u0640]")
    private val MULTI_SPACE_REGEX = Regex("\\s+")
    private val FTS_UNSAFE_REGEX = Regex("[\"'*^():-]")

    /**
     * Normalizes Latin + Arabic strings for consistent offline search:
     * - Lowercases text
     * - Unifies Arabic alef variants (أ إ آ ٱ -> ا)
     * - Unifies ta marbuta (ة -> ه)
     * - Unifies alif maqsura (ى -> ي)
     * - Strips Arabic diacritics and tatweel
     * - Collapses repeated whitespace
     */
    fun normalize(input: String): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length)
        val stripped = input.replace(ARABIC_DIACRITICS_REGEX, "")
        for (ch in stripped.lowercase()) {
            val mapped = when (ch) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ة' -> 'ه'
                'ى' -> 'ي'
                'ؤ' -> 'و'
                'ئ' -> 'ي'
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString().replace(MULTI_SPACE_REGEX, " ").trim()
    }

    /**
     * Builds a safe Room FTS4 MATCH expression from free-text tokens.
     */
    fun toFtsQuery(rawQuery: String): String {
        val normalized = normalize(rawQuery).replace(FTS_UNSAFE_REGEX, " ")
        val tokens = normalized.split(' ').filter { it.isNotBlank() }
        if (tokens.isEmpty()) return ""
        return tokens.joinToString(" AND ") { "${it}*" }
    }

    /**
     * Bounded Levenshtein edit distance for typo-tolerant fallback matching.
     */
    fun levenshteinDistance(a: String, b: String, maxDistance: Int = 2): Int {
        if (a == b) return 0
        if (kotlin.math.abs(a.length - b.length) > maxDistance) return maxDistance + 1
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in a.indices) {
            curr[0] = i + 1
            var rowMin = curr[0]
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                curr[j + 1] = min(min(curr[j] + 1, prev[j + 1] + 1), prev[j] + cost)
                if (curr[j + 1] < rowMin) rowMin = curr[j + 1]
            }
            if (rowMin > maxDistance) return maxDistance + 1
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[b.length]
    }

    fun fuzzyContains(haystack: String, queryToken: String): Boolean {
        val normHay = normalize(haystack)
        val normTok = normalize(queryToken)
        if (normTok.isEmpty()) return true
        if (normHay.contains(normTok)) return true
        val allowedEdits = when {
            normTok.length <= 3 -> 0
            normTok.length <= 6 -> 1
            else -> 2
        }
        if (allowedEdits == 0) return false
        return normHay.split(' ').any { word ->
            levenshteinDistance(word, normTok, allowedEdits) <= allowedEdits
        }
    }
}

enum class NumericOperator { EQ, GT, GTE, LT, LTE }

data class ParsedYearFilter(val operator: NumericOperator, val year: Int)

data class ParsedSearchQuery(
    val freeText: String = "",
    val mood: String? = null,
    val format: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val genre: String? = null,
    val tag: String? = null,
    val yearFilter: ParsedYearFilter? = null,
    val minRatingStars: Float? = null
) {
    val hasStructuredFilters: Boolean
        get() = mood != null || format != null || artist != null || album != null ||
            genre != null || tag != null || yearFilter != null || minRatingStars != null

    val isBlank: Boolean
        get() = freeText.isBlank() && !hasStructuredFilters

    fun activeChips(): List<String> = buildList {
        mood?.let { add("mood:$it") }
        format?.let { add("format:$it") }
        artist?.let { add("artist:$it") }
        album?.let { add("album:$it") }
        genre?.let { add("genre:$it") }
        tag?.let { add("tag:$it") }
        yearFilter?.let {
            val op = when (it.operator) {
                NumericOperator.EQ -> ""
                NumericOperator.GT -> ">"
                NumericOperator.GTE -> ">="
                NumericOperator.LT -> "<"
                NumericOperator.LTE -> "<="
            }
            add("year:$op${it.year}")
        }
        minRatingStars?.let { add("rating:>=$it") }
    }
}

object SearchQueryParser {
    private val TOKEN_REGEX = Regex("""(\w+):("([^"]*)"|[^\s]+)|("([^"]*)"|[^\s]+)""")

    fun parse(raw: String): ParsedSearchQuery {
        if (raw.isBlank()) return ParsedSearchQuery()
        var mood: String? = null
        var format: String? = null
        var artist: String? = null
        var album: String? = null
        var genre: String? = null
        var tag: String? = null
        var yearFilter: ParsedYearFilter? = null
        var minRating: Float? = null
        val freeTokens = mutableListOf<String>()

        TOKEN_REGEX.findAll(raw.trim()).forEach { match ->
            val key = match.groups[1]?.value?.lowercase()
            val value = match.groups[3]?.value ?: match.groups[2]?.value
            val standalone = match.groups[5]?.value ?: match.groups[4]?.value

            if (key != null && value != null) {
                when (key) {
                    "mood" -> mood = value
                    "format", "ext" -> format = value.lowercase().trimStart('.')
                    "artist" -> artist = value
                    "album" -> album = value
                    "genre" -> genre = value
                    "tag" -> tag = value
                    "year" -> yearFilter = parseYear(value)
                    "rating" -> minRating = value.removePrefix(">=").removePrefix(">").toFloatOrNull()
                    else -> freeTokens.add(match.value)
                }
            } else if (!standalone.isNullOrBlank()) {
                freeTokens.add(standalone)
            }
        }

        return ParsedSearchQuery(
            freeText = freeTokens.joinToString(" "),
            mood = mood,
            format = format,
            artist = artist,
            album = album,
            genre = genre,
            tag = tag,
            yearFilter = yearFilter,
            minRatingStars = minRating
        )
    }

    private fun parseYear(expr: String): ParsedYearFilter? {
        val (op, numStr) = when {
            expr.startsWith(">=") -> NumericOperator.GTE to expr.drop(2)
            expr.startsWith("<=") -> NumericOperator.LTE to expr.drop(2)
            expr.startsWith(">") -> NumericOperator.GT to expr.drop(1)
            expr.startsWith("<") -> NumericOperator.LT to expr.drop(1)
            else -> NumericOperator.EQ to expr
        }
        val year = numStr.toIntOrNull() ?: return null
        return ParsedYearFilter(op, year)
    }

    fun matchesYear(trackYear: Int?, filter: ParsedYearFilter): Boolean {
        if (trackYear == null || trackYear <= 0) return false
        return when (filter.operator) {
            NumericOperator.EQ -> trackYear == filter.year
            NumericOperator.GT -> trackYear > filter.year
            NumericOperator.GTE -> trackYear >= filter.year
            NumericOperator.LT -> trackYear < filter.year
            NumericOperator.LTE -> trackYear <= filter.year
        }
    }
}
