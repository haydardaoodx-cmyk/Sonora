package com.example.ui

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.example.core.audio.dsp.DspConfig
import com.example.core.audio.dsp.SonoraDspRuntime
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.prefs.SettingsRepository
import com.example.core.companion.BackupManager
import com.example.core.companion.BackupPreview
import com.example.core.companion.DiscoveryAndExtras
import com.example.core.companion.HomeMix
import com.example.core.companion.ListeningStatsReport
import com.example.core.companion.SimilarTrackPick
import com.example.core.companion.SonoraAlarmScheduler
import com.example.core.companion.StatsEngine
import com.example.core.designsystem.ThemeConfig
import com.example.core.library.data.db.AlarmEntity
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.EqPresetEntity
import com.example.core.library.data.db.LyricsEntity
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.PlaylistEntity
import com.example.core.library.data.db.PlaylistFolderEntity
import com.example.core.library.data.db.PlaylistMetaEntity
import com.example.core.library.data.db.PlaylistTrackCrossRef
import com.example.core.library.data.db.RecentSearchEntity
import com.example.core.library.data.db.ScrobbleQueueEntity
import com.example.core.library.data.db.TagEditHistoryEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.TrackTagCrossRef
import com.example.core.library.playlists.PlaylistFileFormat
import com.example.core.library.playlists.PlaylistFormats
import com.example.core.library.playlists.SmartEvalContext
import com.example.core.library.playlists.SmartPlaylistEngine
import com.example.core.library.playlists.SmartPlaylistSpec
import com.example.core.library.search.TextNormalizer
import com.example.core.library.tags.TagEditDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.nio.ByteOrder

/**
 * Modular companion hub owned by [SonoraViewModel] to keep ViewModel files concise.
 * Hosts flows and actions for playlist management, search history, tags/moods/notes,
 * safe tag editing with undo, smart playlists, DSP presets, lyrics, stats, backup,
 * bookmarks, alarms, scrobbling, play similar, auto-mix, and safe WAV ringtone cutting.
 */
