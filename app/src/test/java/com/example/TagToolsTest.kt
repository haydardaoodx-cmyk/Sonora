package com.example

import com.example.core.library.data.db.TrackEntity
import com.example.core.library.tags.TagTools
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

class TagToolsTest {

    private fun track(
        id: Long,
        title: String,
        artist: String,
        album: String = "Album",
        genre: String = "Jazz",
        year: Int? = 2020,
        ext: String = "mp3",
        bitrate: Int? = 320,
        fp: String = "fp_$id"
    ) = TrackEntity(
        id = id,
        contentUri = "content://audio/$id",
        mediaStoreId = id,
        displayName = "$title.$ext",
        title = title,
        artist = artist,
        albumArtist = artist,
        album = album,
        albumId = 1L,
        genre = genre,
        composer = "",
        year = year,
        trackNumber = id.toInt(),
        discNumber = 1,
        durationMs = 200_000L,
        sizeBytes = 5_000_000L,
        mimeType = "audio/$ext",
        formatExtension = ext,
        bitrateKbps = bitrate,
        sampleRateHz = 44100,
        bitDepth = 16,
        folderPath = "/Music",
        folderName = "Music",
        filePath = "/Music/$title.$ext",
        dateAddedEpochSec = 100L,
        lastModifiedMs = 100_000L,
        fingerprint = fp,
        normalizedSearchText = "$title $artist"
    )

    @Test
    fun `cleanupWhitespaceAndCase normalizes underscores and preserves Arabic`() {
        assertEquals("Midnight Breeze", TagTools.cleanupWhitespaceAndCase("  midnight_  BREEZE  ", titleCase = true))
        assertEquals("فيروز صبح", TagTools.cleanupWhitespaceAndCase("  فيروز   صبح ", titleCase = true))
    }

    @Test
    fun `parseFilenameToTags and formatTagsToFilename work with patterns`() {
        val draft = TagTools.parseFilenameToTags("/Music/03 - Fairuz - Ya Ana.flac", "%track% - %artist% - %title%")
        assertNotNull(draft)
        assertEquals(3, draft!!.trackNumber)
        assertEquals("Fairuz", draft.artist)
        assertEquals("Ya Ana", draft.title)

        val t = track(3, "Ya Ana", "Fairuz", ext = "flac")
        assertEquals("03 - Fairuz - Ya Ana.flac", TagTools.formatTagsToFilename(t, "%track% - %artist% - %title%"))
    }

    @Test
    fun `repairArabicMojibake recovers Windows-1256 Arabic text`() {
        val original = "فيروز صباح الخير"
        val bytes = original.toByteArray(Charset.forName("windows-1256"))
        val garbled = String(bytes, Charset.forName("ISO-8859-1"))
        val repaired = TagTools.repairArabicMojibake(garbled)
        assertEquals(original, repaired)
    }

    @Test
    fun `analyzeHealth finds missing fields, low bitrate, duplicates, and artist variants`() {
        val tracks = listOf(
            track(1, "Song A", "Fairuz", fp = "same_fp", bitrate = 96),
            track(2, "Song A Copy", "fairuz", album = "", genre = "", year = null, fp = "same_fp", bitrate = 320),
            track(3, "Song B", "", ext = "flac", bitrate = 900)
        )
        val report = TagTools.analyzeHealth(tracks)
        assertEquals(1, report.missingArtist.size)
        assertEquals(1, report.missingAlbum.size)
        assertEquals(1, report.missingGenre.size)
        assertEquals(1, report.missingYear.size)
        assertEquals(1, report.lowBitrateLossy.size)
        assertEquals(1, report.duplicateGroups.size)
        assertTrue(report.inconsistentArtists.isNotEmpty())
    }
}
