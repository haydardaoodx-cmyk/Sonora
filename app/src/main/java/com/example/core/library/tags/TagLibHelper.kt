package com.example.core.library.tags

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.kyant.taglib.AudioPropertiesReadStyle
import com.kyant.taglib.TagLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class TagLibSongDetails(
    val tags: List<Pair<String, String>>,
    val durationSec: Int?,
    val bitrateKbps: Int?,
    val sampleRateHz: Int?,
    val channels: Int?,
    val mimeType: String?,
    val fileSizeBytes: Long?,
    val hasEmbeddedCover: Boolean,
    val rawFileName: String?,
    val errorMessage: String? = null
)

/**
 * Reads complete audio tags and technical stream properties directly from the audio file via TagLib.
 */
object TagLibHelper {
    suspend fun readDetails(
        context: Context,
        contentUriString: String,
        fallbackExtension: String = ""
    ): TagLibSongDetails = withContext(Dispatchers.IO) {
        val uri = runCatching { Uri.parse(contentUriString) }.getOrNull()
            ?: return@withContext emptyError("Invalid media URI")

        val resolver = context.contentResolver
        var fileSize: Long? = null
        var fileName: String? = null
        val mime = runCatching { resolver.getType(uri) }.getOrNull()

        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) fileName = c.getString(nameIdx)
                    if (sizeIdx >= 0 && !c.isNull(sizeIdx)) fileSize = c.getLong(sizeIdx)
                }
            }
        }

        val pfd = runCatching { resolver.openFileDescriptor(uri, "r") }.getOrNull()
            ?: return@withContext emptyError("Unable to open file descriptor for reading tags")

        pfd.use { descriptor ->
            val props = runCatching {
                descriptor.dup().use { dup ->
                    TagLib.getAudioProperties(dup.detachFd(), AudioPropertiesReadStyle.Average)
                }
            }.getOrNull()

            val metadata = runCatching {
                descriptor.dup().use { dup ->
                    TagLib.getMetadata(dup.detachFd(), readPictures = false)
                }
            }.getOrNull()

            val hasCover = runCatching {
                descriptor.dup().use { dup ->
                    TagLib.getFrontCover(dup.detachFd()) != null
                }
            }.getOrDefault(false)

            val tagPairs = metadata?.propertyMap
                ?.entries
                ?.sortedBy { it.key }
                ?.mapNotNull { (key, values) ->
                    val joined = values.filter { it.isNotBlank() }.joinToString(", ")
                    if (joined.isBlank()) null else prettifyTagKey(key) to joined
                }
                .orEmpty()

            TagLibSongDetails(
                tags = tagPairs,
                durationSec = props?.length?.takeIf { it > 0 },
                bitrateKbps = props?.bitrate?.takeIf { it > 0 },
                sampleRateHz = props?.sampleRate?.takeIf { it > 0 },
                channels = props?.channels?.takeIf { it > 0 },
                mimeType = mime ?: fallbackExtension.takeIf { it.isNotBlank() }?.let { "audio/${it.lowercase()}" },
                fileSizeBytes = fileSize,
                hasEmbeddedCover = hasCover,
                rawFileName = fileName
            )
        }
    }

    private fun prettifyTagKey(raw: String): String {
        val clean = raw.replace('_', ' ').lowercase()
        return clean.split(' ').joinToString(" ") { word ->
            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }

    private fun emptyError(message: String) = TagLibSongDetails(
        tags = emptyList(),
        durationSec = null,
        bitrateKbps = null,
        sampleRateHz = null,
        channels = null,
        mimeType = null,
        fileSizeBytes = null,
        hasEmbeddedCover = false,
        rawFileName = null,
        errorMessage = message
    )
}
