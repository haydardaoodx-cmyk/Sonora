package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.audio.dsp.DspConfig
import com.example.core.companion.BackupManager
import com.example.core.designsystem.ColorSource
import com.example.core.designsystem.NowPlayingLayout
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.library.data.db.AlarmEntity
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.EqPresetEntity
import com.example.core.library.data.db.LyricsEntity
import com.example.core.library.data.db.NoteEntity
import com.example.core.library.data.db.PlayEventEntity
import com.example.core.library.data.db.SonoraDatabase
import com.example.core.library.data.db.TrackPersonalStateEntity
import com.example.core.library.playlists.RuleComparison
import com.example.core.library.playlists.RuleField
import com.example.core.library.playlists.RuleOperator
import com.example.core.library.playlists.SmartPlaylistSpec
import com.example.core.library.playlists.SmartRuleCondition
import com.example.core.library.playlists.SmartRuleGroup
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SonoraV3RobolectricTest {

    private lateinit var db: SonoraDatabase

    @Before
    fun setUp() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(ctx, SonoraDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `json round trips for ThemeConfig, DspConfig, and SmartPlaylistSpec`() {
        val theme = ThemeConfig(
            themeMode = ThemeMode.SCHEDULED,
            colorSource = ColorSource.CUSTOM,
            customSeedArgb = 0xFF83D9A6L,
            nowPlayingLayout = NowPlayingLayout.CASSETTE,
            blurStrengthDp = 18f
        )
        val decodedTheme = ThemeConfig.fromJson(theme.toJson())
        assertNotNull(decodedTheme)
        assertEquals(ThemeMode.SCHEDULED, decodedTheme!!.themeMode)
        assertEquals(ColorSource.CUSTOM, decodedTheme.colorSource)
        assertEquals(NowPlayingLayout.CASSETTE, decodedTheme.nowPlayingLayout)

        val dsp = DspConfig(eqBandCount = 15, eqGainsDb = List(15) { if (it == 0) 3.5f else 0f }, reverbEnabled = true)
        val decodedDsp = DspConfig.fromJson(dsp.toJson())
        assertEquals(15, decodedDsp.eqBandCount)
        assertEquals(3.5f, decodedDsp.eqGainsDb[0], 0.01f)
        assertEquals(true, decodedDsp.reverbEnabled)

        val spec = SmartPlaylistSpec(
            root = SmartRuleGroup(RuleOperator.AND, listOf(SmartRuleCondition(RuleField.FORMAT, RuleComparison.EQUALS, "flac"))),
            sortBy = "rating_desc",
            limit = 42
        )
        val decodedSpec = SmartPlaylistSpec.fromJson(spec.toJson())
        assertEquals("rating_desc", decodedSpec.sortBy)
        assertEquals(42, decodedSpec.limit)
        assertEquals(RuleField.FORMAT, decodedSpec.root.conditions.first().field)
    }

    @Test
    fun `Room v3 phaseDao and BackupManager export preview restore round trip`() = runBlocking {
        db.personalStateDao().upsert(TrackPersonalStateEntity("fp_1", ratingHalfStars = 9, isFavorite = true, playCount = 7))
        db.phaseDao().insertNote(NoteEntity(targetType = "track", targetKey = "fp_1", body = "Outro solo", timestampMs = 45_000L))
        db.phaseDao().upsertEqPreset(EqPresetEntity(name = "Studio Warm", presetJson = DspConfig(preampDb = -2f).toJson()))
        db.phaseDao().upsertLyrics(LyricsEntity(fingerprint = "fp_1", lrcContent = "[00:01.00]Hello", isRtl = false))
        db.phaseDao().insertPlayEvent(PlayEventEntity(fingerprint = "fp_1", title = "T1", artist = "A1", album = "Al1", genre = "Jazz", formatExtension = "flac", durationPlayedMs = 120_000L, playedAtMs = 1000L))
        db.phaseDao().insertBookmark(BookmarkEntity(fingerprint = "fp_1", positionMs = 30_000L, note = "Key quote"))
        db.phaseDao().upsertAlarm(AlarmEntity(label = "Wake", hour = 7, minute = 15, enabled = true, gradualFadeSec = 30))

        val backupJson = BackupManager.exportJson(db, ThemeConfig(themeMode = ThemeMode.AMOLED))
        val preview = BackupManager.preview(backupJson)
        assertNotNull(preview)
        assertEquals(1, preview!!.ratingsCount)
        assertEquals(1, preview.notesCount)
        assertEquals(1, preview.eqPresetsCount)
        assertEquals(1, preview.lyricsCount)
        assertEquals(1, preview.playEventsCount)

        // Restore into a fresh in-memory database
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val targetDb = Room.inMemoryDatabaseBuilder(ctx, SonoraDatabase::class.java).allowMainThreadQueries().build()
        try {
            val restoredTheme = BackupManager.restore(backupJson, targetDb)
            assertNotNull(restoredTheme)
            assertEquals(ThemeMode.AMOLED, restoredTheme!!.themeMode)
            assertEquals(9, targetDb.personalStateDao().observeState("fp_1").first()?.ratingHalfStars)
            assertEquals(1, targetDb.phaseDao().getAllNotesSnapshot().size)
            assertEquals(1, targetDb.phaseDao().getAllEqPresetsSnapshot().size)
            assertEquals(1, targetDb.phaseDao().getAllLyricsSnapshot().size)
            assertEquals(1, targetDb.phaseDao().getPlayEventsSnapshot().size)
        } finally {
            targetDb.close()
        }
    }
}
