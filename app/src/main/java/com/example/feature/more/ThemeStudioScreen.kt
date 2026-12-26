package com.example.feature.more

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.SeedPalette
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import com.example.core.ui.QualityBadge
import com.example.core.ui.VinylSonicEmblem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeStudioScreen(
    config: ThemeConfig,
    onBack: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onSeedPaletteChange: (SeedPalette) -> Unit,
    onCornerScaleChange: (Float) -> Unit,
    onBlurStrengthChange: (Float) -> Unit,
    onAnimationSpeedChange: (Float) -> Unit,
    onReduceMotionChange: (Boolean) -> Unit,
    onHapticsChange: (Boolean) -> Unit,
    onReset: () -> Unit
) {
    BackHandler(onBack = onBack)
    val isDark = SonoraTheme.tokens.isDark

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.theme_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("theme_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back_cd))
                    }
                },
                actions = {
                    TextButton(onClick = onReset, modifier = Modifier.testTag("theme_reset_button")) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.settings_reset_section))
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
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live Preview card
                item {
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        )
                                    )
                                )
                                .padding(18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            VinylSonicEmblem(size = 64.dp)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    stringResource(R.string.theme_preview_label).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    stringResource(R.string.theme_preview_track),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                QualityBadge(label = stringResource(R.string.theme_preview_artist), highlight = true)
                            }
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }

                // Color mode
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.theme_mode), style = MaterialTheme.typography.titleSmall)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = config.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                    modifier = Modifier.testTag("theme_mode_${mode.id}")
                                ) {
                                    Text(
                                        when (mode) {
                                            ThemeMode.SYSTEM -> stringResource(R.string.theme_mode_system)
                                            ThemeMode.LIGHT -> stringResource(R.string.theme_mode_light)
                                            ThemeMode.DARK -> stringResource(R.string.theme_mode_dark)
                                            ThemeMode.AMOLED -> stringResource(R.string.theme_mode_amoled)
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // Dynamic color (Android 12+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    item {
                        ToggleRowCard(
                            title = stringResource(R.string.theme_dynamic),
                            description = stringResource(R.string.theme_dynamic_desc),
                            checked = config.useDynamicColor,
                            onCheckedChange = onDynamicColorChange,
                            testTag = "theme_dynamic_toggle"
                        )
                    }
                }

                // Seed palette
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(stringResource(R.string.theme_seed), style = MaterialTheme.typography.titleSmall)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(SeedPalette.entries) { palette ->
                                val swatch = if (isDark) palette.primaryDark else palette.primaryLight
                                val selected = config.seedPalette == palette && !config.useDynamicColor
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(swatch)
                                            .then(
                                                if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                else Modifier
                                            )
                                            .clickable {
                                                onDynamicColorChange(false)
                                                onSeedPaletteChange(palette)
                                            }
                                            .testTag("theme_palette_${palette.id}")
                                    )
                                    Text(
                                        palette.displayName.substringBefore(' '),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Corner radius
                item {
                    SliderRowCard(
                        title = stringResource(R.string.theme_corner),
                        valueLabel = "${(config.cornerScale * 100).toInt()}%",
                        value = config.cornerScale,
                        range = 0.5f..1.4f,
                        onValueChange = onCornerScaleChange
                    )
                }

                // Blur strength
                item {
                    SliderRowCard(
                        title = stringResource(R.string.theme_blur),
                        description = stringResource(R.string.theme_blur_desc),
                        valueLabel = "${config.blurStrengthDp.toInt()} dp",
                        value = config.blurStrengthDp,
                        range = 0f..32f,
                        onValueChange = onBlurStrengthChange
                    )
                }

                // Animation speed
                item {
                    SliderRowCard(
                        title = stringResource(R.string.theme_anim_speed),
                        valueLabel = String.format("%.1fx", config.animationSpeed),
                        value = config.animationSpeed,
                        range = 0f..1.5f,
                        onValueChange = onAnimationSpeedChange
                    )
                }

                // Reduce motion & Haptics
                item {
                    ToggleRowCard(
                        title = stringResource(R.string.theme_reduce_motion),
                        description = "Uses snappy non-bouncy transitions across the app.",
                        checked = config.reduceMotion,
                        onCheckedChange = onReduceMotionChange,
                        testTag = "theme_reduce_motion_toggle"
                    )
                }
                item {
                    ToggleRowCard(
                        title = stringResource(R.string.theme_haptics),
                        description = "Subtle tactile confirmation for seeking and controls.",
                        checked = config.hapticsEnabled,
                        onCheckedChange = onHapticsChange,
                        testTag = "theme_haptics_toggle"
                    )
                }
            }
        }
    }
}

@Composable
internal fun ToggleRowCard(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String = ""
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier
            )
        }
    }
}

@Composable
internal fun SliderRowCard(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    description: String? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    valueLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            description?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            Slider(value = value, onValueChange = onValueChange, valueRange = range)
        }
    }
}
