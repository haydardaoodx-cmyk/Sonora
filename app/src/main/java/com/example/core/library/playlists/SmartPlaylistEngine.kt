package com.example.core.library.playlists

import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.TrackTagCrossRef
import com.example.core.library.data.db.MoodEntity
import org.json.JSONArray
import org.json.JSONObject

enum class RuleOperator(val id: String, val label: String) {
    AND("and", "ALL (AND)"),
    OR("or", "ANY (OR)"),
    NOT("not", "NONE (NOT)")
}

enum class RuleField(val id: String, val label: String) {
    TITLE("title", "Title"),
    ARTIST("artist", "Artist"),
    ALBUM("album", "Album"),
    GENRE("genre", "Genre"),
    FORMAT("format", "Format"),
    FOLDER("folder", "Folder"),
    YEAR("year", "Year"),
    DURATION_SEC("duration_sec", "Duration (s)"),
    RATING("rating", "Rating (0–5)"),
    FAVORITE("favorite", "Favorite"),
    PLAY_COUNT("play_count", "Play count"),
    SKIP_COUNT("skip_count", "Skip count"),
    MOOD("mood", "Mood"),
    TAG("tag", "Tag"),
    NOTE("note", "Note text"),
    ADDED_DAYS_AGO("added_days_ago", "Added (days ago)"),
    LAST_PLAYED_DAYS_AGO("last_played_days_ago", "Last played (days ago)")
}

enum class RuleComparison(val id: String, val label: String) {
    CONTAINS("contains", "contains"),
    EQUALS("equals", "equals"),
    GREATER("gt", ">"),
    LESS("lt", "<"),
    IS_TRUE("is_true", "is true"),
    IS_FALSE("is_false", "is false")
}

data class SmartRuleCondition(
    val field: RuleField,
    val comparison: RuleComparison,
    val value: String = ""
)

data class SmartRuleGroup(
    val operator: RuleOperator = RuleOperator.AND,
    val conditions: List<SmartRuleCondition> = emptyList(),
    val subgroups: List<SmartRuleGroup> = emptyList()
)

data class SmartPlaylistSpec(
    val root: SmartRuleGroup = SmartRuleGroup(),
    val sortBy: String = "title", // title, artist, added_desc, plays_desc, rating_desc, duration_asc
    val limit: Int = 100
) {
    fun toJson(): String = JSONObject().apply {
        put("sortBy", sortBy)
        put("limit", limit)
        put("root", groupToJson(root))
    }.toString()

    companion object {
        private fun groupToJson(g: SmartRuleGroup): JSONObject = JSONObject().apply {
            put("op", g.operator.id)
            put("conds", JSONArray().apply {
                g.conditions.forEach { c ->
                    put(JSONObject().apply {
                        put("field", c.field.id)
                        put("cmp", c.comparison.id)
                        put("val", c.value)
                    })
                }
            })
            put("groups", JSONArray().apply {
                g.subgroups.forEach { put(groupToJson(it)) }
            })
        }

        fun fromJson(raw: String?): SmartPlaylistSpec {
            if (raw.isNullOrBlank()) return SmartPlaylistSpec()
            return runCatching {
                val o = JSONObject(raw)
                SmartPlaylistSpec(
                    root = parseGroup(o.optJSONObject("root") ?: JSONObject()),
                    sortBy = o.optString("sortBy", "title"),
                    limit = o.optInt("limit", 100).coerceIn(1, 5000)
                )
            }.getOrDefault(SmartPlaylistSpec())
        }

        private fun parseGroup(o: JSONObject): SmartRuleGroup {
            val op = RuleOperator.entries.firstOrNull { it.id == o.optString("op") } ?: RuleOperator.AND
            val conds = buildList {
                val arr = o.optJSONArray("conds") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val c = arr.optJSONObject(i) ?: continue
                    val field = RuleField.entries.firstOrNull { it.id == c.optString("field") } ?: continue
                    val cmp = RuleComparison.entries.firstOrNull { it.id == c.optString("cmp") } ?: RuleComparison.CONTAINS
                    add(SmartRuleCondition(field, cmp, c.optString("val", "")))
                }
            }
            val subs = buildList {
                val arr = o.optJSONArray("groups") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { add(parseGroup(it)) }
                }
            }
            return SmartRuleGroup(op, conds, subs)
        }
    }
}

