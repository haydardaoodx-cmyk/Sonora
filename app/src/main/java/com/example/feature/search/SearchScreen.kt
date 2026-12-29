package com.example.feature.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.designsystem.LocalSonoraHazeState
import com.example.core.designsystem.SonoraAmbientParticles
import com.example.core.library.data.db.RecentSearchEntity
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.sorting.ListSortOption
import com.example.core.library.sorting.SonoraSorter
import com.example.core.library.sorting.SortListKeys
import com.example.core.ui.SonoraEmptyState
import com.example.core.ui.SonoraSortPill
import com.example.core.ui.SonoraTrackRow
import com.example.ui.SearchUiState
import dev.chrisbanes.haze.hazeSource

@Composable
fun SearchScreen(
    searchState: SearchUiState,
    recentSearches: List<RecentSearchEntity>,
    sortOption: ListSortOption,
    particlesEnabled: Boolean,
    currentTrackId: Long?,
    bottomPadding: Dp,
    onPlayFromList: (List<TrackEntity>, Int) -> Unit,
    onPlayNext: (TrackEntity) -> Unit,
    onAddToQueue: (TrackEntity) -> Unit,
    onQueryChange: (String) -> Unit,
    onSetSort: (ListSortOption) -> Unit,
    onSaveSearch: (String) -> Unit,
    onDeleteSearch: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val hazeState = LocalSonoraHazeState.current
    val sortedResults = remember(searchState.results, sortOption) {
        SonoraSorter.sortTracks(searchState.results, sortOption)
    }

    val tokens = com.example.core.designsystem.SonoraTheme.tokens
    val heavyWeight = com.example.core.designsystem.sonoraHeavyWeight(tokens.themeConfig.fontPreset)

    Box(modifier = modifier.fillMaxSize()) {
        com.example.core.designsystem.SonoraTopLeftGlowBackdrop(
            collapseProgressProvider = { 0f },
            modifier = Modifier.align(Alignment.TopStart)
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Search",
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = 38.sp,
                        lineHeight = 42.sp,
                        fontWeight = heavyWeight,
                        letterSpacing = (-1.0).sp
                    ),
                    color = tokens.headerTitleColor
                )
                SonoraSortPill(
                    listKey = SortListKeys.SEARCH,
                    currentOption = sortOption,
                    onSelectOption = onSetSort
                )
            }

            OutlinedTextField(
                value = searchState.query,
                onValueChange = onQueryChange,
                placeholder = { Text("Songs, artists, albums, folders…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchState.query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = CircleShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("search_input")
            )

            if (searchState.isSearching) {
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 6.dp)
                )
            }

            if (searchState.query.isBlank() && recentSearches.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        items = recentSearches.take(10),
                        key = { idx, item -> "recent_${item.query}_$idx" }
                    ) { _, item ->
                        AssistChip(
                            onClick = { onQueryChange(item.query) },
                            label = { Text(item.query) },
                            trailingIcon = {
                                IconButton(onClick = { onDeleteSearch(item.query) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Remove recent search")
                                }
                            }
                        )
                    }
                }
            }

            when {
                searchState.query.isBlank() -> {
                    SonoraEmptyState(
                        title = "Find anything offline",
                        subtitle = "Instant search with typo tolerance and Arabic normalization.",
                        modifier = Modifier.weight(1f)
                    )
                }
                sortedResults.isEmpty() && !searchState.isSearching -> {
                    SonoraEmptyState(
                        title = "No matches for \"${searchState.query}\"",
                        subtitle = "Try a shorter word, artist name, or album title.",
                        modifier = Modifier.weight(1f)
                    )
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = bottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        itemsIndexed(
                            items = sortedResults,
                            key = { idx, t -> "search_${t.id}_$idx" },
                            contentType = { _, _ -> "track_row" }
                        ) { idx, track ->
                            SonoraTrackRow(
                                track = track,
                                index = idx,
                                count = sortedResults.size,
                                isPlaying = track.id == currentTrackId,
                                onClick = {
                                    onSaveSearch(searchState.query)
                                    onPlayFromList(sortedResults, idx)
                                },
                                onPlayNext = { onPlayNext(track) },
                                onAddToQueue = { onAddToQueue(track) }
                            )
                        }
                    }
                }
            }
        }
    }
}
