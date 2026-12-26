package com.example.feature.tags

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.library.data.db.TrackEntity
import com.example.core.library.playlists.RuleComparison
import com.example.core.library.playlists.RuleField
import com.example.core.library.playlists.RuleOperator
import com.example.core.library.playlists.SmartPlaylistEngine
import com.example.core.library.playlists.SmartPlaylistSpec
import com.example.core.library.playlists.SmartRuleCondition
import com.example.core.library.playlists.SmartRuleGroup

/**
 * Visual Smart Playlist Builder supporting nested AND/OR/NOT rule groups,
 * built-in presets, sort/limit controls, and live matching preview.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmartPlaylistBuilderScreen(
    allTracks: List<TrackEntity>,
    evaluateSpec: suspend (SmartPlaylistSpec, List<TrackEntity>) -> List<TrackEntity>,
    onSaveSmartPlaylist: (name: String, spec: SmartPlaylistSpec) -> Unit,
    onPlayPreview: (List<TrackEntity>) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    var name by remember { mutableStateOf("My Smart Mix") }
    var spec by remember {
        mutableStateOf(
            SmartPlaylistSpec(
                root = SmartRuleGroup(
                    operator = RuleOperator.AND,
                    conditions = listOf(SmartRuleCondition(RuleField.FORMAT, RuleComparison.CONTAINS, "flac"))
                ),
                sortBy = "added_desc",
                limit = 50
            )
        )
    }
    var preview by remember { mutableStateOf<List<TrackEntity>>(emptyList()) }
    var savedMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(spec, allTracks) {
        preview = evaluateSpec(spec, allTracks)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text("Smart Playlist Builder") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("smart_builder_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("Quick Presets", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SmartPlaylistEngine.builtInPresets().forEach { (presetName, presetSpec) ->
                        AssistChip(onClick = { name = presetName; spec = presetSpec }, label = { Text(presetName) })
                    }
                }
            }
            item {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Playlist name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Match:", style = MaterialTheme.typography.labelMedium)
                    RuleOperator.entries.forEach { op ->
                        FilterChip(
                            selected = spec.root.operator == op,
                            onClick = { spec = spec.copy(root = spec.root.copy(operator = op)) },
                            label = { Text(op.label) }
                        )
                    }
                }
            }
            spec.root.conditions.forEachIndexed { idx, cond ->
                item(key = "cond_$idx") {
                    ConditionRow(
                        condition = cond,
                        onUpdate = { next ->
                            val list = spec.root.conditions.toMutableList()
                            list[idx] = next
                            spec = spec.copy(root = spec.root.copy(conditions = list))
                        },
                        onRemove = {
                            val list = spec.root.conditions.toMutableList()
                            list.removeAt(idx)
                            spec = spec.copy(root = spec.root.copy(conditions = list))
                        }
                    )
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val next = spec.root.conditions + SmartRuleCondition(RuleField.ARTIST, RuleComparison.CONTAINS, "")
                            spec = spec.copy(root = spec.root.copy(conditions = next))
                        }
                    ) {
                        Icon(Icons.Rounded.Add, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Add Rule")
                    }
                    OutlinedButton(
                        onClick = {
                            val sub = SmartRuleGroup(
                                operator = RuleOperator.NOT,
                                conditions = listOf(SmartRuleCondition(RuleField.GENRE, RuleComparison.CONTAINS, "podcast"))
                            )
                            spec = spec.copy(root = spec.root.copy(subgroups = spec.root.subgroups + sub))
                        }
                    ) {
                        Text("Add NOT Group")
                    }
                }
            }
            if (spec.root.subgroups.isNotEmpty()) {
                item {
                    Text("${spec.root.subgroups.size} nested group(s) active", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSaveSmartPlaylist(name.ifBlank { "Smart Mix" }, spec)
                            savedMsg = "Saved smart playlist '$name'"
                        },
                        modifier = Modifier.weight(1f).testTag("smart_save_btn")
                    ) {
                        Icon(Icons.Rounded.Save, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Save (${preview.size})")
                    }
                    OutlinedButton(
                        onClick = { onPlayPreview(preview) },
                        enabled = preview.isNotEmpty()
                    ) {
                        Icon(Icons.Rounded.PlayArrow, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Play")
                    }
                }
            }
            savedMsg?.let { msg -> item { Text(msg, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary) } }
            item { HorizontalDivider() }
            item {
                Text("Live Preview (${preview.size} matches)", style = MaterialTheme.typography.titleSmall)
            }
            items(preview.take(25), key = { it.id }) { t ->
                Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(t.title, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            Text("${t.artist} · ${t.formatExtension.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConditionRow(
    condition: SmartRuleCondition,
    onUpdate: (SmartRuleCondition) -> Unit,
    onRemove: () -> Unit
) {
    var fieldOpen by remember { mutableStateOf(false) }
    var cmpOpen by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                AssistChip(onClick = { fieldOpen = true }, label = { Text(condition.field.label) })
                DropdownMenu(expanded = fieldOpen, onDismissRequest = { fieldOpen = false }) {
                    RuleField.entries.forEach { f ->
                        DropdownMenuItem(text = { Text(f.label) }, onClick = { onUpdate(condition.copy(field = f)); fieldOpen = false })
                    }
                }
                AssistChip(onClick = { cmpOpen = true }, label = { Text(condition.comparison.label) })
                DropdownMenu(expanded = cmpOpen, onDismissRequest = { cmpOpen = false }) {
                    RuleComparison.entries.forEach { c ->
                        DropdownMenuItem(text = { Text(c.label) }, onClick = { onUpdate(condition.copy(comparison = c)); cmpOpen = false })
                    }
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onRemove) { Icon(Icons.Rounded.Close, contentDescription = "Remove rule") }
            }
            if (condition.comparison != RuleComparison.IS_TRUE && condition.comparison != RuleComparison.IS_FALSE) {
                OutlinedTextField(
                    value = condition.value,
                    onValueChange = { onUpdate(condition.copy(value = it)) },
                    label = { Text("Value") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
