package com.example

import com.example.core.audio.playback.QueueItem
import com.example.core.audio.playback.QueueOperations
import com.example.core.audio.playback.SonoraRepeatMode
import com.example.core.audio.playback.SonoraShuffleMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class QueueOperationsTest {

    private fun item(
        id: Long,
        artist: String = "Artist $id",
        album: String = "Album $id"
    ) = QueueItem(
        instanceId = id,
        trackId = id,
        contentUri = "content://media/external/audio/media/$id",
        fingerprint = "fp_$id",
        title = "Track $id",
        artist = artist,
        album = album,
        albumId = id,
        filePath = "/Music/$id.flac",
        formatExtension = "flac",
        durationMs = 180_000L,
        sampleRateHz = 44100,
        bitrateKbps = 900
    )

    @Test
    fun playNext_insertsImmediatelyAfterCurrentIndex() {
        val queue = listOf(item(1), item(2), item(3))
        val res = QueueOperations.playNext(queue, currentIndex = 0, newItem = item(99))
        assertEquals(listOf(1L, 99L, 2L, 3L), res.items.map { it.instanceId })
        assertEquals(0, res.currentIndex)
        assertNotNull(res.undoSnapshot)
    }

    @Test
    fun playNext_onEmptyQueue_startsAtZero() {
        val res = QueueOperations.playNext(emptyList(), currentIndex = 0, newItem = item(42))
        assertEquals(listOf(42L), res.items.map { it.instanceId })
        assertEquals(0, res.currentIndex)
    }

    @Test
    fun addToQueue_appendsToEndAndKeepsCurrentIndex() {
        val queue = listOf(item(1), item(2))
        val res = QueueOperations.addToQueue(queue, currentIndex = 1, newItem = item(3))
        assertEquals(listOf(1L, 2L, 3L), res.items.map { it.instanceId })
        assertEquals(1, res.currentIndex)
        assertNotNull(res.undoSnapshot)
    }

    @Test
    fun moveItem_forwardBackwardAndActiveTrack_tracksCurrentIndex() {
        val queue = listOf(item(1), item(2), item(3), item(4))

        // Move active item (1 -> 3)
        val movedActive = QueueOperations.moveItem(queue, currentIndex = 1, fromIndex = 1, toIndex = 3)
        assertEquals(listOf(1L, 3L, 4L, 2L), movedActive.items.map { it.instanceId })
        assertEquals(3, movedActive.currentIndex)

        // Move item from before current to after current (0 -> 2), current=1 shifts down to 0
        val movedBefore = QueueOperations.moveItem(queue, currentIndex = 1, fromIndex = 0, toIndex = 2)
        assertEquals(listOf(2L, 3L, 1L, 4L), movedBefore.items.map { it.instanceId })
        assertEquals(0, movedBefore.currentIndex)

        // Move item from after current to before current (3 -> 0), current=1 shifts up to 2
        val movedAfter = QueueOperations.moveItem(queue, currentIndex = 1, fromIndex = 3, toIndex = 0)
        assertEquals(listOf(4L, 1L, 2L, 3L), movedAfter.items.map { it.instanceId })
        assertEquals(2, movedAfter.currentIndex)

        // Invalid/no-op move returns null undo snapshot
        val noop = QueueOperations.moveItem(queue, currentIndex = 1, fromIndex = 1, toIndex = 1)
        assertNull(noop.undoSnapshot)
    }

    @Test
    fun removeAt_updatesCurrentIndexAndSupportsUndo() {
        val queue = listOf(item(1), item(2), item(3))

        val removedBefore = QueueOperations.removeAt(queue, currentIndex = 2, removeIndex = 0)
        assertEquals(listOf(2L, 3L), removedBefore.items.map { it.instanceId })
        assertEquals(1, removedBefore.currentIndex)
        assertEquals(queue, removedBefore.undoSnapshot?.items)
        assertEquals(2, removedBefore.undoSnapshot?.currentIndex)

        val removedLastActive = QueueOperations.removeAt(queue, currentIndex = 2, removeIndex = 2)
        assertEquals(listOf(1L, 2L), removedLastActive.items.map { it.instanceId })
        assertEquals(1, removedLastActive.currentIndex)
    }

    @Test
    fun buildSmartShuffleOrder_pinsCurrentAndSpreadsSameArtist() {
        val queue = listOf(
            item(1, artist = "A", album = "X"),
            item(2, artist = "A", album = "X"),
            item(3, artist = "A", album = "Y"),
            item(4, artist = "B", album = "Z"),
            item(5, artist = "C", album = "W"),
            item(6, artist = "B", album = "Z")
        )
        val shuffled = QueueOperations.buildSmartShuffleOrder(queue, currentIndex = 0, random = Random(42))
        assertEquals(queue.size, shuffled.size)
        assertEquals(1L, shuffled.first().instanceId)

        // Count consecutive identical artists; smart shuffle should avoid clustering them
        val consecutiveSameArtist = shuffled.zipWithNext().count { (a, b) ->
            a.artist.equals(b.artist, ignoreCase = true)
        }
        assertTrue("Expected zero consecutive same-artist tracks, got $consecutiveSameArtist", consecutiveSameArtist == 0)
    }

    @Test
    fun shuffleAndRepeatModes_cycleAndParseCorrectly() {
        assertEquals(SonoraShuffleMode.RANDOM, SonoraShuffleMode.OFF.next())
        assertEquals(SonoraShuffleMode.SMART, SonoraShuffleMode.RANDOM.next())
        assertEquals(SonoraShuffleMode.OFF, SonoraShuffleMode.SMART.next())
        assertEquals(SonoraShuffleMode.SMART, SonoraShuffleMode.fromId("smart"))
        assertEquals(SonoraShuffleMode.OFF, SonoraShuffleMode.fromId("unknown"))

        assertEquals(SonoraRepeatMode.ALL, SonoraRepeatMode.OFF.next())
        assertEquals(SonoraRepeatMode.ONE, SonoraRepeatMode.ALL.next())
        assertEquals(SonoraRepeatMode.REPEAT_N, SonoraRepeatMode.ONE.next())
        assertEquals(SonoraRepeatMode.STOP_AFTER_TRACK, SonoraRepeatMode.REPEAT_N.next())
        assertEquals(SonoraRepeatMode.STOP_AFTER_QUEUE, SonoraRepeatMode.STOP_AFTER_TRACK.next())
        assertEquals(SonoraRepeatMode.OFF, SonoraRepeatMode.STOP_AFTER_QUEUE.next())
        assertEquals(SonoraRepeatMode.ONE, SonoraRepeatMode.fromId("one"))
        assertEquals(SonoraRepeatMode.REPEAT_N, SonoraRepeatMode.fromId("repeat_n"))
        assertEquals(SonoraRepeatMode.STOP_AFTER_TRACK, SonoraRepeatMode.fromId("stop_after_track"))
        assertEquals(SonoraRepeatMode.STOP_AFTER_QUEUE, SonoraRepeatMode.fromId("stop_after_queue"))
        assertEquals(SonoraRepeatMode.OFF, SonoraRepeatMode.fromId("unknown"))
    }

    @Test
    fun buildRandomShuffleOrder_pinsCurrentAndPreservesAllItems() {
        val queue = listOf(item(1), item(2), item(3), item(4), item(5))
        val shuffled = QueueOperations.buildRandomShuffleOrder(queue, currentIndex = 2, random = Random(7))
        assertEquals(3L, shuffled.first().instanceId)
        assertEquals(queue.map { it.instanceId }.toSet(), shuffled.map { it.instanceId }.toSet())
        assertEquals(queue.size, shuffled.size)
    }

    @Test
    fun restoreOriginalOrder_restoresSequenceAndHandlesAddedRemovedTracks() {
        val original = listOf(item(1), item(2), item(3), item(4))
        // Simulate shuffled order where track 2 was removed and track 99 was appended via Add to Queue
        val liveShuffled = listOf(item(3), item(1), item(4), item(99))
        val restored = QueueOperations.restoreOriginalOrder(
            originalOrder = original,
            currentQueue = liveShuffled,
            activeInstanceId = 4L
        )
        assertEquals(listOf(1L, 3L, 4L, 99L), restored.items.map { it.instanceId })
        assertEquals(2, restored.currentIndex)
    }
}
