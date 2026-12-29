package com.example.feature.companion

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.core.companion.LrcParser
import com.example.core.companion.LyricLine
import com.example.core.companion.LyricsLoader
import com.example.core.designsystem.sonoraAmbientBackground
import com.example.core.library.data.db.LyricsEntity
import com.example.core.ui.FormatUtils
import kotlinx.coroutines.launch

/**
 * Synced LRC lyrics viewer with:
 * - Automatic embedded TagLib lyrics reading (USLT, LYRICS, UNSYNCEDLYRICS, ©lyr, SYLT)
 * - Sidecar .lrc/.txt loading via user-picked SAF folder (ACTION_OPEN_DOCUMENT_TREE, persisted)
 * - Smart encoding detection including Windows-1256 Arabic + UTF-8/UTF-16
 * - Synced highlighting with tap-to-seek, [offset:±N] header support, and plain-text fallback
 * - Manual file picker, edit, and tap-to-stamp sync modes
 */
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
    lyricsFolderTreeUri: String = "",
    onLyricsFolderSelected: (String) -> Unit = {},
    preferLrcOverEmbedded: Boolean = true
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var mode by remember { mutableIntStateOf(0) } // 0 = Read, 1 = Edit, 2 = Sync Tapper
    var preferSyncedView by remember { mutableStateOf(true) }
    var loadedBundle by remember { mutableStateOf<com.example.core.companion.LyricsBundle?>(null) }
    var lrcDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.lrcContent.orEmpty()) }
    var transDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.translationContent.orEmpty()) }
    var trlitDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.transliterationContent.orEmpty()) }
    var offsetMs by remember(savedLyrics) { mutableLongStateOf(savedLyrics?.offsetMs ?: 0L) }
    var isRtl by remember(savedLyrics) { mutableStateOf(savedLyrics?.isRtl ?: false) }
    var showTranslation by remember { mutableStateOf(true) }
    var sourceLabel by remember(savedLyrics) { mutableStateOf(if (savedLyrics != null) "Saved offline" else "") }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    // Always inspect BOTH sidecar .lrc and embedded TagLib tags so Synced/Normal can switch smartly.
    LaunchedEffect(contentUri, filePath, title, lyricsFolderTreeUri, savedLyrics?.fingerprint, preferLrcOverEmbedded) {
        val bundle = LyricsLoader.loadBundleForTrack(
            context = context,
            contentUriString = contentUri,
            filePath = filePath,
            title = title,
            safTreeUriString = lyricsFolderTreeUri,
            preferLrcOverEmbedded = preferLrcOverEmbedded
        )
        loadedBundle = bundle
        val savedText = savedLyrics?.lrcContent.orEmpty()
        val savedIsSynced = LyricsLoader.hasSyncedTimestamps(savedText)
        val lrcIsSynced = bundle.lrcFile?.let { LyricsLoader.hasSyncedTimestamps(it.content) } == true
        val shouldPreferBundle = savedText.isBlank() ||
            (!savedIsSynced && bundle.synced != null) ||
            (preferLrcOverEmbedded && lrcIsSynced && !savedIsSynced)

        if (shouldPreferBundle) {
            val chosen = if (preferSyncedView) {
                bundle.synced ?: bundle.preferred ?: bundle.plain
            } else {
                bundle.plain ?: bundle.preferred ?: bundle.synced
            }
            if (chosen != null && chosen.content.isNotBlank()) {
                lrcDraft = chosen.content
                sourceLabel = chosen.sourceLabel
                isRtl = LrcParser.isMostlyRtl(chosen.content)
                preferSyncedView = LyricsLoader.hasSyncedTimestamps(chosen.content)
                statusMsg = "Loaded from ${chosen.sourceLabel}"
            }
        } else {
            preferSyncedView = savedIsSynced
        }
    }

    val effectiveSynced = remember(savedLyrics, loadedBundle) {
        val savedSynced = savedLyrics?.lrcContent?.takeIf { LyricsLoader.hasSyncedTimestamps(it) }
        when {
            savedSynced != null -> com.example.core.companion.LoadedLyricsResult(savedSynced, "Saved offline")
            else -> loadedBundle?.synced
        }
    }
    val effectivePlain = remember(savedLyrics, loadedBundle) {
        val savedPlain = savedLyrics?.lrcContent?.takeIf { it.isNotBlank() && !LyricsLoader.hasSyncedTimestamps(it) }
        when {
            savedPlain != null -> com.example.core.companion.LoadedLyricsResult(savedPlain, "Saved offline")
            loadedBundle?.plain != null -> loadedBundle?.plain
            savedLyrics?.lrcContent?.isNotBlank() == true -> {
                val stripped = savedLyrics.lrcContent.lineSequence()
                    .map { it.replace(Regex("\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?]"), "").trim() }
                    .filter { it.isNotEmpty() && !it.matches(Regex("^\\[[a-zA-Z]+:.*]$")) }
                    .joinToString("\n")
                if (stripped.isNotBlank()) com.example.core.companion.LoadedLyricsResult(stripped, "Saved offline (Plain view)") else null
            }
            else -> null
        }
    }

    val parsed = remember(lrcDraft, transDraft, trlitDraft, offsetMs) {
        LrcParser.parseDetailed(lrcDraft, transDraft, trlitDraft, offsetMs)
    }
    val parsedLines = parsed.lines
    val autoRtl = remember(parsed.isRtl, isRtl) { isRtl || parsed.isRtl }
    val activeIdx = remember(parsedLines, positionMs) { LrcParser.activeLineIndex(parsedLines, positionMs) }

    var syncLines by remember(lrcDraft) {
        mutableStateOf(
            parsedLines.ifEmpty { lrcDraft.lines().filter { it.isNotBlank() }.map { LyricLine(0L, it.trim(), isSynced = false) } }
        )
    }
    var syncCursor by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeIdx, mode) {
        if (mode == 0 && parsed.isSynced && activeIdx >= 0 && activeIdx < parsedLines.size) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    val importLrc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = LyricsLoader.readUriWithCharsetDetection(context, uri)
                if (loaded != null) {
                    lrcDraft = loaded.content
                    sourceLabel = loaded.sourceLabel
                    isRtl = LrcParser.isMostlyRtl(loaded.content)
                    statusMsg = "Imported ${loaded.sourceLabel}"
                }
            }
        }
    }

    val pickLyricsFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri: Uri? ->
        if (treeUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    treeUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onLyricsFolderSelected(treeUri.toString())
            statusMsg = "Lyrics folder granted — scanning for sidecar .lrc files"
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize().sonoraAmbientBackground(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                title = {
                    Column {
                        Text(title.ifBlank { "Lyrics" }, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        val sub = listOfNotNull(
                            artist.takeIf { it.isNotBlank() },
                            sourceLabel.takeIf { it.isNotBlank() }
                        ).joinToString(" · ")
                        if (sub.isNotBlank()) {
                            Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("lyrics_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { pickLyricsFolder.launch(null) }) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = "Pick lyrics folder")
                    }
                    IconButton(onClick = { importLrc.launch(arrayOf("text/*", "*/*")) }) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = "Import LRC")
                    }
                    IconButton(onClick = {
                        val excerpt = parsedLines.getOrNull(activeIdx)?.text
                            ?: parsedLines.take(3).joinToString("\n") { it.text }
                        val shareText = "$excerpt\n\n— $title · $artist"
                        context.startActivity(
                            Intent.createChooser(
                                Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText),
                                "Share lyric card"
                            )
                        )
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share lyrics")
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(
                    selected = mode == 0 && preferSyncedView,
                    onClick = {
                        mode = 0
                        preferSyncedView = true
                        effectiveSynced?.let {
                            lrcDraft = it.content
                            sourceLabel = it.sourceLabel
                            isRtl = LrcParser.isMostlyRtl(it.content)
                            statusMsg = "Synced · ${it.sourceLabel}"
                        } ?: run {
                            statusMsg = "No synced timestamps found in .lrc or tags"
                        }
                    },
                    label = { Text("Synced") },
                    modifier = Modifier.testTag("lyrics_tab_synced")
                )
                FilterChip(
                    selected = mode == 0 && !preferSyncedView,
                    onClick = {
                        mode = 0
                        preferSyncedView = false
                        effectivePlain?.let {
                            lrcDraft = it.content
                            sourceLabel = it.sourceLabel
                            isRtl = LrcParser.isMostlyRtl(it.content)
                            statusMsg = "Normal · ${it.sourceLabel}"
                        } ?: run {
                            statusMsg = "No plain lyrics found"
                        }
                    },
                    label = { Text("Normal") },
                    modifier = Modifier.testTag("lyrics_tab_normal")
                )
                FilterChip(mode == 1, { mode = 1 }, label = { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) })
                FilterChip(mode == 2, {
                    mode = 2
                    syncCursor = 0
                    syncLines = parsedLines.ifEmpty { lrcDraft.lines().filter { it.isNotBlank() }.map { LyricLine(0L, it.trim(), isSynced = false) } }
                }, label = { Text("Sync") }, leadingIcon = { Icon(Icons.Rounded.TouchApp, null) })
                FilterChip(autoRtl, { isRtl = !isRtl }, label = { Text("RTL") })
            }
            if (parsed.isSynced) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    AssistChip(onClick = { offsetMs -= 250L }, label = { Text("-0.25s") })
                    val totalOff = offsetMs + parsed.embeddedOffsetMs
                    Text("Offset ${totalOff}ms", style = MaterialTheme.typography.labelSmall)
                    AssistChip(onClick = { offsetMs += 250L }, label = { Text("+0.25s") })
                    if (transDraft.isNotBlank() || trlitDraft.isNotBlank()) {
                        FilterChip(showTranslation, { showTranslation = !showTranslation }, label = { Text("Trans.") })
                    }
                }
            }
            statusMsg?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.height(6.dp))

            when (mode) {
                0 -> {
                    val dir = if (autoRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    CompositionLocalProvider(LocalLayoutDirection provides dir) {
                        if (parsedLines.isEmpty()) {
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(24.dp), modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("No lyrics found for this track.", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Android's audio permission does not grant access to sidecar .lrc files. Grant your music/lyrics folder once so Sonora loads matching .lrc files automatically, or pick a file manually.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { pickLyricsFolder.launch(null) }) {
                                            Icon(Icons.Rounded.FolderOpen, null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(if (lyricsFolderTreeUri.isBlank()) "Grant .lrc folder" else "Change folder")
                                        }
                                        OutlinedButton(onClick = { importLrc.launch(arrayOf("text/*", "*/*")) }) {
                                            Text("Pick file")
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                contentPadding = PaddingValues(vertical = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(if (parsed.isSynced) 14.dp else 10.dp)
                            ) {
                                itemsIndexed(parsedLines, key = { idx, line -> "${idx}_${line.timeMs}" }) { idx, line ->
                                    val active = parsed.isSynced && idx == activeIdx
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .then(if (line.isSynced) Modifier.clickable { onSeekTo(line.timeMs) } else Modifier)
                                            .padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = line.text,
                                            style = if (active) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                            color = when {
                                                active -> MaterialTheme.colorScheme.primary
                                                parsed.isSynced -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.56f)
                                                else -> MaterialTheme.colorScheme.onSurface
                                            },
                                            textAlign = TextAlign.Center
                                        )
                                        if (showTranslation && line.transliteration.isNotBlank()) {
                                            Text(line.transliteration, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary, textAlign = TextAlign.Center)
                                        }
                                        if (showTranslation && line.translation.isNotBlank()) {
                                            Text(line.translation, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> LazyColumn(contentPadding = PaddingValues(bottom = 120.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        OutlinedTextField(lrcDraft, { lrcDraft = it }, label = { Text("Lyrics / LRC timestamps") }, minLines = 7, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        OutlinedTextField(transDraft, { transDraft = it }, label = { Text("Translation LRC (optional)") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        OutlinedTextField(trlitDraft, { trlitDraft = it }, label = { Text("Transliteration LRC (optional)") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    }
                    item {
                        Button(
                            onClick = {
                                onSaveLyrics(lrcDraft, transDraft, trlitDraft, offsetMs, isRtl)
                                sourceLabel = "Saved offline"
                                statusMsg = "Lyrics saved offline"
                                mode = 0
                            },
                            modifier = Modifier.fillMaxWidth().testTag("lyrics_save_button")
                        ) {
                            Icon(Icons.Rounded.Save, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Save Lyrics Offline")
                        }
                    }
                }

                2 -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Playing @ ${FormatUtils.formatDuration(positionMs)} · Tap Stamp as each line starts",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    val curLine = syncLines.getOrNull(syncCursor)
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            curLine?.text ?: "All lines stamped! Save below.",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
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
                            modifier = Modifier.weight(1f)
                        ) { Text("Stamp Line") }
                        OutlinedButton(onClick = { if (syncCursor > 0) syncCursor-- }) { Text("Prev") }
                    }
                    Button(
                        onClick = {
                            val formatted = LrcParser.formatLrc(syncLines)
                            lrcDraft = formatted
                            onSaveLyrics(formatted, transDraft, trlitDraft, 0L, isRtl)
                            offsetMs = 0L
                            sourceLabel = "Saved synced"
                            statusMsg = "Saved synced LRC timestamps!"
                            mode = 0
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Synced LRC") }
                }
            }
        }
    }
}
