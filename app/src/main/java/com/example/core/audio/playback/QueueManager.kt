package com.example.core.audio.playback

import com.example.core.library.data.db.PlaybackQueueItemEntity
import com.example.core.library.data.db.TrackEntity
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

enum class SonoraShuffleMode(val id: String, val label: String) {
    OFF("off", "Off"),
    RANDOM("random", "Random"),
    SMART("smart", "Smart");

    fun next(): SonoraShuffleMode = when (this) {
        OFF -> RANDOM
        RANDOM -> SMART
        SMART -> OFF
    }

    companion object {
        fun fromId(id: String?): SonoraShuffleMode =
            entries.firstOrNull { it.id == id } ?: OFF
    }
}

enum class SonoraRepeatMode(val id: String, val label: String) {
    OFF("off", "Off"),
    ALL("all", "Repeat all"),
    ONE("one", "Repeat one"),
    REPEAT_N("repeat_n", "Repeat N times"),
    STOP_AFTER_TRACK("stop_after_track", "Play song then stop"),
    STOP_AFTER_QUEUE("stop_after_queue", "Play queue then stop");

    fun next(): SonoraRepeatMode = when (this) {
        OFF -> ALL
        ALL -> ONE
        ONE -> REPEAT_N
        REPEAT_N -> STOP_AFTER_TRACK
        STOP_AFTER_TRACK -> STOP_AFTER_QUEUE
        STOP_AFTER_QUEUE -> OFF
    }

    companion object {
        fun fromId(id: String?): SonoraRepeatMode =
            entries.firstOrNull { it.id == id } ?: OFF
    }
}

data class QueueItem(
    val instanceId: Long,
    val trackId: Long,
    val contentUri: String,
    val fingerprint: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long?,
    val filePath: String,
    val formatExtension: String,
    val durationMs: Long,
    val sampleRateHz: Int?,
    val bitrateKbps: Int?,
    val year: Int? = null,
    val dateAddedEpochSec: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val sizeBytes: Long = 0L
) {
    fun toEntity(position: Int) = PlaybackQueueItemEntity(
        position = position,
        instanceId = instanceId,
        trackId = trackId,
        contentUri = contentUri,
        fingerprint = fingerprint,
        title = title,
        artist = artist,
        album = album,
        albumId = albumId,
        filePath = filePath,
        formatExtension = formatExtension,
        durationMs = durationMs,
        sampleRateHz = sampleRateHz,
        bitrateKbps = bitrateKbps
    )

    fun toTrackEntityPlaceholder() = TrackEntity(
        id = trackId,
        contentUri = contentUri,
        mediaStoreId = trackId,
        displayName = title,
        title = title,
        artist = artist,
        albumArtist = artist,
        album = album,
        albumId = albumId,
        genre = "",
        composer = "",
        year = year,
        trackNumber = null,
        discNumber = null,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        mimeType = "audio/$formatExtension",
        formatExtension = formatExtension,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        bitDepth = null,
        folderPath = "",
        folderName = "",
        filePath = filePath,
        dateAddedEpochSec = dateAddedEpochSec,
        lastModifiedMs = lastModifiedMs,
        fingerprint = fingerprint,
        normalizedSearchText = ""
    )

    companion object {
        private val idGen = AtomicLong(1L)

        fun fromTrack(track: TrackEntity, instanceId: Long = idGen.incrementAndGet()): QueueItem =
            QueueItem(
                instanceId = instanceId,
                trackId = track.id,
                contentUri = track.contentUri,
                fingerprint = track.fingerprint,
                title = track.title,
                artist = track.artist,
                album = track.album,
                albumId = track.albumId,
                filePath = track.filePath,
                formatExtension = track.formatExtension,
                durationMs = track.durationMs,
                sampleRateHz = track.sampleRateHz,
                bitrateKbps = track.bitrateKbps,
                year = track.year,
                dateAddedEpochSec = track.dateAddedEpochSec,
                lastModifiedMs = track.lastModifiedMs,
                sizeBytes = track.sizeBytes
            )

        fun fromEntity(entity: PlaybackQueueItemEntity): QueueItem {
            // Keep monotonic generator ahead of restored IDs to avoid collisions
            idGen.updateAndGet { current -> maxOf(current, entity.instanceId + 1L) }
            return QueueItem(
                instanceId = entity.instanceId,
                trackId = entity.trackId,
                contentUri = entity.contentUri,
                fingerprint = entity.fingerprint,
                title = entity.title,
                artist = entity.artist,
                album = entity.album,
                albumId = entity.albumId,
                filePath = entity.filePath,
                formatExtension = entity.formatExtension,
                durationMs = entity.durationMs,
                sampleRateHz = entity.sampleRateHz,
                bitrateKbps = entity.bitrateKbps
            )
        }
    }
}

data class QueueSnapshot(
    val items: List<QueueItem>,
    val currentIndex: Int
)

data class QueueMutationResult(
    val items: List<QueueItem>,
    val currentIndex: Int,
    val undoSnapshot: QueueSnapshot? = null
)

/**
 * Pure, unit-tested queue manipulation engine:
 * play next, add to queue, reorder with index tracking, remove with undo,
 * and smart shuffle spreading artists/albums apart.
 */
object QueueOperations {

