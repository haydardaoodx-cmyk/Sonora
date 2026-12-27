package com.example.core.companion

import java.util.Locale

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String = "",
    val transliteration: String = "",
    val isSynced: Boolean = true
)

data class ParsedLyrics(
    val lines: List<LyricLine> = emptyList(),
    val isSynced: Boolean = false,
    val embeddedOffsetMs: Long = 0L,
    val isRtl: Boolean = false
)

/**
 * Real LRC / enhanced word-synced lyrics parser, offset shifter, serializer, and RTL detector.
 * Detects [offset:±N] headers, parses multi-timestamps, and falls back to plain unsynced text
 * without inventing fake 4-second timestamps.
 */
object LrcParser {

    private val timeRegex = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val wordStampRegex = Regex("<\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?>")
    private val offsetRegex = Regex("^\\[offset:([+-]?\\d+)]$", RegexOption.IGNORE_CASE)

    fun parseDetailed(
        lrcText: String,
        translationText: String = "",
        transliterationText: String = "",
        userOffsetMs: Long = 0L
    ): ParsedLyrics {
        if (lrcText.isBlank()) return ParsedLyrics()
        val fileOffset = extractOffsetMs(lrcText)
        val totalOffset = fileOffset + userOffsetMs
        val hasTimestamps = timeRegex.containsMatchIn(lrcText)
        val mainLines = parseRaw(lrcText, totalOffset, hasTimestamps)
        val transMap = if (hasTimestamps) parseRaw(translationText, totalOffset, true).associateBy { it.timeMs } else emptyMap()
        val trlitMap = if (hasTimestamps) parseRaw(transliterationText, totalOffset, true).associateBy { it.timeMs } else emptyMap()
        val merged = mainLines.map { line ->
            line.copy(
                translation = transMap[line.timeMs]?.text.orEmpty(),
                transliteration = trlitMap[line.timeMs]?.text.orEmpty()
            )
        }
        return ParsedLyrics(
            lines = merged,
            isSynced = hasTimestamps,
            embeddedOffsetMs = fileOffset,
            isRtl = isMostlyRtl(lrcText)
        )
    }

    fun parse(
        lrcText: String,
        translationText: String = "",
        transliterationText: String = "",
        offsetMs: Long = 0L
    ): List<LyricLine> = parseDetailed(lrcText, translationText, transliterationText, offsetMs).lines

    fun extractOffsetMs(raw: String): Long {
        raw.lineSequence().forEach { line ->
            val m = offsetRegex.matchEntire(line.trim())
            if (m != null) {
                return m.groupValues[1].toLongOrNull() ?: 0L
            }
        }
        return 0L
    }

    private fun parseRaw(raw: String, offsetMs: Long, hasTimestamps: Boolean): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        val out = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            // Skip metadata headers like [ar:...], [ti:...], [al:...], [offset:...]
            if (trimmed.matches(Regex("^\\[[a-zA-Z]+:.*]$"))) return@forEach
            val matches = timeRegex.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                if (!hasTimestamps) {
                    out.add(LyricLine(timeMs = 0L, text = trimmed, isSynced = false))
                }
            } else {
                val cleanedText = trimmed
                    .replace(timeRegex, "")
                    .replace(wordStampRegex, "")
                    .trim()
                if (cleanedText.isNotEmpty()) {
                    matches.forEach { m ->
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val fracStr = m.groupValues[3]
                        val fracMs = when (fracStr.length) {
                            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
                            3 -> fracStr.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        val t = (min * 60_000L + sec * 1000L + fracMs + offsetMs).coerceAtLeast(0L)
                        out.add(LyricLine(timeMs = t, text = cleanedText, isSynced = true))
                    }
                }
            }
        }
        return if (hasTimestamps) out.sortedBy { it.timeMs } else out
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || lines.none { it.isSynced }) return -1
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) idx = i else break
        }
        return idx
    }

    fun formatLrc(lines: List<LyricLine>): String = buildString {
        lines.sortedBy { it.timeMs }.forEach { line ->
            val totalMs = line.timeMs.coerceAtLeast(0L)
            val mins = totalMs / 60_000L
            val secs = (totalMs % 60_000L) / 1000L
            val centis = (totalMs % 1000L) / 10L
            appendLine(String.format(Locale.US, "[%02d:%02d.%02d]%s", mins, secs, centis, line.text))
        }
    }

    fun isMostlyRtl(text: String): Boolean {
        val rtlCount = text.count { it in '\u0600'..'\u06FF' || it in '\u0590'..'\u05FF' }
        val ltrCount = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        return rtlCount > ltrCount
    }
}
