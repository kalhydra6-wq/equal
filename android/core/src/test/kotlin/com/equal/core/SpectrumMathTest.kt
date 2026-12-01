package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.math.abs

/** Spectrum helpers: packed FFT bytes in, band levels and display values out. */
class SpectrumMathTest {
    private fun syntheticFft(peakBin: Int, size: Int = 1024): ByteArray {
        val byteArray = ByteArray(size)
        // Packed format: real/imag pairs from index two onwards.
        if (peakBin in 1 until size / 2) {
            val i = peakBin * 2
            if (i + 1 < size) {
                byteArray[i] = 100
                byteArray[i + 1] = 0
            }
        }
        return byteArray
    }

    @Test fun `a sine lands in the expected band`() {
        val sampleRate = 44_100
        val bins = SpectrumMath.fftMagnitudes(syntheticFft(200))
        val levels = SpectrumMath.bandLevelsDb(bins, sampleRate)
        // Bin 200 is about 8.6 kHz -> Treble (index 5).
        var best = 0
        for (i in levels.indices) if (levels[i] > levels[best]) best = i
        assertTrue(best == 5 || best == 4, "best=$best")
    }

    @Test fun `flat noise gives near flat relative bands`() {
        val bins = FloatArray(513) { 10f }
        val levels = SpectrumMath.bandLevelsDb(bins, 44_100)
        val relative = SpectrumMath.relativeBands(levels)
        relative.forEach { assertTrue(abs(it) < 0.01f) }
    }

    @Test fun `ema converges toward the target`() {
        var value = 0f
        repeat(200) { value = SpectrumMath.ema(value, 10f, 0.1f, 2f) }
        assertEquals(10f, value, 0.2f)
        assertEquals(10f, SpectrumMath.ema(0f, 10f, 1f, 0f), 0f) // zero time constant: snap
    }

    @Test fun `silence and clipping are detected`() {
        val silence = ByteArray(256)
        val levels = SpectrumMath.bandLevelsDb(SpectrumMath.fftMagnitudes(silence), 44_100)
        assertTrue(levels.all { it <= SpectrumMath.MIN_DB + 1f })
        val flat = ByteArray(256) { 100 }
        assertTrue(SpectrumMath.isClippingFlat(SpectrumMath.fftMagnitudes(flat)))
    }

    @Test fun `centroid follows where the energy sits and dynamic range separates tones from noise`() {
        val magnitudes = FloatArray(513)
        magnitudes[16] = 20f
        val low = SpectrumMath.spectralCentroid(magnitudes, 48_000)
        magnitudes[400] = 20f
        val high = SpectrumMath.spectralCentroid(magnitudes, 48_000)
        assertTrue(high > low)
        assertEquals(0f, SpectrumMath.spectralCentroid(FloatArray(513), 48_000), 0.001f)
        assertEquals(0f, SpectrumMath.dynamicRangeDb(FloatArray(0)), 0.001f)
        val tone = FloatArray(100) { if (it == 50) 10f else 0f }
        assertEquals(20f * kotlin.math.log10(10f), SpectrumMath.dynamicRangeDb(tone), 0.001f)
    }
}
