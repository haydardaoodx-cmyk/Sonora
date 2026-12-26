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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.core.library.data.db.LyricsEntity
import com.example.core.ui.FormatUtils

/**
 * Synced LRC lyrics viewer with RTL support, translation/transliteration,
 * timing offset nudging, interactive tap-to-stamp Sync Editor, and styled Share action.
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
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var mode by remember { mutableIntStateOf(0) } // 0 = Read, 1 = Edit, 2 = Sync Tapper
    var lrcDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.lrcContent.orEmpty()) }
    var transDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.translationContent.orEmpty()) }
    var trlitDraft by remember(savedLyrics) { mutableStateOf(savedLyrics?.transliterationContent.orEmpty()) }
    var offsetMs by remember(savedLyrics) { mutableLongStateOf(savedLyrics?.offsetMs ?: 0L) }
    var isRtl by remember(savedLyrics) { mutableStateOf(savedLyrics?.isRtl ?: false) }
    var showTranslation by remember { mutableStateOf(true) }
    var statusMsg by remember { mutableStateOf<String?>(null) }

    val parsedLines = remember(lrcDraft, transDraft, trlitDraft, offsetMs) {
        LrcParser.parse(lrcDraft, transDraft, trlitDraft, offsetMs)
    }
    val autoRtl = remember(lrcDraft, isRtl) { isRtl || LrcParser.isMostlyRtl(lrcDraft) }
    val activeIdx = remember(parsedLines, positionMs) { LrcParser.activeLineIndex(parsedLines, positionMs) }

    var syncLines by remember(lrcDraft) {
        mutableStateOf(parsedLines.ifEmpty { lrcDraft.lines().filter { it.isNotBlank() }.map { LyricLine(0L, it.trim()) } })
    }
    var syncCursor by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeIdx, mode) {
        if (mode == 0 && activeIdx >= 0 && activeIdx < parsedLines.size) {
            listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
        }
    }

    val importLrc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
            }.onSuccess { raw ->
                lrcDraft = raw
                isRtl = LrcParser.isMostlyRtl(raw)
                statusMsg = "Imported .lrc file"
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(title.ifBlank { "Lyrics" }, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        if (artist.isNotBlank()) Text(artist, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("lyrics_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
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
                FilterChip(mode == 0, { mode = 0 }, label = { Text("Synced") })
                FilterChip(mode == 1, { mode = 1 }, label = { Text("Edit") }, leadingIcon = { Icon(Icons.Rounded.Edit, null) })
                FilterChip(mode == 2, {
                    mode = 2
                    syncCursor = 0
                    syncLines = parsedLines.ifEmpty { lrcDraft.lines().filter { it.isNotBlank() }.map { LyricLine(0L, it.trim()) } }
                }, label = { Text("Sync") }, leadingIcon = { Icon(Icons.Rounded.TouchApp, null) })
                FilterChip(autoRtl, { isRtl = !isRtl }, label = { Text("RTL") })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                AssistChip(onClick = { offsetMs -= 250L }, label = { Text("-0.25s") })
                Text("${offsetMs}ms", style = MaterialTheme.typography.labelSmall)
                AssistChip(onClick = { offsetMs += 250L }, label = { Text("+0.25s") })
                if (transDraft.isNotBlank() || trlitDraft.isNotBlank()) {
                    FilterChip(showTranslation, { showTranslation = !showTranslation }, label = { Text("Trans.") })
                }
            }
            statusMsg?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) }
            Spacer(Modifier.height(6.dp))

            when (mode) {
                0 -> {
                    val dir = if (autoRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                    CompositionLocalProvider(LocalLayoutDirection provides dir) {
                        if (parsedLines.isEmpty()) {
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("No offline lyrics stored for this track.", style = MaterialTheme.typography.titleMedium)
                                    Text("Import a local .lrc file or paste lyrics in the Edit tab. Online lyrics fetch stays OFF by default.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        } else {
                            LazyColumn(state = listState, contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                itemsIndexed(parsedLines) { idx, line ->
                                    val active = idx == activeIdx
                                    Column(
                                        modifier = Modifier.fillMaxWidth().clickable { onSeekTo(line.timeMs) }.padding(vertical = 4.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = line.text,
                                            style = if (active) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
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
                                    m[syncCursor] = curLine.copy(timeMs = positionMs)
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
