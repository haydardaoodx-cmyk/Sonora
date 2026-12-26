package com.example.core.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Pure Kotlin audiophile DSP math utilities (unit-tested in JVM tests).
 * Powers ReplayGain clipping protection, TPDF dithering, biquad EQ curves,
 * and soft limiting ahead of the native C++/Oboe Phase 5 audio engine.
 */
object AudioMath {

    fun dbToLinear(db: Float): Float = 10.0.pow(db.toDouble() / 20.0).toFloat()

    fun linearToDb(linear: Float): Float {
        if (linear <= 1e-7f) return -140f
        return (20.0 * log10(linear.toDouble())).toFloat()
    }

    /**
     * Computes ReplayGain target linear gain with preamp and optional peak clipping protection.
     *
     * @param gainDb ReplayGain tag value (track or album gain in dB)
     * @param preampDb User preamp boost/cut in dB
     * @param peakLinear Sample peak amplitude (typically 0.0..1.5, null if unavailable)
     * @param preventClipping If true, attenuates gain so `peakLinear * gain <= 1.0`
     */
    fun computeReplayGainLinear(
        gainDb: Float?,
        preampDb: Float = 0f,
        peakLinear: Float? = null,
        preventClipping: Boolean = true
    ): Float {
        val rawLinear = dbToLinear((gainDb ?: 0f) + preampDb)
        if (!preventClipping || peakLinear == null || peakLinear <= 0f) return rawLinear
        val maxSafeGain = 1.0f / peakLinear
        return if (rawLinear > maxSafeGain) maxSafeGain else rawLinear
    }

    /**
     * Converts an EBU R128 integrated loudness (LUFS) reading into a ReplayGain-compatible offset
     * relative to the target loudness (default -18.0 LUFS for ReplayGain 2.0).
     */
    fun ebuR128ToReplayGainDb(integratedLufs: Float, targetLufs: Float = -18.0f): Float =
        (targetLufs - integratedLufs).coerceIn(-24f, 24f)

    /**
     * Soft-knee saturation limiter keeping extreme transients safely bounded in [-1, 1].
     */
    fun softLimit(sample: Float, threshold: Float = 0.92f): Float {
        val absSample = kotlin.math.abs(sample)
        if (absSample <= threshold) return sample
        val sign = if (sample >= 0f) 1f else -1f
        val excess = (absSample - threshold) / (1f - threshold)
        return sign * (threshold + (1f - threshold) * tanh(excess.toDouble()).toFloat())
    }

    /**
     * Generates a single TPDF (Triangular Probability Density Function) dither sample
     * spanning [-1 LSB, +1 LSB] for the given output bit depth.
     */
    fun tpdfDitherSample(targetBitDepth: Int, random: Random = Random.Default): Float {
        val lsb = 1.0f / (1L shl (targetBitDepth.coerceIn(8, 24) - 1)).toFloat()
        val r1 = random.nextFloat() - 0.5f
        val r2 = random.nextFloat() - 0.5f
        return (r1 + r2) * lsb
    }

    /**
     * Standard RBJ Audio EQ Cookbook biquad filter coefficients (normalized by a0).
     */
    data class BiquadCoefficients(
        val b0: Double,
        val b1: Double,
        val b2: Double,
        val a1: Double,
        val a2: Double
    ) {
        /**
         * Evaluates the filter magnitude response in dB at [freqHz] for [sampleRateHz].
         */
        fun magnitudeDb(freqHz: Double, sampleRateHz: Double): Double {
            val w = 2.0 * PI * freqHz / sampleRateHz
            val cosW = cos(w)
            val cos2W = cos(2.0 * w)
            val sinW = sin(w)
            val sin2W = sin(2.0 * w)

            val numRe = b0 + b1 * cosW + b2 * cos2W
            val numIm = -(b1 * sinW + b2 * sin2W)
            val denRe = 1.0 + a1 * cosW + a2 * cos2W
            val denIm = -(a1 * sinW + a2 * sin2W)

            val numMagSq = numRe * numRe + numIm * numIm
            val denMagSq = (denRe * denRe + denIm * denIm).coerceAtLeast(1e-24)
            return 10.0 * log10((numMagSq / denMagSq).coerceAtLeast(1e-12))
        }
    }

    enum class FilterType(val label: String) {
        PEAKING("Peak"),
        LOW_SHELF("Low Shelf"),
        HIGH_SHELF("High Shelf")
    }

    data class EqBand(
        val type: FilterType = FilterType.PEAKING,
        val freqHz: Double,
        val gainDb: Double,
        val q: Double = 1.41
    )

    fun designBiquad(band: EqBand, sampleRateHz: Double = 48000.0): BiquadCoefficients {
        val clampedFreq = band.freqHz.coerceIn(10.0, sampleRateHz * 0.49)
        val a = 10.0.pow(band.gainDb / 40.0)
        val w0 = 2.0 * PI * clampedFreq / sampleRateHz
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * band.q.coerceIn(0.1, 20.0))

        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double

        when (band.type) {
            FilterType.PEAKING -> {
                b0 = 1.0 + alpha * a
                b1 = -2.0 * cosW0
                b2 = 1.0 - alpha * a
                a0 = 1.0 + alpha / a
                a1 = -2.0 * cosW0
                a2 = 1.0 - alpha / a
            }
            FilterType.LOW_SHELF -> {
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
                b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
                a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
            FilterType.HIGH_SHELF -> {
                val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
                b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
                a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
            }
        }

        return BiquadCoefficients(
            b0 = b0 / a0,
            b1 = b1 / a0,
            b2 = b2 / a0,
            a1 = a1 / a0,
            a2 = a2 / a0
        )
    }

    /**
     * Evaluates the composite dB frequency response across a chain of parametric EQ bands.
     */
    fun compositeResponseDb(
        bands: List<EqBand>,
        freqHz: Double,
        sampleRateHz: Double = 48000.0
    ): Double = bands.sumOf { band ->
        designBiquad(band, sampleRateHz).magnitudeDb(freqHz, sampleRateHz)
    }
}
