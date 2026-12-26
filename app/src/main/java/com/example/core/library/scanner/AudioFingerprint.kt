package com.example.core.library.scanner

import java.security.MessageDigest

/**
 * Generates deterministic fingerprints for audio files so ratings, notes,
 * play counts, tags, and moods survive moved or renamed files.
 */
object AudioFingerprint {

    /**
     * Computes a SHA-256 hex digest from stable audio properties plus an optional
     * partial content sample (e.g., first 8 KB of audio payload when readable).
     */
    fun compute(
        sizeBytes: Long,
        durationMs: Long,
        title: String,
        artist: String,
        sampleBytes: ByteArray? = null
    ): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val durationBucket = (durationMs / 250L) * 250L
        digest.update("$sizeBytes|$durationBucket|".toByteArray(Charsets.UTF_8))
        if (sampleBytes != null && sampleBytes.isNotEmpty()) {
            digest.update(sampleBytes)
        } else {
            digest.update("${title.trim().lowercase()}|${artist.trim().lowercase()}".toByteArray(Charsets.UTF_8))
        }
        return digest.digest().joinToString("") { "%02x".format(it) }.take(32)
    }
}
