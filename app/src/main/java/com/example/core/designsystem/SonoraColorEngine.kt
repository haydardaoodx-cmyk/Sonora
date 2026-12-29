package com.example.core.designsystem

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.palette.graphics.Palette
import kotlin.math.abs
import kotlin.math.cbrt
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Perceptual color engine powered by Oklab interpolation, tonal accent derivation,
 * and strict WCAG 2.1 contrast enforcement (>= 4.5:1 for all text & accents).
 */
object SonoraColorEngine {

    /**
     * Converts an sRGB [Color] to Oklab (L, a, b).
     * L is perceptual lightness in [0, 1].
     */
    fun colorToOklab(color: Color): FloatArray {
        val r = srgbToLinear(color.red)
        val g = srgbToLinear(color.green)
        val b = srgbToLinear(color.blue)

        val l = cbrt(0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b)
        val m = cbrt(0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b)
        val s = cbrt(0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b)

        val L = 0.2104542553f * l + 0.7936177850f * m - 0.0040720468f * s
        val a = 1.9779984951f * l - 2.4285922050f * m + 0.4505937099f * s
        val bLab = 0.0259040371f * l + 0.7827717662f * m - 0.8086757660f * s
        return floatArrayOf(L, a, bLab)
    }

    /**
     * Converts Oklab (L, a, b) back to an sRGB [Color] clamped to [0, 1].
     */
    fun oklabToColor(L: Float, a: Float, b: Float, alpha: Float = 1f): Color {
        val l_ = L + 0.3963377774f * a + 0.2158037573f * b
        val m_ = L - 0.1055613458f * a - 0.0638541728f * b
        val s_ = L - 0.0894841775f * a - 1.2914855480f * b

        val l = l_ * l_ * l_
        val m = m_ * m_ * m_
        val s = s_ * s_ * s_

        val rLin = +4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s
        val gLin = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s
        val bLin = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s

        return Color(
            red = linearToSrgb(rLin).coerceIn(0f, 1f),
            green = linearToSrgb(gLin).coerceIn(0f, 1f),
            blue = linearToSrgb(bLin).coerceIn(0f, 1f),
            alpha = alpha.coerceIn(0f, 1f)
        )
    }

    /**
     * Smoothly interpolates between [start] and [end] in Oklab space so fades
     * never turn muddy or gray (especially between vivid hues and neutral tones).
     */
    fun lerpOklab(start: Color, end: Color, fraction: Float): Color {
        val t = fraction.coerceIn(0f, 1f)
        val labA = colorToOklab(start)
        val labB = colorToOklab(end)
        val L = labA[0] + (labB[0] - labA[0]) * t
        val a = labA[1] + (labB[1] - labA[1]) * t
        val b = labA[2] + (labB[2] - labA[2]) * t
        val alpha = start.alpha + (end.alpha - start.alpha) * t
        return oklabToColor(L, a, b, alpha)
    }

    /**
     * Builds an Oklab gradient stop list between [start] and [end] so Compose brushes
     * interpolate smoothly without sRGB muddy midpoints or banding.
     */
    fun oklabGradientStops(start: Color, end: Color, steps: Int = 6): List<Color> {
        val safeSteps = steps.coerceAtLeast(2)
        return List(safeSteps) { i ->
            lerpOklab(start, end, i.toFloat() / (safeSteps - 1))
        }
    }

    /**
     * Derives a tonal color keeping [accent]'s Oklab hue, scaling chroma by [chromaScale],
     * and targeting a Material-like [tone] in 0..100 (mapped perceptually to Oklab L).
     */
    fun toneColor(accent: Color, tone: Float, chromaScale: Float = 1f): Color {
        val lab = colorToOklab(accent)
        val targetL = (tone.coerceIn(0f, 100f) / 100f) * 0.94f + 0.04f
        // Naturally taper chroma near extreme dark/light tones to prevent gamut clipping
        val toneBell = kotlin.math.sin((tone.coerceIn(0f, 100f) / 100f) * Math.PI).toFloat()
        val safeChroma = (chromaScale * (0.28f + 0.72f * toneBell)).coerceIn(0f, 1.4f)
        return oklabToColor(
            L = targetL.coerceIn(0.03f, 0.99f),
            a = lab[1] * safeChroma,
            b = lab[2] * safeChroma,
            alpha = 1f
        )
    }

    /**
     * Main flat solid background required by design:
     * - Day mode: tone 96 with very low saturation of accent hue.
     * - Night mode: tone 10 with very low saturation of accent hue.
     */
    fun mainFlatBackground(accent: Color, isDark: Boolean): Color =
        if (isDark) toneColor(accent, tone = 10f, chromaScale = 0.20f)
        else toneColor(accent, tone = 96f, chromaScale = 0.16f)

