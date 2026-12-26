package com.example.core.audio.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioRendererEventListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.SonoraApplication
import com.example.core.audio.dsp.DspConfig
import com.example.core.audio.dsp.SonoraDspAudioProcessor
import com.example.core.audio.dsp.SonoraDspRuntime
import com.example.core.companion.SonoraControlActions
import com.example.core.companion.SonoraPlaybackSnapshot
import com.example.core.companion.SonoraWidgetProvider
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.PlaybackSnapshotEntity
import com.example.core.library.data.db.ScrobbleQueueEntity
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
import kotlin.math.pow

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
    const val ACTION_SET_PLAYBACK_PARAMS = "com.aistudio.sonora.ACTION_SET_PLAYBACK_PARAMS"
    const val ACTION_SET_BIT_PERFECT = "com.aistudio.sonora.ACTION_SET_BIT_PERFECT"

    const val EXTRA_MINUTES = "minutes"
    const val EXTRA_FINISH_TRACK = "finish_track"
    const val EXTRA_EXPAND_PLAYER = "expand_player"
    const val EXTRA_SLEEP_ACTIVE = "sleep_active"
    const val EXTRA_SLEEP_REMAINING_MS = "sleep_remaining_ms"
    const val EXTRA_SLEEP_TOTAL_MS = "sleep_total_ms"
    const val EXTRA_SLEEP_FINISH_TRACK = "sleep_finish_track"
    const val EXTRA_SLEEP_WAITING = "sleep_waiting"
    const val EXTRA_SPEED = "speed"
    const val EXTRA_PITCH_SEMITONES = "pitch_semitones"
    const val EXTRA_LINK_SPEED_PITCH = "link_speed_pitch"
    const val EXTRA_BIT_PERFECT = "bit_perfect"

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
    val CMD_SET_PARAMS = SessionCommand(ACTION_SET_PLAYBACK_PARAMS, Bundle.EMPTY)
    val CMD_SET_BIT_PERFECT = SessionCommand(ACTION_SET_BIT_PERFECT, Bundle.EMPTY)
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
 * Background Media3 [MediaLibraryService] hosting ExoPlayer with Sonora's real-time
 * 32-bit float [SonoraDspAudioProcessor], Android 14+ USB bit-perfect mixer routing,
 * persistent queue recovery, Sleep Timer fade-out, Android Auto browse tree,
 * play-event statistics logging, offline scrobble queuing, and widget/automation control.
 */
