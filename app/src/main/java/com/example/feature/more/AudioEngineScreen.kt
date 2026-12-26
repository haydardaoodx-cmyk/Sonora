package com.example.feature.more

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.audio.AudioMath
import com.example.core.audio.HardwareAudioCapabilities
import com.example.core.designsystem.SonoraMonoFont
import com.example.core.library.data.prefs.AudioPreferences
import com.example.core.ui.QualityBadge
import com.example.core.ui.StatTile
import kotlin.math.log10
import kotlin.math.pow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioEngineScreen(
    capabilities: HardwareAudioCapabilities?,
    audioPreferences: AudioPreferences,
    onBack: () -> Unit,
    onRefreshCapabilities: () -> Unit,
    onGaplessChange: (Boolean) -> Unit,
    onCrossfadeChange: (Int) -> Unit,
    onReplayGainModeChange: (String) -> Unit,
    onUsbBitPerfectChange: (Boolean) -> Unit,
    onReset: () -> Unit
) {
    BackHandler(onBack = onBack)

    // Interactive DSP math demo bands driving real RBJ biquad magnitude curve
    var lowGain by remember { mutableFloatStateOf(2.5f) }
    var midGain by remember { mutableFloatStateOf(-1.2f) }
    var highGain by remember { mutableFloatStateOf(3.0f) }

    val eqBands = remember(lowGain, midGain, highGain) {
        listOf(
            AudioMath.EqBand(AudioMath.FilterType.LOW_SHELF, freqHz = 95.0, gainDb = lowGain.toDouble(), q = 0.75),
            AudioMath.EqBand(AudioMath.FilterType.PEAKING, freqHz = 900.0, gainDb = midGain.toDouble(), q = 1.2),
            AudioMath.EqBand(AudioMath.FilterType.HIGH_SHELF, freqHz = 8500.0, gainDb = highGain.toDouble(), q = 0.8)
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.audio_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("audio_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back_cd))
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshCapabilities) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh hardware info")
                    }
                    TextButton(onClick = onReset) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null)
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Text(stringResource(R.string.audio_hw_title), style = MaterialTheme.typography.titleMedium)
                }
                if (capabilities != null) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile(
                                "${capabilities.nativeSampleRateHz / 1000.0} kHz",
                                stringResource(R.string.audio_sample_rate),
                                Modifier.weight(1f)
                            )
                            StatTile(
                                "${capabilities.framesPerBuffer}",
                                stringResource(R.string.audio_frames),
                                Modifier.weight(1f)
                            )
                        }
                    }
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    stringResource(R.string.audio_usb_bitperfect),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                QualityBadge(
                                    label = if (capabilities.supportsAndroid14MixerApi) "Available (API 34+)" else "OS < Android 14",
                                    highlight = capabilities.supportsAndroid14MixerApi
                                )
                            }
                        }
                    }

                    // Connected Output Devices
                    item {
                        Text(stringResource(R.string.audio_devices), style = MaterialTheme.typography.titleSmall)
                    }
                    items(capabilities.outputDevices, key = { it.id }) { dev ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(dev.name, style = MaterialTheme.typography.titleSmall)
                                    QualityBadge(dev.typeLabel, highlight = dev.supportsUsbBitPerfectApi)
                                }
                                Text(
                                    text = if (dev.sampleRatesHz.isEmpty()) "Mixer-managed sample rate"
                                    else "Supported: ${dev.sampleRatesHz.joinToString { "${it / 1000.0}k" }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Real RBJ Biquad EQ Frequency Response Curve Preview
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.extraLarge,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(stringResource(R.string.audio_eq_preview), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.audio_eq_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            BiquadCurveCanvas(
                                bands = eqBands,
                                lineColor = MaterialTheme.colorScheme.primary,
                                gridColor = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("20 Hz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("1 kHz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("20 kHz", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            BandSlider("Low Shelf (95 Hz)", lowGain) { lowGain = it }
                            BandSlider("Mid Peak (900 Hz)", midGain) { midGain = it }
                            BandSlider("High Shelf (8.5 kHz)", highGain) { highGain = it }
                        }
                    }
                }

                // Phase 2/5 saved audio engine preferences
                item {
                    ToggleRowCard(
                        title = stringResource(R.string.audio_gapless),
                        description = "Seamless track transitions with zero added silence.",
                        checked = audioPreferences.gaplessEnabled,
                        onCheckedChange = onGaplessChange,
                        testTag = "audio_gapless_toggle"
                    )
                }
                item {
                    SliderRowCard(
                        title = stringResource(R.string.audio_crossfade),
                        valueLabel = "${audioPreferences.crossfadeMs / 1000f}s",
                        value = audioPreferences.crossfadeMs.toFloat(),
                        range = 0f..15000f,
                        onValueChange = { onCrossfadeChange((it.toInt() / 500) * 500) }
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.audio_replaygain), style = MaterialTheme.typography.titleSmall)
                        val modes = listOf("off", "track", "album", "smart")
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            modes.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = audioPreferences.replayGainMode == mode,
                                    onClick = { onReplayGainModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, modes.size)
                                ) {
                                    Text(mode.replaceFirstChar { it.uppercase() }, maxLines = 1)
                                }
                            }
                        }
                    }
                }
                item {
                    ToggleRowCard(
                        title = stringResource(R.string.audio_usb_bitperfect),
                        description = "When enabled on Android 14+ USB DACs, bypasses all DSP honestly.",
                        checked = audioPreferences.usbBitPerfectEnabled,
                        onCheckedChange = onUsbBitPerfectChange,
                        testTag = "audio_bitperfect_toggle"
                    )
                }
            }
        }
    }
}

@Composable
private fun BandSlider(label: String, valueDb: Float, onChange: (Float) -> Unit) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(
                String.format("%+.1f dB", valueDb),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = SonoraMonoFont),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(value = valueDb, onValueChange = onChange, valueRange = -12f..12f)
    }
}

@Composable
private fun BiquadCurveCanvas(
    bands: List<AudioMath.EqBand>,
    lineColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val midY = h / 2f
        val maxDb = 14.0

        // Horizontal grid lines (-12, 0, +12 dB)
        listOf(-12.0, -6.0, 0.0, 6.0, 12.0).forEach { db ->
            val y = (midY - (db / maxDb) * (h * 0.44f)).toFloat()
            drawLine(
                color = if (db == 0.0) gridColor else gridColor.copy(alpha = 0.4f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = if (db == 0.0) 1.5f else 1f
            )
        }

        // Compute log-frequency curve from 20 Hz to 20,000 Hz
        val steps = 96
        val logMin = log10(20.0)
        val logMax = log10(20000.0)
        val curvePath = Path()
        val fillPath = Path()

        for (i in 0..steps) {
            val frac = i.toFloat() / steps
            val freq = 10.0.pow(logMin + frac * (logMax - logMin))
            val db = AudioMath.compositeResponseDb(bands, freq, 48000.0).coerceIn(-maxDb, maxDb)
            val x = frac * w
            val y = (midY - (db / maxDb) * (h * 0.44f)).toFloat()
            if (i == 0) {
                curvePath.moveTo(x, y)
                fillPath.moveTo(x, midY)
                fillPath.lineTo(x, y)
            } else {
                curvePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo(w, midY)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                listOf(lineColor.copy(alpha = 0.25f), Color.Transparent)
            )
        )
        drawPath(
            path = curvePath,
            color = lineColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round)
        )
    }
}
