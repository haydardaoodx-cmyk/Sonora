package com.example.core.library.playlists

import com.example.core.library.data.db.TrackEntity

enum class PlaylistFileFormat(val extension: String, val label: String) {
    M3U("m3u", "M3U"),
    M3U8("m3u8", "M3U8"),
    PLS("pls", "PLS"),
    XSPF("xspf", "XSPF")
}

data class ParsedPlaylistEntry(
    val pathOrUri: String,
    val title: String = "",
    val durationSec: Int = -1
)

/**
 * Real offline parser & exporter for M3U, M3U8, PLS, and XSPF playlist formats,
 * supporting both absolute paths and relative paths.
 */
object PlaylistFormats {

    fun export(
        format: PlaylistFileFormat,
        playlistName: String,
        tracks: List<TrackEntity>,
        useRelativePaths: Boolean = false,
        baseDir: String = ""
    ): String = when (format) {
        PlaylistFileFormat.M3U, PlaylistFileFormat.M3U8 -> buildM3u(tracks, useRelativePaths, baseDir)
        PlaylistFileFormat.PLS -> buildPls(tracks, useRelativePaths, baseDir)
        PlaylistFileFormat.XSPF -> buildXspf(playlistName, tracks, useRelativePaths, baseDir)
    }

    fun parse(content: String, formatHint: PlaylistFileFormat? = null): List<ParsedPlaylistEntry> {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return emptyList()
        val detected = formatHint ?: when {
            trimmed.startsWith("<?xml", ignoreCase = true) || trimmed.contains("<playlist", ignoreCase = true) -> PlaylistFileFormat.XSPF
            trimmed.startsWith("[playlist]", ignoreCase = true) -> PlaylistFileFormat.PLS
            else -> PlaylistFileFormat.M3U8
        }
        return when (detected) {
            PlaylistFileFormat.M3U, PlaylistFileFormat.M3U8 -> parseM3u(trimmed)
            PlaylistFileFormat.PLS -> parsePls(trimmed)
            PlaylistFileFormat.XSPF -> parseXspf(trimmed)
        }
    }

    fun matchEntriesToLibrary(
        entries: List<ParsedPlaylistEntry>,
        library: List<TrackEntity>
    ): List<TrackEntity> {
        if (entries.isEmpty() || library.isEmpty()) return emptyList()
        val byPath = library.associateBy { normalizePath(it.filePath) }
        val byUri = library.associateBy { it.contentUri }
        val byFileName = library.groupBy { it.filePath.substringAfterLast('/').lowercase() }

        return entries.mapNotNull { entry ->
            val raw = entry.pathOrUri.trim()
            val norm = normalizePath(raw)
            byUri[raw]
                ?: byPath[norm]
                ?: byFileName[norm.substringAfterLast('/').lowercase()]?.firstOrNull()
                ?: library.firstOrNull {
                    entry.title.isNotBlank() && it.title.equals(entry.title, ignoreCase = true)
                }
        }
    }

    private fun resolvePath(track: TrackEntity, relative: Boolean, baseDir: String): String {
        val source = track.filePath.ifBlank { track.contentUri }
        if (!relative || baseDir.isBlank() || source.startsWith("content://")) return source
        val normBase = baseDir.trimEnd('/') + "/"
        return if (source.startsWith(normBase, ignoreCase = true)) {
            source.substring(normBase.length)
        } else source
    }

    private fun normalizePath(raw: String): String =
        raw.removePrefix("file://").replace('\\', '/').trim()

    private fun buildM3u(tracks: List<TrackEntity>, relative: Boolean, baseDir: String): String = buildString {
        appendLine("#EXTM3U")
        tracks.forEach { t ->
            val sec = (t.durationMs / 1000L).toInt()
            val label = listOfNotNull(t.artist.ifBlank { null }, t.title).joinToString(" - ")
            appendLine("#EXTINF:$sec,$label")
            appendLine(resolvePath(t, relative, baseDir))
        }
    }

    private fun buildPls(tracks: List<TrackEntity>, relative: Boolean, baseDir: String): String = buildString {
        appendLine("[playlist]")
        tracks.forEachIndexed { idx, t ->
            val n = idx + 1
            appendLine("File$n=${resolvePath(t, relative, baseDir)}")
            appendLine("Title$n=${t.title}")
            appendLine("Length$n=${(t.durationMs / 1000L).toInt()}")
        }
        appendLine("NumberOfEntries=${tracks.size}")
        appendLine("Version=2")
    }

