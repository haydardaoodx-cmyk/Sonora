package com.example.core.companion

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.kyant.taglib.TagLib
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

data class LoadedLyricsResult(
    val content: String,
    val sourceLabel: String,
    val detectedCharset: String = "UTF-8"
)

data class LyricsBundle(
    val synced: LoadedLyricsResult? = null,
    val plain: LoadedLyricsResult? = null,
    val lrcFile: LoadedLyricsResult? = null,
    val embedded: LoadedLyricsResult? = null,
    val preferred: LoadedLyricsResult? = null
)

/**
 * Loads lyrics from:
 * 1) Sidecar .lrc / .txt file matching the audio file's base name inside a user-picked SAF tree URI
 *    (ACTION_OPEN_DOCUMENT_TREE with persisted read permission — no broad storage permissions needed).
 * 2) Embedded tags via TagLib (all common keys including USLT, LYRICS, UNSYNCEDLYRICS, ©lyr, SYLT)
 *
 * Automatically detects UTF-8 BOM, UTF-16 LE/BE BOM, strict UTF-8, and falls back to Windows-1256 (Arabic)
 * so Arabic lyrics files never turn into mojibake.
 */
object LyricsLoader {

    private val EMBEDDED_KEYS = listOf(
        "LYRICS",
        "USLT",
        "UNSYNCEDLYRICS",
        "UNSYNCED LYRICS",
        "SYNCEDLYRICS",
        "SYLT",
        "SLT",
        "©LYR",
        "\u00A9LYR",
        "WM/LYRICS"
    )

    private val LRC_TIMESTAMP_REGEX = Regex("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?]")

    fun hasSyncedTimestamps(text: String): Boolean = LRC_TIMESTAMP_REGEX.containsMatchIn(text)

    suspend fun loadBundleForTrack(
        context: Context,
        contentUriString: String,
        filePath: String,
        title: String,
        safTreeUriString: String,
        preferLrcOverEmbedded: Boolean = true
    ): LyricsBundle = withContext(Dispatchers.IO) {
        val baseNames = buildSet {
            if (filePath.isNotBlank()) add(File(filePath).nameWithoutExtension.trim())
            if (title.isNotBlank()) add(title.trim())
        }.filter { it.isNotBlank() }.toList()

        val sidecar = findSidecarOnDisk(filePath, title, baseNames)
            ?: if (safTreeUriString.isNotBlank()) {
                findSidecarInSafTree(context, safTreeUriString, baseNames)
            } else null

        val embedded = if (contentUriString.isNotBlank()) {
            readEmbeddedLyrics(context, contentUriString, filePath)
        } else null

        val ordered = if (preferLrcOverEmbedded) listOfNotNull(sidecar, embedded) else listOfNotNull(embedded, sidecar)
        val synced = ordered.firstOrNull { hasSyncedTimestamps(it.content) }
        val plain = ordered.firstOrNull { !hasSyncedTimestamps(it.content) }
            ?: ordered.firstOrNull()?.let { src ->
                // Strip timestamps to offer clean normal lyrics view even when only synced exists
                val stripped = src.content.lineSequence()
                    .map { it.replace(LRC_TIMESTAMP_REGEX, "").trim() }
                    .filter { it.isNotEmpty() && !it.matches(Regex("^\\[[a-zA-Z]+:.*]$")) }
                    .joinToString("\n")
                if (stripped.isNotBlank()) {
                    LoadedLyricsResult(
                        content = stripped,
                        sourceLabel = "${src.sourceLabel} (Plain view)",
                        detectedCharset = src.detectedCharset
                    )
                } else null
            }

        val preferred = if (preferLrcOverEmbedded) {
            sidecar ?: embedded
        } else {
            embedded ?: sidecar
        }

        LyricsBundle(
            synced = synced,
            plain = plain,
            lrcFile = sidecar,
            embedded = embedded,
            preferred = preferred
        )
    }

    suspend fun loadForTrack(
        context: Context,
        contentUriString: String,
        filePath: String,
        title: String,
        safTreeUriString: String,
        preferLrcOverEmbedded: Boolean = true
    ): LoadedLyricsResult? = loadBundleForTrack(
        context = context,
        contentUriString = contentUriString,
        filePath = filePath,
        title = title,
        safTreeUriString = safTreeUriString,
        preferLrcOverEmbedded = preferLrcOverEmbedded
    ).preferred

