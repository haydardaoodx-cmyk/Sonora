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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.designsystem.SonoraTheme
import com.example.core.library.data.ScanStatus
import com.example.core.library.data.prefs.MusicSourceMode
import com.example.core.library.data.prefs.ScanSettings
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.scanner.DiscoveredFolder
import com.example.core.ui.AudioPermissions
import com.example.feature.more.MusicFolderExplorerSheet

@Composable
fun OnboardingScreen(
    settings: SonoraSettings,
    discoveredFolders: List<DiscoveredFolder>,
    isDiscoveringFolders: Boolean,
    scanStatus: ScanStatus,
    onRefreshFolders: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onSetSelectedFolders: (Set<String>) -> Unit = {},
    onSetHideRecordings: (Boolean) -> Unit,
    onSetHideShortClips: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onFinish: () -> Unit,
    onSetMusicSourceMode: (MusicSourceMode) -> Unit = {}
) {
    val context = LocalContext.current
    val motion = SonoraTheme.tokens.motion
    var step by remember { mutableIntStateOf(0) } // 0 = Music source, 1 = Permissions, 2 = Choose folders, 3 = Scanning
    var audioGranted by remember { mutableStateOf(AudioPermissions.hasAudioPermission(context)) }
    var visualGranted by remember { mutableStateOf(AudioPermissions.hasVisualMediaPermission(context)) }
    var allFilesGranted by remember { mutableStateOf(AudioPermissions.hasAllFilesPermission()) }
    var notifGranted by remember { mutableStateOf(AudioPermissions.hasNotificationPermission(context)) }
    var scanStarted by remember { mutableStateOf(false) }
    var showExplorer by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                audioGranted = AudioPermissions.hasAudioPermission(context)
                visualGranted = AudioPermissions.hasVisualMediaPermission(context)
                allFilesGranted = AudioPermissions.hasAllFilesPermission()
                notifGranted = AudioPermissions.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val audioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        audioGranted = granted || AudioPermissions.hasAudioPermission(context)
        visualGranted = AudioPermissions.hasVisualMediaPermission(context)
        if (audioGranted) onRefreshFolders()
    }

    val visualLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        visualGranted = AudioPermissions.hasVisualMediaPermission(context)
        audioGranted = AudioPermissions.hasAudioPermission(context)
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted || AudioPermissions.hasNotificationPermission(context)
    }

    LaunchedEffect(step, audioGranted, allFilesGranted) {
        if (step == 2 && (audioGranted || allFilesGranted) && discoveredFolders.isEmpty()) {
            onRefreshFolders()
        }
    }

    BackHandler(enabled = step > 0 && !scanStarted) {
        step = when {
            step == 3 && settings.scanSettings.musicSourceMode == MusicSourceMode.ALL_DEVICE_MUSIC -> 1
            else -> (step - 1).coerceAtLeast(0)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 24.dp)
            ) {
                // Top row: 48dp back button + 4 equal progress segments (4dp high, 6dp gaps)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        if (step > 0 && !scanStarted) {
                            IconButton(
                                onClick = {
                                    step = when {
                                        step == 3 && settings.scanSettings.musicSourceMode == MusicSourceMode.ALL_DEVICE_MUSIC -> 1
                                        else -> (step - 1).coerceAtLeast(0)
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("onboarding_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(4) { idx ->
                            Surface(
                                shape = CircleShape,
                                color = if (idx <= step) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(4.dp)
                            ) {}
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        if (targetState > initialState) {
                            (slideInHorizontally(motion.snappySpring()) { it / 3 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 4 } + fadeOut())
                        } else {
                            (slideInHorizontally(motion.snappySpring()) { -it / 3 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it / 4 } + fadeOut())
                        }
                    },
                    modifier = Modifier.weight(1f),
                    label = "onboarding_step"
                ) { currentStep ->
                    when (currentStep) {
                        0 -> MusicSourceStep(
                            selectedMode = settings.scanSettings.musicSourceMode,
                            onSelectMode = onSetMusicSourceMode,
                            onContinue = { step = 1 }
                        )
                        1 -> PermissionsStep(
                            audioGranted = audioGranted,
                            visualGranted = visualGranted,
                            allFilesGranted = allFilesGranted,
                            notifGranted = notifGranted,
                            onRequestAudio = { audioLauncher.launch(AudioPermissions.audioPermission) },
                            onRequestVisual = { visualLauncher.launch(AudioPermissions.visualMediaPermissions) },
                            onRequestAllFiles = { AudioPermissions.openAllFilesAccessSettings(context) },
                            onRequestNotif = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onContinue = {
                                onRefreshFolders()
                                if (settings.scanSettings.musicSourceMode == MusicSourceMode.SELECTED_FOLDERS) {
                                    step = 2
                                } else {
                                    scanStarted = true
                                    step = 3
                                    onStartScan()
                                }
                            }
                        )
                        2 -> ChooseFoldersStep(
                            scanSettings = settings.scanSettings,
                            discoveredFolders = discoveredFolders,
                            isDiscovering = isDiscoveringFolders,
                            onRefresh = onRefreshFolders,
                            onToggleFolder = onToggleFolder,
                            onSetSelectedFolders = onSetSelectedFolders,
                            onSetHideRecordings = onSetHideRecordings,
                            onSetHideShortClips = onSetHideShortClips,
                            onOpenExplorer = { showExplorer = true },
                            onStartScan = {
                                scanStarted = true
                                step = 3
                                onStartScan()
                            }
                        )
                        else -> ScanProgressStep(
                            scanStatus = scanStatus,
                            onFinish = onFinish
                        )
                    }
                }
            }
        }

        if (showExplorer) {
            MusicFolderExplorerSheet(
                selectedFolders = settings.scanSettings.selectedFolders,
                isInclusiveMode = true,
                onToggleFolder = onToggleFolder,
                onApplyAndScan = {
                    showExplorer = false
                    onRefreshFolders()
                },
                onDismiss = {
                    showExplorer = false
                    onRefreshFolders()
                }
            )
        }
    }
}

