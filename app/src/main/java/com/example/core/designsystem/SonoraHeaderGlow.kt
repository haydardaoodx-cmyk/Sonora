package com.example.core.designsystem

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp

/**
 * Edge-to-edge top-left tonal accent glow drawn in perceptual Oklab stops behind
 * main page titles, extending smoothly under the status bar and fading out as the user scrolls.
 */
@Composable
fun SonoraTopLeftGlowBackdrop(
    collapseProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
    headerHeight: Dp = 152.dp
) {
    val tokens = SonoraTheme.tokens
    val glowColor = tokens.headerGlowColor
    val bgColor = tokens.flatBackgroundColor
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val totalHeight = statusBarTop + headerHeight

    // Precompute Oklab stops so the radial wash never turns gray/muddy or bands
    val oklabStops = remember(glowColor, bgColor) {
        val raw = SonoraColorEngine.oklabGradientStops(
            start = glowColor,
            end = bgColor.copy(alpha = 0f),
            steps = 7
        )
        arrayOf(
            0.00f to raw[0],
            0.18f to raw[1],
            0.36f to raw[2],
            0.55f to raw[3],
            0.72f to raw[4],
            0.88f to raw[5],
            1.00f to bgColor.copy(alpha = 0f)
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(totalHeight)
            .graphicsLayer {
                val p = collapseProgressProvider().coerceIn(0f, 1f)
                alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                translationY = -p * size.height * 0.35f
            }
    ) {
        // Cover ~70% width from the top-left corner extending under the status bar
        val radius = maxOf(size.width * 0.72f, size.height * 1.18f)
        val center = Offset(x = size.width * 0.08f, y = 0f)
        drawRect(
            brush = Brush.radialGradient(
                colorStops = oklabStops,
                center = center,
                radius = radius
            )
        )
        // Soft vertical tail so bottom edge blends imperceptibly into the flat background
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color.Transparent,
                0.70f to Color.Transparent,
                1f to bgColor.copy(alpha = 0.7f)
            )
        )
    }
}

/**
 * Collapsing left-aligned main page header (~40sp heavy title, tight letter spacing,
 * tonal color with guaranteed >= 4.5:1 contrast in day and night modes).
 */
@Composable
fun SonoraMainPageHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    collapseProgress: Float = 0f,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val tokens = SonoraTheme.tokens
    val p = collapseProgress.coerceIn(0f, 1f)
    val fontSize = lerp(40.dp, 24.dp, p).value.sp
    val heavyWeight = sonoraHeavyWeight(tokens.themeConfig.fontPreset)
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val density = LocalDensity.current
    val verticalGap = with(density) { lerp(14.dp, 4.dp, p) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = topInset + 8.dp, start = 20.dp, end = 16.dp, bottom = verticalGap)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = fontSize,
                    lineHeight = fontSize * 1.08f,
                    fontWeight = heavyWeight,
                    letterSpacing = (-1.1 + 0.7 * p).sp
                ),
                color = tokens.headerTitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                content = actions
            )
        }
        if (!subtitle.isNullOrBlank() && p < 0.85f) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = tokens.headerTitleColor.copy(alpha = (0.72f * (1f - p * 1.2f)).coerceIn(0f, 0.72f)),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/**
 * Convenience container placing [SonoraTopLeftGlowBackdrop] edge-to-edge behind screen content.
 */
@Composable
fun SonoraGlowPageFrame(
    collapseProgressProvider: () -> Float = { 0f },
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .sonoraAmbientBackground()
    ) {
        SonoraTopLeftGlowBackdrop(
            collapseProgressProvider = collapseProgressProvider,
            modifier = Modifier.align(Alignment.TopStart)
        )
        content()
    }
}
