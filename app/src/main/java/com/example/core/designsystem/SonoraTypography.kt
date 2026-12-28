package com.example.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val SonoraMonoFont: FontFamily = FontFamily(
    Font(resId = R.font.jetbrains_mono, weight = FontWeight.Normal),
    Font(resId = R.font.jetbrains_mono, weight = FontWeight.Medium)
)

@OptIn(ExperimentalTextApi::class)
private fun variableFont(resId: Int, weight: Int, extraRound: Float? = null): FontFamily {
    val safeWeight = weight.coerceIn(300, 800)
    val variation = if (extraRound != null) {
        FontVariation.Settings(
            FontVariation.weight(safeWeight),
            FontVariation.Setting("ROND", extraRound)
        )
    } else {
        FontVariation.Settings(FontVariation.weight(safeWeight))
    }
    return FontFamily(
        Font(
            resId = resId,
            weight = FontWeight(safeWeight),
            variationSettings = variation
        ),
        // Bundled Cairo Arabic fallback for seamless bilingual titles & lyrics.
        Font(
            resId = R.font.cairo,
            weight = FontWeight(safeWeight),
            variationSettings = FontVariation.Settings(FontVariation.weight(safeWeight))
        )
    )
}

@OptIn(ExperimentalTextApi::class)
private fun cairoArabicFont(weight: Int): FontFamily {
    val safeWeight = weight.coerceIn(300, 800)
    return FontFamily(
        Font(
            resId = R.font.cairo,
            weight = FontWeight(safeWeight),
            variationSettings = FontVariation.Settings(FontVariation.weight(safeWeight))
        )
    )
}

private data class FontPairRes(
    val displayRes: Int,
    val bodyRes: Int,
    val displayRound: Float? = null,
    val bodyRound: Float? = null
)

private fun FontPresetId.resPair(): FontPairRes = when (this) {
    FontPresetId.ROUNDED_BOLD -> FontPairRes(R.font.nunito, R.font.quicksand)
    FontPresetId.GOOGLE_SANS_FLEX -> FontPairRes(R.font.google_sans_flex, R.font.google_sans_flex, 60f, 50f)
    FontPresetId.UNBOUNDED_MANROPE -> FontPairRes(R.font.unbounded, R.font.manrope)
    FontPresetId.SYNE_INTER -> FontPairRes(R.font.syne, R.font.inter)
    FontPresetId.BRICOLAGE_DM_SANS -> FontPairRes(R.font.bricolage_grotesque, R.font.dm_sans)
    FontPresetId.OUTFIT -> FontPairRes(R.font.outfit, R.font.outfit)
    FontPresetId.SORA_FIGTREE -> FontPairRes(R.font.sora, R.font.figtree)
    FontPresetId.SPACE_GROTESK -> FontPairRes(R.font.space_grotesk, R.font.space_grotesk)
    FontPresetId.FRAUNCES_PLUS_JAKARTA -> FontPairRes(R.font.fraunces, R.font.plus_jakarta_sans)
    FontPresetId.URBANIST -> FontPairRes(R.font.urbanist, R.font.urbanist)
    FontPresetId.LEXEND_NUNITO -> FontPairRes(R.font.lexend, R.font.nunito)
}

fun sonoraPreviewDisplayFont(preset: FontPresetId): FontFamily {
    val pair = preset.resPair()
    return variableFont(pair.displayRes, 700, pair.displayRound)
}

fun sonoraPreviewBodyFont(preset: FontPresetId): FontFamily {
    val pair = preset.resPair()
    return variableFont(pair.bodyRes, 500, pair.bodyRound)
}

fun sonoraArabicFallbackFont(weight: Int = 500): FontFamily = cairoArabicFont(weight)

/**
 * Builds the full Material 3 typography scale for any of the 10 bundled font collections,
 * always falling back to Cairo for Arabic glyphs.
 */
fun sonoraTypography(
    preset: FontPresetId = FontPresetId.ROUNDED_BOLD,
    isRtl: Boolean = false
): Typography {
    val pair = preset.resPair()
    val isRoundedBold = preset == FontPresetId.ROUNDED_BOLD
    val displayBold = if (isRtl) cairoArabicFont(800) else variableFont(pair.displayRes, if (isRoundedBold) 800 else 700, pair.displayRound)
    val displaySemiBold = if (isRtl) cairoArabicFont(700) else variableFont(pair.displayRes, if (isRoundedBold) 700 else 600, pair.displayRound)
    val bodyRegular = if (isRtl) cairoArabicFont(500) else variableFont(pair.bodyRes, if (isRoundedBold) 500 else 400, pair.bodyRound)
    val bodyMedium = if (isRtl) cairoArabicFont(600) else variableFont(pair.bodyRes, if (isRoundedBold) 600 else 500, pair.bodyRound)
    val bodySemiBold = if (isRtl) cairoArabicFont(700) else variableFont(pair.bodyRes, if (isRoundedBold) 700 else 600, pair.bodyRound)

    return Typography(
        displayLarge = TextStyle(fontFamily = displayBold, fontWeight = if (isRoundedBold) FontWeight.ExtraBold else FontWeight.Bold, fontSize = 42.sp, lineHeight = 48.sp, letterSpacing = (-0.6).sp),
        displayMedium = TextStyle(fontFamily = displayBold, fontWeight = if (isRoundedBold) FontWeight.ExtraBold else FontWeight.Bold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.4).sp),
        displaySmall = TextStyle(fontFamily = displayBold, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.3).sp),
        headlineLarge = TextStyle(fontFamily = displayBold, fontWeight = if (isRoundedBold) FontWeight.ExtraBold else FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.3).sp),
        headlineMedium = TextStyle(fontFamily = displayBold, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.2).sp),
        headlineSmall = TextStyle(fontFamily = displaySemiBold, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontFamily = displaySemiBold, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = bodyMedium, fontWeight = if (isRoundedBold) FontWeight.SemiBold else FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
        titleSmall = TextStyle(fontFamily = bodySemiBold, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = bodyRegular, fontWeight = if (isRoundedBold) FontWeight.Medium else FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = bodyRegular, fontWeight = if (isRoundedBold) FontWeight.Medium else FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = bodyRegular, fontWeight = if (isRoundedBold) FontWeight.Medium else FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = bodySemiBold, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = bodyMedium, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = bodyMedium, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp)
    )
}
