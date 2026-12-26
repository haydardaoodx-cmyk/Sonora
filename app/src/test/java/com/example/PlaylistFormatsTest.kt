package com.example

import com.example.core.library.data.db.TrackEntity
import com.example.core.library.playlists.PlaylistFileFormat
import com.example.core.library.playlists.PlaylistFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistFormatsTest {

    private fun sampleTrack(
        id: Long,
        title: String,
        artist: String,
        path: String,
        durationMs: Long = 185_000L
    ) = TrackEntity(
        id = id,
        contentUri = "content://media/external/audio/media/$id",
        mediaStoreId = id,
        displayName = path.substringAfterLast('/'),
        title = title,
        artist = artist,
        albumArtist = artist,
        album = "Evening Suite",
        albumId = 10L,
        genre = "Jazz",
        composer = "",
        year = 2022,
        trackNumber = id.toInt(),
        discNumber = 1,
        durationMs = durationMs,
        sizeBytes = 25_000_000L,
        mimeType = "audio/flac",
        formatExtension = "flac",
        bitrateKbps = 900,
        sampleRateHz = 48000,
        bitDepth = 24,
        folderPath = path.substringBeforeLast('/'),
        folderName = "Suite",
        filePath = path,
        dateAddedEpochSec = 1_700_000_000L,
        lastModifiedMs = 1_700_000_000_000L,
        fingerprint = "fp_$id",
        normalizedSearchText = "$title $artist".lowercase()
    )

    private val library = listOf(
        sampleTrack(1, "Midnight Oud", "Layla", "/Music/Suite/01_midnight.flac"),
        sampleTrack(2, "Desert Rain & Wind", "Tariq", "/Music/Suite/02_rain.flac", 240_000L)
    )

    @Test
    fun `m3u8 export and parse round trip with relative paths`() {
        val exported = PlaylistFormats.export(
            format = PlaylistFileFormat.M3U8,
            playlistName = "Night",
            tracks = library,
            useRelativePaths = true,
            baseDir = "/Music/Suite"
        )
        assertTrue(exported.contains("#EXTM3U"))
        assertTrue(exported.contains("01_midnight.flac"))
        val parsed = PlaylistFormats.parse(exported)
        assertEquals(2, parsed.size)
        val matched = PlaylistFormats.matchEntriesToLibrary(parsed, library)
        assertEquals(listOf(1L, 2L), matched.map { it.id })
    }

    @Test
    fun `pls export and parse round trip`() {
        val exported = PlaylistFormats.export(PlaylistFileFormat.PLS, "Night", library)
        assertTrue(exported.contains("[playlist]"))
        assertTrue(exported.contains("NumberOfEntries=2"))
        val parsed = PlaylistFormats.parse(exported, PlaylistFileFormat.PLS)
        assertEquals(2, parsed.size)
        assertEquals("Midnight Oud", parsed[0].title)
        assertEquals(240, parsed[1].durationSec)
        assertEquals(listOf(1L, 2L), PlaylistFormats.matchEntriesToLibrary(parsed, library).map { it.id })
    }

    @Test
    fun `xspf export escapes xml entities and round trips`() {
        val exported = PlaylistFormats.export(PlaylistFileFormat.XSPF, "Jazz & Oud", library)
        assertTrue(exported.contains("Jazz &amp; Oud"))
        assertTrue(exported.contains("Desert Rain &amp; Wind"))
        val parsed = PlaylistFormats.parse(exported)
        assertEquals(2, parsed.size)
        assertEquals("Desert Rain & Wind", parsed[1].title)
        assertEquals(listOf(1L, 2L), PlaylistFormats.matchEntriesToLibrary(parsed, library).map { it.id })
    }
}
