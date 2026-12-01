package com.equal.core

import kotlin.math.max

/**
 * Single source of truth for the final EQ curve — adapted from Amla (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * Every layer (manual bands, gear curve, tone controls, Auto-EQ offsets) is summed here first, then clamped to
 * the device range and to the app's ±15 dB ceiling, then limited by the global boost cap. Nothing may be sent
 * to a DAC with values that did not pass through [finalize]. All values are dB; only the source app stored
 * gains in hundredths of a dB to match phone effect units, and that conversion is done at its boundary.
 */
object EqChainMath {

    const val APP_MAX_BAND_DB = 15f
    const val DEFAULT_MAX_TOTAL_BOOST_DB = 18f
    const val MIN_PREAMP_DB = -12f
    const val MAX_PREAMP_DB = 6f

    /** Amla bounded each gear/macro layer to this range before it reached a band. */
    const val LAYER_MIN_DB = -6f
    const val LAYER_MAX_DB = 6f

    const val ADVANCED_BAND_COUNT = 10
    const val WIDE_ADVANCED_BAND_COUNT = 31
    /** The cap itself is clamped: a caller cannot ask for an unbounded boost. */
    const val MAX_BOOST_CAP_DB = 24f
    /** When the boost cap bites, a quarter of the excess comes from the preamp. */
    const val PREAMP_RELIEF = 0.25f

    /**
     * Generic gear starting curves (five points, dB) and their preamp compensation. Gentle starting points,
     * not measurements of any product — same curves as the source app's gear types.
     */
    enum class GearCurve(val bandsDb: List<Float>, val preampDb: Float) {
        IEM(listOf(1f, 0f, 0f, 1f, -1f), -2f),
        EARBUDS(listOf(4f, 1f, 0f, 1f, 0f), -3f),
        TWS(listOf(3f, 1f, 0f, 1f, -1f), -3f),
        PHONE_SPEAKER(listOf(-6f, -1f, 1f, 2f, 0f), -2f),
        SMALL_BT_SPEAKER(listOf(-2f, 0f, 0f, 1f, 1f), -2f),
        LARGE_SPEAKER(listOf(1f, 0f, 0f, 0f, 1f), -1f),
        OVER_EAR(listOf(0f, 0f, 0f, 0f, 0f), 0f),
        OTHER(listOf(0f, 0f, 0f, 0f, 0f), 0f),
    }

    /**
     * Pure input for the chain. [bandsDb] are the user's own bands, [advancedGainsDb] the advanced-mode bands;
     * [aiOffsetsDb] are the seven analysis bands and are resampled to the device's band count. The four tone
     * controls are 0..1 fractions (the source sliders were 0..100). The stored profile is never modified.
     */
    data class Profile(
        val bandsDb: List<Float> = emptyList(),
        val preampDb: Float = 0f,
        val gear: GearCurve = GearCurve.OTHER,
        val gearCurveEnabled: Boolean = false,
        val gearStrength: Float = 1f,
        val gearCurveUsesPreamp: Boolean = true,
        val vocal: Float = 0f,
        val treble: Float = 0f,
        val warmth: Float = 0f,
        val punch: Float = 0f,
        val aiOffsetsDb: List<Float> = emptyList(),
        val advancedGainsDb: List<Float> = emptyList(),
    )

    /** The result of the chain: bands and preamp that are safe to hand to a device, plus whether the cap bit. */
    data class FinalEq(
        val bandsDb: FloatArray,
        val preampDb: Float,
        val totalBoostDb: Float,
        val capped: Boolean,
    )

    /** Linear interpolation of [shape] to [size] points; a missing shape becomes silence. */
    fun resample(shape: List<Float>, size: Int): List<Float> {
        val target = size.coerceAtLeast(1)
        if (shape.isEmpty()) return List(target) { 0f }
        if (shape.size == target) return shape
        if (target == 1) return listOf(shape.average().toFloat())

        return List(target) { index ->
            val position = index.toFloat() * (shape.size - 1) / (target - 1)
            val lower = kotlin.math.floor(position).toInt()
            val upper = minOf(lower + 1, shape.size - 1)
            val fraction = position - lower
            shape[lower] * (1f - fraction) + shape[upper] * fraction
        }
    }

