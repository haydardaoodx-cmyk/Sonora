package com.example.core.audio.dsp

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Real Media3 [AudioProcessor] hosting [SonoraDspCore] directly inside ExoPlayer's audio sink.
 * Supports 16-bit PCM stereo input, converts internally to 32-bit float for processing,
 * extracts real-time FFT spectrum & waveform when visualizers are visible, and writes back cleanly.
 */
@OptIn(UnstableApi::class)
class SonoraDspAudioProcessor : BaseAudioProcessor() {

    private val core = SonoraDspCore(48000.0)
    private var floatWork = FloatArray(0)
    private var fftRing = FloatArray(256)
    private var fftPos = 0
    private var waveScratch = FloatArray(64)
    private var lastPublishMs = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount != 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        core.configureSampleRate(inputAudioFormat.sampleRate.toDouble())
        SonoraDspRuntime.lastSampleRateHz = inputAudioFormat.sampleRate
        SonoraDspRuntime.lastChannelCount = inputAudioFormat.channelCount
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val sampleCount = remaining / 2 // 16-bit shorts
        val frameCount = sampleCount / 2 // stereo frames
        if (floatWork.size < sampleCount) {
            floatWork = FloatArray(sampleCount)
        }

        val out = replaceOutputBuffer(remaining)
        val inOrder = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        out.order(ByteOrder.LITTLE_ENDIAN)

        for (i in 0 until sampleCount) {
            floatWork[i] = inOrder.short / 32768f
        }

        val bypass = SonoraDspRuntime.bitPerfectBypassActive
        if (!bypass) {
            val cfg = SonoraDspRuntime.config.value
            core.processStereoInPlace(floatWork, frameCount, cfg)
            val djAmount = SonoraDspRuntime.transitionFilterAmount
            if (djAmount > 0.01f) {
                core.applyTransitionFilterInPlace(floatWork, frameCount, djAmount)
            }
        }

        // Feed live FFT & waveform only when a visualizer is actively visible (zero battery drain off-screen)
        if (SonoraDspRuntime.visualizerActive && frameCount > 0) {
            for (f in 0 until frameCount) {
                val mono = 0.5f * (floatWork[f * 2] + floatWork[f * 2 + 1])
                fftRing[fftPos] = mono
                fftPos = (fftPos + 1) and (fftRing.size - 1)
            }
            val now = System.currentTimeMillis()
            if (now - lastPublishMs >= 33L) {
                lastPublishMs = now
                val ordered = FloatArray(fftRing.size)
                for (i in fftRing.indices) {
                    ordered[i] = fftRing[(fftPos + i) and (fftRing.size - 1)]
                }
                val step = maxOf(1, frameCount / waveScratch.size)
                for (i in waveScratch.indices) {
                    val idx = minOf(frameCount - 1, i * step)
                    waveScratch[i] = floatWork[idx * 2]
                }
                SonoraDspRuntime.publishTelemetry(
                    RealFft.computeMagnitudes(ordered, fftSize = 256, bands = 32),
                    waveScratch.copyOf()
                )
            }
        }

        for (i in 0 until sampleCount) {
            val s = (floatWork[i] * 32767f).toInt().coerceIn(-32768, 32767).toShort()
            out.putShort(s)
        }
        out.flip()
    }

    override fun onFlush() {
        core.reset()
        fftRing.fill(0f)
        fftPos = 0
    }

    override fun onReset() {
        core.reset()
        fftRing.fill(0f)
        fftPos = 0
        floatWork = FloatArray(0)
        SonoraDspRuntime.clearTelemetry()
    }
}
