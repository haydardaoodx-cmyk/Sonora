package com.example.core.companion

import com.example.core.library.data.db.PlayEventEntity
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class RankedStat(val label: String, val count: Int, val durationMs: Long)

data class ListeningStatsReport(
    val totalPlays: Int = 0,
    val totalListeningMs: Long = 0L,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val topTracks: List<RankedStat> = emptyList(),
    val topArtists: List<RankedStat> = emptyList(),
    val topAlbums: List<RankedStat> = emptyList(),
    val byHourOfDay: List<Int> = List(24) { 0 },
    val formatBreakdown: List<RankedStat> = emptyList(),
    val recent28DayCounts: List<Int> = List(28) { 0 }
)

/**
 * Pure on-device statistics engine computing streaks, calendar heatmap, hour-of-day histogram,
 * top lists, format breakdown, and CSV/JSON raw history exports.
 */
object StatsEngine {

    fun compute(events: List<PlayEventEntity>, nowMs: Long = System.currentTimeMillis()): ListeningStatsReport {
        if (events.isEmpty()) return ListeningStatsReport()

        val totalMs = events.sumOf { it.durationPlayedMs.coerceAtLeast(0L) }
        val topTracks = events.groupBy { it.title.ifBlank { "Untitled" } }
            .map { (k, v) -> RankedStat(k, v.size, v.sumOf { it.durationPlayedMs }) }
            .sortedByDescending { it.count }.take(10)
        val topArtists = events.filter { it.artist.isNotBlank() }
            .groupBy { it.artist }
            .map { (k, v) -> RankedStat(k, v.size, v.sumOf { it.durationPlayedMs }) }
            .sortedByDescending { it.count }.take(10)
        val topAlbums = events.filter { it.album.isNotBlank() }
            .groupBy { it.album }
            .map { (k, v) -> RankedStat(k, v.size, v.sumOf { it.durationPlayedMs }) }
            .sortedByDescending { it.count }.take(10)
        val formats = events.groupBy { it.formatExtension.uppercase().ifBlank { "OTHER" } }
            .map { (k, v) -> RankedStat(k, v.size, v.sumOf { it.durationPlayedMs }) }
            .sortedByDescending { it.count }

        val cal = Calendar.getInstance()
        val hours = IntArray(24)
        val dayKeys = mutableSetOf<Long>()
        val dayCounts = mutableMapOf<Long, Int>()
        events.forEach { ev ->
            cal.timeInMillis = ev.playedAtMs
            hours[cal.get(Calendar.HOUR_OF_DAY)]++
            val dayIdx = ev.playedAtMs / 86_400_000L
            dayKeys.add(dayIdx)
            dayCounts[dayIdx] = (dayCounts[dayIdx] ?: 0) + 1
        }

        val todayIdx = nowMs / 86_400_000L
        var curStreak = 0
        var check = if (todayIdx in dayKeys) todayIdx else todayIdx - 1
        while (check in dayKeys) {
            curStreak++
            check--
        }

        val sortedDays = dayKeys.sorted()
        var longest = 0
        var run = 0
        var prev = Long.MIN_VALUE
        for (d in sortedDays) {
            run = if (d == prev + 1) run + 1 else 1
            if (run > longest) longest = run
            prev = d
        }

        val heatmap28 = (27 downTo 0).map { offset -> dayCounts[todayIdx - offset] ?: 0 }

        return ListeningStatsReport(
            totalPlays = events.size,
            totalListeningMs = totalMs,
            currentStreakDays = curStreak,
            longestStreakDays = longest,
            topTracks = topTracks,
            topArtists = topArtists,
            topAlbums = topAlbums,
            byHourOfDay = hours.toList(),
            formatBreakdown = formats,
            recent28DayCounts = heatmap28
        )
    }

    fun exportCsv(events: List<PlayEventEntity>): String = buildString {
        appendLine("playedAtMs,title,artist,album,genre,format,durationPlayedMs,fingerprint")
        events.forEach { e ->
            appendLine(
                "${e.playedAtMs},${csv(e.title)},${csv(e.artist)},${csv(e.album)},${csv(e.genre)},${csv(e.formatExtension)},${e.durationPlayedMs},${csv(e.fingerprint)}"
            )
        }
    }

    fun exportJson(events: List<PlayEventEntity>): String = JSONArray().apply {
        events.forEach { e ->
            put(JSONObject().apply {
                put("playedAtMs", e.playedAtMs)
                put("title", e.title)
                put("artist", e.artist)
                put("album", e.album)
                put("genre", e.genre)
                put("format", e.formatExtension)
                put("durationPlayedMs", e.durationPlayedMs)
                put("fingerprint", e.fingerprint)
            })
        }
    }.toString(2)

    private fun csv(s: String): String = "\"" + s.replace("\"", "\"\"") + "\""
}
