package com.example.core.companion

import com.example.core.designsystem.ThemeConfig
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.EqPresetEntity
import com.example.core.library.data.db.LyricsEntity
import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.PlaylistEntity
import com.example.core.library.data.db.PlaylistTrackCrossRef
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.TrackTagCrossRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class BackupPreview(
    val schemaVersion: Int,
    val createdAtMs: Long,
    val ratingsCount: Int,
    val tagsCount: Int,
    val notesCount: Int,
    val playlistsCount: Int,
    val eqPresetsCount: Int,
    val lyricsCount: Int,
    val playEventsCount: Int,
    val hasTheme: Boolean
)

/**
 * Single-file JSON backup & restore matching personal metadata by audio fingerprint
 * so ratings, tags, notes, playlists, EQ presets, lyrics, and stats survive moved files or new phones.
 */
object BackupManager {
    const val SCHEMA_VERSION = 2

    suspend fun exportJson(database: SonoraDatabase, theme: ThemeConfig): String = withContext(Dispatchers.IO) {
        val personal = database.personalStateDao().observeAllStates().first()
        val tags = database.tagAndMoodDao().observeTags().first()
        val trackTags = database.phaseDao().getAllTrackTagsSnapshot()
        val moods = database.tagAndMoodDao().observeMoods().first()
        val trackMoods = database.phaseDao().getAllTrackMoodsSnapshot()
        val bookmarks = database.phaseDao().getAllBookmarksSnapshot()
        val notes = database.phaseDao().getAllNotesSnapshot()
        val playlists = database.phaseDao().getAllPlaylistsSnapshot()
        val plTracks = database.phaseDao().getAllPlaylistTracksSnapshot()
        val eqPresets = database.phaseDao().getAllEqPresetsSnapshot()
        val lyrics = database.phaseDao().getAllLyricsSnapshot()
        val events = database.phaseDao().getPlayEventsSnapshot()
        val tagNameById = tags.associateBy({ it.id }, { it.name })
        val moodNameById = moods.associateBy({ it.id }, { it.name })

        JSONObject().apply {
            put("app", "Sonora")
            put("schemaVersion", SCHEMA_VERSION)
            put("createdAtMs", System.currentTimeMillis())
            put("theme", JSONObject(theme.toJson()))
            put("personal", JSONArray().apply {
                personal.forEach { p ->
                    put(JSONObject().apply {
                        put("fp", p.fingerprint)
                        put("rating", p.ratingHalfStars)
                        put("fav", p.isFavorite)
                        put("plays", p.playCount)
                        put("skips", p.skipCount)
                        put("lastPos", p.lastPositionMs)
                        put("speed", p.perTrackSpeed.toDouble())
                        put("volDb", p.perTrackVolumeOffsetDb.toDouble())
                    })
                }
            })
            put("tags", JSONArray().apply {
                tags.forEach { t ->
                    put(JSONObject().apply {
                        put("name", t.name)
                        put("group", t.groupName)
                        put("color", t.colorArgb)
                    })
                }
            })
            put("trackTags", JSONArray().apply {
                trackTags.forEach { ref ->
                    val name = tagNameById[ref.tagId] ?: return@forEach
                    put(JSONObject().apply {
                        put("fp", ref.fingerprint)
                        put("tag", name)
                    })
                }
            })
            put("moods", JSONArray().apply {
                moods.forEach { m ->
                    put(JSONObject().apply {
                        put("name", m.name)
                        put("icon", m.iconKey)
                        put("color", m.colorArgb)
                        put("builtIn", m.isBuiltIn)
                    })
                }
            })
            put("trackMoods", JSONArray().apply {
                trackMoods.forEach { ref ->
                    val name = moodNameById[ref.moodId] ?: return@forEach
                    put(JSONObject().apply {
                        put("fp", ref.fingerprint)
                        put("mood", name)
                        put("intensity", ref.intensity)
                    })
                }
            })
            put("bookmarks", JSONArray().apply {
                bookmarks.forEach { b ->
                    put(JSONObject().apply {
                        put("fp", b.fingerprint)
                        put("pos", b.positionMs)
                        put("note", b.note)
                        put("created", b.createdAtMs)
                    })
                }
            })
            put("notes", JSONArray().apply {
                notes.forEach { n ->
                    put(JSONObject().apply {
                        put("type", n.targetType)
                        put("key", n.targetKey)
                        put("body", n.body)
                        n.timestampMs?.let { put("ts", it) }
                        put("created", n.createdAtMs)
                    })
                }
            })
            put("playlists", JSONArray().apply {
                val grouped = plTracks.groupBy { it.playlistId }
                playlists.forEach { pl ->
                    put(JSONObject().apply {
                        put("name", pl.name)
                        put("desc", pl.description)
                        put("smart", pl.isSmart)
                        pl.smartRuleJson?.let { put("rule", it) }
                        put("pinned", pl.isPinned)
                        put("tracks", JSONArray().apply {
                            grouped[pl.id].orEmpty().sortedBy { it.position }.forEach { ref ->
                                put(ref.fingerprint)
                            }
                        })
                    })
                }
            })
            put("eqPresets", JSONArray().apply {
                eqPresets.forEach { eq ->
                    put(JSONObject().apply {
                        put("name", eq.name)
                        put("json", eq.presetJson)
                        put("assignType", eq.assignType)
                        put("assignKey", eq.assignKey)
                    })
                }
            })
            put("lyrics", JSONArray().apply {
                lyrics.forEach { ly ->
                    put(JSONObject().apply {
                        put("fp", ly.fingerprint)
                        put("lrc", ly.lrcContent)
                        put("trans", ly.translationContent)
                        put("trlit", ly.transliterationContent)
                        put("offset", ly.offsetMs)
                        put("rtl", ly.isRtl)
                    })
                }
            })
            put("events", JSONArray().apply {
                events.forEach { ev ->
                    put(JSONObject().apply {
                        put("fp", ev.fingerprint)
                        put("title", ev.title)
                        put("artist", ev.artist)
                        put("album", ev.album)
                        put("genre", ev.genre)
                        put("fmt", ev.formatExtension)
                        put("dur", ev.durationPlayedMs)
                        put("at", ev.playedAtMs)
                    })
                }
            })
        }.toString(2)
    }