@Composable
private fun OnboardingHeader(
    title: String,
    subtitle: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineLarge.copy(
                fontSize = 32.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.ExtraBold
            ),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 16.sp,
                lineHeight = 22.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun OnboardingPrimaryButton(
    text: String,
    enabled: Boolean = true,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 16.dp)
    ) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag(testTag)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
        }
    }
}

@Composable
private fun MusicSourceStep(
    selectedMode: MusicSourceMode,
    onSelectMode: (MusicSourceMode) -> Unit,
    onContinue: () -> Unit
) {
    val isAll = selectedMode == MusicSourceMode.ALL_DEVICE_MUSIC
    val isSelected = selectedMode == MusicSourceMode.SELECTED_FOLDERS

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OnboardingHeader(
                title = "Music source",
                subtitle = "What should Sonora play?"
            )
            Spacer(modifier = Modifier.height(12.dp))

            SourceChoiceCard(
                icon = Icons.Rounded.LibraryMusic,
                title = "Scan all device music",
                subtitle = "Every audio file on this phone",
                selected = isAll,
                onClick = { onSelectMode(MusicSourceMode.ALL_DEVICE_MUSIC) },
                testTag = "onboarding_mode_all_device"
            )

            SourceChoiceCard(
                icon = Icons.Rounded.FolderOpen,
                title = "Select folders",
                subtitle = "Only the folders you pick",
                selected = isSelected,
                onClick = { onSelectMode(MusicSourceMode.SELECTED_FOLDERS) },
                testTag = "onboarding_mode_selected_folders"
            )

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_folders_tip_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lightbulb,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Tip: Select folders is better and faster.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

        OnboardingPrimaryButton(
            text = "Continue",
            testTag = "onboarding_source_continue",
            onClick = onContinue
        )
    }
}

