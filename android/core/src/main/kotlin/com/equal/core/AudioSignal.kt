package com.equal.core

import java.util.Locale

/** Numeric values of android.media.AudioFormat encodings. Kept as plain Ints so :core stays JVM-only. */
private const val ENCODING_PCM_8BIT = 3
private const val ENCODING_PCM_16BIT = 2
private const val ENCODING_PCM_FLOAT = 4
private const val ENCODING_AC3 = 5
private const val ENCODING_E_AC3 = 6
private const val ENCODING_DTS = 7
private const val ENCODING_DTS_HD = 8
private const val ENCODING_MP3 = 9
private const val ENCODING_AAC_LC = 10
private const val ENCODING_AAC_HE_V1 = 11
private const val ENCODING_AAC_HE_V2 = 12

/** A track reported by an active media session. Unknown values stay empty (the UI shows [AudioSignal.NA]). */
data class NowPlayingInfo(
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val sourceApp: String? = null,
    val sourcePackage: String? = null,
    val artwork: Any? = null,
    val permissionGranted: Boolean = false,
    val hasSession: Boolean = false,
)

/** USB identity matched from device descriptors, or a plain record when no match is available. */
data class UsbIdentity(
    val manufacturer: String?,
    val vendorId: Int,
    val productId: Int,
)

/**
 * Pure formatting helpers, adapted from Amla (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * The source reported what a phone's audio framework said about a stream or device; Equal keeps the same
 * number-to-label rules but feeds them from its own signal chain. Android's `AudioFormat` constants are
 * replaced above by local Ints of the same values, so none of this needs an Android runtime.
 */
object AudioSignal {

    const val NA = "N/A"

    fun formatRate(rateHz: Int?): String =
        if (rateHz == null || rateHz <= 0) NA else "${rateHz / 1000}.${(rateHz % 1000) / 100} kHz"

    fun formatRateCompact(rateHz: Int?): String =
        if (rateHz == null || rateHz <= 0) NA else "${rateHz / 1000}k"

    /** The phone reported >=24-bit precision as PCM_FLOAT; 24 is the effective depth of that path. */
    fun bitDepth(encoding: Int?): Int? = when (encoding) {
        ENCODING_PCM_8BIT -> 8
        ENCODING_PCM_16BIT -> 16
        ENCODING_PCM_FLOAT -> 24
        else -> null
    }

    fun formatDepth(encoding: Int?): String = bitDepth(encoding)?.let { "$it-bit" } ?: NA

    fun codecName(encoding: Int?): String = when (encoding) {
        ENCODING_PCM_8BIT,
        ENCODING_PCM_16BIT,
        ENCODING_PCM_FLOAT -> "PCM"
        ENCODING_AC3 -> "Dolby Digital"
        ENCODING_E_AC3 -> "Dolby Digital+"
        ENCODING_DTS -> "DTS"
        ENCODING_DTS_HD -> "DTS-HD"
        ENCODING_MP3 -> "MP3"
        ENCODING_AAC_LC -> "AAC-LC"
        ENCODING_AAC_HE_V1,
        ENCODING_AAC_HE_V2 -> "HE-AAC"
        else -> NA
    }

    fun formatChannels(count: Int?): String = when {
        count == null || count <= 0 -> NA
        count == 1 -> "Mono"
        count == 2 -> "Stereo"
        else -> "$count ch"
    }

    /** Both a high rate and at least 24-bit precision are needed before calling a path hi-res. */
    fun isHiRes(rateHz: Int?, encoding: Int?): Boolean {
        val depth = bitDepth(encoding) ?: return false
        return (rateHz ?: 0) >= 96_000 && depth >= 24
    }

    fun isResampled(inputRate: Int?, outputRate: Int?): Boolean =
        inputRate != null && outputRate != null && inputRate > 0 && outputRate > 0 && inputRate != outputRate

    fun formatVendorId(id: Int): String = String.format(Locale.US, "0x%04X", id and 0xFFFF)

    fun formatBitrate(bitrate: Int?): String =
        if (bitrate == null || bitrate <= 0) NA else "${bitrate / 1000} kbps"

    /** A compact, real list of rates a device reports, four at most. */
    fun formatRates(rates: List<Int>): String {
        val useful = rates.filter { it > 0 }.distinct().sorted()
        if (useful.isEmpty()) return NA
        val shown = useful.take(4).joinToString(" ") { rateLabel(it) }
        return if (useful.size > 4) "$shown +${useful.size - 4}" else shown
    }

    private fun rateLabel(rate: Int): String {
        val value = rate / 1000f
        return if (value == value.toInt().toFloat()) {
            "${value.toInt()}k"
        } else {
            String.format(Locale.US, "%.1f", value) + "k"
        }
    }

    /** Unique codec names from the encodings a device reports, three at most. */
    fun formatCodecs(encodings: List<Int>): String {
        val names = encodings.map(::codecName).filter { it != NA }.distinct()
        return if (names.isEmpty()) NA else names.take(3).joinToString(" / ")
    }

    fun formatLatency(ms: Float?): String =
        if (ms == null || ms <= 0f) NA else String.format(Locale.US, "%.1f ms (estimated)", ms)

    fun formatEstimatedLoudness(lufs: Float?): String =
        if (lufs == null || !lufs.isFinite()) NA else
            String.format(Locale.US, "%.1f LU (estimated)", lufs)

    /** Turns a peak in millibels into the one-line status the signal card shows. */
    fun signalStatus(peakMdB: Int?): String = when {
        peakMdB == null -> NA
        peakMdB < -8_000 -> "Silence"
        peakMdB < -3_000 -> "Quiet signal"
        peakMdB > -200 -> "Near clipping"
        peakMdB > -1_000 -> "Strong signal"
        else -> "Good signal"
    }
}
