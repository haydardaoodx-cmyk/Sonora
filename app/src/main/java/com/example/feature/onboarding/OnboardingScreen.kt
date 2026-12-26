package com.example.feature.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.SeedPalette
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.ThemeMode
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.ui.AudioPermissions
import com.example.core.ui.VinylSonicEmblem

@Composable
fun OnboardingScreen(
    settings: SonoraSettings,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSeedPalette: (SeedPalette) -> Unit,
    onSetMinDurationSeconds: (Int) -> Unit,
    onComplete: (triggerInitialScan: Boolean) -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var audioGranted by remember { mutableStateOf(AudioPermissions.hasAudioPermission(context)) }
    var notifGranted by remember { mutableStateOf(AudioPermissions.hasNotificationPermission(context)) }

    BackHandler(enabled = step > 0) { step -= 1 }

    val audioPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        audioGranted = granted
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
    }

    val motion = SonoraTheme.tokens.motion

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surface,
                        MaterialTheme.colorScheme.surfaceContainerLow
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            // Top bar with step dots + Skip
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(3) { idx ->
                        val active = idx == step
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (active) 28.dp else 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }
                TextButton(
                    onClick = { onComplete(audioGranted) },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text(stringResource(R.string.onboard_skip))
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (fadeIn(motion.expressiveSpring()) + slideInHorizontally { if (targetState > initialState) it / 4 else -it / 4 }) togetherWith
                        (fadeOut(motion.expressiveSpring()) + slideOutHorizontally { if (targetState > initialState) -it / 4 else it / 4 })
                },
                label = "onboarding_step",
                modifier = Modifier.weight(1f)
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    when (currentStep) {
                        0 -> WelcomeStep()
                        1 -> PermissionStep(
                            audioGranted = audioGranted,
                            notifGranted = notifGranted,
                            onRequestAudio = {
                                audioPermLauncher.launch(AudioPermissions.audioPermission)
                            },
                            onRequestNotif = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            }
                        )
                        else -> SetupStep(
                            settings = settings,
                            onSelectThemeMode = onSelectThemeMode,
                            onSelectSeedPalette = onSelectSeedPalette,
                            onSetMinDurationSeconds = onSetMinDurationSeconds
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Primary bottom button
            Button(
                onClick = {
                    if (step < 2) step++ else onComplete(audioGranted)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag(if (step < 2) "onboarding_next_button" else "onboarding_finish_button"),
                shape = MaterialTheme.shapes.large
            ) {
                Text(
                    text = if (step < 2) stringResource(R.string.onboard_next)
                    else stringResource(R.string.onboard_finish),
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            VinylSonicEmblem(size = 132.dp)
        }
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.onboard_welcome_title),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.onboard_welcome_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        PrincipleCard(Icons.Rounded.Speed, stringResource(R.string.onboard_principle_1))
        PrincipleCard(Icons.Rounded.Shield, stringResource(R.string.onboard_principle_2))
        PrincipleCard(Icons.Rounded.Tune, stringResource(R.string.onboard_principle_3))
    }
}

@Composable
private fun PrincipleCard(icon: ImageVector, text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun PermissionStep(
    audioGranted: Boolean,
    notifGranted: Boolean,
    onRequestAudio: () -> Unit,
    onRequestNotif: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            text = stringResource(R.string.onboard_perm_title),
            style = MaterialTheme.typography.displaySmall
        )
        Text(
            text = stringResource(R.string.onboard_perm_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (audioGranted) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        stringResource(R.string.onboard_perm_granted),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        } else {
            FilledTonalButton(
                onClick = onRequestAudio,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("grant_audio_permission_button")
            ) {
                Text(stringResource(R.string.onboard_perm_grant))
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsNone,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = stringResource(R.string.onboard_perm_notif_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!notifGranted) {
                        TextButton(
                            onClick = onRequestNotif,
                            modifier = Modifier.testTag("grant_notif_permission_button")
                        ) {
                            Text(stringResource(R.string.onboard_perm_notif_grant))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SetupStep(
    settings: SonoraSettings,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectSeedPalette: (SeedPalette) -> Unit,
    onSetMinDurationSeconds: (Int) -> Unit
) {
    val isDark = SonoraTheme.tokens.isDark
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(MaterialTheme.shapes.large)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        }
        Text(
            text = stringResource(R.string.onboard_setup_title),
            style = MaterialTheme.typography.displaySmall
        )
        Text(
            text = stringResource(R.string.onboard_setup_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Text(
            text = stringResource(R.string.theme_mode),
            style = MaterialTheme.typography.titleSmall
        )
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { idx, mode ->
                SegmentedButton(
                    selected = settings.themeConfig.themeMode == mode,
                    onClick = { onSelectThemeMode(mode) },
                    shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                    modifier = Modifier.testTag("onboard_theme_${mode.id}")
                ) {
                    Text(
                        text = when (mode) {
                            ThemeMode.SYSTEM -> stringResource(R.string.theme_mode_system)
                            ThemeMode.LIGHT -> stringResource(R.string.theme_mode_light)
                            ThemeMode.DARK -> stringResource(R.string.theme_mode_dark)
                            ThemeMode.AMOLED -> stringResource(R.string.theme_mode_amoled)
                            ThemeMode.SCHEDULED -> "Auto"
                        },
                        maxLines = 1
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.theme_seed),
            style = MaterialTheme.typography.titleSmall
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(SeedPalette.entries) { palette ->
                val swatch = if (isDark) palette.primaryDark else palette.primaryLight
                val selected = settings.themeConfig.seedPalette == palette
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .then(
                            if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            else Modifier
                        )
                        .clickable { onSelectSeedPalette(palette) }
                        .testTag("onboard_palette_${palette.id}")
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.scanner_min_duration),
                        style = MaterialTheme.typography.titleSmall
                    )
                    Text(
                        text = "${settings.scanSettings.minDurationSeconds}s",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = settings.scanSettings.minDurationSeconds.toFloat(),
                    onValueChange = { onSetMinDurationSeconds(it.toInt()) },
                    valueRange = 0f..60f
                )
            }
        }
    }
}
