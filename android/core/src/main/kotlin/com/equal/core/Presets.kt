package com.equal.core

import kotlin.math.roundToInt

/**
 * A small set of general starting curves, adapted from Amla's 5-point preset shapes (MIT, kalhydra6-wq; see
 * THIRD_PARTY_NOTICES.md). Unlike Amla these are parametric PEAK bands for Equal's DAC write path: no phone-side
 * audio processing, no bass boost / virtualizer / reverb effects. Five bands keep every preset usable on DACs
 * that allow only five bands, and [MAX_GAIN_DB] keeps them inside every supported DAC's gain range.
 */
object Presets {
    /** The dB a shape value of 1 maps to; below the ±10 dB limit of the most restricted supported DAC. */
    const val MAX_GAIN_DB = 9.0

    /** Log-spaced band centres corresponding to the five shape points of the source curves. */
    val frequencies = listOf(60.0, 250.0, 1000.0, 4000.0, 12000.0)

    data class Preset(val key: String, val label: String, val shape: List<Double>, val preampDb: Double)

    private fun preset(key: String, label: String, preamp: Int, vararg shape: Double) =
        Preset(key, label, shape.toList(), preamp.toDouble())

    /** The general curves; FLAT and CUSTOM are left out (a flat profile is made with NEW PROFILE). */
    val all: List<Preset> = listOf(
        preset("BASS_BOOST", "BASS BOOST", -3, 0.85, 0.55, 0.15, -0.1, -0.2),
        preset("TREBLE", "TREBLE", -2, -0.2, -0.1, 0.1, 0.55, 0.85),
        preset("VOCAL", "VOCAL", -2, -0.25, 0.1, 0.65, 0.4, -0.1),
        preset("ROCK", "ROCK", -3, 0.65, 0.25, -0.2, 0.25, 0.65),
        preset("POP", "POP", -2, 0.25, 0.5, 0.7, 0.3, 0.0),
        preset("JAZZ", "JAZZ", -2, 0.35, 0.0, 0.2, 0.45, 0.65),
        preset("CLASSICAL", "CLASSICAL", -2, 0.45, 0.15, -0.1, 0.35, 0.55),
        preset("ELECTRONIC", "ELECTRONIC", -4, 0.75, 0.35, -0.1, 0.35, 0.75),
        preset("ACOUSTIC", "ACOUSTIC", -1, 0.25, 0.3, 0.45, 0.3, 0.15),
        preset("PODCAST", "PODCAST", -2, -0.45, -0.1, 0.55, 0.7, 0.3),
        preset("STUDIO_NEUTRAL", "STUDIO NEUTRAL", -1, 0.1, 0.0, 0.0, 0.0, 0.1),
        preset("DEEP_PUNCH", "DEEP PUNCH", -4, 0.9, 0.4, -0.05, -0.1, 0.1),
        preset("CRYSTAL_VOCAL", "CRYSTAL VOCAL", -2, -0.3, 0.05, 0.75, 0.5, 0.1),
        preset("WARM_ANALOG", "WARM ANALOG", -2, 0.35, 0.3, 0.05, 0.1, -0.1),
        preset("CONCERT_LIVE", "CONCERT LIVE", -2, 0.2, 0.05, 0.1, 0.35, 0.55),
        preset("NIGHT_EASY", "NIGHT EASY", -2, 0.15, 0.05, 0.0, -0.2, -0.45),
        preset("BASS_HEAD", "BASS HEAD", -5, 1.0, 0.6, 0.0, -0.2, -0.3),
        preset("AIRY_TREBLE", "AIRY TREBLE", -2, -0.25, -0.1, 0.1, 0.6, 0.9),
    )

    /** The parametric bands of a preset, with empty ids (the app gives each one an id when it creates the profile). */
    fun bands(preset: Preset): List<Band> = preset.shape.mapIndexed { i, value ->
        Band("", FilterType.PEAK, frequencies[i], (value * MAX_GAIN_DB * 10).roundToInt() / 10.0, 0.9)
    }
}
