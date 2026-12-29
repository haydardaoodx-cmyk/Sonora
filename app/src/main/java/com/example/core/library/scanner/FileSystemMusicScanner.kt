package com.example.core.library.scanner

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.webkit.MimeTypeMap
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.ui.ThumbnailDiskCache
import com.kyant.taglib.TagLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

data class ExplorerFolderEntry(
    val path: String,
    val name: String,
    val parentPath: String,
    val directAudioCount: Int,
    val totalAudioCount: Int,
    val hasMusicSubfolders: Boolean,
    val hasNoMedia: Boolean
)

/**
 * Direct filesystem music folder browser & fast indexer enabled when
 * `MANAGE_EXTERNAL_STORAGE` is granted. Preserves existing Room/MediaStore URIs,
 * album IDs, and fingerprints so zero user data (tags, moods, play counts, ratings,
 * notes, bookmarks, playlists) is ever lost across rescans.
 */
object FileSystemMusicScanner {
    val AUDIO_EXTENSIONS: Set<String> = setOf(
        "mp3", "flac", "m4a", "mp4", "aac", "ogg", "opus", "wav",
        "wma", "aiff", "aif", "alac", "ape", "wv", "dsf", "dff", "mka"
    )

    private val SKIP_DIR_NAMES: Set<String> = setOf(
        ".thumbnail", ".thumbnails", ".trash", ".trashes", "cache", "code_cache",
        "lost+found", "thumbnails", "android"
    )

    fun hasAllFilesAccess(): Boolean = ThumbnailDiskCache.hasAllFilesAccess()

    fun storageRoot(): File {
        @Suppress("DEPRECATION")
        return Environment.getExternalStorageDirectory()
    }

