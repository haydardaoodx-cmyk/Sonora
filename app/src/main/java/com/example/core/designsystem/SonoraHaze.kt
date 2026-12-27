package com.example.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

/**
 * Shared [HazeState] registered by scrolling lists so mini player, floating bottom bar,
 * top bar, sort panel, and bottom sheets render real backdrop blur.
 */
val LocalSonoraHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * Applies real Haze backdrop blur (~24dp radius, 60–75% surface tint for crisp readability)
 * on capable devices, and falls back to an opaque tonal container on older devices or battery saver.
 */
@Composable
fun Modifier.sonoraHazeSurface(
    hazeState: HazeState? = LocalSonoraHazeState.current,
    blurRadius: Dp = 24.dp,
    tintColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    tintAlpha: Float = 0.70f,
    fallbackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    enabled: Boolean = true
): Modifier {
    val canBlur = SonoraTheme.tokens.canBlur
    return if (enabled && canBlur && hazeState != null) {
        this.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = tintColor,
                tint = HazeTint(tintColor.copy(alpha = tintAlpha.coerceIn(0.60f, 0.78f))),
                blurRadius = blurRadius,
                noiseFactor = 0.02f
            )
        )
    } else {
        this.background(fallbackColor)
    }
}
