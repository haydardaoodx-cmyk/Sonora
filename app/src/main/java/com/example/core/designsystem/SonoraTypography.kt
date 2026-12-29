package com.example.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val SonoraMonoFont: FontFamily = FontFamily(
    Font(resId = R.font.jetbrains_mono, weight = FontWeight.Normal)
)

/**
 * Registers every static 400-weight bundled `.ttf` truthfully as [FontWeight.Normal]
 * so Compose/Skia actually synthesizes crisp SemiBold / Bold / ExtraBold strokes when requested
 * on a [TextStyle] instead of silently rendering thin 400-weight glyphs.
 * Always pairs with bundled Cairo Arabic fallback for seamless bilingual titles & lyrics.
 */
private fun staticFontFamily(resId: Int): FontFamily = FontFamily(
    Font(resId = resId, weight = FontWeight.Normal),
    Font(resId = R.font.cairo, weight = FontWeight.Normal)
)

private fun cairoArabicFont(): FontFamily = FontFamily(
    Font(resId = R.font.cairo, weight = FontWeight.Normal)
)

private data class FontPairRes(
    val displayRes: Int,
    val bodyRes: Int
)

private fun FontPresetId.resPair(): FontPairRes = when (this) {
    // Bold, wide, softly-rounded geometric sans (double-story 'a', clean rounded corners)
    FontPresetId.ROUNDED_BOLD -> FontPairRes(R.font.rubik, R.font.lexend)
    FontPresetId.GOOGLE_SANS_FLEX -> FontPairRes(R.font.google_sans_flex, R.font.google_sans_flex)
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

fun sonoraPreviewDisplayFont(preset: FontPresetId): FontFamily =
    staticFontFamily(preset.resPair().displayRes)

fun sonoraPreviewBodyFont(preset: FontPresetId): FontFamily =
    staticFontFamily(preset.resPair().bodyRes)

fun sonoraArabicFallbackFont(): FontFamily = cairoArabicFont()

/**
 * Heavy heading weight (800-900) for main page titles, tab names, and playlist names.
 * Note: bundled static TTFs are registered honestly as Normal so Skia renders true heavy strokes;
 * rounded/display presets use Black (900) and refined presets use ExtraBold (800).
 */
fun sonoraHeavyWeight(preset: FontPresetId): FontWeight = when (preset) {
    FontPresetId.ROUNDED_BOLD,
    FontPresetId.UNBOUNDED_MANROPE,
    FontPresetId.SYNE_INTER,
    FontPresetId.BRICOLAGE_DM_SANS -> FontWeight.Black
    else -> FontWeight.ExtraBold
}

/**
 * Builds the full Material 3 typography scale for any of the 11 bundled font collections.
 * Static TTFs are declared as Normal so Bold / ExtraBold styles render with genuine bold weight.
 */
fun sonoraTypography(
    preset: FontPresetId = FontPresetId.ROUNDED_BOLD,
    isRtl: Boolean = false
): Typography {
    val pair = preset.resPair()
    val isRoundedBold = preset == FontPresetId.ROUNDED_BOLD
    val displayFamily = if (isRtl) cairoArabicFont() else staticFontFamily(pair.displayRes)
    val bodyFamily = if (isRtl) cairoArabicFont() else staticFontFamily(pair.bodyRes)

    val headingWeight = if (isRoundedBold) FontWeight.ExtraBold else FontWeight.Bold
    val titleWeight = if (isRoundedBold) FontWeight.Bold else FontWeight.SemiBold
    val bodyWeight = if (isRoundedBold) FontWeight.Medium else FontWeight.Normal
    val labelWeight = if (isRoundedBold) FontWeight.Bold else FontWeight.SemiBold

    return Typography(
        displayLarge = TextStyle(fontFamily = displayFamily, fontWeight = headingWeight, fontSize = 42.sp, lineHeight = 48.sp, letterSpacing = (-0.5).sp),
        displayMedium = TextStyle(fontFamily = displayFamily, fontWeight = headingWeight, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.3).sp),
        displaySmall = TextStyle(fontFamily = displayFamily, fontWeight = headingWeight, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.2).sp),
        headlineLarge = TextStyle(fontFamily = displayFamily, fontWeight = headingWeight, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.2).sp),
        headlineMedium = TextStyle(fontFamily = displayFamily, fontWeight = headingWeight, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.15).sp),
        headlineSmall = TextStyle(fontFamily = displayFamily, fontWeight = titleWeight, fontSize = 22.sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontFamily = displayFamily, fontWeight = titleWeight, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = bodyFamily, fontWeight = if (isRoundedBold) FontWeight.Bold else FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
        titleSmall = TextStyle(fontFamily = bodyFamily, fontWeight = titleWeight, fontSize = 15.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = bodyFamily, fontWeight = bodyWeight, fontSize = 16.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = bodyFamily, fontWeight = bodyWeight, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = bodyFamily, fontWeight = bodyWeight, fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = bodyFamily, fontWeight = labelWeight, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = bodyFamily, fontWeight = labelWeight, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = bodyFamily, fontWeight = labelWeight, fontSize = 11.sp, lineHeight = 14.sp)
    )
}
