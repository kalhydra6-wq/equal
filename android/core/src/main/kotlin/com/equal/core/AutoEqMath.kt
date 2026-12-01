package com.equal.core

import kotlin.math.abs

/**
 * Pure Auto-EQ calculations, adapted from Amla (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * All values are dB. The analyser supplies seven relative bands; these helpers decide how far to move each
 * one towards a target, then smooth the movement so a noisy spectrum does not pump the EQ. The source app's
 * millibel conversion to phone effect units is deliberately left out: Equal writes parametric bands to DACs.
 */
object AutoEqMath {

    /** A named seven-band target curve, in dB. */
    data class Target(val key: String, val label: String, val bandsDb: FloatArray)

    /** The offered targets; BALANCED is also the fallback for an unknown key. */
    val targets = listOf(
        Target("BALANCED", "Balanced", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        Target("WARM", "Warm", floatArrayOf(1f, 2f, 1f, 0f, 0f, -1f, -2f)),
        Target("BRIGHT", "Bright", floatArrayOf(-1f, -2f, -1f, 0f, 1f, 2f, 2f)),
        Target("VOCAL", "Vocal", floatArrayOf(-1f, -1f, 0f, 2f, 2f, 0f, -1f)),
        Target("BASS_LOVER", "Bass-lover", floatArrayOf(3f, 4f, 2f, 0f, -1f, -1f, -1f)),
    )

    /** The target stored under [key], or BALANCED when the key is unknown. */
    fun target(key: String): Target = targets.firstOrNull { it.key == key } ?: targets.first()

    /**
     * Desired offsets in dB for the seven analysis bands.
     * PRE = analyser sees the signal before EQ -> no compensation.
     * POST = analyser sees the signal after EQ -> subtract the applied gain.
     * UNKNOWN -> no adjustment at all. Changes under 1 dB are discarded as noise.
     */
    fun desiredOffsets(
        relativeDb: FloatArray,
        target: Target,
        strength: Float,
        calibration: String,
        appliedGainDb: FloatArray?,
        maxCorrectionDb: Float,
    ): FloatArray {
        if (calibration == "UNKNOWN" || relativeDb.size != 7) return FloatArray(7)
        val safeStrength = strength.coerceIn(0f, 1f)
        return FloatArray(7) { i ->
            val measured = if (calibration == "POST" && appliedGainDb != null && appliedGainDb.size == 7) {
                relativeDb[i] - appliedGainDb[i]
            } else {
                relativeDb[i]
            }
            val error = target.bandsDb[i] - measured
            val raw = 0.5f * error * safeStrength
            if (abs(raw) < 1f) 0f else raw.coerceIn(-maxCorrectionDb, maxCorrectionDb)
        }
    }

    /** Applies hysteresis and a per-tick rate limit, then bounds each offset to ±4 dB. */
    fun stepOffsets(
        currentDb: FloatArray,
        desiredDb: FloatArray,
        maxStepDb: Float,
    ): FloatArray = FloatArray(currentDb.size) { i ->
        val delta = desiredDb[i] - currentDb[i]
        if (abs(delta) < 1f) {
            currentDb[i]
        } else {
            (currentDb[i] + delta.coerceIn(-maxStepDb, maxStepDb)).coerceIn(-4f, 4f)
        }
    }

    /** The total correction, bounded so a set of small offsets cannot add up to a big boost. */
    fun totalOffsetDb(offsetsDb: FloatArray): Float =
        offsetsDb.sum().coerceIn(-6f, 6f)

    /** A one-line explanation for the Auto-EQ row, keyed off the first, fifth and sixth bands. */
    fun reason(offsetsDb: FloatArray, status: String): String = when {
        status != "Analysing..." -> "Paused"
        offsetsDb[0] > 0.5f -> "Bass needs a lift"
        offsetsDb[0] < -0.5f -> "Bass is strong"
        offsetsDb[4] > 0.5f -> "Vocals need clarity"
        offsetsDb[5] > 0.5f -> "Treble needs air"
        else -> "Balanced"
    }
}
