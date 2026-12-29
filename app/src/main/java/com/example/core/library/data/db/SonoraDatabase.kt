package com.example.core.library.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        TrackEntity::class,
        TrackFtsEntity::class,
        TrackPersonalStateEntity::class,
        PlaylistEntity::class,
        PlaylistTrackCrossRef::class,
        TagEntity::class,
        TrackTagCrossRef::class,
        MoodEntity::class,
        TrackMoodCrossRef::class,
        NoteEntity::class,
        ScanReportEntity::class,
        ScanReportItemEntity::class,
        PlaybackQueueItemEntity::class,
        PlaybackSnapshotEntity::class,
        PlaylistFolderEntity::class,
        PlaylistMetaEntity::class,
        RecentSearchEntity::class,
        TagEditHistoryEntity::class,
        EqPresetEntity::class,
        TrackLoudnessEntity::class,
        LyricsEntity::class,
        PlayEventEntity::class,
        BookmarkEntity::class,
        AlarmEntity::class,
        ScrobbleQueueEntity::class,
        TrackArtistRelationEntity::class,
        TrackGenreRelationEntity::class,
        TrackArtCacheEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class SonoraDatabase : RoomDatabase() {
    abstract fun trackDao(): TrackDao
    abstract fun personalStateDao(): PersonalStateDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun tagAndMoodDao(): TagAndMoodDao
    abstract fun scanReportDao(): ScanReportDao
    abstract fun queueDao(): QueueDao
    abstract fun phaseDao(): PhaseDao
    abstract fun artCacheDao(): ArtCacheDao

    companion object {
        const val DB_NAME = "sonora_library.db"

        fun builtInMoods(): List<MoodEntity> = listOf(
            MoodEntity(name = "Calm", iconKey = "self_improvement", colorArgb = 0xFF83D9A6, isBuiltIn = true),
            MoodEntity(name = "Focus", iconKey = "center_focus_strong", colorArgb = 0xFF9CC0FF, isBuiltIn = true),
            MoodEntity(name = "Energetic", iconKey = "bolt", colorArgb = 0xFFFF9B66, isBuiltIn = true),
            MoodEntity(name = "Late Night", iconKey = "nightlight", colorArgb = 0xFFC4B5FD, isBuiltIn = true),
            MoodEntity(name = "Nostalgic", iconKey = "album", colorArgb = 0xFFF2C86B, isBuiltIn = true),
            MoodEntity(name = "Melancholic", iconKey = "water_drop", colorArgb = 0xFFFFB1C4, isBuiltIn = true)
        )

        fun build(context: Context): SonoraDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                SonoraDatabase::class.java,
                DB_NAME
            )
                .addMigrations(
                    SonoraMigrations.MIGRATION_1_2,
                    SonoraPhaseMigrations.MIGRATION_2_3,
                    SonoraPhaseMigrations.MIGRATION_3_4,
                    SonoraPhaseMigrations.MIGRATION_4_5,
                    ArtCacheMigrations.MIGRATION_5_6
                )
                .fallbackToDestructiveMigrationOnDowngrade(false)
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        builtInMoods().forEach { m ->
                            db.execSQL(
                                "INSERT OR IGNORE INTO moods (name, iconKey, colorArgb, isBuiltIn) VALUES (?, ?, ?, ?)",
                                arrayOf<Any>(m.name, m.iconKey, m.colorArgb, if (m.isBuiltIn) 1 else 0)
                            )
                        }
                    }
                })
                .build()
        }

        fun buildInMemory(context: Context): SonoraDatabase {
            return Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                SonoraDatabase::class.java
            )
                .allowMainThreadQueries()
                .build()
        }
    }
}