    /**
     * Walks internal storage to discover every directory that directly contains
     * at least one supported audio file, plus recursive totals for the mini file explorer.
     */
    suspend fun discoverAllMusicFolders(
        respectNoMedia: Boolean = false
    ): List<DiscoveredFolder> = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess()) return@withContext emptyList()
        val root = storageRoot()
        if (!root.exists() || !root.canRead()) return@withContext emptyList()

        val counts = linkedMapOf<String, Pair<String, Int>>()
        walkDirectories(root, respectNoMedia) { dir, audioFiles ->
            if (audioFiles.isNotEmpty()) {
                val rel = ScanSettings.displayRelativePath(dir.absolutePath).ifBlank { dir.name }
                val key = ScanSettings.canonicalRelativePath(dir.absolutePath)
                val prev = counts[key]
                if (prev == null) {
                    counts[key] = rel to audioFiles.size
                } else {
                    counts[key] = prev.first to (prev.second + audioFiles.size)
                }
            }
        }
        counts.values
            .map { (path, count) ->
                DiscoveredFolder(
                    folderPath = path,
                    folderName = path.substringAfterLast('/').ifBlank { "Internal storage" },
                    trackCount = count
                )
            }
            .sortedWith(
                compareByDescending<DiscoveredFolder> { it.trackCount }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.folderName }
            )
    }

    /**
     * Builds the folder tree index for the in-app mini file explorer, returning only
     * folders that contain audio files (directly or inside nested subfolders).
     */
    suspend fun buildExplorerIndex(
        respectNoMedia: Boolean = false
    ): Map<String, List<ExplorerFolderEntry>> = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess()) return@withContext emptyMap()
        val root = storageRoot()
        val rootPath = root.absolutePath.trimEnd('/')
        if (!root.exists() || !root.canRead()) return@withContext emptyMap()

        val directCounts = HashMap<String, Int>()
        val noMediaDirs = HashSet<String>()
        walkDirectories(root, respectNoMedia) { dir, audioFiles ->
            if (File(dir, ".nomedia").exists()) {
                noMediaDirs.add(dir.absolutePath)
            }
            if (audioFiles.isNotEmpty()) {
                directCounts[dir.absolutePath] = audioFiles.size
            }
        }

        val totalCounts = HashMap<String, Int>()
        val hasSub = HashSet<String>()
        val relevantDirs = HashSet<String>()
        relevantDirs.add(rootPath)

        for ((dirPath, count) in directCounts) {
            var cur = dirPath
            var first = true
            while (cur.startsWith(rootPath)) {
                totalCounts[cur] = (totalCounts[cur] ?: 0) + count
                relevantDirs.add(cur)
                if (!first) hasSub.add(cur)
                if (cur == rootPath) break
                val parent = cur.substringBeforeLast('/', missingDelimiterValue = "")
                if (parent.isBlank() || parent == cur) break
                cur = parent
                first = false
            }
        }

        val childrenByParent = HashMap<String, MutableList<ExplorerFolderEntry>>()
        for (dirPath in relevantDirs) {
            if (dirPath == rootPath) continue
            val parent = dirPath.substringBeforeLast('/', missingDelimiterValue = rootPath)
            val entry = ExplorerFolderEntry(
                path = dirPath,
                name = dirPath.substringAfterLast('/').ifBlank { dirPath },
                parentPath = parent,
                directAudioCount = directCounts[dirPath] ?: 0,
                totalAudioCount = totalCounts[dirPath] ?: 0,
                hasMusicSubfolders = dirPath in hasSub,
                hasNoMedia = dirPath in noMediaDirs
            )
            childrenByParent.getOrPut(parent) { mutableListOf() }.add(entry)
        }

        childrenByParent.mapValues { (_, list) ->
            list.sortedWith(
                compareByDescending<ExplorerFolderEntry> { it.totalAudioCount }
                    .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            )
        }
    }

    /**
     * Performs a fast direct filesystem scan using TagLib (with MMR fallback) while
     * reusing matching MediaStore/existing TrackEntity URIs & albumIds so artwork and
     * all user metadata stay 100% intact.
     */
    suspend fun scanAudioFiles(
        context: Context,
        settings: ScanSettings,
        existingTracks: List<TrackEntity>,
        mediaStoreHintsByPath: Map<String, ScannedAudioRecord>,
        onProgress: (ScanProgress) -> Unit = {}
    ): Pair<List<ScannedAudioRecord>, Set<String>> = withContext(Dispatchers.IO) {
        if (!hasAllFilesAccess()) return@withContext emptyList<ScannedAudioRecord>() to emptySet()
        val root = storageRoot()
        if (!root.exists() || !root.canRead()) return@withContext emptyList<ScannedAudioRecord>() to emptySet()

        val existingByPath = existingTracks
            .filter { it.filePath.isNotBlank() }
            .associateBy { normalizePathKey(it.filePath) }

        val discoveredFiles = ArrayList<File>(512)
        val noMediaFolders = HashSet<String>()
        val newFilesForMediaScanner = ArrayList<String>()

        walkDirectories(root, respectNoMedia = false) { dir, audioFiles ->
            if (File(dir, ".nomedia").exists()) {
                noMediaFolders.add(dir.absolutePath)
            }
            if (audioFiles.isNotEmpty() && settings.isFolderPathAllowed(dir.absolutePath)) {
                discoveredFiles.addAll(audioFiles)
            }
        }

        val total = discoveredFiles.size
        val records = ArrayList<ScannedAudioRecord>(total)
        val extRootPrefix = root.absolutePath.trimEnd('/') + "/"

        discoveredFiles.forEachIndexed { idx, file ->
            coroutineContext.ensureActive()
            val path = file.absolutePath
            val pathKey = normalizePathKey(path)
            val existing = existingByPath[pathKey]
            val msHint = mediaStoreHintsByPath[pathKey]
            if (msHint == null) {
                newFilesForMediaScanner.add(path)
            }
            val folderPath = file.parent ?: ""
            val displayFolder = ScanSettings.displayRelativePath(folderPath).ifBlank {
                folderPath.substringAfterLast('/').ifBlank { "Music" }
            }
            val folderName = displayFolder.substringAfterLast('/').ifBlank { "Music" }
            val ext = file.extension.lowercase()
            val sizeBytes = file.length().coerceAtLeast(0L)
            val modifiedMs = file.lastModified().coerceAtLeast(0L)

            // Fast path: unchanged file already indexed cleanly in Room — keep exact record!
            val unchanged = existing != null &&
                existing.sizeBytes == sizeBytes &&
                existing.lastModifiedMs > 0L &&
                kotlin.math.abs(existing.lastModifiedMs - modifiedMs) < 2_000L &&
                existing.durationMs > 0L &&
                existing.artist.isNotBlank()

            val record = if (unchanged && existing != null) {
                ScannedAudioRecord(
                    contentUri = msHint?.contentUri ?: existing.contentUri,
                    mediaStoreId = msHint?.mediaStoreId ?: existing.mediaStoreId,
                    displayName = file.name,
                    title = existing.title,
                    artist = existing.artist,
                    albumArtist = existing.albumArtist,
                    album = existing.album,
                    albumId = msHint?.albumId ?: existing.albumId,
                    genre = existing.genre,
                    composer = existing.composer,
                    year = existing.year,
                    trackNumber = existing.trackNumber,
                    discNumber = existing.discNumber,
                    durationMs = existing.durationMs,
                    sizeBytes = sizeBytes,
                    mimeType = existing.mimeType,
                    formatExtension = ext.ifBlank { existing.formatExtension },
                    bitrateKbps = existing.bitrateKbps,
                    sampleRateHz = existing.sampleRateHz,
                    bitDepth = existing.bitDepth,
                    folderPath = displayFolder,
                    folderName = folderName,
                    filePath = path,
                    dateAddedEpochSec = existing.dateAddedEpochSec,
                    lastModifiedMs = modifiedMs,
                    fingerprint = existing.fingerprint,
                    isUnreadable = false
                )
            } else {
                extractRecordFromFile(
                    file = file,
                    ext = ext,
                    folderPath = displayFolder,
                    folderName = folderName,
                    sizeBytes = sizeBytes,
                    modifiedMs = modifiedMs,
                    existing = existing,
                    msHint = msHint,
                    extRootPrefix = extRootPrefix
                )
            }
            records.add(record)
            val count = idx + 1
            if (count == 1 || count == total || count % 25 == 0) {
                onProgress(ScanProgress(scanned = count, total = total, currentLabel = displayFolder))
            }
        }

        if (newFilesForMediaScanner.isNotEmpty()) {
            runCatching {
                MediaScannerConnection.scanFile(
                    context,
                    newFilesForMediaScanner.toTypedArray(),
                    null,
                    null
                )
            }
        }

        // Normalize noMediaFolders to also match relative MediaStore paths if needed
        val normalizedNoMedia = buildSet {
            for (dir in noMediaFolders) {
                add(dir)
                val rel = ScanSettings.canonicalRelativePath(dir)
                if (rel.isNotBlank()) add(rel)
                if (dir.startsWith(extRootPrefix)) {
                    add(dir.removePrefix(extRootPrefix))
                }
            }
        }

        records to normalizedNoMedia
    }

    private fun extractRecordFromFile(
        file: File,
        ext: String,
        folderPath: String,
        folderName: String,
        sizeBytes: Long,
        modifiedMs: Long,
        existing: TrackEntity?,
        msHint: ScannedAudioRecord?,
        extRootPrefix: String
    ): ScannedAudioRecord {
        var title = msHint?.title.orEmpty()
        var artist = msHint?.artist.orEmpty()
        var albumArtist = msHint?.albumArtist.orEmpty()
        var album = msHint?.album.orEmpty()
        var genre = msHint?.genre.orEmpty()
        var composer = msHint?.composer.orEmpty()
        var year = msHint?.year
        var trackNo = msHint?.trackNumber
        var discNo = msHint?.discNumber
        var durationMs = msHint?.durationMs ?: 0L
        var bitrateKbps = msHint?.bitrateKbps
        var sampleRateHz = msHint?.sampleRateHz
        var unreadable = false

        // Read rich tags directly with TagLib when available
        runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                val fd = pfd.detachFd()
                val meta = TagLib.getMetadata(fd, readPictures = false)
                val props = meta?.propertyMap.orEmpty()
                fun firstTag(vararg keys: String): String =
                    keys.firstNotNullOfOrNull { k ->
                        props.entries.firstOrNull { it.key.equals(k, ignoreCase = true) }
                            ?.value?.firstOrNull { it.isNotBlank() }?.trim()
                    }.orEmpty()

                val tTitle = firstTag("TITLE")
                if (tTitle.isNotBlank()) title = tTitle
                val tArtist = firstTag("ARTIST")
                if (tArtist.isNotBlank()) artist = MediaStoreScanner.sanitizeArtistName(tArtist)
                val tAlbumArtist = firstTag("ALBUMARTIST", "ALBUM ARTIST")
                if (tAlbumArtist.isNotBlank()) albumArtist = MediaStoreScanner.sanitizeArtistName(tAlbumArtist, fallback = "")
                val tAlbum = firstTag("ALBUM")
                if (tAlbum.isNotBlank()) album = MediaStoreScanner.cleanUnknownLabel(tAlbum)
                val tGenre = firstTag("GENRE")
                if (tGenre.isNotBlank()) genre = MediaStoreScanner.cleanUnknownLabel(tGenre)
                val tComposer = firstTag("COMPOSER")
                if (tComposer.isNotBlank()) composer = MediaStoreScanner.cleanUnknownLabel(tComposer)
                if (year == null) {
                    val yRaw = firstTag("DATE", "YEAR", "ORIGINALDATE")
                    year = Regex("\\b(19|20)\\d{2}\\b").find(yRaw)?.value?.toIntOrNull()
                }
                if (trackNo == null) {
                    trackNo = firstTag("TRACKNUMBER", "TRACK").substringBefore('/').toIntOrNull()?.takeIf { it > 0 }
                }
                if (discNo == null) {
                    discNo = firstTag("DISCNUMBER", "DISC").substringBefore('/').toIntOrNull()?.takeIf { it > 0 }
                }
            }
        }

        // Fill duration / bitrate / sampleRate via MediaMetadataRetriever if missing
        if (durationMs <= 0L || bitrateKbps == null || sampleRateHz == null) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                if (durationMs <= 0L) {
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                }
                if (title.isBlank()) {
                    title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE).orEmpty().trim()
                }
                if (artist.isBlank()) {
                    artist = MediaStoreScanner.sanitizeArtistName(
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    )
                }
                if (album.isBlank()) {
                    album = MediaStoreScanner.cleanUnknownLabel(
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    )
                }
                if (bitrateKbps == null) {
                    bitrateKbps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                        ?.toIntOrNull()?.div(1000)?.takeIf { it > 0 }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && sampleRateHz == null) {
                    sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                        ?.toIntOrNull()?.takeIf { it > 0 }
                }
            } catch (_: Exception) {
                if (sizeBytes == 0L) unreadable = true
            } finally {
                runCatching { retriever.release() }
            }
        }

        val finalTitle = title.ifBlank { file.nameWithoutExtension.ifBlank { file.name } }
        val finalArtist = MediaStoreScanner.sanitizeArtistName(artist)
        val mime = msHint?.mimeType?.takeIf { it.isNotBlank() }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            ?: "audio/*"

        val sampleBytes = runCatching {
            file.inputStream().use { ins ->
                val buf = ByteArray(4096)
                val read = ins.read(buf)
                if (read > 0) buf.copyOf(read) else null
            }
        }.getOrNull()

        val fingerprint = existing?.fingerprint?.takeIf { it.isNotBlank() }
            ?: AudioFingerprint.compute(
                sizeBytes = sizeBytes,
                durationMs = durationMs,
                title = finalTitle,
                artist = finalArtist,
                sampleBytes = sampleBytes
            )

        val uri = msHint?.contentUri
            ?: existing?.contentUri
            ?: Uri.fromFile(file).toString()

        return ScannedAudioRecord(
            contentUri = uri,
            mediaStoreId = msHint?.mediaStoreId ?: existing?.mediaStoreId ?: (file.absolutePath.hashCode().toLong() and 0x7FFFFFFFL),
            displayName = file.name,
            title = finalTitle,
            artist = finalArtist,
            albumArtist = albumArtist,
            album = album,
            albumId = msHint?.albumId ?: existing?.albumId,
            genre = genre,
            composer = composer,
            year = year,
            trackNumber = trackNo,
            discNumber = discNo,
            durationMs = durationMs,
            sizeBytes = sizeBytes,
            mimeType = mime,
            formatExtension = ext,
            bitrateKbps = bitrateKbps,
            sampleRateHz = sampleRateHz,
            bitDepth = existing?.bitDepth,
            folderPath = folderPath,
            folderName = folderName,
            filePath = file.absolutePath,
            dateAddedEpochSec = msHint?.dateAddedEpochSec
                ?: existing?.dateAddedEpochSec
                ?: (modifiedMs / 1000L).coerceAtLeast(0L),
            lastModifiedMs = modifiedMs,
            fingerprint = fingerprint,
            isUnreadable = unreadable
        )
    }

    private suspend fun walkDirectories(
        root: File,
        respectNoMedia: Boolean,
        onDir: (File, List<File>) -> Unit
    ) {
        val stack = ArrayDeque<File>()
        val visited = HashSet<String>()
        stack.addLast(root)
        while (stack.isNotEmpty()) {
            coroutineContext.ensureActive()
            val dir = stack.removeLast()
            val canonical = runCatching { dir.canonicalPath }.getOrDefault(dir.absolutePath)
            if (!visited.add(canonical)) continue
            if (dir.name.lowercase() in SKIP_DIR_NAMES && dir != root) continue
            if (respectNoMedia && dir != root && File(dir, ".nomedia").exists()) continue

            val children = runCatching { dir.listFiles() }.getOrNull() ?: continue
            val audioFiles = ArrayList<File>()
            for (child in children) {
                if (child.isDirectory) {
                    val lower = child.name.lowercase()
                    if (lower !in SKIP_DIR_NAMES && !lower.startsWith(".")) {
                        stack.addLast(child)
                    }
                } else if (child.isFile && child.extension.lowercase() in AUDIO_EXTENSIONS) {
                    audioFiles.add(child)
                }
            }
            onDir(dir, audioFiles)
        }
    }

    fun normalizePathKey(path: String): String =
        ScanSettings.canonicalRelativePath(path)
}
