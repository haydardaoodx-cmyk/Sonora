package com.example.feature.more

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ColorSource
import com.example.core.designsystem.GestureAction
import com.example.core.designsystem.NowPlayingLayout
import com.example.core.designsystem.SeedPalette
import com.example.core.designsystem.SeekBarStyle
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.VisualizerMode

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ThemeStudioScreen(
    themeConfig: ThemeConfig,
    onUpdateTheme: ((ThemeConfig) -> ThemeConfig) -> Unit,
    onResetAppearance: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(themeConfig.toJson().toByteArray()) }
            }.onSuccess { statusMsg = "Theme exported as JSON" }
                .onFailure { statusMsg = "Export failed" }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                ThemeConfig.fromJson(raw)
            }.onSuccess { parsed ->
                if (parsed != null) {
                    onUpdateTheme { parsed }
                    statusMsg = "Imported theme preset"
                } else statusMsg = "Invalid theme JSON file"
            }.onFailure { statusMsg = "Import failed" }
        }
    }

    val customSwatches = listOf(0xFFFF9B66L, 0xFF9CC0FFL, 0xFF83D9A6L, 0xFFFFB1C4L, 0xFFF2C86BL, 0xFFC4C8DEL, 0xFFFF7A59L, 0xFF66D9E8L)
    val toggleableNpElements = listOf("quality" to "Quality badge", "queue_count" to "Queue position", "utility_row" to "Utility row", "visualizer" to "Visualizer")

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.theme_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("theme_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = onResetAppearance, modifier = Modifier.testTag("theme_reset_button")) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = "Reset theme")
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
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = { exportLauncher.launch("sonora_theme.json") }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Download, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                    OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Upload, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Import JSON")
                    }
                }
            }
            statusMsg?.let { msg -> item { Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) } }

            // Mode & Color Source
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Appearance Mode", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = themeConfig.themeMode == mode,
                                    onClick = { onUpdateTheme { it.copy(themeMode = mode) } },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                        HorizontalDivider()
                        Text("Color Source", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ColorSource.entries.forEach { src ->
                                FilterChip(
                                    selected = themeConfig.colorSource == src,
                                    onClick = { onUpdateTheme { it.copy(colorSource = src, useDynamicColor = src == ColorSource.SYSTEM) } },
                                    label = { Text(src.label) }
                                )
                            }
                        }
                        if (themeConfig.colorSource == ColorSource.PALETTE) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SeedPalette.entries.forEach { p ->
                                    FilterChip(
                                        selected = themeConfig.seedPalette == p,
                                        onClick = { onUpdateTheme { it.copy(seedPalette = p) } },
                                        leadingIcon = { Box(Modifier.size(12.dp).clip(CircleShape).background(p.primaryDark)) },
                                        label = { Text(p.displayName) }
                                    )
                                }
                            }
                        }
                        if (themeConfig.colorSource == ColorSource.CUSTOM) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                customSwatches.forEach { argb ->
                                    Box(
                                        Modifier.size(if (themeConfig.customSeedArgb == argb) 32.dp else 26.dp)
                                            .clip(CircleShape)
                                            .background(Color(argb))
                                            .clickable { onUpdateTheme { it.copy(customSeedArgb = argb) } }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Now Playing Layout, Seek Style, Visualizer & Element Editor
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Now Playing Layout", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            NowPlayingLayout.entries.forEach { layout ->
                                FilterChip(
                                    selected = themeConfig.nowPlayingLayout == layout,
                                    onClick = { onUpdateTheme { it.copy(nowPlayingLayout = layout) } },
                                    label = { Text(layout.label) }
                                )
                            }
                        }
                        Text("Seek Bar Style", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            SeekBarStyle.entries.forEach { st ->
                                FilterChip(
                                    selected = themeConfig.seekBarStyle == st,
                                    onClick = { onUpdateTheme { it.copy(seekBarStyle = st) } },
                                    label = { Text(st.label) }
                                )
                            }
                        }
                        Text("FFT Visualizer", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            VisualizerMode.entries.forEach { vm ->
                                FilterChip(
                                    selected = themeConfig.visualizerMode == vm,
                                    onClick = { onUpdateTheme { it.copy(visualizerMode = vm) } },
                                    label = { Text(vm.label) }
                                )
                            }
                        }
                        Text("Visualizer Sensitivity: ${"%.1f".format(themeConfig.visualizerSensitivity)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(themeConfig.visualizerSensitivity, { v -> onUpdateTheme { it.copy(visualizerSensitivity = v) } }, valueRange = 0.4f..2.0f)
                        HorizontalDivider()
                        Text("Layout Editor (Show / Hide)", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            toggleableNpElements.forEach { (key, label) ->
                                val visible = key !in themeConfig.hiddenNpElements
                                FilterChip(
                                    selected = visible,
                                    onClick = {
                                        onUpdateTheme { cfg ->
                                            val next = if (visible) cfg.hiddenNpElements + key else cfg.hiddenNpElements - key
                                            cfg.copy(hiddenNpElements = next)
                                        }
                                    },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                }
            }

            // Blur, Grain, Corners, Density, Motion & Haptics
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Blur & Glass", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Real RenderEffect blur active (auto-falls back in Battery Saver)."
                            else "Android < 12 detected: using clean translucent tonal fallback automatically.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text("Blur Radius: ${themeConfig.blurStrengthDp.toInt()} dp", style = MaterialTheme.typography.labelSmall)
                        Slider(themeConfig.blurStrengthDp, { v -> onUpdateTheme { it.copy(blurStrengthDp = v) } }, valueRange = 0f..32f)
                        Text("Tint Opacity: ${(themeConfig.blurTintAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(themeConfig.blurTintAlpha, { v -> onUpdateTheme { it.copy(blurTintAlpha = v) } }, valueRange = 0.3f..0.95f)
                        Text("Grain Texture: ${(themeConfig.blurGrain * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(themeConfig.blurGrain, { v -> onUpdateTheme { it.copy(blurGrain = v) } }, valueRange = 0f..0.25f)
                        HorizontalDivider()
                        Text("Corner Roundness: ${"%.2f".format(themeConfig.cornerScale)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(themeConfig.cornerScale, { v -> onUpdateTheme { it.copy(cornerScale = v) } }, valueRange = 0.4f..1.5f)
                        Text("Animation Speed: ${"%.2f".format(themeConfig.animationSpeed)}x", style = MaterialTheme.typography.labelSmall)
                        Slider(themeConfig.animationSpeed, { v -> onUpdateTheme { it.copy(animationSpeed = v) } }, valueRange = 0f..1.5f)
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Reduce Motion", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(themeConfig.reduceMotion, { on -> onUpdateTheme { it.copy(reduceMotion = on) } })
                        }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Tactile Haptics", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            Switch(themeConfig.hapticsEnabled, { on -> onUpdateTheme { it.copy(hapticsEnabled = on) } })
                        }
                    }
                }
            }

            // Remappable Gestures
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Now Playing Gestures", style = MaterialTheme.typography.titleMedium)
                        GestureRow("Swipe artwork sideways", themeConfig.gestureSwipeArt) { act -> onUpdateTheme { it.copy(gestureSwipeArt = act) } }
                        GestureRow("Swipe down", themeConfig.gestureSwipeDown) { act -> onUpdateTheme { it.copy(gestureSwipeDown = act) } }
                        GestureRow("Swipe up", themeConfig.gestureSwipeUp) { act -> onUpdateTheme { it.copy(gestureSwipeUp = act) } }
                        GestureRow("Double-tap sides", themeConfig.gestureDoubleTapSides) { act -> onUpdateTheme { it.copy(gestureDoubleTapSides = act) } }
                        GestureRow("Long-press artwork", themeConfig.gestureLongPressArt) { act -> onUpdateTheme { it.copy(gestureLongPressArt = act) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun GestureRow(
    label: String,
    current: GestureAction,
    onSelect: (GestureAction) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Box {
            AssistChip(onClick = { open = true }, label = { Text(current.label) })
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                GestureAction.entries.forEach { action ->
                    DropdownMenuItem(text = { Text(action.label) }, onClick = { onSelect(action); open = false })
                }
            }
        }
    }
}
