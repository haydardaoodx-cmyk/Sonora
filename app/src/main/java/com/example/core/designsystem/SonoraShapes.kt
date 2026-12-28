package com.example.core.designsystem

import android.graphics.Matrix
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath

/**
 * Reusable Compose [Shape] backed by an AndroidX [RoundedPolygon] scaled to fill its bounds.
 */
class RoundedPolygonShape(
    private val polygon: RoundedPolygon,
    private val rotationDegrees: Float = 0f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val androidPath = android.graphics.Path()
        polygon.toPath(androidPath)
        val matrix = Matrix().apply {
            postScale(size.width, size.height)
            if (rotationDegrees != 0f) {
                postRotate(rotationDegrees, size.width / 2f, size.height / 2f)
            }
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
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val androidPath = android.graphics.Path()
        morph.toPath(progress = progress.coerceIn(0f, 1f), path = androidPath)
        val matrix = Matrix().apply {
            postScale(size.width, size.height)
            if (rotationDegrees != 0f) {
                postRotate(rotationDegrees, size.width / 2f, size.height / 2f)
            }
        }
        androidPath.transform(matrix)
        return Outline.Generic(androidPath.asComposePath())
    }
}

/**
 * Clean unit-normalized vector [Shape] defined on 0..1 coordinates for silhouettes like
 * drop, leaf, ticket, and shield where MaterialShapes has no exact match.
 */
private class NormalizedPathShape(
    private val buildUnitPath: Path.() -> Unit
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = Path().apply { buildUnitPath() }
        val matrix = androidx.compose.ui.graphics.Matrix().apply {
            scale(size.width, size.height)
        }
        path.transform(matrix)
        return Outline.Generic(path)
    }
}

