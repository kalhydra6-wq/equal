package com.equal.audio

import android.media.audiofx.Visualizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.equal.CrashLog
import com.equal.core.SpectrumMath

/**
 * Live seven-band spectrum from Android's Visualizer, adapted from Amla's `SpectrumAnalyzer`/`VisualizerRegistry`
 * (MIT, kalhydra6-wq; see THIRD_PARTY_NOTICES.md). The Visualizer returns only low-quality output-mix FFT data,
 * not a recording; Android still requires RECORD_AUDIO, so the UI asks first. Nothing is stored or uploaded.
 */
class PhoneVisualizer {
    var levels by mutableStateOf(FloatArray(SpectrumMath.bandNames.size) { SpectrumMath.MIN_DB })
        private set
    var running by mutableStateOf(false)
        private set

    private var visualizer: Visualizer? = null

    private val listener = object : Visualizer.OnDataCaptureListener {
        override fun onWaveFormDataCapture(visualizer: Visualizer?, waveform: ByteArray?, samplingRate: Int) = Unit
        override fun onFftDataCapture(visualizer: Visualizer?, fft: ByteArray?, samplingRate: Int) {
            if (fft == null) return
            val magnitudes = SpectrumMath.fftMagnitudes(fft)
            levels = SpectrumMath.relativeBands(SpectrumMath.bandLevelsDb(magnitudes, samplingRate / 1000))
        }
    }

    /** Returns false when the platform refuses the effect (unsupported device or missing permission). */
    fun start(): Boolean {
        if (running) return true
        val created = runCatching { Visualizer(0) }.getOrNull() ?: runCatching { Visualizer(1) }.getOrNull()
        if (created == null) {
            CrashLog.event("visualizer unavailable")
            return false
        }
        val ok = runCatching {
            created.setDataCaptureListener(listener, 10_000, false, true)
            created.enabled = true
        }.isSuccess
        if (!ok) {
            runCatching { created.release() }
            return false
        }
        visualizer = created
        running = true
        return true
    }

    fun stop() {
        runCatching { visualizer?.setDataCaptureListener(null, 0, false, false) }
        runCatching { visualizer?.enabled = false }
        runCatching { visualizer?.release() }
        visualizer = null
        running = false
    }
}
