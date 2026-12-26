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
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.star
import kotlin.math.abs

/**
 * Full catalog of 36 expressive shapes: all 35 MaterialShapes + custom rounded 5-point Star.
 * Supports smooth Morph transitions, per-track random selection, and Compose Shape conversion.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
object SonoraShapes {

    private val customStarPolygon: RoundedPolygon by lazy {
        RoundedPolygon.star(
            numVerticesPerRadius = 5,
            radius = 1f,
            innerRadius = 0.46f,
            rounding = CornerRounding(radius = 0.14f, smoothing = 0.45f)
        ).normalized()
    }

    private val polygonCache = mutableMapOf<SonoraShapeId, RoundedPolygon>()

    private fun normalizeUnit(polygon: RoundedPolygon): RoundedPolygon = polygon.normalized()

    fun polygonFor(id: SonoraShapeId): RoundedPolygon = polygonCache.getOrPut(id) {
        val raw = when (id) {
            SonoraShapeId.CIRCLE -> MaterialShapes.Circle
            SonoraShapeId.SQUARE -> MaterialShapes.Square
            SonoraShapeId.SLANTED -> MaterialShapes.Slanted
            SonoraShapeId.ARCH -> MaterialShapes.Arch
            SonoraShapeId.FAN -> MaterialShapes.Fan
            SonoraShapeId.ARROW -> MaterialShapes.Arrow
            SonoraShapeId.SEMI_CIRCLE -> MaterialShapes.SemiCircle
            SonoraShapeId.OVAL -> MaterialShapes.Oval
            SonoraShapeId.PILL -> MaterialShapes.Pill
            SonoraShapeId.TRIANGLE -> MaterialShapes.Triangle
            SonoraShapeId.DIAMOND -> MaterialShapes.Diamond
            SonoraShapeId.CLAM_SHELL -> MaterialShapes.ClamShell
            SonoraShapeId.PENTAGON -> MaterialShapes.Pentagon
            SonoraShapeId.GEM -> MaterialShapes.Gem
            SonoraShapeId.SUNNY -> MaterialShapes.Sunny
            SonoraShapeId.VERY_SUNNY -> MaterialShapes.VerySunny
            SonoraShapeId.COOKIE_4 -> MaterialShapes.Cookie4Sided
            SonoraShapeId.COOKIE_6 -> MaterialShapes.Cookie6Sided
            SonoraShapeId.COOKIE_7 -> MaterialShapes.Cookie7Sided
            SonoraShapeId.COOKIE_9 -> MaterialShapes.Cookie9Sided
            SonoraShapeId.COOKIE_12 -> MaterialShapes.Cookie12Sided
            SonoraShapeId.GHOSTISH -> MaterialShapes.Ghostish
            SonoraShapeId.CLOVER_4 -> MaterialShapes.Clover4Leaf
            SonoraShapeId.CLOVER_8 -> MaterialShapes.Clover8Leaf
            SonoraShapeId.BURST -> MaterialShapes.Burst
            SonoraShapeId.SOFT_BURST -> MaterialShapes.SoftBurst
            SonoraShapeId.BOOM -> MaterialShapes.Boom
            SonoraShapeId.SOFT_BOOM -> MaterialShapes.SoftBoom
            SonoraShapeId.FLOWER -> MaterialShapes.Flower
            SonoraShapeId.PUFFY -> MaterialShapes.Puffy
            SonoraShapeId.PUFFY_DIAMOND -> MaterialShapes.PuffyDiamond
            SonoraShapeId.PIXEL_CIRCLE -> MaterialShapes.PixelCircle
            SonoraShapeId.PIXEL_TRIANGLE -> MaterialShapes.PixelTriangle
            SonoraShapeId.BUN -> MaterialShapes.Bun
            SonoraShapeId.HEART -> MaterialShapes.Heart
            SonoraShapeId.STAR -> customStarPolygon
        }
        normalizeUnit(raw)
    }

    /** Expressive subset used for per-song randomization so every track gets a fun recognizable silhouette. */
    private val randomPool = listOf(
        SonoraShapeId.COOKIE_4, SonoraShapeId.COOKIE_6, SonoraShapeId.COOKIE_7,
        SonoraShapeId.COOKIE_9, SonoraShapeId.COOKIE_12, SonoraShapeId.CLOVER_4,
        SonoraShapeId.CLOVER_8, SonoraShapeId.FLOWER, SonoraShapeId.SUNNY,
        SonoraShapeId.VERY_SUNNY, SonoraShapeId.SOFT_BURST, SonoraShapeId.PUFFY,
        SonoraShapeId.GEM, SonoraShapeId.ARCH, SonoraShapeId.HEART,
        SonoraShapeId.GHOSTISH, SonoraShapeId.STAR, SonoraShapeId.DIAMOND,
        SonoraShapeId.SOFT_BOOM, SonoraShapeId.BUN
    )

    fun resolveForTrack(
        base: SonoraShapeId,
        randomPerSong: Boolean,
        trackKey: Long
    ): SonoraShapeId {
        if (!randomPerSong || trackKey == 0L) return base
        val idx = (abs(trackKey.hashCode()) % randomPool.size)
        return randomPool[idx]
    }

    fun shapeFor(id: SonoraShapeId, cornerScale: Float = 1f): Shape {
        return when (id) {
            SonoraShapeId.SQUARE -> RoundedCornerShape((18f * cornerScale.coerceIn(0.4f, 1.5f)).dp)
            SonoraShapeId.PILL -> RoundedCornerShape(percent = 50)
            else -> PolygonComposeShape(polygonFor(id))
        }
    }

    fun composePathFromCubics(
        cubics: List<Cubic>,
        width: Float,
        height: Float,
        rotationDeg: Float = 0f,
        insetFraction: Float = 0f
    ): Path {
        val path = Path()
        if (cubics.isEmpty()) return path
        val first = cubics.first()
        path.moveTo(first.anchor0X, first.anchor0Y)
        for (c in cubics) {
            path.cubicTo(
                c.control0X, c.control0Y,
                c.control1X, c.control1Y,
                c.anchor1X, c.anchor1Y
            )
        }
        path.close()

        val androidPath = path.asAndroidPath()
        val matrix = Matrix()
        val s = 1f - insetFraction.coerceIn(0f, 0.2f)
        if (rotationDeg != 0f) {
            matrix.postRotate(rotationDeg, 0.5f, 0.5f)
        }
        matrix.postScale(width * s, height * s)
        if (insetFraction > 0f) {
            matrix.postTranslate(width * insetFraction * 0.5f, height * insetFraction * 0.5f)
        }
        androidPath.transform(matrix)
        return path
    }
}

