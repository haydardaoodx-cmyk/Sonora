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

val SonoraMonoFont: FontFamily = FontFamily.Monospace

/**
 * One bundled rounded geometric variable font (Google Sans Flex) for the entire app,
 * with explicit Arabic fallback (Readex Pro) for crisp bilingual typography.
 */
@OptIn(ExperimentalTextApi::class)
private fun sonoraFontFamily(weight: Int, isRtl: Boolean): FontFamily {
    val safeWeight = weight.coerceIn(300, 800)
    return if (isRtl) {
        FontFamily(
            Font(
                resId = R.font.readex_pro,
                weight = FontWeight(safeWeight),
                variationSettings = FontVariation.Settings(FontVariation.weight(safeWeight))
            )
        )
    } else {
        FontFamily(
            Font(
                resId = R.font.google_sans_flex,
                weight = FontWeight(safeWeight),
                variationSettings = FontVariation.Settings(
                    FontVariation.weight(safeWeight),
                    FontVariation.Setting("ROND", 60f)
                )
            )
        )
    }
}

/**
 * Phase 3 typography scale:
 * - Screen title: 32sp bold
 * - Track title: 18sp medium
 * - Supporting text: 14sp regular
 */
fun sonoraTypography(isRtl: Boolean = false): Typography {
    val regular = sonoraFontFamily(400, isRtl)
    val medium = sonoraFontFamily(500, isRtl)
    val semiBold = sonoraFontFamily(600, isRtl)
    val bold = sonoraFontFamily(700, isRtl)

    return Typography(
        displayLarge = TextStyle(fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = 40.sp, lineHeight = 46.sp, letterSpacing = (-0.5).sp),
        displayMedium = TextStyle(fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.4).sp),
        displaySmall = TextStyle(fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.3).sp),
        headlineLarge = TextStyle(fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp, letterSpacing = (-0.3).sp),
        headlineMedium = TextStyle(fontFamily = bold, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = (-0.2).sp),
        headlineSmall = TextStyle(fontFamily = semiBold, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontFamily = semiBold, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontFamily = medium, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
        titleSmall = TextStyle(fontFamily = semiBold, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
        bodyLarge = TextStyle(fontFamily = regular, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 22.sp),
        bodyMedium = TextStyle(fontFamily = regular, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        bodySmall = TextStyle(fontFamily = regular, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp),
        labelLarge = TextStyle(fontFamily = semiBold, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = medium, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
        labelSmall = TextStyle(fontFamily = medium, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp)
    )
}
