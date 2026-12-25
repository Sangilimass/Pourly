package com.example

import com.example.domain.engine.GameConstants
import com.example.domain.engine.LiquidColor
import com.example.domain.engine.LiquidPalette
import com.example.domain.engine.TubeSkin
import com.example.ui.game.CelebrationEmitter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeCustomizationTest {

    @Test
    fun allTubeSkins_haveUniqueIdsAndLabels_withSafeFallback() {
        val ids = TubeSkin.entries.map { it.id }.toSet()
        assertEquals("Expected 5 unique tube designs", 5, ids.size)
        TubeSkin.entries.forEach { skin ->
            assertTrue(skin.label.isNotBlank())
            assertEquals(skin, TubeSkin.fromId(skin.id))
        }
        assertEquals(TubeSkin.CLASSIC, TubeSkin.fromId("unknown_skin"))
    }

    @Test
    fun allLiquidPalettes_haveExactlyEightDistinctColors_withSafeFallback() {
        val ids = LiquidPalette.entries.map { it.id }.toSet()
        assertEquals("Expected 5 unique liquid palettes", 5, ids.size)
        LiquidPalette.entries.forEach { palette ->
            assertTrue(palette.label.isNotBlank())
            assertTrue(palette.subtitle.isNotBlank())
            assertEquals(
                "Palette ${palette.id} must have strictly ${GameConstants.MAX_COLORS} swatches",
                GameConstants.MAX_COLORS,
                palette.swatches.size
            )
            val uniqueHexes = palette.swatches.map { it.hex }.toSet()
            assertEquals(
                "Palette ${palette.id} must have 8 distinct liquid colors",
                GameConstants.MAX_COLORS,
                uniqueHexes.size
            )
            assertEquals(palette, LiquidPalette.fromId(palette.id))
            // Out-of-bounds swatch lookups clamp safely
            assertEquals(palette.swatches.first(), palette.swatch(-1))
            assertEquals(palette.swatches.last(), palette.swatch(99))
        }
        assertEquals(LiquidPalette.CLASSIC, LiquidPalette.fromId("unknown_palette"))
    }

    @Test
    fun classicLiquidPalette_matchesOriginalLiquidColors() {
        LiquidColor.ORDER.forEachIndexed { idx, lc ->
            val sw = LiquidPalette.CLASSIC.swatch(idx)
            assertEquals(lc.hex, sw.hex)
            assertEquals(lc.lightHex, sw.lightHex)
            assertEquals(lc.deepHex, sw.deepHex)
            assertEquals(lc.textOnColor, sw.textOnColor)
        }
    }

    @Test
    fun celebrationParticles_adoptSelectedLiquidPaletteColors() {
        val palette = LiquidPalette.NEON
        val neonHexes = palette.swatches.map { it.hex }.toSet()
        val scene = CelebrationEmitter.createStageBurst(
            seed = 10L,
            isMilestone = false,
            liquidPalette = palette
        )
        assertTrue(
            "Stage burst should include colors from the selected Neon palette",
            scene.particles.any { it.color in neonHexes }
        )
        assertEquals(palette.swatch(4).hex, scene.secondaryGlowColor)
    }
}