class SonoraCompanionHub(
    private val database: SonoraDatabase,
    private val settingsRepo: SettingsRepository,
    private val appContext: Context,
    private val scope: CoroutineScope
) {
    private val phaseDao = database.phaseDao()
    private val trackDao = database.trackDao()
    private val personalDao = database.personalStateDao()
    private val playlistDao = database.playlistDao()
    private val tagAndMoodDao = database.tagAndMoodDao()

    // Live DSP telemetry
    val dspConfig: StateFlow<DspConfig> = SonoraDspRuntime.config
    val spectrum: StateFlow<FloatArray> = SonoraDspRuntime.spectrum
    val waveform: StateFlow<FloatArray> = SonoraDspRuntime.waveform

    // Database flows
    val personalStates: StateFlow<List<TrackPersonalStateEntity>> = personalDao.observeAllStates()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistFolders: StateFlow<List<PlaylistFolderEntity>> = phaseDao.observePlaylistFolders()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlistMeta: StateFlow<List<PlaylistMetaEntity>> = phaseDao.observePlaylistMeta()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentSearches: StateFlow<List<RecentSearchEntity>> = phaseDao.observeRecentSearches()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trackTags: StateFlow<List<TrackTagCrossRef>> = phaseDao.observeAllTrackTags()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val trackMoods: StateFlow<List<TrackMoodCrossRef>> = phaseDao.observeAllTrackMoods()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allNotes: StateFlow<List<NoteEntity>> = phaseDao.observeAllNotes()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val tagEditHistory: StateFlow<List<TagEditHistoryEntity>> = phaseDao.observeTagEditHistory()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val eqPresets: StateFlow<List<EqPresetEntity>> = phaseDao.observeEqPresets()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playEvents: StateFlow<List<PlayEventEntity>> = phaseDao.observePlayEvents()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val alarms: StateFlow<List<AlarmEntity>> = phaseDao.observeAlarms()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val scrobbleQueue: StateFlow<List<ScrobbleQueueEntity>> = phaseDao.observeScrobbleQueue()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    val statsReport: StateFlow<ListeningStatsReport> = playEvents
        .map { StatsEngine.compute(it) }
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), ListeningStatsReport())

    val homeMixes: StateFlow<List<HomeMix>> = combine(
        trackDao.observeAllTracks(),
        personalStates
    ) { tracks, states ->
        DiscoveryAndExtras.buildHomeMixes(tracks, states.associateBy { it.fingerprint })
    }.stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun observeLyrics(fingerprint: String): Flow<LyricsEntity?> = phaseDao.observeLyrics(fingerprint)
    fun observeNotesFor(type: String, key: String): Flow<List<NoteEntity>> = phaseDao.observeNotesFor(type, key)
    fun observeBookmarks(fingerprint: String): Flow<List<BookmarkEntity>> = phaseDao.observeBookmarks(fingerprint)
    fun observePlaylistTrackRefs(playlistId: Long): Flow<List<PlaylistTrackCrossRef>> =
        phaseDao.observePlaylistTracks(playlistId)

    val allPlaylistTrackRefs: StateFlow<List<PlaylistTrackCrossRef>> = phaseDao.observeAllPlaylistTracks()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Phase 3: Playlists & Folders & Import/Export ---
    fun createPlaylistWithMeta(
        name: String,
        description: String = "",
        colorArgb: Long = 0xFFFF9B66,
        folderId: Long? = null,
        isSmart: Boolean = false,
        smartRuleJson: String? = null
    ) {
        scope.launch(Dispatchers.IO) {
            val clean = name.trim()
            if (clean.isEmpty()) return@launch
            val id = playlistDao.insertPlaylist(
                PlaylistEntity(
                    name = clean,
                    description = description.trim(),
                    isSmart = isSmart,
                    smartRuleJson = smartRuleJson
                )
            )
            phaseDao.upsertPlaylistMeta(
                PlaylistMetaEntity(playlistId = id, folderId = folderId, coverColorArgb = colorArgb)
            )
        }
    }

    fun updatePlaylistDetails(id: Long, name: String, description: String, isPinned: Boolean, colorArgb: Long, folderId: Long?) {
        scope.launch(Dispatchers.IO) {
            phaseDao.updatePlaylist(id, name.trim(), description.trim(), isPinned, System.currentTimeMillis())
            phaseDao.upsertPlaylistMeta(PlaylistMetaEntity(playlistId = id, folderId = folderId, coverColorArgb = colorArgb))
        }
    }

    fun createPlaylistFolder(name: String) {
        scope.launch(Dispatchers.IO) {
            if (name.isNotBlank()) phaseDao.insertPlaylistFolder(PlaylistFolderEntity(name = name.trim()))
        }
    }

    fun addTracksToPlaylist(playlistId: Long, tracks: List<TrackEntity>, onResult: (added: Int, skippedDuplicates: Int) -> Unit = { _, _ -> }) {
        scope.launch(Dispatchers.IO) {
            val existing = phaseDao.getPlaylistTracksSnapshot(playlistId)
            val existingFps = existing.map { it.fingerprint }.toSet()
            val newTracks = tracks.filter { it.fingerprint !in existingFps }
            val nextPos = (existing.maxOfOrNull { it.position } ?: -1) + 1
            if (newTracks.isNotEmpty()) {
                phaseDao.insertPlaylistTracks(
                    newTracks.mapIndexed { idx, t ->
                        PlaylistTrackCrossRef(playlistId, nextPos + idx, t.fingerprint)
                    }
                )
            }
            withContext(Dispatchers.Main) {
                onResult(newTracks.size, tracks.size - newTracks.size)
            }
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, fingerprint: String) {
        scope.launch(Dispatchers.IO) { phaseDao.removeTrackFromPlaylist(playlistId, fingerprint) }
    }

    fun removeTracksFromPlaylist(playlistId: Long, fingerprints: Collection<String>) {
        if (fingerprints.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            fingerprints.forEach { fp -> phaseDao.removeTrackFromPlaylist(playlistId, fp) }
        }
    }

    fun createPlaylistAndAddTracks(
        name: String,
        tracks: List<TrackEntity>,
        onDone: (Int) -> Unit = {}
    ) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val id = playlistDao.insertPlaylist(PlaylistEntity(name = clean))
            phaseDao.upsertPlaylistMeta(PlaylistMetaEntity(playlistId = id))
            if (tracks.isNotEmpty()) {
                phaseDao.insertPlaylistTracks(
                    tracks.distinctBy { it.fingerprint }.mapIndexed { idx, t ->
                        PlaylistTrackCrossRef(id, idx, t.fingerprint)
                    }
                )
            }
            withContext(Dispatchers.Main) { onDone(tracks.size) }
        }
    }

    fun setFavoriteBatch(fingerprints: Collection<String>, favorite: Boolean) {
        if (fingerprints.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val unique = fingerprints.distinct()
            unique.forEach { fp ->
                val existing = personalDao.observeState(fp).first() ?: TrackPersonalStateEntity(fingerprint = fp)
                personalDao.upsert(existing.copy(isFavorite = favorite))
            }
        }
    }

    fun reorderPlaylistTracks(playlistId: Long, orderedFingerprints: List<String>) {
        scope.launch(Dispatchers.IO) {
            phaseDao.clearPlaylistTracks(playlistId)
            if (orderedFingerprints.isNotEmpty()) {
                phaseDao.insertPlaylistTracks(
                    orderedFingerprints.mapIndexed { idx, fp ->
                        PlaylistTrackCrossRef(playlistId, idx, fp)
                    }
                )
            }
        }
    }

    suspend fun exportPlaylistString(playlistId: Long, playlistName: String, format: PlaylistFileFormat, relative: Boolean): String =
        withContext(Dispatchers.IO) {
            val refs = phaseDao.getPlaylistTracksSnapshot(playlistId)
            val byFp = trackDao.getActiveTracksSnapshot().associateBy { it.fingerprint }
            val tracks = refs.mapNotNull { byFp[it.fingerprint] }
            val baseDir = tracks.firstOrNull()?.folderPath.orEmpty()
            PlaylistFormats.export(format, playlistName, tracks, relative, baseDir)
        }

    fun importPlaylistContent(name: String, content: String, onDone: (Int) -> Unit = {}) {
        scope.launch(Dispatchers.IO) {
            val entries = PlaylistFormats.parse(content)
            val matched = PlaylistFormats.matchEntriesToLibrary(entries, trackDao.getActiveTracksSnapshot())
            val id = playlistDao.insertPlaylist(PlaylistEntity(name = name.ifBlank { "Imported Playlist" }))
            if (matched.isNotEmpty()) {
                phaseDao.insertPlaylistTracks(matched.mapIndexed { idx, t -> PlaylistTrackCrossRef(id, idx, t.fingerprint) })
            }
            withContext(Dispatchers.Main) { onDone(matched.size) }
        }
    }

    // --- Phase 3: Recent & Saved Searches ---
    fun recordSearch(query: String, saved: Boolean = false) {
        val q = query.trim()
        if (q.length < 2) return
        scope.launch(Dispatchers.IO) {
            phaseDao.upsertRecentSearch(RecentSearchEntity(query = q, isSaved = saved))
        }
    }

    fun deleteSearch(query: String) {
        scope.launch(Dispatchers.IO) { phaseDao.deleteRecentSearch(query) }
    }

    fun clearUnsavedSearches() {
        scope.launch(Dispatchers.IO) { phaseDao.clearUnsavedSearches() }
    }

    // --- Phase 4: Ratings, Favorites, Tags, Moods, Notes ---
    fun setFavorite(fingerprint: String, favorite: Boolean) {
        scope.launch(Dispatchers.IO) {
            val existing = personalDao.observeState(fingerprint).first() ?: TrackPersonalStateEntity(fingerprint = fingerprint)
            personalDao.upsert(existing.copy(isFavorite = favorite))
        }
    }

    fun setRatingHalfStars(fingerprint: String, halfStars: Int) {
        scope.launch(Dispatchers.IO) {
            val existing = personalDao.observeState(fingerprint).first() ?: TrackPersonalStateEntity(fingerprint = fingerprint)
            personalDao.upsert(existing.copy(ratingHalfStars = halfStars.coerceIn(0, 10)))
        }
    }

    fun createTag(name: String, groupName: String = "General", colorArgb: Long = 0xFFFF9B66) {
        scope.launch(Dispatchers.IO) {
            if (name.isNotBlank()) tagAndMoodDao.insertTag(TagEntity(name = name.trim(), groupName = groupName.trim(), colorArgb = colorArgb))
        }
    }

    fun deleteTag(id: Long) {
        scope.launch(Dispatchers.IO) { phaseDao.deleteTag(id) }
    }

    fun toggleTrackTag(fingerprint: String, tagId: Long, currentlyAttached: Boolean) {
        scope.launch(Dispatchers.IO) {
            if (currentlyAttached) phaseDao.deleteTrackTag(fingerprint, tagId)
            else phaseDao.insertTrackTag(TrackTagCrossRef(fingerprint, tagId))
        }
    }

    fun ensureDefaultMoods() {
        scope.launch(Dispatchers.IO) {
            val existing = tagAndMoodDao.observeMoods().first()
            if (existing.isEmpty()) {
                tagAndMoodDao.insertMoods(
                    listOf(
                        MoodEntity(name = "Calm", iconKey = "spa", colorArgb = 0xFF83D9A6, isBuiltIn = true),
                        MoodEntity(name = "Energetic", iconKey = "bolt", colorArgb = 0xFFFF9B66, isBuiltIn = true),
                        MoodEntity(name = "Focus", iconKey = "center_focus_strong", colorArgb = 0xFF9CC0FF, isBuiltIn = true),
                        MoodEntity(name = "Melancholy", iconKey = "water_drop", colorArgb = 0xFFC4C8DE, isBuiltIn = true),
                        MoodEntity(name = "Late Night", iconKey = "bedtime", colorArgb = 0xFFDABDE8, isBuiltIn = true),
                        MoodEntity(name = "Drive", iconKey = "directions_car", colorArgb = 0xFFF2C86B, isBuiltIn = true)
                    )
                )
            }
        }
    }

    fun setTrackMood(fingerprint: String, moodId: Long, intensity: Int) {
        scope.launch(Dispatchers.IO) {
            phaseDao.upsertTrackMood(TrackMoodCrossRef(fingerprint, moodId, intensity.coerceIn(0, 100)))
        }
    }

    fun removeTrackMood(fingerprint: String, moodId: Long) {
        scope.launch(Dispatchers.IO) { phaseDao.deleteTrackMood(fingerprint, moodId) }
    }

    fun addNote(targetType: String, targetKey: String, body: String, timestampMs: Long? = null) {
        if (body.isBlank()) return
        scope.launch(Dispatchers.IO) {
            phaseDao.insertNote(NoteEntity(targetType = targetType, targetKey = targetKey, body = body.trim(), timestampMs = timestampMs))
        }
    }

    fun deleteNote(id: Long) {
        scope.launch(Dispatchers.IO) { phaseDao.deleteNote(id) }
    }

    // --- Phase 4: Safe Room-layer tag editing + undo ---
    fun applySafeTagEdits(edits: List<Pair<TrackEntity, TagEditDraft>>, onDone: () -> Unit = {}) {
        if (edits.isEmpty()) return
        scope.launch(Dispatchers.IO) {
            val batchId = System.currentTimeMillis()
            val history = edits.map { (t, _) ->
                TagEditHistoryEntity(
                    batchId = batchId,
                    trackId = t.id,
                    fingerprint = t.fingerprint,
                    prevTitle = t.title,
                    prevArtist = t.artist,
                    prevAlbumArtist = t.albumArtist,
                    prevAlbum = t.album,
                    prevGenre = t.genre,
                    prevComposer = t.composer,
                    prevYear = t.year,
                    prevTrackNumber = t.trackNumber,
                    prevDiscNumber = t.discNumber
                )
            }
            val updated = edits.map { (t, d) ->
                val newTitle = d.title?.takeIf { it.isNotBlank() } ?: t.title
                val newArtist = d.artist ?: t.artist
                val newAlbumArtist = d.albumArtist ?: t.albumArtist
                val newAlbum = d.album ?: t.album
                val newGenre = d.genre ?: t.genre
                val newComposer = d.composer ?: t.composer
                t.copy(
                    title = newTitle,
                    artist = newArtist,
                    albumArtist = newAlbumArtist,
                    album = newAlbum,
                    genre = newGenre,
                    composer = newComposer,
                    year = d.year ?: t.year,
                    trackNumber = d.trackNumber ?: t.trackNumber,
                    discNumber = d.discNumber ?: t.discNumber,
                    normalizedSearchText = TextNormalizer.normalize("$newTitle $newArtist $newAlbum $newGenre $newComposer ${t.folderName}")
                )
            }
            phaseDao.insertTagEditHistory(history)
            trackDao.updateTracks(updated)
            withContext(Dispatchers.Main) { onDone() }
        }
    }

    fun undoTagEditBatch(batchId: Long) {
        scope.launch(Dispatchers.IO) {
            val entries = phaseDao.getHistoryForBatch(batchId)
            if (entries.isEmpty()) return@launch
            val restored = entries.mapNotNull { h ->
                val current = trackDao.getTrackById(h.trackId) ?: return@mapNotNull null
                current.copy(
                    title = h.prevTitle,
                    artist = h.prevArtist,
                    albumArtist = h.prevAlbumArtist,
                    album = h.prevAlbum,
                    genre = h.prevGenre,
                    composer = h.prevComposer,
                    year = h.prevYear,
                    trackNumber = h.prevTrackNumber,
                    discNumber = h.prevDiscNumber,
                    normalizedSearchText = TextNormalizer.normalize("${h.prevTitle} ${h.prevArtist} ${h.prevAlbum} ${h.prevGenre} ${h.prevComposer} ${current.folderName}")
                )
            }
            if (restored.isNotEmpty()) trackDao.updateTracks(restored)
            phaseDao.deleteHistoryBatch(batchId)
        }
    }

    // --- Phase 4: Smart Playlists ---
    suspend fun evaluateSmartPlaylist(spec: SmartPlaylistSpec, tracks: List<TrackEntity>): List<TrackEntity> =
        withContext(Dispatchers.IO) {
            val ctx = SmartEvalContext.build(
                personal = personalDao.observeAllStates().first(),
                tags = tagAndMoodDao.observeTags().first(),
                trackTags = phaseDao.getAllTrackTagsSnapshot(),
                moods = tagAndMoodDao.observeMoods().first(),
                trackMoods = phaseDao.getAllTrackMoodsSnapshot(),
                notes = phaseDao.getAllNotesSnapshot()
            )
            SmartPlaylistEngine.evaluate(tracks, spec, ctx)
        }

    // --- Phase 5: DSP & EQ Presets ---
    fun updateDspConfig(transform: (DspConfig) -> DspConfig) {
        val next = transform(SonoraDspRuntime.config.value)
        SonoraDspRuntime.updateConfig(next)
        scope.launch(Dispatchers.IO) {
            settingsRepo.updateAudioPreferences { it.copy(dspStateJson = next.toJson()) }
        }
    }

    fun saveEqPreset(name: String, assignType: String = "none", assignKey: String = "") {
        val json = SonoraDspRuntime.config.value.toJson()
        scope.launch(Dispatchers.IO) {
            if (name.isNotBlank()) {
                phaseDao.upsertEqPreset(
                    EqPresetEntity(name = name.trim(), presetJson = json, assignType = assignType, assignKey = assignKey)
                )
            }
        }
    }

    fun applyEqPreset(preset: EqPresetEntity) {
        val cfg = DspConfig.fromJson(preset.presetJson)
        SonoraDspRuntime.updateConfig(cfg)
        scope.launch(Dispatchers.IO) {
            settingsRepo.updateAudioPreferences { it.copy(dspStateJson = cfg.toJson()) }
        }
    }

    fun deleteEqPreset(id: Long) {
        scope.launch(Dispatchers.IO) { phaseDao.deleteEqPreset(id) }
    }

    fun importAutoEqText(rawText: String, presetName: String = "AutoEq Import") {
        val parsed = DspConfig.parseAutoEqProfile(rawText)
        SonoraDspRuntime.updateConfig(parsed)
        scope.launch(Dispatchers.IO) {
            settingsRepo.updateAudioPreferences { it.copy(dspStateJson = parsed.toJson()) }
            phaseDao.upsertEqPreset(EqPresetEntity(name = presetName, presetJson = parsed.toJson()))
        }
    }

    // --- Phase 7: Lyrics, Stats & Backup ---
    fun saveLyrics(fingerprint: String, lrc: String, translation: String, transliteration: String, offsetMs: Long, isRtl: Boolean) {
        scope.launch(Dispatchers.IO) {
            phaseDao.upsertLyrics(
                LyricsEntity(
                    fingerprint = fingerprint,
                    lrcContent = lrc,
                    translationContent = translation,
                    transliterationContent = transliteration,
                    offsetMs = offsetMs,
                    isRtl = isRtl
                )
            )
        }
    }

    fun clearPlayStats() {
        scope.launch(Dispatchers.IO) { phaseDao.clearPlayEvents() }
    }

    suspend fun buildBackupJson(theme: ThemeConfig): String = BackupManager.exportJson(database, theme)
    fun previewBackup(json: String): BackupPreview? = BackupManager.preview(json)
    fun restoreBackup(json: String, onDone: (Boolean) -> Unit) {
        scope.launch {
            val restoredTheme = runCatching { BackupManager.restore(json, database) }.getOrNull()
            if (restoredTheme != null) {
                settingsRepo.updateThemeConfig { restoredTheme }
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    // --- Phase 8: Bookmarks, Alarms, Scrobbling, Discovery, Ringtone Cutter ---
    fun addBookmark(fingerprint: String, positionMs: Long, note: String) {
        scope.launch(Dispatchers.IO) {
            phaseDao.insertBookmark(BookmarkEntity(fingerprint = fingerprint, positionMs = positionMs, note = note.trim().ifBlank { "Bookmark" }))
        }
    }

    fun deleteBookmark(id: Long) {
        scope.launch(Dispatchers.IO) { phaseDao.deleteBookmark(id) }
    }

    fun saveAlarm(alarm: AlarmEntity) {
        scope.launch(Dispatchers.IO) {
            val id = phaseDao.upsertAlarm(alarm)
            SonoraAlarmScheduler.schedule(appContext, alarm.copy(id = if (alarm.id == 0L) id else alarm.id))
        }
    }

    fun deleteAlarm(id: Long) {
        scope.launch(Dispatchers.IO) {
            SonoraAlarmScheduler.cancel(appContext, id)
            phaseDao.deleteAlarm(id)
        }
    }

    fun clearScrobbleQueue() {
        scope.launch(Dispatchers.IO) { phaseDao.clearScrobbleQueue() }
    }

    suspend fun getSimilarTracks(seed: TrackEntity, allTracks: List<TrackEntity>): List<SimilarTrackPick> =
        withContext(Dispatchers.IO) {
            val moodsMap = tagAndMoodDao.observeMoods().first().associateBy { it.id }
            val moodNamesByFp = phaseDao.getAllTrackMoodsSnapshot()
                .groupBy { it.fingerprint }
                .mapValues { e -> e.value.mapNotNull { moodsMap[it.moodId]?.name }.toSet() }
            val personal = personalDao.observeAllStates().first().associateBy { it.fingerprint }
            DiscoveryAndExtras.playSimilar(seed, allTracks, personal, moodNamesByFp)
        }

    /**
     * Decodes a clipped window from [sourceUri] using Android MediaExtractor + MediaCodec
     * and writes a fresh 16-bit PCM WAV with fade-in/out to [outputStream]. Never modifies the original file.
     */
    suspend fun exportClipWav(
        sourceUri: Uri,
        startMs: Long,
        endMs: Long,
        fadeInMs: Int,
        fadeOutMs: Int,
        outputStream: OutputStream
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val extractor = MediaExtractor()
            extractor.setDataSource(appContext, sourceUri, null)
            var audioTrackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    format = f
                    break
                }
            }
            require(audioTrackIndex >= 0 && format != null) { "No audio track found" }
            extractor.selectTrack(audioTrackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("Audio track missing MIME type")
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
            val startUs = startMs.coerceAtLeast(0L) * 1000L
            val endUs = endMs.coerceAtLeast(startMs + 500L) * 1000L
            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            val codec = MediaCodec.createDecoderByType(mime)
            val maxSamples = ((endMs - startMs).coerceIn(500L, 60_000L) * sampleRate * channels / 1000L).toInt()
            val collected = ArrayList<Short>(minOf(maxSamples, 44100 * 10))
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            try {
                codec.configure(format, null, null, 0)
                codec.start()

                while (!outputDone && collected.size < maxSamples) {
                    if (!inputDone) {
                        val inIdx = codec.dequeueInputBuffer(10_000L)
                        if (inIdx >= 0) {
                            val inBuf = codec.getInputBuffer(inIdx)
                            if (inBuf == null) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                val sampleSize = extractor.readSampleData(inBuf, 0)
                                val sampleTime = extractor.sampleTime
                                if (sampleSize < 0 || sampleTime > endUs) {
                                    codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                    inputDone = true
                                } else {
                                    codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTime, 0)
                                    extractor.advance()
                                }
                            }
                        }
                    }
                    val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
                    if (outIdx >= 0) {
                        try {
                            val outBuf = codec.getOutputBuffer(outIdx)
                            if (outBuf != null) {
                                outBuf.order(ByteOrder.LITTLE_ENDIAN)
                                val shortBuf = outBuf.asShortBuffer()
                                while (shortBuf.hasRemaining() && collected.size < maxSamples) {
                                    collected.add(shortBuf.get())
                                }
                            }
                        } finally {
                            codec.releaseOutputBuffer(outIdx, false)
                        }
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                    }
                }
            } finally {
                runCatching { codec.stop() }
                runCatching { codec.release() }
                runCatching { extractor.release() }
            }

            val pcm = ShortArray(collected.size) { collected[it] }
            DiscoveryAndExtras.writeWavWithFades(outputStream, pcm, sampleRate, channels, fadeInMs, fadeOutMs)
            pcm.size / channels
        }
    }
}
