package com.equal.player

import com.equal.core.Band
import com.equal.core.EqChainMath
import com.equal.core.Presets
import com.equal.core.isPass

/**
 * Bridge from Equal's profile model to the native engine, adapted from Amla
 * (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * No EQ math is duplicated here: [Presets.bands] is the source of the 18 curves
 * (five centres at 60/250/1000/4000/12000 Hz, gains = shape * [Presets.MAX_GAIN_DB]),
 * and [EqChainMath.finalize] owns the safety cap. Only the mapping to the engine's
 * peaking-biquad bands lives here; shelves, pass filters and disabled bands carry
 * no gain on this path, so the DSP never invents a curve the profile does not have.
 */
object EqualEngineAdapter {

    /** The native engine's own band limit (kMaxBands) — the C++ side clamps again. */
    private const val MAX_NATIVE_BANDS = 31
    /** Q of a preset band (Presets.bands uses 0.9 for every curve). */
    private const val DEFAULT_Q = 0.9f

    /** Send a profile's bands to the processor and turn the DSP on. */
    fun apply(processor: EqualEngineProcessor, bands: List<Band>) {
        val source = bands.take(MAX_NATIVE_BANDS)
        if (source.isEmpty()) {
            pause(processor)
            return
        }

        val frequencies = FloatArray(source.size) { i ->
            val hz = source[i].freqHz
            if (hz in 20.0..20_000.0) hz.toFloat()
            else Presets.frequencies.getOrNull(i)?.toFloat() ?: 1_000f
        }
        val rawGains = FloatArray(source.size) { i ->
            val band = source[i]
            if (band.enabled && !band.type.isPass) band.gainDb.toFloat() else 0f
        }
        // One cap for every path into native code: ±15 dB per band, the preamp
        // range and the combined-boost limit. The engine clamps once more.
        val safe = EqChainMath.finalize(
            rawBandsDb = rawGains,
            rawPreampDb = 0f,
            minDeviceDb = -EqChainMath.APP_MAX_BAND_DB,
            maxDeviceDb = EqChainMath.APP_MAX_BAND_DB,
        )
        val qValues = source.map { it.q.toFloat() }.filter { it > 0f }
        val q = if (qValues.isEmpty()) DEFAULT_Q
        else (qValues.sum() / qValues.size).coerceIn(0.1f, 10f)

        processor.setEq(frequencies, safe.bandsDb, q)
        processor.setBypass(false)
    }

    /** Flat preset, still through the engine so the limiter keeps its state. */
    fun flat(processor: EqualEngineProcessor) {
        val frequencies = Presets.frequencies.map { it.toFloat() }.toFloatArray()
        processor.setEq(frequencies, FloatArray(frequencies.size), DEFAULT_Q)
        processor.setBypass(false)
    }

    /** Keep playback bit-identical (the engine pauses; its limiter rests with it). */
    fun pause(processor: EqualEngineProcessor) {
        processor.setBypass(true)
    }
}
