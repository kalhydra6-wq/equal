package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ColorMathTest {
    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()

    @Test fun `black and white have the expected contrast and luminance`() {
        assertEquals(1.0, ColorMath.relativeLuminance(white), 1e-9)
        assertEquals(0.0, ColorMath.relativeLuminance(black), 1e-9)
        assertEquals(21.0, ColorMath.contrastRatio(white, black), 1e-9)
        assertEquals(ColorMath.contrastRatio(black, white), ColorMath.contrastRatio(white, black), 1e-9)
    }

    @Test fun `readable text passes WCAG AA on the Equal palette`() {
        val bg = 0xFF171615.toInt()
        val fg = ColorMath.readableOn(bg)
        assertTrue(ColorMath.contrastRatio(bg, fg) >= 4.5, "contrast ${ColorMath.contrastRatio(bg, fg)}")
    }

    @Test fun `blend and hex round trip`() {
        assertEquals(black, ColorMath.blend(black, black, 0.5f))
        assertEquals(white, ColorMath.blend(white, black, 1f))
        assertEquals(white, ColorMath.parseHexColor("#ffffff"))
        assertEquals("#ff8000", ColorMath.toHexColor(0xFFFF8000.toInt()))
        assertEquals(null, ColorMath.parseHexColor("not a colour"))
    }
}
