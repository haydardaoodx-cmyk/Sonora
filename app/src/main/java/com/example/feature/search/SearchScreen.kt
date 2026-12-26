package com.example.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.library.data.db.RecentSearchEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.ui.TrackInfoSheet
import com.example.core.ui.TrackListItem
import com.example.ui.SearchUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    searchState: SearchUiState,
    recentSearches: List<RecentSearchEntity>,
    currentTrackId: Long?,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onQueryChange: (String) -> Unit,
    onSaveSearch: (String, Boolean) -> Unit,
    onDeleteSearch: (String) -> Unit,
    onClearUnsaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inspectedTrack by remember { mutableStateOf<TrackEntity?>(null) }
    val syntaxExamples = listOf(
        "format:flac",
        "year:>2018",
        "artist:fairuz",
        "mood:calm",
        "tag:fav",
        "note:solo",
        "rating:4",
        "genre:jazz"
    )
    val isCurrentSaved = recentSearches.any { it.query.equals(searchState.query.trim(), true) && it.isSaved }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp).padding(top = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.search_title),
                style = MaterialTheme.typography.headlineLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (searchState.query.isNotBlank()) {
                            IconButton(onClick = { onSaveSearch(searchState.query, !isCurrentSaved) }) {
                                Icon(
                                    if (isCurrentSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = if (isCurrentSaved) "Unsave search" else "Save search",
                                    tint = if (isCurrentSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onQueryChange("") }, modifier = Modifier.testTag("search_clear_button")) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.search_clear))
                            }
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("search_query_input")
            )

            val activeChips = searchState.parsedQuery.activeChips()
            if (activeChips.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(stringResource(R.string.search_active_filters), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        activeChips.forEach { chip ->
                            AssistChip(onClick = {}, label = { Text(chip, style = MaterialTheme.typography.labelSmall) })
                        }
                    }
                }
            }

            if (searchState.query.isBlank()) {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                Text(stringResource(R.string.search_empty_prompt), style = MaterialTheme.typography.titleMedium)
                                Text(stringResource(R.string.search_empty_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    if (recentSearches.isNotEmpty()) {
                        item {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text("Recent & Saved", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                                TextButton(onClick = onClearUnsaved) { Text("Clear recent") }
                            }
                        }
                        item {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                recentSearches.forEach { entry ->
                                    AssistChip(
                                        onClick = { onQueryChange(entry.query) },
                                        label = { Text(entry.query, style = MaterialTheme.typography.labelSmall) },
                                        leadingIcon = {
                                            Icon(
                                                if (entry.isSaved) Icons.Rounded.Bookmark else Icons.Rounded.History,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { onDeleteSearch(entry.query) }) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text(stringResource(R.string.search_syntax_label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            syntaxExamples.forEach { ex ->
                                SuggestionChip(
                                    onClick = { onQueryChange(ex) },
                                    label = { Text(ex, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("search_chip_$ex")
                                )
                            }
                        }
                    }
                }
            } else if (searchState.results.isEmpty() && !searchState.isSearching) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.search_no_results), style = MaterialTheme.typography.titleMedium)
                        Text(stringResource(R.string.search_no_results_desc), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(top = 4.dp, bottom = 148.dp)) {
                    itemsIndexed(searchState.results, key = { _, track -> track.id }) { idx, track ->
                        TrackListItem(
                            track = track,
                            isCurrent = track.id == currentTrackId,
                            onPlayClick = {
                                onSaveSearch(searchState.query, isCurrentSaved)
                                onPlayFromList(searchState.results, idx)
                            },
                            onPlayNext = { onPlayNext(track) },
                            onAddToQueue = { onAddToQueue(track) },
                            onShowInfo = { inspectedTrack = track }
                        )
                    }
                }
            }
        }
    }

    inspectedTrack?.let { track ->
        TrackInfoSheet(track = track, onDismiss = { inspectedTrack = null })
    }
}
