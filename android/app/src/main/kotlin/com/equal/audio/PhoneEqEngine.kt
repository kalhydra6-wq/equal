package com.equal.audio

import android.content.Context
import android.media.audiofx.Equalizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** One band of the phone's own equalizer, with the device's real frequency and dB range. */
data class PhoneEqBand(val index: Short, val freqHz: Int, val minDb: Int, val maxDb: Int, val levelDb: Int)

/**
 * A working phone equalizer for the Settings screen.
 *
 * This is separate from Equal's USB DAC write path: it attaches to Android's global audio session so it changes
 * what the phone itself plays. The band count, frequencies and ranges come from the device, never from a guess;
 * levels are read back and saved locally by frequency, so a different phone does not inherit another phone's curve.
 * If the platform refuses to create the effect (some devices do), [status] says so and the rest of the app still works.
 */
object PhoneEqEngine {
    private const val GLOBAL_SESSION = 0
    private const val PREFS = "phone_eq"
    private const val KEY_ENABLED = "enabled"

    private var eq: Equalizer? = null
    private lateinit var prefs: android.content.SharedPreferences

    var bands by mutableStateOf<List<PhoneEqBand>>(emptyList())
        private set
    var enabled by mutableStateOf(false)
        private set
    var status by mutableStateOf("Not started")
        private set

    /** Called once from the Application so the Settings screen can open without a delay. */
    fun init(context: Context) {
        if (this::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        enabled = prefs.getBoolean(KEY_ENABLED, false)
        val created = ensure()
        if (created) setActive(enabled)
    }

    /** Create the effect and read its real bands. Tries a higher priority when another app owns the engine. */
    fun ensure(): Boolean {
        val existing = eq
        if (existing != null) return true
        var created: Equalizer? = null
        for (priority in listOf(0, 10)) {
            val attempt = runCatching { Equalizer(priority, GLOBAL_SESSION) }.getOrNull() ?: continue
            if (attempt.hasControl()) { created = attempt; break }
            created = created ?: attempt
        }
        if (created == null) {
            status = "This phone has no equalizer effect"
            return false
        }
        eq = created
        val range = created.bandLevelRange
        val min = range[0].toInt() / 100
        val max = range[1].toInt() / 100
        bands = (0 until created.numberOfBands).map { index ->
            val hz = created.getBandFreqRange(index.toShort())[0]
            val saved = prefs.getInt("band_$hz", Int.MIN_VALUE)
            val level = if (saved in min..max) saved else 0.coerceIn(min, max)
            if (saved in min..max) {
                runCatching { created.setBandLevel(index.toShort(), (level * 100).toShort()) }
            }
            PhoneEqBand(index.toShort(), hz, min, max, level)
        }
        status = "${bands.size} bands · $min..$max dB · ${if (created.hasControl()) "controls the engine" else "shared engine"}"
        return true
    }

    /** Master switch. The saved value is restored on the next launch. */
    /** Named `setActive` because the delegated `enabled` property already owns the JVM setter `setEnabled`. */
    fun setActive(on: Boolean) {
        enabled = on
        if (ensure()) runCatching { eq?.enabled = on }
        if (this::prefs.isInitialized) runCatching { prefs.edit().putBoolean(KEY_ENABLED, on).apply() }
    }

    /** One real band: the slider writes to the device and the value is read back before it is saved. */
    fun setBand(band: PhoneEqBand, levelDb: Int) {
        if (!ensure()) return
        val safe = levelDb.coerceIn(band.minDb, band.maxDb)
        val index = band.index
        val written = runCatching {
            eq?.setBandLevel(index, (safe * 100).toShort())
            eq?.getBandLevel(index)?.toInt()?.div(100) ?: safe
        }.getOrDefault(safe)
        bands = bands.map { if (it.index == index) it.copy(levelDb = written) else it }
        if (this::prefs.isInitialized) runCatching { prefs.edit().putInt("band_${band.freqHz}", written).apply() }
    }

    /** A few starting curves, mapped onto the bands the phone actually reports. */
    fun applyPreset(kind: String) {
        val count = bands.size.coerceAtLeast(1)
        val shape = when (kind) {
            "BASS" -> List(count) { i -> if (i == 0) 6 else if (i == 1) 3 else 0 }
            "TREBLE" -> List(count) { i -> if (i == count - 1) 6 else if (i == count - 2) 3 else 0 }
            "VOCAL" -> List(count) { i -> if (i in 1..2) 4 else 0 }
            else -> List(count) { 0 }
        }
        bands.forEachIndexed { i, band -> setBand(band, shape[i].coerceIn(band.minDb, band.maxDb)) }
    }
}
