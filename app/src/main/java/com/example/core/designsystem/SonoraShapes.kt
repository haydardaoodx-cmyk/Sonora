package com.example.core.designsystem

import android.graphics.Matrix
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath

/**
 * Reusable Compose [Shape] backed by an AndroidX [RoundedPolygon] scaled to fill its bounds.
 */
class RoundedPolygonShape(
    private val polygon: RoundedPolygon,
    private val rotationDegrees: Float = 0f
) : Shape {
    private val androidPath = android.graphics.Path()
    private val matrix = Matrix()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        androidPath.rewind()
        polygon.toPath(androidPath)
        matrix.reset()
        matrix.postScale(size.width, size.height)
        if (rotationDegrees != 0f) {
            matrix.postRotate(rotationDegrees, size.width / 2f, size.height / 2f)
        }
        androidPath.transform(matrix)
        return Outline.Generic(androidPath.asComposePath())
    }
}

/**
 * Morphing Compose [Shape] smoothly interpolating between two [RoundedPolygon]s at [progress] (0..1).
 */
class MorphPolygonShape(
    private val morph: Morph,
    private val progress: Float,
    private val rotationDegrees: Float = 0f
) : Shape {
    private val androidPath = android.graphics.Path()
    private val matrix = Matrix()

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        androidPath.rewind()
        morph.toPath(progress = progress.coerceIn(0f, 1f), path = androidPath)
        matrix.reset()
        matrix.postScale(size.width, size.height)
        if (rotationDegrees != 0f) {
            matrix.postRotate(rotationDegrees, size.width / 2f, size.height / 2f)
        }
        androidPath.transform(matrix)
        return Outline.Generic(androidPath.asComposePath())
    }
}

/**
 * Curated expressive shapes for Sonora: scalloped cookies, soft clover, sunny, pill, circle, gem.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object SonoraExpressiveShapes {
    val cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
    val cookie7: RoundedPolygon by lazy { MaterialShapes.Cookie7Sided.normalized() }
    val cookie6: RoundedPolygon by lazy { MaterialShapes.Cookie6Sided.normalized() }
    val cookie12: RoundedPolygon by lazy { MaterialShapes.Cookie12Sided.normalized() }
    val clover4: RoundedPolygon by lazy { MaterialShapes.Clover4Leaf.normalized() }
    val sunny: RoundedPolygon by lazy { MaterialShapes.Sunny.normalized() }
    val softBurst: RoundedPolygon by lazy { MaterialShapes.SoftBurst.normalized() }
    val gem: RoundedPolygon by lazy { MaterialShapes.Gem.normalized() }
    val arch: RoundedPolygon by lazy { MaterialShapes.Arch.normalized() }
    val circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }

    val Cookie9Shape: Shape by lazy { RoundedPolygonShape(cookie9) }
    val Cookie7Shape: Shape by lazy { RoundedPolygonShape(cookie7) }
    val Cookie6Shape: Shape by lazy { RoundedPolygonShape(cookie6) }
    val SunnyShape: Shape by lazy { RoundedPolygonShape(sunny) }
    val SoftBurstShape: Shape by lazy { RoundedPolygonShape(softBurst) }

    val NowPlayingCycle: List<RoundedPolygon> by lazy {
        listOf(cookie9, softBurst, cookie12, clover4, cookie7, sunny)
    }

    fun polygonForTrackSeed(seed: Long): RoundedPolygon {
        val list = NowPlayingCycle
        val idx = ((seed % list.size) + list.size).toInt() % list.size
        return list[idx]
    }
}

/**
 * Builds the M3 Expressive grouped segmented card shape:
 * outer corners 24dp, inner corners 8dp (single item gets 24dp all around).
 */
fun segmentedCardShape(
    index: Int,
    count: Int,
    outerCorner: Dp = 24.dp,
    innerCorner: Dp = 8.dp
): RoundedCornerShape {
    val top = if (index == 0) outerCorner else innerCorner
    val bottom = if (index == count - 1) outerCorner else innerCorner
    return RoundedCornerShape(
        topStart = top,
        topEnd = top,
        bottomStart = bottom,
        bottomEnd = bottom
    )
}

/**
 * Morphs cleanly between two polygons using expressive spring motion when [target] changes.
 */
@Composable
fun rememberMorphingShape(
    target: RoundedPolygon,
    reduceMotion: Boolean = false
): Shape {
    val morph = remember(target) { Morph(SonoraExpressiveShapes.cookie9, target) }
    val motion = SonoraTheme.tokens.motion
    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = if (reduceMotion) motion.snappySpring() else motion.expressiveSpring(),
        label = "shape_morph"
    )
    return remember(morph, progress) { MorphPolygonShape(morph, progress) }
}
