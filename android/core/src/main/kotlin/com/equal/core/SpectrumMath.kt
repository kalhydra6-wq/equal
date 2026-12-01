package com.equal.core

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Pure spectrum helpers, adapted from Amla (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * The analyser hands over packed FFT bytes or a magnitude array; everything here is a function of those values
 * and the sample rate. No Android classes, no state: smoothing is expressed as [ema] so a caller can keep the
 * previous value wherever it likes.
 */
object SpectrumMath {

    /** The seven display bands, low to high. */
    val bandNames = listOf("Sub", "Bass", "Low-mid", "Mid", "Presence", "Treble", "Air")

    /** Inclusive/exclusive frequency edges in Hz, paired with [bandNames]. */
    val bandEdges = listOf(
        20f to 60f,
        60f to 250f,
        250f to 500f,
        500f to 2_000f,
        2_000f to 5_000f,
        5_000f to 10_000f,
        10_000f to 16_000f,
    )

    /** Floor for a band with no energy: a silent band must not show as louder than a quiet one. */
    const val MIN_DB = -120f

    /** Converts packed FFT bytes (real/imag pairs from index two) into n/2 + 1 magnitudes. */
    fun fftMagnitudes(fft: ByteArray): FloatArray {
        val n = fft.size
        if (n < 4) return FloatArray(1) { 0f }
        val magnitudes = FloatArray(n / 2 + 1)
        magnitudes[0] = abs(fft[0].toInt()).toFloat()
        magnitudes[n / 2] = abs(fft[1].toInt()).toFloat()
        for (k in 1 until n / 2) {
            val i = k * 2
            magnitudes[k] = hypot(fft[i].toInt().toFloat(), fft[i + 1].toInt().toFloat())
        }
        return magnitudes
    }

    /** Power-averaged band levels in dB, floored at [MIN_DB]. */
    fun bandLevelsDb(magnitudes: FloatArray, sampleRateHz: Int): FloatArray {
        if (sampleRateHz <= 0 || magnitudes.size < 2) return FloatArray(bandEdges.size) { MIN_DB }
        val binHz = sampleRateHz.toFloat() / (magnitudes.size * 2 - 2).coerceAtLeast(1)
        return FloatArray(bandEdges.size) { band ->
            val (lo, hi) = bandEdges[band]
            var sum = 0.0
            var count = 0
            for (k in magnitudes.indices) {
                val freq = k * binHz
                if (freq in lo..<hi) {
                    val power = magnitudes[k].toDouble() * magnitudes[k]
                    sum += power
                    count++
                }
            }
            if (count == 0 || sum <= 0.0) {
                MIN_DB
            } else {
                (10.0 * log10(sum / count)).toFloat().coerceAtLeast(MIN_DB)
            }
        }
    }

    /** Removes overall loudness: bands relative to the average of Bass..Treble. */
    fun relativeBands(bandsDb: FloatArray): FloatArray {
        if (bandsDb.size < 6) return bandsDb.copyOf()
        var sum = 0.0
        for (i in 1..5) sum += bandsDb[i]
        val average = (sum / 5.0).toFloat()
        return FloatArray(bandsDb.size) { i -> bandsDb[i] - average }
    }

    /** Power-weighted mean frequency in Hz: a bright signal sits to the right of a dark one. */
    fun spectralCentroid(magnitudes: FloatArray, sampleRateHz: Int): Float {
        if (sampleRateHz <= 0 || magnitudes.size < 2) return 0f
        val binHz = sampleRateHz.toFloat() / (magnitudes.size * 2 - 2).coerceAtLeast(1)
        var weighted = 0.0
        var total = 0.0
        for (k in magnitudes.indices) {
            val power = magnitudes[k].toDouble() * magnitudes[k]
            weighted += k * binHz * power
            total += power
        }
        return if (total <= 0.0) 0f else (weighted / total).toFloat()
    }

    /** Peak-to-RMS in dB: a clipped, squashed signal has little of it. */
    fun dynamicRangeDb(magnitudes: FloatArray): Float {
        if (magnitudes.isEmpty()) return 0f
        var peak = 0f
        var sum = 0.0
        for (value in magnitudes) {
            peak = max(peak, value)
            sum += value.toDouble() * value
        }
        val rms = sqrt(sum / magnitudes.size).toFloat()
        if (rms <= 0f) return 0f
        return 20f * log10(peak / rms)
    }

    /** Exponential moving average: [timeConstant] in seconds, [seconds] since the last sample. */
    fun ema(previous: Float, current: Float, seconds: Float, timeConstant: Float): Float {
        if (timeConstant <= 0f) return current
        val alpha = 1f - exp(-seconds.coerceAtLeast(0f) / timeConstant)
        return previous + alpha * (current - previous)
    }

    /** True when more than a quarter of the bins sit within 8% of the peak — a flat, clipped spectrum. */
    fun isClippingFlat(magnitudes: FloatArray): Boolean {
        if (magnitudes.size < 8) return false
        val max = magnitudes.maxOrNull() ?: return false
        if (max <= 0f) return false
        var nearMax = 0
        for (value in magnitudes) if (value > max * 0.92f) nearMax++
        return nearMax.toFloat() / magnitudes.size > 0.25f
    }
}
