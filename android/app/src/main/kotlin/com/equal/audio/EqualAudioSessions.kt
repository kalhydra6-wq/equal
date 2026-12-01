package com.equal.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.equal.CrashLog

/** Local list of audio sessions other apps announced; no audio or app names are kept. */
object EqualAudioSessions {
    val ids = mutableStateListOf<Int>()
    var lastEvent by mutableStateOf("None")
        private set

    fun opened(id: Int, context: Context) {
        if (id <= 0 || id in ids) return
        ids.add(id)
        lastEvent = "Session $id opened"
        CrashLog.event("audio session opened")
        EqualEffectSessionReceiver.register(context)
    }

    fun closed(id: Int) {
        ids.removeAll { it == id }
        lastEvent = "Session $id closed"
        CrashLog.event("audio session closed")
    }
}

/**
 * Music players can announce the audio session they opened so effect-control apps can attach to it.
 * This is the fallback for devices that ignore global (session 0) effects; Equal only records the id.
 */
class EqualEffectSessionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, 0)
        if (id == 0) return
        when (intent.action) {
            AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION -> EqualAudioSessions.opened(id, context)
            AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION -> EqualAudioSessions.closed(id)
        }
    }

    companion object {
        private val instance = EqualEffectSessionReceiver()
        @Volatile
        private var registered = false

        /** Registered once from the application; dynamic so no manifest receiver wakes the app for every player. */
        fun register(context: Context) {
            if (registered) return
            runCatching {
                val filter = android.content.IntentFilter().apply {
                    addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
                    addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
                }
                context.applicationContext.registerReceiver(instance, filter)
                registered = true
            }
        }
    }
}
