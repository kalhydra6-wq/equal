package com.equal.audio

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.floor

/** A locally saved phone-EQ curve. Only band levels and a name; no app or device data. */
@Serializable
data class PhoneEqProfile(val name: String, val levels: List<Int>)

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
    private const val KEY_BASS = "bass"
    private const val KEY_SURROUND = "surround"
    private const val KEY_PROFILES = "profiles"

    /** Five-point starting curves in dB, interpolated onto whatever bands the phone actually reports. */
    private val CURVES = mapOf(
        "FLAT" to listOf(0f, 0f, 0f, 0f, 0f),
        "BASS" to listOf(7f, 4f, 1f, -1f, -2f),
        "TREBLE" to listOf(-2f, -1f, 1f, 4f, 7f),
        "VOCAL" to listOf(-2f, 1f, 5f, 3f, -1f),
        "ROCK" to listOf(5f, 2f, -1f, 2f, 5f),
        "POP" to listOf(2f, 3f, 5f, 2f, 0f),
        "JAZZ" to listOf(3f, 0f, 1f, 3f, 5f),
        "CLASSICAL" to listOf(4f, 1f, -1f, 2f, 4f),
        "ELECTRONIC" to listOf(6f, 3f, -1f, 3f, 6f),
        "ACOUSTIC" to listOf(2f, 2f, 3f, 2f, 1f),
        "PODCAST" to listOf(-3f, -1f, 4f, 5f, 2f),
        "NIGHT" to listOf(1f, 0f, 0f, -2f, -3f),
        "BASS HEAD" to listOf(8f, 5f, 0f, -2f, -3f),
        "AIRY" to listOf(-2f, -1f, 1f, 5f, 7f),
    )

    val presetNames: List<String> get() = CURVES.keys.toList()

    private val json = Json { ignoreUnknownKeys = true }

    /** Linear interpolation of the five-point curve onto the phone's real band count. */
    private fun resample(shape: List<Float>, size: Int): List<Float> {
        if (shape.isEmpty()) return List(size) { 0f }
        if (shape.size == size) return shape
        if (size == 1) return listOf(shape.average().toFloat())
        return List(size) { i ->
            val pos = i.toFloat() * (shape.size - 1) / (size - 1)
            val lo = floor(pos).toInt()
            val hi = minOf(lo + 1, shape.lastIndex)
            val f = pos - lo
            shape[lo] * (1f - f) + shape[hi] * f
        }
    }

    private var eq: Equalizer? = null
    private var bass: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    /** 0 is the global mix (unreliable on many phones); a player session makes the effect audible in that player. */
    private var sessionId: Int = 0
    private lateinit var prefs: android.content.SharedPreferences

    var bands by mutableStateOf<List<PhoneEqBand>>(emptyList())
        private set
    var enabled by mutableStateOf(false)
        private set
    var status by mutableStateOf("Not started")
        private set
    /** FPlay-style bass boost, 0..1000; the value written to the effect is saved locally. */
    var bassStrength by mutableStateOf(0)
        private set
    /** Surround / virtualizer strength, 0..1000, written to the same audio session. */
    var surroundStrength by mutableStateOf(0)
        private set

    /** Called once from the Application so the Settings screen can open without a delay. */
    fun init(context: Context) {
        if (this::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        enabled = prefs.getBoolean(KEY_ENABLED, false)
        bassStrength = prefs.getInt(KEY_BASS, 0).coerceIn(0, 1000)
        surroundStrength = prefs.getInt(KEY_SURROUND, 0).coerceIn(0, 1000)
        val created = ensure()
        if (created) {
            setActive(enabled)
            setBass(bassStrength)
            setSurround(surroundStrength)
        }
    }

    /** Create the effect and read its real bands. Tries a higher priority when another app owns the engine. */
    fun ensure(): Boolean {
        val existing = eq
        if (existing != null) return true
        var created: Equalizer? = null
        for (priority in listOf(0, 10)) {
            val attempt = runCatching { Equalizer(priority, sessionId) }.getOrNull() ?: continue
            if (attempt.hasControl()) { created = attempt; break }
            created = created ?: attempt
        }
        if (created == null) {
            status = "This phone has no equalizer effect"
            return false
        }
        eq = created
        bass = runCatching { BassBoost(0, sessionId) }.getOrNull()
        virtualizer = runCatching { Virtualizer(0, sessionId) }.getOrNull()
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
        status = "${bands.size} bands · $min..$max dB · ${if (sessionId != 0) "player session $sessionId" else if (created.hasControl()) "controls the engine" else "shared engine"}"
        return true
    }

    /** The session the EQ is currently attached to (0 = global mix). */
    fun attachedSession(): Int = sessionId

    /**
     * Attach to the in-app player's audio session. A global effect on session 0 is silently ignored by most
     * modern phones; the same effect attached to a real AudioTrack session changes that playback audibly.
     */
    fun attach(session: Int) {
        if (session <= 0 || session == sessionId) return
        runCatching { eq?.release() }
        runCatching { bass?.release() }
        runCatching { virtualizer?.release() }
        eq = null
        bass = null
        virtualizer = null
        sessionId = session
        if (ensure()) {
            bands.forEach { band ->
                runCatching { eq?.setBandLevel(band.index, (band.levelDb * 100).toShort()) }
            }
            setActive(enabled)
            setBass(bassStrength)
            setSurround(surroundStrength)
        }
    }

    /** Master switch. The saved value is restored on the next launch. */
    /** Named `setActive` because the delegated `enabled` property already owns the JVM setter `setEnabled`. */
    fun setActive(on: Boolean) {
        enabled = on
        if (ensure()) {
            runCatching { eq?.enabled = on }
            runCatching { bass?.enabled = on && bassStrength > 0 }
            runCatching { virtualizer?.enabled = on && surroundStrength > 0 }
        }
        if (this::prefs.isInitialized) runCatching { prefs.edit().putBoolean(KEY_ENABLED, on).apply() }
    }

    /** FPlay's bass boost: 0 closes the effect, higher values are written and read back. */
    fun setBass(strength: Int) {
        val safe = strength.coerceIn(0, 1000)
        val booster = bass
        // BassBoost exposes only a setter in the platform stubs, so remember the value we wrote.
        bassStrength = if (booster != null) {
            runCatching {
                booster.enabled = safe > 0
                if (safe > 0) booster.setStrength(safe.toShort())
            }
            safe
        } else safe
        if (this::prefs.isInitialized) runCatching { prefs.edit().putInt(KEY_BASS, bassStrength).apply() }
    }

    /** Surround / virtualizer: 0 closes the effect. Written to the same session as the EQ. */
    fun setSurround(strength: Int) {
        val safe = strength.coerceIn(0, 1000)
        val effect = virtualizer
        surroundStrength = if (effect != null) {
            runCatching {
                effect.enabled = enabled && safe > 0
                if (safe > 0) effect.setStrength(safe.toShort())
            }
            safe
        } else safe
        if (this::prefs.isInitialized) runCatching { prefs.edit().putInt(KEY_SURROUND, surroundStrength).apply() }
    }

    /** One real band: the slider writes to the device and the value is read back before it is saved. */
    fun setBand(band: PhoneEqBand, levelDb: Int) {
        if (!ensure()) return
        // A curve or a slider means the person wants to hear it: switch the effect on first.
        // Previously the effect stayed disabled until the separate master switch was tapped, so
        // brand curves were written to the device but had no audible result.
        if (!enabled) setActive(true)
        val safe = levelDb.coerceIn(band.minDb, band.maxDb)
        val index = band.index
        val written = runCatching {
            eq?.setBandLevel(index, (safe * 100).toShort())
            eq?.getBandLevel(index)?.toInt()?.div(100) ?: safe
        }.getOrDefault(safe)
        bands = bands.map { if (it.index == index) it.copy(levelDb = written) else it }
        if (this::prefs.isInitialized) runCatching { prefs.edit().putInt("band_${band.freqHz}", written).apply() }
    }

    /** A starting curve, resampled onto the bands the phone actually reports and written through [setBand]. */
    fun applyPreset(kind: String) {
        applyShape((CURVES[kind] ?: CURVES.getValue("FLAT")).map { it.toInt() })
    }

    /** Apply any five-point shape (including a brand curve) to the phone's real bands. */
    fun applyShape(shape: List<Int>) {
        val resampled = resample(shape.map { it.toFloat() }, bands.size.coerceAtLeast(1))
        bands.forEachIndexed { i, band -> setBand(band, resampled[i].toInt().coerceIn(band.minDb, band.maxDb)) }
    }

    /** Curves the person saved under a name, kept locally with their band levels. */
    fun profiles(): List<PhoneEqProfile> = runCatching {
        if (!this::prefs.isInitialized) emptyList()
        else json.decodeFromString<List<PhoneEqProfile>>(prefs.getString(KEY_PROFILES, "[]")!!)
    }.getOrDefault(emptyList())

    fun saveProfile(name: String) {
        if (!this::prefs.isInitialized) return
        val clean = name.trim().take(18)
        if (clean.isBlank()) return
        val next = profiles().filterNot { it.name.equals(clean, ignoreCase = true) } +
            PhoneEqProfile(clean, bands.map { it.levelDb })
        runCatching { prefs.edit().putString(KEY_PROFILES, json.encodeToString(next)).apply() }
    }

    fun loadProfile(profile: PhoneEqProfile) {
        bands.forEachIndexed { i, band -> setBand(band, profile.levels.getOrNull(i) ?: 0) }
    }

    fun deleteProfile(name: String) {
        if (!this::prefs.isInitialized) return
        val next = profiles().filterNot { it.name == name }
        runCatching { prefs.edit().putString(KEY_PROFILES, json.encodeToString(next)).apply() }
    }
}
