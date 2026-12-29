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

        // ALL_DEVICE_MUSIC with EXCLUDE still allows non-excluded folders
        val allExclude = ScanSettings(
            musicSourceMode = MusicSourceMode.ALL_DEVICE_MUSIC,
            folderMode = FolderFilterMode.EXCLUSIVE,
            selectedFolders = setOf("Music/VoiceNotes")
        )
        assertTrue(allExclude.isFolderPathAllowed("Music/Rock"))
        assertFalse(allExclude.isFolderPathAllowed("Music/VoiceNotes"))
    }
}
