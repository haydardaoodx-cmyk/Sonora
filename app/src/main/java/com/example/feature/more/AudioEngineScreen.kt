package com.example.feature.more

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.audio.AudioMath
import com.example.core.audio.HardwareAudioCapabilities
import com.example.core.audio.UsbBitPerfectStatus
import com.example.core.audio.dsp.DspConfig
import com.example.core.audio.dsp.SonoraDspRuntime
import com.example.core.library.data.prefs.AudioPreferences
import com.example.core.library.data.db.EqPresetEntity
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AudioEngineScreen(
    audioPreferences: AudioPreferences,
    dspConfig: DspConfig,
    presets: List<EqPresetEntity>,
    capabilities: HardwareAudioCapabilities?,
    onUpdateDsp: ((DspConfig) -> DspConfig) -> Unit,
    onSavePreset: (name: String, assignType: String, assignKey: String) -> Unit,
    onApplyPreset: (EqPresetEntity) -> Unit,
    onDeletePreset: (Long) -> Unit,
    onImportAutoEq: (String, String) -> Unit,
    onSetGapless: (Boolean) -> Unit,
    onSetCrossfadeMs: (Int) -> Unit,
    onSetCrossfadeCurve: (String) -> Unit,
    onSetReplayGainMode: (String) -> Unit,
    onSetResamplerQuality: (String) -> Unit,
    onSetUsbBitPerfect: (Boolean) -> Unit,
    onSetPlaybackParams: (Float, Float, Boolean) -> Unit,
    onResetAudio: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    usbBitPerfectStatus: UsbBitPerfectStatus? = null,
    onUpdateAudioPreferences: ((AudioPreferences) -> AudioPreferences) -> Unit = {}
) {
    BackHandler { onBack() }
    val bpActive = usbBitPerfectStatus?.confirmedActive == true || SonoraDspRuntime.bitPerfectBypassActive

    DisposableEffect(Unit) {
        SonoraDspRuntime.visualizerActive = true
        onDispose { SonoraDspRuntime.visualizerActive = false }
    }
    val spectrum by SonoraDspRuntime.spectrum.collectAsStateWithLifecycle()

    var showAutoEqDialog by remember { mutableStateOf(false) }
    var autoEqText by remember { mutableStateOf("") }
    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var presetAssignType by remember { mutableStateOf("none") }
    var presetAssignKey by remember { mutableStateOf("") }

    val responseBands = remember(dspConfig) {
        buildList {
            if (dspConfig.eqEnabled) {
                val freqs = DspConfig.frequenciesForBandCount(dspConfig.eqBandCount)
                freqs.forEachIndexed { idx, f ->
                    val g = dspConfig.eqGainsDb.getOrElse(idx) { 0f }.toDouble()
                    if (abs(g) > 0.05) add(AudioMath.EqBand(AudioMath.FilterType.PEAKING, f, g, if (dspConfig.eqBandCount == 31) 4.3 else 1.41))
                }
            }
            if (dspConfig.parametricEnabled) addAll(dspConfig.parametricBands)
            if (dspConfig.shelvesEnabled) {
                if (abs(dspConfig.bassDb) > 0.05f) add(AudioMath.EqBand(AudioMath.FilterType.LOW_SHELF, 95.0, dspConfig.bassDb.toDouble(), 0.71))
                if (abs(dspConfig.trebleDb) > 0.05f) add(AudioMath.EqBand(AudioMath.FilterType.HIGH_SHELF, 8500.0, dspConfig.trebleDb.toDouble(), 0.71))
            }
        }
    }

    val curvePoints = remember(responseBands) {
        List(48) { idx ->
            val f = 20.0 * 1000.0.pow(idx / 47.0)
            AudioMath.compositeResponseDb(responseBands, f, 48000.0).toFloat()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.audio_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("audio_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    FilterChip(
                        selected = dspConfig.abCompareOriginal,
                        onClick = { onUpdateDsp { it.copy(abCompareOriginal = !it.abCompareOriginal) } },
                        leadingIcon = { Icon(Icons.Rounded.CompareArrows, null) },
                        label = { Text(if (dspConfig.abCompareOriginal) "A: Orig" else "B: DSP") }
                    )
                    IconButton(onClick = onResetAudio, modifier = Modifier.testTag("audio_reset_button")) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset audio")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Honest live Signal Path card
            item {
                val activeStages = if (SonoraDspRuntime.bitPerfectBypassActive) {
                    listOf("USB Direct Bit-Perfect (DSP Bypassed)")
                } else dspConfig.activeStageLabels()
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Signal Path", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Source → Media3 Decoder → ${SonoraDspRuntime.lastSampleRateHz} Hz / ${SonoraDspRuntime.lastChannelCount}ch → " +
                                (if (activeStages.isEmpty()) "32-bit Float Pass-through" else activeStages.joinToString(" → ")) +
                                " → ${capabilities?.outputDevices?.firstOrNull()?.name ?: "AudioTrack"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            "Note: Real Media3 32-bit float RBJ biquad DSP runs in-process. When USB Bit-Perfect is confirmed active on Android 14+, EQ, preamp, ReplayGain, crossfade, and software volume are bypassed.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (bpActive) {
                            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = MaterialTheme.shapes.small) {
                                Text(
                                    usbBitPerfectStatus?.explanation ?: "Confirmed USB bit-perfect active — DSP controls are locked and bypassed.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Live EQ Response Curve + FFT Spectrum overlay
            item {
                val accent = MaterialTheme.colorScheme.primary
                val grid = MaterialTheme.colorScheme.outlineVariant
                Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Canvas(Modifier.fillMaxWidth().height(150.dp).padding(16.dp)) {
                        val w = size.width
                        val h = size.height
                        val midY = h / 2f
                        drawLine(grid, Offset(0f, midY), Offset(w, midY), strokeWidth = 1f)
                        // Spectrum bars behind curve
                        val barW = w / spectrum.size.coerceAtLeast(1)
                        spectrum.forEachIndexed { idx, mag ->
                            val bh = (mag * h * 0.7f).coerceAtLeast(2f)
                            drawRect(
                                color = accent.copy(alpha = 0.16f),
                                topLeft = Offset(idx * barW, h - bh),
                                size = androidx.compose.ui.geometry.Size(barW - 2f, bh)
                            )
                        }
                        // RBJ response curve
                        val path = Path()
                        curvePoints.forEachIndexed { idx, db ->
                            val x = idx * (w / (curvePoints.size - 1))
                            val y = midY - (db.coerceIn(-15f, 15f) / 15f) * (h * 0.44f)
                            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(path, accent, style = Stroke(width = 4f, cap = StrokeCap.Round))
                    }
                }
            }

            // Presets & AutoEq
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(onClick = { showSavePresetDialog = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Save, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save Preset")
                    }
                    OutlinedButton(onClick = { showAutoEqDialog = true }, modifier = Modifier.weight(1f)) {
                        Text("Import AutoEq")
                    }
                }
            }
            if (presets.isNotEmpty()) {
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(presets, key = { it.id }) { p ->
                            AssistChip(
                                onClick = { onApplyPreset(p) },
                                label = { Text(if (p.assignType != "none") "${p.name} (${p.assignType})" else p.name) },
                                trailingIcon = {
                                    IconButton(onClick = { onDeletePreset(p.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preset")
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // Preamp & Global Bypass
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Master DSP & Preamp", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Switch(checked = !dspConfig.globalBypass && !bpActive, enabled = !bpActive, onCheckedChange = { on -> onUpdateDsp { it.copy(globalBypass = !on) } })
                        }
                        Text("Preamp: ${"%+.1f".format(dspConfig.preampDb)} dB" + if (bpActive) " (bypassed)" else "", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = dspConfig.preampDb,
                            enabled = !bpActive,
                            onValueChange = { v -> onUpdateDsp { it.copy(preampDb = v) } },
                            valueRange = -12f..12f
                        )
                    }
                }
            }

            // Graphic EQ (10 / 15 / 31 bands)
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Graphic EQ", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Switch(checked = dspConfig.eqEnabled && !bpActive, enabled = !bpActive, onCheckedChange = { on -> onUpdateDsp { it.copy(eqEnabled = on) } })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(10, 15, 31).forEach { count ->
                                FilterChip(
                                    selected = dspConfig.eqBandCount == count,
                                    onClick = { onUpdateDsp { it.copy(eqBandCount = count, eqGainsDb = List(count) { 0f }) } },
                                    label = { Text("$count-band") }
                                )
                            }
                        }
                        val freqs = DspConfig.frequenciesForBandCount(dspConfig.eqBandCount)
                        freqs.forEachIndexed { idx, freq ->
                            val gain = dspConfig.eqGainsDb.getOrElse(idx) { 0f }
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    if (freq >= 1000) "${"%.1f".format(freq / 1000)}k" else "${freq.toInt()}",
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.width(42.dp)
                                )
                                Slider(
                                    value = gain,
                                    onValueChange = { v ->
                                        onUpdateDsp { cfg ->
                                            val list = cfg.eqGainsDb.toMutableList()
                                            if (idx in list.indices) list[idx] = v
                                            cfg.copy(eqGainsDb = list)
                                        }
                                    },
                                    valueRange = -12f..12f,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("%+.1f".format(gain), style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(42.dp))
                            }
                        }
                    }
                }
            }

            // Tone Shelves, Spatial, Reverb, Dynamics, Dither
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Bass & Treble Shelves", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Switch(checked = dspConfig.shelvesEnabled, onCheckedChange = { on -> onUpdateDsp { it.copy(shelvesEnabled = on) } })
                        }
                        Text("Bass Shelf: ${"%+.1f".format(dspConfig.bassDb)} dB", style = MaterialTheme.typography.labelSmall)
                        Slider(dspConfig.bassDb, { v -> onUpdateDsp { it.copy(bassDb = v) } }, valueRange = -10f..10f)
                        Text("Treble Shelf: ${"%+.1f".format(dspConfig.trebleDb)} dB", style = MaterialTheme.typography.labelSmall)
                        Slider(dspConfig.trebleDb, { v -> onUpdateDsp { it.copy(trebleDb = v) } }, valueRange = -10f..10f)
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Spatial, Crossfeed & Balance", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Switch(checked = dspConfig.spatialEnabled, onCheckedChange = { on -> onUpdateDsp { it.copy(spatialEnabled = on) } })
                        }
                        Text("Stereo Width: ${"%.2f".format(dspConfig.stereoWidth)}", style = MaterialTheme.typography.labelSmall)
                        Slider(dspConfig.stereoWidth, { v -> onUpdateDsp { it.copy(stereoWidth = v) } }, valueRange = 0f..2f)
                        Text("Crossfeed: ${(dspConfig.crossfeedAmount * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(dspConfig.crossfeedAmount, { v -> onUpdateDsp { it.copy(crossfeedAmount = v) } }, valueRange = 0f..1f)
                        Text("Balance: ${"%+.2f".format(dspConfig.balance)}", style = MaterialTheme.typography.labelSmall)
                        Slider(dspConfig.balance, { v -> onUpdateDsp { it.copy(balance = v) } }, valueRange = -1f..1f)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(dspConfig.mono, { onUpdateDsp { it.copy(mono = !it.mono) } }, label = { Text("Mono") })
                            FilterChip(dspConfig.channelSwap, { onUpdateDsp { it.copy(channelSwap = !it.channelSwap) } }, label = { Text("Swap L/R") })
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Algorithmic Reverb", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Switch(checked = dspConfig.reverbEnabled, onCheckedChange = { on -> onUpdateDsp { it.copy(reverbEnabled = on) } })
                        }
                        Text("Mix: ${(dspConfig.reverbMix * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(dspConfig.reverbMix, { v -> onUpdateDsp { it.copy(reverbMix = v) } }, valueRange = 0f..0.5f)
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Compressor & Soft Limiter", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Switch(checked = dspConfig.dynamicsEnabled, onCheckedChange = { on -> onUpdateDsp { it.copy(dynamicsEnabled = on) } })
                        }
                        Text("Ratio: ${"%.1f".format(dspConfig.compressorRatio)}:1 · Threshold ${dspConfig.compressorThresholdDb.toInt()} dB", style = MaterialTheme.typography.labelSmall)
                        Slider(dspConfig.compressorThresholdDb, { v -> onUpdateDsp { it.copy(compressorThresholdDb = v) } }, valueRange = -36f..-3f)
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("TPDF Dither (16-bit)", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Switch(checked = dspConfig.ditherEnabled, onCheckedChange = { on -> onUpdateDsp { it.copy(ditherEnabled = on) } })
                        }
                    }
                }
            }

            // Speed & Pitch
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Speed & Pitch", style = MaterialTheme.typography.titleMedium)
                        Text("Speed: ${"%.2f".format(audioPreferences.speed)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = audioPreferences.speed,
                            onValueChange = { s -> onSetPlaybackParams(s, audioPreferences.pitchSemitones, audioPreferences.linkSpeedAndPitch) },
                            valueRange = 0.25f..4.0f
                        )
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Link Speed & Pitch", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            Switch(
                                checked = audioPreferences.linkSpeedAndPitch,
                                onCheckedChange = { link -> onSetPlaybackParams(audioPreferences.speed, audioPreferences.pitchSemitones, link) }
                            )
                        }
                        if (!audioPreferences.linkSpeedAndPitch) {
                            Text("Pitch Shift: ${"%+.1f".format(audioPreferences.pitchSemitones)} semitones", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = audioPreferences.pitchSemitones,
                                onValueChange = { p -> onSetPlaybackParams(audioPreferences.speed, p, false) },
                                valueRange = -12f..12f
                            )
                        }
                    }
                }
            }

            // Playback transitions, ReplayGain, USB Bit-Perfect
            item {
                val transitionsLocked = bpActive
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (transitionsLocked) "Audio Transitions (Bypassed in Bit-Perfect)" else "Audio Transitions",
                            style = MaterialTheme.typography.titleMedium
                        )
                        val modes = listOf(
                            "gapless" to "Gapless",
                            "crossfade" to "Crossfade",
                            "dj_filter" to "DJ Filter Fade",
                            "fade_only" to "Fade Only"
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            modes.forEach { (id, label) ->
                                FilterChip(
                                    selected = audioPreferences.transitionMode == id,
                                    enabled = !transitionsLocked,
                                    onClick = {
                                        onUpdateAudioPreferences { prefs ->
                                            when (id) {
                                                "gapless" -> prefs.copy(transitionMode = id, gaplessEnabled = true, crossfadeMs = 0)
                                                "crossfade", "dj_filter" -> prefs.copy(
                                                    transitionMode = id,
                                                    crossfadeMs = prefs.crossfadeMs.coerceAtLeast(3000)
                                                )
                                                else -> prefs.copy(transitionMode = id, fadeOnPlayPauseSeek = true)
                                            }
                                        }
                                        onSetGapless(id == "gapless")
                                    },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("audio_transition_$id")
                                )
                            }
                        }
                        if (audioPreferences.transitionMode == "crossfade" || audioPreferences.transitionMode == "dj_filter") {
                            val xfSec = (audioPreferences.crossfadeMs / 1000f).coerceIn(1f, 12f)
                            Text("Crossfade duration: ${"%.1f".format(xfSec)}s", style = MaterialTheme.typography.labelSmall)
                            Slider(
                                value = xfSec,
                                enabled = !transitionsLocked,
                                onValueChange = { s -> onSetCrossfadeMs((s * 1000f).toInt().coerceIn(1000, 12000)) },
                                valueRange = 1f..12f,
                                modifier = Modifier.testTag("audio_crossfade_slider")
                            )
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Fade on play, pause & seek", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Smooth volume ramp (${audioPreferences.fadeDurationMs} ms)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = audioPreferences.fadeOnPlayPauseSeek && !transitionsLocked,
                                enabled = !transitionsLocked,
                                onCheckedChange = { on -> onUpdateAudioPreferences { it.copy(fadeOnPlayPauseSeek = on) } },
                                modifier = Modifier.testTag("audio_fade_pps_switch")
                            )
                        }
                        Text("Fade duration: ${audioPreferences.fadeDurationMs} ms", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = audioPreferences.fadeDurationMs.toFloat(),
                            enabled = !transitionsLocked,
                            onValueChange = { ms -> onUpdateAudioPreferences { it.copy(fadeDurationMs = ms.toInt()) } },
                            valueRange = 100f..2000f,
                            modifier = Modifier.testTag("audio_fade_duration_slider")
                        )
                        Text("Fade & crossfade curve", style = MaterialTheme.typography.labelSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("equal_power", "linear", "exp").forEach { curve ->
                                FilterChip(
                                    selected = audioPreferences.crossfadeCurve == curve,
                                    enabled = !transitionsLocked,
                                    onClick = { onSetCrossfadeCurve(curve) },
                                    label = { Text(curve.replace("_", " ")) }
                                )
                            }
                        }
                        Text("Fade to sleep: ${audioPreferences.sleepFadeSec}s", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = audioPreferences.sleepFadeSec.toFloat(),
                            enabled = !transitionsLocked,
                            onValueChange = { s -> onUpdateAudioPreferences { it.copy(sleepFadeSec = s.toInt()) } },
                            valueRange = 5f..60f,
                            modifier = Modifier.testTag("audio_sleep_fade_slider")
                        )
                        HorizontalDivider()
                        Text("ReplayGain / Loudness Mode", style = MaterialTheme.typography.labelSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("off", "track", "album", "smart").forEach { mode ->
                                FilterChip(audioPreferences.replayGainMode == mode, { onSetReplayGainMode(mode) }, label = { Text(mode) })
                            }
                        }
                        Text("Resampler Quality", style = MaterialTheme.typography.labelSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("standard", "high", "ultra").forEach { q ->
                                FilterChip(audioPreferences.resamplerQuality == q, { onSetResamplerQuality(q) }, label = { Text(q) })
                            }
                        }
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("USB DAC Bit-Perfect (Android 14+)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    usbBitPerfectStatus?.explanation ?: when {
                                        capabilities?.supportsAndroid14MixerApi == true && capabilities.outputDevices.any { it.supportsUsbBitPerfectApi } ->
                                            "USB DAC supports bit-perfect mixer API. Enable to verify and bypass DSP."
                                        else -> "Not confirmed active (Android 14+ API 34 and compatible USB DAC required)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (bpActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = audioPreferences.usbBitPerfectEnabled, onCheckedChange = onSetUsbBitPerfect)
                        }
                    }
                }
            }
        }
    }

    if (showAutoEqDialog) {
        AlertDialog(
            onDismissRequest = { showAutoEqDialog = false },
            title = { Text("Import AutoEq Profile") },
            text = {
                OutlinedTextField(
                    value = autoEqText,
                    onValueChange = { autoEqText = it },
                    label = { Text("Paste ParametricEQ.txt contents") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (autoEqText.isNotBlank()) onImportAutoEq(autoEqText, "AutoEq Headphone")
                    autoEqText = ""
                    showAutoEqDialog = false
                }) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showAutoEqDialog = false }) { Text("Cancel") } }
        )
    }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            title = { Text("Save EQ / DSP Preset") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(presetName, { presetName = it }, label = { Text("Preset name") }, singleLine = true)
                    Text("Auto-assign (optional):", style = MaterialTheme.typography.labelSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("none", "device", "album", "artist", "genre").forEach { t ->
                            FilterChip(presetAssignType == t, { presetAssignType = t }, label = { Text(t) })
                        }
                    }
                    if (presetAssignType != "none") {
                        OutlinedTextField(presetAssignKey, { presetAssignKey = it }, label = { Text("Match key (e.g. Headphones, Jazz)") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (presetName.isNotBlank()) onSavePreset(presetName, presetAssignType, presetAssignKey)
                    presetName = ""; presetAssignKey = ""
                    showSavePresetDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSavePresetDialog = false }) { Text("Cancel") } }
        )
    }
}
