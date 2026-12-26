package com.example.core.ui

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Resolves embedded audio artwork, folder cover art (cover/folder/album/front),
 * and MediaStore album art URIs with an in-memory LRU cache and zero external network calls.
 */
object AlbumArtResolver {
    private val FOLDER_ART_NAMES = listOf(
        "cover.jpg", "cover.jpeg", "cover.png", "cover.webp",
        "folder.jpg", "folder.jpeg", "folder.png",
        "album.jpg", "album.png", "front.jpg", "front.png"
    )

    private val memoryCache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    private val missingKeys = java.util.Collections.synchronizedSet(mutableSetOf<String>())

    fun mediaStoreAlbumArtUri(albumId: Long?): Uri? {
        if (albumId == null || albumId <= 0L) return null
        return ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
    }

    fun findFolderCoverFile(filePath: String?): File? {
        if (filePath.isNullOrBlank()) return null
        val parent = runCatching { File(filePath).parentFile }.getOrNull() ?: return null
        if (!parent.exists() || !parent.isDirectory) return null
        val files = runCatching { parent.listFiles() }.getOrNull() ?: return null
        return files.firstOrNull { file ->
            file.isFile && FOLDER_ART_NAMES.any { it.equals(file.name, ignoreCase = true) }
        }
    }

    suspend fun loadBitmap(
        context: Context,
        contentUri: String?,
        filePath: String?,
        albumId: Long?,
        maxSizePx: Int = 512
    ): Bitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "${contentUri.orEmpty()}|${albumId ?: -1L}|$maxSizePx"
        memoryCache.get(cacheKey)?.let { return@withContext it }
        if (cacheKey in missingKeys) return@withContext null

        val bitmap: Bitmap? =
            loadEmbeddedPicture(context, contentUri, maxSizePx)
                ?: loadFolderCover(filePath, maxSizePx)
                ?: loadMediaStoreAlbumArt(context, albumId, maxSizePx)

        if (bitmap != null) {
            memoryCache.put(cacheKey, bitmap)
        } else {
            missingKeys.add(cacheKey)
        }
        bitmap
    }

    fun clearMissingCache() {
        missingKeys.clear()
    }

    fun extractAccentColor(bitmap: Bitmap): Color? {
        return runCatching {
            val palette = Palette.from(bitmap).maximumColorCount(12).generate()
            val swatch = palette.vibrantSwatch
                ?: palette.lightVibrantSwatch
                ?: palette.dominantSwatch
            swatch?.rgb?.let { Color(it) }
        }.getOrNull()
    }

    private fun loadEmbeddedPicture(context: Context, contentUri: String?, maxSizePx: Int): Bitmap? {
        if (contentUri.isNullOrBlank()) return null
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, Uri.parse(contentUri))
            val bytes = retriever.embeddedPicture ?: return null
            decodeDownsampled(bytes, maxSizePx)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun loadFolderCover(filePath: String?, maxSizePx: Int): Bitmap? {
        val cover = findFolderCoverFile(filePath) ?: return null
        return try {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(cover.absolutePath, opts)
            opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, maxSizePx)
            opts.inJustDecodeBounds = false
            BitmapFactory.decodeFile(cover.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadMediaStoreAlbumArt(context: Context, albumId: Long?, maxSizePx: Int): Bitmap? {
        val uri = mediaStoreAlbumArtUri(albumId) ?: return null
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            decodeDownsampled(bytes, maxSizePx)
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeDownsampled(bytes: ByteArray, maxSizePx: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, maxSizePx)
        opts.inJustDecodeBounds = false
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    internal fun calculateInSampleSize(width: Int, height: Int, reqSize: Int): Int {
        var inSampleSize = 1
        if (width > reqSize || height > reqSize) {
            val halfW = width / 2
            val halfH = height / 2
            while ((halfW / inSampleSize) >= reqSize && (halfH / inSampleSize) >= reqSize) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}

/**
 * Displays embedded album art, folder cover art, or MediaStore album art,
 * with a clean styled vinyl placeholder when no artwork exists.
 */
@Composable
fun SonoraArtwork(
    contentUri: String?,
    filePath: String?,
    albumId: Long?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    iconSize: Dp = 24.dp,
    maxDecodePx: Int = 480,
    onAccentColor: ((Color?) -> Unit)? = null
) {
    val context = LocalContext.current
    var bitmap by remember(contentUri, filePath, albumId, maxDecodePx) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(contentUri, filePath, albumId, maxDecodePx) {
        val loaded = AlbumArtResolver.loadBitmap(context, contentUri, filePath, albumId, maxDecodePx)
        bitmap = loaded
        if (onAccentColor != null) {
            val color = if (loaded != null) {
                withContext(Dispatchers.Default) { AlbumArtResolver.extractAccentColor(loaded) }
            } else null
            onAccentColor(color)
        }
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        val current = bitmap
        if (current != null) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Album,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}
