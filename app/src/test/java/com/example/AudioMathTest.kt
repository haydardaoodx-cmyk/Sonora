package com.example

import com.example.core.audio.AudioMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AudioMathTest {

    @Test
    fun `db to linear and back roundtrips accurately`() {
        listOf(-18f, -6f, 0f, 3f, 6f, 12f).forEach { db ->
            val linear = AudioMath.dbToLinear(db)
            assertEquals(db, AudioMath.linearToDb(linear), 0.01f)
        }
    }

    @Test
    fun `replayGain prevents clipping when peak exceeds headroom`() {
        // +6 dB gain would double amplitude, peak is 0.8 => max safe gain is 1/0.8 = 1.25
        val safe = AudioMath.computeReplayGainLinear(
            gainDb = 6f,
            preampDb = 0f,
            peakLinear = 0.8f,
            preventClipping = true
        )
        assertEquals(1.25f, safe, 0.001f)

        val unclipped = AudioMath.computeReplayGainLinear(
            gainDb = 6f,
            preampDb = 0f,
            peakLinear = 0.8f,
            preventClipping = false
        )
        assertTrue(unclipped > 1.9f)
    }

    @Test
    fun `ebuR128 converts loudness to replayGain offset relative to -18 LUFS`() {
        assertEquals(-4f, AudioMath.ebuR128ToReplayGainDb(-14f), 0.001f)
        assertEquals(6f, AudioMath.ebuR128ToReplayGainDb(-24f), 0.001f)
    }

    @Test
    fun `soft limiter keeps extreme transients bounded within unit range`() {
        assertEquals(0.5f, AudioMath.softLimit(0.5f), 0.0001f)
        assertTrue(AudioMath.softLimit(2.5f) in 0.92f..1.0f)
        assertTrue(AudioMath.softLimit(-3.0f) in -1.0f..-0.92f)
    }

    @Test
    fun `tpdf dither stays within plus or minus 1 LSB for 16-bit output`() {
        val rng = Random(42)
        val lsb16 = 1.0f / (1L shl 15).toFloat()
        repeat(200) {
            val d = AudioMath.tpdfDitherSample(16, rng)
            assertTrue("Expected $d within [-$lsb16, $lsb16]", d >= -lsb16 && d <= lsb16)
        }
    }

    @Test
    fun `biquad peaking filter hits target gain at center frequency`() {
        val band = AudioMath.EqBand(
            type = AudioMath.FilterType.PEAKING,
            freqHz = 1000.0,
            gainDb = 6.0,
            q = 1.41
        )
        val coeffs = AudioMath.designBiquad(band, sampleRateHz = 48000.0)
        val centerDb = coeffs.magnitudeDb(1000.0, 48000.0)
        val farDb = coeffs.magnitudeDb(80.0, 48000.0)
        assertEquals(6.0, centerDb, 0.15)
        assertEquals(0.0, farDb, 0.25)
    }

    @Test
    fun `biquad shelves boost intended region cleanly`() {
        val lowShelf = AudioMath.EqBand(AudioMath.FilterType.LOW_SHELF, 100.0, 5.0, 0.7)
        val lowCoeffs = AudioMath.designBiquad(lowShelf, 48000.0)
        assertEquals(5.0, lowCoeffs.magnitudeDb(20.0, 48000.0), 0.3)
        assertEquals(0.0, lowCoeffs.magnitudeDb(12000.0, 48000.0), 0.2)

        val highShelf = AudioMath.EqBand(AudioMath.FilterType.HIGH_SHELF, 8000.0, -4.0, 0.7)
        val highCoeffs = AudioMath.designBiquad(highShelf, 48000.0)
        assertEquals(-4.0, highCoeffs.magnitudeDb(18000.0, 48000.0), 0.5)
        assertEquals(0.0, highCoeffs.magnitudeDb(100.0, 48000.0), 0.2)
    }
}
