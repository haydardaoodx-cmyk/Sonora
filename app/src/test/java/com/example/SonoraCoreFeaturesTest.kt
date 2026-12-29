package com.example

import com.example.core.companion.LyricsLoader
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.tags.ArtistIndex
import com.example.core.library.tags.MultiValueConfig
import com.example.core.ui.ThumbnailDiskCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.io.path.createTempDirectory

class SonoraCoreFeaturesTest {

    private fun sampleTrack(
        id: Long,
        title: String,
        artist: String,
        album: String,
        genre: String,
        composer: String = "",
        year: Int = 2024
    ) = TrackEntity(
        id = id,
        contentUri = "content://audio/$id",
        mediaStoreId = id,
        displayName = "$title.flac",
        title = title,
        artist = artist,
        albumArtist = artist,
        album = album,
        albumId = id,
        genre = genre,
        composer = composer,
        year = year,
        trackNumber = id.toInt(),
        discNumber = 1,
        durationMs = 195_000L,
        sizeBytes = 12_000_000L,
        mimeType = "audio/flac",
        formatExtension = "flac",
        bitrateKbps = 920,
        sampleRateHz = 48000,
        bitDepth = 24,
        folderPath = "/Music",
        folderName = "Music",
        filePath = "/Music/$title.flac",
        dateAddedEpochSec = 100L + id,
        lastModifiedMs = 100_000L + id,
        fingerprint = "fp_$id",
        normalizedSearchText = "$title $artist $album"
    )

    @Test
    fun lyricsLoader_normalizeNameForMatch_handlesPunctuationAndCase() {
        assertEquals(
            "01 my song",
            LyricsLoader.normalizeNameForMatch("01 - My Song (Live)!")
        )
        assertEquals(
            LyricsLoader.normalizeNameForMatch("01 - My Song [Remaster]"),
            LyricsLoader.normalizeNameForMatch("01 my song")
        )
        assertEquals("hello world", LyricsLoader.normalizeNameForMatch("  Hello_World  "))
    }

    @Test
    fun lyricsLoader_findSidecarOnDisk_prefersSyncedLrcOverTxt() {
        val dir = createTempDirectory("sonora_lrc_test").toFile()
        try {
            val audioFile = File(dir, "01 - Desert Echo.flac").apply { writeBytes(byteArrayOf(0)) }
            File(dir, "01 - Desert Echo.txt").writeText("Plain unsynced lyrics line")
            File(dir, "desert echo.lrc").writeText("[00:05.00]Synced line one\n[00:10.00]Synced line two")

            val result = LyricsLoader.findSidecarOnDisk(
                filePath = audioFile.absolutePath,
                title = "Desert Echo",
                baseNames = listOf("01 - Desert Echo", "Desert Echo")
            )
            assertNotNull(result)
            assertTrue("Expected synced .lrc to win over .txt", LyricsLoader.hasSyncedTimestamps(result!!.content))
            assertTrue(result.content.contains("Synced line one"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun artistIndex_preIndexesGenreComposerYearAndAlbum() {
        val tracks = listOf(
            sampleTrack(1, "Alpha", "Artist A, Artist B", "First Album", genre = "Pop, Synth", composer = "Comp X", year = 2023),
            sampleTrack(2, "Beta", "Artist B", "Second Album", genre = "Rock", composer = "Comp X; Comp Y", year = 2024),
            sampleTrack(3, "Gamma", "", "", genre = "", composer = "", year = 0)
        )
        val index = ArtistIndex.build(tracks, MultiValueConfig(enabled = true))

        assertEquals(listOf(1L), index.lookupGenre("Synth")?.map { it.id })
        assertEquals(listOf(1L, 2L), index.lookupComposer("Comp X")?.map { it.id })
        assertEquals(listOf(2L), index.lookupComposer("Comp Y")?.map { it.id })
        assertEquals(listOf(1L), index.lookupYear("2023")?.map { it.id })
        assertEquals(listOf(2L), index.lookupAlbum("second album")?.map { it.id })
        assertEquals(listOf(3L), index.lookupGenre("Unknown")?.map { it.id })
        assertEquals(listOf(3L), index.lookupYear("Unknown")?.map { it.id })
        assertEquals(listOf(3L), index.lookupAlbum("Unknown album")?.map { it.id })
    }

    @Test
    fun thumbnailDiskCache_buildKey_isDeterministicAndBucketsSizes() {
        val k1 = ThumbnailDiskCache.buildKey("content://a", "/Music/a.mp3", 42L, 180)
        val k2 = ThumbnailDiskCache.buildKey("content://a", "/Music/a.mp3", 42L, 256)
        val k3 = ThumbnailDiskCache.buildKey("content://a", "/Music/a.mp3", 42L, 500)
        val k4 = ThumbnailDiskCache.buildKey("content://a", "/Music/a.mp3", 42L, 720)
        val k5 = ThumbnailDiskCache.buildKey("content://a", "/Music/a.mp3", 42L, 1080)

        assertEquals(k1, k2)
        assertNotEquals(k2, k3)
        assertNotEquals(k3, k4)
        assertEquals(k4, k5)
    }
}