    fun readEmbeddedLyrics(
        context: Context,
        contentUriString: String,
        filePath: String = ""
    ): LoadedLyricsResult? {
        val uri = runCatching { Uri.parse(contentUriString) }.getOrNull()
        val pfd = uri?.let { runCatching { context.contentResolver.openFileDescriptor(it, "r") }.getOrNull() }
            ?: filePath.takeIf { it.isNotBlank() }?.let { path ->
                val f = File(path)
                if (f.exists() && f.canRead()) {
                    runCatching { android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY) }.getOrNull()
                } else null
            }
            ?: return null
        return pfd.use { descriptor ->
            val metadata = runCatching {
                descriptor.dup().use { dup ->
                    TagLib.getMetadata(dup.detachFd(), readPictures = false)
                }
            }.getOrNull() ?: return@use null

            val map = metadata.propertyMap
            for (targetKey in EMBEDDED_KEYS) {
                val entry = map.entries.firstOrNull { (k, v) ->
                    val up = k.uppercase()
                    (up == targetKey || up.startsWith("$targetKey:") || up.startsWith("$targetKey ")) &&
                        v.any { it.isNotBlank() }
                }
                val text = entry?.value?.joinToString("\n")?.trim().orEmpty()
                if (text.isNotEmpty()) {
                    return@use LoadedLyricsResult(
                        content = text,
                        sourceLabel = "Embedded (${entry?.key ?: targetKey})"
                    )
                }
            }
            // Broad fallback: any property key mentioning USLT or LYRIC (excluding LYRICIST)
            val fallback = map.entries.firstOrNull { (k, v) ->
                val up = k.uppercase()
                (up.contains("USLT") || up.contains("LYRIC") || up.contains("SYLT")) &&
                    !up.contains("LYRICIST") &&
                    v.any { it.isNotBlank() }
            }
            val text = fallback?.value?.joinToString("\n")?.trim().orEmpty()
            if (text.isNotEmpty()) {
                LoadedLyricsResult(content = text, sourceLabel = "Embedded (${fallback?.key ?: "tag"})")
            } else {
                null
            }
        }
    }

    /**
     * Finds sidecar `.lrc` / `.txt` directly on disk — checks the audio file's own folder,
     * its `Lyrics/` subfolder, and common storage lyrics folders. Prefers synced `.lrc` files.
     */
    internal fun findSidecarOnDisk(
        filePath: String,
        title: String,
        baseNames: List<String>
    ): LoadedLyricsResult? {
        val searchDirs = buildList {
            if (filePath.isNotBlank()) {
                val parent = runCatching { File(filePath).parentFile }.getOrNull()
                if (parent != null) {
                    add(parent)
                    add(File(parent, "Lyrics"))
                    add(File(parent, "lyrics"))
                    parent.parentFile?.let { gp ->
                        add(File(gp, "Lyrics"))
                        add(File(gp, "lyrics"))
                    }
                }
            }
            runCatching {
                @Suppress("DEPRECATION")
                val root = android.os.Environment.getExternalStorageDirectory()
                if (root != null) {
                    add(File(root, "Music/Lyrics"))
                    add(File(root, "Lyrics"))
                    add(File(root, "Download/Lyrics"))
                    add(File(root, "Music"))
                }
            }
        }.distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.absolutePath) }
            .filter { runCatching { it.isDirectory && it.canRead() }.getOrDefault(false) }

        if (searchDirs.isEmpty()) return null

        val normalizedTargets = buildSet {
            baseNames.forEach { n ->
                add(normalizeNameForMatch(n))
                // Also support stripping leading track numbers like "01 - Title" or "01. Title"
                val stripped = n.replace(Regex("^\\d{1,3}[\\s._-]+"), "")
                if (stripped.isNotBlank()) add(normalizeNameForMatch(stripped))
                // Support "Artist - Title" -> "Title"
                if (n.contains(" - ")) add(normalizeNameForMatch(n.substringAfter(" - ")))
            }
            if (title.isNotBlank()) add(normalizeNameForMatch(title))
        }.filter { it.isNotBlank() }.toSet()

        val exactTargets = baseNames.map { it.lowercase() }.toSet()
        var fallbackPlain: File? = null

        for (dir in searchDirs) {
            // Fast exact checks first
            for (name in baseNames) {
                for (ext in listOf("lrc", "LRC", "txt", "TXT")) {
                    val f = File(dir, "$name.$ext")
                    if (f.isFile && f.canRead() && f.length() in 1..(2 * 1024 * 1024)) {
                        val loaded = readFileAsLyrics(f) ?: continue
                        if (ext.equals("lrc", ignoreCase = true) || hasSyncedTimestamps(loaded.content)) {
                            return loaded
                        } else if (fallbackPlain == null) {
                            fallbackPlain = f
                        }
                    }
                }
            }

            // Case-insensitive + normalized matching across files in this directory
            val candidates = runCatching {
                dir.listFiles { f ->
                    f.isFile && (f.extension.equals("lrc", true) || f.extension.equals("txt", true))
                }
            }.getOrNull() ?: continue

            val sorted = candidates.sortedByDescending { it.extension.equals("lrc", ignoreCase = true) }
            for (f in sorted) {
                val base = f.nameWithoutExtension
                val baseLower = base.lowercase()
                val baseNorm = normalizeNameForMatch(base)
                val baseAfterDash = if (base.contains(" - ")) normalizeNameForMatch(base.substringAfter(" - ")) else ""
                val matched = baseLower in exactTargets ||
                    baseNorm in normalizedTargets ||
                    (baseAfterDash.isNotEmpty() && baseAfterDash in normalizedTargets)
                if (matched && f.length() in 1..(2 * 1024 * 1024)) {
                    val loaded = readFileAsLyrics(f) ?: continue
                    if (f.extension.equals("lrc", ignoreCase = true) || hasSyncedTimestamps(loaded.content)) {
                        return loaded
                    } else if (fallbackPlain == null) {
                        fallbackPlain = f
                    }
                }
            }
        }
        return fallbackPlain?.let { readFileAsLyrics(it) }
    }

    internal fun normalizeNameForMatch(raw: String): String =
        raw.lowercase()
            .replace(Regex("""\([^)]*\)|\[[^\]]*]"""), " ")
            .replace(Regex("""[^\p{L}\p{N}]+"""), " ")
            .trim()
            .replace(Regex("""\s+"""), " ")

    private fun readFileAsLyrics(file: File): LoadedLyricsResult? {
        val bytes = runCatching { file.readBytes() }.getOrNull() ?: return null
        if (bytes.isEmpty() || bytes.size > 2 * 1024 * 1024) return null
        val (decoded, charsetName) = decodeBytesWithArabicDetection(bytes)
        return LoadedLyricsResult(
            content = decoded,
            sourceLabel = "Sidecar (${file.name} · $charsetName)",
            detectedCharset = charsetName
        )
    }

    private fun findSidecarInSafTree(
        context: Context,
        treeUriString: String,
        baseNames: List<String>
    ): LoadedLyricsResult? {
        if (baseNames.isEmpty()) return null
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return null
        val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return null
        val wantedLower = baseNames.flatMap { name ->
            val clean = name.lowercase()
            listOf("$clean.lrc", "$clean.txt")
        }.toSet()

        val found = searchTreeRecursively(context, treeUri, rootDocId, wantedLower, maxDepth = 3, depth = 0) ?: return null
        val (docUri, displayName) = found
        val bytes = runCatching {
            context.contentResolver.openInputStream(docUri)?.use { it.readBytes() }
        }.getOrNull() ?: return null
        if (bytes.isEmpty() || bytes.size > 2 * 1024 * 1024) return null

        val (decoded, charsetName) = decodeBytesWithArabicDetection(bytes)
        return LoadedLyricsResult(
            content = decoded,
            sourceLabel = "Sidecar ($displayName · $charsetName)",
            detectedCharset = charsetName
        )
    }

    private fun searchTreeRecursively(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        wantedLower: Set<String>,
        maxDepth: Int,
        depth: Int
    ): Pair<Uri, String>? {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        val subDirs = mutableListOf<String>()
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val docId = if (idIdx >= 0) cursor.getString(idIdx) ?: continue else continue
                    val name = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        if (depth < maxDepth) subDirs.add(docId)
                    } else if (name.lowercase() in wantedLower) {
                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        return docUri to name
                    }
                }
            }
        }
        for (dirId in subDirs) {
            searchTreeRecursively(context, treeUri, dirId, wantedLower, maxDepth, depth + 1)?.let { return it }
        }
        return null
    }

    /**
     * Reads text bytes accurately with BOM check, strict UTF-8 validation, and Arabic Windows-1256 fallback.
     */
    fun decodeBytesWithArabicDetection(bytes: ByteArray): Pair<String, String> {
        // UTF-8 BOM
        if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) {
            return String(bytes, 3, bytes.size - 3, Charsets.UTF_8) to "UTF-8 BOM"
        }
        // UTF-16 LE BOM
        if (bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE) to "UTF-16LE"
        }
        // UTF-16 BE BOM
        if (bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte()) {
            return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE) to "UTF-16BE"
        }
        // Strict UTF-8 check
        val utf8Decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        try {
            return utf8Decoder.decode(ByteBuffer.wrap(bytes)).toString() to "UTF-8"
        } catch (_: CharacterCodingException) {
            // Fall through to Windows-1256 (Arabic) heuristic
        }
        val win1256 = runCatching { Charset.forName("windows-1256") }.getOrNull()
        if (win1256 != null) {
            val highBytes = bytes.count { (it.toInt() and 0xFF) >= 0xC0 }
            if (highBytes >= 4) {
                return String(bytes, win1256) to "Windows-1256"
            }
        }
        return String(bytes, Charsets.ISO_8859_1) to "ISO-8859-1"
    }

    suspend fun readUriWithCharsetDetection(context: Context, uri: Uri): LoadedLyricsResult? = withContext(Dispatchers.IO) {
        val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            ?: return@withContext null
        val (text, cs) = decodeBytesWithArabicDetection(bytes)
        LoadedLyricsResult(content = text, sourceLabel = "Picked file ($cs)", detectedCharset = cs)
    }
}
