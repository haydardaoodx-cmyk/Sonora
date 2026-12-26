package com.example

import com.example.core.library.data.db.MoodEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.TagEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackMoodCrossRef
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.data.db.TrackTagCrossRef
import com.example.core.library.playlists.RuleComparison
import com.example.core.library.playlists.RuleField
import com.example.core.library.playlists.RuleOperator
import com.example.core.library.playlists.SmartEvalContext
import com.example.core.library.playlists.SmartPlaylistEngine
import com.example.core.library.playlists.SmartPlaylistSpec
import com.example.core.library.playlists.SmartRuleCondition
import com.example.core.library.playlists.SmartRuleGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartPlaylistEngineTest {

    private fun track(
        id: Long,
        title: String,
        artist: String,
        format: String,
        durationMs: Long,
        addedSec: Long
    ) = TrackEntity(
        id = id,
        contentUri = "content://audio/$id",
        mediaStoreId = id,
        displayName = "$title.$format",
        title = title,
        artist = artist,
        albumArtist = artist,
        album = "Album",
        albumId = 1L,
        genre = "Jazz",
        composer = "",
        year = 2021,
        trackNumber = id.toInt(),
        discNumber = 1,
        durationMs = durationMs,
        sizeBytes = 10_000_000L,
        mimeType = "audio/$format",
        formatExtension = format,
        bitrateKbps = 900,
        sampleRateHz = 48000,
        bitDepth = 24,
        folderPath = "/Music",
        folderName = "Music",
        filePath = "/Music/$title.$format",
        dateAddedEpochSec = addedSec,
        lastModifiedMs = addedSec * 1000L,
        fingerprint = "fp_$id",
        normalizedSearchText = "$title $artist".lowercase()
    )

    @Test
    fun `nested AND OR NOT rules filter accurately`() {
        val nowMs = 1_700_000_000_000L
        val tracks = listOf(
            track(1, "Oud Calm", "Tariq", "flac", 150_000L, nowMs / 1000L - 86400L),
            track(2, "Loud Rock", "Ziad", "mp3", 220_000L, nowMs / 1000L - 86400L),
            track(3, "Night Jazz", "Layla", "flac", 260_000L, nowMs / 1000L - 86400L)
        )
        val ctx = SmartEvalContext.build(
            personal = listOf(
                TrackPersonalStateEntity(fingerprint = "fp_1", isFavorite = true, ratingHalfStars = 9, playCount = 5),
                TrackPersonalStateEntity(fingerprint = "fp_2", isFavorite = false, ratingHalfStars = 4, playCount = 0),
                TrackPersonalStateEntity(fingerprint = "fp_3", isFavorite = true, ratingHalfStars = 8, playCount = 2)
            ),
            tags = listOf(TagEntity(id = 1, name = "Vinyl", groupName = "Source", colorArgb = 0xFFFFFFFF)),
            trackTags = listOf(TrackTagCrossRef("fp_1", 1)),
            moods = listOf(MoodEntity(id = 1, name = "Calm", iconKey = "spa", colorArgb = 0xFFFFFFFF, isBuiltIn = true)),
            trackMoods = listOf(TrackMoodCrossRef("fp_1", 1, 80)),
            notes = listOf(NoteEntity(id = 1, targetType = "track", targetKey = "fp_3", body = "great trumpet solo")),
            nowMs = nowMs
        )

        val spec = SmartPlaylistSpec(
            root = SmartRuleGroup(
                operator = RuleOperator.AND,
                conditions = listOf(SmartRuleCondition(RuleField.FORMAT, RuleComparison.EQUALS, "flac")),
                subgroups = listOf(
                    SmartRuleGroup(
                        operator = RuleOperator.OR,
                        conditions = listOf(
                            SmartRuleCondition(RuleField.MOOD, RuleComparison.EQUALS, "calm"),
                            SmartRuleCondition(RuleField.NOTE, RuleComparison.CONTAINS, "trumpet")
                        )
                    ),
                    SmartRuleGroup(
                        operator = RuleOperator.NOT,
                        conditions = listOf(SmartRuleCondition(RuleField.TAG, RuleComparison.EQUALS, "vinyl"))
                    )
                )
            ),
            sortBy = "rating_desc",
            limit = 10
        )

        val matched = SmartPlaylistEngine.evaluate(tracks, spec, ctx)
        assertEquals(listOf(3L), matched.map { it.id })
    }

    @Test
    fun `built-in presets execute cleanly`() {
        val presets = SmartPlaylistEngine.builtInPresets()
        assertTrue(presets.size >= 5)
        val nowMs = 1_700_000_000_000L
        val tracks = listOf(track(1, "Short", "A", "flac", 120_000L, nowMs / 1000L - 100L))
        val ctx = SmartEvalContext(emptyMap(), emptyMap(), emptyMap(), emptyMap(), nowMs)
        val shortPreset = presets.first { it.first == "Short on Time" }.second
        assertEquals(1, SmartPlaylistEngine.evaluate(tracks, shortPreset, ctx).size)
    }
}
