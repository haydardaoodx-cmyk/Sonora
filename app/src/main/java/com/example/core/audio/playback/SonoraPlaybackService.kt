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
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.core.audio.UsbBitPerfectManager
import com.example.core.audio.dsp.DspConfig
import com.example.core.audio.dsp.SonoraDspAudioProcessor
import com.example.core.audio.dsp.SonoraDspCore
import com.example.core.audio.dsp.SonoraDspRuntime
import com.example.core.companion.SonoraControlActions
import com.example.core.companion.SonoraPlaybackSnapshot
import com.example.core.companion.SonoraWidgetProvider
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.PlaybackSnapshotEntity
import com.example.core.library.data.db.ScrobbleQueueEntity
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.prefs.AudioPreferences
import com.example.core.library.data.prefs.HeadphoneBehavior
import com.example.core.library.data.prefs.SettingsRepository
import com.example.core.ui.AlbumArtResolver
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.pow

object SonoraSessionCommands {
    const val ACTION_TOGGLE_FAVORITE = "com.aistudio.sonora.ACTION_TOGGLE_FAVORITE"
    const val ACTION_CYCLE_SHUFFLE = "com.aistudio.sonora.ACTION_CYCLE_SHUFFLE"
    const val ACTION_START_SLEEP_TIMER = "com.aistudio.sonora.ACTION_START_SLEEP_TIMER"
    const val ACTION_EXTEND_SLEEP_TIMER = "com.aistudio.sonora.ACTION_EXTEND_SLEEP_TIMER"
    const val ACTION_CANCEL_SLEEP_TIMER = "com.aistudio.sonora.ACTION_CANCEL_SLEEP_TIMER"
    const val ACTION_GET_SLEEP_STATE = "com.aistudio.sonora.ACTION_GET_SLEEP_STATE"
    const val ACTION_SET_PLAYBACK_PARAMS = "com.aistudio.sonora.ACTION_SET_PLAYBACK_PARAMS"
    const val ACTION_SET_BIT_PERFECT = "com.aistudio.sonora.ACTION_SET_BIT_PERFECT"
    const val ACTION_FADE_TOGGLE_PLAY = "com.aistudio.sonora.ACTION_FADE_TOGGLE_PLAY"
    const val ACTION_FADE_SEEK = "com.aistudio.sonora.ACTION_FADE_SEEK"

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
    const val EXTRA_SEEK_POS_MS = "seek_pos_ms"

    const val EXTRA_INSTANCE_ID = "instance_id"
    const val EXTRA_TRACK_ID = "track_id"
    const val EXTRA_FINGERPRINT = "fingerprint"
    const val EXTRA_FILE_PATH = "file_path"
    const val EXTRA_FORMAT = "format"
    const val EXTRA_DURATION_MS = "duration_ms"
    const val EXTRA_ALBUM_ID = "album_id"
    const val EXTRA_SAMPLE_RATE = "sample_rate"
    const val EXTRA_BITRATE = "bitrate"
    const val EXTRA_YEAR = "year"
    const val EXTRA_DATE_ADDED = "date_added"
    const val EXTRA_LAST_MODIFIED = "last_modified"

    val CMD_FAVORITE = SessionCommand(ACTION_TOGGLE_FAVORITE, Bundle.EMPTY)
    val CMD_SHUFFLE = SessionCommand(ACTION_CYCLE_SHUFFLE, Bundle.EMPTY)
    val CMD_START_SLEEP = SessionCommand(ACTION_START_SLEEP_TIMER, Bundle.EMPTY)
    val CMD_EXTEND_SLEEP = SessionCommand(ACTION_EXTEND_SLEEP_TIMER, Bundle.EMPTY)
    val CMD_CANCEL_SLEEP = SessionCommand(ACTION_CANCEL_SLEEP_TIMER, Bundle.EMPTY)
    val CMD_GET_SLEEP = SessionCommand(ACTION_GET_SLEEP_STATE, Bundle.EMPTY)
    val CMD_SET_PARAMS = SessionCommand(ACTION_SET_PLAYBACK_PARAMS, Bundle.EMPTY)
    val CMD_SET_BIT_PERFECT = SessionCommand(ACTION_SET_BIT_PERFECT, Bundle.EMPTY)
    val CMD_FADE_TOGGLE_PLAY = SessionCommand(ACTION_FADE_TOGGLE_PLAY, Bundle.EMPTY)
    val CMD_FADE_SEEK = SessionCommand(ACTION_FADE_SEEK, Bundle.EMPTY)
}

