package com.example.core.library.data.db

import androidx.compose.ui.graphics.Color
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.core.designsystem.SonoraArtworkPalette
import kotlinx.coroutines.flow.Flow

/**
 * Persisted artwork & Palette cache metadata keyed by [trackId].
 * Both [thumbPath] (256px WebP) and [coverPath] (1080px WebP) live in app-private storage.
 */
@Entity(
    tableName = "track_art_cache",
    indices = [Index(value = ["hasArt"])]
)
data class TrackArtCacheEntity(
    @PrimaryKey val trackId: Long,
    val lastModifiedMs: Long,
    val sizeBytes: Long,
    val hasArt: Boolean,
    val thumbPath: String,
    val coverPath: String,
    val dominantArgb: Int = 0,
    val vibrantArgb: Int = 0,
    val lightVibrantArgb: Int = 0,
    val darkVibrantArgb: Int = 0,
    val mutedArgb: Int = 0,
    val darkMutedArgb: Int = 0,
    val lightMutedArgb: Int = 0,
    val updatedAtMs: Long = System.currentTimeMillis()
) {
    fun matchesFile(lastModifiedMs: Long, sizeBytes: Long): Boolean =
        this.lastModifiedMs == lastModifiedMs && this.sizeBytes == sizeBytes

    fun cacheKeySuffix(): String = "${trackId}_${lastModifiedMs}_${sizeBytes}"

    fun toArtworkPalette(fallbackAccent: Color): SonoraArtworkPalette {
        if (!hasArt || (dominantArgb == 0 && vibrantArgb == 0 && mutedArgb == 0)) {
            return SonoraArtworkPalette.fromAccent(fallbackAccent)
        }
        val dominant = if (dominantArgb != 0) Color(dominantArgb) else fallbackAccent
        val vibrant = if (vibrantArgb != 0) Color(vibrantArgb) else dominant
        val lightVibrant = if (lightVibrantArgb != 0) Color(lightVibrantArgb) else vibrant
        val darkVibrant = if (darkVibrantArgb != 0) Color(darkVibrantArgb) else dominant
        val muted = if (mutedArgb != 0) Color(mutedArgb) else dominant
        val darkMuted = if (darkMutedArgb != 0) Color(darkMutedArgb) else muted
        val lightMuted = if (lightMutedArgb != 0) Color(lightMutedArgb) else muted
        return SonoraArtworkPalette(
            dominant = dominant,
            vibrant = vibrant,
            lightVibrant = lightVibrant,
            darkVibrant = darkVibrant,
            muted = muted,
            darkMuted = darkMuted,
            lightMuted = lightMuted,
            isFromArtwork = true
        )
    }
}

@Dao
interface ArtCacheDao {
    @Query("SELECT * FROM track_art_cache")
    fun observeAll(): Flow<List<TrackArtCacheEntity>>

    @Query("SELECT * FROM track_art_cache WHERE trackId = :trackId LIMIT 1")
    fun observeByTrackId(trackId: Long): Flow<TrackArtCacheEntity?>

    @Query("SELECT * FROM track_art_cache WHERE trackId = :trackId LIMIT 1")
    suspend fun getByTrackId(trackId: Long): TrackArtCacheEntity?

    @Query("SELECT * FROM track_art_cache")
    suspend fun getAllSnapshot(): List<TrackArtCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: TrackArtCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<TrackArtCacheEntity>)

    @Query("DELETE FROM track_art_cache WHERE trackId IN (:ids)")
    suspend fun deleteByTrackIds(ids: List<Long>)

    @Query("DELETE FROM track_art_cache WHERE trackId NOT IN (SELECT id FROM tracks WHERE isMissing = 0)")
    suspend fun deleteMissingTracks(): Int
}

object ArtCacheMigrations {
    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `track_art_cache` (
                    `trackId` INTEGER NOT NULL,
                    `lastModifiedMs` INTEGER NOT NULL,
                    `sizeBytes` INTEGER NOT NULL,
                    `hasArt` INTEGER NOT NULL,
                    `thumbPath` TEXT NOT NULL,
                    `coverPath` TEXT NOT NULL,
                    `dominantArgb` INTEGER NOT NULL,
                    `vibrantArgb` INTEGER NOT NULL,
                    `lightVibrantArgb` INTEGER NOT NULL,
                    `darkVibrantArgb` INTEGER NOT NULL,
                    `mutedArgb` INTEGER NOT NULL,
                    `darkMutedArgb` INTEGER NOT NULL,
                    `lightMutedArgb` INTEGER NOT NULL,
                    `updatedAtMs` INTEGER NOT NULL,
                    PRIMARY KEY(`trackId`)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_track_art_cache_hasArt` ON `track_art_cache` (`hasArt`)")
        }
    }
}
