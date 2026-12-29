package com.example.feature.companion

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.companion.LoadedLyricsResult
import com.example.core.companion.LrcParser
import com.example.core.companion.LyricLine
import com.example.core.companion.LyricsBundle
import com.example.core.companion.LyricsLoader
import com.example.core.designsystem.sonoraAmbientBackground
import com.example.core.library.data.db.LyricsEntity
import com.example.core.ui.FormatUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LyricsScreen(
    title: String,
    artist: String,
    positionMs: Long,
    savedLyrics: LyricsEntity?,
    onSaveLyrics: (lrc: String, translation: String, transliteration: String, offsetMs: Long, isRtl: Boolean) -> Unit,
    onSeekTo: (Long) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    contentUri: String = "",
    filePath: String = "",
    preferLrcOverEmbedded: Boolean = true,
    preferSyncedLyrics: Boolean = true
) {
    var mode by remember { mutableIntStateOf(0) } // 0 = Read, 1 = Edit, 2 = Sync Tapper

    BackHandler {
        if (mode != 0) {
            mode = 0
        } else {
            onBack()
        }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var showOverflowMenu by remember { mutableStateOf(false) }
    var preferSyncedView by remember(preferSyncedLyrics, contentUri, filePath) {
        mutableStateOf(preferSyncedLyrics)
    }
    var loadedBundle by remember { mutableStateOf<LyricsBundle?>(null) }
    var lrcDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.lrcContent.orEmpty()) }
    var transDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.translationContent.orEmpty()) }
    var trlitDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.transliterationContent.orEmpty()) }
    var offsetMs by remember(savedLyrics) { mutableLongStateOf(savedLyrics?.offsetMs ?: 0L) }
    var isRtl by remember(savedLyrics) { mutableStateOf(savedLyrics?.isRtl ?: false) }

    LaunchedEffect(
        contentUri,
        filePath,
        title,
        savedLyrics?.fingerprint,
        preferLrcOverEmbedded,
        preferSyncedLyrics
    ) {
        val bundle = LyricsLoader.loadBundleForTrack(
            context = context,
            contentUriString = contentUri,
            filePath = filePath,
            title = title,
            preferLrcOverEmbedded = preferLrcOverEmbedded
        )
        loadedBundle = bundle

        val savedText = savedLyrics?.lrcContent.orEmpty()
        val savedIsSynced = LyricsLoader.hasSyncedTimestamps(savedText)
        val effectiveSyncedResult = when {
            savedIsSynced -> LoadedLyricsResult(savedText, "Saved")
            else -> bundle.synced
        }
        val effectivePlainResult = when {
            savedText.isNotBlank() && !savedIsSynced -> LoadedLyricsResult(savedText, "Saved")
            bundle.plain != null -> bundle.plain
            savedText.isNotBlank() -> {
                val stripped = savedText.lineSequence()
                    .map { it.replace(Regex("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?]"), "").trim() }
                    .filter { it.isNotEmpty() && !it.matches(Regex("^\\[[a-zA-Z]+:.*]$")) }
                    .joinToString("\n")
                if (stripped.isNotBlank()) LoadedLyricsResult(stripped, "Saved") else null
            }
            else -> null
        }

        // Automatically pick preferred style from Settings and fall back to the other if unavailable
        val chosen = if (preferSyncedLyrics) {
            effectiveSyncedResult ?: effectivePlainResult
        } else {
            effectivePlainResult ?: effectiveSyncedResult
        }

        if (chosen != null && chosen.content.isNotBlank()) {
            lrcDraft = chosen.content
            isRtl = savedLyrics?.isRtl ?: LrcParser.isMostlyRtl(chosen.content)
            preferSyncedView = if (preferSyncedLyrics) {
                effectiveSyncedResult != null
            } else {
                effectivePlainResult == null && effectiveSyncedResult != null
            }
        }
    }

    val effectiveSynced = remember(savedLyrics, loadedBundle) {
        val savedSynced = savedLyrics?.lrcContent?.takeIf { LyricsLoader.hasSyncedTimestamps(it) }
        savedSynced?.let { LoadedLyricsResult(it, "Saved") } ?: loadedBundle?.synced
    }
    val effectivePlain = remember(savedLyrics, loadedBundle) {
        val savedPlain = savedLyrics?.lrcContent?.takeIf { it.isNotBlank() && !LyricsLoader.hasSyncedTimestamps(it) }
        when {
            savedPlain != null -> LoadedLyricsResult(savedPlain, "Saved")
            loadedBundle?.plain != null -> loadedBundle?.plain
            savedLyrics?.lrcContent?.isNotBlank() == true -> {
                val stripped = savedLyrics.lrcContent.lineSequence()
                    .map { it.replace(Regex("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?]"), "").trim() }
                    .filter { it.isNotEmpty() && !it.matches(Regex("^\\[[a-zA-Z]+:.*]$")) }
                    .joinToString("\n")
                if (stripped.isNotBlank()) LoadedLyricsResult(stripped, "Saved") else null
            }
            else -> null
        }
    }

    val parsed = remember(lrcDraft, transDraft, trlitDraft, offsetMs) {
        LrcParser.parseDetailed(lrcDraft, transDraft, trlitDraft, offsetMs)
    }
    val parsedLines = parsed.lines
    val autoRtl = remember(parsed.isRtl, isRtl) { isRtl || parsed.isRtl }
    val activeIdx = remember(parsedLines, positionMs) {
        LrcParser.activeLineIndex(parsedLines, positionMs)
    }

    var syncLines by remember(lrcDraft) {
        mutableStateOf(
            parsedLines.ifEmpty {
                lrcDraft.lines().filter { it.isNotBlank() }.map { LyricLine(0L, it.trim(), isSynced = false) }
            }
        )
    }
    var syncCursor by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeIdx, mode, preferSyncedView) {
        if (mode == 0 && preferSyncedView && parsed.isSynced && activeIdx >= 0 && activeIdx < parsedLines.size) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    val importLrc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = LyricsLoader.readUriWithCharsetDetection(context, uri)
                if (loaded != null) {
                    lrcDraft = loaded.content
                    isRtl = LrcParser.isMostlyRtl(loaded.content)
                    preferSyncedView = LyricsLoader.hasSyncedTimestamps(loaded.content)
                    mode = 0
                }
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .sonoraAmbientBackground(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (mode != 0) mode = 0 else onBack()
                        },
                        modifier = Modifier.testTag("lyrics_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = title.ifBlank { "Lyrics" },
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (artist.isNotBlank()) {
                            Text(
                                text = artist,
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.testTag("lyrics_more_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "More options"
                            )
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                            shape = RoundedCornerShape(20.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            DropdownMenuItem(
                                text = { Text("Edit lyrics") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    mode = 1
                                },
                                modifier = Modifier.testTag("lyrics_menu_edit")
                            )
                            DropdownMenuItem(
                                text = { Text("Sync lyrics") },
                                leadingIcon = { Icon(Icons.Rounded.TouchApp, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    mode = 2
                                    syncCursor = 0
                                    syncLines = parsedLines.ifEmpty {
                                        lrcDraft.lines().filter { it.isNotBlank() }
                                            .map { LyricLine(0L, it.trim(), isSynced = false) }
                                    }
                                },
                                modifier = Modifier.testTag("lyrics_menu_sync")
                            )
                            DropdownMenuItem(
                                text = { Text("Right-to-left") },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.FormatAlignRight, contentDescription = null)
                                },
                                trailingIcon = {
                                    Switch(
                                        checked = autoRtl,
                                        onCheckedChange = { isRtl = it }
                                    )
                                },
                                onClick = { isRtl = !isRtl },
                                modifier = Modifier.testTag("lyrics_menu_rtl")
                            )
                            DropdownMenuItem(
                                text = { Text("Load file") },
                                leadingIcon = { Icon(Icons.Rounded.FileOpen, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    importLrc.launch(arrayOf("text/*", "*/*"))
                                },
                                modifier = Modifier.testTag("lyrics_menu_load")
                            )
                            DropdownMenuItem(
                                text = { Text("Share") },
                                leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                                onClick = {
                                    showOverflowMenu = false
                                    val excerpt = parsedLines.getOrNull(activeIdx)?.text
                                        ?: parsedLines.take(3).joinToString("\n") { it.text }
                                    val shareText = "$excerpt\n\n— $title · $artist"
                                    context.startActivity(
                                        Intent.createChooser(
                                            Intent(Intent.ACTION_SEND)
                                                .setType("text/plain")
                                                .putExtra(Intent.EXTRA_TEXT, shareText),
                                            "Share lyrics"
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("lyrics_menu_share")
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (mode) {
                0 -> {
                    val dir = if (autoRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    CompositionLocalProvider(LocalLayoutDirection provides dir) {
                        if (parsedLines.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 24.dp, vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lyrics,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Text(
                                        text = "No lyrics for this song",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = { importLrc.launch(arrayOf("text/*", "*/*")) },
                                        shape = CircleShape,
                                        modifier = Modifier.testTag("lyrics_empty_load_file")
                                    ) {
                                        Icon(Icons.Rounded.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Load file")
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    start = 24.dp,
                                    end = 24.dp,
                                    top = 24.dp,
                                    bottom = 120.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(if (preferSyncedView && parsed.isSynced) 18.dp else 12.dp)
                            ) {
                                itemsIndexed(parsedLines, key = { idx, line -> "${idx}_${line.timeMs}" }) { idx, line ->
                                    val isSyncedMode = preferSyncedView && parsed.isSynced
                                    val active = isSyncedMode && idx == activeIdx
                                    val scale by animateFloatAsState(
                                        targetValue = if (active) 1.06f else 1f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        ),
                                        label = "lyric_line_scale"
                                    )
                                    val textColor by animateColorAsState(
                                        targetValue = when {
                                            active -> MaterialTheme.colorScheme.primary
                                            isSyncedMode -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        animationSpec = tween(durationMillis = 220),
                                        label = "lyric_line_color"
                                    )

                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .graphicsLayer {
                                                scaleX = scale
                                                scaleY = scale
                                            }
                                            .then(
                                                if (line.isSynced && isSyncedMode) {
                                                    Modifier.clickable { onSeekTo(line.timeMs) }
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .padding(vertical = 2.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = line.text,
                                            style = if (isSyncedMode) {
                                                MaterialTheme.typography.headlineSmall.copy(
                                                    fontSize = 24.sp,
                                                    lineHeight = 32.sp,
                                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                                )
                                            } else {
                                                MaterialTheme.typography.bodyLarge.copy(
                                                    fontSize = 18.sp,
                                                    lineHeight = 28.sp,
                                                    fontWeight = FontWeight.Normal
                                                )
                                            },
                                            color = textColor,
                                            textAlign = TextAlign.Center
                                        )
                                        if (line.transliteration.isNotBlank()) {
                                            Text(
                                                text = line.transliteration,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.tertiary,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        if (line.translation.isNotBlank()) {
                                            Text(
                                                text = line.translation,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Floating bottom switcher pill: centered, 24dp above nav bar, 64dp high, 280dp wide, 6dp inner pad
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 24.dp)
                    ) {
                        FloatingLyricsModeBar(
                            isSyncedSelected = preferSyncedView,
                            onSelectSynced = {
                                preferSyncedView = true
                                effectiveSynced?.let {
                                    lrcDraft = it.content
                                    isRtl = LrcParser.isMostlyRtl(it.content)
                                }
                            },
                            onSelectNormal = {
                                preferSyncedView = false
                                effectivePlain?.let {
                                    lrcDraft = it.content
                                    isRtl = LrcParser.isMostlyRtl(it.content)
                                }
                            }
                        )
                    }
                }

                1 -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    contentPadding = PaddingValues(top = 12.dp, bottom = 120.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        OutlinedTextField(
                            value = lrcDraft,
                            onValueChange = { lrcDraft = it },
                            label = { Text("Lyrics / LRC timestamps") },
                            minLines = 7,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = transDraft,
                            onValueChange = { transDraft = it },
                            label = { Text("Translation LRC (optional)") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = trlitDraft,
                            onValueChange = { trlitDraft = it },
                            label = { Text("Transliteration LRC (optional)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Button(
                            onClick = {
                                onSaveLyrics(lrcDraft, transDraft, trlitDraft, offsetMs, isRtl)
                                preferSyncedView = LyricsLoader.hasSyncedTimestamps(lrcDraft)
                                mode = 0
                            },
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("lyrics_save_button")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Save lyrics")
                        }
                    }
                }

                2 -> Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Playing @ ${FormatUtils.formatDuration(positionMs)} · Tap Stamp as each line starts",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val curLine = syncLines.getOrNull(syncCursor)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = curLine?.text ?: "All lines stamped. Save below.",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                if (curLine != null) {
                                    val m = syncLines.toMutableList()
                                    m[syncCursor] = curLine.copy(timeMs = positionMs, isSynced = true)
                                    syncLines = m
                                    syncCursor++
                                }
                            },
                            enabled = curLine != null,
                            shape = CircleShape,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp)
                        ) { Text("Stamp line") }
                        OutlinedButton(
                            onClick = { if (syncCursor > 0) syncCursor-- },
                            shape = CircleShape,
                            modifier = Modifier.height(52.dp)
                        ) { Text("Prev") }
                    }
                    Button(
                        onClick = {
                            val formatted = LrcParser.formatLrc(syncLines)
                            lrcDraft = formatted
                            onSaveLyrics(formatted, transDraft, trlitDraft, 0L, isRtl)
                            offsetMs = 0L
                            preferSyncedView = true
                            mode = 0
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                    ) { Text("Save synced lyrics") }
                }
            }
        }
    }
}

@Composable
private fun FloatingLyricsModeBar(
    isSyncedSelected: Boolean,
    onSelectSynced: () -> Unit,
    onSelectNormal: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 6.dp,
        tonalElevation = 6.dp,
        modifier = Modifier
            .width(280.dp)
            .height(64.dp)
            .testTag("lyrics_floating_mode_bar")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp)
        ) {
            val pillWidth = maxWidth / 2
            val indicatorOffset by animateDpAsState(
                targetValue = if (isSyncedSelected) 0.dp else pillWidth,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "lyrics_mode_indicator"
            )

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(pillWidth)
                    .fillMaxHeight()
            ) {}

            Row(modifier = Modifier.fillMaxSize()) {
                val syncedTextColor by animateColorAsState(
                    targetValue = if (isSyncedSelected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "synced_label_color"
                )
                val normalTextColor by animateColorAsState(
                    targetValue = if (!isSyncedSelected) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(180),
                    label = "normal_label_color"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelectSynced() }
                        .testTag("lyrics_tab_synced"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Synced",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = syncedTextColor
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelectNormal() }
                        .testTag("lyrics_tab_normal"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Normal",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = normalTextColor
                    )
                }
            }
        }
    }
}
