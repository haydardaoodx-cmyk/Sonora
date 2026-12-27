package com.example.core.designsystem

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs

/**
 * Animated track artwork switcher supporting all 8 distinct transitions + Random,
 * respecting next/previous direction and system reduce-motion settings.
 */
@Composable
fun <T> SonoraTrackTransition(
    targetKey: T,
    transitionId: TrackTransitionId,
    forwardDirection: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit
) {
    val reduceMotion = SonoraTheme.tokens.motion.reduceMotion
    val resolved = remember(targetKey, transitionId) {
        if (transitionId == TrackTransitionId.RANDOM) {
            val concrete = TrackTransitionId.concrete
            val idx = abs(targetKey.hashCode()) % concrete.size
            concrete[idx]
        } else {
            transitionId
        }
    }
    val dir = if (forwardDirection) 1 else -1

    AnimatedContent(
        targetState = targetKey,
        modifier = modifier,
        label = "track_transition_${resolved.id}",
        transitionSpec = {
            if (reduceMotion) {
                (fadeIn(tween(120)) togetherWith fadeOut(tween(120))).using(SizeTransform(clip = false))
            } else {
                buildTrackTransform(resolved, dir).using(SizeTransform(clip = false))
            }
        }
    ) { state ->
        content(state)
    }
}

private fun buildTrackTransform(id: TrackTransitionId, dir: Int): ContentTransform = when (id) {
    TrackTransitionId.SLIDE -> {
        (slideInHorizontally(spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)) { it * dir / 2 } + fadeIn(tween(260))) togetherWith
            (slideOutHorizontally(spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMedium)) { -it * dir / 2 } + fadeOut(tween(200)))
    }

    TrackTransitionId.CUBE -> {
        (slideInHorizontally(tween(380)) { (it * 0.65f * dir).toInt() } +
            scaleIn(tween(380), initialScale = 0.78f, transformOrigin = TransformOrigin(if (dir > 0) 0f else 1f, 0.5f)) +
            fadeIn(tween(260))) togetherWith
            (slideOutHorizontally(tween(360)) { (-it * 0.65f * dir).toInt() } +
                scaleOut(tween(360), targetScale = 0.78f, transformOrigin = TransformOrigin(if (dir > 0) 1f else 0f, 0.5f)) +
                fadeOut(tween(220)))
    }

    TrackTransitionId.FLIP -> {
        (scaleIn(tween(360), initialScale = 0.65f) + fadeIn(tween(240))) togetherWith
            (scaleOut(tween(300), targetScale = 0.65f) + fadeOut(tween(180)))
    }

    TrackTransitionId.SHAPE_MORPH -> {
        (scaleIn(spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow), initialScale = 0.55f) + fadeIn(tween(280))) togetherWith
            (scaleOut(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium), targetScale = 1.15f) + fadeOut(tween(220)))
    }

    TrackTransitionId.ZOOM_THROUGH -> {
        (scaleIn(tween(360), initialScale = if (dir > 0) 0.72f else 1.28f) + fadeIn(tween(280))) togetherWith
            (scaleOut(tween(320), targetScale = if (dir > 0) 1.28f else 0.72f) + fadeOut(tween(220)))
    }

    TrackTransitionId.CARD_TOSS -> {
        (slideInHorizontally(spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) { (it * 0.85f * dir).toInt() } +
            scaleIn(tween(340), initialScale = 0.84f) + fadeIn(tween(240))) togetherWith
            (slideOutHorizontally(tween(300)) { (-it * dir) } +
                scaleOut(tween(300), targetScale = 0.76f) + fadeOut(tween(220)))
    }

    TrackTransitionId.VINYL_SWAP -> {
        (slideInHorizontally(spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessLow)) { (it * dir) } +
            fadeIn(tween(320))) togetherWith
            (slideOutHorizontally(tween(320)) { (-it * 0.45f * dir).toInt() } +
                scaleOut(tween(320), targetScale = 0.82f) + fadeOut(tween(260)))
    }

    TrackTransitionId.DISSOLVE, TrackTransitionId.RANDOM -> {
        (fadeIn(tween(420)) + scaleIn(tween(420), initialScale = 1.06f)) togetherWith
            (fadeOut(tween(380)) + scaleOut(tween(380), targetScale = 0.94f))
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
