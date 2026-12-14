package com.equal.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.equal.CrashLog
import com.equal.core.Profile

/**
 * Phone-side audio effects, ported in simplified form from Amla's `AudioEngine` (MIT, kalhydra6-wq; see
 * THIRD_PARTY_NOTICES.md). This is a separate, opt-in path on the amla-full-port branch: Equal's normal path still
 * only writes EQ into a USB DAC. Session 0 targets the global output mix; a priority above zero takes control of the
 * effect engine instead of being silently ignored by another app.
 *
 * Every effect is created defensively: unsupported effects stay off, errors go to the local crash breadcrumbs, and
 * the app keeps running. No audio is recorded and nothing leaves the phone.
 */
class PhoneAudioEngine {
    data class Status(
        val ready: Boolean = false,
        val hasControl: Boolean = false,
        val enabled: Boolean = false,
        val detail: String = "Not started",
    )

    var status by mutableStateOf(Status())
        private set

    private var equalizer: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private var reverb: PresetReverb? = null

    private inline fun safe(name: String, block: () -> Unit) {
        try {
            block()
        } catch (error: Throwable) {
            CrashLog.event("effect $name: ${error.javaClass.simpleName}")
        }
    }

    /** Create the effects on the global session. The device's own band count and range decide what can be set. */
    fun ensure() {
        if (equalizer != null) return
        safe("equalizer") { equalizer = Equalizer(EFFECT_PRIORITY, GLOBAL_SESSION) }
        safe("bass") { bass = BassBoost(EFFECT_PRIORITY, GLOBAL_SESSION) }
        safe("virtualizer") { virtualizer = Virtualizer(EFFECT_PRIORITY, GLOBAL_SESSION) }
        safe("loudness") { loudness = LoudnessEnhancer(GLOBAL_SESSION) }
        safe("reverb") { reverb = PresetReverb(EFFECT_PRIORITY, GLOBAL_SESSION) }
        refresh()
    }

    /** The real band centres the phone reports, in Hz (the labels of the phone EQ screen). */
    fun bandFrequencies(): List<Int> {
        val eq = equalizer ?: return emptyList()
        return (0 until eq.numberOfBands).map { band ->
            val range = eq.getBandFreqRange(band.toShort())
            (range[0] + range[1]) / 2
        }
    }

    /** Apply a library profile to the phone EQ: nearest band for each parametric band, clamped to the device range. */
    fun apply(profile: Profile) {
        val eq = equalizer ?: return
        val range = eq.bandLevelRange
        val min = range[0].toInt()
        val max = range[1].toInt()
        for (band in profile.bands) {
            if (!band.enabled || band.gainDb == 0.0) continue
            val index = eq.getBand(band.freqHz.toInt().coerceIn(20, 20_000))
            if (index < 0) continue
            val level = (band.gainDb * 100).toInt().coerceIn(min, max)
            safe("band $index") { eq.setBandLevel(index, level.toShort()) }
        }
        if (!eq.enabled) setEnabled(true)
        refresh()
    }

    fun setEnabled(on: Boolean) {
        safe("eq enable") { equalizer?.enabled = on }
        safe("bass enable") { bass?.enabled = on }
        safe("virtualizer enable") { virtualizer?.enabled = on }
        safe("loudness enable") { loudness?.enabled = on }
        safe("reverb enable") { reverb?.enabled = on }
        refresh()
    }

    /** One slider on the phone EQ screen: [index] is from [bandFrequencies], [level] is in the device's own millibels. */
    /** Writing a band means the person wants to hear it: enable the effect before writing. */
    fun setBand(index: Short, level: Short) {
        if (equalizer?.enabled != true) setEnabled(true)
        safe("band $index") { equalizer?.setBandLevel(index, level) }
    }

    fun setBass(strength: Short) = safe("bass") { bass?.setStrength(strength) }
    fun setVirtualizer(strength: Short) = safe("virtualizer") { virtualizer?.setStrength(strength) }
    fun setLoudness(millibels: Int) = safe("loudness") { loudness?.setTargetGain(millibels) }
    fun setReverb(preset: Short) = safe("reverb") { reverb?.preset = preset }

    private fun refresh() {
        val eq = equalizer
        status = Status(
            ready = eq != null,
            hasControl = eq?.hasControl() == true,
            enabled = eq?.enabled == true,
            detail = if (eq == null) "This phone has no global equalizer" else
                "${eq.numberOfBands} bands · ${eq.bandLevelRange[0] / 100}..${eq.bandLevelRange[1] / 100} dB",
        )
    }

    fun release() {
        listOf(equalizer, bass, virtualizer, loudness, reverb).forEach { effect ->
            safe("release") { effect?.release() }
        }
        equalizer = null
        bass = null
        virtualizer = null
        loudness = null
        reverb = null
        refresh()
    }

    private companion object {
        const val GLOBAL_SESSION = 0
        const val EFFECT_PRIORITY = 10
    }
}