    fun preview(rawJson: String): BackupPreview? = runCatching {
        val o = JSONObject(rawJson)
        if (o.optString("app") != "Sonora") return null
        BackupPreview(
            schemaVersion = o.optInt("schemaVersion", 1),
            createdAtMs = o.optLong("createdAtMs", 0L),
            ratingsCount = o.optJSONArray("personal")?.length() ?: 0,
            tagsCount = o.optJSONArray("tags")?.length() ?: 0,
            notesCount = o.optJSONArray("notes")?.length() ?: 0,
            playlistsCount = o.optJSONArray("playlists")?.length() ?: 0,
            eqPresetsCount = o.optJSONArray("eqPresets")?.length() ?: 0,
            lyricsCount = o.optJSONArray("lyrics")?.length() ?: 0,
            playEventsCount = o.optJSONArray("events")?.length() ?: 0,
            hasTheme = o.has("theme")
        )
    }.getOrNull()

    suspend fun restore(rawJson: String, database: SonoraDatabase): ThemeConfig? = withContext(Dispatchers.IO) {
        val o = JSONObject(rawJson)
        val pArr = o.optJSONArray("personal") ?: JSONArray()
        for (i in 0 until pArr.length()) {
            val item = pArr.optJSONObject(i) ?: continue
            val fp = item.optString("fp")
            if (fp.isBlank()) continue
            database.personalStateDao().upsert(
                TrackPersonalStateEntity(
                    fingerprint = fp,
                    ratingHalfStars = item.optInt("rating", 0),
                    isFavorite = item.optBoolean("fav", false),
                    playCount = item.optInt("plays", 0),
                    skipCount = item.optInt("skips", 0),
                    lastPositionMs = item.optLong("lastPos", 0L),
                    perTrackSpeed = item.optDouble("speed", 1.0).toFloat(),
                    perTrackVolumeOffsetDb = item.optDouble("volDb", 0.0).toFloat()
                )
            )
        }
        val tArr = o.optJSONArray("tags") ?: JSONArray()
        for (i in 0 until tArr.length()) {
            val item = tArr.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            if (name.isEmpty()) continue
            database.tagAndMoodDao().insertTag(
                TagEntity(
                    name = name,
                    groupName = item.optString("group", "General"),
                    colorArgb = item.optLong("color", 0xFFFF9B66)
                )
            )
        }
        val tagIdByName = database.tagAndMoodDao().observeTags().first().associateBy({ it.name.lowercase() }, { it.id })
        val ttArr = o.optJSONArray("trackTags") ?: JSONArray()
        for (i in 0 until ttArr.length()) {
            val item = ttArr.optJSONObject(i) ?: continue
            val fp = item.optString("fp")
            val tagId = tagIdByName[item.optString("tag").lowercase()] ?: continue
            if (fp.isBlank()) continue
            database.phaseDao().insertTrackTag(TrackTagCrossRef(fp, tagId))
        }
        val mArr = o.optJSONArray("moods") ?: JSONArray()
        val existingMoods = database.tagAndMoodDao().observeMoods().first().mapTo(HashSet()) { it.name.lowercase() }
        for (i in 0 until mArr.length()) {
            val item = mArr.optJSONObject(i) ?: continue
            val name = item.optString("name").trim()
            if (name.isEmpty() || name.lowercase() in existingMoods) continue
            database.phaseDao().insertMood(
                MoodEntity(
                    name = name,
                    iconKey = item.optString("icon", "bolt"),
                    colorArgb = item.optLong("color", 0xFFFF9B66),
                    isBuiltIn = item.optBoolean("builtIn", false)
                )
            )
        }
        val moodIdByName = database.tagAndMoodDao().observeMoods().first().associateBy({ it.name.lowercase() }, { it.id })
        val tmArr = o.optJSONArray("trackMoods") ?: JSONArray()
        for (i in 0 until tmArr.length()) {
            val item = tmArr.optJSONObject(i) ?: continue
            val fp = item.optString("fp")
            val moodId = moodIdByName[item.optString("mood").lowercase()] ?: continue
            if (fp.isBlank()) continue
            database.phaseDao().upsertTrackMood(
                TrackMoodCrossRef(fp, moodId, item.optInt("intensity", 75))
            )
        }
        val bmArr = o.optJSONArray("bookmarks") ?: JSONArray()
        for (i in 0 until bmArr.length()) {
            val item = bmArr.optJSONObject(i) ?: continue
            val fp = item.optString("fp")
            if (fp.isBlank()) continue
            database.phaseDao().insertBookmark(
                BookmarkEntity(
                    fingerprint = fp,
                    positionMs = item.optLong("pos", 0L),
                    note = item.optString("note", "Bookmark"),
                    createdAtMs = item.optLong("created", System.currentTimeMillis())
                )
            )
        }
        val nArr = o.optJSONArray("notes") ?: JSONArray()
        for (i in 0 until nArr.length()) {
            val item = nArr.optJSONObject(i) ?: continue
            database.phaseDao().insertNote(
                NoteEntity(
                    targetType = item.optString("type", "track"),
                    targetKey = item.optString("key"),
                    body = item.optString("body"),
                    timestampMs = if (item.has("ts")) item.optLong("ts") else null,
                    createdAtMs = item.optLong("created", System.currentTimeMillis())
                )
            )
        }
        val plArr = o.optJSONArray("playlists") ?: JSONArray()
        for (i in 0 until plArr.length()) {
            val item = plArr.optJSONObject(i) ?: continue
            val id = database.playlistDao().insertPlaylist(
                PlaylistEntity(
                    name = item.optString("name", "Imported"),
                    description = item.optString("desc", ""),
                    isSmart = item.optBoolean("smart", false),
                    smartRuleJson = if (item.has("rule")) item.optString("rule") else null,
                    isPinned = item.optBoolean("pinned", false)
                )
            )
            val refs = item.optJSONArray("tracks") ?: JSONArray()
            val list = buildList {
                for (j in 0 until refs.length()) {
                    add(PlaylistTrackCrossRef(id, j, refs.optString(j)))
                }
            }
            if (list.isNotEmpty()) database.phaseDao().insertPlaylistTracks(list)
        }
        val eqArr = o.optJSONArray("eqPresets") ?: JSONArray()
        for (i in 0 until eqArr.length()) {
            val item = eqArr.optJSONObject(i) ?: continue
            database.phaseDao().upsertEqPreset(
                EqPresetEntity(
                    name = item.optString("name", "Preset"),
                    presetJson = item.optString("json", "{}"),
                    assignType = item.optString("assignType", "none"),
                    assignKey = item.optString("assignKey", "")
                )
            )
        }
        val lyArr = o.optJSONArray("lyrics") ?: JSONArray()
        for (i in 0 until lyArr.length()) {
            val item = lyArr.optJSONObject(i) ?: continue
            database.phaseDao().upsertLyrics(
                LyricsEntity(
                    fingerprint = item.optString("fp"),
                    lrcContent = item.optString("lrc"),
                    translationContent = item.optString("trans"),
                    transliterationContent = item.optString("trlit"),
                    offsetMs = item.optLong("offset", 0L),
                    isRtl = item.optBoolean("rtl", false)
                )
            )
        }
        val evArr = o.optJSONArray("events") ?: JSONArray()
        for (i in 0 until evArr.length()) {
            val item = evArr.optJSONObject(i) ?: continue
            database.phaseDao().insertPlayEvent(
                PlayEventEntity(
                    fingerprint = item.optString("fp"),
                    title = item.optString("title"),
                    artist = item.optString("artist"),
                    album = item.optString("album"),
                    genre = item.optString("genre"),
                    formatExtension = item.optString("fmt"),
                    durationPlayedMs = item.optLong("dur", 0L),
                    playedAtMs = item.optLong("at", System.currentTimeMillis())
                )
            )
        }
        o.optJSONObject("theme")?.let { ThemeConfig.fromJson(it.toString()) }
    }
}
