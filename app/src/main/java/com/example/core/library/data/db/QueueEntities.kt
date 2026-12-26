package com.example.core.library.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Persistent playback queue entry surviving app kills and device reboots.
 */
@Entity(tableName = "playback_queue_items")
data class PlaybackQueueItemEntity(
    @PrimaryKey val position: Int,
    val instanceId: Long,
    val trackId: Long,
    val contentUri: String,
    val fingerprint: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long?,
    val filePath: String,
    val formatExtension: String,
    val durationMs: Long,
    val sampleRateHz: Int?,
    val bitrateKbps: Int?
)

/**
 * Singleton row storing active playback cursor, position, shuffle, and repeat modes.
 */
@Entity(tableName = "playback_snapshot")
data class PlaybackSnapshotEntity(
    @PrimaryKey val id: Int = 1,
    val currentQueueIndex: Int = 0,
    val positionMs: Long = 0L,
    val shuffleMode: String = "off", // off, random, smart
    val repeatMode: String = "off"   // off, all, one
)

@Dao
interface QueueDao {
    @Query("SELECT * FROM playback_queue_items ORDER BY position ASC")
    fun observeQueue(): Flow<List<PlaybackQueueItemEntity>>

    @Query("SELECT * FROM playback_queue_items ORDER BY position ASC")
    suspend fun getQueueSnapshot(): List<PlaybackQueueItemEntity>

    @Query("DELETE FROM playback_queue_items")
    suspend fun clearQueue()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueueItems(items: List<PlaybackQueueItemEntity>)

    @Transaction
    suspend fun replaceQueue(items: List<PlaybackQueueItemEntity>) {
        clearQueue()
        if (items.isNotEmpty()) {
            insertQueueItems(items)
        }
    }

    @Query("SELECT * FROM playback_snapshot WHERE id = 1 LIMIT 1")
    fun observeSnapshot(): Flow<PlaybackSnapshotEntity?>

    @Query("SELECT * FROM playback_snapshot WHERE id = 1 LIMIT 1")
    suspend fun getSnapshot(): PlaybackSnapshotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveSnapshot(snapshot: PlaybackSnapshotEntity)
}

object SonoraMigrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `playback_queue_items` (
                    `position` INTEGER NOT NULL,
                    `instanceId` INTEGER NOT NULL,
                    `trackId` INTEGER NOT NULL,
                    `contentUri` TEXT NOT NULL,
                    `fingerprint` TEXT NOT NULL,
                    `title` TEXT NOT NULL,
                    `artist` TEXT NOT NULL,
                    `album` TEXT NOT NULL,
                    `albumId` INTEGER,
                    `filePath` TEXT NOT NULL,
                    `formatExtension` TEXT NOT NULL,
                    `durationMs` INTEGER NOT NULL,
                    `sampleRateHz` INTEGER,
                    `bitrateKbps` INTEGER,
                    PRIMARY KEY(`position`)
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `playback_snapshot` (
                    `id` INTEGER NOT NULL,
                    `currentQueueIndex` INTEGER NOT NULL,
                    `positionMs` INTEGER NOT NULL,
                    `shuffleMode` TEXT NOT NULL,
                    `repeatMode` TEXT NOT NULL,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
        }
    }
}
