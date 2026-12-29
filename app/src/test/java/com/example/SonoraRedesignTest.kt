package com.example

import androidx.compose.ui.graphics.Color
import com.example.core.designsystem.AlbumArtGestureAction
import com.example.core.designsystem.BackgroundStyleId
import com.example.core.designsystem.GestureConfig
import com.example.core.designsystem.ProgressBarStyleId
import com.example.core.designsystem.SonoraColorEngine
import com.example.core.designsystem.ThemeConfig
import com.example.core.library.data.prefs.FolderFilterMode
import com.example.core.library.data.prefs.MusicSourceMode
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.library.scanner.AudioFingerprint
import com.example.core.library.scanner.ScanDiffEngine
import com.example.core.library.scanner.ScannedAudioRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class SonoraRedesignTest {

    @Test
    fun `oklab roundtrip preserves srgb color`() {
        val samples = listOf(
            Color(0xFF009688),
            Color(0xFFFFEB3B),
            Color(0xFF1A237E),
            Color(0xFFE91E63),
            Color(0xFF76FF03)
        )
        for (color in samples) {
            val lab = SonoraColorEngine.colorToOklab(color)
            val back = SonoraColorEngine.oklabToColor(lab[0], lab[1], lab[2], color.alpha)
            assertTrue("R mismatch for $color", abs(color.red - back.red) < 0.02f)
            assertTrue("G mismatch for $color", abs(color.green - back.green) < 0.02f)
            assertTrue("B mismatch for $color", abs(color.blue - back.blue) < 0.02f)
        }
    }

    @Test
    fun `header and now playing text meet WCAG 4_5 contrast for extreme accents`() {
        val extremeAccents = listOf(
            Color(0xFFFFEB3B), // bright yellow
            Color(0xFFCCFF00), // electric lime
            Color(0xFF00E5FF), // bright cyan
            Color(0xFF0D1B4C), // dark navy
            Color(0xFFD50000), // deep red
            Color(0xFF7B1FA2)  // violet
        )
        for (accent in extremeAccents) {
            for (isDark in listOf(false, true)) {
                val bg = SonoraColorEngine.mainFlatBackground(accent, isDark)
                val glow = SonoraColorEngine.headerGlowColor(accent, isDark)
                val title = SonoraColorEngine.headerTitleColor(accent, bg, glow, isDark)
                assertTrue(
                    "Header title vs bg < 4.5 for $accent isDark=$isDark",
                    SonoraColorEngine.contrastRatio(title, bg) >= 4.5f
                )
                assertTrue(
                    "Header title vs glow < 4.5 for $accent isDark=$isDark",
                    SonoraColorEngine.contrastRatio(title, glow) >= 4.5f
                )
                val npText = SonoraColorEngine.nowPlayingTextColor(accent, bg, isDark)
                assertTrue(
                    "NP text vs bg < 4.5 for $accent isDark=$isDark",
                    SonoraColorEngine.contrastRatio(npText, bg) >= 4.5f
                )
            }
        }
    }

    @Test
    fun `isGrayscale detects neutral grays and accepts vivid colors`() {
        assertTrue(SonoraColorEngine.isGrayscale(Color(0xFF000000)))
        assertTrue(SonoraColorEngine.isGrayscale(Color(0xFF888888)))
        assertTrue(SonoraColorEngine.isGrayscale(Color(0xFFFFFFFF)))
        assertFalse(SonoraColorEngine.isGrayscale(Color(0xFF00BFA5)))
        assertFalse(SonoraColorEngine.isGrayscale(Color(0xFFFF5722)))
    }

    @Test
    fun `background styles have 13 entries and map legacy ids cleanly`() {
        assertEquals(13, BackgroundStyleId.entries.size)
        assertEquals(BackgroundStyleId.ARTWORK_GLOW, BackgroundStyleId.fromId("default"))
        assertEquals(BackgroundStyleId.FLUID_MESH, BackgroundStyleId.fromId("mesh_gradient"))
        assertEquals(BackgroundStyleId.BLURRED_ARTWORK, BackgroundStyleId.fromId("blurred_art"))
        assertEquals(BackgroundStyleId.LIQUID_ARTWORK, BackgroundStyleId.fromId("ink_swirl"))
        assertEquals(BackgroundStyleId.BOKEH_LIGHTS, BackgroundStyleId.fromId("bokeh"))
        assertEquals(BackgroundStyleId.PARTICLE_DUST, BackgroundStyleId.fromId("constellation"))
        assertEquals(BackgroundStyleId.AUDIO_WAVES, BackgroundStyleId.fromId("spectrum_rings"))
        assertEquals(BackgroundStyleId.GRAIN_GRADIENT, BackgroundStyleId.fromId("synthwave_horizon"))
    }

    @Test
    fun `progress bars and gestures expose full sets and persist in ThemeConfig`() {
        assertTrue(ProgressBarStyleId.entries.size >= 12)
        assertEquals(13, AlbumArtGestureAction.entries.size)

        val custom = ThemeConfig(
            backgroundStyle = BackgroundStyleId.TILT_PARALLAX,
            progressBarStyle = ProgressBarStyleId.EQUALIZER_BARS,
            gestures = GestureConfig(
                singleTap = AlbumArtGestureAction.LYRICS,
                doubleTap = AlbumArtGestureAction.AB_REPEAT,
                longPress = AlbumArtGestureAction.FULLSCREEN_ARTWORK
            )
        )
        val restored = ThemeConfig.fromJson(custom.toJson())
        assertEquals(BackgroundStyleId.TILT_PARALLAX, restored.backgroundStyle)
        assertEquals(ProgressBarStyleId.EQUALIZER_BARS, restored.progressBarStyle)
        assertEquals(AlbumArtGestureAction.LYRICS, restored.gestures.singleTap)
        assertEquals(AlbumArtGestureAction.AB_REPEAT, restored.gestures.doubleTap)
        assertEquals(AlbumArtGestureAction.FULLSCREEN_ARTWORK, restored.gestures.longPress)
    }

    @Test
    fun `selected folders mode with zero folders never falls back to scanning all`() {
        val rec = ScannedAudioRecord(
            contentUri = "content://media/external/audio/media/42",
            mediaStoreId = 42L,
            displayName = "Track.mp3",
            title = "Track",
            artist = "Artist",
            albumArtist = "Artist",
            album = "Album",
            albumId = 1L,
            genre = "Pop",
            composer = "",
            year = 2024,
            trackNumber = 1,
            discNumber = 1,
            durationMs = 180_000L,
            sizeBytes = 4_000_000L,
            mimeType = "audio/mpeg",
            formatExtension = "mp3",
            bitrateKbps = 320,
            sampleRateHz = 44100,
            bitDepth = 16,
            folderPath = "Music/Rock",
            folderName = "Rock",
            filePath = "/storage/emulated/0/Music/Rock/Track.mp3",
            dateAddedEpochSec = 100L,
            lastModifiedMs = 1_000L,
            fingerprint = AudioFingerprint.compute(4_000_000L, 180_000L, "Track", "Artist"),
            isUnreadable = false
        )

        val emptySelected = ScanSettings(
            musicSourceMode = MusicSourceMode.SELECTED_FOLDERS,
            selectedFolders = emptySet()
        )
        assertFalse(emptySelected.isFolderPathAllowed("Music/Rock"))
        val emptyDiff = ScanDiffEngine.computeDiff(
            existing = emptyList(),
            scannedRecords = listOf(rec),
            settings = emptySelected,
            noMediaFolders = emptySet(),
            startedAtMs = 0L,
            finishedAtMs = 10L
        )
        assertEquals(0, emptyDiff.tracksToInsert.size)
        assertEquals(1, emptyDiff.report.skippedThresholdCount)

        // Ticking Music/Rock allows it; unticking removes it again
        val ticked = emptySelected.copy(selectedFolders = setOf("Music/Rock"))
        assertTrue(ticked.isFolderPathAllowed("Music/Rock"))
        assertFalse(ticked.isFolderPathAllowed("Music/Jazz"))
        val tickedDiff = ScanDiffEngine.computeDiff(
            existing = emptyList(),
            scannedRecords = listOf(rec),
            settings = ticked,
            noMediaFolders = emptySet(),
            startedAtMs = 0L,
            finishedAtMs = 10L
        )
        assertEquals(1, tickedDiff.tracksToInsert.size)

        // ALL_DEVICE_MUSIC scans everything unconditionally (no include/exclude folders)
        val allMode = ScanSettings(
            musicSourceMode = MusicSourceMode.ALL_DEVICE_MUSIC,
            folderMode = FolderFilterMode.EXCLUSIVE,
            selectedFolders = setOf("Music/VoiceNotes")
        )
        assertTrue(allMode.isFolderPathAllowed("Music/Rock"))
        assertTrue(allMode.isFolderPathAllowed("Music/VoiceNotes"))
        assertTrue(allMode.isFolderPathAllowed("/storage/emulated/0/Music/VoiceNotes"))
    }

    @Test
    fun `canonical path matching handles storage prefixes slashes case and subfolders`() {
        assertEquals(
            "music/songradar",
            ScanSettings.canonicalRelativePath("/storage/emulated/0/Music/SongRadar/")
        )
        assertEquals(
            "music/songradar",
            ScanSettings.canonicalRelativePath("/sdcard/music/songradar")
        )
        assertEquals(
            "music/songradar",
            ScanSettings.canonicalRelativePath("Music\\SongRadar\\")
        )
        assertEquals(
            "Music/SongRadar",
            ScanSettings.displayRelativePath("/storage/emulated/0/Music/SongRadar/")
        )

        val selectedAbs = ScanSettings(
            musicSourceMode = MusicSourceMode.SELECTED_FOLDERS,
            selectedFolders = setOf("/storage/emulated/0/Music/SongRadar/")
        )
        assertTrue(selectedAbs.isFolderPathAllowed("Music/SongRadar"))
        assertTrue(selectedAbs.isFolderPathAllowed("/sdcard/music/songradar/Albums/2025"))
        assertFalse(selectedAbs.isFolderPathAllowed("Music/SongRadarExtra"))
        assertFalse(selectedAbs.isFolderPathAllowed("Download"))

        // Never falls back to stale includedFolders when selectedFolders is empty
        val staleIncluded = ScanSettings(
            musicSourceMode = MusicSourceMode.SELECTED_FOLDERS,
            selectedFolders = emptySet(),
            includedFolders = setOf("Music/OldFolder")
        )
        assertFalse(staleIncluded.isFolderPathAllowed("Music/OldFolder"))
    }

    @Test
    fun `lyrics loader auto-loads case-insensitive same-folder lrc file`() {
        val tempDir = kotlin.io.path.createTempDirectory("sonora_lrc_test_").toFile()
        try {
            val audioFile = java.io.File(tempDir, "MySong.mp3").apply { writeText("fake") }
            java.io.File(tempDir, "mysong.LRC").writeText("[00:01.00]Hello world\n[00:04.00]Second line")

            val result = com.example.core.companion.LyricsLoader.findSidecarOnDisk(
                filePath = audioFile.absolutePath,
                title = "Other Title",
                baseNames = listOf("MySong", "Other Title")
            )
            assertTrue("Expected same-folder .LRC to be loaded", result != null)
            assertTrue(com.example.core.companion.LyricsLoader.hasSyncedTimestamps(result!!.content))
            assertTrue(result.content.contains("Hello world"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `artwork cache key and staleness match songId modified time and sizeBytes`() {
        val entry = com.example.core.library.data.db.TrackArtCacheEntity(
            trackId = 42L,
            lastModifiedMs = 123456L,
            sizeBytes = 987654L,
            hasArt = true,
            thumbPath = "/tmp/t.webp",
            coverPath = "/tmp/c.webp",
            dominantArgb = 0xFF224488.toInt(),
            vibrantArgb = 0xFF3366CC.toInt()
        )
        assertTrue(entry.matchesFile(123456L, 987654L))
        assertFalse(entry.matchesFile(123457L, 987654L))
        assertFalse(entry.matchesFile(123456L, 987655L))
        assertEquals("42_123456_987654", entry.cacheKeySuffix())

        val keyA = com.example.core.ui.SonoraArtKey(
            contentUri = "content://a",
            filePath = "/a.mp3",
            albumId = 1L,
            songId = 42L,
            lastModifiedMs = 123456L,
            sizeBytes = 987654L
        )
        val keyB = keyA.copy(sizeBytes = 987655L)
        assertTrue(keyA.stableKey != keyB.stableKey)
    }

    @Test
    fun `artwork cache worker orders priority tracks ahead of library`() {
        fun fakeTrack(id: Long) = com.example.core.library.data.db.TrackEntity(
            id = id,
            contentUri = "content://$id",
            mediaStoreId = id,
            displayName = "T$id",
            title = "T$id",
            artist = "A",
            albumArtist = "A",
            album = "Al",
            albumId = 1L,
            genre = "",
            composer = "",
            year = 2024,
            trackNumber = null,
            discNumber = null,
            durationMs = 1000L,
            sizeBytes = 1000L,
            mimeType = "audio/mpeg",
            formatExtension = "mp3",
            bitrateKbps = 320,
            sampleRateHz = 44100,
            bitDepth = 16,
            folderPath = "Music",
            folderName = "Music",
            filePath = "/Music/T$id.mp3",
            dateAddedEpochSec = 1L,
            lastModifiedMs = 1L,
            fingerprint = "fp_$id",
            normalizedSearchText = "t$id"
        )

        val ordered = com.example.core.library.scanner.ArtworkCacheWorker.orderTracksByPriority(
            tracks = listOf(fakeTrack(1), fakeTrack(2), fakeTrack(3), fakeTrack(4)),
            priorityIds = listOf(3L, 1L, 999L)
        )
        assertEquals(listOf(3L, 1L, 2L, 4L), ordered.map { it.id })
    }

    @Test
    fun `now playing title and metadata colors maintain at least 4_5 contrast in light and dark modes`() {
        val accents = listOf(
            androidx.compose.ui.graphics.Color(0xFF3366FF),
            androidx.compose.ui.graphics.Color(0xFFFF8800),
            androidx.compose.ui.graphics.Color(0xFF1DB954),
            androidx.compose.ui.graphics.Color(0xFFE91E63)
        )
        for (accent in accents) {
            val darkBg = com.example.core.designsystem.SonoraColorEngine.toneColor(accent, tone = 9f, chromaScale = 0.36f)
            val darkTitle = com.example.core.designsystem.SonoraColorEngine.nowPlayingTextColor(accent, darkBg, isDark = true)
            val darkMuted = com.example.core.designsystem.SonoraColorEngine.nowPlayingMutedTextColor(accent, darkBg, isDark = true)
            assertTrue(com.example.core.designsystem.SonoraColorEngine.contrastRatio(darkTitle, darkBg) >= 4.5f)
            assertTrue(com.example.core.designsystem.SonoraColorEngine.contrastRatio(darkMuted, darkBg) >= 4.5f)

            val lightBg = com.example.core.designsystem.SonoraColorEngine.toneColor(accent, tone = 89f, chromaScale = 0.32f)
            val lightTitle = com.example.core.designsystem.SonoraColorEngine.nowPlayingTextColor(accent, lightBg, isDark = false)
            val lightMuted = com.example.core.designsystem.SonoraColorEngine.nowPlayingMutedTextColor(accent, lightBg, isDark = false)
            assertTrue(com.example.core.designsystem.SonoraColorEngine.contrastRatio(lightTitle, lightBg) >= 4.5f)
            assertTrue(com.example.core.designsystem.SonoraColorEngine.contrastRatio(lightMuted, lightBg) >= 4.5f)
        }
    }
}
