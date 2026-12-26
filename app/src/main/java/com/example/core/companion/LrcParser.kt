package com.example.core.companion

import java.util.Locale

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String = "",
    val transliteration: String = ""
)

/**
 * Real LRC / enhanced word-synced lyrics parser, offset shifter, serializer, and RTL detector.
 */
object LrcParser {

    private val timeRegex = Regex("\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val wordStampRegex = Regex("<\\d{1,2}:\\d{2}(?:[.:]\\d{1,3})?>")

    fun parse(
        lrcText: String,
        translationText: String = "",
        transliterationText: String = "",
        offsetMs: Long = 0L
    ): List<LyricLine> {
        val mainLines = parseRaw(lrcText, offsetMs)
        val transMap = parseRaw(translationText, offsetMs).associateBy { it.timeMs }
        val trlitMap = parseRaw(transliterationText, offsetMs).associateBy { it.timeMs }
        return mainLines.map { line ->
            line.copy(
                translation = transMap[line.timeMs]?.text.orEmpty(),
                transliteration = trlitMap[line.timeMs]?.text.orEmpty()
            )
        }
    }

    private fun parseRaw(raw: String, offsetMs: Long): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        val out = mutableListOf<LyricLine>()
        var plainIndex = 0
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            // Skip metadata headers like [ar:...], [ti:...], [al:...]
            if (trimmed.matches(Regex("^\\[[a-zA-Z]+:.*]$"))) return@forEach
            val matches = timeRegex.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                out.add(LyricLine(timeMs = (plainIndex * 4000L + offsetMs).coerceAtLeast(0L), text = trimmed))
                plainIndex++
            } else {
                val cleanedText = trimmed
                    .replace(timeRegex, "")
                    .replace(wordStampRegex, "")
                    .trim()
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
                    out.add(LyricLine(timeMs = t, text = cleanedText))
                }
            }
        }
        return out.sortedBy { it.timeMs }
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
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
