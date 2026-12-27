package com.example.feature.more

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.BackgroundStyleId
import com.example.core.designsystem.ElementShapeConfig
import com.example.core.designsystem.FontPresetId
import com.example.core.designsystem.GlassConfig
import com.example.core.designsystem.GlassStyle
import com.example.core.designsystem.GlassSurface
import com.example.core.designsystem.NowPlayingDesignId
import com.example.core.designsystem.ShapeChoice
import com.example.core.designsystem.ShapePresetId
import com.example.core.designsystem.SonoraAnimatedBackground
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.designsystem.TrackTransitionId
import com.example.core.designsystem.VibrantPaletteChoice
import com.example.core.designsystem.glassFallbackExplanation
import com.example.core.designsystem.segmentedCardShape
import com.example.core.designsystem.sonoraArabicFallbackFont
import com.example.core.designsystem.sonoraPreviewBodyFont
import com.example.core.designsystem.sonoraPreviewDisplayFont
import com.example.core.library.tags.MultiValueConfig

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassStudioSheet(
    current: GlassConfig,
    onUpdate: (GlassConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val apiLevel = SonoraTheme.tokens.apiLevel
    val fallbackNote = glassFallbackExplanation(current.style, apiLevel)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Glass & blur", style = MaterialTheme.typography.headlineSmall)

            // Live preview over vibrant backdrop
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(124.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.tertiary,
                                MaterialTheme.colorScheme.secondary
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                GlassSurface(
                    shape = RoundedCornerShape(24.dp),
                    config = current,
                    tintColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.fillMaxWidth(0.86f).height(72.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(Modifier.size(40.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                        Column(Modifier.weight(1f)) {
                            Text(current.style.label, style = MaterialTheme.typography.titleSmall)
                            Text("Live glass preview · 1dp light edge", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            if (fallbackNote != null) {
                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                    Text(fallbackNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp))
                }
            }

            GlassStyle.entries.forEachIndexed { idx, style ->
                val selected = current.style == style
                Surface(
                    shape = segmentedCardShape(idx, GlassStyle.entries.size, 20.dp, 6.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { onUpdate(current.copy(style = style)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(style.label, style = MaterialTheme.typography.titleSmall)
                            Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (current.style != GlassStyle.SOLID_TONAL) {
                Text("Blur radius: ${current.radiusDp.toInt()} dp", style = MaterialTheme.typography.labelLarge)
                Slider(current.radiusDp, { onUpdate(current.copy(radiusDp = it)) }, valueRange = 4f..40f)
                Text("Tint opacity: ${(current.tintAlpha * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(current.tintAlpha, { onUpdate(current.copy(tintAlpha = it)) }, valueRange = 0.12f..0.95f)
            }
            if (current.style.supportsNoise) {
                Text("Grain / noise: ${(current.noiseAmount * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(current.noiseAmount, { onUpdate(current.copy(noiseAmount = it)) }, valueRange = 0f..0.22f)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ColorsAndMotionStudioSheet(
    config: ThemeConfig,
    onUpdate: ((ThemeConfig) -> ThemeConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Colors, backgrounds & transitions", style = MaterialTheme.typography.headlineSmall)

            Text("Theme mode", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = config.themeMode == mode,
                        onClick = { onUpdate { it.copy(themeMode = mode) } },
                        shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                        label = { Text(mode.label) }
                    )
                }
            }

            Text("Color palette energy", style = MaterialTheme.typography.titleSmall)
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                VibrantPaletteChoice.entries.forEachIndexed { idx, choice ->
                    SegmentedButton(
                        selected = config.paletteChoice == choice,
                        onClick = { onUpdate { it.copy(paletteChoice = choice) } },
                        shape = SegmentedButtonDefaults.itemShape(idx, VibrantPaletteChoice.entries.size),
                        label = { Text(choice.label) }
                    )
                }
            }

            // Live background preview
            Text("Now Playing background", style = MaterialTheme.typography.titleSmall)
            Box(
                modifier = Modifier.fillMaxWidth().height(110.dp).clip(RoundedCornerShape(24.dp))
            ) {
                SonoraAnimatedBackground(
                    style = config.backgroundStyle,
                    intensity = config.backgroundIntensity,
                    speed = config.backgroundSpeed,
                    active = true
                )
                Box(modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                    Text(config.backgroundStyle.label, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BackgroundStyleId.entries.forEach { bg ->
                    FilterChip(
                        selected = config.backgroundStyle == bg,
                        onClick = { onUpdate { it.copy(backgroundStyle = bg) } },
                        label = { Text(bg.label) }
                    )
                }
            }
            Text("Intensity: ${(config.backgroundIntensity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
            Slider(config.backgroundIntensity, { v -> onUpdate { it.copy(backgroundIntensity = v) } }, valueRange = 0f..1f)
            Text("Speed: ${String.format("%.2f", config.backgroundSpeed)}×", style = MaterialTheme.typography.labelLarge)
            Slider(config.backgroundSpeed, { v -> onUpdate { it.copy(backgroundSpeed = v) } }, valueRange = 0.2f..2f)

            Text("Track transition", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                TrackTransitionId.entries.forEach { tr ->
                    FilterChip(
                        selected = config.trackTransition == tr,
                        onClick = { onUpdate { it.copy(trackTransition = tr) } },
                        label = { Text(tr.label) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontsStudioSheet(
    current: FontPresetId,
    onSelect: (FontPresetId) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Typography (10 collections)", style = MaterialTheme.typography.headlineSmall)
            Text("Cairo is bundled automatically for Arabic script.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            FontPresetId.entries.forEachIndexed { idx, preset ->
                val selected = preset == current
                val disp = remember(preset) { sonoraPreviewDisplayFont(preset) }
                val body = remember(preset) { sonoraPreviewBodyFont(preset) }
                val ar = remember { sonoraArabicFallbackFont(600) }
                Surface(
                    shape = segmentedCardShape(idx, FontPresetId.entries.size, 22.dp, 8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { onSelect(preset) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(preset.label, style = MaterialTheme.typography.titleLarge.copy(fontFamily = disp))
                            Text("${preset.displayLabel} · ${preset.bodyLabel} · 03:45", style = MaterialTheme.typography.bodySmall.copy(fontFamily = body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("موسيقى · Sonora", style = MaterialTheme.typography.bodySmall.copy(fontFamily = ar), color = MaterialTheme.colorScheme.primary)
                        }
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShapesStudioSheet(
    current: ElementShapeConfig,
    onUpdate: (ElementShapeConfig) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val resolved = current.resolved()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Element shapes", style = MaterialTheme.typography.headlineSmall)

            // Live preview strip
            Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                    ShapePreviewBadge("List", resolved.listArt)
                    ShapePreviewBadge("NP Art", resolved.nowPlayingArt)
                    ShapePreviewBadge("Play", resolved.playButton, icon = Icons.Rounded.PlayArrow)
                    ShapePreviewBadge("Mini", resolved.miniPlayerArt)
                    ShapePreviewBadge("Search", resolved.searchButton, icon = Icons.Rounded.Search)
                }
            }

            Text("Presets", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ShapePresetId.entries.forEach { preset ->
                    FilterChip(
                        selected = current.preset == preset,
                        onClick = { onUpdate(current.copy(preset = preset).resolved()) },
                        label = { Text(preset.label) }
                    )
                }
            }

            if (current.preset == ShapePresetId.CUSTOM) {
                ShapeTargetPicker("List artwork", resolved.listArt) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, listArt = it)) }
                ShapeTargetPicker("Grid artwork", resolved.gridArt) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, gridArt = it)) }
                ShapeTargetPicker("Now Playing art", resolved.nowPlayingArt) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, nowPlayingArt = it)) }
                ShapeTargetPicker("Play button", resolved.playButton) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, playButton = it)) }
                ShapeTargetPicker("Skip buttons", resolved.skipButtons) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, skipButtons = it)) }
                ShapeTargetPicker("Mini player art", resolved.miniPlayerArt) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, miniPlayerArt = it)) }
                ShapeTargetPicker("Search button", resolved.searchButton) { onUpdate(resolved.copy(preset = ShapePresetId.CUSTOM, searchButton = it)) }
            }
        }
    }
}

@Composable
private fun ShapePreviewBadge(label: String, choice: ShapeChoice, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    val shape = remember(choice) { SonoraExpressiveShapes.shapeFor(choice) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier.size(46.dp).clip(shape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            if (icon != null) Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(22.dp))
            else Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
        }
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun ShapeTargetPicker(title: String, selected: ShapeChoice, onPick: (ShapeChoice) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("$title · ${selected.label}", style = MaterialTheme.typography.labelLarge)
        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShapeChoice.entries.forEach { choice ->
                val shape = remember(choice) { SonoraExpressiveShapes.shapeFor(choice) }
                val isSel = choice == selected
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(shape)
                        .background(if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                        .border(if (isSel) 2.dp else 0.dp, if (isSel) MaterialTheme.colorScheme.onPrimary else Color.Transparent, shape)
                        .clickable { onPick(choice) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSel) Icon(Icons.Rounded.Check, contentDescription = choice.label, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingDesignsSheet(
    current: NowPlayingDesignId,
    onSelect: (NowPlayingDesignId) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Now Playing designs (10)", style = MaterialTheme.typography.headlineSmall)
            NowPlayingDesignId.entries.forEachIndexed { idx, design ->
                val selected = design == current
                Surface(
                    shape = segmentedCardShape(idx, NowPlayingDesignId.entries.size, 22.dp, 8.dp),
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                    onClick = { onSelect(design) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiaryContainer
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("${idx + 1}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onTertiaryContainer)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(design.label, style = MaterialTheme.typography.titleMedium)
                            Text(design.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (selected) Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MultiValueSplittingSheet(
    config: MultiValueConfig,
    onUpdate: (MultiValueConfig) -> Unit,
    onRescan: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newSep by remember { mutableStateOf("") }
    var newExc by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Multi-value splitting", style = MaterialTheme.typography.headlineSmall)
                Switch(checked = config.enabled, onCheckedChange = { onUpdate(config.copy(enabled = it)) })
            }
            Text("Splits artists & genres safely while ignoring dots inside initials (e.g. R.E.M., J. D., Dr.).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text("Separators", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                config.separators.forEach { sep ->
                    InputChip(
                        selected = true,
                        onClick = { onUpdate(config.copy(separators = config.separators - sep)) },
                        label = { Text(if (sep == " and ") "and" else sep) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp)) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newSep, onValueChange = { newSep = it }, placeholder = { Text("Custom separator") }, singleLine = true, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = {
                    if (newSep.isNotEmpty() && newSep !in config.separators) {
                        onUpdate(config.copy(separators = config.separators + newSep))
                        newSep = ""
                    }
                }) { Icon(Icons.Rounded.Add, contentDescription = "Add separator") }
            }

            Text("Exceptions (never split)", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                config.exceptions.forEach { exc ->
                    InputChip(
                        selected = false,
                        onClick = { onUpdate(config.copy(exceptions = config.exceptions - exc)) },
                        label = { Text(exc) },
                        trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp)) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(value = newExc, onValueChange = { newExc = it }, placeholder = { Text("Band name e.g. Simon & Garfunkel") }, singleLine = true, modifier = Modifier.weight(1f))
                FilledTonalButton(onClick = {
                    val trimmed = newExc.trim()
                    if (trimmed.isNotEmpty() && trimmed !in config.exceptions) {
                        onUpdate(config.copy(exceptions = config.exceptions + trimmed))
                        newExc = ""
                    }
                }) { Icon(Icons.Rounded.Add, contentDescription = "Add exception") }
            }

            Button(onClick = { onRescan(); onDismiss() }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Rescan library to apply")
            }
        }
    }
}