@Composable
private fun SourceChoiceCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer
        else MaterialTheme.colorScheme.surfaceContainer,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = if (selected) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = if (selected) "Selected" else "Not selected",
                tint = if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PermissionsStep(
    audioGranted: Boolean,
    visualGranted: Boolean,
    allFilesGranted: Boolean,
    notifGranted: Boolean,
    onRequestAudio: () -> Unit,
    onRequestVisual: () -> Unit,
    onRequestAllFiles: () -> Unit,
    onRequestNotif: () -> Unit,
    onContinue: () -> Unit
) {
    val allRequiredGranted = audioGranted && visualGranted && allFilesGranted
    val grantedGreen = if (MaterialTheme.colorScheme.background.luminance() > 0.5f) {
        Color(0xFF2E7D32)
    } else {
        Color(0xFF66BB6A)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OnboardingHeader(
                title = "Permissions",
                subtitle = "Sonora needs these to work."
            )
            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    PermissionRow(
                        icon = Icons.Rounded.AudioFile,
                        title = "Music and audio",
                        reason = "Play songs stored on your phone",
                        granted = audioGranted,
                        grantedTint = grantedGreen,
                        buttonTag = "onboarding_grant_audio",
                        onAllow = onRequestAudio
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    PermissionRow(
                        icon = Icons.Rounded.PhotoLibrary,
                        title = "Photos and videos",
                        reason = "Album art",
                        granted = visualGranted,
                        grantedTint = grantedGreen,
                        buttonTag = "onboarding_grant_visual",
                        onAllow = onRequestVisual
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    PermissionRow(
                        icon = Icons.Rounded.FolderOpen,
                        title = "All files access",
                        reason = "Folders and lyrics",
                        granted = allFilesGranted,
                        grantedTint = grantedGreen,
                        buttonTag = "onboarding_grant_all_files",
                        onAllow = onRequestAllFiles
                    )
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    PermissionRow(
                        icon = Icons.Rounded.Notifications,
                        title = "Notifications",
                        reason = "Optional",
                        granted = notifGranted,
                        grantedTint = grantedGreen,
                        buttonTag = "onboarding_grant_notif",
                        onAllow = onRequestNotif
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Sonora never deletes files without asking.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OnboardingPrimaryButton(
            text = "Continue",
            enabled = allRequiredGranted,
            testTag = "onboarding_perms_continue",
            onClick = onContinue
        )
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    reason: String,
    granted: Boolean,
    grantedTint: Color,
    buttonTag: String,
    onAllow: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = reason,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (granted) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "$title granted",
                    tint = grantedTint,
                    modifier = Modifier.size(28.dp)
                )
            }
        } else {
            FilledTonalButton(
                onClick = onAllow,
                shape = CircleShape,
                modifier = Modifier.testTag(buttonTag)
            ) {
                Text("Allow")
            }
        }
    }
}

