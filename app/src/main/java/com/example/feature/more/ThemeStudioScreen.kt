package com.example.feature.more

import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.core.designsystem.ExpressiveConnectedButtonGroup
import com.example.core.designsystem.ExpressiveIntensity
import com.example.core.designsystem.ExpressiveTonalChip
import com.example.core.designsystem.GestureAction
import com.example.core.designsystem.NowPlayingLayout
import com.example.core.designsystem.PaletteStyle
import com.example.core.designsystem.SeekBarStyle
import com.example.core.designsystem.SonoraTheme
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
    val isDark = SonoraTheme.tokens.isDark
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

    val customSwatches = listOf(
        0xFFFF5A36L, 0xFF2D6BFFL, 0xFF00C27AL, 0xFFFF2E7EL,
        0xFF9D2BFFL, 0xFFFFA800L, 0xFF00B8D4L, 0xFF8BE000L
    )
    val toggleableNpElements = listOf(
        "quality" to "Quality badge",
        "queue_count" to "Queue position",
        "utility_row" to "Utility row",
        "visualizer" to "Visualizer"
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.headlineSmall) },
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
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Live interactive preview
            item { ThemeLivePreviewCard(config = themeConfig) }

            // JSON Export / Import
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    FilledTonalButton(
                        onClick = { exportLauncher.launch("sonora_theme.json") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Download, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Export JSON")
                    }
                    FilledTonalButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Upload, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import JSON")
                    }
                }
            }
            statusMsg?.let { msg ->
                item { Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
            }

            // 1. Color & Contrast Studio
            item {
                StudioSectionCard("Color & Contrast") {
                    Text("Appearance Mode", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            ExpressiveTonalChip(
                                label = mode.label,
                                selected = themeConfig.themeMode == mode,
                                onClick = { onUpdateTheme { it.copy(themeMode = mode) } }
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Color Source", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ColorSource.entries.forEach { src ->
                            ExpressiveTonalChip(
                                label = src.label,
                                selected = themeConfig.colorSource == src,
                                onClick = {
                                    onUpdateTheme {
                                        it.copy(colorSource = src, useDynamicColor = src == ColorSource.SYSTEM)
                                    }
                                }
                            )
                        }
                    }

                    Text("Palette Style", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaletteStyle.entries.forEach { st ->
                            ExpressiveTonalChip(
                                label = st.label,
                                selected = themeConfig.paletteStyle == st,
                                selectedContainerColor = MaterialTheme.colorScheme.secondary,
                                selectedContentColor = MaterialTheme.colorScheme.onSecondary,
                                onClick = { onUpdateTheme { it.copy(paletteStyle = st) } }
                            )
                        }
                    }

                    if (themeConfig.colorSource == ColorSource.PALETTE || themeConfig.colorSource == ColorSource.ALBUM_ART) {
                        Text("20 Bold Presets", style = MaterialTheme.typography.titleSmall)
                        PalettePresetGrid(
                            selected = themeConfig.seedPalette,
                            isDark = isDark,
                            onSelect = { p -> onUpdateTheme { it.copy(seedPalette = p, colorSource = ColorSource.PALETTE) } }
                        )
                    }

                    if (themeConfig.colorSource == ColorSource.CUSTOM) {
                        Text("Custom Seed Color", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            customSwatches.forEach { argb ->
                                val sel = themeConfig.customSeedArgb == argb
                                Box(
                                    Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(if (sel) 36.dp else 30.dp)
                                        .clip(CircleShape)
                                        .background(Color(argb))
                                        .then(
                                            if (sel) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                            else Modifier
                                        )
                                        .clickable { onUpdateTheme { it.copy(customSeedArgb = argb) } }
                                )
                            }
                        }
                    }

                    Text("Contrast Level: ${(themeConfig.contrastLevel * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = themeConfig.contrastLevel,
                        onValueChange = { v -> onUpdateTheme { it.copy(contrastLevel = v) } },
                        valueRange = 0f..1f
                    )
                }
            }

            // 2. Typography Studio (10 Bundled Presets + Variable Axes)
            item {
                StudioSectionCard("Fonts (10 Bundled Presets)") {
                    FontPresetPicker(
                        selected = themeConfig.fontPreset,
                        weightOffset = themeConfig.fontWeightOffset,
                        width = themeConfig.fontWidth,
                        roundness = themeConfig.fontRoundness,
                        onSelect = { preset ->
                            onUpdateTheme {
                                it.copy(fontPreset = preset, fontWidth = preset.defaultDisplayWidth)
                            }
                        }
                    )
                    Text("Size Scale: ${"%.2f".format(themeConfig.fontScale)}x", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = themeConfig.fontScale,
                        onValueChange = { v -> onUpdateTheme { it.copy(fontScale = v) } },
                        valueRange = 0.85f..1.30f
                    )
                    Text("Weight Offset: ${if (themeConfig.fontWeightOffset >= 0) "+" else ""}${themeConfig.fontWeightOffset}", style = MaterialTheme.typography.labelSmall)
                    Slider(
                        value = themeConfig.fontWeightOffset.toFloat(),
                        onValueChange = { v -> onUpdateTheme { it.copy(fontWeightOffset = v.toInt()) } },
                        valueRange = -200f..300f
                    )
                    if (themeConfig.fontPreset.supportsWidth) {
                        Text("Variable Width: ${themeConfig.fontWidth.toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = themeConfig.fontWidth,
                            onValueChange = { v -> onUpdateTheme { it.copy(fontWidth = v) } },
                            valueRange = 75f..125f
                        )
                    }
                    if (themeConfig.fontPreset.supportsRoundness) {
                        Text("Variable Roundness: ${themeConfig.fontRoundness.toInt()}", style = MaterialTheme.typography.labelSmall)
                        Slider(
                            value = themeConfig.fontRoundness,
                            onValueChange = { v -> onUpdateTheme { it.copy(fontRoundness = v) } },
                            valueRange = 0f..100f
                        )
                    }
                    Text(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) "Display + Body + Arabic companion fonts bundled offline."
                        else "Android 7 detected: static weight fallback active.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3. Expressive Shapes Studio (35 MaterialShapes + custom Star across 9 targets)
            item {
                val st = themeConfig.shapeTargets
                StudioSectionCard("Expressive Shapes (36)") {
                    ShapeTargetRowPicker("Global Shape Preset (Apply All)", st.globalPreset) { preset ->
                        onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.applyGlobal(preset)) }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Random shape per song", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(st.randomPerSong, { on -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(randomPerSong = on)) } })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Slow rotation while playing", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(st.rotateWhilePlaying, { on -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(rotateWhilePlaying = on)) } })
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    ShapeTargetRowPicker("Album Art", st.albumArt) { s -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(albumArt = s)) } }
                    ShapeTargetRowPicker("Artist Images", st.artistImage) { s -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(artistImage = s)) } }
                    ShapeTargetRowPicker("Play Button", st.playButton) { s -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(playButton = s)) } }
                    ShapeTargetRowPicker("Player Buttons", st.playerButtons) { s -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(playerButtons = s)) } }
                    ShapeTargetRowPicker("Mini Player Art", st.miniPlayerArt) { s -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(miniPlayerArt = s)) } }
                    ShapeTargetRowPicker("List Rows", st.listRows) { s -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(listRows = s)) } }
                    ShapeTargetRowPicker("Tabs", st.tabs) { s -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(tabs = s)) } }
                    ShapeTargetRowPicker("Badges", st.badges) { s -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(badges = s)) } }
                    ShapeTargetRowPicker("Cards", st.cards) { s -> onUpdateTheme { it.copy(shapeTargets = it.shapeTargets.copy(cards = s)) } }
                    Text("Corner Roundness Scale: ${"%.2f".format(themeConfig.cornerScale)}x", style = MaterialTheme.typography.labelSmall)
                    Slider(themeConfig.cornerScale, { v -> onUpdateTheme { it.copy(cornerScale = v) } }, valueRange = 0.4f..1.5f)
                }
            }

            // 4. Motion Studio (Calm / Expressive / Wild + Speed + Reduce Motion)
            item {
                StudioSectionCard("Motion & Haptics") {
                    Text("Expressive Intensity", style = MaterialTheme.typography.titleSmall)
                    ExpressiveConnectedButtonGroup(
                        options = ExpressiveIntensity.entries,
                        selectedOption = themeConfig.intensity,
                        labelFor = { it.label },
                        onSelect = { level -> onUpdateTheme { it.copy(intensity = level) } }
                    )
                    Text("Animation Speed: ${"%.2f".format(themeConfig.animationSpeed)}x", style = MaterialTheme.typography.labelSmall)
                    Slider(themeConfig.animationSpeed, { v -> onUpdateTheme { it.copy(animationSpeed = v) } }, valueRange = 0f..1.5f)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Reduce Motion", style = MaterialTheme.typography.bodyMedium)
                            Text("Always overrides intensity & spring bounce", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(themeConfig.reduceMotion, { on -> onUpdateTheme { it.copy(reduceMotion = on) } })
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Tactile Haptics", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Switch(themeConfig.hapticsEnabled, { on -> onUpdateTheme { it.copy(hapticsEnabled = on) } })
                    }
                }
            }

            // 4b. Stage B: Song Card Designer
            item {
                StudioSectionCard("Song Card Designer") {
                    SongCardDesignerSection(
                        config = themeConfig.songCardConfig,
                        onChange = { next -> onUpdateTheme { it.copy(songCardConfig = next) } }
                    )
                }
            }

            // 5. Now Playing Layout (12 Layouts), Seek Style, Visualizer & Element Editor
            item {
                StudioSectionCard("Now Playing (12 Layouts)") {
                    Text("Layout", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        NowPlayingLayout.entries.forEach { layout ->
                            ExpressiveTonalChip(
                                label = layout.label,
                                selected = themeConfig.nowPlayingLayout == layout,
                                onClick = { onUpdateTheme { it.copy(nowPlayingLayout = layout) } }
                            )
                        }
                    }
                    Text("Seek Bar Style", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SeekBarStyle.entries.forEach { st ->
                            ExpressiveTonalChip(
                                label = st.label,
                                selected = themeConfig.seekBarStyle == st,
                                onClick = { onUpdateTheme { it.copy(seekBarStyle = st) } }
                            )
                        }
                    }
                    Text("FFT Visualizer", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VisualizerMode.entries.forEach { vm ->
                            ExpressiveTonalChip(
                                label = vm.label,
                                selected = themeConfig.visualizerMode == vm,
                                onClick = { onUpdateTheme { it.copy(visualizerMode = vm) } }
                            )
                        }
                    }
                    Text("Visualizer Sensitivity: ${"%.1f".format(themeConfig.visualizerSensitivity)}x", style = MaterialTheme.typography.labelSmall)
                    Slider(themeConfig.visualizerSensitivity, { v -> onUpdateTheme { it.copy(visualizerSensitivity = v) } }, valueRange = 0.4f..2.0f)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Layout Editor (Show / Hide)", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        toggleableNpElements.forEach { (key, label) ->
                            val visible = key !in themeConfig.hiddenNpElements
                            ExpressiveTonalChip(
                                label = label,
                                selected = visible,
                                onClick = {
                                    onUpdateTheme { cfg ->
                                        val next = if (visible) cfg.hiddenNpElements + key else cfg.hiddenNpElements - key
                                        cfg.copy(hiddenNpElements = next)
                                    }
                                }
                            )
                        }
                    }
                }
            }

            // 6. Stage D: 14 Animated Backgrounds & 8 Blur / Glass Styles
            item {
                StudioSectionCard("Backgrounds (14) & Blur (8)") {
                    Text("Animated Background Layer", style = MaterialTheme.typography.titleSmall)
                    BackgroundLayerPicker(
                        selected = themeConfig.backgroundLayer,
                        blurStyle = themeConfig.blurStyle,
                        reduceMotion = themeConfig.reduceMotion,
                        animationSpeed = themeConfig.animationSpeed,
                        onSelect = { bg -> onUpdateTheme { it.copy(backgroundLayer = bg) } }
                    )
                    Text("Blur & Glass Style", style = MaterialTheme.typography.titleSmall)
                    BlurStylePicker(
                        selected = themeConfig.blurStyle,
                        onSelect = { bs -> onUpdateTheme { it.copy(blurStyle = bs) } }
                    )
                    Text(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "AGSL RuntimeShader + RenderEffect active (auto-falls back in Battery Saver)."
                        else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) "Real RenderEffect blur + Canvas shaders active."
                        else "Android < 12 detected: using clean translucent Canvas fallback automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text("Blur Radius: ${themeConfig.blurStrengthDp.toInt()} dp", style = MaterialTheme.typography.labelSmall)
                    Slider(themeConfig.blurStrengthDp, { v -> onUpdateTheme { it.copy(blurStrengthDp = v) } }, valueRange = 0f..32f)
                    Text("Tint Opacity: ${(themeConfig.blurTintAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(themeConfig.blurTintAlpha, { v -> onUpdateTheme { it.copy(blurTintAlpha = v) } }, valueRange = 0.3f..0.95f)
                    Text("Grain Texture: ${(themeConfig.blurGrain * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    Slider(themeConfig.blurGrain, { v -> onUpdateTheme { it.copy(blurGrain = v) } }, valueRange = 0f..0.25f)
                }
            }

            // 7. Remappable Gestures
            item {
                StudioSectionCard("Now Playing Gestures") {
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

@Composable
private fun StudioSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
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
            ExpressiveTonalChip(
                label = current.label,
                selected = false,
                onClick = { open = true }
            )
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                GestureAction.entries.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.label) },
                        onClick = {
                            onSelect(action)
                            open = false
                        }
                    )
                }
            }
        }
    }
}