fun QueueItem.toMediaItem(): MediaItem {
    val safeUri = contentUri.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() }
        ?: Uri.EMPTY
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
        year?.let { putInt(SonoraSessionCommands.EXTRA_YEAR, it) }
        putLong(SonoraSessionCommands.EXTRA_DATE_ADDED, dateAddedEpochSec)
        putLong(SonoraSessionCommands.EXTRA_LAST_MODIFIED, lastModifiedMs)
    }
    val metadata = MediaMetadata.Builder()
        .setTitle(title.ifBlank { "Track" })
        .setArtist(artist.ifBlank { null })
        .setAlbumTitle(album.ifBlank { null })
        .setArtworkUri(artworkUri)
        .setIsBrowsable(false)
        .setIsPlayable(true)
        .setExtras(extras)
        .build()

    return MediaItem.Builder()
        .setMediaId("$instanceId:$trackId")
        .setUri(safeUri)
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
    val year = if (extras != null && extras.containsKey(SonoraSessionCommands.EXTRA_YEAR)) {
        extras.getInt(SonoraSessionCommands.EXTRA_YEAR).takeIf { it > 0 }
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
        bitrateKbps = bitrate,
        year = year,
        dateAddedEpochSec = extras?.getLong(SonoraSessionCommands.EXTRA_DATE_ADDED, 0L) ?: 0L,
        lastModifiedMs = extras?.getLong(SonoraSessionCommands.EXTRA_LAST_MODIFIED, 0L) ?: 0L
    )
}

/**
 * Background Media3 [MediaLibraryService] (extends [MediaSessionService]) hosting ExoPlayer
 * on the main thread with async DB operations (zero runBlocking), infinite-error-loop guard,
 * debounced snapshot/queue persistence for 10,000+ track libraries, audio focus,
 * headphone unplug handling, and safe widget updates.
 */
@OptIn(UnstableApi::class)
@AndroidEntryPoint
class SonoraPlaybackService : MediaLibraryService() {

    @Inject lateinit var database: SonoraDatabase
    @Inject lateinit var settingsRepository: SettingsRepository

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private lateinit var crossfadePlayer: ExoPlayer
    private lateinit var mediaSession: MediaLibrarySession
    private var snapshotLoopJob: Job? = null
    private var queuePersistJob: Job? = null
    private var sleepJob: Job? = null
    private var alarmFadeJob: Job? = null
    private var volumeFadeJob: Job? = null
    private var crossfadeJob: Job? = null
    private var crossfadeMonitorJob: Job? = null
    private var crossfadeInProgressForIndex: Int = -1
    private var expectingCrossfadeTransition: Boolean = false
    private var currentAudioPrefs: AudioPreferences = AudioPreferences()
    private var currentFavorite: Boolean = false
    private var sleepTimerState: SleepTimerState = SleepTimerState()
    private var activeTrackStartedAtMs: Long = 0L
    private var activeTrackItem: QueueItem? = null
    private var consecutiveErrorCount: Int = 0
    private var isQueueDirty: Boolean = false
    private var userInitiatedPlayback: Boolean = false
    private var activeTrackAccumulatedMs: Long = 0L
    private var activeTrackPlayCounted: Boolean = false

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

