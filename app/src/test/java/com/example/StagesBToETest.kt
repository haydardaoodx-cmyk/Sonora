package com.example

import com.example.core.audio.codec.FfmpegDecoderSupport
import com.example.core.designsystem.BackgroundLayerStyle
import com.example.core.designsystem.BlurStyle
import com.example.core.designsystem.NowPlayingLayout
import com.example.core.designsystem.SongCardConfig
import com.example.core.designsystem.SongCardStyle
import com.example.core.designsystem.ThemeConfig
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.feature.library.LibraryTab
import com.example.feature.library.LibraryTabEngine
import com.example.feature.library.SortSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StagesBToETest {

    private fun sampleTrack(
        id: Long,
        title: String,
        artist: String = "Artist A",
        album: String = "Album 1",
        year: Int? = 2024,
        durationMs: Long = 200_000L,
        ext: String = "mp3",
        sampleRateHz: Int? = 44_100,
        bitrateKbps: Int? = 320,
        discNumber: Int? = 1,
        fingerprint: String = "fp_$id"
    ) = TrackEntity(
        id = id,
        contentUri = "content://media/$id",
        mediaStoreId = id,
        displayName = "$title.$ext",
        title = title,
        artist = artist,
        albumArtist = artist,
        album = album,
        albumId = id,
        genre = "Jazz",
        composer = "Composer $id",
        year = year,
        trackNumber = id.toInt(),
        discNumber = discNumber,
        durationMs = durationMs,
        sizeBytes = id * 1_000_000L,
        mimeType = "audio/$ext",
        formatExtension = ext,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        bitDepth = if (ext == "flac") 24 else 16,
        folderPath = "/Music/$album",
        folderName = album,
        filePath = "/Music/$album/$title.$ext",
        dateAddedEpochSec = id * 100L,
        lastModifiedMs = id * 1000L,
        fingerprint = fingerprint,
        normalizedSearchText = "$title $artist $album".lowercase()
    )

    @Test
    fun stageB_catalogHasExactly30DistinctLibraryTabs() {
        assertEquals(30, LibraryTab.entries.size)
        assertEquals(30, LibraryTab.entries.map { it.name }.toSet().size)
        assertTrue(LibraryTab.entries.all { it.displayLabel.isNotBlank() && it.category.isNotBlank() })
    }

    @Test
    fun stageB_sortSpecEncodesDecodesAndSortsAscDesc() {
        val spec = SortSpec("duration", ascending = false)
        assertEquals("duration:desc", spec.encode())
        assertEquals(spec, SortSpec.decode("duration:desc"))
        assertEquals(SortSpec("title", true), SortSpec.decode(null))

        val list = listOf(
            sampleTrack(1, "Alpha", durationMs = 100_000L),
            sampleTrack(2, "Gamma", durationMs = 500_000L),
            sampleTrack(3, "Beta", durationMs = 300_000L)
        )
        assertEquals(listOf(2L, 3L, 1L), LibraryTabEngine.sortTracks(list, spec).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), LibraryTabEngine.sortTracks(list, SortSpec("duration", true)).map { it.id })
    }

    @Test
    fun stageB_trackFeedsFilterFavoritesLosslessHiResMultiDisc() {
        val t1 = sampleTrack(1, "Fav Lossless", ext = "flac", sampleRateHz = 96_000, discNumber = 1)
        val t2 = sampleTrack(2, "Long MP3", durationMs = 420_000L, discNumber = 2)
        val t3 = sampleTrack(3, "Short Track", durationMs = 75_000L, album = "Single")
        val tracks = listOf(t1, t2, t3)
        val personal = mapOf(
            t1.fingerprint to TrackPersonalStateEntity(t1.fingerprint, isFavorite = true, ratingHalfStars = 10, playCount = 5),
            t2.fingerprint to TrackPersonalStateEntity(t2.fingerprint, isFavorite = false, ratingHalfStars = 0, playCount = 0)
        )

        assertEquals(listOf(1L), LibraryTabEngine.filterTracksForTab(LibraryTab.FAVORITES, tracks, personal, emptySet()).map { it.id })
        assertEquals(listOf(1L), LibraryTabEngine.filterTracksForTab(LibraryTab.TOP_RATED, tracks, personal, emptySet()).map { it.id })
        assertEquals(listOf(1L), LibraryTabEngine.filterTracksForTab(LibraryTab.LOSSLESS, tracks, personal, emptySet()).map { it.id })
        assertEquals(listOf(1L), LibraryTabEngine.filterTracksForTab(LibraryTab.HI_RES, tracks, personal, emptySet()).map { it.id })
        assertEquals(listOf(2L), LibraryTabEngine.filterTracksForTab(LibraryTab.LONG_TRACKS, tracks, personal, emptySet()).map { it.id })
        assertEquals(listOf(3L), LibraryTabEngine.filterTracksForTab(LibraryTab.SHORT_TRACKS, tracks, personal, emptySet()).map { it.id })
        assertEquals(listOf(1L, 2L), LibraryTabEngine.filterTracksForTab(LibraryTab.MULTI_DISC, tracks, personal, emptySet()).map { it.id })
        assertEquals(listOf(2L), LibraryTabEngine.filterTracksForTab(LibraryTab.NOTED, tracks, personal, setOf(t2.fingerprint)).map { it.id })
    }

    @Test
    fun stagesBToD_countsAndThemeConfigJsonRoundTrip() {
        assertEquals(8, SongCardStyle.entries.size)
        assertEquals(12, NowPlayingLayout.entries.size)
        assertEquals(14, BackgroundLayerStyle.entries.size)
        assertEquals(8, BlurStyle.entries.size)

        val original = ThemeConfig(
            nowPlayingLayout = NowPlayingLayout.CIRCLE_DIAL,
            backgroundLayer = BackgroundLayerStyle.LIQUID_MESH,
            blurStyle = BlurStyle.CRYSTAL_EDGE,
            songCardConfig = SongCardConfig(
                style = SongCardStyle.WAVEFORM_STRIP,
                artworkSizeDp = 64f,
                showArtwork = true,
                showYear = true,
                showBitrate = true,
                showFavorite = true,
                showDivider = true
            )
        )
        val restored = ThemeConfig.fromJson(original.toJson())
        assertNotNull(restored)
        assertEquals(NowPlayingLayout.CIRCLE_DIAL, restored!!.nowPlayingLayout)
        assertEquals(BackgroundLayerStyle.LIQUID_MESH, restored.backgroundLayer)
        assertEquals(BlurStyle.CRYSTAL_EDGE, restored.blurStyle)
        assertEquals(SongCardStyle.WAVEFORM_STRIP, restored.songCardConfig.style)
        assertEquals(64f, restored.songCardConfig.artworkSizeDp, 0.01f)
        assertTrue(restored.songCardConfig.showYear)
        assertTrue(restored.songCardConfig.showBitrate)
        assertTrue(restored.songCardConfig.showFavorite)
        assertTrue(restored.songCardConfig.showDivider)
    }

    @Test
    fun stageE_ffmpegSupportReportsHonestMatrix() {
        val status = FfmpegDecoderSupport.detect()
        assertFalse(status.isFullyActive)
        assertTrue(status.detail.isNotBlank())
        assertTrue(FfmpegDecoderSupport.isBuiltInFormat("mp3"))
        assertTrue(FfmpegDecoderSupport.isBuiltInFormat("flac"))
        assertTrue(FfmpegDecoderSupport.isBuiltInFormat("opus"))
        assertFalse(FfmpegDecoderSupport.isBuiltInFormat("ape"))
        assertFalse(FfmpegDecoderSupport.isBuiltInFormat("wma"))
    }
}