    fun playNext(
        items: List<QueueItem>,
        currentIndex: Int,
        newItem: QueueItem
    ): QueueMutationResult {
        if (items.isEmpty()) {
            return QueueMutationResult(listOf(newItem), 0, QueueSnapshot(items, currentIndex))
        }
        val safeCurrent = currentIndex.coerceIn(0, items.lastIndex)
        val insertIndex = (safeCurrent + 1).coerceAtMost(items.size)
        val updated = items.toMutableList().apply { add(insertIndex, newItem) }
        return QueueMutationResult(
            items = updated,
            currentIndex = safeCurrent,
            undoSnapshot = QueueSnapshot(items, safeCurrent)
        )
    }

    fun addToQueue(
        items: List<QueueItem>,
        currentIndex: Int,
        newItem: QueueItem
    ): QueueMutationResult {
        val updated = items + newItem
        val nextIndex = if (items.isEmpty()) 0 else currentIndex.coerceIn(0, updated.lastIndex)
        return QueueMutationResult(
            items = updated,
            currentIndex = nextIndex,
            undoSnapshot = QueueSnapshot(items, currentIndex)
        )
    }

    fun moveItem(
        items: List<QueueItem>,
        currentIndex: Int,
        fromIndex: Int,
        toIndex: Int
    ): QueueMutationResult {
        if (fromIndex !in items.indices || toIndex !in items.indices || fromIndex == toIndex) {
            return QueueMutationResult(items, currentIndex)
        }
        val mutable = items.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)

        val newCurrent = when {
            currentIndex == fromIndex -> toIndex
            fromIndex < currentIndex && toIndex >= currentIndex -> currentIndex - 1
            fromIndex > currentIndex && toIndex <= currentIndex -> currentIndex + 1
            else -> currentIndex
        }

        return QueueMutationResult(
            items = mutable,
            currentIndex = newCurrent.coerceIn(0, mutable.lastIndex),
            undoSnapshot = QueueSnapshot(items, currentIndex)
        )
    }

    fun removeAt(
        items: List<QueueItem>,
        currentIndex: Int,
        removeIndex: Int
    ): QueueMutationResult {
        if (removeIndex !in items.indices) {
            return QueueMutationResult(items, currentIndex)
        }
        val mutable = items.toMutableList()
        mutable.removeAt(removeIndex)
        val newCurrent = when {
            mutable.isEmpty() -> 0
            removeIndex < currentIndex -> currentIndex - 1
            removeIndex == currentIndex -> currentIndex.coerceAtMost(mutable.lastIndex)
            else -> currentIndex
        }
        return QueueMutationResult(
            items = mutable,
            currentIndex = newCurrent,
            undoSnapshot = QueueSnapshot(items, currentIndex)
        )
    }

    /**
     * Generates a playback queue ordering that keeps [currentIndex] pinned at index 0
     * and greedily spreads out consecutive tracks from the same artist or album.
     */
    fun buildSmartShuffleOrder(
        items: List<QueueItem>,
        currentIndex: Int,
        random: Random = Random.Default
    ): List<QueueItem> {
        if (items.size <= 2) return items
        val safeCurrent = currentIndex.coerceIn(0, items.lastIndex)
        val head = items[safeCurrent]
        val pool = items.filterIndexed { idx, _ -> idx != safeCurrent }.shuffled(random).toMutableList()

        val result = mutableListOf(head)
        while (pool.isNotEmpty()) {
            val prev = result.last()
            val pickIdx = pool.indexOfFirst { cand ->
                cand.artist.isBlank() ||
                    (!cand.artist.equals(prev.artist, ignoreCase = true) &&
                        (cand.album.isBlank() || !cand.album.equals(prev.album, ignoreCase = true)))
            }.takeIf { it >= 0 }
                ?: pool.indexOfFirst { cand ->
                    cand.artist.isBlank() || !cand.artist.equals(prev.artist, ignoreCase = true)
                }.takeIf { it >= 0 }
                ?: 0
            result.add(pool.removeAt(pickIdx))
        }
        return result
    }

    /**
     * Generates a random shuffle ordering keeping [currentIndex] pinned at index 0.
     */
    fun buildRandomShuffleOrder(
        items: List<QueueItem>,
        currentIndex: Int,
        random: Random = Random.Default
    ): List<QueueItem> {
        if (items.size <= 1) return items
        val safeCurrent = currentIndex.coerceIn(0, items.lastIndex)
        val head = items[safeCurrent]
        val rest = items.filterIndexed { idx, _ -> idx != safeCurrent }.shuffled(random)
        return listOf(head) + rest
    }

    /**
     * Restores [originalOrder] when Shuffle is turned off, preserving any newly added/removed
     * items and returning the exact index of [activeInstanceId] inside the restored order.
     */
    fun restoreOriginalOrder(
        originalOrder: List<QueueItem>,
        currentQueue: List<QueueItem>,
        activeInstanceId: Long?
    ): QueueSnapshot {
        if (currentQueue.isEmpty()) return QueueSnapshot(emptyList(), 0)
        val currentById = currentQueue.associateBy { it.instanceId }
        val restored = ArrayList<QueueItem>(currentQueue.size)
        val seenIds = HashSet<Long>(currentQueue.size)

        for (orig in originalOrder) {
            val live = currentById[orig.instanceId]
            if (live != null && seenIds.add(live.instanceId)) {
                restored.add(live)
            }
        }
        // Keep any tracks appended via Play Next / Add to Queue while shuffled
        for (live in currentQueue) {
            if (seenIds.add(live.instanceId)) {
                restored.add(live)
            }
        }
        val activeIdx = activeInstanceId?.let { id ->
            restored.indexOfFirst { it.instanceId == id }
        }?.takeIf { it >= 0 } ?: 0
        return QueueSnapshot(restored, activeIdx)
    }
}

