package com.equal.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.equal.CrashLog
import com.equal.core.Fft
import com.equal.core.SpectrumMath

/** The projection a person granted, held only while the capture service runs (ported from Amla). */
object ProjectionHolder {
    @Volatile
    var projection: MediaProjection? = null
}

/**
 * In-memory playback capture for the optional live spectrum, adapted from Amla's `CaptureEngine`
 * (MIT, kalhydra6-wq; see THIRD_PARTY_NOTICES.md). Requires Android 10+ and the person's MediaProjection
 * consent. PCM is turned into seven band levels immediately and never written to a file.
 */
object EqualCaptureEngine {
    private const val SAMPLE_RATE = 48_000
    private const val FFT_SIZE = 1024

    var levels by mutableStateOf(FloatArray(SpectrumMath.bandNames.size) { SpectrumMath.MIN_DB })
        private set
    var running by mutableStateOf(false)
        private set

    private var record: AudioRecord? = null
    private var thread: Thread? = null

    fun start(projection: MediaProjection): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        stop()
        val config = runCatching {
            AudioPlaybackCaptureConfiguration.Builder(projection)
                .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                .addMatchingUsage(AudioAttributes.USAGE_GAME)
                .addMatchingUsage(AudioAttributes.USAGE_UNKNOWN)
                .build()
        }.getOrNull() ?: return false
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()
        val buffer = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(SAMPLE_RATE / 10)
        val recorder = runCatching {
            AudioRecord.Builder()
                .setAudioFormat(format)
                .setBufferSizeInBytes(buffer)
                .setAudioPlaybackCaptureConfig(config)
                .build()
        }.getOrNull() ?: return false

        record = recorder
        ProjectionHolder.projection = projection
        running = true
        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() { stop() }
        }, null)
        thread = Thread {
            val chunk = ShortArray(FFT_SIZE)
            val real = FloatArray(FFT_SIZE)
            val imag = FloatArray(FFT_SIZE)
            runCatching { recorder.startRecording() }
            while (running) {
                val read = runCatching { recorder.read(chunk, 0, chunk.size) }.getOrDefault(-1)
                if (read <= 0) continue
                for (i in 0 until read) real[i] = chunk[i] / 32768f
                for (i in read until FFT_SIZE) real[i] = 0f
                java.util.Arrays.fill(imag, 0f)
                Fft.transform(real, imag)
                val magnitudes = Fft.magnitudes(real, imag)
                levels = SpectrumMath.relativeBands(SpectrumMath.bandLevelsDb(magnitudes, SAMPLE_RATE))
            }
        }.also { it.start() }
        CrashLog.event("capture started")
        return true
    }

    fun stop() {
        running = false
        thread?.interrupt()
        thread = null
        runCatching { record?.stop() }
        runCatching { record?.release() }
        record = null
        ProjectionHolder.projection = null
    }
}
