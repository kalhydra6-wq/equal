package com.equal.core

import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Small in-place radix-2 FFT, adapted from Amla (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * No dependencies, no audio storage: the spectrum analyser owns the buffers and this only turns them into
 * magnitudes. The transformer requires a power-of-two size and mutates both arrays in place.
 */
object Fft {

    /** In-place forward transform. [real] and [imag] must have the same power-of-two length. */
    fun transform(real: FloatArray, imag: FloatArray) {
        require(real.size == imag.size) { "real and imag must match" }
        val n = real.size
        require(n > 0 && n and (n - 1) == 0) { "FFT size must be a power of two" }

        // Bit-reversal permutation puts the inputs in butterfly order.
        var j = 0
        for (i in 1 until n) {
            var bit = n shr 1
            while (j and bit != 0) {
                j = j xor bit
                bit = bit shr 1
            }
            j = j xor bit
            if (i < j) {
                real[i] = real[j].also { real[j] = real[i] }
                imag[i] = imag[j].also { imag[j] = imag[i] }
            }
        }

        var len = 2
        while (len <= n) {
            val angle = -2.0 * Math.PI / len
            val wLenReal = cos(angle).toFloat()
            val wLenImag = sin(angle).toFloat()
            var i = 0
            while (i < n) {
                var wReal = 1f
                var wImag = 0f
                for (k in 0 until len / 2) {
                    val uReal = real[i + k]
                    val uImag = imag[i + k]
                    val vReal = real[i + k + len / 2] * wReal - imag[i + k + len / 2] * wImag
                    val vImag = real[i + k + len / 2] * wImag + imag[i + k + len / 2] * wReal
                    real[i + k] = uReal + vReal
                    imag[i + k] = uImag + vImag
                    real[i + k + len / 2] = uReal - vReal
                    imag[i + k + len / 2] = uImag - vImag
                    val nextReal = wReal * wLenReal - wImag * wLenImag
                    wImag = wReal * wLenImag + wImag * wLenReal
                    wReal = nextReal
                }
                i += len
            }
            len *= 2
        }
    }

    /** One-sided magnitudes (n/2 + 1 points) of a transformed pair of buffers. */
    fun magnitudes(real: FloatArray, imag: FloatArray): FloatArray =
        FloatArray(real.size / 2 + 1) { k -> hypot(real[k], imag[k]) }
}