    private fun buildXspf(name: String, tracks: List<TrackEntity>, relative: Boolean, baseDir: String): String = buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<playlist version="1" xmlns="http://xspf.org/ns/0/">""")
        appendLine("  <title>${escapeXml(name)}</title>")
        appendLine("  <trackList>")
        tracks.forEach { t ->
            appendLine("    <track>")
            appendLine("      <location>${escapeXml(resolvePath(t, relative, baseDir))}</location>")
            appendLine("      <title>${escapeXml(t.title)}</title>")
            if (t.artist.isNotBlank()) appendLine("      <creator>${escapeXml(t.artist)}</creator>")
            if (t.album.isNotBlank()) appendLine("      <album>${escapeXml(t.album)}</album>")
            if (t.durationMs > 0L) appendLine("      <duration>${t.durationMs}</duration>")
            appendLine("    </track>")
        }
        appendLine("  </trackList>")
        appendLine("</playlist>")
    }

    private fun parseM3u(text: String): List<ParsedPlaylistEntry> {
        val out = mutableListOf<ParsedPlaylistEntry>()
        var pendingTitle = ""
        var pendingDur = -1
        text.lineSequence().forEach { line ->
            val l = line.trim()
            if (l.isEmpty()) return@forEach
            if (l.startsWith("#EXTINF:", ignoreCase = true)) {
                val payload = l.substringAfter(":")
                pendingDur = payload.substringBefore(",").trim().toIntOrNull() ?: -1
                pendingTitle = payload.substringAfter(",", "").substringAfter(" - ", payload.substringAfter(",", "")).trim()
            } else if (!l.startsWith("#")) {
                out.add(ParsedPlaylistEntry(pathOrUri = l, title = pendingTitle, durationSec = pendingDur))
                pendingTitle = ""
                pendingDur = -1
            }
        }
        return out
    }

    private fun parsePls(text: String): List<ParsedPlaylistEntry> {
        val files = mutableMapOf<Int, String>()
        val titles = mutableMapOf<Int, String>()
        val lengths = mutableMapOf<Int, Int>()
        val regex = Regex("^(File|Title|Length)(\\d+)=(.*)$", RegexOption.IGNORE_CASE)
        text.lineSequence().forEach { line ->
            val m = regex.matchEntire(line.trim()) ?: return@forEach
            val idx = m.groupValues[2].toIntOrNull() ?: return@forEach
            when (m.groupValues[1].lowercase()) {
                "file" -> files[idx] = m.groupValues[3].trim()
                "title" -> titles[idx] = m.groupValues[3].trim()
                "length" -> lengths[idx] = m.groupValues[3].trim().toIntOrNull() ?: -1
            }
        }
        return files.keys.sorted().mapNotNull { idx ->
            val path = files[idx]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            ParsedPlaylistEntry(path, titles[idx].orEmpty(), lengths[idx] ?: -1)
        }
    }

    private fun parseXspf(text: String): List<ParsedPlaylistEntry> {
        val trackRegex = Regex("<track>(.*?)</track>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val locRegex = Regex("<location>(.*?)</location>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val titleRegex = Regex("<title>(.*?)</title>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val durRegex = Regex("<duration>(.*?)</duration>", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))

        return trackRegex.findAll(text).mapNotNull { m ->
            val body = m.groupValues[1]
            val loc = locRegex.find(body)?.groupValues?.get(1)?.let(::unescapeXml)?.trim()
                ?: return@mapNotNull null
            val title = titleRegex.find(body)?.groupValues?.get(1)?.let(::unescapeXml)?.trim().orEmpty()
            val durMs = durRegex.find(body)?.groupValues?.get(1)?.trim()?.toLongOrNull() ?: -1L
            ParsedPlaylistEntry(loc, title, if (durMs > 0) (durMs / 1000L).toInt() else -1)
        }.toList()
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun unescapeXml(s: String): String = s
        .replace("&quot;", "\"")
        .replace("&gt;", ">")
        .replace("&lt;", "<")
        .replace("&amp;", "&")
}
