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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.designsystem.ExpressiveLoadingOrb
import com.example.core.designsystem.ExpressiveScreenHeader
import com.example.core.designsystem.ExpressiveStaggerItem
import com.example.core.designsystem.ExpressiveTonalChip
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
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            ExpressiveScreenHeader(
                title = stringResource(R.string.search_title),
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            TextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = {
                    if (searchState.isSearching) ExpressiveLoadingOrb(size = 24.dp)
                    else Icon(Icons.Rounded.Search, contentDescription = null)
                },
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
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("search_query_input")
            )

            val activeChips = searchState.parsedQuery.activeChips()
            if (activeChips.isNotEmpty()) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        stringResource(R.string.search_active_filters),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeChips.forEach { chip ->
                            ExpressiveTonalChip(
                                label = chip,
                                selected = true,
                                selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                selectedContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                onClick = {}
                            )
                        }
                    }
                }
            }

            if (searchState.query.isBlank()) {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ExpressiveStaggerItem(index = 0) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                shape = MaterialTheme.shapes.extraLarge,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(
                                        Icons.Rounded.Search,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Text(stringResource(R.string.search_empty_prompt), style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        stringResource(R.string.search_empty_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }

                    if (recentSearches.isNotEmpty()) {
                        item {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Recent & Saved",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearUnsaved) { Text("Clear recent") }
                            }
                        }
                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                recentSearches.forEach { entry ->
                                    ExpressiveTonalChip(
                                        label = entry.query,
                                        selected = entry.isSaved,
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        leadingIcon = {
                                            Icon(
                                                if (entry.isSaved) Icons.Rounded.Bookmark else Icons.Rounded.History,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        onClick = { onQueryChange(entry.query) }
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            stringResource(R.string.search_syntax_label),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            syntaxExamples.forEach { ex ->
                                ExpressiveTonalChip(
                                    label = ex,
                                    selected = false,
                                    onClick = { onQueryChange(ex) },
                                    modifier = Modifier.testTag("search_chip_$ex")
                                )
                            }
                        }
                    }
                }
            } else if (searchState.results.isEmpty() && !searchState.isSearching) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.search_no_results), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            stringResource(R.string.search_no_results_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(top = 4.dp, bottom = 148.dp)) {
                    itemsIndexed(searchState.results, key = { _, track -> track.id }) { idx, track ->
                        ExpressiveStaggerItem(index = idx) {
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
    }

    inspectedTrack?.let { track ->
        TrackInfoSheet(track = track, onDismiss = { inspectedTrack = null })
    }
}
