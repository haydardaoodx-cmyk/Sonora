package com.example

import com.example.core.audio.dsp.DspConfig
import com.example.core.audio.dsp.RealFft
import com.example.core.audio.dsp.SonoraDspCore
import com.example.core.audio.dsp.SonoraDspRuntime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class SonoraDspEngineTest {

    @Test
    fun `global bypass leaves PCM buffer completely untouched`() {
        SonoraDspRuntime.bitPerfectBypassActive = false
        val core = SonoraDspCore(48000.0)
        val buf = floatArrayOf(0.5f, -0.5f, 0.25f, -0.25f)
        val expected = buf.copyOf()
        core.processStereoInPlace(buf, 2, DspConfig(globalBypass = true, preampDb = 12f))
        for (i in buf.indices) {
            assertEquals(expected[i], buf[i], 0.0f)
        }
    }

    @Test
    fun `channel swap and balance modify stereo buffer accurately`() {
        SonoraDspRuntime.bitPerfectBypassActive = false
        val core = SonoraDspCore(48000.0)
        val buf = floatArrayOf(0.8f, 0.2f)
        core.processStereoInPlace(
            buf,
            1,
            DspConfig(eqEnabled = false, spatialEnabled = true, channelSwap = true, balance = 0f)
        )
        assertEquals(0.2f, buf[0], 0.001f)
        assertEquals(0.8f, buf[1], 0.001f)
    }

    @Test
    fun `dynamics soft limiter clamps hot signals within unit range`() {
        SonoraDspRuntime.bitPerfectBypassActive = false
        val core = SonoraDspCore(48000.0)
        val frames = 128
        val buf = FloatArray(frames * 2) { 0.99f }
        core.processStereoInPlace(
            buf,
            frames,
            DspConfig(eqEnabled = false, preampDb = 12f, dynamicsEnabled = true, limiterThreshold = 0.9f)
        )
        assertTrue(buf.all { abs(it) <= 1.0f })
    }

    @Test
    fun `crossfade curves satisfy equal-power and linear endpoints`() {
        val (linOut0, linIn0) = SonoraDspCore.crossfadeGains(0f, "linear")
        assertEquals(1f, linOut0, 0.001f)
        assertEquals(0f, linIn0, 0.001f)

        val (epOutMid, epInMid) = SonoraDspCore.crossfadeGains(0.5f, "equal_power")
        val powerSum = epOutMid * epOutMid + epInMid * epInMid
        assertEquals(1f, powerSum, 0.001f)
    }

    @Test
    fun `AutoEq parser extracts preamp and peaking or shelf bands`() {
        val text = """
            Preamp: -4.5 dB
            Filter 1: ON LSC Fc 105 Hz Gain 3.2 dB Q 0.70
            Filter 2: ON PK Fc 2400 Hz Gain -2.0 dB Q 1.80
            Filter 3: ON HSC Fc 10000 Hz Gain 1.5 dB Q 0.71
        """.trimIndent()
        val parsed = DspConfig.parseAutoEqProfile(text)
        assertEquals(-4.5f, parsed.preampDb, 0.001f)
        assertTrue(parsed.parametricEnabled)
        assertEquals(3, parsed.parametricBands.size)
        assertEquals(2400.0, parsed.parametricBands[1].freqHz, 0.01)
    }

    @Test
    fun `RealFft detects sine wave energy above silence`() {
        val n = 256
        val sine = FloatArray(n) { i -> sin(2.0 * PI * 8.0 * i / n).toFloat() }
        val spectrum = RealFft.computeMagnitudes(sine, fftSize = n, bands = 32)
        assertEquals(32, spectrum.size)
        assertTrue("Expected noticeable peak in spectrum", spectrum.maxOrNull()!! > 0.5f)
    }
}
