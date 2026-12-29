package com.example.core.ui

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.palette.graphics.Palette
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/**
 * Stable Coil 3 request model for local embedded artwork, folder cover images,
 * and MediaStore album art URIs.
 */
data class SonoraArtKey(
    val contentUri: String?,
    val filePath: String?,
    val albumId: Long?,
    val maxPx: Int = 512,
    val songId: Long = 0L,
    val lastModifiedMs: Long = 0L,
    val skipThumbnailCache: Boolean = false
) {
    val stableKey: String
        get() = "$songId|$lastModifiedMs|${contentUri.orEmpty()}|${filePath.orEmpty()}|${albumId ?: -1L}|$maxPx|${if (skipThumbnailCache) 1 else 0}"

    val hasAnySource: Boolean
        get() = !contentUri.isNullOrBlank() || !filePath.isNullOrBlank() || (albumId != null && albumId > 0L)
}

class SonoraArtKeyer : Keyer<SonoraArtKey> {
    override fun key(data: SonoraArtKey, options: Options): String {
        val w = options.size.width.pxOrElse { data.maxPx }
        val h = options.size.height.pxOrElse { data.maxPx }
        val req = maxOf(w, h).coerceIn(64, 1280)
        return "${data.songId}|${data.lastModifiedMs}|${data.contentUri.orEmpty()}|${data.filePath.orEmpty()}|${data.albumId ?: -1L}|$req|${if (data.skipThumbnailCache) "hi" else "std"}"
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
        if (!data.hasAnySource) return@withContext null
        val w = options.size.width.pxOrElse { data.maxPx }
        val h = options.size.height.pxOrElse { data.maxPx }
        val targetPx = maxOf(w, h).coerceIn(96, 1280)
        val cacheKey = "${data.songId}|${data.lastModifiedMs}|${data.contentUri.orEmpty()}|${data.filePath.orEmpty()}|${data.albumId ?: -1L}|$targetPx"
        if (AlbumArtResolver.isKnownMissing(cacheKey)) return@withContext null

        val bitmap = AlbumArtResolver.loadBitmapDirect(
            context = context,
            contentUri = data.contentUri,
            filePath = data.filePath,
            albumId = data.albumId,
            maxSizePx = targetPx,
            skipThumbnailCache = data.skipThumbnailCache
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
    private const val MISSING_TTL_MS = 180_000L // Retry missing art after 3 minutes or after scan

    private val missingKeys = LruCache<String, Long>(512)
    private val accentCache = LruCache<String, Int>(128)

    fun isKnownMissing(key: String): Boolean {
        val ts = synchronized(missingKeys) { missingKeys.get(key) } ?: return false
        if (System.currentTimeMillis() - ts > MISSING_TTL_MS) {
            synchronized(missingKeys) { missingKeys.remove(key) }
            return false
        }
        return true
    }

    fun markMissing(key: String) {
        synchronized(missingKeys) { missingKeys.put(key, System.currentTimeMillis()) }
    }

    fun clearMissingCache() {
        synchronized(missingKeys) { missingKeys.evictAll() }
    }

    fun mediaStoreAlbumArtUri(albumId: Long?): Uri? {
        if (albumId == null || albumId <= 0L) return null
        return ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
    }

    private fun mediaStoreAlbumEntryUri(albumId: Long?): Uri? {
        if (albumId == null || albumId <= 0L) return null
        return ContentUris.withAppendedId(MediaStore.Audio.Albums.EXTERNAL_CONTENT_URI, albumId)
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

    private val paletteCache = LruCache<String, com.example.core.designsystem.SonoraArtworkPalette>(96)

    private fun paletteCacheKey(songId: Long, lastModifiedMs: Long, contentUri: String?, albumId: Long?): String =
        if (songId > 0L) "song:$songId:$lastModifiedMs"
        else accentCacheKey(contentUri, albumId)

    fun getCachedPalette(
        songId: Long,
        lastModifiedMs: Long,
        contentUri: String?,
        albumId: Long?
    ): com.example.core.designsystem.SonoraArtworkPalette? {
        val key = paletteCacheKey(songId, lastModifiedMs, contentUri, albumId)
        return synchronized(paletteCache) { paletteCache.get(key) }
    }

    suspend fun extractArtworkPalette(
        context: Context,
        songId: Long,
        lastModifiedMs: Long,
        contentUri: String?,
        filePath: String?,
        albumId: Long?,
        fallbackAccent: Color
    ): com.example.core.designsystem.SonoraArtworkPalette {
        val key = paletteCacheKey(songId, lastModifiedMs, contentUri, albumId)
        synchronized(paletteCache) { paletteCache.get(key) }?.let { return it }
        val tinyBitmap = withContext(Dispatchers.IO) {
            loadBitmapDirect(context, contentUri, filePath, albumId, maxSizePx = 128, skipThumbnailCache = false)
        } ?: return com.example.core.designsystem.SonoraArtworkPalette.fromAccent(fallbackAccent)
        return try {
            val extracted = withContext(Dispatchers.Default) {
                com.example.core.designsystem.SonoraColorEngine.extractArtworkPalette(tinyBitmap, fallbackAccent)
            }
            synchronized(paletteCache) { paletteCache.put(key, extracted) }
            if (extracted.isFromArtwork) {
                synchronized(accentCache) { accentCache.put(accentCacheKey(contentUri, albumId), extracted.vibrant.toArgb()) }
            }
            extracted
        } finally {
            runCatching { if (!tinyBitmap.isRecycled) tinyBitmap.recycle() }
        }
    }

    internal fun loadBitmapDirect(
        context: Context,
        contentUri: String?,
        filePath: String?,
        albumId: Long?,
        maxSizePx: Int,
        skipThumbnailCache: Boolean = false
    ): Bitmap? {
        return try {
            // Never reuse small cached thumbnails for large Now Playing artwork requests.
            if (!skipThumbnailCache && maxSizePx <= 400) {
                ThumbnailDiskCache.read(context, contentUri, filePath, albumId, maxSizePx)?.let {
                    return it
                }
            }
            val decoded = loadEmbeddedPicture(context, contentUri, maxSizePx)
                ?: loadFolderCover(filePath, maxSizePx)
                ?: loadMediaStoreAlbumArt(context, contentUri, albumId, maxSizePx)
            if (decoded != null && !skipThumbnailCache && maxSizePx <= 400) {
                ThumbnailDiskCache.write(context, contentUri, filePath, albumId, maxSizePx, decoded)
            }
            decoded
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun accentCacheKey(contentUri: String?, albumId: Long?): String =
        if (albumId != null && albumId > 0L) "album:$albumId" else "uri:${contentUri.orEmpty()}"

    fun getCachedSeedColor(contentUri: String?, albumId: Long?): Color? {
        val key = accentCacheKey(contentUri, albumId)
        return synchronized(accentCache) { accentCache.get(key) }?.let { Color(it) }
    }

    suspend fun extractSeedColor(
        context: Context,
        contentUri: String?,
        filePath: String?,
        albumId: Long?
    ): Color? = withContext(Dispatchers.IO) {
        val key = accentCacheKey(contentUri, albumId)
        synchronized(accentCache) { accentCache.get(key) }?.let { return@withContext Color(it) }
        val tinyBitmap = loadBitmapDirect(context, contentUri, filePath, albumId, maxSizePx = 128)
            ?: return@withContext null
        try {
            val extracted = extractAccentColor(tinyBitmap)
            if (extracted != null) {
                synchronized(accentCache) { accentCache.put(key, extracted.toArgb()) }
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
            val parsed = Uri.parse(contentUri)
            if (parsed.scheme.isNullOrBlank()) {
                retriever.setDataSource(contentUri)
            } else {
                retriever.setDataSource(context, parsed)
            }
            val bytes = retriever.embeddedPicture ?: return null
            if (bytes.size > MAX_ART_BYTES) return null
            decodeDownsampled(bytes, maxSizePx)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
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
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888
            BitmapFactory.decodeFile(cover.absolutePath, opts)
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun loadMediaStoreAlbumArt(
        context: Context,
        contentUri: String?,
        albumId: Long?,
        maxSizePx: Int
    ): Bitmap? {
        val resolver = context.contentResolver
        val size = maxSizePx.coerceIn(96, 1024)

        // Android 10+ (API 29+) preferred scoped-storage thumbnail loader.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            mediaStoreAlbumEntryUri(albumId)?.let { albumUri ->
                val thumb = runCatching {
                    resolver.loadThumbnail(albumUri, Size(size, size), null)
                }.getOrNull()
                if (thumb != null) return thumb
            }
            if (!contentUri.isNullOrBlank()) {
                val parsed = runCatching { Uri.parse(contentUri) }.getOrNull()
                if (parsed != null && parsed.scheme == "content") {
                    val thumb = runCatching {
                        resolver.loadThumbnail(parsed, Size(size, size), null)
                    }.getOrNull()
                    if (thumb != null) return thumb
                }
            }
        }

        // Legacy fallback for older Android versions and custom providers.
        val uri = mediaStoreAlbumArtUri(albumId) ?: return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            resolver.openInputStream(uri)?.use { stream: InputStream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        } catch (_: Exception) {
            null
        } catch (_: OutOfMemoryError) {
            null
        }
    }

    private fun decodeDownsampled(bytes: ByteArray, maxSizePx: Int): Bitmap? {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
        opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, maxSizePx)
        opts.inJustDecodeBounds = false
        opts.inPreferredConfig = Bitmap.Config.ARGB_8888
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
        nowPlayingPx: Int = 720,
        songIds: List<Long> = emptyList(),
        modifiedTimes: List<Long> = emptyList(),
        fallbackAccent: Color = Color(0xFF4F6DF5)
    ) = withContext(Dispatchers.IO) {
        if (items.isEmpty()) return@withContext
        val loader = SingletonImageLoader.get(context.applicationContext)
        val start = (currentIndex - 1).coerceAtLeast(0)
        val end = (currentIndex + 1).coerceAtMost(items.lastIndex)
        for (i in start..end) {
            val (uri, path, albumId) = items[i]
            val sId = songIds.getOrElse(i) { 0L }
            val modMs = modifiedTimes.getOrElse(i) { 0L }
            val key = SonoraArtKey(
                contentUri = uri,
                filePath = path,
                albumId = albumId,
                maxPx = nowPlayingPx,
                songId = sId,
                lastModifiedMs = modMs,
                skipThumbnailCache = true
            )
            if (!key.hasAnySource) continue
            val request = ImageRequest.Builder(context.applicationContext)
                .data(key)
                .size(nowPlayingPx)
                .memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()
            runCatching { loader.enqueue(request) }
            runCatching {
                AlbumArtResolver.extractArtworkPalette(
                    context = context.applicationContext,
                    songId = sId,
                    lastModifiedMs = modMs,
                    contentUri = uri,
                    filePath = path,
                    albumId = albumId,
                    fallbackAccent = fallbackAccent
                )
            }
        }
    }
}

private class LastPainterHolder(var painter: Painter? = null)

/**
 * Coil 3-powered artwork composable with sized downsampling, disk+memory caching,
 * reactive StateFlow observation, previous-frame retention during loads,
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
    songId: Long = 0L,
    lastModifiedMs: Long = 0L,
    skipThumbnailCache: Boolean = false,
    onAccentColor: ((Color?) -> Unit)? = null
) {
    val context = LocalContext.current
    val artKey = remember(songId, lastModifiedMs, contentUri, filePath, albumId, maxDecodePx, skipThumbnailCache) {
        SonoraArtKey(
            contentUri = contentUri,
            filePath = filePath,
            albumId = albumId,
            maxPx = maxDecodePx,
            songId = songId,
            lastModifiedMs = lastModifiedMs,
            skipThumbnailCache = skipThumbnailCache
        )
    }

    if (onAccentColor != null && artKey.hasAnySource) {
        LaunchedEffect(contentUri, filePath, albumId) {
            onAccentColor(AlbumArtResolver.extractSeedColor(context, contentUri, filePath, albumId))
        }
    }

    val boxModifier = modifier
        .clip(shape)
        .background(
            Brush.linearGradient(
                colors = listOf(
                    MaterialTheme.colorScheme.surfaceContainer,
                    MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.72f)
                )
            )
        )

    if (!artKey.hasAnySource) {
        Box(modifier = boxModifier, contentAlignment = Alignment.Center) {
            ArtworkPlaceholder(contentDescription = contentDescription, iconSize = iconSize)
        }
        return
    }

    val request = remember(context, artKey) {
        ImageRequest.Builder(context)
            .data(artKey)
            .size(maxDecodePx)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    val painter = rememberAsyncImagePainter(model = request)
    val state by painter.state.collectAsState()
    val lastSuccess = remember { LastPainterHolder() }

    when (val s = state) {
        is AsyncImagePainter.State.Success -> lastSuccess.painter = s.painter
        is AsyncImagePainter.State.Error, AsyncImagePainter.State.Empty -> lastSuccess.painter = null
        is AsyncImagePainter.State.Loading -> Unit
    }

    Box(modifier = boxModifier, contentAlignment = Alignment.Center) {
        val retained = lastSuccess.painter
        when {
            state is AsyncImagePainter.State.Success -> {
                Image(
                    painter = painter,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            retained != null && state is AsyncImagePainter.State.Loading -> {
                Image(
                    painter = retained,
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
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f),
            modifier = Modifier.size(iconSize)
        )
    }
}
