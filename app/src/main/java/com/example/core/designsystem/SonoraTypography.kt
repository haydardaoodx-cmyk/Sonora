package com.example.core.designsystem

import android.os.Build
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val SonoraMonoFont = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium),
    Font(R.font.jetbrains_mono, FontWeight.SemiBold)
)

private fun clampWeight(value: Int): FontWeight {
    val w = value.coerceIn(100, 900)
    return FontWeight(w)
}

@OptIn(ExperimentalTextApi::class)
private fun buildFontFamily(
    resId: Int,
    baseWeights: List<Int> = listOf(400, 500, 600, 700, 800),
    weightOffset: Int = 0,
    width: Float = 100f,
    roundness: Float = 0f,
    supportsWidth: Boolean = false,
    supportsRoundness: Boolean = false
): FontFamily {
    val canVary = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
    val fonts = baseWeights.map { base ->
        val effectiveW = (base + weightOffset).coerceIn(100, 900)
        if (canVary) {
            val settings = buildList {
                add(FontVariation.weight(effectiveW))
                if (supportsWidth) add(FontVariation.width(width.coerceIn(75f, 125f)))
                if (supportsRoundness) add(FontVariation.Setting("ROND", roundness.coerceIn(0f, 100f)))
            }
            Font(
                resId = resId,
                weight = clampWeight(base),
                variationSettings = FontVariation.Settings(*settings.toTypedArray())
            )
        } else {
            Font(resId = resId, weight = clampWeight(base))
        }
    }
    return FontFamily(fonts)
}

data class ResolvedFontPair(
    val display: FontFamily,
    val body: FontFamily,
    val arabic: FontFamily
)

fun resolveFontPair(
    preset: FontPreset,
    weightOffset: Int = 0,
    width: Float = preset.defaultDisplayWidth,
    roundness: Float = 40f
): ResolvedFontPair {
    val effectiveWidth = if (preset.supportsWidth) width else 100f
    val displayPair: Triple<Int, Int, Int> = when (preset) {
        FontPreset.GOOGLE_SANS_FLEX -> Triple(R.font.google_sans_flex, R.font.google_sans_flex, R.font.readex_pro)
        FontPreset.ROBOTO_FLEX -> Triple(R.font.roboto_flex, R.font.roboto_flex, R.font.alexandria)
        FontPreset.UNBOUNDED -> Triple(R.font.unbounded, R.font.figtree, R.font.changa)
        FontPreset.BRICOLAGE -> Triple(R.font.bricolage_grotesque, R.font.dm_sans, R.font.cairo)
        FontPreset.FRAUNCES -> Triple(R.font.fraunces, R.font.nunito, R.font.el_messiri)
        FontPreset.SYNE -> Triple(R.font.syne, R.font.outfit, R.font.tajawal)
        FontPreset.SPACE_GROTESK -> Triple(R.font.space_grotesk, R.font.plus_jakarta_sans, R.font.ibm_plex_sans_arabic)
        FontPreset.BALOO -> Triple(R.font.baloo_bhaijaan_2, R.font.nunito, R.font.baloo_bhaijaan_2)
        FontPreset.RUBIK -> Triple(R.font.rubik, R.font.lexend, R.font.rubik)
        FontPreset.LALEZAR -> Triple(R.font.lalezar, R.font.sora, R.font.almarai)
    }
    val (displayRes, bodyRes, arabicRes) = displayPair
    return ResolvedFontPair(
        display = buildFontFamily(
            resId = displayRes,
            weightOffset = weightOffset,
            width = effectiveWidth,
            roundness = roundness,
            supportsWidth = preset.supportsWidth,
            supportsRoundness = preset.supportsRoundness
        ),
        body = buildFontFamily(
            resId = bodyRes,
            weightOffset = (weightOffset / 2).coerceIn(-100, 200),
            width = if (bodyRes == displayRes && preset.supportsWidth) 100f + (effectiveWidth - 100f) * 0.4f else 100f,
            roundness = if (bodyRes == displayRes) roundness else 0f,
            supportsWidth = bodyRes == displayRes && preset.supportsWidth,
            supportsRoundness = bodyRes == displayRes && preset.supportsRoundness
        ),
        arabic = buildFontFamily(
            resId = arabicRes,
            weightOffset = (weightOffset / 2).coerceIn(-100, 200)
        )
    )
}

