package com.example.core.audio.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.SonoraApplication
import com.example.core.library.data.db.PlaybackSnapshotEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.ui.AlbumArtResolver
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Custom session commands shared between [SonoraPlaybackService] and [SonoraPlayerController].
 */
object SonoraSessionCommands {
    const val ACTION_TOGGLE_FAVORITE = "com.aistudio.sonora.ACTION_TOGGLE_FAVORITE"
    const val ACTION_CYCLE_SHUFFLE = "com.aistudio.sonora.ACTION_CYCLE_SHUFFLE"
    const val ACTION_START_SLEEP_TIMER = "com.aistudio.sonora.ACTION_START_SLEEP_TIMER"
    const val ACTION_EXTEND_SLEEP_TIMER = "com.aistudio.sonora.ACTION_EXTEND_SLEEP_TIMER"
    const val ACTION_CANCEL_SLEEP_TIMER = "com.aistudio.sonora.ACTION_CANCEL_SLEEP_TIMER"
    const val ACTION_GET_SLEEP_STATE = "com.aistudio.sonora.ACTION_GET_SLEEP_STATE"

    const val EXTRA_MINUTES = "minutes"
    const val EXTRA_FINISH_TRACK = "finish_track"
    const val EXTRA_EXPAND_PLAYER = "expand_player"
    const val EXTRA_SLEEP_ACTIVE = "sleep_active"
    const val EXTRA_SLEEP_REMAINING_MS = "sleep_remaining_ms"
    const val EXTRA_SLEEP_TOTAL_MS = "sleep_total_ms"
    const val EXTRA_SLEEP_FINISH_TRACK = "sleep_finish_track"
    const val EXTRA_SLEEP_WAITING = "sleep_waiting"

    const val EXTRA_INSTANCE_ID = "instance_id"
    const val EXTRA_TRACK_ID = "track_id"
    const val EXTRA_FINGERPRINT = "fingerprint"
    const val EXTRA_FILE_PATH = "file_path"
    const val EXTRA_FORMAT = "format"
    const val EXTRA_DURATION_MS = "duration_ms"
    const val EXTRA_ALBUM_ID = "album_id"
    const val EXTRA_SAMPLE_RATE = "sample_rate"
    const val EXTRA_BITRATE = "bitrate"

    val CMD_FAVORITE = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)
    val CMD_SHUFFLE = SessionCommand(ACTION_CYCLE_SHUFFLE, Bundle.EMPTY)
    val CMD_START_SLEEP = SessionCommand(ACTION_START_SLEEP_TIMER, Bundle.EMPTY)
    val CMD_EXTEND_SLEEP = SessionCommand(ACTION_EXTEND_SLEEP_TIMER, Bundle.EMPTY)
    val CMD_CANCEL_SLEEP = SessionCommand(ACTION_CANCEL_SLEEP_TIMER, Bundle.EMPTY)
    val CMD_GET_SLEEP = SessionCommand(ACTION_GET_SLEEP_STATE, Bundle.EMPTY)
}

fun QueueItem.toMediaItem(): MediaItem {
    val artworkUri = AlbumArtResolver.mediaStoreAlbumArtUri(albumId)
    val extras = Bundle().apply {
        putLong(SonoraSessionCommands.EXTRA_INSTANCE_ID, instanceId)
        putLong(SonoraSessionCommands.EXTRA_TRACK_ID, trackId)
        putString(SonoraSessionCommands.EXTRA_FINGERPRINT, fingerprint)
        putString(SonoraSessionCommands.EXTRA_FILE_PATH, filePath)
        putString(SonoraSessionCommands.EXTRA_FORMAT, formatExtension)
        putLong(SonoraSessionCommands.EXTRA_DURATION_MS, durationMs)
        albumId?.let { putLong(SonoraSessionCommands.EXTRA_ALBUM_ID, it) }
        sampleRateHz?.let { putInt(SonoraSessionCommands.EXTRA_SAMPLE_RATE, it) }
        bitrateKbps?.let { putInt(SonoraSessionCommands.EXTRA_BITRATE, it) }
    }
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist.ifBlank { null })
        .setAlbumTitle(album.ifBlank { null })
        .setArtworkUri(artworkUri)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setExtras(extras)
        .build()

    return MediaItem.Builder()
        .setMediaId("$instanceId:$trackId")
        .setUri(Uri.parse(contentUri))
        .setMediaMetadata(metadata)
        .build()
}

