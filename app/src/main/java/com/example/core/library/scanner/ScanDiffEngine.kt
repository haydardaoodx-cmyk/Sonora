package com.example.core.library.scanner

import com.example.core.library.data.db.ScanChangeType
import com.example.core.library.data.db.ScanReportEntity
import com.example.core.library.data.db.ScanReportItemEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.library.search.TextNormalizer

data class ScannedAudioRecord(
    val contentUri: String,
    val mediaStoreId: Long,
    val displayName: String,
    val title: String,
    val artist: String,
    val albumArtist: String,
    val album: String,
    val albumId: Long?,
    val genre: String,
    val composer: String,
    val year: Int?,
    val trackNumber: Int?,
    val discNumber: Int?,
    val durationMs: Long,
    val sizeBytes: Long,
    val mimeType: String,
    val formatExtension: String,
    val bitrateKbps: Int?,
    val sampleRateHz: Int?,
    val bitDepth: Int?,
    val folderPath: String,
    val folderName: String,
    val filePath: String,
    val dateAddedEpochSec: Long,
    val lastModifiedMs: Long,
    val fingerprint: String,
    val isUnreadable: Boolean = false
)

data class ScanDiffResult(
    val tracksToInsert: List<TrackEntity>,
    val tracksToUpdate: List<TrackEntity>,
    val missingTrackIds: List<Long>,
    val report: ScanReportEntity,
    val reportItems: List<ScanReportItemEntity>
)

/**
 * Pure, testable incremental diff engine comparing MediaStore scan output against
 * existing Room [TrackEntity] rows. Detects added, changed, moved/renamed (by fingerprint),
 * missing, and unreadable entries while respecting folder filters, .nomedia, and thresholds.
 */
object ScanDiffEngine {

    fun shouldIncludeRecord(
        record: ScannedAudioRecord,
        settings: ScanSettings,
        noMediaFolders: Set<String>
    ): FilterOutcome {
        val folderNorm = normalizePath(record.folderPath)

        // 1. Check .nomedia
        if (settings.respectNoMedia) {
            val blockedByNoMedia = noMediaFolders.any { markerDir ->
                val markerNorm = normalizePath(markerDir)
                folderNorm == markerNorm || folderNorm.startsWith("$markerNorm/")
            }
            if (blockedByNoMedia) return FilterOutcome.SKIPPED_NOMEDIA
        }

        // 2. Check Inclusive / Exclusive folder mode
        val excluded = settings.effectiveExcludedFolders()
        val isExcluded = excluded.any { ex ->
            val exNorm = normalizePath(ex)
            exNorm.isNotEmpty() && (folderNorm == exNorm || folderNorm.startsWith("$exNorm/"))
        }
        if (isExcluded) return FilterOutcome.SKIPPED_THRESHOLD

        val included = settings.effectiveIncludedFolders()
        if (included.isNotEmpty()) {
            val isIncluded = included.any { inc ->
                val incNorm = normalizePath(inc)
                incNorm.isNotEmpty() && (folderNorm == incNorm || folderNorm.startsWith("$incNorm/"))
            }
            if (!isIncluded) return FilterOutcome.SKIPPED_THRESHOLD
        }

        // 3. Hide recordings, voice notes, call recordings, WhatsApp audio, ringtones
        if (settings.hideRecordings && isRecordingPathOrName(folderNorm, record.displayName.lowercase())) {
            return FilterOutcome.SKIPPED_THRESHOLD
        }

        // 4. Short clips & file size thresholds
        if (settings.hideShortClips) {
            val minDurMs = settings.minDurationSeconds * 1000L
            val minBytes = settings.minFileSizeKb * 1024L
            if (record.durationMs < minDurMs || record.sizeBytes < minBytes) {
                return FilterOutcome.SKIPPED_THRESHOLD
            }
        }

        return FilterOutcome.INCLUDED
    }

    internal fun isRecordingPathOrName(normalizedFolder: String, lowerDisplayName: String): Boolean {
        val folderKeywords = listOf(
            "recordings", "voice recorder", "voicerecorder", "voice notes", "voicenotes",
            "call recordings", "callrecordings", "call_rec", "whatsapp audio", "whatsapp voice",
            "telegram audio", "notifications", "ringtones", "alarms", "podcasts/recorded",
            "soundrecorder", "sound recorder"
        )
        if (folderKeywords.any { normalizedFolder.contains(it) }) return true
        val filePrefixes = listOf("ptt-", "aud-", "rec_", "call_", "voice_", "recording_")
        return filePrefixes.any { lowerDisplayName.startsWith(it) }
    }

