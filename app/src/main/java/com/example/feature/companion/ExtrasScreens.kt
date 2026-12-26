package com.example.feature.companion

import android.net.Uri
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.audio.playback.PlaybackUiState
import com.example.core.companion.DiscoveryAndExtras
import com.example.core.companion.SimilarTrackPick
import com.example.core.companion.SonoraControlActions
import com.example.core.library.data.db.AlarmEntity
import com.example.core.library.data.db.BookmarkEntity
import com.example.core.library.data.db.PlaylistSummary
import com.example.core.library.data.db.ScrobbleQueueEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.CompanionPreferences
import com.example.core.ui.FormatUtils
import kotlinx.coroutines.launch
import java.io.OutputStream

/**
 * Oversized high-contrast Car Mode keeping eyes off the phone.
 */
@Composable
fun CarModeScreen(
    playback: PlaybackUiState,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val item = playback.currentItem
    Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DirectionsCar, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Car Mode", style = MaterialTheme.typography.titleLarge, color = Color.White, modifier = Modifier.weight(1f))
                OutlinedButton(onClick = onBack, modifier = Modifier.testTag("car_mode_exit")) {
                    Text("Exit", color = Color.White)
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    item?.title ?: "Nothing playing",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item?.artist ?: "Select a track",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.72f),
                    maxLines = 1
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color(0xFF1F1F1F), shape = CircleShape, modifier = Modifier.size(88.dp).clip(CircleShape).clickable(onClick = onPrevious)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(48.dp)) }
                }
                Surface(color = MaterialTheme.colorScheme.primary, shape = CircleShape, modifier = Modifier.size(116.dp).clip(CircleShape).clickable(onClick = onTogglePlayPause)) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(64.dp))
                    }
                }
                Surface(color = Color(0xFF1F1F1F), shape = CircleShape, modifier = Modifier.size(88.dp).clip(CircleShape).clickable(onClick = onNext)) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(48.dp)) }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/**
 * Play Similar & Auto-Mix sheet showing explicit reasons for every suggested track.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimilarAndAutoMixSheet(
    seedTitle: String,
    picks: List<SimilarTrackPick>,
    onPlayTracks: (List<TrackEntity>, Int) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Similar to $seedTitle", style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = { onPlayTracks(picks.map { it.track }, 0); onDismiss() }, enabled = picks.isNotEmpty(), modifier = Modifier.weight(1f)) {
                    Text("Play Similar")
                }
                OutlinedButton(
                    onClick = { onPlayTracks(DiscoveryAndExtras.buildAutoMix(picks.map { it.track }), 0); onDismiss() },
                    enabled = picks.size > 1,
                    modifier = Modifier.weight(1f)
                ) { Text("Auto-Mix Queue") }
            }
            LazyColumn(Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(picks, key = { it.track.id }) { pick ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().clickable {
                            val idx = picks.indexOf(pick).coerceAtLeast(0)
                            onPlayTracks(picks.map { it.track }, idx)
                            onDismiss()
                        }
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(pick.track.title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(pick.track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                            Text(pick.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Safe Ringtone / Clip Cutter exporting a new WAV with fades via SAF (never alters original).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RingtoneCutterSheet(
    title: String,
    sourceUriString: String,
    durationMs: Long,
    onExportWav: suspend (sourceUri: Uri, startMs: Long, endMs: Long, fadeInMs: Int, fadeOutMs: Int, out: OutputStream) -> Result<Int>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val maxSec = (durationMs / 1000f).coerceAtLeast(10f)
    var startSec by remember { mutableFloatStateOf(0f) }
    var clipLenSec by remember { mutableFloatStateOf(minOf(30f, maxSec)) }
    var fadeInMs by remember { mutableFloatStateOf(500f) }
    var fadeOutMs by remember { mutableFloatStateOf(800f) }
    var status by remember { mutableStateOf<String?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("audio/wav")) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                status = "Encoding clip..."
                val res = context.contentResolver.openOutputStream(uri)?.use { out ->
                    onExportWav(
                        Uri.parse(sourceUriString),
                        (startSec * 1000f).toLong(),
                        ((startSec + clipLenSec) * 1000f).toLong().coerceAtMost(durationMs.coerceAtLeast(1000L)),
                        fadeInMs.toInt(),
                        fadeOutMs.toInt(),
                        out
                    )
                }
                status = res?.fold(
                    onSuccess = { frames -> "Saved clean WAV clip ($frames frames)" },
                    onFailure = { e -> "Export failed: ${e.message}" }
                ) ?: "Unable to open output"
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ContentCut, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Ringtone & Clip Cutter", style = MaterialTheme.typography.titleLarge)
            }
            Text("Source: $title (original file is never modified)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Start: ${startSec.toInt()}s", style = MaterialTheme.typography.labelSmall)
            Slider(startSec, { startSec = it }, valueRange = 0f..(maxSec - 1f).coerceAtLeast(1f))
            Text("Length: ${clipLenSec.toInt()}s", style = MaterialTheme.typography.labelSmall)
            Slider(clipLenSec, { clipLenSec = it }, valueRange = 2f..minOf(45f, maxSec))
            Text("Fade-In: ${fadeInMs.toInt()}ms · Fade-Out: ${fadeOutMs.toInt()}ms", style = MaterialTheme.typography.labelSmall)
            Slider(fadeInMs, { fadeInMs = it }, valueRange = 0f..3000f)
            Slider(fadeOutMs, { fadeOutMs = it }, valueRange = 0f..3000f)
            status?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
            Button(
                onClick = { saveLauncher.launch("${title.replace(Regex("[^a-zA-Z0-9_]"), "_")}_clip.wav") },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Export WAV Clip") }
        }
    }
}

/**
 * Lecture / Long-Audio Mode sheet: timestamped bookmarks + speed quick chips.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LectureModeSheet(
    positionMs: Long,
    currentSpeed: Float,
    bookmarks: List<BookmarkEntity>,
    onSetSpeed: (Float) -> Unit,
    onAddBookmark: (Long, String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onSeekTo: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var note by remember { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.fillMaxWidth().padding(20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Lecture & Audiobook Mode", style = MaterialTheme.typography.titleLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(0.8f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f).forEach { s ->
                    FilterChip(kotlin.math.abs(currentSpeed - s) < 0.05f, { onSetSpeed(s) }, label = { Text("${s}x") })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(note, { note = it }, label = { Text("Bookmark @ ${FormatUtils.formatDuration(positionMs)}") }, singleLine = true, modifier = Modifier.weight(1f))
                IconButton(onClick = { onAddBookmark(positionMs, note); note = "" }) {
                    Icon(Icons.Rounded.BookmarkAdd, "Add bookmark")
                }
            }
            LazyColumn(Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(bookmarks, key = { it.id }) { bm ->
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().clickable { onSeekTo(bm.positionMs); onDismiss() }) {
                        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(FormatUtils.formatDuration(bm.positionMs), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Text(bm.note, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onDeleteBookmark(bm.id) }) { Icon(Icons.Rounded.DeleteOutline, "Delete", Modifier.size(18.dp)) }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Playlist Alarms screen (gradual volume fade-in, Play-policy compliant setAndAllowWhileIdle).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlarmsScreen(
    alarms: List<AlarmEntity>,
    playlists: List<PlaylistSummary>,
    onSaveAlarm: (AlarmEntity) -> Unit,
    onDeleteAlarm: (Long) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    var label by remember { mutableStateOf("Morning Music") }
    var hour by remember { mutableIntStateOf(7) }
    var minute by remember { mutableIntStateOf(30) }
    var selectedPlId by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Playlist Alarms") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } }
            )
        }
    ) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(label, { label = it }, label = { Text("Alarm label") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Hour: ${hour.toString().padStart(2, '0')}", modifier = Modifier.width(72.dp))
                            Slider(hour.toFloat(), { hour = it.toInt() }, valueRange = 0f..23f, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("Min: ${minute.toString().padStart(2, '0')}", modifier = Modifier.width(72.dp))
                            Slider(minute.toFloat(), { minute = it.toInt() }, valueRange = 0f..59f, modifier = Modifier.weight(1f))
                        }
                        Button(
                            onClick = { onSaveAlarm(AlarmEntity(label = label, hour = hour, minute = minute, playlistId = selectedPlId, enabled = true, gradualFadeSec = 30)) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Schedule Alarm (${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')})")
                        }
                    }
                }
            }
            items(alarms, key = { it.id }) { alarm ->
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Alarm, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("${alarm.hour.toString().padStart(2, '0')}:${alarm.minute.toString().padStart(2, '0')} · ${alarm.label}", style = MaterialTheme.typography.titleSmall)
                            Text("Gradual fade-in ${alarm.gradualFadeSec}s", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = alarm.enabled, onCheckedChange = { on -> onSaveAlarm(alarm.copy(enabled = on)) })
                        IconButton(onClick = { onDeleteAlarm(alarm.id) }) { Icon(Icons.Rounded.DeleteOutline, "Delete") }
                    }
                }
            }
        }
    }
}

/**
 * Scrobbling (off by default, offline queue) & Tasker / Automation Intents reference.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScrobbleAndAutomationScreen(
    companion: CompanionPreferences,
    scrobbleQueue: List<ScrobbleQueueEntity>,
    onUpdateCompanion: ((CompanionPreferences) -> CompanionPreferences) -> Unit,
    onClearScrobbleQueue: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Scrobbling & Automation") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") } }
            )
        }
    ) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp), contentPadding = PaddingValues(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Queue Offline Scrobbles", style = MaterialTheme.typography.titleMedium)
                                Text("OFF by default. No background network calls are sent.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(companion.scrobbleEnabled, { on -> onUpdateCompanion { it.copy(scrobbleEnabled = on) } })
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("listenbrainz", "lastfm").forEach { svc ->
                                FilterChip(companion.scrobbleService == svc, { onUpdateCompanion { it.copy(scrobbleService = svc) } }, label = { Text(svc) })
                            }
                        }
                        Text("Queued items: ${scrobbleQueue.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        if (scrobbleQueue.isNotEmpty()) {
                            OutlinedButton(onClick = onClearScrobbleQueue) { Text("Clear Scrobble Queue") }
                        }
                    }
                }
            }
            item {
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Automation Broadcast Intents", style = MaterialTheme.typography.titleMedium)
                        Text("Send from Tasker / MacroDroid to com.example.core.companion.AutomationReceiver:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider()
                        listOf(
                            SonoraControlActions.ACTION_PLAY,
                            SonoraControlActions.ACTION_PAUSE,
                            SonoraControlActions.ACTION_TOGGLE,
                            SonoraControlActions.ACTION_NEXT,
                            SonoraControlActions.ACTION_PREV
                        ).forEach { act ->
                            Text(act, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