fun MediaItem.toQueueItemOrNull(fallbackIndex: Int = 0): QueueItem? {
    val meta = mediaMetadata
    val extras = meta.extras
    val uri = localConfiguration?.uri?.toString()
        ?: extras?.getString("uri")
        ?: return null
    val instanceId = extras?.getLong(SonoraSessionCommands.EXTRA_INSTANCE_ID, 0L)
        ?.takeIf { it > 0L } ?: (fallbackIndex + 1L)
    val trackId = extras?.getLong(SonoraSessionCommands.EXTRA_TRACK_ID, 0L) ?: 0L
    val albumId = if (extras != null && extras.containsKey(SonoraSessionCommands.EXTRA_ALBUM_ID)) {
        extras.getLong(SonoraSessionCommands.EXTRA_ALBUM_ID)
    } else null
    val sampleRate = if (extras != null && extras.containsKey(SonoraSessionCommands.EXTRA_SAMPLE_RATE)) {
        extras.getInt(SonoraSessionCommands.EXTRA_SAMPLE_RATE)
    } else null
    val bitrate = if (extras != null && extras.containsKey(SonoraSessionCommands.EXTRA_BITRATE)) {
        extras.getInt(SonoraSessionCommands.EXTRA_BITRATE)
    } else null

    return QueueItem(
        instanceId = instanceId,
        trackId = trackId,
        contentUri = uri,
        fingerprint = extras?.getString(SonoraSessionCommands.EXTRA_FINGERPRINT).orEmpty(),
        title = meta.title?.toString().orEmpty().ifBlank { "Track" },
        artist = meta.artist?.toString().orEmpty(),
        album = meta.albumTitle?.toString().orEmpty(),
        albumId = albumId,
        filePath = extras?.getString(SonoraSessionCommands.EXTRA_FILE_PATH).orEmpty(),
        formatExtension = extras?.getString(SonoraSessionCommands.EXTRA_FORMAT).orEmpty(),
        durationMs = extras?.getLong(SonoraSessionCommands.EXTRA_DURATION_MS, 0L) ?: 0L,
        sampleRateHz = sampleRate,
        bitrateKbps = bitrate
    )
}

/**
 * Background Media3 [MediaLibraryService] hosting ExoPlayer, audio focus, headset media buttons,
 * notification/lock screen custom controls (Favorite & Shuffle), persistent Room queue recovery,
 * and an off-screen-safe Sleep Timer with smooth fade-out.
 */
