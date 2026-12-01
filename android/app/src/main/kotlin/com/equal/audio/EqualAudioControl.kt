package com.equal.audio

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The small shared switch used by the quick tile and the home widget, adapted from Amla's `AudioController`
 * (MIT, kalhydra6-wq; see THIRD_PARTY_NOTICES.md). Only a boolean and a preset name are stored locally; the phone
 * effects screen reads the same switch when it is open. No device data, no network.
 */
object EqualAudioControl {
    private const val PREFS = "audio_control"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PRESET = "preset"

    private val presets = listOf("FLAT", "BASS BOOST", "VOCAL", "TREBLE", "PODCAST")
    private lateinit var prefs: android.content.SharedPreferences

    var enabled by mutableStateOf(false)
        private set
    var preset by mutableStateOf(presets[0])
        private set

    fun init(context: Context) {
        if (this::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        enabled = prefs.getBoolean(KEY_ENABLED, false)
        preset = prefs.getString(KEY_PRESET, presets[0]) ?: presets[0]
    }

    /** Named `setActive` because the delegated `enabled` property already owns the JVM setter `setEnabled`. */
    fun setActive(value: Boolean) {
        enabled = value
        runCatching { prefs.edit().putBoolean(KEY_ENABLED, value).apply() }
    }

    fun toggle() = setActive(!enabled)

    fun cyclePreset(step: Int = 1) {
        val index = presets.indexOf(preset).takeIf { it >= 0 } ?: 0
        preset = presets[(index + step).floorMod(presets.size)]
        runCatching { prefs.edit().putString(KEY_PRESET, preset).apply() }
    }

    private fun Int.floorMod(n: Int): Int = ((this % n) + n) % n
}
