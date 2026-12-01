package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** The radix-2 transform used by the spectrum analyser. */
class FftTest {
    @Test fun `a sine wave peaks at the expected bin`() {
        val size = 4096
        val sampleRate = 48_000
        val frequency = 1_000f
        val real = FloatArray(size)
        val imag = FloatArray(size)
        for (i in 0 until size) {
            val window = 0.5 - 0.5 * cos(2.0 * Math.PI * i / (size - 1))
            real[i] = (sin(2.0 * Math.PI * frequency * i / sampleRate) * window).toFloat()
        }
        Fft.transform(real, imag)
        val magnitudes = Fft.magnitudes(real, imag)
        var peak = 0
        for (i in magnitudes.indices) if (magnitudes[i] > magnitudes[peak]) peak = i
        val expected = (frequency * size / sampleRate).roundToInt()
        assertTrue(abs(peak - expected) <= 2, "peak=$peak expected=$expected")
    }

    @Test fun `silence gives zero magnitudes and frozen bands`() {
        val real = FloatArray(1024)
        val imag = FloatArray(1024)
        Fft.transform(real, imag)
        val magnitudes = Fft.magnitudes(real, imag)
        assertTrue(magnitudes.all { it == 0f })
        assertEquals(513, magnitudes.size)
        assertTrue(SpectrumMath.bandLevelsDb(magnitudes, 48_000).all { it <= SpectrumMath.MIN_DB })
    }

    @Test fun `an impulse transform has a flat one-sided spectrum`() {
        val real = FloatArray(8)
        val imag = FloatArray(8)
        real[0] = 1f
        Fft.transform(real, imag)
        val magnitudes = Fft.magnitudes(real, imag)
        assertEquals(5, magnitudes.size)
        assertTrue(magnitudes.all { abs(it - 1f) < 1e-5f })
    }

    @Test fun `mismatched or non power of two buffers are rejected`() {
        assertFailsWith<IllegalArgumentException> { Fft.transform(FloatArray(8), FloatArray(4)) }
        assertFailsWith<IllegalArgumentException> { Fft.transform(FloatArray(6), FloatArray(6)) }
    }
}