    /**
     * Top-left tonal wash color behind main page titles:
     * - Day mode: soft pastel ~tone 88.
     * - Night mode: muted medium-deep ~tone 25.
     */
    fun headerGlowColor(accent: Color, isDark: Boolean): Color =
        if (isDark) toneColor(accent, tone = 25f, chromaScale = 0.58f)
        else toneColor(accent, tone = 88f, chromaScale = 0.62f)

    /**
     * Main page title color guaranteed >= 4.5:1 against both background & glow:
     * - Day mode: deep shade ~tone 20.
     * - Night mode: light tint ~tone 92.
     */
    fun headerTitleColor(accent: Color, background: Color, glow: Color, isDark: Boolean): Color {
        val candidate = if (isDark) toneColor(accent, tone = 92f, chromaScale = 0.35f)
        else toneColor(accent, tone = 20f, chromaScale = 0.55f)
        val againstBg = ensureContrast(candidate, background, 4.5f, preferLight = isDark)
        return ensureContrast(againstBg, glow, 4.5f, preferLight = isDark)
    }

    /**
     * Now Playing text & metadata color derived from accent:
     * - Title: tone 25 (light) / tone 90 (dark)
     * - Artist, album, tags: tone 35 (light) / tone 80 (dark)
     * Always enforces >= 4.5:1 contrast against [background].
     */
    fun nowPlayingTextColor(accent: Color, background: Color, isDark: Boolean): Color {
        val candidate = if (isDark) toneColor(accent, tone = 90f, chromaScale = 0.28f)
        else toneColor(accent, tone = 25f, chromaScale = 0.46f)
        return ensureContrast(candidate, background, 4.5f, preferLight = isDark)
    }

    fun nowPlayingMutedTextColor(accent: Color, background: Color, isDark: Boolean): Color {
        val candidate = if (isDark) toneColor(accent, tone = 80f, chromaScale = 0.28f)
        else toneColor(accent, tone = 35f, chromaScale = 0.40f)
        return ensureContrast(candidate, background, 4.5f, preferLight = isDark)
    }