        // Secondary player dedicated to overlapping dual-player crossfades (never requests audio focus).
        crossfadePlayer = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus = */ false)
            .build()
        crossfadePlayer.addListener(object : Player.Listener {
            override fun onPlayerError(error: PlaybackException) {
                runCatching { crossfadePlayer.stop(); crossfadePlayer.clearMediaItems() }
                SonoraDspRuntime.transitionFilterAmount = 0f
                player.volume = targetBaseVolume()
            }
        })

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
        restorePersistedQueueIfEnabled()
        observeHeadphoneSetting()
        startPeriodicSnapshotJob()
        startCrossfadeMonitorJob()
    }

    private fun observeHeadphoneSetting() {
        serviceScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                currentAudioPrefs = settings.audioPreferences
                val pauseOnUnplug = settings.audioPreferences.headphoneBehavior == HeadphoneBehavior.PAUSE_ON_UNPLUG
                player.setHandleAudioBecomingNoisy(pauseOnUnplug)
                if (SonoraDspRuntime.bitPerfectBypassActive) {
                    cancelActiveCrossfadeAndRestore()
                }
            }
        }
    }

    private fun isFadeActive(): Boolean =
        !SonoraDspRuntime.bitPerfectBypassActive &&
            (currentAudioPrefs.fadeOnPlayPauseSeek || currentAudioPrefs.transitionMode == "fade_only")

    private fun isCrossfadeActive(): Boolean =
        !SonoraDspRuntime.bitPerfectBypassActive &&
            (currentAudioPrefs.transitionMode == "crossfade" || currentAudioPrefs.transitionMode == "dj_filter") &&
            currentAudioPrefs.crossfadeMs >= 500 &&
            !sleepTimerState.waitingForTrackEnd

    private fun targetBaseVolume(): Float = sleepTimerState.volumeMultiplier()

    private fun cancelActiveCrossfadeAndRestore() {
        crossfadeJob?.cancel()
        crossfadeJob = null
        expectingCrossfadeTransition = false
        crossfadeInProgressForIndex = -1
        runCatching { crossfadePlayer.stop(); crossfadePlayer.clearMediaItems() }
        SonoraDspRuntime.transitionFilterAmount = 0f
        player.volume = targetBaseVolume()
    }

    private fun togglePlayWithOptionalFade() {
        if (player.isPlaying) {
            cancelActiveCrossfadeAndRestore()
            if (!isFadeActive()) {
                player.pause()
                player.volume = targetBaseVolume()
                return
            }
            val durMs = currentAudioPrefs.fadeDurationMs.coerceIn(100, 2000).toLong()
            val curve = currentAudioPrefs.crossfadeCurve
            val startVol = player.volume.coerceAtLeast(0.05f)
            volumeFadeJob?.cancel()
            volumeFadeJob = serviceScope.launch {
                val steps = (durMs / 25L).coerceIn(4L, 60L).toInt()
                val stepDelay = durMs / steps
                for (i in 1..steps) {
                    val t = i.toFloat() / steps
                    val (outGain, _) = SonoraDspCore.crossfadeGains(t, curve)
                    player.volume = (startVol * outGain).coerceIn(0f, 1f)
                    delay(stepDelay)
                }
                player.pause()
                player.volume = targetBaseVolume()
            }
        } else if (player.mediaItemCount > 0) {
            userInitiatedPlayback = true
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            if (!isFadeActive()) {
                player.volume = targetBaseVolume()
                player.play()
                return
            }
            val durMs = currentAudioPrefs.fadeDurationMs.coerceIn(100, 2000).toLong()
            val curve = currentAudioPrefs.crossfadeCurve
            val endVol = targetBaseVolume()
            volumeFadeJob?.cancel()
            player.volume = 0f
            player.play()
            volumeFadeJob = serviceScope.launch {
                val steps = (durMs / 25L).coerceIn(4L, 60L).toInt()
                val stepDelay = durMs / steps
                for (i in 1..steps) {
                    val t = i.toFloat() / steps
                    val (_, inGain) = SonoraDspCore.crossfadeGains(t, curve)
                    player.volume = (endVol * inGain).coerceIn(0f, 1f)
                    delay(stepDelay)
                }
                player.volume = targetBaseVolume()
            }
        }
    }

    private fun seekWithOptionalFade(targetPosMs: Long) {
        val clamped = targetPosMs.coerceAtLeast(0L)
        if (!player.isPlaying || !isFadeActive()) {
            player.seekTo(clamped)
            return
        }
        val halfDur = (currentAudioPrefs.fadeDurationMs.coerceIn(100, 1200) / 2L).coerceAtLeast(60L)
        val curve = currentAudioPrefs.crossfadeCurve
        volumeFadeJob?.cancel()
        volumeFadeJob = serviceScope.launch {
            val steps = (halfDur / 20L).coerceIn(3L, 20L).toInt()
            val stepDelay = halfDur / steps
            val startVol = player.volume.coerceAtLeast(0.05f)
            for (i in 1..steps) {
                val (outGain, _) = SonoraDspCore.crossfadeGains(i.toFloat() / steps, curve)
                player.volume = (startVol * outGain).coerceIn(0f, 1f)
                delay(stepDelay)
            }
            player.seekTo(clamped)
            val endVol = targetBaseVolume()
            for (i in 1..steps) {
                val (_, inGain) = SonoraDspCore.crossfadeGains(i.toFloat() / steps, curve)
                player.volume = (endVol * inGain).coerceIn(0f, 1f)
                delay(stepDelay)
            }
            player.volume = targetBaseVolume()
        }
    }

    private fun startCrossfadeMonitorJob() {
        crossfadeMonitorJob?.cancel()
        crossfadeMonitorJob = serviceScope.launch {
            while (isActive) {
                delay(250L)
                if (!player.isPlaying || !isCrossfadeActive() || crossfadeJob?.isActive == true) continue
                val dur = player.duration
                if (dur <= 3_000L || !player.hasNextMediaItem()) continue
                val pos = player.currentPosition
                val xfMs = currentAudioPrefs.crossfadeMs.coerceIn(1000, 12000).toLong()
                val remaining = dur - pos
                val curIdx = player.currentMediaItemIndex
                if (remaining in 180L..xfMs && crossfadeInProgressForIndex != curIdx) {
                    val outgoingItem = player.currentMediaItem ?: continue
                    crossfadeInProgressForIndex = curIdx
                    beginDualPlayerCrossfade(outgoingItem, pos, remaining.coerceAtLeast(400L))
                }
            }
        }
    }

    private fun beginDualPlayerCrossfade(outgoingItem: MediaItem, outgoingPosMs: Long, fadeDurMs: Long) {
        val useDjFilter = currentAudioPrefs.transitionMode == "dj_filter"
        val curve = currentAudioPrefs.crossfadeCurve
        crossfadeJob?.cancel()
        volumeFadeJob?.cancel()
        val startedOutgoing = runCatching {
            crossfadePlayer.setMediaItem(outgoingItem, outgoingPosMs)
            crossfadePlayer.volume = targetBaseVolume()
            crossfadePlayer.playbackParameters = player.playbackParameters
            crossfadePlayer.prepare()
            crossfadePlayer.play()
            true
        }.getOrDefault(false)
        if (!startedOutgoing) {
            cancelActiveCrossfadeAndRestore()
            return
        }

        expectingCrossfadeTransition = true
        player.volume = 0f
        player.seekToNextMediaItem()
        player.play()

        crossfadeJob = serviceScope.launch {
            try {
                val steps = (fadeDurMs / 40L).coerceIn(10L, 250L).toInt()
                val stepDelay = (fadeDurMs / steps).coerceAtLeast(25L)
                for (i in 1..steps) {
                    val t = i.toFloat() / steps
                    val (outGain, inGain) = SonoraDspCore.crossfadeGains(t, curve)
                    val base = targetBaseVolume()
                    crossfadePlayer.volume = (base * outGain).coerceIn(0f, 1f)
                    player.volume = (base * inGain).coerceIn(0f, 1f)
                    if (useDjFilter) {
                        val bell = kotlin.math.sin(t * Math.PI).toFloat()
                        SonoraDspRuntime.transitionFilterAmount = bell * 0.85f
                    }
                    delay(stepDelay)
                }
            } finally {
                expectingCrossfadeTransition = false
                SonoraDspRuntime.transitionFilterAmount = 0f
                player.volume = targetBaseVolume()
                runCatching { crossfadePlayer.stop(); crossfadePlayer.clearMediaItems() }
                crossfadeInProgressForIndex = -1
            }
        }
    }

    private fun loadPersistedAudioSettings() {
        serviceScope.launch {
            val prefs = withContext(Dispatchers.IO) {
                settingsRepository.settingsFlow.first().audioPreferences
            }
            if (prefs.dspStateJson.isNotBlank()) {
                SonoraDspRuntime.updateConfig(DspConfig.fromJson(prefs.dspStateJson))
            }
            applyPlaybackParams(prefs.speed, prefs.pitchSemitones, prefs.linkSpeedAndPitch)
            applyBitPerfectMode(prefs.usbBitPerfectEnabled)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            SonoraControlActions.ACTION_PLAY -> {
                if (player.mediaItemCount > 0) {
                    userInitiatedPlayback = true
                    player.prepare()
                    player.play()
                }
            }
            SonoraControlActions.ACTION_PAUSE -> player.pause()
            SonoraControlActions.ACTION_TOGGLE -> {
                if (player.isPlaying) {
                    player.pause()
                } else if (player.mediaItemCount > 0) {
                    userInitiatedPlayback = true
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
        serviceScope.launch {
            val tracks = withContext(Dispatchers.IO) {
                if (playlistId > 0L) {
                    val refs = database.phaseDao().getPlaylistTracksSnapshot(playlistId)
                    val all = database.trackDao().getActiveTracksSnapshot().associateBy { it.fingerprint }
                    refs.mapNotNull { all[it.fingerprint] }
                } else {
                    database.trackDao().getActiveTracksSnapshot().take(25)
                }
            }
            if (tracks.isEmpty()) return@launch
            userInitiatedPlayback = true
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
        val sampleRate = player.currentMediaItem?.mediaMetadata?.extras
            ?.getInt(SonoraSessionCommands.EXTRA_SAMPLE_RATE, 0)?.takeIf { it > 0 }
        val status = UsbBitPerfectManager.queryAndApply(
            context = this,
            requestEnable = enabled,
            preferredSampleRateHz = sampleRate
        )
        SonoraDspRuntime.bitPerfectBypassActive = status.confirmedActive
    }

    private fun shouldCountPlay(elapsedMs: Long, trackDurationMs: Long): Boolean {
        val thresholdSecMs = currentAudioPrefs.listenThresholdSeconds.coerceIn(5, 300) * 1000L
        val thresholdPct = currentAudioPrefs.listenThresholdPercent.coerceIn(10, 100)
        val meetsSeconds = elapsedMs >= thresholdSecMs
        val meetsPercent = trackDurationMs > 0L && elapsedMs * 100L >= trackDurationMs * thresholdPct
        return when (currentAudioPrefs.listenThresholdMode) {
            "seconds" -> meetsSeconds
            "percent" -> meetsPercent
            else -> meetsSeconds || meetsPercent
        }
    }

    private fun commitActiveTrackPlayEvent() {
        val prev = activeTrackItem ?: return
        val started = activeTrackStartedAtMs
        val elapsedMs = (activeTrackAccumulatedMs + if (started > 0L) (System.currentTimeMillis() - started).coerceAtLeast(0L) else 0L)
        if (prev.fingerprint.isBlank() || activeTrackPlayCounted || !shouldCountPlay(elapsedMs, prev.durationMs)) {
            return
        }

        activeTrackPlayCounted = true
        activeTrackStartedAtMs = 0L
        val recordedStart = if (started > 0L) started else System.currentTimeMillis() - elapsedMs
        serviceScope.launch(Dispatchers.IO) {
            val companion = settingsRepository.settingsFlow.first().companion
            if (companion.privateSession) return@launch

            database.phaseDao().insertPlayEvent(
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
            val stateDao = database.personalStateDao()
            val existing = stateDao.observeState(prev.fingerprint).first()
                ?: TrackPersonalStateEntity(fingerprint = prev.fingerprint)
            stateDao.upsert(
                existing.copy(
                    playCount = existing.playCount + 1,
                    lastPlayedAtMs = System.currentTimeMillis()
                )
            )
            if (companion.scrobbleEnabled) {
                database.phaseDao().insertScrobble(
                    ScrobbleQueueEntity(
                        fingerprint = prev.fingerprint,
                        artist = prev.artist,
                        title = prev.title,
                        album = prev.album,
                        startedAtSec = recordedStart / 1000L,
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
        runCatching { SonoraWidgetProvider.updateAll(this) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val current = mediaSession.player
        if (!current.playWhenReady || current.mediaItemCount == 0) {
            cancelActiveCrossfadeAndRestore()
            volumeFadeJob?.cancel()
            commitActiveTrackPlayEvent()
            persistSnapshotNow()
            flushQueueIfDirty()
            stopSelf()
        }
    }

    override fun onDestroy() {
        commitActiveTrackPlayEvent()
        persistSnapshotNow()
        flushQueueIfDirty()
        alarmFadeJob?.cancel()
        volumeFadeJob?.cancel()
        crossfadeJob?.cancel()
        crossfadeMonitorJob?.cancel()
        sleepJob?.cancel()
        snapshotLoopJob?.cancel()
        queuePersistJob?.cancel()
        SonoraDspRuntime.transitionFilterAmount = 0f
        player.removeListener(playerListener)
        mediaSession.release()
        crossfadePlayer.release()
        player.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (expectingCrossfadeTransition) {
                expectingCrossfadeTransition = false
            } else if (crossfadeJob?.isActive == true) {
                // User manually switched track or playlist mid-crossfade: stop outgoing tail cleanly.
                cancelActiveCrossfadeAndRestore()
            }
            commitActiveTrackPlayEvent()
            activeTrackItem = mediaItem?.toQueueItemOrNull(player.currentMediaItemIndex)
            activeTrackAccumulatedMs = 0L
            activeTrackPlayCounted = false
            activeTrackStartedAtMs = if (player.isPlaying) System.currentTimeMillis() else 0L
            if (sleepTimerState.waitingForTrackEnd && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                cancelSleepTimerInternal(pausePlayer = true)
            }
            refreshFavoriteForCurrentTrack()
            persistSnapshotNow()
            publishWidgetSnapshot()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                consecutiveErrorCount = 0
            }
        }

        override fun onTimelineChanged(timeline: Timeline, reason: Int) {
            isQueueDirty = true
            scheduleQueuePersist()
            publishWidgetSnapshot()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK || reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT) {
                // Flush real elapsed time BEFORE the seek jump, then reset wall clock so seeking never counts!
                if (player.isPlaying && activeTrackStartedAtMs > 0L) {
                    activeTrackAccumulatedMs += (System.currentTimeMillis() - activeTrackStartedAtMs).coerceAtLeast(0L)
                    activeTrackStartedAtMs = System.currentTimeMillis()
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                consecutiveErrorCount = 0
                if (activeTrackItem == null) {
                    activeTrackItem = player.currentMediaItem?.toQueueItemOrNull(player.currentMediaItemIndex)
                }
                if (activeTrackStartedAtMs == 0L) activeTrackStartedAtMs = System.currentTimeMillis()
            } else {
                if (activeTrackStartedAtMs > 0L) {
                    activeTrackAccumulatedMs += (System.currentTimeMillis() - activeTrackStartedAtMs).coerceAtLeast(0L)
                    activeTrackStartedAtMs = 0L
                    commitActiveTrackPlayEvent()
                }
                persistSnapshotNow()
            }
            publishWidgetSnapshot()
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            updateCustomLayout()
            persistSnapshotNow()
        }

        override fun onRepeatModeChanged(repeatMode: Int) {
            persistSnapshotNow()
        }

        override fun onPlayerError(error: PlaybackException) {
            consecutiveErrorCount++
            val maxAttempts = player.mediaItemCount.coerceAtMost(5)
            // Stop gracefully instead of looping forever when files are corrupt/deleted
            if (player.mediaItemCount <= 1 || consecutiveErrorCount >= maxAttempts || !player.hasNextMediaItem()) {
                consecutiveErrorCount = 0
                player.pause()
                return
            }
            player.seekToNextMediaItem()
            player.prepare()
            player.play()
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
        serviceScope.launch {
            val fav = withContext(Dispatchers.IO) {
                database.personalStateDao().observeState(fp).first()?.isFavorite ?: false
            }
            if (fav != currentFavorite) {
                currentFavorite = fav
                updateCustomLayout()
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
            val dao = database.personalStateDao()
            val existing = dao.observeState(fp).first() ?: TrackPersonalStateEntity(fingerprint = fp)
            dao.upsert(existing.copy(isFavorite = newFav))
        }
    }

    private fun restorePersistedQueueIfEnabled() {
        serviceScope.launch {
            val resumeEnabled = withContext(Dispatchers.IO) {
                settingsRepository.settingsFlow.first().audioPreferences.resumeOnRestart
            }
            if (!resumeEnabled) return@launch

            val (savedItems, snapshot) = withContext(Dispatchers.IO) {
                val queueDao = database.queueDao()
                queueDao.getQueueSnapshot() to queueDao.getSnapshot()
            }
            if (savedItems.isEmpty() || userInitiatedPlayback || player.mediaItemCount > 0) return@launch

            val mediaItems = savedItems.mapNotNull { entity ->
                entity.contentUri.takeIf { it.isNotBlank() }?.let { QueueItem.fromEntity(entity).toMediaItem() }
            }
            if (mediaItems.isEmpty()) return@launch

            val startIdx = (snapshot?.currentQueueIndex ?: 0).coerceIn(0, mediaItems.lastIndex)
            val startPos = (snapshot?.positionMs ?: 0L).coerceAtLeast(0L)
            val repeatMode = when (SonoraRepeatMode.fromId(snapshot?.repeatMode)) {
                SonoraRepeatMode.OFF,
                SonoraRepeatMode.STOP_AFTER_TRACK,
                SonoraRepeatMode.STOP_AFTER_QUEUE -> Player.REPEAT_MODE_OFF
                SonoraRepeatMode.ALL -> Player.REPEAT_MODE_ALL
                SonoraRepeatMode.ONE,
                SonoraRepeatMode.REPEAT_N -> Player.REPEAT_MODE_ONE
            }
            val shuffleEnabled = SonoraShuffleMode.fromId(snapshot?.shuffleMode) != SonoraShuffleMode.OFF

            player.setMediaItems(mediaItems, startIdx, startPos)
            player.repeatMode = repeatMode
            player.shuffleModeEnabled = shuffleEnabled
            player.prepare()
            isQueueDirty = false
            refreshFavoriteForCurrentTrack()
            publishWidgetSnapshot()
        }
    }

    private fun startPeriodicSnapshotJob() {
        snapshotLoopJob?.cancel()
        snapshotLoopJob = serviceScope.launch {
            while (isActive) {
                delay(5_000L)
                if (player.isPlaying) {
                    if (!activeTrackPlayCounted) {
                        commitActiveTrackPlayEvent()
                    }
                    persistSnapshotNow()
                }
            }
        }
    }

    private fun persistSnapshotNow() {
        if (player.mediaItemCount == 0) return
        val currentIndex = player.currentMediaItemIndex.coerceAtLeast(0)
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val shuffleStr = if (player.shuffleModeEnabled) "random" else "off"
        val repeatStr = when (player.repeatMode) {
            Player.REPEAT_MODE_ALL -> "all"
            Player.REPEAT_MODE_ONE -> "one"
            else -> "off"
        }
        val activeFp = player.currentMediaItem?.mediaMetadata?.extras
            ?.getString(SonoraSessionCommands.EXTRA_FINGERPRINT).orEmpty()

        serviceScope.launch(Dispatchers.IO) {
            database.queueDao().saveSnapshot(
                PlaybackSnapshotEntity(
                    id = 1,
                    currentQueueIndex = currentIndex,
                    positionMs = positionMs,
                    shuffleMode = shuffleStr,
                    repeatMode = repeatStr
                )
            )
            if (activeFp.isNotBlank() && positionMs > 2_000L) {
                val stateDao = database.personalStateDao()
                val existing = stateDao.observeState(activeFp).first()
                    ?: TrackPersonalStateEntity(fingerprint = activeFp)
                stateDao.upsert(existing.copy(lastPositionMs = positionMs))
            }
        }
    }

    private fun scheduleQueuePersist() {
        queuePersistJob?.cancel()
        queuePersistJob = serviceScope.launch {
            delay(750L)
            flushQueueIfDirty()
        }
    }

    private fun flushQueueIfDirty() {
        if (!isQueueDirty) return
        isQueueDirty = false
        val count = player.mediaItemCount.coerceAtMost(MAX_PERSISTED_QUEUE)
        val items = buildList(count) {
            for (i in 0 until count) {
                player.getMediaItemAt(i).toQueueItemOrNull(i)?.toEntity(i)?.let(this::add)
            }
        }
        serviceScope.launch(Dispatchers.IO) {
            database.queueDao().replaceQueue(items)
        }
    }

    private fun startSleepTimer(minutes: Int, finishCurrentTrack: Boolean) {
        sleepJob?.cancel()
        val fadeSec = if (SonoraDspRuntime.bitPerfectBypassActive) 0 else currentAudioPrefs.sleepFadeSec.coerceIn(5, 60)
        sleepTimerState = SleepTimerState.start(minutes, finishCurrentTrack, fadeOutSeconds = fadeSec)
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
                .add(SonoraSessionCommands.CMD_FADE_TOGGLE_PLAY)
                .add(SonoraSessionCommands.CMD_FADE_SEEK)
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
                SonoraSessionCommands.ACTION_FADE_TOGGLE_PLAY -> {
                    togglePlayWithOptionalFade()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                SonoraSessionCommands.ACTION_FADE_SEEK -> {
                    val pos = args.getLong(SonoraSessionCommands.EXTRA_SEEK_POS_MS, player.currentPosition)
                    seekWithOptionalFade(pos)
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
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

            // Asynchronous DB query — never block the main/binder thread!
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch(Dispatchers.IO) {
                val result = runCatching {
                    val tracks = database.trackDao().getActiveTracksSnapshot()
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
                        parentId == PLAYLISTS_ID -> database.phaseDao().getAllPlaylistsSnapshot()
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
                            val plId = parentId.removePrefix(PLAYLIST_PREFIX).toLongOrNull() ?: return@runCatching emptyList()
                            val refs = database.phaseDao().getPlaylistTracksSnapshot(plId)
                            val byFp = tracks.associateBy { it.fingerprint }
                            refs.mapNotNull { byFp[it.fingerprint] }.map { QueueItem.fromTrack(it).toMediaItem() }
                        }
                        else -> emptyList()
                    }
                }.getOrDefault(emptyList())

                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(result), params))
            }
            return future
        }
    }

    companion object {
        private const val MAX_PERSISTED_QUEUE = 2_000
        private const val ROOT_ID = "sonora_root"
        private const val SONGS_ID = "sonora_songs"
        private const val ALBUMS_ID = "sonora_albums"
        private const val PLAYLISTS_ID = "sonora_playlists"
        private const val ALBUM_PREFIX = "sonora_album:"
        private const val PLAYLIST_PREFIX = "sonora_playlist:"
    }
}
