package com.example

import com.example.core.library.data.db.ScanChangeType
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.library.scanner.AudioFingerprint
import com.example.core.library.scanner.ScanDiffEngine
import com.example.core.library.scanner.ScannedAudioRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScanDiffEngineTest {

    private fun sampleRecord(
        id: Long = 1L,
        uri: String = "content://media/external/audio/media/$id",
        title: String = "Midnight Oud",
        folderPath: String = "Music/Arabic",
        durationMs: Long = 210_000L,
        sizeBytes: Long = 4_200_000L,
        lastModifiedMs: Long = 1_000L,
        fingerprint: String = AudioFingerprint.compute(sizeBytes, durationMs, title, "Fairuz"),
        isUnreadable: Boolean = false
    ) = ScannedAudioRecord(
        contentUri = uri,
        mediaStoreId = id,
        displayName = "$title.flac",
        title = title,
        artist = "Fairuz",
        albumArtist = "Fairuz",
        album = "Classics",
        albumId = 10L,
        genre = "World",
        composer = "Rahbani",
        year = 2020,
        trackNumber = 1,
        discNumber = 1,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        mimeType = "audio/flac",
        formatExtension = "flac",
        bitrateKbps = 920,
        sampleRateHz = 44100,
        bitDepth = 16,
        folderPath = folderPath,
        folderName = folderPath.substringAfterLast('/'),
        filePath = "/storage/emulated/0/$folderPath/$title.flac",
        dateAddedEpochSec = 100L,
        lastModifiedMs = lastModifiedMs,
        fingerprint = fingerprint,
        isUnreadable = isUnreadable
    )

    @Test
    fun `detects moved file by fingerprint and preserves row id`() {
        val fp = AudioFingerprint.compute(4_200_000L, 210_000L, "Midnight Oud", "Fairuz")
        val existing = listOf(
            TrackEntity(
                id = 77L,
                contentUri = "content://media/external/audio/media/1",
                mediaStoreId = 1L,
                displayName = "Midnight Oud.flac",
                title = "Midnight Oud",
                artist = "Fairuz",
                albumArtist = "Fairuz",
                album = "Classics",
                albumId = 10L,
                genre = "World",
                composer = "Rahbani",
                year = 2020,
                trackNumber = 1,
                discNumber = 1,
                durationMs = 210_000L,
                sizeBytes = 4_200_000L,
                mimeType = "audio/flac",
                formatExtension = "flac",
                bitrateKbps = 920,
                sampleRateHz = 44100,
                bitDepth = 16,
                folderPath = "Music/Old",
                folderName = "Old",
                filePath = "/storage/emulated/0/Music/Old/Midnight Oud.flac",
                dateAddedEpochSec = 100L,
                lastModifiedMs = 1_000L,
                fingerprint = fp,
                normalizedSearchText = "midnight oud fairuz classics"
            )
        )

        val moved = sampleRecord(
            id = 99L,
            uri = "content://media/external/audio/media/99",
            folderPath = "Music/Favorites",
            fingerprint = fp
        )

        val diff = ScanDiffEngine.computeDiff(
            existing = existing,
            scannedRecords = listOf(moved),
            settings = ScanSettings(),
            noMediaFolders = emptySet(),
            startedAtMs = 10L,
            finishedAtMs = 20L
        )

        assertEquals(0, diff.tracksToInsert.size)
        assertEquals(1, diff.tracksToUpdate.size)
        assertEquals(77L, diff.tracksToUpdate.first().id)
        assertEquals(0, diff.missingTrackIds.size)
        assertEquals(1, diff.report.movedCount)
        assertTrue(diff.reportItems.any { it.changeType == ScanChangeType.MOVED.value })
    }

    @Test
    fun `respects nomedia and duration thresholds`() {
        val shortClip = sampleRecord(id = 1L, durationMs = 4_000L)
        val noMediaTrack = sampleRecord(id = 2L, folderPath = "Music/Hidden/Sub")
        val valid = sampleRecord(id = 3L, folderPath = "Music/Lossless")

        val diff = ScanDiffEngine.computeDiff(
            existing = emptyList(),
            scannedRecords = listOf(shortClip, noMediaTrack, valid),
            settings = ScanSettings(respectNoMedia = true, minDurationSeconds = 15),
            noMediaFolders = setOf("Music/Hidden"),
            startedAtMs = 0L,
            finishedAtMs = 10L
        )

        assertEquals(1, diff.tracksToInsert.size)
        assertEquals(3L, diff.tracksToInsert.first().mediaStoreId)
        assertEquals(1, diff.report.skippedThresholdCount)
        assertEquals(1, diff.report.skippedNoMediaCount)
    }

    @Test
    fun `marks vanished tracks missing and logs unreadable files`() {
        val old = TrackEntity(
            id = 5L,
            contentUri = "content://media/external/audio/media/5",
            mediaStoreId = 5L,
            displayName = "Gone.mp3",
            title = "Gone",
            artist = "Artist",
            albumArtist = "",
            album = "",
            albumId = null,
            genre = "",
            composer = "",
            year = null,
            trackNumber = null,
            discNumber = null,
            durationMs = 180_000L,
            sizeBytes = 3_000_000L,
            mimeType = "audio/mpeg",
            formatExtension = "mp3",
            bitrateKbps = 320,
            sampleRateHz = 44100,
            bitDepth = null,
            folderPath = "Music",
            folderName = "Music",
            filePath = "/Music/Gone.mp3",
            dateAddedEpochSec = 1L,
            lastModifiedMs = 1L,
            fingerprint = "abc123",
            normalizedSearchText = "gone artist"
        )
        val unreadable = sampleRecord(id = 6L, title = "Corrupt", isUnreadable = true)

        val diff = ScanDiffEngine.computeDiff(
            existing = listOf(old),
            scannedRecords = listOf(unreadable),
            settings = ScanSettings(),
            noMediaFolders = emptySet(),
            startedAtMs = 10L,
            finishedAtMs = 20L
        )

        assertEquals(listOf(5L), diff.missingTrackIds)
        assertEquals(1, diff.report.missingCount)
        assertEquals(1, diff.report.unreadableCount)
    }
}