/**
 * Complete catalog of 24 clearly distinct shapes + cached Compose [Shape] instances.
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
    val burst: RoundedPolygon by lazy { MaterialShapes.Burst.normalized() }
    val gem: RoundedPolygon by lazy { MaterialShapes.Gem.normalized() }
    val arch: RoundedPolygon by lazy { MaterialShapes.Arch.normalized() }
    val circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }
    val square: RoundedPolygon by lazy { MaterialShapes.Square.normalized() }
    val slanted: RoundedPolygon by lazy { MaterialShapes.Slanted.normalized() }
    val semiCircle: RoundedPolygon by lazy { MaterialShapes.SemiCircle.normalized() }
    val pill: RoundedPolygon by lazy { MaterialShapes.Pill.normalized() }
    val triangle: RoundedPolygon by lazy { MaterialShapes.Triangle.normalized() }
    val diamond: RoundedPolygon by lazy { MaterialShapes.Diamond.normalized() }
    val pentagon: RoundedPolygon by lazy { MaterialShapes.Pentagon.normalized() }
    val hexagon: RoundedPolygon by lazy {
        RoundedPolygon(numVertices = 6, rounding = CornerRounding(radius = 0.28f)).normalized()
    }
    val octagon: RoundedPolygon by lazy {
        RoundedPolygon(numVertices = 8, rounding = CornerRounding(radius = 0.28f)).normalized()
    }
    val star5: RoundedPolygon by lazy {
        RoundedPolygon.star(
            numVerticesPerRadius = 5,
            innerRadius = 0.56f,
            rounding = CornerRounding(radius = 0.22f),
            innerRounding = CornerRounding(radius = 0.16f)
        ).normalized()
    }
    val flower: RoundedPolygon by lazy { MaterialShapes.Flower.normalized() }
    val heart: RoundedPolygon by lazy { MaterialShapes.Heart.normalized() }

    private val dropShape: Shape by lazy {
        NormalizedPathShape {
            moveTo(0.50f, 0.03f)
            cubicTo(0.68f, 0.25f, 0.94f, 0.48f, 0.94f, 0.67f)
            cubicTo(0.94f, 0.88f, 0.75f, 0.98f, 0.50f, 0.98f)
            cubicTo(0.25f, 0.98f, 0.06f, 0.88f, 0.06f, 0.67f)
            cubicTo(0.06f, 0.48f, 0.32f, 0.25f, 0.50f, 0.03f)
            close()
        }
    }

    private val leafShape: Shape by lazy {
        NormalizedPathShape {
            moveTo(0.08f, 0.92f)
            cubicTo(0.04f, 0.38f, 0.34f, 0.04f, 0.92f, 0.08f)
            cubicTo(0.96f, 0.62f, 0.66f, 0.96f, 0.08f, 0.92f)
            close()
        }
    }

    private val ticketShape: Shape by lazy {
        NormalizedPathShape {
            val r = 0.10f
            val notch = 0.14f
            moveTo(r, 0.10f)
            lineTo(1f - r, 0.10f)
            quadraticTo(1f, 0.10f, 1f, 0.10f + r)
            lineTo(1f, 0.50f - notch)
            cubicTo(1f - notch * 0.95f, 0.50f - notch, 1f - notch * 0.95f, 0.50f + notch, 1f, 0.50f + notch)
            lineTo(1f, 0.90f - r)
            quadraticTo(1f, 0.90f, 1f - r, 0.90f)
            lineTo(r, 0.90f)
            quadraticTo(0f, 0.90f, 0f, 0.90f - r)
            lineTo(0f, 0.50f + notch)
            cubicTo(notch * 0.95f, 0.50f + notch, notch * 0.95f, 0.50f - notch, 0f, 0.50f - notch)
            lineTo(0f, 0.10f + r)
            quadraticTo(0f, 0.10f, r, 0.10f)
            close()
        }
    }

    private val shieldShape: Shape by lazy {
        NormalizedPathShape {
            moveTo(0.50f, 0.03f)
            cubicTo(0.68f, 0.11f, 0.85f, 0.13f, 0.93f, 0.16f)
            lineTo(0.93f, 0.48f)
            cubicTo(0.93f, 0.74f, 0.73f, 0.89f, 0.50f, 0.98f)
            cubicTo(0.27f, 0.89f, 0.07f, 0.74f, 0.07f, 0.48f)
            lineTo(0.07f, 0.16f)
            cubicTo(0.15f, 0.13f, 0.32f, 0.11f, 0.50f, 0.03f)
            close()
        }
    }

    /** Expressive pinched hourglass / rounded-waist blob matching the teal reference art frame. */
    val ExpressiveWaistShape: Shape by lazy {
        NormalizedPathShape {
            moveTo(0.50f, 0.04f)
            cubicTo(0.79f, 0.04f, 0.95f, 0.16f, 0.93f, 0.36f)
            cubicTo(0.92f, 0.46f, 0.86f, 0.50f, 0.91f, 0.62f)
            cubicTo(0.96f, 0.82f, 0.79f, 0.96f, 0.50f, 0.96f)
            cubicTo(0.21f, 0.96f, 0.04f, 0.82f, 0.09f, 0.62f)
            cubicTo(0.14f, 0.50f, 0.08f, 0.46f, 0.07f, 0.36f)
            cubicTo(0.05f, 0.16f, 0.21f, 0.04f, 0.50f, 0.04f)
            close()
        }
    }

    private val shapeCache = HashMap<ShapeChoice, Shape>()

    val Cookie9Shape: Shape by lazy { RoundedPolygonShape(cookie9) }
    val Cookie7Shape: Shape by lazy { RoundedPolygonShape(cookie7) }
    val Cookie6Shape: Shape by lazy { RoundedPolygonShape(cookie6) }
    val Cookie12Shape: Shape by lazy { RoundedPolygonShape(cookie12) }
    val SunnyShape: Shape by lazy { RoundedPolygonShape(sunny) }
    val SoftBurstShape: Shape by lazy { RoundedPolygonShape(softBurst) }

    val NowPlayingCycle: List<RoundedPolygon> by lazy {
        listOf(cookie9, softBurst, cookie12, clover4, cookie7, sunny)
    }

    fun polygonFor(choice: ShapeChoice): RoundedPolygon = when (choice) {
        ShapeChoice.CIRCLE -> circle
        ShapeChoice.RECTANGLE, ShapeChoice.ROUNDED_SQUARE, ShapeChoice.SQUIRCLE -> square
        ShapeChoice.PILL -> pill
        ShapeChoice.TRIANGLE -> triangle
        ShapeChoice.DIAMOND -> diamond
        ShapeChoice.PENTAGON -> pentagon
        ShapeChoice.HEXAGON -> hexagon
        ShapeChoice.OCTAGON -> octagon
        ShapeChoice.STAR -> star5
        ShapeChoice.BURST -> burst
        ShapeChoice.HEART -> heart
        ShapeChoice.ARCH -> arch
        ShapeChoice.SEMICIRCLE -> semiCircle
        ShapeChoice.SLANTED_SQUARE -> slanted
        ShapeChoice.COOKIE -> cookie9
        ShapeChoice.CLOVER -> clover4
        ShapeChoice.FLOWER -> flower
        ShapeChoice.GEM -> gem
        ShapeChoice.DROP, ShapeChoice.LEAF, ShapeChoice.TICKET, ShapeChoice.SHIELD -> circle
    }

    fun shapeFor(choice: ShapeChoice): Shape = synchronized(shapeCache) {
        shapeCache.getOrPut(choice) {
            when (choice) {
                ShapeChoice.CIRCLE -> CircleShape
                ShapeChoice.RECTANGLE -> RoundedCornerShape(10.dp)
                ShapeChoice.ROUNDED_SQUARE -> RoundedCornerShape(28)
                ShapeChoice.SQUIRCLE -> RoundedCornerShape(36)
                ShapeChoice.PILL -> RoundedCornerShape(percent = 50)
                ShapeChoice.DROP -> dropShape
                ShapeChoice.LEAF -> leafShape
                ShapeChoice.TICKET -> ticketShape
                ShapeChoice.SHIELD -> shieldShape
                ShapeChoice.STAR -> RoundedPolygonShape(star5, rotationDegrees = -18f)
                ShapeChoice.HEXAGON -> RoundedPolygonShape(hexagon)
                ShapeChoice.OCTAGON -> RoundedPolygonShape(octagon)
                else -> RoundedPolygonShape(polygonFor(choice))
            }
        }
    }

    fun polygonForTrackSeed(seed: Long): RoundedPolygon {
        val list = NowPlayingCycle
        val idx = ((seed % list.size) + list.size).toInt() % list.size
        return list[idx]
    }
}

fun ElementShapeConfig.listArtShape(): Shape = SonoraExpressiveShapes.shapeFor(resolved().listArt)
fun ElementShapeConfig.gridArtShape(): Shape = SonoraExpressiveShapes.shapeFor(resolved().gridArt)
fun ElementShapeConfig.nowPlayingArtShape(): Shape = SonoraExpressiveShapes.shapeFor(resolved().nowPlayingArt)
fun ElementShapeConfig.playButtonShape(): Shape = SonoraExpressiveShapes.shapeFor(resolved().playButton)
fun ElementShapeConfig.skipButtonsShape(): Shape = SonoraExpressiveShapes.shapeFor(resolved().skipButtons)
fun ElementShapeConfig.miniPlayerArtShape(): Shape = SonoraExpressiveShapes.shapeFor(resolved().miniPlayerArt)
fun ElementShapeConfig.searchButtonShape(): Shape = SonoraExpressiveShapes.shapeFor(resolved().searchButton)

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
