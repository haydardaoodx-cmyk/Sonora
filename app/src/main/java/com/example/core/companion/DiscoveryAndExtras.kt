package com.example.core.companion

import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.db.TrackPersonalStateEntity
import java.io.OutputStream
import java.util.Calendar
import kotlin.math.abs

data class SimilarTrackPick(val track: TrackEntity, val score: Int, val reason: String)

data class HomeMix(val id: String, val title: String, val subtitle: String, val tracks: List<TrackEntity>)

/**
 * On-device discovery ("Play Similar", Home daily mixes, "On This Day", Rediscover),
 * Auto-Mix ordering, and safe WAV ringtone/clip writer with fades.
 */
object DiscoveryAndExtras {

    fun playSimilar(
        seed: TrackEntity,
        library: List<TrackEntity>,
        personalByFp: Map<String, TrackPersonalStateEntity>,
        moodNamesByFp: Map<String, Set<String>>,
        limit: Int = 20
    ): List<SimilarTrackPick> {
        val seedMoods = moodNamesByFp[seed.fingerprint].orEmpty()
        return library
            .asSequence()
            .filter { it.id != seed.id }
            .map { cand ->
                var score = 0
                val reasons = mutableListOf<String>()
                if (seed.genre.isNotBlank() && cand.genre.equals(seed.genre, ignoreCase = true)) {
                    score += 35; reasons.add("Same genre")
                }
                val sharedMoods = seedMoods.intersect(moodNamesByFp[cand.fingerprint].orEmpty())
                if (sharedMoods.isNotEmpty()) {
                    score += 30; reasons.add("Mood: ${sharedMoods.first()}")
                }
                if (seed.artist.isNotBlank() && cand.artist.equals(seed.artist, ignoreCase = true)) {
                    score += 20; reasons.add("Same artist")
                }
                if (seed.year != null && cand.year != null && abs(seed.year - cand.year) <= 5) {
                    score += 15; reasons.add("${cand.year} era")
                }
                if (personalByFp[cand.fingerprint]?.isFavorite == true) {
                    score += 10; reasons.add("Favorite")
                }
                SimilarTrackPick(cand, score, reasons.firstOrNull() ?: "Library match")
            }
            .sortedByDescending { it.score }
            .take(limit)
            .toList()
    }

    /**
     * Smooths queue order by grouping compatible eras/genres and alternating artists.
     */
    fun buildAutoMix(tracks: List<TrackEntity>): List<TrackEntity> {
        if (tracks.size <= 2) return tracks
        val remaining = tracks.sortedBy { it.year ?: 2000 }.toMutableList()
        val out = mutableListOf(remaining.removeAt(0))
        while (remaining.isNotEmpty()) {
            val prev = out.last()
            val idx = remaining.indexOfFirst {
                !it.artist.equals(prev.artist, ignoreCase = true) &&
                    (prev.genre.isBlank() || it.genre.equals(prev.genre, ignoreCase = true))
            }.takeIf { it >= 0 }
                ?: remaining.indexOfFirst { !it.artist.equals(prev.artist, ignoreCase = true) }
                    .takeIf { it >= 0 }
                ?: 0
            out.add(remaining.removeAt(idx))
        }
        return out
    }

    fun buildHomeMixes(
        tracks: List<TrackEntity>,
        personalByFp: Map<String, TrackPersonalStateEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<HomeMix> {
        if (tracks.isEmpty()) return emptyList()
        val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
        val dayLabel = when (hour) {
            in 5..11 -> "Morning Warmup"
            in 12..17 -> "Afternoon Flow"
            in 18..22 -> "Evening Unwind"
            else -> "Late Night Session"
        }
        val mixes = mutableListOf<HomeMix>()

        val inProgress = tracks.filter { (personalByFp[it.fingerprint]?.lastPositionMs ?: 0L) > 5_000L }
            .take(10)
        if (inProgress.isNotEmpty()) {
            mixes.add(HomeMix("continue", "Continue Listening", "Pick up where you paused", inProgress))
        }

        val daily = tracks.shuffled(kotlin.random.Random(nowMs / 86_400_000L)).take(12)
        mixes.add(HomeMix("daily", dayLabel, "On-device daily mix", daily))

        val rediscover = tracks.filter {
            val p = personalByFp[it.fingerprint]
            (p?.playCount ?: 0) >= 1 && (p?.lastPlayedAtMs ?: nowMs) < nowMs - 14L * 86_400_000L
        }.take(12)
        if (rediscover.isNotEmpty()) {
            mixes.add(HomeMix("rediscover", "Rediscover", "Loved before, quiet lately", rediscover))
        }

        val lossless = tracks.filter { it.formatExtension.lowercase() in setOf("flac", "wav", "alac", "aiff") }.take(12)
        if (lossless.isNotEmpty()) {
            mixes.add(HomeMix("hires", "Studio Lossless", "Uncompressed & FLAC highlights", lossless))
        }
        return mixes
    }

    /**
     * Writes a standard 16-bit PCM WAV file header + sample bytes with fade-in/fade-out applied.
     * Used by the Ringtone & Clip Cutter without ever modifying the original audio file.
     */
    fun writeWavWithFades(
        out: OutputStream,
        pcm16MonoOrStereo: ShortArray,
        sampleRate: Int,
        channels: Int,
        fadeInMs: Int,
        fadeOutMs: Int
    ) {
        val fadeInFrames = (sampleRate.toLong() * fadeInMs / 1000L).toInt().coerceAtLeast(0)
        val fadeOutFrames = (sampleRate.toLong() * fadeOutMs / 1000L).toInt().coerceAtLeast(0)
        val totalFrames = pcm16MonoOrStereo.size / channels.coerceAtLeast(1)
        val dataSize = pcm16MonoOrStereo.size * 2

        fun writeIntLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun writeShortLE(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }

        out.write("RIFF".toByteArray())
        writeIntLE(36 + dataSize)
        out.write("WAVEfmt ".toByteArray())
        writeIntLE(16)
        writeShortLE(1) // PCM
        writeShortLE(channels)
        writeIntLE(sampleRate)
        writeIntLE(sampleRate * channels * 2)
        writeShortLE(channels * 2)
        writeShortLE(16)
        out.write("data".toByteArray())
        writeIntLE(dataSize)

        for (f in 0 until totalFrames) {
            var gain = 1f
            if (fadeInFrames > 0 && f < fadeInFrames) {
                gain = minOf(gain, f.toFloat() / fadeInFrames)
            }
            if (fadeOutFrames > 0 && f >= totalFrames - fadeOutFrames) {
                gain = minOf(gain, (totalFrames - 1 - f).coerceAtLeast(0).toFloat() / fadeOutFrames)
            }
            for (c in 0 until channels) {
                val sample = (pcm16MonoOrStereo[f * channels + c] * gain).toInt().coerceIn(-32768, 32767)
                writeShortLE(sample)
            }
        }
        out.flush()
    }
}
