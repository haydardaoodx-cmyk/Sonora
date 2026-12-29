package com.example.core.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest

/**
 * Persistent disk thumbnail cache storing downsampled album art JPEGs inside
 * `<ExternalStorage>/Music/.thumbnail/` (with a `.nomedia` guard) whenever
 * All Files Access is granted, falling back gracefully to `cacheDir/thumbnails/`.
 *
 * Ensures instant frame-0 artwork decode during track transitions with zero placeholder flash.
 */
object ThumbnailDiskCache {
    private const val JPEG_QUALITY = 86
    private const val FOLDER_NAME = ".thumbnail"
    private const val NOMEDIA_NAME = ".nomedia"

    fun hasAllFilesAccess(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { Environment.isExternalStorageManager() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun resolveCacheDir(context: Context): File {
        if (hasAllFilesAccess()) {
            val musicDir = runCatching {
                @Suppress("DEPRECATION")
                File(Environment.getExternalStorageDirectory(), "Music")
            }.getOrNull()
            if (musicDir != null) {
                val thumbDir = File(musicDir, FOLDER_NAME)
                val ready = runCatching {
                    if (!thumbDir.exists()) thumbDir.mkdirs()
                    val noMedia = File(thumbDir, NOMEDIA_NAME)
                    if (!noMedia.exists()) noMedia.createNewFile()
                    thumbDir.isDirectory && thumbDir.canWrite()
                }.getOrDefault(false)
                if (ready) return thumbDir
            }
        }
        return File(context.cacheDir, "thumbnails").apply {
            if (!exists()) runCatching { mkdirs() }
        }
    }

    fun cacheLocationLabel(context: Context): String {
        val dir = resolveCacheDir(context)
        return if (dir.absolutePath.contains("/Music/.thumbnail")) {
            "Music/.thumbnail"
        } else {
            "App cache"
        }
    }

    fun buildKey(contentUri: String?, filePath: String?, albumId: Long?, targetPx: Int): String {
        val bucketPx = when {
            targetPx <= 256 -> 256
            targetPx <= 512 -> 512
            else -> 720
        }
        val base = when {
            albumId != null && albumId > 0L -> "album:$albumId:$bucketPx"
            !filePath.isNullOrBlank() -> "path:${filePath.lowercase()}:$bucketPx"
            else -> "uri:${contentUri.orEmpty()}:$bucketPx"
        }
        return sha1Hex(base)
    }

    internal fun sha1Hex(input: String): String {
        val md = MessageDigest.getInstance("SHA-1")
        val bytes = md.digest(input.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append("0123456789abcdef"[v ushr 4])
            sb.append("0123456789abcdef"[v and 0x0F])
        }
        return sb.toString()
    }

    fun read(
        context: Context,
        contentUri: String?,
        filePath: String?,
        albumId: Long?,
        targetPx: Int
    ): Bitmap? {
        val key = buildKey(contentUri, filePath, albumId, targetPx)
        val file = File(resolveCacheDir(context), "$key.jpg")
        if (!file.exists() || file.length() <= 64L) return null
        return runCatching {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    fun write(
        context: Context,
        contentUri: String?,
        filePath: String?,
        albumId: Long?,
        targetPx: Int,
        bitmap: Bitmap
    ) {
        if (bitmap.isRecycled) return
        val key = buildKey(contentUri, filePath, albumId, targetPx)
        val dir = resolveCacheDir(context)
        val dest = File(dir, "$key.jpg")
        if (dest.exists() && dest.length() > 64L) return
        val tmp = File(dir, "$key.tmp")
        runCatching {
            FileOutputStream(tmp).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
                out.flush()
            }
            if (tmp.length() > 64L) {
                if (dest.exists()) dest.delete()
                tmp.renameTo(dest)
            } else {
                tmp.delete()
            }
        }.onFailure {
            runCatching { tmp.delete() }
        }
    }

    fun clear(context: Context) {
        runCatching {
            resolveCacheDir(context).listFiles()?.forEach { file ->
                if (file.name != NOMEDIA_NAME) file.delete()
            }
        }
    }

    fun diskSizeBytes(context: Context): Long {
        return runCatching {
            resolveCacheDir(context).listFiles()
                ?.filter { it.isFile && it.name != NOMEDIA_NAME }
                ?.sumOf { it.length() } ?: 0L
        }.getOrDefault(0L)
    }
}