    /**
     * WCAG 2.1 contrast ratio between two opaque colors (range 1f..21f).
     */
    fun contrastRatio(fg: Color, bg: Color): Float {
        val l1 = fg.luminance()
        val l2 = bg.luminance()
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05f) / (darker + 0.05f)
    }

    /**
     * Adjusts [fg]'s Oklab lightness monotonically until contrast against [bg] meets [minRatio].
     */
    fun ensureContrast(
        fg: Color,
        bg: Color,
        minRatio: Float = 4.5f,
        preferLight: Boolean = bg.luminance() < 0.45f
    ): Color {
        if (contrastRatio(fg, bg) >= minRatio) return fg
        val lab = colorToOklab(fg)
        val step = if (preferLight) 0.04f else -0.04f
        var L = lab[0]
        var chroma = 1f
        repeat(28) {
            L = (L + step).coerceIn(0f, 1f)
            chroma *= 0.94f
            val candidate = oklabToColor(L, lab[1] * chroma, lab[2] * chroma, fg.alpha)
            if (contrastRatio(candidate, bg) >= minRatio) return candidate
            if (L <= 0f || L >= 1f) {
                val fallback = if (preferLight) Color.White else Color.Black
                if (contrastRatio(fallback, bg) >= minRatio) return fallback
                return if (contrastRatio(Color.White, bg) >= contrastRatio(Color.Black, bg)) Color.White else Color.Black
            }
        }
        return if (contrastRatio(Color.White, bg) >= contrastRatio(Color.Black, bg)) Color.White else Color.Black
    }

    /**
     * Detects whether a color is nearly grayscale (low HSV saturation).
     */
    fun isGrayscale(color: Color): Boolean {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(color.toArgb(), hsv)
        return hsv[1] < 0.10f
    }

    /**
     * Boosts saturation slightly for rich Now Playing artwork backgrounds while avoiding neon clipping.
     */
    fun saturate(color: Color, factor: Float = 1.18f): Color {
        val lab = colorToOklab(color)
        return oklabToColor(lab[0], lab[1] * factor, lab[2] * factor, color.alpha)
    }

    /**
     * Builds a rich multi-color palette from an album art [Bitmap] using Palette API,
     * falling back cleanly to [fallbackAccent] when artwork is missing or grayscale.
     */
    fun extractArtworkPalette(bitmap: Bitmap?, fallbackAccent: Color): SonoraArtworkPalette {
        if (bitmap == null || bitmap.isRecycled) {
            return SonoraArtworkPalette.fromAccent(fallbackAccent)
        }
        return runCatching {
            val p = Palette.from(bitmap).maximumColorCount(16).generate()
            val rawCandidates = listOfNotNull(
                p.vibrantSwatch?.rgb?.let(::Color),
                p.lightVibrantSwatch?.rgb?.let(::Color),
                p.darkVibrantSwatch?.rgb?.let(::Color),
                p.dominantSwatch?.rgb?.let(::Color),
                p.mutedSwatch?.rgb?.let(::Color),
                p.darkMutedSwatch?.rgb?.let(::Color),
                p.lightMutedSwatch?.rgb?.let(::Color)
            )
            val hasChroma = rawCandidates.any { !isGrayscale(it) }
            if (!hasChroma || rawCandidates.isEmpty()) {
                return@runCatching SonoraArtworkPalette.fromAccent(fallbackAccent)
            }
            val dominant = p.dominantSwatch?.rgb?.let(::Color)?.takeIf { !isGrayscale(it) }
                ?: rawCandidates.first { !isGrayscale(it) }
            val vibrant = p.vibrantSwatch?.rgb?.let(::Color)?.takeIf { !isGrayscale(it) } ?: dominant
            val lightVibrant = p.lightVibrantSwatch?.rgb?.let(::Color) ?: toneColor(vibrant, 74f, 0.9f)
            val darkVibrant = p.darkVibrantSwatch?.rgb?.let(::Color) ?: toneColor(vibrant, 22f, 0.85f)
            val muted = p.mutedSwatch?.rgb?.let(::Color) ?: toneColor(dominant, 45f, 0.55f)
            val darkMuted = p.darkMutedSwatch?.rgb?.let(::Color) ?: toneColor(dominant, 14f, 0.45f)
            val lightMuted = p.lightMutedSwatch?.rgb?.let(::Color) ?: toneColor(dominant, 82f, 0.40f)
            SonoraArtworkPalette(
                dominant = dominant,
                vibrant = vibrant,
                lightVibrant = lightVibrant,
                darkVibrant = darkVibrant,
                muted = muted,
                darkMuted = darkMuted,
                lightMuted = lightMuted,
                isFromArtwork = true
            )
        }.getOrElse {
            SonoraArtworkPalette.fromAccent(fallbackAccent)
        }
    }

    private fun srgbToLinear(c: Float): Float =
        if (c <= 0.04045f) c / 12.92f else ((c + 0.055f) / 1.055f).pow(2.4f)

    private fun linearToSrgb(c: Float): Float =
        if (c <= 0.0031308f) c * 12.92f else 1.055f * c.pow(1f / 2.4f) - 0.055f
}

/**
 * Cached multi-swatch palette extracted off the main thread per song.
 */
@Immutable
data class SonoraArtworkPalette(
    val dominant: Color,
    val vibrant: Color,
    val lightVibrant: Color,
    val darkVibrant: Color,
    val muted: Color,
    val darkMuted: Color,
    val lightMuted: Color,
    val isFromArtwork: Boolean = false
) {
    /** Ordered list of 5 expressive glow colors for multi-blob and 3x3 mesh backgrounds. */
    fun glowColors(): List<Color> = listOf(vibrant, lightVibrant, dominant, darkVibrant, muted)

    /** 9 colors arranged in a 3x3 grid for Compose MeshGradient. */
    fun meshColors9(): List<Color> = listOf(
        darkVibrant, vibrant, muted,
        lightVibrant, dominant, darkVibrant,
        darkMuted, muted, vibrant
    )

    companion object {
        fun fromAccent(accent: Color): SonoraArtworkPalette {
            val lab = SonoraColorEngine.colorToOklab(accent)
            val shiftedA = SonoraColorEngine.oklabToColor(lab[0], lab[1] * 0.9f + 0.06f, lab[2] * 0.9f - 0.04f)
            val shiftedB = SonoraColorEngine.oklabToColor(lab[0], lab[1] * 0.9f - 0.05f, lab[2] * 0.9f + 0.06f)
            return SonoraArtworkPalette(
                dominant = accent,
                vibrant = SonoraColorEngine.saturate(accent, 1.15f),
                lightVibrant = SonoraColorEngine.toneColor(shiftedA, 74f, 0.85f),
                darkVibrant = SonoraColorEngine.toneColor(shiftedB, 22f, 0.82f),
                muted = SonoraColorEngine.toneColor(accent, 48f, 0.55f),
                darkMuted = SonoraColorEngine.toneColor(accent, 14f, 0.40f),
                lightMuted = SonoraColorEngine.toneColor(accent, 82f, 0.40f),
                isFromArtwork = false
            )
        }
    }
}