data class SmartEvalContext(
    val personalByFp: Map<String, TrackPersonalStateEntity>,
    val tagNamesByFp: Map<String, Set<String>>,
    val moodNamesByFp: Map<String, Set<String>>,
    val notesByFp: Map<String, String>,
    val nowMs: Long = System.currentTimeMillis()
) {
    companion object {
        fun build(
            personal: List<TrackPersonalStateEntity>,
            tags: List<TagEntity>,
            trackTags: List<TrackTagCrossRef>,
            moods: List<MoodEntity>,
            trackMoods: List<TrackMoodCrossRef>,
            notes: List<NoteEntity>,
            nowMs: Long = System.currentTimeMillis()
        ): SmartEvalContext {
            val tagLookup = tags.associateBy { it.id }
            val moodLookup = moods.associateBy { it.id }
            val tagNames = trackTags.groupBy { it.fingerprint }
                .mapValues { e -> e.value.mapNotNull { tagLookup[it.tagId]?.name?.lowercase() }.toSet() }
            val moodNames = trackMoods.groupBy { it.fingerprint }
                .mapValues { e -> e.value.mapNotNull { moodLookup[it.moodId]?.name?.lowercase() }.toSet() }
            val noteText = notes.filter { it.targetType == "track" }
                .groupBy { it.targetKey }
                .mapValues { e -> e.value.joinToString(" ") { it.body }.lowercase() }
            return SmartEvalContext(
                personalByFp = personal.associateBy { it.fingerprint },
                tagNamesByFp = tagNames,
                moodNamesByFp = moodNames,
                notesByFp = noteText,
                nowMs = nowMs
            )
        }
    }
}

/**
 * Recursive smart-playlist rule evaluator supporting nested AND / OR / NOT groups.
 */
object SmartPlaylistEngine {

    fun builtInPresets(): List<Pair<String, SmartPlaylistSpec>> = listOf(
        "Recently Added" to SmartPlaylistSpec(
            root = SmartRuleGroup(RuleOperator.AND, listOf(SmartRuleCondition(RuleField.ADDED_DAYS_AGO, RuleComparison.LESS, "31"))),
            sortBy = "added_desc",
            limit = 50
        ),
        "Most Played" to SmartPlaylistSpec(
            root = SmartRuleGroup(RuleOperator.AND, listOf(SmartRuleCondition(RuleField.PLAY_COUNT, RuleComparison.GREATER, "0"))),
            sortBy = "plays_desc",
            limit = 50
        ),
        "Forgotten Favorites" to SmartPlaylistSpec(
            root = SmartRuleGroup(
                RuleOperator.AND,
                listOf(
                    SmartRuleCondition(RuleField.FAVORITE, RuleComparison.IS_TRUE),
                    SmartRuleCondition(RuleField.LAST_PLAYED_DAYS_AGO, RuleComparison.GREATER, "30")
                )
            ),
            sortBy = "rating_desc",
            limit = 50
        ),
        "Never Played" to SmartPlaylistSpec(
            root = SmartRuleGroup(RuleOperator.AND, listOf(SmartRuleCondition(RuleField.PLAY_COUNT, RuleComparison.EQUALS, "0"))),
            sortBy = "added_desc",
            limit = 100
        ),
        "Short on Time" to SmartPlaylistSpec(
            root = SmartRuleGroup(RuleOperator.AND, listOf(SmartRuleCondition(RuleField.DURATION_SEC, RuleComparison.LESS, "180"))),
            sortBy = "duration_asc",
            limit = 50
        )
    )

    fun evaluate(
        tracks: List<TrackEntity>,
        spec: SmartPlaylistSpec,
        ctx: SmartEvalContext
    ): List<TrackEntity> {
        val matched = tracks.filter { evalGroup(it, spec.root, ctx) }
        val sorted = when (spec.sortBy) {
            "artist" -> matched.sortedBy { it.artist.lowercase() }
            "added_desc" -> matched.sortedByDescending { it.dateAddedEpochSec }
            "plays_desc" -> matched.sortedByDescending { ctx.personalByFp[it.fingerprint]?.playCount ?: 0 }
            "rating_desc" -> matched.sortedByDescending { ctx.personalByFp[it.fingerprint]?.ratingHalfStars ?: 0 }
            "duration_asc" -> matched.sortedBy { it.durationMs }
            else -> matched.sortedBy { it.title.lowercase() }
        }
        return sorted.take(spec.limit.coerceIn(1, 5000))
    }

