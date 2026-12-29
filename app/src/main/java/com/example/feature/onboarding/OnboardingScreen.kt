package com.example.feature.onboarding

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.designsystem.SonoraTheme
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.data.ScanStatus
import com.example.core.library.data.prefs.FolderFilterMode
import com.example.core.library.data.prefs.MusicSourceMode
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.library.scanner.DiscoveredFolder
import com.example.core.ui.AudioPermissions
import com.example.core.ui.ThumbnailDiskCache
import com.example.feature.more.MusicFolderExplorerSheet

/**
 * Four-step onboarding flow with Music Source choice:
 * 1. Welcome
 * 2. Music source choice (Scan all device music vs. Select folders w/ All Files Access) + exact tip card + permissions
 * 3. Folder tree / filter picker (inclusive or exclusive)
 * 4. Scan confirmation with live progress — scans NOTHING before user confirms!
 */
@Composable
fun OnboardingScreen(
    settings: SonoraSettings,
    discoveredFolders: List<DiscoveredFolder>,
    isDiscoveringFolders: Boolean,
    scanStatus: ScanStatus,
    onRefreshFolders: () -> Unit,
    onSetFolderMode: (FolderFilterMode) -> Unit,
    onToggleFolder: (String) -> Unit,
    onSetHideRecordings: (Boolean) -> Unit,
    onSetHideShortClips: (Boolean) -> Unit,
    onStartScan: () -> Unit,
    onFinish: () -> Unit,
    onSetMusicSourceMode: (MusicSourceMode) -> Unit = {}
) {
    val context = LocalContext.current
    val motion = SonoraTheme.tokens.motion
    var step by remember { mutableIntStateOf(0) }
    var audioGranted by remember { mutableStateOf(AudioPermissions.hasAudioPermission(context)) }
    var allFilesGranted by remember { mutableStateOf(ThumbnailDiskCache.hasAllFilesAccess()) }
    var notifGranted by remember { mutableStateOf(AudioPermissions.hasNotificationPermission(context)) }
    var audioDenied by remember { mutableStateOf(false) }
    var scanStarted by remember { mutableStateOf(false) }
    var showExplorer by remember { mutableStateOf(false) }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                audioGranted = AudioPermissions.hasAudioPermission(context)
                allFilesGranted = ThumbnailDiskCache.hasAllFilesAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val audioLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        audioGranted = granted
        audioDenied = !granted
        if (granted) onRefreshFolders()
    }

    val notifLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifGranted = granted
    }

    LaunchedEffect(step, audioGranted) {
        if (step == 2 && audioGranted && discoveredFolders.isEmpty()) {
            onRefreshFolders()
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
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                // Step bar & back button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (step > 0 && !scanStarted) {
                        IconButton(onClick = { step-- }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    } else {
                        Spacer(modifier = Modifier.size(48.dp))
                    }
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        repeat(4) { idx ->
                            Surface(
                                shape = CircleShape,
                                color = if (idx <= step) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                                modifier = Modifier.height(6.dp).weight(if (idx == step) 2f else 1f)
                            ) {}
                        }
                    }
                    Spacer(modifier = Modifier.size(48.dp))
                }

                Spacer(modifier = Modifier.height(16.dp))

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
                        0 -> WelcomeStep(onNext = { step = 1 })
                        1 -> PermissionsStep(
                            musicSourceMode = settings.scanSettings.musicSourceMode,
                            audioGranted = audioGranted,
                            allFilesGranted = allFilesGranted,
                            notifGranted = notifGranted,
                            audioDenied = audioDenied,
                            onSelectMode = onSetMusicSourceMode,
                            onRequestAudio = { audioLauncher.launch(AudioPermissions.audioPermission) },
                            onRequestAllFiles = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                    val intent = Intent(
                                        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    runCatching { context.startActivity(intent) }.onFailure {
                                        runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)) }
                                    }
                                }
                            },
                            onRequestNotif = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onOpenSettings = { AudioPermissions.openAppSettings(context) },
                            onContinue = {
                                if (audioGranted || allFilesGranted) onRefreshFolders()
                                step = 2
                            }
                        )
                        2 -> FolderPickerStep(
                            settings = settings,
                            discoveredFolders = discoveredFolders,
                            isDiscovering = isDiscoveringFolders,
                            audioGranted = audioGranted || allFilesGranted,
                            onRefresh = onRefreshFolders,
                            onSetFolderMode = onSetFolderMode,
                            onToggleFolder = onToggleFolder,
                            onSetHideRecordings = onSetHideRecordings,
                            onSetHideShortClips = onSetHideShortClips,
                            onOpenExplorer = { showExplorer = true },
                            onContinue = { step = 3 }
                        )
                        else -> ScanConfirmStep(
                            scanStarted = scanStarted,
                            scanStatus = scanStatus,
                            audioGranted = audioGranted || allFilesGranted,
                            settings = settings,
                            onOpenFolders = { step = 2 },
                            onStartScan = {
                                scanStarted = true
                                onStartScan()
                            },
                            onFinish = onFinish
                        )
                    }
                }
            }
        }
        if (showExplorer) {
            MusicFolderExplorerSheet(
                selectedFolders = settings.scanSettings.selectedFolders,
                isInclusiveMode = settings.scanSettings.musicSourceMode == MusicSourceMode.SELECTED_FOLDERS ||
                    settings.scanSettings.folderMode == FolderFilterMode.INCLUSIVE,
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
private fun WelcomeStep(onNext: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Surface(
                shape = SonoraExpressiveShapes.Cookie9Shape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(112.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(48.dp)
                    )
                }
            }
            Text(
                text = "Welcome to ${stringResource(R.string.app_name)}",
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, fontWeight = FontWeight.Bold),
                textAlign = TextAlign.Center
            )
            Text(
                text = "A calm, fast, offline-first music player crafted for your local collection. No ads, no accounts, no cloud tracking.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        Button(
            onClick = onNext,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("onboarding_welcome_next")
        ) {
            Text("Get started", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun PermissionsStep(
    musicSourceMode: MusicSourceMode,
    audioGranted: Boolean,
    allFilesGranted: Boolean,
    notifGranted: Boolean,
    audioDenied: Boolean,
    onSelectMode: (MusicSourceMode) -> Unit,
    onRequestAudio: () -> Unit,
    onRequestAllFiles: () -> Unit,
    onRequestNotif: () -> Unit,
    onOpenSettings: () -> Unit,
    onContinue: () -> Unit
) {
    val isAllMode = musicSourceMode == MusicSourceMode.ALL_DEVICE_MUSIC
    val isSelectedMode = musicSourceMode == MusicSourceMode.SELECTED_FOLDERS
    val canContinue = if (isSelectedMode) (allFilesGranted || audioGranted) else audioGranted

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Music source",
                        style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Choose how Sonora should find your local music. You can change this anytime in Settings.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Card 1: Scan all device music
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (isAllMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    onClick = { onSelectMode(MusicSourceMode.ALL_DEVICE_MUSIC) },
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_mode_all_device")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.LibraryMusic,
                                contentDescription = null,
                                tint = if (isAllMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Scan all device music",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isAllMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "Uses standard audio permission & MediaStore. You can still include or exclude folders with no extra permission.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isAllMode) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (isAllMode) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (isAllMode) "Selected" else "Not selected",
                                tint = if (isAllMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isAllMode && !audioGranted) {
                            Button(onClick = onRequestAudio, modifier = Modifier.testTag("onboarding_grant_audio")) {
                                Text(if (audioDenied) "Retry audio permission" else "Allow audio access")
                            }
                        } else if (isAllMode) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                                Text("Audio permission granted", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }

            // Card 2: Select folders (All Files Access)
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = if (isSelectedMode) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                    onClick = { onSelectMode(MusicSourceMode.SELECTED_FOLDERS) },
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_mode_selected_folders")
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = if (isSelectedMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "Select folders",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (isSelectedMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    "Needs All Files Access so Sonora can browse your folder tree, load sidecar .lrc lyrics, and scan only the folders you tick.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isSelectedMode) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = if (isSelectedMode) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (isSelectedMode) "Selected" else "Not selected",
                                tint = if (isSelectedMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelectedMode) {
                            if (allFilesGranted) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                                    Text("All Files Access active", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                        Button(onClick = onRequestAllFiles, modifier = Modifier.testTag("onboarding_grant_all_files")) {
                                            Text("Grant All Files Access")
                                        }
                                    } else if (!audioGranted) {
                                        Button(onClick = onRequestAudio, modifier = Modifier.testTag("onboarding_grant_audio_legacy")) {
                                            Text("Allow storage access")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Exact Material tip card under option 2
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.fillMaxWidth().testTag("onboarding_folders_tip_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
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
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            // Optional notification permission card (API 33+)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (notifGranted) Icons.Rounded.CheckCircle else Icons.Rounded.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Media notifications", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (notifGranted) "Granted — lock screen controls enabled."
                                    else "Optional — playback controls in the notification shade.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (!notifGranted) {
                                OutlinedButton(onClick = onRequestNotif, modifier = Modifier.testTag("onboarding_grant_notif")) {
                                    Text("Allow")
                                }
                            }
                        }
                    }
                }
            }

            if (audioDenied && !audioGranted && isAllMode) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Permission denied. You can enable it in Android Settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onOpenSettings) {
                                Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(4.dp))
                                Text("Settings")
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Sonora never deletes your files unless you confirm it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Button(
            onClick = onContinue,
            enabled = canContinue,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("onboarding_perms_continue")
        ) {
            Text(
                if (canContinue) "Choose folders" else if (isSelectedMode) "Grant access to continue" else "Grant audio access to continue",
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}

@Composable
private fun FolderPickerStep(
    settings: SonoraSettings,
    discoveredFolders: List<DiscoveredFolder>,
    isDiscovering: Boolean,
    audioGranted: Boolean,
    onRefresh: () -> Unit,
    onSetFolderMode: (FolderFilterMode) -> Unit,
    onToggleFolder: (String) -> Unit,
    onSetHideRecordings: (Boolean) -> Unit,
    onSetHideShortClips: (Boolean) -> Unit,
    onOpenExplorer: () -> Unit,
    onContinue: () -> Unit
) {
    val scan = settings.scanSettings
    val isSelectedMode = scan.musicSourceMode == MusicSourceMode.SELECTED_FOLDERS
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Choose folders",
                style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, fontWeight = FontWeight.Bold)
            )
            FilledTonalButton(onClick = onOpenExplorer, modifier = Modifier.testTag("onboarding_open_explorer")) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(6.dp))
                Text("Browse")
            }
        }
        Text(
            text = when {
                isSelectedMode -> "Tick only the folders you want in your library. If none are ticked, your library stays empty."
                scan.folderMode == FolderFilterMode.INCLUSIVE -> "Only checked folders will be scanned."
                else -> "All audio folders are scanned except checked ones."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )

        if (!isSelectedMode) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                FolderFilterMode.entries.forEachIndexed { idx, mode ->
                    SegmentedButton(
                        selected = scan.folderMode == mode,
                        onClick = { onSetFolderMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(idx, FolderFilterMode.entries.size),
                        label = { Text(if (mode == FolderFilterMode.INCLUSIVE) "Include only" else "Exclude selected") },
                        modifier = Modifier.testTag("folder_mode_${mode.id}")
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Filter switches
        Surface(
            shape = segmentedCardShape(0, 2, outerCorner = 22.dp, innerCorner = 8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hide recordings & voice notes", style = MaterialTheme.typography.bodyLarge)
                    Text("Skips call logs, WhatsApp & Recorder folders", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = scan.hideRecordings, onCheckedChange = onSetHideRecordings)
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Surface(
            shape = segmentedCardShape(1, 2, outerCorner = 22.dp, innerCorner = 8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Hide short clips", style = MaterialTheme.typography.bodyLarge)
                    Text("Skips clips shorter than ${scan.minDurationSeconds}s", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = scan.hideShortClips, onCheckedChange = onSetHideShortClips)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                isDiscovering -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                !audioGranted || discoveredFolders.isEmpty() -> Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "No audio folders found yet.",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onRefresh) { Text("Refresh folders") }
                }
                else -> LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(bottom = 12.dp)
                ) {
                    itemsIndexed(
                        items = discoveredFolders,
                        key = { idx, f -> "${f.folderPath}_$idx" }
                    ) { idx, folder ->
                        val checked = folder.folderPath in scan.selectedFolders
                        Surface(
                            shape = segmentedCardShape(idx, discoveredFolders.size, outerCorner = 22.dp, innerCorner = 8.dp),
                            color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            onClick = { onToggleFolder(folder.folderPath) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Checkbox(checked = checked, onCheckedChange = { onToggleFolder(folder.folderPath) })
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(folder.folderName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${folder.trackCount} tracks • ${folder.folderPath}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onContinue,
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .testTag("onboarding_folders_continue")
        ) {
            Text("Continue", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun ScanConfirmStep(
    scanStarted: Boolean,
    scanStatus: ScanStatus,
    audioGranted: Boolean,
    settings: SonoraSettings,
    onOpenFolders: () -> Unit,
    onStartScan: () -> Unit,
    onFinish: () -> Unit
) {
    val isSelectedEmpty = settings.scanSettings.musicSourceMode == MusicSourceMode.SELECTED_FOLDERS &&
        settings.scanSettings.selectedFolders.isEmpty()

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Spacer(modifier = Modifier.height(16.dp))
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = SonoraExpressiveShapes.SunnyShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(100.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (scanStarted && !scanStatus.isScanning) Icons.Rounded.CheckCircle else Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            if (!scanStarted) {
                Text(
                    text = if (isSelectedEmpty) "No folders chosen" else "Ready to scan",
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, fontWeight = FontWeight.Bold)
                )
                val modeDesc = when {
                    isSelectedEmpty -> "Select folders mode is active with 0 folders ticked. Your library will stay empty until you choose at least one folder."
                    settings.scanSettings.musicSourceMode == MusicSourceMode.SELECTED_FOLDERS -> "Scanning only ${settings.scanSettings.selectedFolders.size} selected folder(s)."
                    settings.scanSettings.folderMode == FolderFilterMode.INCLUSIVE -> "Including ${settings.scanSettings.selectedFolders.size} selected folder(s)."
                    else -> "Scanning all folders (${settings.scanSettings.selectedFolders.size} excluded)."
                }
                Text(
                    text = "$modeDesc Nothing has been scanned yet — confirm to continue.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            } else if (scanStatus.isScanning) {
                Text(
                    text = "Scanning library…",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
                val p = scanStatus.progress
                if (p != null && p.total > 0) {
                    LinearProgressIndicator(
                        progress = { (p.scanned.toFloat() / p.total.toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${p.scanned} / ${p.total} • ${p.currentLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            } else {
                Text(
                    text = "All set!",
                    style = MaterialTheme.typography.headlineLarge.copy(fontSize = 32.sp, fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Your library is ready. You can change folders or filters anytime in Settings.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!scanStarted) {
                if (isSelectedEmpty) {
                    Button(
                        onClick = onOpenFolders,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("onboarding_choose_folders_again")
                    ) {
                        Text("Choose folders", style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Enter with empty library")
                    }
                } else {
                    Button(
                        onClick = onStartScan,
                        enabled = audioGranted,
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("onboarding_start_scan")
                    ) {
                        Text("Scan my music", style = MaterialTheme.typography.titleMedium)
                    }
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("Skip for now")
                    }
                }
            } else {
                Button(
                    onClick = onFinish,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("onboarding_enter_app")
                ) {
                    Text(if (scanStatus.isScanning) "Open Sonora while scanning" else "Open Sonora", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