    /** Gear curve plus tone controls, summed in dB and bounded like the source app's hardware-unit layers. */
    fun layerOffsets(profile: Profile, bandCount: Int): List<Float> {
        val strength = if (profile.gearCurveEnabled) profile.gearStrength.coerceIn(0f, 1f) else 0f
        val gearOffsets = if (strength > 0f) {
            resample(profile.gear.bandsDb, bandCount).map { (it * strength).coerceIn(LAYER_MIN_DB, LAYER_MAX_DB) }
        } else {
            List(bandCount) { 0f }
        }
        val vocal = profile.vocal.coerceIn(0f, 1f)
        val treble = profile.treble.coerceIn(0f, 1f)
        val warmth = profile.warmth.coerceIn(0f, 1f)
        val punch = profile.punch.coerceIn(0f, 1f)
        // Five shape points: punch lifts the low end, warmth the low mids, vocal the mids, treble the air.
        val macroShape = listOf(
            punch * 3f + warmth * 0.6f,
            warmth * 2f,
            vocal * 2f,
            vocal * 1f + treble * 1f,
            treble * 3f,
        )
        val macroOffsets = resample(macroShape, bandCount)
        return gearOffsets.indices.map { i ->
            ((gearOffsets.getOrNull(i) ?: 0f) + (macroOffsets.getOrNull(i) ?: 0f))
                .coerceIn(LAYER_MIN_DB, LAYER_MAX_DB)
        }
    }

    /** Stored preamp plus the gear curve's compensation, within the preamp range. */
    fun effectivePreampDb(profile: Profile): Float {
        val strength = if (profile.gearCurveEnabled) profile.gearStrength.coerceIn(0f, 1f) else 0f
        val delta = if (profile.gearCurveUsesPreamp && strength > 0f) profile.gear.preampDb * strength else 0f
        return (profile.preampDb + delta).coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB)
    }

    /** All simple-mode layers summed, in dB, before any clamping. */
    fun rawSimpleBandsDb(profile: Profile, bandCount: Int): FloatArray {
        val count = bandCount.coerceAtLeast(1)
        val layers = layerOffsets(profile, count)
        val ai = resample(profile.aiOffsetsDb, count)
        return FloatArray(count) { i ->
            (profile.bandsDb.getOrNull(i) ?: 0f) + (layers.getOrNull(i) ?: 0f) + (ai.getOrNull(i) ?: 0f)
        }
    }

    /** All advanced-mode layers summed, in dB, before any clamping. Only 10 and 31 bands are meaningful. */
    fun rawAdvancedBandsDb(profile: Profile, requestedCount: Int): FloatArray {
        val count = if (requestedCount == WIDE_ADVANCED_BAND_COUNT) {
            WIDE_ADVANCED_BAND_COUNT
        } else {
            ADVANCED_BAND_COUNT
        }
        val base = if (profile.advancedGainsDb.size == count) profile.advancedGainsDb else List(count) { 0f }
        val fiveLayer = layerOffsets(profile, 5)
        val layers = resample(fiveLayer, count)
        val ai = resample(profile.aiOffsetsDb, count)
        return FloatArray(count) { i -> base[i] + layers[i] + ai[i] }
    }

    /**
     * Clamps each band to the intersection of the device range and ±15 dB, clamps the preamp, then enforces
     * the combined boost cap: positive bands are scaled down and the preamp takes a quarter of the excess.
     * Returns a copy — the caller's array is never mutated.
     */
    fun finalize(
        rawBandsDb: FloatArray,
        rawPreampDb: Float,
        minDeviceDb: Float,
        maxDeviceDb: Float,
        maxTotalBoostDb: Float = DEFAULT_MAX_TOTAL_BOOST_DB,
    ): FinalEq {
        val lower = maxOf(minDeviceDb, -APP_MAX_BAND_DB)
        val upper = minOf(maxDeviceDb, APP_MAX_BAND_DB)
        val bands = FloatArray(rawBandsDb.size) { i -> rawBandsDb[i].coerceIn(lower, upper) }
        var preamp = rawPreampDb.coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB)
        val cap = maxTotalBoostDb.coerceIn(0f, MAX_BOOST_CAP_DB)
        var total = bands.sumOf { max(0f, it).toDouble() }.toFloat()
        var capped = false
        if (total > cap) {
            val scale = if (total > 0f) cap / total else 1f
            for (i in bands.indices) {
                if (bands[i] > 0f) bands[i] *= scale
            }
            val excess = total - cap
            preamp = (preamp - max(0f, excess) * PREAMP_RELIEF).coerceIn(MIN_PREAMP_DB, MAX_PREAMP_DB)
            total = cap
            capped = true
        }
        return FinalEq(bands, preamp, total, capped)
    }

    /** The full chain for one profile: pick the mode's raw bands, add its preamp, then finalize. */
    fun effective(
        profile: Profile,
        bandCount: Int,
        advanced: Boolean,
        minDeviceDb: Float,
        maxDeviceDb: Float,
        maxTotalBoostDb: Float = DEFAULT_MAX_TOTAL_BOOST_DB,
    ): FinalEq {
        val raw = if (advanced) {
            rawAdvancedBandsDb(profile, bandCount)
        } else {
            rawSimpleBandsDb(profile, bandCount)
        }
        return finalize(raw, effectivePreampDb(profile), minDeviceDb, maxDeviceDb, maxTotalBoostDb)
    }
}