@OptIn(UnstableApi::class)
class SonoraPlaybackService : MediaLibraryService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private lateinit var mediaSession: MediaLibrarySession
    private var persistJob: Job? = null
    private var sleepJob: Job? = null
    private var alarmFadeJob: Job? = null
    private var currentFavorite: Boolean = false
    private var sleepTimerState: SleepTimerState = SleepTimerState()
    private var activeTrackStartedAtMs: Long = 0L
    private var activeTrackItem: QueueItem? = null

    private val appContainer by lazy { (application as SonoraApplication).container }

    override fun onCreate() {
        super.onCreate()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(arrayOf(SonoraDspAudioProcessor()))
                .build()
        }

        player = ExoPlayer.Builder(this, renderersFactory)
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

        loadPersistedAudioSettings()
        restorePersistedQueue()
        startPeriodicSnapshotJob()
    }

    private fun loadPersistedAudioSettings() {
        serviceScope.launch(Dispatchers.IO) {
            val prefs = appContainer.settingsRepository.settingsFlow.first().audioPreferences
            if (prefs.dspStateJson.isNotBlank()) {
                SonoraDspRuntime.updateConfig(DspConfig.fromJson(prefs.dspStateJson))
            }
            serviceScope.launch(Dispatchers.Main.immediate) {
                applyPlaybackParams(prefs.speed, prefs.pitchSemitones, prefs.linkSpeedAndPitch)
                applyBitPerfectMode(prefs.usbBitPerfectEnabled)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            SonoraControlActions.ACTION_PLAY -> {
                if (player.mediaItemCount > 0) {
                    player.prepare()
                    player.play()
                }
            }
            SonoraControlActions.ACTION_PAUSE -> player.pause()
            SonoraControlActions.ACTION_TOGGLE -> {
                if (player.isPlaying) player.pause()
                else if (player.mediaItemCount > 0) {
                    player.prepare()
                    player.play()
                }
            }
            SonoraControlActions.ACTION_NEXT -> {
                if (player.hasNextMediaItem()) player.seekToNextMediaItem()
                else if (player.mediaItemCount > 0) player.seekTo(0, 0L)
            }
            SonoraControlActions.ACTION_PREV -> {
                if (player.currentPosition > 3_000L || !player.hasPreviousMediaItem()) player.seekTo(0L)
                else player.seekToPreviousMediaItem()
            }
            SonoraControlActions.ACTION_ALARM_FIRE -> {
                val playlistId = intent.getLongExtra(SonoraControlActions.EXTRA_ALARM_PLAYLIST_ID, -1L)
                val fadeSec = intent.getIntExtra(SonoraControlActions.EXTRA_ALARM_FADE_SEC, 30)
                triggerAlarmPlayback(playlistId, fadeSec)
            }
        }
        publishWidgetSnapshot()
        return super.onStartCommand(intent, flags, startId)
    }

    private fun triggerAlarmPlayback(playlistId: Long, fadeSec: Int) {
        serviceScope.launch(Dispatchers.IO) {
            val tracks = if (playlistId > 0L) {
                val refs = appContainer.database.phaseDao().getPlaylistTracksSnapshot(playlistId)
                val all = appContainer.database.trackDao().getActiveTracksSnapshot().associateBy { it.fingerprint }
                refs.mapNotNull { all[it.fingerprint] }
            } else {
                appContainer.database.trackDao().getActiveTracksSnapshot().take(25)
            }
            if (tracks.isEmpty()) return@launch
            serviceScope.launch(Dispatchers.Main.immediate) {
                player.setMediaItems(tracks.map { QueueItem.fromTrack(it).toMediaItem() }, 0, 0L)
                player.volume = 0.05f
                player.prepare()
                player.play()
                alarmFadeJob?.cancel()
                val steps = fadeSec.coerceIn(5, 120) * 2
                alarmFadeJob = serviceScope.launch {
                    for (i in 1..steps) {
                        delay(500L)
                        player.volume = (0.05f + 0.95f * (i.toFloat() / steps)).coerceIn(0.05f, 1f)
                    }
                }
            }
        }
    }

    private fun applyPlaybackParams(speed: Float, pitchSemitones: Float, linkSpeedPitch: Boolean) {
        val clampedSpeed = speed.coerceIn(0.25f, 4.0f)
        val pitchFactor = if (linkSpeedPitch) {
            clampedSpeed
        } else {
            2.0.pow(pitchSemitones.coerceIn(-12f, 12f) / 12.0).toFloat()
        }
        player.playbackParameters = PlaybackParameters(clampedSpeed, pitchFactor)
    }

    private fun applyBitPerfectMode(enabled: Boolean) {
        if (!enabled) {
            SonoraDspRuntime.bitPerfectBypassActive = false
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val audioManager = getSystemService(AudioManager::class.java) ?: run {
                SonoraDspRuntime.bitPerfectBypassActive = false
                return
            }
            val usbOut = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                .firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                        it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                }
            if (usbOut == null) {
                SonoraDspRuntime.bitPerfectBypassActive = false
                return
            }
            val attrs = PlatformAudioAttributes.Builder()
                .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            val supported = audioManager.getSupportedMixerAttributes(usbOut)
            val bitPerfectMixer = supported.firstOrNull {
                it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
            }
            val applied = if (bitPerfectMixer != null) {
                runCatching { audioManager.setPreferredMixerAttributes(attrs, usbOut, bitPerfectMixer) }
                    .getOrDefault(false)
            } else false
            SonoraDspRuntime.bitPerfectBypassActive = applied
        } else {
            SonoraDspRuntime.bitPerfectBypassActive = false
        }
    }

    private fun commitActiveTrackPlayEvent() {
        val prev = activeTrackItem ?: return
        val started = activeTrackStartedAtMs
        if (started <= 0L || prev.fingerprint.isBlank()) return
        val elapsedMs = (System.currentTimeMillis() - started).coerceAtLeast(0L)
        if (elapsedMs < 15_000L) return

        activeTrackStartedAtMs = 0L
        serviceScope.launch(Dispatchers.IO) {
            val companion = appContainer.settingsRepository.settingsFlow.first().companion
            if (companion.privateSession) return@launch

            appContainer.database.phaseDao().insertPlayEvent(
                PlayEventEntity(
                    fingerprint = prev.fingerprint,
                    title = prev.title,
                    artist = prev.artist,
                    album = prev.album,
                    genre = "",
                    formatExtension = prev.formatExtension,
                    durationPlayedMs = elapsedMs.coerceAtMost(prev.durationMs.takeIf { it > 0 } ?: elapsedMs)
                )
            )
            val stateDao = appContainer.database.personalStateDao()
            val existing = stateDao.observeState(prev.fingerprint).first()
                ?: TrackPersonalStateEntity(fingerprint = prev.fingerprint)
            stateDao.upsert(
                existing.copy(
                    playCount = existing.playCount + 1,
                    lastPlayedAtMs = System.currentTimeMillis()
                )
            )
            if (companion.scrobbleEnabled) {
                appContainer.database.phaseDao().insertScrobble(
                    ScrobbleQueueEntity(
                        fingerprint = prev.fingerprint,
                        artist = prev.artist,
                        title = prev.title,
                        album = prev.album,
                        startedAtSec = started / 1000L,
                        service = companion.scrobbleService,
                        synced = false
                    )
                )
            }
        }
    }

    private fun publishWidgetSnapshot() {
        val item = player.currentMediaItem?.toQueueItemOrNull(player.currentMediaItemIndex)
        SonoraPlaybackSnapshot.title = item?.title.orEmpty()
        SonoraPlaybackSnapshot.artist = item?.artist.orEmpty()
        SonoraPlaybackSnapshot.isPlaying = player.isPlaying
        SonoraWidgetProvider.updateAll(this)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val current = mediaSession.player
        if (!current.playWhenReady || current.mediaItemCount == 0) {
            commitActiveTrackPlayEvent()
            persistQueueAndSnapshot()
            stopSelf()
        }
    }

    override fun onDestroy() {
        commitActiveTrackPlayEvent()
        persistQueueAndSnapshot()
        alarmFadeJob?.cancel()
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
            commitActiveTrackPlayEvent()
            activeTrackItem = mediaItem?.toQueueItemOrNull(player.currentMediaItemIndex)
            activeTrackStartedAtMs = if (player.isPlaying) System.currentTimeMillis() else 0L
            if (sleepTimerState.waitingForTrackEnd &&
                (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO)
            ) {
                cancelSleepTimerInternal(pausePlayer = true)
            }
            refreshFavoriteForCurrentTrack()
            persistQueueAndSnapshot()
            publishWidgetSnapshot()
        }

        override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
            persistQueueAndSnapshot()
            publishWidgetSnapshot()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                if (activeTrackItem == null) {
                    activeTrackItem = player.currentMediaItem?.toQueueItemOrNull(player.currentMediaItemIndex)
                }
                if (activeTrackStartedAtMs == 0L) activeTrackStartedAtMs = System.currentTimeMillis()
            } else {
                persistQueueAndSnapshot()
            }
            publishWidgetSnapshot()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            updateCustomLayout()
            persistQueueAndSnapshot()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            persistQueueAndSnapshot()
        }

        override fun onPlayerError(error: PlaybackException) {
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
            // Persist resume position for Lecture Mode / long audio
            val activeFp = items.getOrNull(currentIndex)?.fingerprint.orEmpty()
            if (activeFp.isNotBlank() && positionMs > 2_000L) {
                val stateDao = appContainer.database.personalStateDao()
                val existing = stateDao.observeState(activeFp).first()
                    ?: TrackPersonalStateEntity(fingerprint = activeFp)
                stateDao.upsert(existing.copy(lastPositionMs = positionMs))
            }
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
                .add(SonoraSessionCommands.CMD_SET_PARAMS)
                .add(SonoraSessionCommands.CMD_SET_BIT_PERFECT)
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
                SonoraSessionCommands.ACTION_SET_PLAYBACK_PARAMS -> {
                    val speed = args.getFloat(SonoraSessionCommands.EXTRA_SPEED, 1f)
                    val pitch = args.getFloat(SonoraSessionCommands.EXTRA_PITCH_SEMITONES, 0f)
                    val link = args.getBoolean(SonoraSessionCommands.EXTRA_LINK_SPEED_PITCH, false)
                    applyPlaybackParams(speed, pitch, link)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                SonoraSessionCommands.ACTION_SET_BIT_PERFECT -> {
                    val enabled = args.getBoolean(SonoraSessionCommands.EXTRA_BIT_PERFECT, false)
                    applyBitPerfectMode(enabled)
                    val resBundle = Bundle().apply {
                        putBoolean(SonoraSessionCommands.EXTRA_BIT_PERFECT, SonoraDspRuntime.bitPerfectBypassActive)
                    }
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS, resBundle))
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
                fun node(id: String, title: String) = MediaItem.Builder()
                    .setMediaId(id)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle(title)
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .build()
                    )
                    .build()
                return Futures.immediateFuture(
                    LibraryResult.ofItemList(
                        ImmutableList.of(
                            node(SONGS_ID, getString(R.string.lib_tab_songs)),
                            node(ALBUMS_ID, getString(R.string.lib_tab_albums)),
                            node(PLAYLISTS_ID, getString(R.string.lib_tab_playlists))
                        ),
                        params
                    )
                )
            }
            val items = runCatching {
                kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                    val tracks = appContainer.database.trackDao().getActiveTracksSnapshot()
                    when {
                        parentId == SONGS_ID -> tracks.map { QueueItem.fromTrack(it).toMediaItem() }
                        parentId == ALBUMS_ID -> tracks.groupBy { it.album.ifBlank { "Unknown Album" } }
                            .entries.sortedBy { it.key.lowercase() }
                            .map { (album, list) ->
                                MediaItem.Builder()
                                    .setMediaId("$ALBUM_PREFIX$album")
                                    .setMediaMetadata(
                                        MediaMetadata.Builder()
                                            .setTitle(album)
                                            .setSubtitle(list.firstOrNull()?.artist.orEmpty())
                                            .setArtworkUri(AlbumArtResolver.mediaStoreAlbumArtUri(list.firstOrNull()?.albumId))
                                            .setIsBrowsable(true)
                                            .setIsPlayable(false)
                                            .build()
                                    )
                                    .build()
                            }
                        parentId.startsWith(ALBUM_PREFIX) -> {
                            val albumName = parentId.removePrefix(ALBUM_PREFIX)
                            tracks.filter { it.album.ifBlank { "Unknown Album" } == albumName }
                                .sortedWith(compareBy({ it.discNumber ?: 1 }, { it.trackNumber ?: 999 }, { it.title }))
                                .map { QueueItem.fromTrack(it).toMediaItem() }
                        }
                        parentId == PLAYLISTS_ID -> appContainer.database.phaseDao().getAllPlaylistsSnapshot()
                            .map { pl ->
                                MediaItem.Builder()
                                    .setMediaId("$PLAYLIST_PREFIX${pl.id}")
                                    .setMediaMetadata(
                                        MediaMetadata.Builder()
                                            .setTitle(pl.name)
                                            .setIsBrowsable(true)
                                            .setIsPlayable(false)
                                            .build()
                                    )
                                    .build()
                            }
                        parentId.startsWith(PLAYLIST_PREFIX) -> {
                            val plId = parentId.removePrefix(PLAYLIST_PREFIX).toLongOrNull() ?: return@runBlocking emptyList()
                            val refs = appContainer.database.phaseDao().getPlaylistTracksSnapshot(plId)
                            val byFp = tracks.associateBy { it.fingerprint }
                            refs.mapNotNull { byFp[it.fingerprint] }.map { QueueItem.fromTrack(it).toMediaItem() }
                        }
                        else -> emptyList()
                    }
                }
            }.getOrDefault(emptyList())
            return Futures.immediateFuture(
                LibraryResult.ofItemList(ImmutableList.copyOf(items), params)
            )
        }
    }

    companion object {
        private const val ROOT_ID = "sonora_root"
        private const val SONGS_ID = "sonora_songs"
        private const val ALBUMS_ID = "sonora_albums"
        private const val PLAYLISTS_ID = "sonora_playlists"
        private const val ALBUM_PREFIX = "sonora_album:"
        private const val PLAYLIST_PREFIX = "sonora_playlist:"
    }
}
