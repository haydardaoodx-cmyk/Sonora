package com.example

import com.example.core.designsystem.ColorSource
import com.example.core.designsystem.ExpressiveIntensity
import com.example.core.designsystem.FontPreset
import com.example.core.designsystem.PaletteStyle
import com.example.core.designsystem.SeedPalette
import com.example.core.designsystem.ShapeTargets
import com.example.core.designsystem.SonoraColorEngine
import com.example.core.designsystem.SonoraShapeId
import com.example.core.designsystem.SonoraShapes
import com.example.core.designsystem.ThemeConfig
import com.example.core.designsystem.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class StageADesignSystemTest {

    @Test
    fun `20 palettes across 6 styles and modes satisfy WCAG AA contrast`() {
        assertEquals(20, SeedPalette.entries.size)
        assertEquals(6, PaletteStyle.entries.size)

        val modes = listOf(false to false, true to false, true to true)
        val contrasts = listOf(0f, 0.5f, 1f)

        for (palette in SeedPalette.entries) {
            for (style in PaletteStyle.entries) {
                for ((isDark, amoled) in modes) {
                    for (c in contrasts) {
                        val s = SonoraColorEngine.generateScheme(
                            seed = palette.seedColor,
                            style = style,
                            isDark = isDark,
                            amoled = amoled,
                            contrastLevel = c
                        )
                        val label = "${palette.name}/${style.name}/dark=$isDark/amoled=$amoled/c=$c"
                        assertTrue("onPrimary contrast failed for $label",
                            SonoraColorEngine.contrastRatio(s.onPrimary, s.primary) >= 4.5)
                        assertTrue("onSecondary contrast failed for $label",
                            SonoraColorEngine.contrastRatio(s.onSecondary, s.secondary) >= 4.5)
                        assertTrue("onTertiary contrast failed for $label",
                            SonoraColorEngine.contrastRatio(s.onTertiary, s.tertiary) >= 4.5)
                        assertTrue("onPrimaryContainer contrast failed for $label",
                            SonoraColorEngine.contrastRatio(s.onPrimaryContainer, s.primaryContainer) >= 4.5)
                        assertTrue("onSurface contrast failed for $label",
                            SonoraColorEngine.contrastRatio(s.onSurface, s.surface) >= 4.5)
                    }
                }
            }
        }
    }

    @Test
    fun `10 font presets and 36 expressive shapes are all available`() {
        assertEquals(10, FontPreset.entries.size)
        assertEquals(36, SonoraShapeId.entries.size)
        assertTrue(SonoraShapeId.entries.contains(SonoraShapeId.STAR))
        assertTrue(SonoraShapeId.entries.contains(SonoraShapeId.HEART))
        assertTrue(SonoraShapeId.entries.contains(SonoraShapeId.COOKIE_9))
        assertTrue(SonoraShapeId.entries.contains(SonoraShapeId.GHOSTISH))

        val r1 = SonoraShapes.resolveForTrack(SonoraShapeId.CIRCLE, randomPerSong = true, trackKey = 42L)
        val r2 = SonoraShapes.resolveForTrack(SonoraShapeId.CIRCLE, randomPerSong = true, trackKey = 42L)
        assertEquals(r1, r2)
        assertEquals(
            SonoraShapeId.HEART,
            SonoraShapes.resolveForTrack(SonoraShapeId.HEART, randomPerSong = false, trackKey = 42L)
        )
    }

    @Test
    fun `ThemeConfig JSON round-trip preserves Stage A expressive fields`() {
        val original = ThemeConfig(
            themeMode = ThemeMode.AMOLED,
            colorSource = ColorSource.PALETTE,
            paletteStyle = PaletteStyle.RAINBOW,
            seedPalette = SeedPalette.ACID_LIME,
            contrastLevel = 0.8f,
            fontPreset = FontPreset.ROBOTO_FLEX,
            fontScale = 1.15f,
            fontWeightOffset = 150,
            fontWidth = 118f,
            fontRoundness = 75f,
            intensity = ExpressiveIntensity.WILD,
            shapeTargets = ShapeTargets(
                globalPreset = SonoraShapeId.FLOWER,
                albumArt = SonoraShapeId.COOKIE_12,
                artistImage = SonoraShapeId.HEART,
                playButton = SonoraShapeId.STAR,
                playerButtons = SonoraShapeId.DIAMOND,
                miniPlayerArt = SonoraShapeId.CLOVER_4,
                listRows = SonoraShapeId.SQUARE,
                tabs = SonoraShapeId.PILL,
                badges = SonoraShapeId.GEM,
                cards = SonoraShapeId.ARCH,
                randomPerSong = true,
                rotateWhilePlaying = false
            )
        )
        val decoded = ThemeConfig.fromJson(original.toJson())
        assertNotNull(decoded)
        assertEquals(original.paletteStyle, decoded!!.paletteStyle)
        assertEquals(original.seedPalette, decoded.seedPalette)
        assertEquals(original.fontPreset, decoded.fontPreset)
        assertEquals(original.fontWeightOffset, decoded.fontWeightOffset)
        assertEquals(original.intensity, decoded.intensity)
        assertEquals(original.shapeTargets, decoded.shapeTargets)
        assertEquals(original.contrastLevel, decoded.contrastLevel, 0.001f)
        assertEquals(original.fontScale, decoded.fontScale, 0.001f)
    }
}
