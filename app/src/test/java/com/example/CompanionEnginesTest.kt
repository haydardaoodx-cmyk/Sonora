package com.example

import com.example.core.companion.DiscoveryAndExtras
import com.example.core.companion.LrcParser
import com.example.core.companion.StatsEngine
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class CompanionEnginesTest {

    private fun track(id: Long, title: String, artist: String, genre: String, year: Int, ext: String = "flac") = TrackEntity(
        id = id,
        contentUri = "content://audio/$id",
        mediaStoreId = id,
        displayName = "$title.$ext",
        title = title,
        artist = artist,
        albumArtist = artist,
        album = "Album",
        albumId = 1L,
        genre = genre,
        composer = "",
        year = year,
        trackNumber = id.toInt(),
        discNumber = 1,
        durationMs = 200_000L,
        sizeBytes = 10_000_000L,
        mimeType = "audio/$ext",
        formatExtension = ext,
        bitrateKbps = 900,
        sampleRateHz = 48000,
        bitDepth = 24,
        folderPath = "/Music",
        folderName = "Music",
        filePath = "/Music/$title.$ext",
        dateAddedEpochSec = 100L,
        lastModifiedMs = 100_000L,
        fingerprint = "fp_$id",
        normalizedSearchText = "$title $artist"
    )

    @Test
    fun `LrcParser parses timestamps, word stamps, offset, active line, and RTL`() {
        val lrc = """
            [ar:Fairuz]
            [00:05.00]يا أنا يا أنا
            [00:12.50]<00:12.50>أنا وياك
        """.trimIndent()
        val lines = LrcParser.parse(lrc, offsetMs = 1000L)
        assertEquals(2, lines.size)
        assertEquals(6000L, lines[0].timeMs)
        assertEquals("أنا وياك", lines[1].text)
        assertEquals(0, LrcParser.activeLineIndex(lines, 7000L))
        assertEquals(1, LrcParser.activeLineIndex(lines, 14_000L))
        assertTrue(LrcParser.isMostlyRtl(lrc))
        assertFalse(LrcParser.isMostlyRtl("Hello midnight sky"))
    }

    @Test
    fun `StatsEngine computes streaks, heatmap, top lists, and CSV export`() {
        val dayMs = 86_400_000L
        val now = 200L * dayMs + 3_600_000L
        val events = listOf(
            PlayEventEntity(1, "fp_1", "Song 1", "Fairuz", "Alb", "Arabic", "flac", 180_000L, now),
            PlayEventEntity(2, "fp_1", "Song 1", "Fairuz", "Alb", "Arabic", "flac", 180_000L, now - dayMs),
            PlayEventEntity(3, "fp_2", "Song 2", "Tariq", "Alb2", "Jazz", "mp3", 120_000L, now - 2 * dayMs)
        )
        val report = StatsEngine.compute(events, nowMs = now)
        assertEquals(3, report.totalPlays)
        assertEquals(480_000L, report.totalListeningMs)
        assertEquals(3, report.currentStreakDays)
        assertEquals(3, report.longestStreakDays)
        assertEquals(28, report.recent28DayCounts.size)
        assertEquals("Fairuz", report.topArtists.first().label)
        val csv = StatsEngine.exportCsv(events)
        assertTrue(csv.contains("playedAtMs,title,artist"))
        assertTrue(csv.contains("\"Fairuz\""))
    }

    @Test
    fun `playSimilar explains matches and buildAutoMix alternates artists`() {
        val seed = track(1, "A", "Fairuz", "Classical", 1972)
        val cand1 = track(2, "B", "Fairuz", "Classical", 1974)
        val cand2 = track(3, "C", "Ziad", "Jazz", 1995)
        val picks = DiscoveryAndExtras.playSimilar(
            seed = seed,
            library = listOf(seed, cand1, cand2),
            personalByFp = mapOf("fp_2" to TrackPersonalStateEntity("fp_2", isFavorite = true)),
            moodNamesByFp = mapOf("fp_1" to setOf("Calm"), "fp_2" to setOf("Calm"))
        )
        assertEquals(2L, picks.first().track.id)
        assertTrue(picks.first().reason.isNotBlank())

        val mixed = DiscoveryAndExtras.buildAutoMix(listOf(seed, cand1, cand2))
        assertEquals(3, mixed.size)
        assertEquals("Ziad", mixed[1].artist)
    }

    @Test
    fun `writeWavWithFades writes valid RIFF WAVE header`() {
        val samples = ShortArray(400) { 10_000 }
        val out = ByteArrayOutputStream()
        DiscoveryAndExtras.writeWavWithFades(out, samples, sampleRate = 44100, channels = 2, fadeInMs = 2, fadeOutMs = 2)
        val bytes = out.toByteArray()
        assertEquals(44 + samples.size * 2, bytes.size)
        assertEquals("RIFF", String(bytes, 0, 4))
        assertEquals("WAVE", String(bytes, 8, 4))
        assertEquals("data", String(bytes, 36, 4))
    }
}
