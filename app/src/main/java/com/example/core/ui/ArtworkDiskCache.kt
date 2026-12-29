package com.example.core.ui

import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.palette.graphics.Palette
import java.io.File
import java.io.FileOutputStream

/**
 * Palette ARGB integers extracted from artwork for persistence in Room.
 */
data class ExtractedPaletteInts(
    val dominantArgb: Int = 0,
    val vibrantArgb: Int = 0,
    val lightVibrantArgb: Int = 0,
    val darkVibrantArgb: Int = 0,
    val mutedArgb: Int = 0,
    val darkMutedArgb: Int = 0,
    val lightMutedArgb: Int = 0
)

/**
 * App-private WebP disk cache storing:
 *  - 256px thumbnails under filesDir/artwork_cache/thumbs/
 *  - 1080px covers under filesDir/artwork_cache/covers/
 *
 * File names embed songId + lastModifiedMs + sizeBytes so modified files never collide with stale caches.
 */
object ArtworkDiskCache {
    const val THUMB_MAX_PX = 256
    const val COVER_MAX_PX = 1080
    private const val ROOT_DIR = "artwork_cache"
    private const val THUMB_DIR = "thumbs"
    private const val COVER_DIR = "covers"
    private const val THUMB_QUALITY = 82
    private const val COVER_QUALITY = 86

    private fun rootDir(context: Context): File =
        File(context.applicationContext.filesDir, ROOT_DIR)

    fun thumbsDir(context: Context): File =
        File(rootDir(context), THUMB_DIR).apply { if (!exists()) mkdirs() }

    fun coversDir(context: Context): File =
        File(rootDir(context), COVER_DIR).apply { if (!exists()) mkdirs() }

    fun buildFileName(trackId: Long, lastModifiedMs: Long, sizeBytes: Long): String =
        "${trackId}_${lastModifiedMs}_${sizeBytes}.webp"

    fun thumbFile(context: Context, trackId: Long, lastModifiedMs: Long, sizeBytes: Long): File =
        File(thumbsDir(context), buildFileName(trackId, lastModifiedMs, sizeBytes))

    fun coverFile(context: Context, trackId: Long, lastModifiedMs: Long, sizeBytes: Long): File =
        File(coversDir(context), buildFileName(trackId, lastModifiedMs, sizeBytes))

    fun writeWebp(bitmap: Bitmap, dest: File, quality: Int): Boolean {
        val parent = dest.parentFile ?: return false
        if (!parent.exists()) parent.mkdirs()
        val tmp = File(parent, "${dest.name}.tmp")
        return try {
            @Suppress("DEPRECATION")
            val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                Bitmap.CompressFormat.WEBP_LOSSY
            } else {
                Bitmap.CompressFormat.WEBP
            }
            FileOutputStream(tmp).use { out ->
                if (!bitmap.compress(format, quality.coerceIn(50, 95), out)) {
                    tmp.delete()
                    return false
                }
                out.flush()
            }
            if (dest.exists()) dest.delete()
            val renamed = tmp.renameTo(dest)
            if (!renamed) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
            dest.exists() && dest.length() > 0L
        } catch (_: Exception) {
            runCatching { tmp.delete() }
            false
        }
    }

    /**
     * Scales [source] down proportionally so its longest edge is at most [maxPx].
     * Returns [source] itself if already within bounds.
     */
    fun scaleToMaxPx(source: Bitmap, maxPx: Int): Bitmap {
        val w = source.width
        val h = source.height
        val longest = maxOf(w, h)
        if (longest <= maxPx || w <= 0 || h <= 0) return source
        val scale = maxPx.toFloat() / longest.toFloat()
        val targetW = (w * scale).toInt().coerceAtLeast(1)
        val targetH = (h * scale).toInt().coerceAtLeast(1)
        return runCatching {
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        }.getOrDefault(source)
    }

    /**
     * Writes both 1080px WebP cover and 256px WebP thumbnail atomically.
     * Returns (thumbPath, coverPath) on success or null on failure.
     */
    fun writeThumbAndCover(
        context: Context,
        trackId: Long,
        lastModifiedMs: Long,
        sizeBytes: Long,
        source: Bitmap
    ): Pair<String, String>? {
        val coverBmp = scaleToMaxPx(source, COVER_MAX_PX)
        val thumbBmp = scaleToMaxPx(coverBmp, THUMB_MAX_PX)
        val coverDest = coverFile(context, trackId, lastModifiedMs, sizeBytes)
        val thumbDest = thumbFile(context, trackId, lastModifiedMs, sizeBytes)
        val coverOk = writeWebp(coverBmp, coverDest, COVER_QUALITY)
        val thumbOk = writeWebp(thumbBmp, thumbDest, THUMB_QUALITY)
        if (thumbBmp !== coverBmp && thumbBmp !== source) {
            runCatching { if (!thumbBmp.isRecycled) thumbBmp.recycle() }
        }
        if (coverBmp !== source) {
            runCatching { if (!coverBmp.isRecycled) coverBmp.recycle() }
        }
        return if (coverOk && thumbOk) thumbDest.absolutePath to coverDest.absolutePath else null
    }

    fun extractPaletteInts(bitmap: Bitmap): ExtractedPaletteInts {
        return runCatching {
            val pal = Palette.from(bitmap).maximumColorCount(16).generate()
            val dominant = pal.dominantSwatch?.rgb ?: 0
            val vibrant = pal.vibrantSwatch?.rgb ?: dominant
            val lightVibrant = pal.lightVibrantSwatch?.rgb ?: vibrant
            val darkVibrant = pal.darkVibrantSwatch?.rgb ?: dominant
            val muted = pal.mutedSwatch?.rgb ?: dominant
            val darkMuted = pal.darkMutedSwatch?.rgb ?: muted
            val lightMuted = pal.lightMutedSwatch?.rgb ?: muted
            ExtractedPaletteInts(
                dominantArgb = dominant,
                vibrantArgb = vibrant,
                lightVibrantArgb = lightVibrant,
                darkVibrantArgb = darkVibrant,
                mutedArgb = muted,
                darkMutedArgb = darkMuted,
                lightMutedArgb = lightMuted
            )
        }.getOrDefault(ExtractedPaletteInts())
    }

    fun deletePaths(thumbPath: String, coverPath: String) {
        if (thumbPath.isNotBlank()) runCatching { File(thumbPath).delete() }
        if (coverPath.isNotBlank()) runCatching { File(coverPath).delete() }
    }

    /**
     * Deletes any cached WebP files not present in [validPaths] to keep storage clean.
     */
    fun cleanupOrphanedFiles(context: Context, validPaths: Set<String>) {
        listOf(thumbsDir(context), coversDir(context)).forEach { dir ->
            val files = runCatching { dir.listFiles() }.getOrNull() ?: return@forEach
            files.forEach { f ->
                if (f.isFile && (f.name.endsWith(".tmp") || f.absolutePath !in validPaths)) {
                    runCatching { f.delete() }
                }
            }
        }
    }
}
