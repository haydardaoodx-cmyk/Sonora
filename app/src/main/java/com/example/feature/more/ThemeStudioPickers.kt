package com.example.feature.more

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.FontPreset
import com.example.core.designsystem.MorphingPlayPauseButton
import com.example.core.designsystem.SeedPalette
import com.example.core.designsystem.SonoraColorEngine
import com.example.core.designsystem.SonoraShapeId
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.expressivePress
import com.example.core.designsystem.resolveFontPair

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ThemeLivePreviewCard(
    config: ThemeConfig,
    modifier: Modifier = Modifier
) {
    var playing by remember { mutableStateOf(true) }
    val artShape = remember(config.shapeTargets.albumArt, config.cornerScale) {
        SonoraShapes.shapeFor(config.shapeTargets.albumArt, config.cornerScale)
    }
    val badgeShape = remember(config.shapeTargets.badges, config.cornerScale) {
        SonoraShapes.shapeFor(config.shapeTargets.badges, config.cornerScale)
    }
    val contrastPrimary = SonoraColorEngine.contrastRatio(
        MaterialTheme.colorScheme.onPrimary,
        MaterialTheme.colorScheme.primary
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.surfaceContainer,
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(artShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Album,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "Sonora Live",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${config.fontPreset.label} · ${config.paletteStyle.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = badgeShape) {
                                Text(
                                    "Contrast ${"%.1f".format(contrastPrimary)}:1",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                            Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = badgeShape) {
                                Text(
                                    config.intensity.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    MorphingPlayPauseButton(
                        isPlaying = playing,
                        size = 52.dp,
                        iconSize = 28.dp,
                        baseShape = config.shapeTargets.playButton,
                        onClick = { playing = !playing }
                    )
                }

                LinearWavyProgressIndicator(
                    progress = { 0.62f },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    amplitude = { if (playing && !config.reduceMotion) 1f else 0f },
                    modifier = Modifier.fillMaxWidth()
                )

                // Color role swatch strip showing primary, secondary, tertiary & containers
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ColorDotBar("Pri", MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, Modifier.weight(1f))
                    ColorDotBar("Sec", MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.onSecondary, Modifier.weight(1f))
                    ColorDotBar("Ter", MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onTertiary, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ColorDotBar(label: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Surface(color = bg, shape = RoundedCornerShape(12.dp), modifier = modifier.height(28.dp)) {
        Box(contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PalettePresetGrid(
    selected: SeedPalette,
    isDark: Boolean,
    onSelect: (SeedPalette) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        SeedPalette.entries.forEach { palette ->
            val isSelected = palette == selected
            val swatch = if (isDark) palette.primaryDark else palette.primaryLight
            val interaction = remember { MutableInteractionSource() }
            Surface(
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .expressivePress(interaction) { onSelect(palette) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .then(
                                if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.onPrimaryContainer, CircleShape)
                                else Modifier
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = SonoraColorEngine.bestOnColor(swatch, Color.Black, Color.White),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Text(
                        text = palette.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun FontPresetPicker(
    selected: FontPreset,
    weightOffset: Int,
    width: Float,
    roundness: Float,
    onSelect: (FontPreset) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(FontPreset.entries, key = { it.id }) { preset ->
            val isSelected = preset == selected
            val pair = remember(preset, weightOffset, width, roundness) {
                resolveFontPair(preset, weightOffset, if (preset == selected) width else preset.defaultDisplayWidth, roundness)
            }
            val interaction = remember { MutableInteractionSource() }
            Surface(
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier
                    .width(196.dp)
                    .expressivePress(interaction) { onSelect(preset) }
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Aa صوت",
                        fontFamily = pair.display,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        maxLines = 1
                    )
                    Text(
                        text = preset.label,
                        fontFamily = pair.body,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = preset.pairDescription,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShapeTargetRowPicker(
    targetLabel: String,
    current: SonoraShapeId,
    onSelect: (SonoraShapeId) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val previewShape = remember(current) { SonoraShapes.shapeFor(current) }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { expanded = !expanded }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(previewShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Column(Modifier.weight(1f)) {
                    Text(targetLabel, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text(current.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Rounded.ExpandMore, contentDescription = "Choose $targetLabel shape")
            }
        }

        if (expanded) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
            ) {
                SonoraShapeId.entries.forEach { shapeId ->
                    val isSel = shapeId == current
                    val sh = remember(shapeId) { SonoraShapes.shapeFor(shapeId) }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .width(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSel) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .clickable {
                                onSelect(shapeId)
                                expanded = false
                            }
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(sh)
                                .background(
                                    if (isSel) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.secondaryContainer
                                )
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            shapeId.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = if (isSel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
