package com.example.core.audio.playback

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.SonoraDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackUiState(
    val isConnected: Boolean = false,
    val queue: List<QueueItem> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleMode: SonoraShuffleMode = SonoraShuffleMode.OFF,
    val repeatMode: SonoraRepeatMode = SonoraRepeatMode.OFF,
    val isCurrentFavorite: Boolean = false,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val canUndoQueue: Boolean = false
) {
    val currentItem: QueueItem?
        get() = queue.getOrNull(currentIndex)
}

/**
 * UI-facing playback controller connected to [SonoraPlaybackService] via Media3 [MediaController].
 */
class SonoraPlayerController(
    private val context: Context,
    private val database: SonoraDatabase
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controller: MediaController? = null
    private var positionPollJob: Job? = null
    private var sleepPollJob: Job? = null
    private var undoSnapshot: QueueSnapshot? = null
    private var smartShuffleActive: Boolean = false
    private var pendingPlayRequest: Pair<List<TrackEntity>, Int>? = null

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    fun connect() {
        if (controller != null) return
        val token = SessionToken(context, ComponentName(context, SonoraPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            {
                runCatching { future.get() }.getOrNull()?.let { mc ->
                    controller = mc
                    mc.addListener(playerListener)
                    syncFromController()
                    startPositionLoop()
                    startSleepPollLoop()
                    pendingPlayRequest?.let { (tracks, idx) ->
                        pendingPlayRequest = null
                        playFromList(tracks, idx)
                    }
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun release() {
        positionPollJob?.cancel()
        sleepPollJob?.cancel()
        controller?.removeListener(playerListener)
        controller?.release()
        controller = null
    }

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            syncFromController()
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            syncFromController()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.value = _state.value.copy(isPlaying = isPlaying)
        }
    }

    private fun syncFromController() {
        val mc = controller ?: return
        val items = buildList {
            for (i in 0 until mc.mediaItemCount) {
                mc.getMediaItemAt(i).toQueueItemOrNull(i)?.let(this::add)
            }
        }
        val idx = mc.currentMediaItemIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        val dur = mc.duration.takeIf { it > 0L } ?: items.getOrNull(idx)?.durationMs ?: 0L
        val shuffle = when {
            smartShuffleActive -> SonoraShuffleMode.SMART
            mc.shuffleModeEnabled -> SonoraShuffleMode.RANDOM
            else -> SonoraShuffleMode.OFF
        }
        val repeat = when (mc.repeatMode) {
            Player.REPEAT_MODE_ALL -> SonoraRepeatMode.ALL
            Player.REPEAT_MODE_ONE -> SonoraRepeatMode.ONE
            else -> SonoraRepeatMode.OFF
        }
        val activeFp = items.getOrNull(idx)?.fingerprint.orEmpty()
        _state.value = _state.value.copy(
            isConnected = true,
            queue = items,
            currentIndex = idx,
            isPlaying = mc.isPlaying,
            isBuffering = mc.playbackState == Player.STATE_BUFFERING,
            positionMs = mc.currentPosition.coerceAtLeast(0L),
            durationMs = dur,
            shuffleMode = shuffle,
            repeatMode = repeat,
            canUndoQueue = undoSnapshot != null
        )
        refreshFavorite(activeFp)
    }

    private fun refreshFavorite(fingerprint: String) {
        if (fingerprint.isBlank()) {
            _state.value = _state.value.copy(isCurrentFavorite = false)
            return
        }
        scope.launch(Dispatchers.IO) {
            val fav = database.personalStateDao().observeState(fingerprint).first()?.isFavorite ?: false
            _state.value = _state.value.copy(isCurrentFavorite = fav)
        }
    }

    private fun startPositionLoop() {
        positionPollJob?.cancel()
        positionPollJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && mc.isPlaying) {
                    val dur = mc.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    _state.value = _state.value.copy(
                        positionMs = mc.currentPosition.coerceAtLeast(0L),
                        durationMs = dur
                    )
                }
                delay(250L)
            }
        }
    }

    private fun startSleepPollLoop() {
        sleepPollJob?.cancel()
        sleepPollJob = scope.launch {
            while (isActive) {
                val mc = controller
                if (mc != null && _state.value.sleepTimer.isActive) {
                    val future = mc.sendCustomCommand(SonoraSessionCommands.CMD_GET_SLEEP, Bundle.EMPTY)
                    future.addListener(
                        {
                            runCatching { future.get().extras }.getOrNull()?.let { applySleepBundle(it) }
                        },
                        ContextCompat.getMainExecutor(context)
                    )
                }
                delay(1_000L)
            }
        }
    }

    private fun applySleepBundle(bundle: Bundle) {
        _state.value = _state.value.copy(
            sleepTimer = SleepTimerState(
                isActive = bundle.getBoolean(SonoraSessionCommands.EXTRA_SLEEP_ACTIVE, false),
                remainingMs = bundle.getLong(SonoraSessionCommands.EXTRA_SLEEP_REMAINING_MS, 0L),
                totalDurationMs = bundle.getLong(SonoraSessionCommands.EXTRA_SLEEP_TOTAL_MS, 0L),
                finishCurrentTrack = bundle.getBoolean(SonoraSessionCommands.EXTRA_SLEEP_FINISH_TRACK, false),
                waitingForTrackEnd = bundle.getBoolean(SonoraSessionCommands.EXTRA_SLEEP_WAITING, false)
            )
        )
    }

    fun playFromList(tracks: List<TrackEntity>, startIndex: Int) {
        if (tracks.isEmpty()) return
        val mc = controller ?: run {
            pendingPlayRequest = tracks to startIndex
            connect()
            return
        }
        val safeStart = startIndex.coerceIn(0, tracks.lastIndex)
        val queueItems = tracks.map { QueueItem.fromTrack(it) }
        val finalQueue = if (smartShuffleActive) {
            QueueOperations.buildSmartShuffleOrder(queueItems, safeStart)
        } else queueItems
        val finalStart = if (smartShuffleActive) 0 else safeStart
        mc.setMediaItems(finalQueue.map(QueueItem::toMediaItem), finalStart, 0L)
        mc.prepare()
        mc.play()
        undoSnapshot = null
        syncFromController()
    }

    fun playNext(track: TrackEntity) {
        val mc = controller ?: return
        val current = _state.value.queue
        val newItem = QueueItem.fromTrack(track)
        if (current.isEmpty()) {
            mc.setMediaItems(listOf(newItem.toMediaItem()), 0, 0L)
            mc.prepare()
            mc.play()
            syncFromController()
            return
        }
        val res = QueueOperations.playNext(current, mc.currentMediaItemIndex, newItem)
        undoSnapshot = res.undoSnapshot
        val insertIdx = (mc.currentMediaItemIndex + 1).coerceAtMost(mc.mediaItemCount)
        mc.addMediaItem(insertIdx, newItem.toMediaItem())
        syncFromController()
    }

    fun addToQueue(track: TrackEntity) {
        val mc = controller ?: return
        val current = _state.value.queue
        val newItem = QueueItem.fromTrack(track)
        if (current.isEmpty()) {
            mc.setMediaItems(listOf(newItem.toMediaItem()), 0, 0L)
            mc.prepare()
            mc.play()
            syncFromController()
            return
        }
        val res = QueueOperations.addToQueue(current, mc.currentMediaItemIndex, newItem)
        undoSnapshot = res.undoSnapshot
        mc.addMediaItem(newItem.toMediaItem())
        syncFromController()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val mc = controller ?: return
        val current = _state.value.queue
        val res = QueueOperations.moveItem(current, mc.currentMediaItemIndex, fromIndex, toIndex)
        if (res.undoSnapshot == null) return
        undoSnapshot = res.undoSnapshot
        mc.moveMediaItem(fromIndex, toIndex)
        syncFromController()
    }

    fun removeQueueItem(index: Int) {
        val mc = controller ?: return
        val current = _state.value.queue
        val res = QueueOperations.removeAt(current, mc.currentMediaItemIndex, index)
        if (res.undoSnapshot == null) return
        undoSnapshot = res.undoSnapshot
        mc.removeMediaItem(index)
        syncFromController()
    }

    fun undoLastQueueChange() {
        val mc = controller ?: return
        val snap = undoSnapshot ?: return
        undoSnapshot = null
        val wasPlaying = mc.isPlaying
        val pos = mc.currentPosition.coerceAtLeast(0L)
        mc.setMediaItems(
            snap.items.map(QueueItem::toMediaItem),
            snap.currentIndex.coerceIn(0, (snap.items.size - 1).coerceAtLeast(0)),
            pos
        )
        mc.prepare()
        if (wasPlaying) mc.play()
        syncFromController()
    }

    fun skipToQueueIndex(index: Int) {
        val mc = controller ?: return
        if (index !in 0 until mc.mediaItemCount) return
        mc.seekTo(index, 0L)
        mc.prepare()
        mc.play()
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) {
            mc.pause()
        } else {
            if (mc.playbackState == Player.STATE_IDLE && mc.mediaItemCount > 0) {
                mc.prepare()
            }
            mc.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val mc = controller ?: return
        val clamped = positionMs.coerceIn(0L, _state.value.durationMs.coerceAtLeast(0L))
        mc.seekTo(clamped)
        _state.value = _state.value.copy(positionMs = clamped)
    }

    fun skipNext() {
        val mc = controller ?: return
        if (mc.hasNextMediaItem()) mc.seekToNextMediaItem()
        else if (mc.mediaItemCount > 0) mc.seekTo(0, 0L)
    }

    fun skipPrevious() {
        val mc = controller ?: return
        if (mc.currentPosition > 3_000L || !mc.hasPreviousMediaItem()) {
            mc.seekTo(0L)
        } else {
            mc.seekToPreviousMediaItem()
        }
    }

    fun cycleShuffle() {
        val mc = controller ?: return
        val next = _state.value.shuffleMode.next()
        when (next) {
            SonoraShuffleMode.OFF -> {
                smartShuffleActive = false
                mc.shuffleModeEnabled = false
            }
            SonoraShuffleMode.RANDOM -> {
                smartShuffleActive = false
                mc.shuffleModeEnabled = true
            }
            SonoraShuffleMode.SMART -> {
                smartShuffleActive = true
                mc.shuffleModeEnabled = false
                val current = _state.value.queue
                if (current.size > 2) {
                    val reordered = QueueOperations.buildSmartShuffleOrder(current, mc.currentMediaItemIndex)
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val playing = mc.isPlaying
                    mc.setMediaItems(reordered.map(QueueItem::toMediaItem), 0, pos)
                    mc.prepare()
                    if (playing) mc.play()
                }
            }
        }
        syncFromController()
    }

    fun cycleRepeat() {
        val mc = controller ?: return
        mc.repeatMode = when (_state.value.repeatMode.next()) {
            SonoraRepeatMode.OFF -> Player.REPEAT_MODE_OFF
            SonoraRepeatMode.ALL -> Player.REPEAT_MODE_ALL
            SonoraRepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        syncFromController()
    }

    fun toggleCurrentFavorite() {
        val fp = _state.value.currentItem?.fingerprint.orEmpty()
        if (fp.isBlank()) return
        val mc = controller
        if (mc != null) {
            mc.sendCustomCommand(SonoraSessionCommands.CMD_FAVORITE, Bundle.EMPTY)
            _state.value = _state.value.copy(isCurrentFavorite = !_state.value.isCurrentFavorite)
        } else {
            scope.launch(Dispatchers.IO) {
                val dao = database.personalStateDao()
                val existing = dao.observeState(fp).first() ?: TrackPersonalStateEntity(fingerprint = fp)
                dao.upsert(existing.copy(isFavorite = !existing.isFavorite))
                _state.value = _state.value.copy(isCurrentFavorite = !existing.isFavorite)
            }
        }
    }

    fun startSleepTimer(minutes: Int, finishCurrentTrack: Boolean) {
        val mc = controller ?: return
        val args = Bundle().apply {
            putInt(SonoraSessionCommands.EXTRA_MINUTES, minutes)
            putBoolean(SonoraSessionCommands.EXTRA_FINISH_TRACK, finishCurrentTrack)
        }
        val future = mc.sendCustomCommand(SonoraSessionCommands.CMD_START_SLEEP, args)
        future.addListener(
            { runCatching { future.get().extras }.getOrNull()?.let(::applySleepBundle) },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun extendSleepTimer() {
        val mc = controller ?: return
        val future = mc.sendCustomCommand(SonoraSessionCommands.CMD_EXTEND_SLEEP, Bundle.EMPTY)
        future.addListener(
            { runCatching { future.get().extras }.getOrNull()?.let(::applySleepBundle) },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun cancelSleepTimer() {
        val mc = controller ?: return
        val future = mc.sendCustomCommand(SonoraSessionCommands.CMD_CANCEL_SLEEP, Bundle.EMPTY)
        future.addListener(
            { runCatching { future.get().extras }.getOrNull()?.let(::applySleepBundle) },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun setPlaybackParams(speed: Float, pitchSemitones: Float, linkSpeedPitch: Boolean) {
        val mc = controller ?: return
        val args = Bundle().apply {
            putFloat(SonoraSessionCommands.EXTRA_SPEED, speed)
            putFloat(SonoraSessionCommands.EXTRA_PITCH_SEMITONES, pitchSemitones)
            putBoolean(SonoraSessionCommands.EXTRA_LINK_SPEED_PITCH, linkSpeedPitch)
        }
        mc.sendCustomCommand(SonoraSessionCommands.CMD_SET_PARAMS, args)
    }

    fun setBitPerfectMode(enabled: Boolean) {
        val mc = controller ?: return
        val args = Bundle().apply {
            putBoolean(SonoraSessionCommands.EXTRA_BIT_PERFECT, enabled)
        }
        mc.sendCustomCommand(SonoraSessionCommands.CMD_SET_BIT_PERFECT, args)
    }

    fun seekToMs(positionMs: Long) = seekTo(positionMs)

    fun resumeLastPositionIfPresent(track: TrackEntity, lastPosMs: Long) {
        val mc = controller ?: return
        if (lastPosMs > 2_000L && lastPosMs < (track.durationMs - 3_000L)) {
            mc.setMediaItems(listOf(QueueItem.fromTrack(track).toMediaItem()), 0, lastPosMs)
            mc.prepare()
            mc.play()
            syncFromController()
        } else {
            playFromList(listOf(track), 0)
        }
    }
}
