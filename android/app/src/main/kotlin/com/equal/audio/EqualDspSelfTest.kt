package com.equal.audio

import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.audiofx.Equalizer
import com.equal.CrashLog
import com.equal.core.LoudnessMath
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.sin

/**
 * Plays a quiet two-tone test through its own AudioTrack with an Equalizer attached, adapted from Amla
 * (MIT, kalhydra6-wq; see THIRD_PARTY_NOTICES.md). One tone is boosted and the other cut, so a broken
 * effect engine is audible; the loudness estimate is only a rough RMS, not a measurement.
 */
object EqualDspSelfTest {
    private var track: AudioTrack? = null
    private var eq: Equalizer? = null
    private var thread: Thread? = null
    @Volatile
    private var running = false
    private val _estimatedLufs = MutableStateFlow<Float?>(null)
    val estimatedLufs: StateFlow<Float?> = _estimatedLufs.asStateFlow()

    val isRunning: Boolean get() = running

    fun start() {
        stop()
        _estimatedLufs.value = null
        val sampleRate = 44_100
        val bufferSize = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(sampleRate / 5)
        val audioTrack = runCatching {
            AudioTrack(AudioManager.STREAM_MUSIC, sampleRate, AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT, bufferSize, AudioTrack.MODE_STREAM)
        }.getOrNull() ?: run {
            CrashLog.event("self-test: no AudioTrack")
            return
        }

        val equalizer = runCatching {
            Equalizer(1, audioTrack.audioSessionId).apply {
                val range = bandLevelRange
                val low = range[0].toInt()
                val high = range[1].toInt()
                for (band in 0 until numberOfBands) {
                    val level = if (band == 0) high else low
                    setBandLevel(band.toShort(), level.toShort().coerceIn(low.toShort(), high.toShort()))
                }
                setEnabled(true)
            }
        }.getOrNull()
        eq = equalizer
        track = audioTrack

        running = true
        thread = Thread {
            val samples = ShortArray(bufferSize / 2)
            var phase = 0L
            audioTrack.play()
            while (running) {
                for (i in samples.indices) {
                    val t = phase + i
                    val value = sin(2.0 * Math.PI * 220.0 * t / sampleRate) * 0.4 +
                        sin(2.0 * Math.PI * 4000.0 * t / sampleRate) * 0.4
                    samples[i] = (value * 6_000).toInt().toShort()
                }
                phase += samples.size
                if (phase / samples.size % 16L == 0L) {
                    _estimatedLufs.value = LoudnessMath.estimatedLufs(LoudnessMath.rms(samples))
                }
                runCatching { audioTrack.write(samples, 0, samples.size) }
            }
        }.also { it.start() }
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
        runCatching { eq?.release() }
        runCatching { track?.stop() }
        runCatching { track?.release() }
        eq = null
        track = null
        _estimatedLufs.value = null
    }
}