fun sonoraTypography(
    isRtl: Boolean = false,
    preset: FontPreset = FontPreset.GOOGLE_SANS_FLEX,
    fontScale: Float = 1.0f,
    weightOffset: Int = 0,
    width: Float = preset.defaultDisplayWidth,
    roundness: Float = 40f
): Typography {
    val pair = resolveFontPair(preset, weightOffset, width, roundness)
    val display = if (isRtl) pair.arabic else pair.display
    val body = if (isRtl) pair.arabic else pair.body
    val s = fontScale.coerceIn(0.85f, 1.3f)
    val dispW = clampWeight(preset.defaultDisplayWeight + weightOffset)
    val heavyW = clampWeight(800 + weightOffset)
    val medW = clampWeight(600 + weightOffset / 2)
    val normW = clampWeight(400 + weightOffset / 3)

    return Typography(
        displayLarge = TextStyle(
            fontFamily = display,
            fontWeight = heavyW,
            fontSize = (48f * s).sp,
            lineHeight = (52f * s).sp,
            letterSpacing = (-1.6).sp
        ),
        displayMedium = TextStyle(
            fontFamily = display,
            fontWeight = heavyW,
            fontSize = (38f * s).sp,
            lineHeight = (42f * s).sp,
            letterSpacing = (-1.2).sp
        ),
        displaySmall = TextStyle(
            fontFamily = display,
            fontWeight = dispW,
            fontSize = (32f * s).sp,
            lineHeight = (36f * s).sp,
            letterSpacing = (-0.9).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = display,
            fontWeight = heavyW,
            fontSize = (30f * s).sp,
            lineHeight = (34f * s).sp,
            letterSpacing = (-0.8).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = display,
            fontWeight = dispW,
            fontSize = (24f * s).sp,
            lineHeight = (29f * s).sp,
            letterSpacing = (-0.5).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = display,
            fontWeight = dispW,
            fontSize = (20f * s).sp,
            lineHeight = (25f * s).sp,
            letterSpacing = (-0.3).sp
        ),
        titleLarge = TextStyle(
            fontFamily = display,
            fontWeight = dispW,
            fontSize = (21f * s).sp,
            lineHeight = (26f * s).sp,
            letterSpacing = (-0.3).sp
        ),
        titleMedium = TextStyle(
            fontFamily = body,
            fontWeight = medW,
            fontSize = (16f * s).sp,
            lineHeight = (22f * s).sp,
            letterSpacing = 0.0.sp
        ),
        titleSmall = TextStyle(
            fontFamily = body,
            fontWeight = medW,
            fontSize = (14.5f * s).sp,
            lineHeight = (20f * s).sp,
            letterSpacing = 0.0.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = body,
            fontWeight = normW,
            fontSize = (15.5f * s).sp,
            lineHeight = (22f * s).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = body,
            fontWeight = normW,
            fontSize = (14f * s).sp,
            lineHeight = (20f * s).sp
        ),
        bodySmall = TextStyle(
            fontFamily = body,
            fontWeight = normW,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp
        ),
        labelLarge = TextStyle(
            fontFamily = body,
            fontWeight = dispW,
            fontSize = (14f * s).sp,
            lineHeight = (18f * s).sp,
            letterSpacing = 0.1.sp
        ),
        labelMedium = TextStyle(
            fontFamily = body,
            fontWeight = medW,
            fontSize = (12f * s).sp,
            lineHeight = (16f * s).sp,
            letterSpacing = 0.25.sp
        ),
        labelSmall = TextStyle(
            fontFamily = SonoraMonoFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = (11f * s).sp,
            lineHeight = (14f * s).sp,
            letterSpacing = 0.3.sp,
            fontFeatureSettings = "tnum"
        )
    )
}
