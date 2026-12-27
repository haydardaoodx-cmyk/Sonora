package com.example.feature.more

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.BackgroundLayerStyle
import com.example.core.designsystem.BlurStyle
import com.example.core.designsystem.ExpressiveTonalChip
import com.example.core.designsystem.SonoraAnimatedBackground
import com.example.core.designsystem.SongCardConfig
import com.example.core.designsystem.SongCardStyle
import com.example.core.library.data.db.TrackEntity
import com.example.core.ui.TrackListItem

/**
 * Interactive Theme Studio pickers for Stage B (Song Card Designer) and
 * Stage D (14 Animated Backgrounds + 8 Blur/Glass Styles).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SongCardDesignerSection(
    config: SongCardConfig,
    onChange: (SongCardConfig) -> Unit
) {
    val sampleTrack = TrackEntity(
        id = 42L,
        contentUri = "",
        mediaStoreId = 42L,
        displayName = "Midnight_Resonance.flac",
        title = "Midnight Resonance",
        artist = "Sonora Ensemble",
        albumArtist = "Sonora Ensemble",
        album = "Acoustic Sessions",
        albumId = null,
        genre = "Ambient",
        composer = "",
        year = 2026,
        trackNumber = 3,
        discNumber = 1,
        durationMs = 248_000L,
        sizeBytes = 32_000_000L,
        mimeType = "audio/flac",
        formatExtension = "flac",
        bitrateKbps = 1042,
        sampleRateHz = 96_000,
        bitDepth = 24,
        folderPath = "/Music/Acoustic",
        folderName = "Acoustic",
        filePath = "",
        dateAddedEpochSec = 0L,
        lastModifiedMs = 0L,
        fingerprint = "preview_fp",
        normalizedSearchText = "midnight resonance"
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Live Preview", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TrackListItem(
            track = sampleTrack,
            isCurrent = true,
            isFavorite = true,
            onToggleFavorite = {},
            onPlayClick = {},
            onPlayNext = {},
            onAddToQueue = {},
            onShowInfo = {}
        )

        Text("Card Style (8 Presets)", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SongCardStyle.entries.forEach { st ->
                ExpressiveTonalChip(
                    label = st.label,
                    selected = config.style == st,
                    onClick = { onChange(config.copy(style = st)) }
                )
            }
        }

        Text("Artwork Size: ${config.artworkSizeDp.toInt()} dp", style = MaterialTheme.typography.labelSmall)
        Slider(
            value = config.artworkSizeDp,
            onValueChange = { onChange(config.copy(artworkSizeDp = it)) },
            valueRange = 36f..76f
        )

        Text("Visible Elements", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ToggleFieldChip("Artwork", config.showArtwork) { onChange(config.copy(showArtwork = it)) }
            ToggleFieldChip("Artist", config.showArtist) { onChange(config.copy(showArtist = it)) }
            ToggleFieldChip("Album", config.showAlbum) { onChange(config.copy(showAlbum = it)) }
            ToggleFieldChip("Year", config.showYear) { onChange(config.copy(showYear = it)) }
            ToggleFieldChip("Duration", config.showDuration) { onChange(config.copy(showDuration = it)) }
            ToggleFieldChip("Hi-Res Badge", config.showQualityBadge) { onChange(config.copy(showQualityBadge = it)) }
            ToggleFieldChip("Bitrate", config.showBitrate) { onChange(config.copy(showBitrate = it)) }
            ToggleFieldChip("Track #", config.showTrackNumber) { onChange(config.copy(showTrackNumber = it)) }
            ToggleFieldChip("Favorite Icon", config.showFavorite) { onChange(config.copy(showFavorite = it)) }
            ToggleFieldChip("Accent Bar", config.showAccentBar) { onChange(config.copy(showAccentBar = it)) }
            ToggleFieldChip("Dividers", config.showDivider) { onChange(config.copy(showDivider = it)) }
        }
    }
}

@Composable
private fun ToggleFieldChip(label: String, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    ExpressiveTonalChip(
        label = label,
        selected = enabled,
        onClick = { onToggle(!enabled) }
    )
}

@Composable
fun BackgroundLayerPicker(
    selected: BackgroundLayerStyle,
    blurStyle: BlurStyle,
    reduceMotion: Boolean,
    animationSpeed: Float,
    onSelect: (BackgroundLayerStyle) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(BackgroundLayerStyle.entries, key = { it.id }) { style ->
            val isSel = style == selected
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .width(96.dp)
                    .height(114.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .then(
                        if (isSel) Modifier.border(2.5.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(18.dp))
                        else Modifier
                    )
                    .clickable { onSelect(style) }
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SonoraAnimatedBackground(
                        style = style,
                        blurStyle = blurStyle,
                        isPlaying = true,
                        reduceMotion = reduceMotion,
                        animationSpeed = animationSpeed,
                        primary = MaterialTheme.colorScheme.primary,
                        secondary = MaterialTheme.colorScheme.secondary,
                        tertiary = MaterialTheme.colorScheme.tertiary,
                        background = MaterialTheme.colorScheme.background
                    )
                    if (isSel) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(20.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.52f),
                        shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
                        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    ) {
                        Text(
                            text = style.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BlurStylePicker(
    selected: BlurStyle,
    onSelect: (BlurStyle) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        BlurStyle.entries.forEach { style ->
            ExpressiveTonalChip(
                label = style.label,
                selected = style == selected,
                selectedContainerColor = MaterialTheme.colorScheme.tertiary,
                selectedContentColor = MaterialTheme.colorScheme.onTertiary,
                onClick = { onSelect(style) }
            )
        }
    }
}
