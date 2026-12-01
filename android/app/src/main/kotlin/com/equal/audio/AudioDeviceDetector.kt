package com.equal.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * Output-device awareness, adapted from Amla's `AudioDeviceDetector` (MIT, kalhydra6-wq; see THIRD_PARTY_NOTICES.md).
 * This branch adds phone-side effects, so it matters which output is active; the normal Equal build never needed it
 * because the EQ was written into the USB DAC itself. Only device types and names are kept - no audio is captured.
 */
class AudioDeviceDetector(context: Context) {
    private val manager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    var outputs by mutableStateOf<List<AudioDeviceInfo>>(emptyList())
        private set

    /** The active output's short label, e.g. "Bluetooth", "USB", "Wired" or "Speaker". */
    var current by mutableStateOf("Unknown")
        private set

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<AudioDeviceInfo>) = refresh()
        override fun onAudioDevicesRemoved(removedDevices: Array<AudioDeviceInfo>) = refresh()
    }

    fun start() {
        refresh()
        runCatching { manager.registerAudioDeviceCallback(callback, null) }
    }

    fun stop() = runCatching { manager.unregisterAudioDeviceCallback(callback) }

    private fun refresh() {
        val all = runCatching {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter { it.isSink }
        }.getOrDefault(emptyList())
        outputs = all
        current = all.firstOrNull { it.type in ACTIVE_FIRST }?.let(::label) ?: all.firstOrNull()?.let(::label) ?: "Unknown"
    }

    private fun label(info: AudioDeviceInfo): String = when (info.type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> "Bluetooth"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB"
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
        AudioDeviceInfo.TYPE_HDMI, AudioDeviceInfo.TYPE_HDMI_ARC -> "HDMI"
        AudioDeviceInfo.TYPE_LINE_OUT -> "Line out"
        else -> "Other"
    }

    private companion object {
        val ACTIVE_FIRST = setOf(
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        )
    }
}
