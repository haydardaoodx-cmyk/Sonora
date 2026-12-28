package com.example.core.designsystem

import android.graphics.RuntimeShader
import android.os.Build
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

private const val DISSOLVE_AGSL = """
uniform shader content;
uniform float2 uSize;
uniform float uProgress;
uniform float uIncoming;

float hash(float2 p) {
    return fract(sin(dot(p, float2(127.1, 311.7))) * 43758.5453);
}

half4 main(float2 frag) {
    half4 col = content.eval(frag);
    float2 cell = floor(frag / 14.0);
    float n = hash(cell);
    float cutoff = uProgress;
    if (uIncoming > 0.5) {
        float mask = smoothstep(cutoff + 0.08, cutoff - 0.08, n);
        return col * half(mask);
    } else {
        float mask = smoothstep(cutoff - 0.08, cutoff + 0.08, n);
        return col * half(mask);
    }
}
"""

private class MorphProgressShape(
    private val morph: Morph,
    private val progressProvider: () -> Float
) : Shape {
    private val rawPath = android.graphics.Path()
    private val matrix = android.graphics.Matrix()

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        rawPath.rewind()
        morph.toPath(progressProvider().coerceIn(0f, 1f), rawPath)
        matrix.reset()
        matrix.setScale(size.width.coerceAtLeast(1f), size.height.coerceAtLeast(1f))
        rawPath.transform(matrix)
        return Outline.Generic(rawPath.asComposePath())
    }
}

/**
 * Dual-layer 450ms artwork transition container:
 * - Keeps BOTH outgoing and incoming items composed simultaneously until the animation finishes.
 * - Drives both layers from ONE single progress value (0f → 1f) applied strictly in graphicsLayer / draw.
 * - Honors next/previous direction for both manual skips and automatic track transitions.
 * - Distinct real implementations for Slide, Cube, Flip (180° swap at 90°), Card toss, Zoom through,
 *   Shape morph (graphics-shapes), Vinyl swap, and Dissolve (AGSL on API 33+, crossfade below).
 */
