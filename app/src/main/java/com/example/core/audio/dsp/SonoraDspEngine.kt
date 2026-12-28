package com.example.core.audio.dsp

import com.example.core.audio.AudioMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Full 32-bit float DSP configuration driving Sonora's real-time audio processor.
 * Every DSP stage has its own bypass toggle, plus global matched-loudness A/B bypass.
 */
data class DspConfig(
    val globalBypass: Boolean = false,
    val abCompareOriginal: Boolean = false,
    val preampDb: Float = 0f,
    val eqEnabled: Boolean = true,
    val eqBandCount: Int = 10, // 10, 15, or 31
    val eqGainsDb: List<Float> = List(10) { 0f },
    val parametricEnabled: Boolean = false,
    val parametricBands: List<AudioMath.EqBand> = defaultParametricBands(),
    val shelvesEnabled: Boolean = false,
    val bassDb: Float = 0f,
    val trebleDb: Float = 0f,
    val dynamicsEnabled: Boolean = false,
    val compressorRatio: Float = 2.0f,
    val compressorThresholdDb: Float = -18f,
    val limiterThreshold: Float = 0.94f,
    val spatialEnabled: Boolean = false,
    val stereoWidth: Float = 1.0f, // 0 = mono, 1 = normal, 2 = wide
    val balance: Float = 0.0f, // -1 left .. +1 right
    val mono: Boolean = false,
    val channelSwap: Boolean = false,
    val crossfeedAmount: Float = 0.0f, // 0..1 BS2B-style gentle headphone crossfeed
    val reverbEnabled: Boolean = false,
    val reverbMix: Float = 0.18f,
    val ditherEnabled: Boolean = false,
    val ditherBits: Int = 16
) {
    fun toJson(): String = JSONObject().apply {
        put("globalBypass", globalBypass)
        put("preampDb", preampDb.toDouble())
        put("eqEnabled", eqEnabled)
        put("eqBandCount", eqBandCount)
        put("eqGainsDb", JSONArray().apply { eqGainsDb.forEach { put(it.toDouble()) } })
        put("parametricEnabled", parametricEnabled)
        put("parametricBands", JSONArray().apply {
            parametricBands.forEach { b ->
                put(JSONObject().apply {
                    put("type", b.type.name)
                    put("freqHz", b.freqHz)
                    put("gainDb", b.gainDb)
                    put("q", b.q)
                })
            }
        })
        put("shelvesEnabled", shelvesEnabled)
        put("bassDb", bassDb.toDouble())
        put("trebleDb", trebleDb.toDouble())
        put("dynamicsEnabled", dynamicsEnabled)
        put("compressorRatio", compressorRatio.toDouble())
        put("compressorThresholdDb", compressorThresholdDb.toDouble())
        put("limiterThreshold", limiterThreshold.toDouble())
        put("spatialEnabled", spatialEnabled)
        put("stereoWidth", stereoWidth.toDouble())
        put("balance", balance.toDouble())
        put("mono", mono)
        put("channelSwap", channelSwap)
        put("crossfeedAmount", crossfeedAmount.toDouble())
        put("reverbEnabled", reverbEnabled)
        put("reverbMix", reverbMix.toDouble())
        put("ditherEnabled", ditherEnabled)
        put("ditherBits", ditherBits)
    }.toString()

    fun activeStageLabels(): List<String> = buildList {
        if (globalBypass || abCompareOriginal) {
            add("DSP Bypassed (Matched Original)")
            return@buildList
        }
        if (abs(preampDb) > 0.05f) add("Preamp ${"%+.1f".format(preampDb)} dB")
        if (eqEnabled && eqGainsDb.any { abs(it) > 0.05f }) add("Graphic EQ (${eqBandCount}-band)")
        if (parametricEnabled) add("Parametric EQ (${parametricBands.size}-band RBJ)")
        if (shelvesEnabled && (abs(bassDb) > 0.05f || abs(trebleDb) > 0.05f)) add("Tone Shelves")
        if (spatialEnabled && (mono || channelSwap || abs(balance) > 0.01f || abs(stereoWidth - 1f) > 0.01f || crossfeedAmount > 0.01f)) {
            add("Stereo/Crossfeed Matrix")
        }
        if (reverbEnabled && reverbMix > 0.01f) add("Algorithmic Reverb")
        if (dynamicsEnabled) add("Compressor + Soft Limiter")
        if (ditherEnabled) add("TPDF Dither (${ditherBits}-bit)")
    }

    companion object {
        fun defaultParametricBands(): List<AudioMath.EqBand> = listOf(
            AudioMath.EqBand(AudioMath.FilterType.LOW_SHELF, 90.0, 0.0, 0.71),
            AudioMath.EqBand(AudioMath.FilterType.PEAKING, 400.0, 0.0, 1.41),
            AudioMath.EqBand(AudioMath.FilterType.PEAKING, 1800.0, 0.0, 1.41),
            AudioMath.EqBand(AudioMath.FilterType.HIGH_SHELF, 8500.0, 0.0, 0.71)
        )

        fun frequenciesForBandCount(count: Int): List<Double> = when (count) {
            15 -> listOf(25.0, 40.0, 63.0, 100.0, 160.0, 250.0, 400.0, 630.0, 1000.0, 1600.0, 2500.0, 4000.0, 6300.0, 10000.0, 16000.0)
            31 -> List(31) { idx -> (20.0 * 1000.0.pow(idx / 30.0)).coerceAtMost(20000.0) }
            else -> listOf(31.5, 63.0, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
        }

        fun fromJson(raw: String?): DspConfig {
            if (raw.isNullOrBlank()) return DspConfig()
            return runCatching {
                val o = JSONObject(raw)
                val bandCount = o.optInt("eqBandCount", 10).takeIf { it in setOf(10, 15, 31) } ?: 10
                val gainsArr = o.optJSONArray("eqGainsDb")
                val gains = if (gainsArr != null && gainsArr.length() == bandCount) {
                    List(bandCount) { gainsArr.optDouble(it, 0.0).toFloat() }
                } else List(bandCount) { 0f }
                val paraArr = o.optJSONArray("parametricBands")
                val paraBands = if (paraArr != null && paraArr.length() > 0) {
                    buildList {
                        for (i in 0 until paraArr.length()) {
                            val b = paraArr.optJSONObject(i) ?: continue
                            val type = AudioMath.FilterType.entries.firstOrNull { it.name == b.optString("type") }
                                ?: AudioMath.FilterType.PEAKING
                            add(
                                AudioMath.EqBand(
                                    type = type,
                                    freqHz = b.optDouble("freqHz", 1000.0),
                                    gainDb = b.optDouble("gainDb", 0.0),
                                    q = b.optDouble("q", 1.41)
                                )
                            )
                        }
                    }
                } else defaultParametricBands()

                DspConfig(
                    globalBypass = o.optBoolean("globalBypass", false),
                    preampDb = o.optDouble("preampDb", 0.0).toFloat(),
                    eqEnabled = o.optBoolean("eqEnabled", true),
                    eqBandCount = bandCount,
                    eqGainsDb = gains,
                    parametricEnabled = o.optBoolean("parametricEnabled", false),
                    parametricBands = paraBands,
                    shelvesEnabled = o.optBoolean("shelvesEnabled", false),
                    bassDb = o.optDouble("bassDb", 0.0).toFloat(),
                    trebleDb = o.optDouble("trebleDb", 0.0).toFloat(),
                    dynamicsEnabled = o.optBoolean("dynamicsEnabled", false),
                    compressorRatio = o.optDouble("compressorRatio", 2.0).toFloat(),
                    compressorThresholdDb = o.optDouble("compressorThresholdDb", -18.0).toFloat(),
                    limiterThreshold = o.optDouble("limiterThreshold", 0.94).toFloat(),
                    spatialEnabled = o.optBoolean("spatialEnabled", false),
                    stereoWidth = o.optDouble("stereoWidth", 1.0).toFloat(),
                    balance = o.optDouble("balance", 0.0).toFloat(),
                    mono = o.optBoolean("mono", false),
                    channelSwap = o.optBoolean("channelSwap", false),
                    crossfeedAmount = o.optDouble("crossfeedAmount", 0.0).toFloat(),
                    reverbEnabled = o.optBoolean("reverbEnabled", false),
                    reverbMix = o.optDouble("reverbMix", 0.18).toFloat(),
                    ditherEnabled = o.optBoolean("ditherEnabled", false),
                    ditherBits = o.optInt("ditherBits", 16)
                )
            }.getOrDefault(DspConfig())
        }

        /**
         * Parses AutoEq-style ParametricEQ.txt profiles (Preamp + Filter N: ON PK/LSC/HSC Fc X Hz Gain Y dB Q Z).
         */
        fun parseAutoEqProfile(text: String): DspConfig {
            var preamp = 0f
            val bands = mutableListOf<AudioMath.EqBand>()
            val preampRegex = Regex("Preamp:\\s*([+-]?\\d+(?:\\.\\d+)?)\\s*dB", RegexOption.IGNORE_CASE)
            val filterRegex = Regex(
                "Filter\\s+\\d+:\\s+ON\\s+(PK|LSC|HSC)\\s+Fc\\s+(\\d+(?:\\.\\d+)?)\\s+Hz\\s+Gain\\s+([+-]?\\d+(?:\\.\\d+)?)\\s+dB\\s+Q\\s+(\\d+(?:\\.\\d+)?)",
                RegexOption.IGNORE_CASE
            )
            text.lineSequence().forEach { line ->
                preampRegex.find(line)?.let { preamp = it.groupValues[1].toFloatOrNull() ?: preamp }
                filterRegex.find(line)?.let { m ->
                    val type = when (m.groupValues[1].uppercase()) {
                        "LSC" -> AudioMath.FilterType.LOW_SHELF
                        "HSC" -> AudioMath.FilterType.HIGH_SHELF
                        else -> AudioMath.FilterType.PEAKING
                    }
                    bands.add(
                        AudioMath.EqBand(
                            type = type,
                            freqHz = m.groupValues[2].toDoubleOrNull() ?: 1000.0,
                            gainDb = m.groupValues[3].toDoubleOrNull() ?: 0.0,
                            q = m.groupValues[4].toDoubleOrNull() ?: 1.41
                        )
                    )
                }
            }
            return DspConfig(
                preampDb = preamp.coerceIn(-18f, 12f),
                eqEnabled = false,
                parametricEnabled = bands.isNotEmpty(),
                parametricBands = if (bands.isNotEmpty()) bands.take(12) else defaultParametricBands()
            )
        }
    }
}

/**
 * Shared live telemetry hub between [SonoraDspAudioProcessor] and Compose UI (visualizers + signal path).
 */
object SonoraDspRuntime {
    private val _config = MutableStateFlow(DspConfig())
    val config: StateFlow<DspConfig> = _config.asStateFlow()

    private val _spectrum = MutableStateFlow(FloatArray(32))
    val spectrum: StateFlow<FloatArray> = _spectrum.asStateFlow()

    private val _waveform = MutableStateFlow(FloatArray(64))
    val waveform: StateFlow<FloatArray> = _waveform.asStateFlow()

    @Volatile
    var visualizerActive: Boolean = false

    @Volatile
    var bitPerfectBypassActive: Boolean = false

    @Volatile
    var lastSampleRateHz: Int = 48000

    @Volatile
    var lastChannelCount: Int = 2

    /** Normalized DJ transition filter sweep: 0f = fully open, 1f = deep low-pass (~320 Hz). */
    @Volatile
    var transitionFilterAmount: Float = 0f

    fun updateConfig(newConfig: DspConfig) {
        _config.value = newConfig
    }

    fun publishTelemetry(fftBands: FloatArray, wave: FloatArray) {
        if (!visualizerActive) return
        _spectrum.value = fftBands
        _waveform.value = wave
    }

    fun clearTelemetry() {
        _spectrum.value = FloatArray(32)
        _waveform.value = FloatArray(64)
    }
}

/**
 * Stateful 32-bit float stereo DSP processor (direct-form II transposed RBJ biquads,
 * compressor, limiter, stereo width, balance, crossfeed, algorithmic Schroeder reverb, and TPDF dither).
 */
class SonoraDspCore(private var sampleRateHz: Double = 48000.0) {

    private class BiquadState {
        var z1L = 0.0; var z2L = 0.0
        var z1R = 0.0; var z2R = 0.0
        var c = AudioMath.BiquadCoefficients(1.0, 0.0, 0.0, 0.0, 0.0)

        fun processL(x: Double): Double {
            val y = c.b0 * x + z1L
            z1L = c.b1 * x - c.a1 * y + z2L
            z2L = c.b2 * x - c.a2 * y
            return y
        }

        fun processR(x: Double): Double {
            val y = c.b0 * x + z1R
            z1R = c.b1 * x - c.a1 * y + z2R
            z2R = c.b2 * x - c.a2 * y
            return y
        }

        fun reset() { z1L = 0.0; z2L = 0.0; z1R = 0.0; z2R = 0.0 }
    }

    private var appliedConfigHash: Int = 0
    private var biquads: List<BiquadState> = emptyList()
    private var env = 0f
    private var reverbBufL = FloatArray(1400)
    private var reverbBufR = FloatArray(1531)
    private var revIdxL = 0
    private var revIdxR = 0
    private var cfLpL = 0f
    private var cfLpR = 0f
    private var djLpL = 0f
    private var djLpR = 0f

    fun configureSampleRate(rateHz: Double) {
        if (abs(rateHz - sampleRateHz) > 1.0 && rateHz > 8000.0) {
            sampleRateHz = rateHz
            appliedConfigHash = 0
            reset()
        }
    }

    fun reset() {
        biquads.forEach { it.reset() }
        env = 0f
        reverbBufL.fill(0f)
        reverbBufR.fill(0f)
        cfLpL = 0f
        cfLpR = 0f
        djLpL = 0f
        djLpR = 0f
    }

    private fun ensureBiquads(cfg: DspConfig) {
        val hash = cfg.hashCode()
        if (hash == appliedConfigHash) return
        appliedConfigHash = hash

        val allBands = buildList {
            if (cfg.eqEnabled) {
                val freqs = DspConfig.frequenciesForBandCount(cfg.eqBandCount)
                freqs.forEachIndexed { i, f ->
                    val g = cfg.eqGainsDb.getOrElse(i) { 0f }.toDouble()
                    if (abs(g) > 0.05) {
                        val q = when (cfg.eqBandCount) { 31 -> 4.3; 15 -> 2.1; else -> 1.41 }
                        add(AudioMath.EqBand(AudioMath.FilterType.PEAKING, f, g, q))
                    }
                }
            }
            if (cfg.parametricEnabled) {
                cfg.parametricBands.filter { abs(it.gainDb) > 0.05 }.forEach(this::add)
            }
            if (cfg.shelvesEnabled) {
                if (abs(cfg.bassDb) > 0.05f) add(AudioMath.EqBand(AudioMath.FilterType.LOW_SHELF, 95.0, cfg.bassDb.toDouble(), 0.71))
                if (abs(cfg.trebleDb) > 0.05f) add(AudioMath.EqBand(AudioMath.FilterType.HIGH_SHELF, 8500.0, cfg.trebleDb.toDouble(), 0.71))
            }
        }
        biquads = allBands.map { b ->
            BiquadState().apply { c = AudioMath.designBiquad(b, sampleRateHz) }
        }
    }

    fun processStereoInPlace(interleaved: FloatArray, frameCount: Int, cfg: DspConfig) {
        if (cfg.globalBypass || cfg.abCompareOriginal || SonoraDspRuntime.bitPerfectBypassActive) {
            return
        }
        ensureBiquads(cfg)
        val preamp = AudioMath.dbToLinear(cfg.preampDb)
        val thresholdLin = AudioMath.dbToLinear(cfg.compressorThresholdDb)
        val ratio = cfg.compressorRatio.coerceAtLeast(1.0f)

        val balL = if (cfg.balance > 0f) (1f - cfg.balance) else 1f
        val balR = if (cfg.balance < 0f) (1f + cfg.balance) else 1f
        val cf = cfg.crossfeedAmount.coerceIn(0f, 1f)
        val revMix = cfg.reverbMix.coerceIn(0f, 0.6f)

        for (f in 0 until frameCount) {
            val i = f * 2
            var l = interleaved[i] * preamp
            var r = interleaved[i + 1] * preamp

            // Cascaded RBJ biquad filters
            if (biquads.isNotEmpty()) {
                var ld = l.toDouble()
                var rd = r.toDouble()
                for (bq in biquads) {
                    ld = bq.processL(ld)
                    rd = bq.processR(rd)
                }
                l = ld.toFloat()
                r = rd.toFloat()
            }

            // Spatial matrix
            if (cfg.spatialEnabled) {
                if (cfg.channelSwap) {
                    val tmp = l; l = r; r = tmp
                }
                if (cfg.mono) {
                    val m = 0.5f * (l + r)
                    l = m; r = m
                } else if (abs(cfg.stereoWidth - 1f) > 0.01f) {
                    val mid = 0.5f * (l + r)
                    val side = 0.5f * (l - r) * cfg.stereoWidth
                    l = mid + side
                    r = mid - side
                }
                if (cf > 0.01f) {
                    cfLpL += 0.14f * (l - cfLpL)
                    cfLpR += 0.14f * (r - cfLpR)
                    val nl = l * (1f - cf * 0.25f) + cfLpR * (cf * 0.35f)
                    val nr = r * (1f - cf * 0.25f) + cfLpL * (cf * 0.35f)
                    l = nl; r = nr
                }
                l *= balL
                r *= balR
            }

            // Lightweight Schroeder-style feedback comb reverb
            if (cfg.reverbEnabled && revMix > 0.01f) {
                val dl = reverbBufL[revIdxL]
                val dr = reverbBufR[revIdxR]
                reverbBufL[revIdxL] = l + dl * 0.52f
                reverbBufR[revIdxR] = r + dr * 0.54f
                revIdxL = (revIdxL + 1) % reverbBufL.size
                revIdxR = (revIdxR + 1) % reverbBufR.size
                l = l * (1f - revMix) + dl * revMix
                r = r * (1f - revMix) + dr * revMix
            }

            // Dynamics compressor + soft limiter
            if (cfg.dynamicsEnabled) {
                val peak = maxOf(abs(l), abs(r))
                env = if (peak > env) env + 0.25f * (peak - env) else env + 0.002f * (peak - env)
                if (env > thresholdLin) {
                    val excessDb = AudioMath.linearToDb(env) - cfg.compressorThresholdDb
                    val gainRedDb = excessDb * (1f - 1f / ratio)
                    val g = AudioMath.dbToLinear(-gainRedDb)
                    l *= g; r *= g
                }
                l = AudioMath.softLimit(l, cfg.limiterThreshold)
                r = AudioMath.softLimit(r, cfg.limiterThreshold)
            }

            // Optional TPDF dither when reducing bit depth
            if (cfg.ditherEnabled) {
                l += AudioMath.tpdfDitherSample(cfg.ditherBits)
                r += AudioMath.tpdfDitherSample(cfg.ditherBits)
            }

            interleaved[i] = l.coerceIn(-1f, 1f)
            interleaved[i + 1] = r.coerceIn(-1f, 1f)
        }
    }

    /**
     * Smooth one-pole low-pass sweep for DJ-style filter fade transitions.
     * [amount] in 0..1 sweeps cutoff logarithmically from ~18 kHz down to ~300 Hz.
     * Strictly bypassed when [SonoraDspRuntime.bitPerfectBypassActive] is true.
     */
    fun applyTransitionFilterInPlace(interleaved: FloatArray, frameCount: Int, amount: Float) {
        if (amount <= 0.01f || SonoraDspRuntime.bitPerfectBypassActive) return
        val x = amount.coerceIn(0f, 1f)
        val cutoffHz = 18000.0 * (300.0 / 18000.0).pow(x.toDouble())
        val alpha = (1.0 - kotlin.math.exp(-2.0 * PI * cutoffHz / sampleRateHz.coerceAtLeast(8000.0))).toFloat().coerceIn(0.01f, 1f)
        for (f in 0 until frameCount) {
            val i = f * 2
            val l = interleaved[i]
            val r = interleaved[i + 1]
            djLpL += alpha * (l - djLpL)
            djLpR += alpha * (r - djLpR)
            // Soft cross-mix with dry signal at tiny amounts to eliminate zipper clicks
            val mix = (x * 4f).coerceIn(0f, 1f)
            interleaved[i] = (l * (1f - mix) + djLpL * mix).coerceIn(-1f, 1f)
            interleaved[i + 1] = (r * (1f - mix) + djLpR * mix).coerceIn(-1f, 1f)
        }
    }

    companion object {
        /** Computes crossfade gain pair (outGain, inGain) for normalized t in 0..1. */
        fun crossfadeGains(t: Float, curve: String): Pair<Float, Float> {
            val x = t.coerceIn(0f, 1f)
            return when (curve) {
                "linear" -> (1f - x) to x
                "exp" -> ((1f - x) * (1f - x)) to (x * x)
                else -> cos(x * PI * 0.5).toFloat() to sin(x * PI * 0.5).toFloat()
            }
        }

        /** Computes RMS loudness estimate (dBFS proxy) for a PCM buffer. */
        fun estimateRmsDb(samples: FloatArray): Float {
            if (samples.isEmpty()) return -140f
            var sumSq = 0.0
            for (s in samples) sumSq += s.toDouble() * s.toDouble()
            val rms = sqrt(sumSq / samples.size).toFloat()
            return AudioMath.linearToDb(rms)
        }
    }
}
