package com.example.feature.more

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.ui.QualityBadge
import com.example.core.ui.VinylSonicEmblem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)

    val phases = listOf(
        "Architecture, design system, permissions, scanner & Room FTS database",
        "Media3 playback service, queue, notification, mini player & Now Playing",
        "Advanced library tabs, reorder/hide, fast scroller, multi-select & M3U/PLS/XSPF",
        "Safe tag editor, Arabic repair, health/duplicates, ratings, tags, moods, notes & smart playlists",
        "32-bit float DSP AudioProcessor, 10/15/31-band EQ, AutoEq, spatial, reverb, limiter, speed/pitch & USB DAC",
        "Theme Studio import/export, 6 Now Playing layouts, 4 seek styles, remappable gestures & FFT visualizers",
        "Synced RTL lyrics + sync editor, listening stats/recaps, home mixes, widget, QS tile, shortcuts, Auto & backup",
        "Car mode, play similar, auto-mix, WAV ringtone cutter, lecture bookmarks, alarms & offline scrobble/intents"
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.about_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("about_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back_cd))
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VinylSonicEmblem(size = 88.dp)
                        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall)
                        Text(stringResource(R.string.tagline), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        QualityBadge("v1.0 · Phases 1–8", highlight = true)
                    }
                }

                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                stringResource(R.string.about_privacy_pledge),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                item {
                    Text(
                        stringResource(R.string.about_roadmap),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                itemsIndexed(phases) { idx, desc ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Phase ${idx + 1}", style = MaterialTheme.typography.titleSmall)
                                QualityBadge(
                                    label = stringResource(R.string.about_phase1_status),
                                    highlight = true
                                )
                            }
                            Text(
                                desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                item {
                    val ffmpegStatus = com.example.core.audio.codec.FfmpegDecoderSupport.detect()
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Stages A–E & Decoder Status", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Stage A (M3 Expressive theme, 20 palettes, 10 fonts, 36 shapes), Stage B (8 song card styles, 30 library tabs, sticky ASC/DESC sorting, rich artist pages, tappable metadata), Stage C (12 Now Playing layouts), and Stage D (14 animated AGSL/Canvas backgrounds + 8 blur/glass styles) are active.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Stage E Decoder Status: ${ffmpegStatus.detail}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (ffmpegStatus.isFullyActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Native FFmpeg cross-compilation (arm64-v8a / armeabi-v7a) requires Android NDK + CMake + FFmpeg source and is not bundled in this build container. Built-in Media3 decoders handle MP3, FLAC, WAV, AAC/M4A, Ogg Vorbis, Opus, and AMR.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
