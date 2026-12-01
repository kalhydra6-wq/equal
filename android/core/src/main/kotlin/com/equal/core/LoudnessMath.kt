package com.equal.core

import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Small, local-only loudness helpers, adapted from Amla (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * These are rough RMS-based estimates, NOT calibrated BS.1770 LUFS measurements: the display says so, and no
 * automatic gain is applied without the user asking for it. Pure functions over samples and floats only.
 */
object LoudnessMath {

    /** RMS of 16-bit samples normalised to ±1: silence is 0, a full-scale square wave is 1. */
    fun rms(samples: ShortArray): Float {
        if (samples.isEmpty()) return 0f
        var sum = 0.0
        for (sample in samples) {
            val normalized = sample.toDouble() / Short.MAX_VALUE
            sum += normalized * normalized
        }
        return sqrt(sum / samples.size).toFloat()
    }

    /** Rough LU estimate from RMS, or null when there is no usable signal (invalid RMS included). */
    fun estimatedLufs(rms: Float): Float? {
        if (!rms.isFinite() || rms <= 0f || rms > 1f) return null
        return (20f * log10(rms) + 3f).coerceIn(-90f, 0f)
    }

    /** Correction in dB to go from [measuredLufs] to [targetLufs], bounded to a safe ±15 dB. */
    fun gainForTarget(measuredLufs: Float, targetLufs: Float): Float =
        (targetLufs - measuredLufs).coerceIn(-15f, 15f)

    /** dB to amplitude ratio (0 dB = 1, +6.0206 dB = 2). */
    fun dbToLinear(db: Float): Float = 10.0.pow(db / 20.0).toFloat()
}
