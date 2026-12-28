package com.example.core.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.designsystem.segmentedCardShape
import com.example.core.library.tags.MultiValueConfig
import com.example.core.library.tags.MultiValueSplitter
import kotlinx.coroutines.launch

data class MultiValuePickRequest(
    val title: String,
    val subtitle: String,
    val values: List<String>,
    val icon: ImageVector = Icons.Rounded.Person,
    val onPick: (String) -> Unit
)

/**
 * Helper to split a metadata tag using the user's MultiValueConfig.
 * If more than 1 value exists, invokes [onShowPicker]; otherwise calls [onDirect] immediately.
 */
fun openMultiValueOrDirect(
    rawValue: String,
    fieldTitle: String,
    config: MultiValueConfig,
    icon: ImageVector = Icons.Rounded.Person,
    onShowPicker: (MultiValuePickRequest) -> Unit,
    onDirect: (String) -> Unit
) {
    val split = if (config.enabled) {
        MultiValueSplitter.split(rawValue, config).filter { it.isNotBlank() }.distinctBy { it.lowercase() }
    } else {
        listOf(rawValue.trim()).filter { it.isNotBlank() }
    }
    when {
        split.isEmpty() -> onDirect(rawValue.trim())
        split.size == 1 -> onDirect(split.first())
        else -> onShowPicker(
            MultiValuePickRequest(
                title = "Choose $fieldTitle",
                subtitle = "Multiple values found in tag metadata",
                values = split,
                icon = icon,
                onPick = onDirect
            )
        )
    }
}

/**
 * Expressive bouncy dialog asking the user which separated artist / genre / composer to open.
 */
@Composable
fun MultiValuePickerDialog(
    request: MultiValuePickRequest,
    onDismiss: () -> Unit
) {
    val scale = remember(request) { Animatable(0.84f) }
    val alpha = remember(request) { Animatable(0f) }

    LaunchedEffect(request) {
        launch {
            scale.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
        launch {
            alpha.animateTo(
                1f,
                animationSpec = spring(
                    dampingRatio = 0.9f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    this.alpha = alpha.value
                }
                .testTag("multi_value_picker_dialog")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = request.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = request.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = request.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    itemsIndexed(request.values, key = { idx, v -> "${idx}_$v" }) { idx, value ->
                        Surface(
                            shape = segmentedCardShape(idx, request.values.size, outerCorner = 20.dp, innerCorner = 8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            onClick = {
                                onDismiss()
                                request.onPick(value)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("multi_value_item_$idx")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when (request.icon) {
                                        Icons.Rounded.Category -> Icons.Rounded.Category
                                        Icons.Rounded.MusicNote -> Icons.Rounded.MusicNote
                                        else -> Icons.Rounded.Person
                                    },
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss, modifier = Modifier.testTag("multi_value_cancel")) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