@OptIn(UnstableApi::class)
class SonoraPlaybackService : MediaLibraryService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaLibrarySession
    private var persistJob: Job? = null
    private var sleepJob: Job? = null
    private var currentFavorite: Boolean = false
    private var sleepTimerState: SleepTimerState = SleepTimerState()

    private val appContainer by lazy { (application as SonoraApplication).container }

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(playerListener)

        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(SonoraSessionCommands.EXTRA_EXPAND_PLAYER, true)
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaLibrarySession.Builder(this, player, SessionCallback())
            .setSessionActivity(sessionActivity)
            .setCustomLayout(buildCustomLayout())
            .build()

        restorePersistedQueue()
        startPeriodicSnapshotJob()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val current = mediaSession.player
        if (!current.playWhenReady || current.mediaItemCount == 0) {
            persistQueueAndSnapshot()
            stopSelf()
        }
    }

    override fun onDestroy() {
        persistQueueAndSnapshot()
        sleepJob?.cancel()
        persistJob?.cancel()
        player.removeListener(playerListener)
        mediaSession.release()
        player.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (sleepTimerState.waitingForTrackEnd &&
                (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
            ) {
                cancelSleepTimerInternal(pausePlayer = true)
            }
            refreshFavoriteForCurrentTrack()
            persistQueueAndSnapshot()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            persistQueueAndSnapshot()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                persistQueueAndSnapshot()
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            updateCustomLayout()
            persistQueueAndSnapshot()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            persistQueueAndSnapshot()
        }

        override fun onPlayerError(error: PlaybackException) {
            // Gracefully skip corrupt or vanished files without stopping the queue
            if (player.hasNextMediaItem()) {
                player.seekToNextMediaItem()
                player.prepare()
                player.play()
            }
        }
    }

    private fun buildCustomLayout(): ImmutableList<CommandButton> {
        val favButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName(getString(if (currentFavorite) R.string.np_unfavorite else R.string.np_favorite))
            .setCustomIconResId(if (currentFavorite) R.drawable.ic_fav_filled else R.drawable.ic_fav_border)
            .setSessionCommand(SonoraSessionCommands.CMD_FAVORITE)
            .build()

        val shuffleButton = CommandButton.Builder(CommandButton.ICON_UNDEFINED)
            .setDisplayName(getString(R.string.np_shuffle))
            .setCustomIconResId(R.drawable.ic_shuffle_action)
            .setSessionCommand(SonoraSessionCommands.CMD_SHUFFLE)
            .build()

        return ImmutableList.of(favButton, shuffleButton)
    }

    private fun updateCustomLayout() {
        mediaSession.setCustomLayout(buildCustomLayout())
    }

    private fun refreshFavoriteForCurrentTrack() {
        val fp = player.currentMediaItem?.mediaMetadata?.extras
            ?.getString(SonoraSessionCommands.EXTRA_FINGERPRINT).orEmpty()
        if (fp.isBlank()) {
            currentFavorite = false
            updateCustomLayout()
            return
        }
        serviceScope.launch(Dispatchers.IO) {
            val state = appContainer.database.personalStateDao().observeState(fp).first()
            val fav = state?.isFavorite ?: false
            if (fav != currentFavorite) {
                serviceScope.launch(Dispatchers.Main.immediate) {
                    currentFavorite = fav
                    updateCustomLayout()
                }
            }
        }
    }

    private fun toggleFavoriteForCurrentTrack() {
        val fp = player.currentMediaItem?.mediaMetadata?.extras
            ?.getString(SonoraSessionCommands.EXTRA_FINGERPRINT).orEmpty()
        if (fp.isBlank()) return
        val newFav = !currentFavorite
        currentFavorite = newFav
        updateCustomLayout()
        serviceScope.launch(Dispatchers.IO) {
            val dao = appContainer.database.personalStateDao()
            val existing = dao.observeState(fp).first() ?: TrackPersonalStateEntity(fingerprint = fp)
            dao.upsert(existing.copy(isFavorite = newFav))
        }
    }

    private fun restorePersistedQueue() {
        serviceScope.launch(Dispatchers.IO) {
            val queueDao = appContainer.database.queueDao()
            val savedItems = queueDao.getQueueSnapshot()
            val snapshot = queueDao.getSnapshot()
            if (savedItems.isEmpty()) return@launch
            val mediaItems = savedItems.map { QueueItem.fromEntity(it).toMediaItem() }
            val startIdx = (snapshot?.currentQueueIndex ?: 0).coerceIn(0, mediaItems.lastIndex)
            val startPos = (snapshot?.positionMs ?: 0L).coerceAtLeast(0L)
            val repeatMode = when (SonoraRepeatMode.fromId(snapshot?.repeatMode)) {
                SonoraRepeatMode.OFF -> Player.REPEAT_MODE_OFF
                SonoraRepeatMode.ALL -> Player.REPEAT_MODE_ALL
                SonoraRepeatMode.ONE -> Player.REPEAT_MODE_ONE
            }
            val shuffleEnabled = SonoraShuffleMode.fromId(snapshot?.shuffleMode) != SonoraShuffleMode.OFF

            serviceScope.launch(Dispatchers.Main.immediate) {
                if (player.mediaItemCount == 0) {
                    player.setMediaItems(mediaItems, startIdx, startPos)
                    player.repeatMode = repeatMode
                    player.shuffleModeEnabled = shuffleEnabled
                    player.prepare()
                    refreshFavoriteForCurrentTrack()
                }
            }
        }
    }

    private fun startPeriodicSnapshotJob() {
        persistJob?.cancel()
        persistJob = serviceScope.launch {
            while (isActive) {
                delay(5_000L)
                if (player.isPlaying) {
                    persistQueueAndSnapshot()
                }
            }
        }
    }

    private fun persistQueueAndSnapshot() {
        val count = player.mediaItemCount
        val currentIndex = player.currentMediaItemIndex.coerceAtLeast(0)
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val shuffleStr = if (player.shuffleModeEnabled) "random" else "off"
        val repeatStr = when (player.repeatMode) {
            Player.REPEAT_MODE_ALL -> "all"
            Player.REPEAT_MODE_ONE -> "one"
            else -> "off"
        }
        val items = buildList {
            for (i in 0 until count) {
                player.getMediaItemAt(i).toQueueItemOrNull(i)?.toEntity(i)?.let(this::add)
            }
        }
        serviceScope.launch(Dispatchers.IO) {
            val queueDao = appContainer.database.queueDao()
            queueDao.replaceQueue(items)
            queueDao.saveSnapshot(
                PlaybackSnapshotEntity(
                    id = 1,
                    currentQueueIndex = currentIndex,
                    positionMs = positionMs,
                    shuffleMode = shuffleStr,
                    repeatMode = repeatStr
                )
            )
        }
    }

    private fun startSleepTimer(minutes: Int, finishCurrentTrack: Boolean) {
        sleepJob?.cancel()
        sleepTimerState = SleepTimerState.start(minutes, finishCurrentTrack, fadeOutSeconds = 10)
        player.volume = 1f
        sleepJob = serviceScope.launch {
            while (isActive && sleepTimerState.isActive) {
                delay(500L)
                val (nextState, shouldPause) = SleepTimerState.tick(sleepTimerState, 500L)
                sleepTimerState = nextState
                player.volume = sleepTimerState.volumeMultiplier()
                if (shouldPause) {
                    player.pause()
                    player.volume = 1f
                    break
                }
            }
        }
    }

    private fun extendSleepTimer(addMinutes: Int = 5) {
        if (!sleepTimerState.isActive) {
            startSleepTimer(addMinutes, finishCurrentTrack = false)
            return
        }
        sleepTimerState = SleepTimerState.extend(sleepTimerState, addMinutes)
        player.volume = sleepTimerState.volumeMultiplier()
    }

    private fun cancelSleepTimerInternal(pausePlayer: Boolean) {
        sleepJob?.cancel()
        sleepJob = null
        sleepTimerState = SleepTimerState()
        player.volume = 1f
        if (pausePlayer) player.pause()
    }

    private fun sleepStateBundle(): Bundle = Bundle().apply {
        putBoolean(SonoraSessionCommands.EXTRA_SLEEP_ACTIVE, sleepTimerState.isActive)
        putLong(SonoraSessionCommands.EXTRA_SLEEP_REMAINING_MS, sleepTimerState.remainingMs)
        putLong(SonoraSessionCommands.EXTRA_SLEEP_TOTAL_MS, sleepTimerState.totalDurationMs)
        putBoolean(SonoraSessionCommands.EXTRA_SLEEP_FINISH_TRACK, sleepTimerState.finishCurrentTrack)
        putBoolean(SonoraSessionCommands.EXTRA_SLEEP_WAITING, sleepTimerState.waitingForTrackEnd)
    }

    private inner class SessionCallback : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val result = super.onConnect(session, controller)
            val sessionCommands = result.availableSessionCommands.buildUpon()
                .add(SonoraSessionCommands.CMD_FAVORITE)
                .add(SonoraSessionCommands.CMD_SHUFFLE)
                .add(SonoraSessionCommands.CMD_START_SLEEP)
                .add(SonoraSessionCommands.CMD_EXTEND_SLEEP)
                .add(SonoraSessionCommands.CMD_CANCEL_SLEEP)
                .add(SonoraSessionCommands.CMD_GET_SLEEP)
                .build()
            return MediaSession.ConnectionResult.accept(
                sessionCommands,
                result.availablePlayerCommands
            )
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                SonoraSessionCommands.ACTION_TOGGLE_FAVORITE -> {
                    toggleFavoriteForCurrentTrack()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                SonoraSessionCommands.ACTION_CYCLE_SHUFFLE -> {
                    player.shuffleModeEnabled = !player.shuffleModeEnabled
                    updateCustomLayout()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                SonoraSessionCommands.ACTION_START_SLEEP_TIMER -> {
                    val mins = args.getInt(SonoraSessionCommands.EXTRA_MINUTES, 15)
                    val finish = args.getBoolean(SonoraSessionCommands.EXTRA_FINISH_TRACK, false)
                    startSleepTimer(mins, finish)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, sleepStateBundle()))
                }
                SonoraSessionCommands.ACTION_EXTEND_SLEEP_TIMER -> {
                    extendSleepTimer(5)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, sleepStateBundle()))
                }
                SonoraSessionCommands.ACTION_CANCEL_SLEEP_TIMER -> {
                    cancelSleepTimerInternal(pausePlayer = false)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, sleepStateBundle()))
                }
                SonoraSessionCommands.ACTION_GET_SLEEP_STATE -> {
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, sleepStateBundle()))
                }
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId(ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(getString(R.string.app_name))
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            if (parentId == ROOT_ID) {
                val songsNode = MediaItem.Builder()
                    .setMediaId(SONGS_ID)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(getString(R.string.lib_tab_songs))
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .build()
                    )
                    .build()
                return Futures.immediateFuture(
                    LibraryResult.ofItemList(ImmutableList.of(songsNode), params)
                )
            }
            if (parentId == SONGS_ID) {
                val tracks = runCatching {
                    kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                        appContainer.database.trackDao().getActiveTracksSnapshot()
                    }
                }.getOrDefault(emptyList<TrackEntity>())
                val items = tracks.map { QueueItem.fromTrack(it).toMediaItem() }
                return Futures.immediateFuture(
                    LibraryResult.ofItemList(ImmutableList.copyOf(items), params)
                )
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.of(), params))
        }
    }

    companion object {
        private const val ROOT_ID = "sonora_root"
        private const val SONGS_ID = "sonora_songs"
    }
}
