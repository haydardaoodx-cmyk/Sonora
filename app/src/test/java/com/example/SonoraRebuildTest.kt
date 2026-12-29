package com.example

import com.example.core.audio.playback.QueueItem
import com.example.core.crash.SonoraCrashHandler
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.FolderFilterMode
import com.example.core.library.data.prefs.NavTab
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.library.data.prefs.SettingsRepository
import com.example.core.library.scanner.MediaStoreScanner
import com.example.core.library.scanner.ScanDiffEngine
import com.example.core.library.scanner.ScannedAudioRecord
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortField
import com.example.core.library.sorting.SortListKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SonoraRebuildTest {

    private fun track(
        id: Long,
        title: String,
        artist: String = "Artist",
        album: String = "Album",
        year: Int? = 2022,
        durationMs: Long = 180_000L,
        addedSec: Long = 100L,
        modifiedMs: Long = 1000L
    ) = TrackEntity(
        id = id,
        contentUri = "content://media/$id",
        mediaStoreId = id,
        displayName = "$title.flac",
        title = title,
        artist = artist,
        albumArtist = artist,
        album = album,
        albumId = id,
        genre = "Jazz",
        composer = "",
        year = year,
        trackNumber = id.toInt(),
        discNumber = 1,
        durationMs = durationMs,
        sizeBytes = 5_000_000L,
        mimeType = "audio/flac",
        formatExtension = "flac",
        bitrateKbps = 900,
        sampleRateHz = 44_100,
        bitDepth = 16,
        folderPath = "Music/$album",
        folderName = album,
        filePath = "/storage/emulated/0/Music/$album/$title.flac",
        dateAddedEpochSec = addedSec,
        lastModifiedMs = modifiedMs,
        fingerprint = "fp_$id",
        normalizedSearchText = "$title $artist $album".lowercase()
    )

    private fun record(
        id: Long,
        folderPath: String,
        durationMs: Long = 200_000L,
        filePath: String = "/storage/emulated/0/$folderPath/song_$id.mp3"
    ) = ScannedAudioRecord(
        contentUri = "content://media/$id",
        mediaStoreId = id,
        displayName = "song_$id.mp3",
        title = "Song $id",
        artist = "Artist",
        albumArtist = "Artist",
        album = "Album",
        albumId = id,
        genre = "",
        composer = "",
        year = 2024,
        trackNumber = 1,
        discNumber = 1,
        durationMs = durationMs,
        sizeBytes = 3_000_000L,
        mimeType = "audio/mpeg",
        formatExtension = "mp3",
        bitrateKbps = 320,
        sampleRateHz = 44_100,
        bitDepth = 16,
        folderPath = folderPath,
        folderName = folderPath.substringAfterLast('/'),
        filePath = filePath,
        dateAddedEpochSec = 100L,
        lastModifiedMs = 1000L,
        fingerprint = "fp_$id",
        isUnreadable = false
    )

    @Test
    fun `sanitizeArtistName never shows raw numbers or placeholders`() {
        assertEquals("Unknown artist", MediaStoreScanner.sanitizeArtistName("123456"))
        assertEquals("Unknown artist", MediaStoreScanner.sanitizeArtistName("000"))
        assertEquals("Unknown artist", MediaStoreScanner.sanitizeArtistName("<unknown>"))
        assertEquals("Unknown artist", MediaStoreScanner.sanitizeArtistName("   "))
        assertEquals("Fairuz", MediaStoreScanner.sanitizeArtistName("Fairuz"))
    }

    @Test
    fun `theme mode only exposes System Light Dark and round-trips JSON`() {
        assertEquals(listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK), ThemeMode.entries)
        val cfg = ThemeConfig(themeMode = ThemeMode.DARK, particlesEnabled = false)
        val restored = ThemeConfig.fromJson(cfg.toJson())
        assertEquals(ThemeMode.DARK, restored.themeMode)
        assertEquals(false, restored.particlesEnabled)
    }

    @Test
    fun `nav tabs enforce minimum 2 visible and preserve custom order`() {
        val parsed = NavTab.parseOrder("PLAYLISTS,SONGS,INVALID")
        assertEquals(NavTab.PLAYLISTS, parsed[0])
        assertEquals(NavTab.SONGS, parsed[1])
        assertEquals(NavTab.entries.size, parsed.size)

        val tooFew = NavTab.normalizeVisible(setOf(NavTab.HOME.id))
        assertTrue(tooFew.size >= 2)

        val valid = NavTab.normalizeVisible(setOf(NavTab.HOME.id, NavTab.LIKED.id))
        assertEquals(setOf(NavTab.HOME.id, NavTab.LIKED.id), valid)
    }

    @Test
    fun `per-list sort map encodes and decodes independently`() {
        val map = mapOf(
            SortListKeys.SONGS to ListSortOption(SortField.ARTIST_YEAR, false),
            SortListKeys.QUEUE to ListSortOption(SortField.CUSTOM, true),
            SortListKeys.LIKED to ListSortOption(SortField.DURATION, false)
        )
        val encoded = SettingsRepository.encodeSortMap(map)
        val decoded = SettingsRepository.decodeSortMap(encoded)
        assertEquals(map, decoded)
    }

    @Test
    fun `sorter handles all 8 fields asc and desc plus custom queue order`() {
        val a = track(1, "Charlie", artist = "Zara", album = "B", year = 2020, durationMs = 300_000L, addedSec = 10L, modifiedMs = 300L)
        val b = track(2, "Alpha", artist = "Mina", album = "C", year = 2024, durationMs = 100_000L, addedSec = 30L, modifiedMs = 100L)
        val c = track(3, "Bravo", artist = "Mina", album = "A", year = 2018, durationMs = 200_000L, addedSec = 20L, modifiedMs = 200L)
        val list = listOf(a, b, c)

        assertEquals(listOf(2L, 3L, 1L), SonoraSorter.sortTracks(list, ListSortOption(SortField.TITLE, true)).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), SonoraSorter.sortTracks(list, ListSortOption(SortField.TITLE, false)).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), SonoraSorter.sortTracks(list, ListSortOption(SortField.ALBUM, true)).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), SonoraSorter.sortTracks(list, ListSortOption(SortField.YEAR, true)).map { it.id })
        assertEquals(listOf(3L, 2L, 1L), SonoraSorter.sortTracks(list, ListSortOption(SortField.ARTIST_YEAR, true)).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), SonoraSorter.sortTracks(list, ListSortOption(SortField.DURATION, true)).map { it.id })
        assertEquals(listOf(2L, 3L, 1L), SonoraSorter.sortTracks(list, ListSortOption(SortField.DATE_ADDED, false)).map { it.id })
        assertEquals(listOf(1L, 3L, 2L), SonoraSorter.sortTracks(list, ListSortOption(SortField.DATE_MODIFIED, false)).map { it.id })
        assertEquals(listOf(1L, 2L, 3L), SonoraSorter.sortTracks(list, ListSortOption(SortField.CUSTOM, true)).map { it.id })

        val qItems = list.map { QueueItem.fromTrack(it) }
        assertEquals(listOf(2L, 3L, 1L), SonoraSorter.sortQueueItems(qItems, ListSortOption(SortField.DURATION, true)).map { it.trackId })
        assertEquals(listOf(1L, 2L, 3L), SonoraSorter.sortQueueItems(qItems, ListSortOption(SortField.CUSTOM, true)).map { it.trackId })
    }

    @Test
    fun `scan diff honors selected folders mode and all device mode and hides recordings`() {
        val music = record(1, "Music/Rock")
        val jazz = record(2, "Music/Jazz")
        val voice = record(3, "Recordings/VoiceNotes", filePath = "/storage/emulated/0/Recordings/VoiceNotes/call_1.mp3")
        val shortClip = record(4, "Music/Rock", durationMs = 4_000L)

        val selectedOnly = ScanDiffEngine.computeDiff(
            existing = emptyList(),
            scannedRecords = listOf(music, jazz, voice, shortClip),
            settings = ScanSettings(
                musicSourceMode = com.example.core.library.data.prefs.MusicSourceMode.SELECTED_FOLDERS,
                folderMode = FolderFilterMode.INCLUSIVE,
                selectedFolders = setOf("Music/Rock"),
                hideRecordings = true,
                hideShortClips = true,
                minDurationSeconds = 15
            ),
            noMediaFolders = emptySet(),
            startedAtMs = 0L,
            finishedAtMs = 1L
        )
        assertEquals(listOf(1L), selectedOnly.tracksToInsert.map { it.mediaStoreId })

        val allDevice = ScanDiffEngine.computeDiff(
            existing = emptyList(),
            scannedRecords = listOf(music, jazz, voice),
            settings = ScanSettings(
                musicSourceMode = com.example.core.library.data.prefs.MusicSourceMode.ALL_DEVICE_MUSIC,
                folderMode = FolderFilterMode.EXCLUSIVE,
                selectedFolders = setOf("Music/Jazz"),
                hideRecordings = true
            ),
            noMediaFolders = emptySet(),
            startedAtMs = 0L,
            finishedAtMs = 1L
        )
        assertEquals(listOf(1L, 2L), allDevice.tracksToInsert.map { it.mediaStoreId })
    }

    @Test
    fun `crash handler persists reads and clears stack trace`() {
        val ctx = RuntimeEnvironment.getApplication()
        SonoraCrashHandler.clearPendingCrashLog(ctx)
        assertNull(SonoraCrashHandler.readPendingCrashLog(ctx))

        val ex = IllegalStateException("Test crashboom")
        val report = SonoraCrashHandler.formatCrashReport(Thread.currentThread().name, ex)
        assertTrue(report.contains("IllegalStateException"))
        assertTrue(report.contains("Test crashboom"))

        val file = java.io.File(ctx.filesDir, "last_crash.txt")
        file.writeText(report)
        val read = SonoraCrashHandler.readPendingCrashLog(ctx)
        assertNotNull(read)
        assertTrue(read!!.contains("Test crashboom"))

        SonoraCrashHandler.clearPendingCrashLog(ctx)
        assertNull(SonoraCrashHandler.readPendingCrashLog(ctx))
    }
}
