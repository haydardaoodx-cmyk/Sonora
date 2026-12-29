package com.example.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import java.util.Calendar
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.designsystem.LocalSonoraHazeState
import com.example.core.designsystem.SonoraAmbientParticles
import com.example.core.designsystem.SonoraExpressiveShapes
import com.example.core.library.data.ScanStatus
import com.example.core.library.data.db.LibraryCounts
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.data.prefs.NavTab
import com.example.core.library.data.prefs.SonoraSettings
import com.example.core.ui.SonoraEmptyState
import com.example.core.ui.SonoraTrackRow
import dev.chrisbanes.haze.hazeSource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    settings: SonoraSettings,
    counts: LibraryCounts,
    scanStatus: ScanStatus,
    recentlyAdded: List<TrackEntity>,
    allTracks: List<TrackEntity>,
    currentTrackId: Long?,
    bottomPadding: Dp,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onTriggerScan: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFolders: () -> Unit,
    onNavigateTab: (NavTab) -> Unit,
    modifier: Modifier = Modifier,
    initialScrollIndex: Int = 0,
    initialScrollOffset: Int = 0,
    onSaveScroll: ((Int, Int) -> Unit)? = null
) {
    val hazeState = LocalSonoraHazeState.current
    val listState = androidx.compose.runtime.remember {
        androidx.compose.foundation.lazy.LazyListState(
            firstVisibleItemIndex = initialScrollIndex,
            firstVisibleItemScrollOffset = initialScrollOffset
        )
    }
    androidx.compose.runtime.DisposableEffect(listState) {
        onDispose {
            onSaveScroll?.invoke(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
    }
    val greeting = androidx.compose.runtime.remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when (hour) {
            in 5..11 -> Triple("Good morning", "Fresh tracks for your day", Icons.Rounded.WbSunny)
            in 12..16 -> Triple("Good afternoon", "Keep the rhythm going", Icons.Rounded.WbTwilight)
            in 17..21 -> Triple("Good evening", "Time to unwind with your music", Icons.Rounded.NightsStay)
            else -> Triple("Late night listening", "Calm tunes for quiet hours", Icons.Rounded.Bedtime)
        }
    }

    val glowCollapseProvider: () -> Float = {
        val raw = if (listState.firstVisibleItemIndex > 0) 1f
        else (listState.firstVisibleItemScrollOffset / 240f).coerceIn(0f, 1f)
        raw
    }

    Box(modifier = modifier.fillMaxSize()) {
        com.example.core.designsystem.SonoraTopLeftGlowBackdrop(
            collapseProgressProvider = glowCollapseProvider,
            modifier = Modifier.align(Alignment.TopStart)
        )

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = bottomPadding
            ),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header row: Time-of-day greeting + Settings button
            item(key = "home_header", contentType = "header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = greeting.third,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = greeting.first,
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (counts.trackCount == 0) greeting.second
                            else "${greeting.second} • ${counts.trackCount} tracks",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = onTriggerScan,
                            modifier = Modifier.testTag("home_rescan_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Rescan library")
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("home_settings_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Settings,
                                    contentDescription = "Settings",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (scanStatus.isScanning) {
                item(key = "home_scan_banner", contentType = "banner") {
                    val p = scanStatus.progress
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (p != null && p.total > 0) "Scanning ${p.scanned} / ${p.total}"
                                else "Scanning your music library…",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            LinearProgressIndicator(
                                progress = {
                                    if (p != null && p.total > 0) (p.scanned.toFloat() / p.total.toFloat()).coerceIn(0f, 1f)
                                    else 0.35f
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (allTracks.isEmpty() && !scanStatus.isScanning) {
                item(key = "home_empty", contentType = "empty") {
                    SonoraEmptyState(
                        title = "Your library is empty",
                        subtitle = "Choose which folders hold your music and run a scan to get started.",
                        actionLabel = "Choose folders & scan",
                        onAction = onOpenFolders,
                        modifier = Modifier.padding(top = 24.dp)
                    )
                }
            } else {
                // Quick actions
                item(key = "home_quick_actions", contentType = "actions") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (allTracks.isNotEmpty()) onPlayFromList(allTracks.shuffled(), 0)
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("home_shuffle_all")
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Shuffle all")
                        }
                        FilledTonalButton(
                            onClick = {
                                if (recentlyAdded.isNotEmpty()) onPlayFromList(recentlyAdded, 0)
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                                .testTag("home_play_recent")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Play recent")
                        }
                    }
                }

                // Library summary tiles
                item(key = "home_stats_row", contentType = "stats") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryTile(
                            label = "Songs",
                            value = counts.trackCount.toString(),
                            icon = Icons.Rounded.LibraryMusic,
                            onClick = { onNavigateTab(NavTab.SONGS) },
                            modifier = Modifier.weight(1f)
                        )
                        SummaryTile(
                            label = "Albums",
                            value = counts.albumCount.toString(),
                            icon = Icons.Rounded.Album,
                            onClick = { onNavigateTab(NavTab.ALBUMS) },
                            modifier = Modifier.weight(1f)
                        )
                        SummaryTile(
                            label = "Artists",
                            value = counts.artistCount.toString(),
                            icon = Icons.Rounded.Person,
                            onClick = { onNavigateTab(NavTab.ARTISTS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (recentlyAdded.isNotEmpty()) {
                    item(key = "home_recent_header", contentType = "section_header") {
                        Text(
                            text = "Recently added",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 2.dp)
                        )
                    }

                    val shown = recentlyAdded.take(12)
                    itemsIndexed(
                        items = shown,
                        key = { idx, t -> "home_recent_${t.id}_$idx" },
                        contentType = { _, _ -> "track_row" }
                    ) { idx, track ->
                        SonoraTrackRow(
                            track = track,
                            index = idx,
                            count = shown.size,
                            isPlaying = track.id == currentTrackId,
                            onClick = { onPlayFromList(shown, idx) },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryTile(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        onClick = onClick,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = SonoraExpressiveShapes.Cookie7Shape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
