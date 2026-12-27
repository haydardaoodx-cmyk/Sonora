package com.example.core.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState

/**
 * Legacy helper routed cleanly through [sonoraGlass] so every surface across the app
 * respects the active Glass style, clips strictly with zero halos, and carries the 1dp edge highlight.
 */
@Composable
fun Modifier.sonoraHazeSurface(
    hazeState: HazeState? = LocalSonoraHazeState.current,
    blurRadius: Dp = 22.dp,
    tintColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tintAlpha: Float = 0.68f,
    fallbackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(24.dp)
): Modifier {
    val active = SonoraTheme.tokens.themeConfig.glass
    val merged = if (!enabled) {
        active.copy(style = GlassStyle.SOLID_TONAL)
    } else {
        active.copy(
            radiusDp = active.radiusDp.coerceAtLeast(blurRadius.value * 0.6f),
            tintAlpha = active.tintAlpha
        )
    }
    return this.sonoraGlass(
        shape = shape,
        config = merged,
        tintColor = if (enabled) tintColor else fallbackColor,
        hazeState = hazeState
    )
}
