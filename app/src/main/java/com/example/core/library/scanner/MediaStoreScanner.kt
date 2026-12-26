package com.example.core.library.scanner

import android.content.ContentUris
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.core.library.data.prefs.ScanSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class ScanProgress(
    val scanned: Int,
    val total: Int,
    val currentLabel: String
)

/**
 * Real Android MediaStore audio scanner with scoped storage support,
 * .nomedia detection, partial byte fingerprinting, and honest unreadable-file logging.
 */
class MediaStoreScanner(private val context: Context) {

    suspend fun scanDeviceAudio(
        settings: ScanSettings,
        onProgress: (ScanProgress) -> Unit = {}
    ): Pair<List<ScannedAudioRecord>, Set<String>> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATE_MODIFIED)
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.RELATIVE_PATH)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.ALBUM_ARTIST)
                add(MediaStore.Audio.Media.GENRE)
                add(MediaStore.Audio.Media.COMPOSER)
                add(MediaStore.Audio.Media.DISC_NUMBER)
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE 'audio/%'"
        val records = mutableListOf<ScannedAudioRecord>()
        val noMediaFolders = mutableSetOf<String>()
        val checkedFolders = mutableSetOf<String>()

        resolver.query(
            collection,
            projection,
            selection,
            null,
            "${MediaStore.Audio.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val total = cursor.count
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val displayCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)
            val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val mimeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
            val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
            val addedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val modifiedCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED)
            val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1
            val albumArtistCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ARTIST)
            } else -1
            val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.GENRE)
            } else -1
            val composerCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.COMPOSER)
            } else -1
            val discCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.DISC_NUMBER)
            } else -1
            val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
            } else -1

            var index = 0
            while (cursor.moveToNext()) {
                index++
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(collection, id)
                val displayName = cursor.safeString(displayCol).ifBlank { "audio_$id" }
                val rawTitle = cursor.safeString(titleCol)
                val title = rawTitle.ifBlank { displayName.substringBeforeLast('.') }
                val artist = cursor.safeString(artistCol).cleanUnknown()
                val albumArtist = cursor.safeString(albumArtistCol).cleanUnknown()
                val album = cursor.safeString(albumCol).cleanUnknown()
                val albumId = if (albumIdCol >= 0 && !cursor.isNull(albumIdCol)) cursor.getLong(albumIdCol) else null
                val genre = cursor.safeString(genreCol).cleanUnknown()
                val composer = cursor.safeString(composerCol).cleanUnknown()
                val year = if (yearCol >= 0 && !cursor.isNull(yearCol)) cursor.getInt(yearCol).takeIf { it > 0 } else null
                val rawTrack = if (trackCol >= 0 && !cursor.isNull(trackCol)) cursor.getInt(trackCol) else 0
                val trackNumber = (rawTrack % 1000).takeIf { it > 0 }
                val discFromTrack = (rawTrack / 1000).takeIf { it > 0 }
                val discNumber = if (discCol >= 0 && !cursor.isNull(discCol)) {
                    cursor.getInt(discCol).takeIf { it > 0 } ?: discFromTrack
                } else discFromTrack
                val durationMs = if (durationCol >= 0 && !cursor.isNull(durationCol)) cursor.getLong(durationCol) else 0L
                val sizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                val mimeType = cursor.safeString(mimeCol).ifBlank { "audio/*" }
                val ext = displayName.substringAfterLast('.', missingDelimiterValue = "").lowercase()
                    .ifBlank { mimeType.substringAfter('/', "").lowercase() }
                val dateAdded = if (addedCol >= 0 && !cursor.isNull(addedCol)) cursor.getLong(addedCol) else 0L
                val modifiedMs = if (modifiedCol >= 0 && !cursor.isNull(modifiedCol)) cursor.getLong(modifiedCol) * 1000L else 0L
                val dataPath = cursor.safeString(dataCol)
                val relPath = cursor.safeString(relCol)
                val folderPath = when {
                    relPath.isNotBlank() -> relPath.trimEnd('/')
                    dataPath.isNotBlank() -> File(dataPath).parent ?: ""
                    else -> ""
                }
                val folderName = folderPath.substringAfterLast('/').ifBlank { "Music" }

                if (settings.respectNoMedia && folderPath.isNotBlank() && checkedFolders.add(folderPath)) {
                    if (hasNoMediaMarker(dataPath, folderPath)) {
                        noMediaFolders.add(folderPath)
                    }
                }

                var bitrateKbps = if (bitrateCol >= 0 && !cursor.isNull(bitrateCol)) {
                    (cursor.getInt(bitrateCol) / 1000).takeIf { it > 0 }
                } else null
                var sampleRateHz: Int? = null
                var unreadable = false
                var sampleBytes: ByteArray? = null

                // Read a lightweight 4 KB content header for accurate fingerprinting across moves/renames
                try {
                    resolver.openInputStream(uri)?.use { stream ->
                        val buffer = ByteArray(4096)
                        val read = stream.read(buffer)
                        if (read > 0) {
                            sampleBytes = if (read == buffer.size) buffer else buffer.copyOf(read)
                        } else {
                            unreadable = true
                        }
                    }
                } catch (_: Exception) {
                    unreadable = true
                }

                // Enrich lossless/unusual formats with sample rate & bitrate when MediaStore omits them
                if (!unreadable && (bitrateKbps == null || sampleRateHz == null) && index <= 250) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(context, uri)
                        if (bitrateKbps == null) {
                            bitrateKbps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                                ?.toIntOrNull()?.div(1000)?.takeIf { it > 0 }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            sampleRateHz = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)
                                ?.toIntOrNull()?.takeIf { it > 0 }
                        }
                    } catch (_: Exception) {
                        // Leave metadata null honestly rather than guessing values
                    } finally {
                        try {
                            retriever.release()
                        } catch (_: Exception) {
                        }
                    }
                }

                val fingerprint = AudioFingerprint.compute(
                    sizeBytes = sizeBytes,
                    durationMs = durationMs,
                    title = title,
                    artist = artist,
                    sampleBytes = sampleBytes
                )

                records.add(
                    ScannedAudioRecord(
                        contentUri = uri.toString(),
                        mediaStoreId = id,
                        displayName = displayName,
                        title = title,
                        artist = artist,
                        albumArtist = albumArtist,
                        album = album,
                        albumId = albumId,
                        genre = genre,
                        composer = composer,
                        year = year,
                        trackNumber = trackNumber,
                        discNumber = discNumber,
                        durationMs = durationMs,
                        sizeBytes = sizeBytes,
                        mimeType = mimeType,
                        formatExtension = ext,
                        bitrateKbps = bitrateKbps,
                        sampleRateHz = sampleRateHz,
                        bitDepth = null,
                        folderPath = folderPath,
                        folderName = folderName,
                        filePath = dataPath.ifBlank { "$folderPath/$displayName" },
                        dateAddedEpochSec = dateAdded,
                        lastModifiedMs = modifiedMs,
                        fingerprint = fingerprint,
                        isUnreadable = unreadable
                    )
                )

                if (index == 1 || index == total || index % 10 == 0) {
                    onProgress(ScanProgress(scanned = index, total = total, currentLabel = title))
                }
            }
        }

        records to noMediaFolders
    }

    private fun hasNoMediaMarker(dataPath: String, relPath: String): Boolean {
        val candidates = buildList {
            if (dataPath.isNotBlank()) {
                File(dataPath).parentFile?.let { add(File(it, ".nomedia")) }
            }
            if (relPath.isNotBlank()) {
                @Suppress("DEPRECATION")
                val extRoot = Environment.getExternalStorageDirectory()
                if (extRoot != null) add(File(File(extRoot, relPath), ".nomedia"))
            }
        }
        return candidates.any { runCatching { it.exists() }.getOrDefault(false) }
    }

    private fun android.database.Cursor.safeString(index: Int): String =
        if (index >= 0 && !isNull(index)) getString(index).orEmpty().trim() else ""

    private fun String.cleanUnknown(): String =
        if (equals("<unknown>", ignoreCase = true) || equals("unknown", ignoreCase = true)) "" else this
}
