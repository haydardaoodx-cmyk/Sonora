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
 * Complete catalog of 30+ MaterialShapes polygons plus fast cached Compose [Shape] instances.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object SonoraExpressiveShapes {
    val cookie9: RoundedPolygon by lazy { MaterialShapes.Cookie9Sided.normalized() }
    val cookie7: RoundedPolygon by lazy { MaterialShapes.Cookie7Sided.normalized() }
    val cookie6: RoundedPolygon by lazy { MaterialShapes.Cookie6Sided.normalized() }
    val cookie12: RoundedPolygon by lazy { MaterialShapes.Cookie12Sided.normalized() }
    val cookie4: RoundedPolygon by lazy { MaterialShapes.Cookie4Sided.normalized() }
    val clover4: RoundedPolygon by lazy { MaterialShapes.Clover4Leaf.normalized() }
    val clover8: RoundedPolygon by lazy { MaterialShapes.Clover8Leaf.normalized() }
    val sunny: RoundedPolygon by lazy { MaterialShapes.Sunny.normalized() }
    val verySunny: RoundedPolygon by lazy { MaterialShapes.VerySunny.normalized() }
    val softBurst: RoundedPolygon by lazy { MaterialShapes.SoftBurst.normalized() }
    val burst: RoundedPolygon by lazy { MaterialShapes.Burst.normalized() }
    val gem: RoundedPolygon by lazy { MaterialShapes.Gem.normalized() }
    val arch: RoundedPolygon by lazy { MaterialShapes.Arch.normalized() }
    val circle: RoundedPolygon by lazy { MaterialShapes.Circle.normalized() }
    val square: RoundedPolygon by lazy { MaterialShapes.Square.normalized() }
    val slanted: RoundedPolygon by lazy { MaterialShapes.Slanted.normalized() }
    val fan: RoundedPolygon by lazy { MaterialShapes.Fan.normalized() }
    val arrow: RoundedPolygon by lazy { MaterialShapes.Arrow.normalized() }
    val semiCircle: RoundedPolygon by lazy { MaterialShapes.SemiCircle.normalized() }
    val oval: RoundedPolygon by lazy { MaterialShapes.Oval.normalized() }
    val pill: RoundedPolygon by lazy { MaterialShapes.Pill.normalized() }
    val triangle: RoundedPolygon by lazy { MaterialShapes.Triangle.normalized() }
    val diamond: RoundedPolygon by lazy { MaterialShapes.Diamond.normalized() }
    val clamShell: RoundedPolygon by lazy { MaterialShapes.ClamShell.normalized() }
    val pentagon: RoundedPolygon by lazy { MaterialShapes.Pentagon.normalized() }
    val flower: RoundedPolygon by lazy { MaterialShapes.Flower.normalized() }
    val puffy: RoundedPolygon by lazy { MaterialShapes.Puffy.normalized() }
    val puffyDiamond: RoundedPolygon by lazy { MaterialShapes.PuffyDiamond.normalized() }
    val ghostish: RoundedPolygon by lazy { MaterialShapes.Ghostish.normalized() }
    val bun: RoundedPolygon by lazy { MaterialShapes.Bun.normalized() }
    val heart: RoundedPolygon by lazy { MaterialShapes.Heart.normalized() }

    private val shapeCache = HashMap<ShapeChoice, Shape>()

    val Cookie9Shape: Shape by lazy { shapeFor(ShapeChoice.COOKIE_9) }
    val Cookie7Shape: Shape by lazy { shapeFor(ShapeChoice.COOKIE_7) }
    val Cookie6Shape: Shape by lazy { shapeFor(ShapeChoice.COOKIE_6) }
    val SunnyShape: Shape by lazy { shapeFor(ShapeChoice.SUNNY) }
    val SoftBurstShape: Shape by lazy { shapeFor(ShapeChoice.SOFT_BURST) }

    val NowPlayingCycle: List<RoundedPolygon> by lazy {
        listOf(cookie9, softBurst, cookie12, clover4, cookie7, sunny)
    }

    fun polygonFor(choice: ShapeChoice): RoundedPolygon = when (choice) {
        ShapeChoice.CIRCLE -> circle
        ShapeChoice.SQUARE -> square
        ShapeChoice.SLANTED -> slanted
        ShapeChoice.ARCH -> arch
        ShapeChoice.FAN -> fan
        ShapeChoice.ARROW -> arrow
        ShapeChoice.SEMI_CIRCLE -> semiCircle
        ShapeChoice.OVAL -> oval
        ShapeChoice.PILL -> pill
        ShapeChoice.TRIANGLE -> triangle
        ShapeChoice.DIAMOND -> diamond
        ShapeChoice.CLAM_SHELL -> clamShell
        ShapeChoice.PENTAGON -> pentagon
        ShapeChoice.GEM -> gem
        ShapeChoice.SUNNY -> sunny
        ShapeChoice.VERY_SUNNY -> verySunny
        ShapeChoice.COOKIE_4 -> cookie4
        ShapeChoice.COOKIE_6 -> cookie6
        ShapeChoice.COOKIE_7 -> cookie7
        ShapeChoice.COOKIE_9 -> cookie9
        ShapeChoice.COOKIE_12 -> cookie12
        ShapeChoice.CLOVER_4 -> clover4
        ShapeChoice.CLOVER_8 -> clover8
        ShapeChoice.BURST -> burst
        ShapeChoice.SOFT_BURST -> softBurst
        ShapeChoice.FLOWER -> flower
        ShapeChoice.PUFFY -> puffy
        ShapeChoice.PUFFY_DIAMOND -> puffyDiamond
        ShapeChoice.GHOSTISH -> ghostish
        ShapeChoice.BUN -> bun
        ShapeChoice.HEART -> heart
        ShapeChoice.SOFT_SQUARE -> square
        ShapeChoice.SQUIRCLE -> square
    }

    fun shapeFor(choice: ShapeChoice): Shape = synchronized(shapeCache) {
        shapeCache.getOrPut(choice) {
            when (choice) {
                ShapeChoice.CIRCLE -> CircleShape
                ShapeChoice.SOFT_SQUARE -> RoundedCornerShape(22)
                ShapeChoice.SQUIRCLE -> RoundedCornerShape(30)
                ShapeChoice.PILL -> RoundedCornerShape(percent = 50)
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
