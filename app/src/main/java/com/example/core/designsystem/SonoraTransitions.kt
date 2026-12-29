package com.example.core.designsystem

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer

/**
 * Smooth, distortion-free Now Playing artwork transition:
 * - Strictly drives slide + slight scale (0.92f) + fade inside graphicsLayer only.
 * - NO outer stationary shape clip (each cover applies the user's shared artwork shape individually
 *   so moving covers never get squashed into lens shapes).
 * - Rapid skipping retargets smoothly without queued lag.
 * - Optional [dragOffsetProvider] enables real-time finger drag on horizontal swipes.
 */
@Composable
fun <T> SonoraTrackTransition(
    targetKey: String,
    targetItem: T,
    transitionId: TrackTransitionId,
    forwardDirection: Boolean,
    modifier: Modifier = Modifier,
    frameShape: Shape? = null, // Intentionally unused on outer parent to prevent lens clipping
    dragOffsetProvider: (() -> Float)? = null,
    content: @Composable (T) -> Unit
) {
    val reduceMotion = SonoraTheme.tokens.motion.reduceMotion
    val progress = remember { Animatable(1f) }
    var outgoingItem by remember { mutableStateOf<T?>(null) }
    var incomingKey by remember { mutableStateOf(targetKey) }
    var incomingItem by remember { mutableStateOf(targetItem) }
    var activeDir by remember { mutableFloatStateOf(if (forwardDirection) 1f else -1f) }

    LaunchedEffect(targetKey) {
        if (targetKey != incomingKey) {
            outgoingItem = incomingItem
            incomingKey = targetKey
            incomingItem = targetItem
            activeDir = if (forwardDirection) 1f else -1f
            if (reduceMotion) {
                progress.snapTo(1f)
                outgoingItem = null
            } else {
                progress.snapTo(0f)
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing)
                )
                outgoingItem = null
            }
        }
    }
    if (targetKey == incomingKey && incomingItem != targetItem) {
        incomingItem = targetItem
    }

    Box(modifier = modifier) {
        val out = outgoingItem
        val dir = activeDir

        if (out != null && progress.value < 1f) {
            Box(
                modifier = Modifier.graphicsLayer {
                    val p = progress.value.coerceIn(0f, 1f)
                    val w = size.width.coerceAtLeast(1f)
                    val travel = w * 0.88f
                    val dragX = dragOffsetProvider?.invoke() ?: 0f
                    translationX = -travel * p * dir + dragX
                    val s = 1f - 0.08f * p
                    scaleX = s
                    scaleY = s
                    alpha = (1f - p * 1.15f).coerceIn(0f, 1f)
                }
            ) {
                content(out)
            }
        }

        Box(
            modifier = Modifier.graphicsLayer {
                val p = progress.value.coerceIn(0f, 1f)
                val w = size.width.coerceAtLeast(1f)
                val dragX = dragOffsetProvider?.invoke() ?: 0f
                if (out == null || p >= 1f) {
                    val dragFrac = (kotlin.math.abs(dragX) / w).coerceIn(0f, 1f)
                    translationX = dragX
                    val s = 1f - 0.06f * dragFrac
                    scaleX = s
                    scaleY = s
                    alpha = 1f - 0.25f * dragFrac
                } else {
                    val travel = w * 0.88f
                    translationX = travel * (1f - p) * dir + dragX
                    val s = 0.92f + 0.08f * p
                    scaleX = s
                    scaleY = s
                    alpha = (p * 1.15f).coerceIn(0f, 1f)
                }
            }
        ) {
            content(incomingItem)
        }
    }
}

/**
 * Helper modifier adding subtle 3D rotation hint during artwork transitions without clipping halos.
 */
fun Modifier.sonoraArtTilt(rotationYDeg: Float = 0f, rotationZDeg: Float = 0f): Modifier =
    this.graphicsLayer {
        rotationY = rotationYDeg
        rotationZ = rotationZDeg
        cameraDistance = 12f * density
    }
