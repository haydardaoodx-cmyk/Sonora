package com.example.feature.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.core.designsystem.SonoraExpressiveShapes

private data class TourStep(
    val title: String,
    val body: String,
    val hint: String,
    val icon: ImageVector
)

private val SONORA_TOUR_STEPS = listOf(
    TourStep(
        title = "Welcome to Sonora",
        body = "Your offline music library with live artwork colors, fast local indexing, and zero clutter.",
        hint = "Tip: Long-press any song to multi-select, queue, favorite, or tag in bulk.",
        icon = Icons.Rounded.AutoAwesome
    ),
    TourStep(
        title = "Mini Player & Now Playing",
        body = "Tap or swipe up the mini player to expand smoothly into Now Playing with bouncy controls.",
        hint = "Tip: Tap the brush icon inside Now Playing to switch between 10 expressive designs.",
        icon = Icons.Rounded.Brush
    ),
    TourStep(
        title = "Folders & Smart Explorer",
        body = "Grant optional All Files Access in Folders & filters to browse only folders containing music and cache thumbnails in Music/.thumbnail.",
        hint = "Tip: Sonora preserves all ratings, moods, notes, and playlists across every rescan.",
        icon = Icons.Rounded.FolderOpen
    ),
    TourStep(
        title = "Playlists & Lockable Order",
        body = "Create manual or live smart playlists with custom covers or dynamic 2×2 art collages.",
        hint = "Tip: Unlock custom order to drag-reorder safely, and tap ⋮ for Play, Rename, Pin & Delete.",
        icon = Icons.Rounded.LibraryMusic
    ),
    TourStep(
        title = "Synced Lyrics & Tag Picker",
        body = "Read sidecar .lrc and embedded lyrics automatically, with synced/normal toggle and tap-to-seek.",
        hint = "Tip: Multi-artist or multi-genre links open a quick picker right over Now Playing.",
        icon = Icons.Rounded.Lyrics
    )
)

/**
 * Interactive first-launch Material 3 Expressive tour guide overlay.
 * Shown once automatically after onboarding and replayable anytime from Settings.
 */
@Composable
fun SonoraTourGuideOverlay(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    val step = SONORA_TOUR_STEPS[stepIndex]
    val isLast = stepIndex == SONORA_TOUR_STEPS.lastIndex
    val cs = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .fillMaxSize()
            .zIndex(200f)
            .background(Color.Black.copy(alpha = 0.56f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .padding(20.dp)
            .testTag("tour_guide_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(32.dp),
            color = cs.surfaceContainerHigh,
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Quick tour · ${stepIndex + 1}/${SONORA_TOUR_STEPS.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.primary
                    )
                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.testTag("tour_skip_button")
                    ) {
                        Text("Skip")
                    }
                }

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val slide = spring<androidx.compose.ui.unit.IntOffset>(
                            dampingRatio = Spring.DampingRatioLowBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                        (slideInHorizontally(slide) { it / 3 } + scaleIn(initialScale = 0.9f) + fadeIn())
                            .togetherWith(slideOutHorizontally { -it / 3 } + scaleOut(targetScale = 0.94f) + fadeOut())
                    },
                    label = "tour_step"
                ) { s ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(88.dp)
                                .clip(SonoraExpressiveShapes.Cookie9Shape)
                                .background(cs.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = s.icon,
                                contentDescription = null,
                                tint = cs.onPrimaryContainer,
                                modifier = Modifier.size(40.dp)
                            )
                        }

                        Text(
                            text = s.title,
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = cs.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = s.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = cs.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = cs.secondaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TouchApp,
                                    contentDescription = null,
                                    tint = cs.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = s.hint,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                // Animated step dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SONORA_TOUR_STEPS.indices.forEach { i ->
                        val active = i == stepIndex
                        val w by animateDpAsState(
                            targetValue = if (active) 24.dp else 8.dp,
                            animationSpec = spring(dampingRatio = 0.65f, stiffness = 450f),
                            label = "tour_dot"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(w)
                                .clip(CircleShape)
                                .background(if (active) cs.primary else cs.outlineVariant)
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (stepIndex > 0) {
                        FilledTonalButton(
                            onClick = { stepIndex-- },
                            shape = CircleShape,
                            modifier = Modifier.weight(1f).height(50.dp)
                        ) {
                            Text("Back")
                        }
                    }
                    Button(
                        onClick = {
                            if (isLast) onFinish() else stepIndex++
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag(if (isLast) "tour_done_button" else "tour_next_button")
                    ) {
                        Text(if (isLast) "Get started" else "Next", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