@Composable
fun <T> SonoraTrackTransition(
    targetKey: String,
    targetItem: T,
    transitionId: TrackTransitionId,
    forwardDirection: Boolean,
    modifier: Modifier = Modifier,
    frameShape: Shape? = null,
    content: @Composable (T) -> Unit
) {
    val reduceMotion = SonoraTheme.tokens.motion.reduceMotion
    val progress = remember { Animatable(1f) }
    var outgoingItem by remember { mutableStateOf<T?>(null) }
    var incomingKey by remember { mutableStateOf(targetKey) }
    var incomingItem by remember { mutableStateOf(targetItem) }
    var activeTransition by remember { mutableStateOf(resolveConcrete(transitionId, targetKey)) }
    var activeDir by remember { mutableFloatStateOf(if (forwardDirection) 1f else -1f) }

    val startPolygon = remember {
        RoundedPolygon.star(
            numVerticesPerRadius = 8,
            radius = 0.5f,
            innerRadius = 0.36f,
            rounding = CornerRounding(0.18f),
            centerX = 0.5f,
            centerY = 0.5f
        )
    }
    val endPolygon = remember {
        RoundedPolygon(
            vertices = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f),
            rounding = CornerRounding(0.14f)
        )
    }
    val morphObj = remember(startPolygon, endPolygon) { Morph(startPolygon, endPolygon) }
    val morphShape = remember(morphObj) {
        MorphProgressShape(morphObj) { progress.value }
    }

    LaunchedEffect(targetKey, targetItem) {
        if (targetKey != incomingKey) {
            outgoingItem = incomingItem
            incomingKey = targetKey
            incomingItem = targetItem
            activeTransition = resolveConcrete(transitionId, targetKey)
            activeDir = if (forwardDirection) 1f else -1f
            if (reduceMotion) {
                progress.snapTo(1f)
                outgoingItem = null
            } else {
                progress.snapTo(0f)
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 390, easing = FastOutSlowInEasing)
                )
                outgoingItem = null
            }
        } else {
            incomingItem = targetItem
        }
    }

    val outgoingShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(DISSOLVE_AGSL) }.getOrNull()
        } else null
    }
    val incomingShader = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching { RuntimeShader(DISSOLVE_AGSL) }.getOrNull()
        } else null
    }

    Box(
        modifier = modifier
            .then(if (frameShape != null) Modifier.clip(frameShape) else Modifier.clip(RectangleShape))
            .clipToBounds()
    ) {
        val out = outgoingItem
        val dir = activeDir
        val tx = activeTransition

        if (out != null && progress.value < 1f) {
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        val w = size.width.coerceAtLeast(1f)
                        cameraDistance = 16f * density
                        when (tx) {
                            TrackTransitionId.SLIDE -> {
                                translationX = -w * p * dir
                            }
                            TrackTransitionId.CUBE -> {
                                transformOrigin = TransformOrigin(if (dir > 0f) 1f else 0f, 0.5f)
                                translationX = -w * p * dir
                                rotationY = -90f * p * dir
                                alpha = 1f - p * 0.15f
                            }
                            TrackTransitionId.FLIP -> {
                                transformOrigin = TransformOrigin(0.5f, 0.5f)
                                rotationY = -180f * p * dir
                                alpha = if (p < 0.5f) 1f else 0f
                            }
                            TrackTransitionId.CARD_TOSS -> {
                                translationX = -w * 1.15f * p * dir
                                translationY = -sin(p * PI).toFloat() * size.height * 0.14f
                                rotationZ = -24f * p * dir
                                scaleX = 1f - 0.08f * p
                                scaleY = 1f - 0.08f * p
                                alpha = 1f - (p * p)
                            }
                            TrackTransitionId.ZOOM_THROUGH -> {
                                val s = if (dir > 0f) 1f + 0.65f * p else 1f - 0.45f * p
                                scaleX = s
                                scaleY = s
                                alpha = 1f - p
                            }
                            TrackTransitionId.SHAPE_MORPH -> {
                                scaleX = 1f - 0.18f * p
                                scaleY = 1f - 0.18f * p
                                alpha = 1f - p
                            }
                            TrackTransitionId.VINYL_SWAP -> {
                                translationX = -w * 1.1f * p * dir
                                rotationZ = -220f * p * dir
                                scaleX = 1f - 0.15f * p
                                scaleY = 1f - 0.15f * p
                                alpha = 1f - p * 0.4f
                            }
                            TrackTransitionId.DISSOLVE, TrackTransitionId.RANDOM -> {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    outgoingShader != null &&
                                    size.width > 1f && size.height > 1f
                                ) {
                                    outgoingShader.setFloatUniform("uSize", size.width, size.height)
                                    outgoingShader.setFloatUniform("uProgress", p)
                                    outgoingShader.setFloatUniform("uIncoming", 0f)
                                    renderEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(outgoingShader, "content").asComposeRenderEffect()
                                } else {
                                    alpha = 1f - p
                                }
                            }
                        }
                    }
            ) {
                content(out)
            }
        }

        val incomingModifier = Modifier
            .graphicsLayer {
                val p = progress.value.coerceIn(0f, 1f)
                if (out == null || p >= 1f) {
                    translationX = 0f
                    translationY = 0f
                    rotationY = 0f
                    rotationZ = 0f
                    scaleX = 1f
                    scaleY = 1f
                    alpha = 1f
                    renderEffect = null
                    return@graphicsLayer
                }
                val w = size.width.coerceAtLeast(1f)
                cameraDistance = 16f * density
                when (tx) {
                    TrackTransitionId.SLIDE -> {
                        translationX = w * (1f - p) * dir
                    }
                    TrackTransitionId.CUBE -> {
                        transformOrigin = TransformOrigin(if (dir > 0f) 0f else 1f, 0.5f)
                        translationX = w * (1f - p) * dir
                        rotationY = 90f * (1f - p) * dir
                        alpha = 0.85f + 0.15f * p
                    }
                    TrackTransitionId.FLIP -> {
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                        rotationY = 180f * (1f - p) * dir
                        alpha = if (p >= 0.5f) 1f else 0f
                    }
                    TrackTransitionId.CARD_TOSS -> {
                        val s = 0.80f + 0.20f * p
                        scaleX = s
                        scaleY = s
                        alpha = 0.55f + 0.45f * p
                    }
                    TrackTransitionId.ZOOM_THROUGH -> {
                        val s = if (dir > 0f) 0.58f + 0.42f * p else 1.55f - 0.55f * p
                        scaleX = s
                        scaleY = s
                        alpha = p
                    }
                    TrackTransitionId.SHAPE_MORPH -> {
                        val s = 0.72f + 0.28f * p
                        scaleX = s
                        scaleY = s
                        alpha = 0.35f + 0.65f * p
                    }
                    TrackTransitionId.VINYL_SWAP -> {
                        translationX = w * 1.1f * (1f - p) * dir
                        rotationZ = 220f * (1f - p) * dir
                        scaleX = 0.85f + 0.15f * p
                        scaleY = 0.85f + 0.15f * p
                        alpha = 0.6f + 0.4f * p
                    }
                    TrackTransitionId.DISSOLVE, TrackTransitionId.RANDOM -> {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            incomingShader != null &&
                            size.width > 1f && size.height > 1f
                        ) {
                            incomingShader.setFloatUniform("uSize", size.width, size.height)
                            incomingShader.setFloatUniform("uProgress", p)
                            incomingShader.setFloatUniform("uIncoming", 1f)
                            renderEffect = android.graphics.RenderEffect.createRuntimeShaderEffect(incomingShader, "content").asComposeRenderEffect()
                        } else {
                            alpha = p
                        }
                    }
                }
            }
            .then(
                if (out != null && tx == TrackTransitionId.SHAPE_MORPH && progress.value < 1f) {
                    Modifier.clip(morphShape)
                } else {
                    Modifier
                }
            )

        Box(modifier = incomingModifier) {
            content(incomingItem)
        }
    }
}

private fun <T> resolveConcrete(id: TrackTransitionId, key: T): TrackTransitionId =
    if (id == TrackTransitionId.RANDOM) {
        val list = TrackTransitionId.concrete
        list[(key.hashCode() and 0x7FFFFFFF) % list.size]
    } else {
        id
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