    fun computeDiff(
        existing: List<TrackEntity>,
        scannedRecords: List<ScannedAudioRecord>,
        settings: ScanSettings,
        noMediaFolders: Set<String>,
        startedAtMs: Long,
        finishedAtMs: Long
    ): ScanDiffResult {
        var skippedThreshold = 0
        var skippedNoMedia = 0
        val accepted = mutableListOf<ScannedAudioRecord>()

        for (rec in scannedRecords) {
            when (shouldIncludeRecord(rec, settings, noMediaFolders)) {
                FilterOutcome.INCLUDED -> accepted.add(rec)
                FilterOutcome.SKIPPED_NOMEDIA -> skippedNoMedia++
                FilterOutcome.SKIPPED_THRESHOLD -> skippedThreshold++
            }
        }

        val existingByUri = existing.associateBy { it.contentUri }
        val existingByFingerprint = existing.groupBy { it.fingerprint }
        val matchedExistingIds = mutableSetOf<Long>()

        val toInsert = mutableListOf<TrackEntity>()
        val toUpdate = mutableListOf<TrackEntity>()
        val items = mutableListOf<ScanReportItemEntity>()

        var addedCount = 0
        var changedCount = 0
        var movedCount = 0
        var unreadableCount = 0

        for (rec in accepted) {
            val searchBlob = TextNormalizer.normalize(
                listOf(rec.title, rec.artist, rec.albumArtist, rec.album, rec.genre, rec.composer, rec.folderName, rec.formatExtension)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            )

            if (rec.isUnreadable) {
                unreadableCount++
                items.add(
                    ScanReportItemEntity(
                        reportId = 0,
                        changeType = ScanChangeType.UNREADABLE.value,
                        title = rec.title.ifBlank { rec.displayName },
                        path = rec.filePath.ifBlank { rec.contentUri },
                        detail = "Could not open or decode audio header"
                    )
                )
            }

            val byUri = existingByUri[rec.contentUri]
            if (byUri != null) {
                matchedExistingIds.add(byUri.id)
                val changed = byUri.lastModifiedMs != rec.lastModifiedMs ||
                    byUri.sizeBytes != rec.sizeBytes ||
                    byUri.title != rec.title ||
                    byUri.artist != rec.artist ||
                    byUri.album != rec.album ||
                    byUri.isMissing ||
                    byUri.isUnreadable != rec.isUnreadable

                if (changed) {
                    changedCount++
                    toUpdate.add(rec.toEntity(id = byUri.id, normalizedSearch = searchBlob))
                    items.add(
                        ScanReportItemEntity(
                            reportId = 0,
                            changeType = ScanChangeType.CHANGED.value,
                            title = rec.title,
                            path = rec.filePath.ifBlank { rec.contentUri },
                            detail = if (byUri.isMissing) "Restored previously missing file" else "Metadata or file timestamp updated"
                        )
                    )
                }
                continue
            }

            // Not found by URI — check if it's a moved/renamed file using fingerprint!
            val candidateMoved = existingByFingerprint[rec.fingerprint]
                ?.firstOrNull { it.id !in matchedExistingIds && it.contentUri !in accepted.mapTo(mutableSetOf()) { a -> a.contentUri } }

            if (candidateMoved != null) {
                matchedExistingIds.add(candidateMoved.id)
                movedCount++
                toUpdate.add(rec.toEntity(id = candidateMoved.id, normalizedSearch = searchBlob))
                items.add(
                    ScanReportItemEntity(
                        reportId = 0,
                        changeType = ScanChangeType.MOVED.value,
                        title = rec.title,
                        path = rec.filePath.ifBlank { rec.contentUri },
                        detail = "Matched fingerprint from ${candidateMoved.folderName}; personal metadata preserved"
                    )
                )
            } else {
                addedCount++
                toInsert.add(rec.toEntity(id = 0, normalizedSearch = searchBlob))
                items.add(
                    ScanReportItemEntity(
                        reportId = 0,
                        changeType = ScanChangeType.ADDED.value,
                        title = rec.title,
                        path = rec.filePath.ifBlank { rec.contentUri },
                        detail = "${rec.formatExtension.uppercase()} · ${rec.durationMs / 1000}s"
                    )
                )
            }
        }

        val missingIds = mutableListOf<Long>()
        for (old in existing) {
            if (old.id !in matchedExistingIds && !old.isMissing) {
                missingIds.add(old.id)
                items.add(
                    ScanReportItemEntity(
                        reportId = 0,
                        changeType = ScanChangeType.MISSING.value,
                        title = old.title,
                        path = old.filePath.ifBlank { old.contentUri },
                        detail = "No longer present on device"
                    )
                )
            }
        }

        val report = ScanReportEntity(
            startedAtMs = startedAtMs,
            finishedAtMs = finishedAtMs,
            totalIndexed = accepted.size,
            addedCount = addedCount,
            changedCount = changedCount,
            movedCount = movedCount,
            missingCount = missingIds.size,
            unreadableCount = unreadableCount,
            skippedThresholdCount = skippedThreshold,
            skippedNoMediaCount = skippedNoMedia
        )

        return ScanDiffResult(
            tracksToInsert = toInsert,
            tracksToUpdate = toUpdate,
            missingTrackIds = missingIds,
            report = report,
            reportItems = items
        )
    }

    private fun ScannedAudioRecord.toEntity(id: Long, normalizedSearch: String) = TrackEntity(
        id = id,
        contentUri = contentUri,
        mediaStoreId = mediaStoreId,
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
        formatExtension = formatExtension,
        bitrateKbps = bitrateKbps,
        sampleRateHz = sampleRateHz,
        bitDepth = bitDepth,
        folderPath = folderPath,
        folderName = folderName,
        filePath = filePath,
        dateAddedEpochSec = dateAddedEpochSec,
        lastModifiedMs = lastModifiedMs,
        fingerprint = fingerprint,
        normalizedSearchText = normalizedSearch,
        isMissing = false,
        isUnreadable = isUnreadable
    )

    private fun normalizePath(path: String): String =
        path.replace('\\', '/').trimEnd('/').lowercase()
}

enum class FilterOutcome {
    INCLUDED,
    SKIPPED_NOMEDIA,
    SKIPPED_THRESHOLD
}
