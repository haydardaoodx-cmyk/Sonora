package com.example.core.audio.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.sin

/**
 * Pure Kotlin radix-2 Cooley-Tukey FFT feeding Sonora's real-time audio visualizers
 * and spectrum analysis behind the Parametric EQ curve.
 */
object RealFft {

    fun computeMagnitudes(
        samples: FloatArray,
        fftSize: Int = 256,
        bands: Int = 32
    ): FloatArray {
        val n = fftSize.takeIf { it >= 16 && (it and (it - 1)) == 0 } ?: 256
        val re = FloatArray(n)
        val im = FloatArray(n)
        val copyLen = minOf(samples.size, n)
        // Hann window to avoid spectral leakage
        for (i in 0 until copyLen) {
            val window = 0.5f * (1f - cos(2.0 * PI * i / (n - 1))).toFloat()
            re[i] = samples[i] * window
        }

        fftInPlace(re, im)

        val half = n / 2
        val out = FloatArray(bands)
        // Log-spaced frequency bin grouping for perceptually balanced music bars
        for (b in 0 until bands) {
            val f0 = Math.pow(half.toDouble(), b.toDouble() / bands).toInt().coerceIn(0, half - 1)
            val f1 = Math.pow(half.toDouble(), (b + 1).toDouble() / bands).toInt().coerceIn(f0 + 1, half)
            var peak = 0f
            for (k in f0 until f1) {
                val mag = hypot(re[k].toDouble(), im[k].toDouble()).toFloat() / (n / 2f)
                if (mag > peak) peak = mag
            }
            val db = if (peak > 1e-5f) (20.0 * log10(peak.toDouble())).toFloat() else -80f
            out[b] = ((db + 64f) / 64f).coerceIn(0f, 1f)
        }
        return out
    }

    fun fftInPlace(re: FloatArray, im: FloatArray) {
        val n = re.size
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while ((j and bit) != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }

        var len = 2
        while (len <= n) {
            val halfLen = len / 2
            val angle = -2.0 * PI / len
            val wStepRe = cos(angle).toFloat()
            val wStepIm = sin(angle).toFloat()
            var start = 0
            while (start < n) {
                var wRe = 1f
                var wIm = 0f
                for (k in 0 until halfLen) {
                    val uRe = re[start + k]
                    val uIm = im[start + k]
                    val vRe = re[start + k + halfLen] * wRe - im[start + k + halfLen] * wIm
                    val vIm = re[start + k + halfLen] * wIm + im[start + k + halfLen] * wRe
                    re[start + k] = uRe + vRe
                    im[start + k] = uIm + vIm
                    re[start + k + halfLen] = uRe - vRe
                    im[start + k + halfLen] = uIm - vIm
                    val nextRe = wRe * wStepRe - wIm * wStepIm
                    wIm = wRe * wStepIm + wIm * wStepRe
                    wRe = nextRe
                }
                start += len
            }
            len = len shl 1
        }
    }
}