class PolygonComposeShape(
    private val polygon: RoundedPolygon,
    private val rotationDeg: Float = 0f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val path = SonoraShapes.composePathFromCubics(
            cubics = polygon.cubics,
            width = size.width,
            height = size.height,
            rotationDeg = rotationDeg
        )
        return Outline.Generic(path)
    }
}

class MorphComposeShape(
    private val morph: Morph,
    private val progress: Float,
    private val rotationDeg: Float = 0f
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val p = progress.coerceIn(0f, 1f)
        val path = SonoraShapes.composePathFromCubics(
            cubics = morph.asCubics(p),
            width = size.width,
            height = size.height,
            rotationDeg = rotationDeg
        )
        return Outline.Generic(path)
    }
}

/**
 * Returns a live Compose Shape that morphs smoothly between [fromShape] and [toShape]
 * using the active Sonora motion scheme.
 */
@Composable
fun rememberMorphingShape(
    fromShape: SonoraShapeId,
    toShape: SonoraShapeId,
    morphed: Boolean,
    rotationDeg: Float = 0f
): Shape {
    val motion = SonoraTheme.tokens.motion
    val morph = remember(fromShape, toShape) {
        Morph(SonoraShapes.polygonFor(fromShape), SonoraShapes.polygonFor(toShape))
    }
    val progress by animateFloatAsState(
        targetValue = if (morphed) 1f else 0f,
        animationSpec = motion.expressiveSpring(),
        label = "shape_morph_${fromShape.id}_${toShape.id}"
    )
    return remember(morph, progress, rotationDeg) {
        MorphComposeShape(morph, progress, rotationDeg)
    }
}
