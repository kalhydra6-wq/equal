package com.equal.core

/**
 * WCAG 2.0 colour helpers, adapted from FPlay for Android (BSD-2-Clause, Carlos Rafael Gimenes das Neves;
 * see THIRD_PARTY_NOTICES.md). Pure JVM arithmetic: ARGB ints in, readable colours and contrast ratios out.
 */
object ColorMath {
    /** WCAG relative luminance of an opaque sRGB colour (0 = black, 1 = white). */
    fun relativeLuminance(argb: Int): Double {
        fun channel(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * channel((argb shr 16) and 0xff) +
            0.7152 * channel((argb shr 8) and 0xff) +
            0.0722 * channel(argb and 0xff)
    }

    fun contrastRatioL(a: Double, b: Double): Double =
        if (a >= b) (a + 0.05) / (b + 0.05) else (b + 0.05) / (a + 0.05)

    fun contrastRatio(argb1: Int, argb2: Int): Double =
        contrastRatioL(relativeLuminance(argb1), relativeLuminance(argb2))

    /** Linear blend; [perc1] is how much of [rgb1] is kept. */
    fun blend(rgb1: Int, rgb2: Int, perc1: Float): Int {
        val p = perc1.coerceIn(0f, 1f)
        val q = 1f - p
        fun mix(shift: Int) = (((rgb1 shr shift) and 0xff) * p + ((rgb2 shr shift) and 0xff) * q)
            .toInt().coerceIn(0, 255)
        return (0xff shl 24) or (mix(16) shl 16) or (mix(8) shl 8) or mix(0)
    }

    /** Black or white, whichever has the higher contrast against [background]. */
    fun readableOn(background: Int): Int =
        if (contrastRatio(background, 0xFF000000.toInt()) >= contrastRatio(background, 0xFFFFFFFF.toInt()))
            0xFF000000.toInt() else 0xFFFFFFFF.toInt()

    fun parseHexColor(text: String): Int? = runCatching {
        val s = if (text.startsWith("#")) text.substring(1) else text
        0xFF000000.toInt() or (s.toLong(16).toInt() and 0xFFFFFF)
    }.getOrNull()

    fun toHexColor(argb: Int): String = "#" + (argb and 0xFFFFFF).toString(16).padStart(6, '0')
}
