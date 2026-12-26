package com.example

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.audio.playback.QueueItem
import com.example.core.library.data.db.PlaybackSnapshotEntity
import com.example.core.library.data.db.SonoraDatabase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SonoraQueueRobolectricTest {

    private lateinit var db: SonoraDatabase

    @Before
    fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            SonoraDatabase::class.java
        ).allowMainThreadQueries().build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun queueAndSnapshot_roundTripPreservesOrderAndCursor() = runTest {
        val items = listOf(
            QueueItem(
                instanceId = 10L,
                trackId = 1L,
                contentUri = "content://media/external/audio/media/1",
                fingerprint = "fp1",
                title = "Intro",
                artist = "Fairuz",
                album = "Live",
                albumId = 100L,
                filePath = "/Music/Intro.flac",
                formatExtension = "flac",
                durationMs = 120_000L,
                sampleRateHz = 96000,
                bitrateKbps = 2400
            ),
            QueueItem(
                instanceId = 11L,
                trackId = 2L,
                contentUri = "content://media/external/audio/media/2",
                fingerprint = "fp2",
                title = "Nocturne",
                artist = "Chopin",
                album = "Piano",
                albumId = 101L,
                filePath = "/Music/Nocturne.flac",
                formatExtension = "flac",
                durationMs = 240_000L,
                sampleRateHz = 44100,
                bitrateKbps = 900
            )
        )

        db.queueDao().replaceQueue(items.mapIndexed { idx, item -> item.toEntity(idx) })
        db.queueDao().saveSnapshot(
            PlaybackSnapshotEntity(
                id = 1,
                currentQueueIndex = 1,
                positionMs = 45_250L,
                shuffleMode = "smart",
                repeatMode = "all"
            )
        )

        val restored = db.queueDao().getQueueSnapshot().map { QueueItem.fromEntity(it) }
        val snap = db.queueDao().getSnapshot()

        assertEquals(2, restored.size)
        assertEquals("Intro", restored[0].title)
        assertEquals("Nocturne", restored[1].title)
        assertNotNull(snap)
        assertEquals(1, snap!!.currentQueueIndex)
        assertEquals(45_250L, snap.positionMs)
        assertEquals("smart", snap.shuffleMode)
        assertEquals("all", snap.repeatMode)
    }

    @Test
    fun replaceQueue_clearsPreviousEntries() = runTest {
        val q1 = QueueItem(1L, 1L, "content://1", "fp1", "A", "Art", "Alb", null, "/a.mp3", "mp3", 1000L, null, null)
        val q2 = QueueItem(2L, 2L, "content://2", "fp2", "B", "Art", "Alb", null, "/b.mp3", "mp3", 2000L, null, null)

        db.queueDao().replaceQueue(listOf(q1.toEntity(0), q2.toEntity(1)))
        assertEquals(2, db.queueDao().getQueueSnapshot().size)

        db.queueDao().replaceQueue(listOf(q2.toEntity(0)))
        val after = db.queueDao().getQueueSnapshot()
        assertEquals(1, after.size)
        assertEquals("B", after[0].title)
    }
}
