package com.example.core.ui

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.painter.Painter
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import coil3.decode.DataSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.key.Keyer
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.Options
import coil3.size.pxOrElse
import androidx.compose.foundation.Image
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.Collections

/**
 * Stable Coil 3 request model for local embedded artwork, folder cover images,
 * and MediaStore album art URIs.
 */
data class SonoraArtKey(
    val contentUri: String?,
    val filePath: String?,
    val albumId: Long?,
    val maxPx: Int = 512
) {
    val stableKey: String
        get() = "${contentUri.orEmpty()}|${albumId ?: -1L}|$maxPx"
}

class SonoraArtKeyer : Keyer<SonoraArtKey> {
    override fun key(data: SonoraArtKey, options: Options): String {
        val w = options.size.width.pxOrElse { data.maxPx }
        val h = options.size.height.pxOrElse { data.maxPx }
        val req = maxOf(w, h).coerceIn(64, 1024)
        return "${data.contentUri.orEmpty()}|${data.albumId ?: -1L}|$req"
    }
}

/**
 * Coil 3 Fetcher that decodes embedded audio pictures, folder covers, and MediaStore album art
 * with strict two-pass bounds checking and bounded stream reading to prevent OOMs on large covers.
 */
class SonoraArtFetcher(
    private val context: Context,
    private val data: SonoraArtKey,
    private val options: Options
) : Fetcher {

    override suspend fun fetch(): FetchResult? = withContext(Dispatchers.IO) {
        val w = options.size.width.pxOrElse { data.maxPx }
        val h = options.size.height.pxOrElse { data.maxPx }
        val targetPx = maxOf(w, h).coerceIn(96, 1024)
        val cacheKey = "${data.stableKey}|$targetPx"
        if (AlbumArtResolver.isKnownMissing(cacheKey)) return@withContext null

        val bitmap = AlbumArtResolver.loadBitmapDirect(
            context = context,
            contentUri = data.contentUri,
            filePath = data.filePath,
            albumId = data.albumId,
            maxSizePx = targetPx
        )
        if (bitmap == null) {
            AlbumArtResolver.markMissing(cacheKey)
            return@withContext null
        }
        ImageFetchResult(
            image = bitmap.asImage(shareable = true),
            isSampled = true,
            dataSource = DataSource.DISK
        )
    }

    class Factory(private val context: Context) : Fetcher.Factory<SonoraArtKey> {
        override fun create(
            data: SonoraArtKey,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = SonoraArtFetcher(context.applicationContext, data, options)
    }
}

/**
 * Safe artwork resolver & Palette accent extractor with bounded bitmap sizes and zero network access.
 */
object AlbumArtResolver {
    private val FOLDER_ART_NAMES = listOf(
        "cover.jpg", "cover.jpeg", "cover.png", "cover.webp",
        "folder.jpg", "folder.jpeg", "folder.png",
        "album.jpg", "album.png", "front.jpg", "front.png"
    )
    private const val MAX_ART_BYTES = 8 * 1024 * 1024 // 8 MB safety ceiling

    private val missingKeys = Collections.synchronizedSet(mutableSetOf<String>())
    private val accentCache = LruCache<String, Int>(64)

    fun isKnownMissing(key: String): Boolean = key in missingKeys
    fun markMissing(key: String) { missingKeys.add(key) }
    fun clearMissingCache() { missingKeys.clear() }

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

    internal fun loadBitmapDirect(
        context: Context,
        contentUri: String?,
        filePath: String?,
        albumId: Long?,
        maxSizePx: Int
    ): Bitmap? {
        return loadEmbeddedPicture(context, contentUri, maxSizePx)
            ?: loadFolderCover(filePath, maxSizePx)
            ?: loadMediaStoreAlbumArt(context, albumId, maxSizePx)
    }

    private fun accentCacheKey(contentUri: String?, albumId: Long?): String =
        if (albumId != null && albumId > 0L) "album:$albumId" else "uri:${contentUri.orEmpty()}"

    fun getCachedSeedColor(contentUri: String?, albumId: Long?): Color? {
        val key = accentCacheKey(contentUri, albumId)
        return accentCache.get(key)?.let { Color(it) }
    }

    suspend fun extractSeedColor(
        context: Context,
        contentUri: String?,
        filePath: String?,
        albumId: Long?
    ): Color? = withContext(Dispatchers.IO) {
        val key = accentCacheKey(contentUri, albumId)
        accentCache.get(key)?.let { return@withContext Color(it) }
        val tinyBitmap = loadBitmapDirect(context, contentUri, filePath, albumId, maxSizePx = 128)
            ?: return@withContext null
        try {
            val extracted = extractAccentColor(tinyBitmap)
            if (extracted != null) {
                accentCache.put(key, extracted.hashCode())
            }
            extracted
        } finally {
            runCatching { if (!tinyBitmap.isRecycled) tinyBitmap.recycle() }
        }
    }

    fun extractAccentColor(bitmap: Bitmap): Color? {
        return runCatching {
            val palette = Palette.from(bitmap).maximumColorCount(12).generate()
            val swatch = palette.vibrantSwatch
                ?: palette.lightVibrantSwatch
                ?: palette.mutedSwatch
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
            if (bytes.size > MAX_ART_BYTES) return null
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
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
            opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, maxSizePx)
            opts.inJustDecodeBounds = false
            opts.inPreferredConfig = Bitmap.Config.RGB_565
            BitmapFactory.decodeFile(cover.absolutePath, opts)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadMediaStoreAlbumArt(context: Context, albumId: Long?, maxSizePx: Int): Bitmap? {
        val uri = mediaStoreAlbumArtUri(albumId) ?: return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            context.contentResolver.openInputStream(uri)?.use { stream: InputStream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeDownsampled(bytes: ByteArray, maxSizePx: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, maxSizePx)
        opts.inJustDecodeBounds = false
        opts.inPreferredConfig = Bitmap.Config.RGB_565
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }

    internal fun calculateInSampleSize(width: Int, height: Int, reqSize: Int): Int {
        var inSampleSize = 1
        val safeReq = reqSize.coerceAtLeast(32)
        if (width > safeReq || height > safeReq) {
            val halfW = width / 2
            val halfH = height / 2
            while ((halfW / inSampleSize) >= safeReq && (halfH / inSampleSize) >= safeReq) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}

/**
 * Preloads the previous 2 and next 2 queue covers into Coil's memory & disk cache at
 * Now Playing resolution, and extracts their accent colors ahead of time off the main thread.
 */
object ArtworkPreloader {
    suspend fun preloadNeighbors(
        context: Context,
        items: List<Triple<String?, String?, Long?>>, // contentUri, filePath, albumId
        currentIndex: Int,
        nowPlayingPx: Int = 720
    ) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val loader = SingletonImageLoader.get(context.applicationContext)
        val start = (currentIndex - 2).coerceAtLeast(0)
        val end = (currentIndex + 2).coerceAtMost(items.lastIndex)
        for (i in start..end) {
            val (uri, path, albumId) = items[i]
            val key = SonoraArtKey(uri, path, albumId, nowPlayingPx)
            val request = ImageRequest.Builder(context.applicationContext)
                .data(key)
                .size(nowPlayingPx)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
            runCatching { loader.enqueue(request) }
            runCatching { AlbumArtResolver.extractSeedColor(context.applicationContext, uri, path, albumId) }
        }
    }
}

/**
 * Coil 3-powered artwork composable with sized downsampling, disk+memory caching,
 * previous-frame retention (never flashes blank before the new image is ready),
 * graceful vinyl placeholder, and optional accent seed extraction.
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
    maxDecodePx: Int = 256,
    onAccentColor: ((Color?) -> Unit)? = null
) {
    val context = LocalContext.current
    val artKey = remember(contentUri, filePath, albumId, maxDecodePx) {
        SonoraArtKey(contentUri, filePath, albumId, maxDecodePx)
    }
    val request = remember(context, artKey) {
        ImageRequest.Builder(context)
            .data(artKey)
            .size(maxDecodePx)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    if (onAccentColor != null) {
        LaunchedEffect(contentUri, filePath, albumId) {
            onAccentColor(AlbumArtResolver.extractSeedColor(context, contentUri, filePath, albumId))
        }
    }

    val painter = rememberAsyncImagePainter(model = request)
    val state = painter.state.value
    var lastSuccessPainter by remember { mutableStateOf<Painter?>(null) }

    if (state is AsyncImagePainter.State.Success) {
        lastSuccessPainter = state.painter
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
        when {
            state is AsyncImagePainter.State.Success -> {
                Image(
                    painter = painter,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            lastSuccessPainter != null && state is AsyncImagePainter.State.Loading -> {
                // Keep the previous image visible until the incoming artwork is decoded & ready.
                Image(
                    painter = lastSuccessPainter!!,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                ArtworkPlaceholder(contentDescription = contentDescription, iconSize = iconSize)
            }
        }
    }
}

@Composable
private fun ArtworkPlaceholder(contentDescription: String?, iconSize: Dp) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Rounded.Album,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            modifier = Modifier.size(iconSize)
        )
    }
}