    private fun evalGroup(track: TrackEntity, group: SmartRuleGroup, ctx: SmartEvalContext): Boolean {
        val results = buildList {
            group.conditions.forEach { add(evalCondition(track, it, ctx)) }
            group.subgroups.forEach { add(evalGroup(track, it, ctx)) }
        }
        if (results.isEmpty()) return true
        return when (group.operator) {
            RuleOperator.AND -> results.all { it }
            RuleOperator.OR -> results.any { it }
            RuleOperator.NOT -> results.none { it }
        }
    }

    private fun evalCondition(track: TrackEntity, c: SmartRuleCondition, ctx: SmartEvalContext): Boolean {
        val p = ctx.personalByFp[track.fingerprint]
        val needle = c.value.trim().lowercase()
        val numNeedle = needle.toDoubleOrNull()

        return when (c.field) {
            RuleField.TITLE -> matchString(track.title, c.comparison, needle)
            RuleField.ARTIST -> matchString(track.artist, c.comparison, needle)
            RuleField.ALBUM -> matchString(track.album, c.comparison, needle)
            RuleField.GENRE -> matchString(track.genre, c.comparison, needle)
            RuleField.FORMAT -> matchString(track.formatExtension, c.comparison, needle)
            RuleField.FOLDER -> matchString(track.folderName + " " + track.folderPath, c.comparison, needle)
            RuleField.NOTE -> matchString(ctx.notesByFp[track.fingerprint].orEmpty(), c.comparison, needle)
            RuleField.TAG -> ctx.tagNamesByFp[track.fingerprint].orEmpty().any { matchString(it, c.comparison, needle) }
            RuleField.MOOD -> ctx.moodNamesByFp[track.fingerprint].orEmpty().any { matchString(it, c.comparison, needle) }
            RuleField.FAVORITE -> if (c.comparison == RuleComparison.IS_FALSE) p?.isFavorite != true else p?.isFavorite == true
            RuleField.YEAR -> matchNumber((track.year ?: 0).toDouble(), c.comparison, numNeedle)
            RuleField.DURATION_SEC -> matchNumber(track.durationMs / 1000.0, c.comparison, numNeedle)
            RuleField.RATING -> matchNumber((p?.ratingHalfStars ?: 0) / 2.0, c.comparison, numNeedle)
            RuleField.PLAY_COUNT -> matchNumber((p?.playCount ?: 0).toDouble(), c.comparison, numNeedle)
            RuleField.SKIP_COUNT -> matchNumber((p?.skipCount ?: 0).toDouble(), c.comparison, numNeedle)
            RuleField.ADDED_DAYS_AGO -> {
                val days = if (track.dateAddedEpochSec > 0) ((ctx.nowMs / 1000L) - track.dateAddedEpochSec) / 86_400.0 else 9999.0
                matchNumber(days.coerceAtLeast(0.0), c.comparison, numNeedle)
            }
            RuleField.LAST_PLAYED_DAYS_AGO -> {
                val last = p?.lastPlayedAtMs
                val days = if (last != null && last > 0L) (ctx.nowMs - last) / 86_400_000.0 else 9999.0
                matchNumber(days.coerceAtLeast(0.0), c.comparison, numNeedle)
            }
        }
    }

    private fun matchString(value: String, cmp: RuleComparison, needle: String): Boolean {
        val v = value.lowercase()
        return when (cmp) {
            RuleComparison.EQUALS -> v == needle
            else -> needle.isEmpty() || v.contains(needle)
        }
    }

    private fun matchNumber(value: Double, cmp: RuleComparison, needle: Double?): Boolean {
        val target = needle ?: return false
        return when (cmp) {
            RuleComparison.GREATER -> value > target
            RuleComparison.LESS -> value < target
            RuleComparison.EQUALS -> kotlin.math.abs(value - target) < 0.001
            else -> value >= target
        }
    }
}