@Composable
private fun ChooseFoldersStep(
    scanSettings: ScanSettings,
    discoveredFolders: List<DiscoveredFolder>,
    isDiscovering: Boolean,
    onRefresh: () -> Unit,
    onToggleFolder: (String) -> Unit,
    onSetSelectedFolders: (Set<String>) -> Unit,
    onSetHideRecordings: (Boolean) -> Unit,
    onSetHideShortClips: (Boolean) -> Unit,
    onOpenExplorer: () -> Unit,
    onStartScan: () -> Unit
) {
    val selectedKeys = remember(scanSettings.selectedFolders) {
        scanSettings.selectedFolders.map { ScanSettings.canonicalRelativePath(it) }.filter { it.isNotBlank() }.toSet()
    }
    val matchingTracksCount = remember(discoveredFolders, selectedKeys) {
        if (selectedKeys.isEmpty()) 0
        else discoveredFolders.sumOf { folder ->
            val key = ScanSettings.canonicalRelativePath(folder.folderPath)
            val included = selectedKeys.any { sel -> key == sel || key.startsWith("$sel/") }
            if (included) folder.trackCount else 0
        }
    }
    val allSelected = discoveredFolders.isNotEmpty() && discoveredFolders.all { f ->
        val key = ScanSettings.canonicalRelativePath(f.folderPath)
        selectedKeys.any { sel -> key == sel || key.startsWith("$sel/") }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OnboardingHeader(
                title = "Choose folders",
                subtitle = "Tick the folders with your music."
            )

            FilledTonalButton(
                onClick = onOpenExplorer,
                shape = CircleShape,
                modifier = Modifier.testTag("onboarding_open_explorer")
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Browse")
            }

            // One card "Filters" with two switch rows
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Filters",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSetHideRecordings(!scanSettings.hideRecordings) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Hide voice notes and recordings",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = scanSettings.hideRecordings,
                            onCheckedChange = onSetHideRecordings,
                            modifier = Modifier.testTag("onboarding_hide_recordings_switch")
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable { onSetHideShortClips(!scanSettings.hideShortClips) },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Hide clips under 15s",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = scanSettings.hideShortClips,
                            onCheckedChange = onSetHideShortClips,
                            modifier = Modifier.testTag("onboarding_hide_short_clips_switch")
                        )
                    }
                }
            }

            // "N folders selected" + "Select all" / "Clear"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${scanSettings.selectedFolders.size} folders selected",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        if (allSelected) {
                            onSetSelectedFolders(emptySet())
                        } else {
                            val allPaths = discoveredFolders.map {
                                ScanSettings.displayRelativePath(it.folderPath).ifBlank { it.folderPath }
                            }.toSet()
                            onSetSelectedFolders(allPaths)
                        }
                    },
                    enabled = discoveredFolders.isNotEmpty(),
                    modifier = Modifier.testTag("onboarding_toggle_all_folders")
                ) {
                    Text(if (allSelected) "Clear" else "Select all")
                }
            }

            when {
                isDiscovering -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
                discoveredFolders.isEmpty() -> Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No music folders found yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = onRefresh) {
                            Text("Refresh")
                        }
                    }
                }
                else -> Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        discoveredFolders.forEachIndexed { idx, folder ->
                            val relDisplay = ScanSettings.displayRelativePath(folder.folderPath)
                                .ifBlank { folder.folderPath }
                            val key = ScanSettings.canonicalRelativePath(folder.folderPath)
                            val checked = selectedKeys.any { sel -> key == sel || key.startsWith("$sel/") }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 72.dp)
                                    .clickable { onToggleFolder(relDisplay) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { onToggleFolder(relDisplay) }
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = folder.folderName,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${folder.trackCount} tracks · $relDisplay",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.MiddleEllipsis
                                    )
                                }
                            }
                            if (idx < discoveredFolders.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.padding(horizontal = 20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        OnboardingPrimaryButton(
            text = "Scan $matchingTracksCount tracks",
            enabled = matchingTracksCount > 0,
            testTag = "onboarding_start_scan",
            onClick = onStartScan
        )
    }
}

@Composable
private fun ScanProgressStep(
    scanStatus: ScanStatus,
    onFinish: () -> Unit
) {
    val p = scanStatus.progress
    val progressFraction = if (p != null && p.total > 0) {
        (p.scanned.toFloat() / p.total.toFloat()).coerceIn(0f, 1f)
    } else null

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OnboardingHeader(
                title = if (scanStatus.isScanning) "Scanning" else "All set",
                subtitle = if (scanStatus.isScanning) {
                    "Building your music library now."
                } else {
                    "Your library is ready to play."
                }
            )
            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (scanStatus.isScanning) {
                        if (progressFraction != null) {
                            LinearProgressIndicator(
                                progress = { progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (p != null && p.total > 0) "${p.scanned} / ${p.total} tracks"
                                else "Scanning…",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (progressFraction != null) {
                                Text(
                                    text = "${(progressFraction * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        val folderText = p?.currentLabel.orEmpty()
                        if (folderText.isNotBlank()) {
                            Text(
                                text = folderText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.MiddleEllipsis
                            )
                        }
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "Finished scanning your music.",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        OnboardingPrimaryButton(
            text = "Open Sonora",
            testTag = "onboarding_enter_app",
            onClick = onFinish
        )
    }
}
