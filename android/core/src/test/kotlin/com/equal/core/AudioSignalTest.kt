package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Formatting rules for signal-chain values. Encoding numbers mirror android.media.AudioFormat's values. */
class AudioSignalTest {
    private companion object {
        const val PCM_8BIT = 3
        const val PCM_16BIT = 2
        const val PCM_FLOAT = 4
        const val AC3 = 5
        const val E_AC3 = 6
        const val DTS = 7
        const val DTS_HD = 8
        const val MP3 = 9
        const val AAC_LC = 10
        const val AAC_HE_V1 = 11
        const val AAC_HE_V2 = 12
    }

    @Test fun `unknown values are shown as N A`() {
        assertEquals(AudioSignal.NA, AudioSignal.formatRate(null))
        assertEquals(AudioSignal.NA, AudioSignal.formatRateCompact(null))
        assertEquals(AudioSignal.NA, AudioSignal.formatDepth(null))
        assertEquals(AudioSignal.NA, AudioSignal.codecName(null))
        assertEquals(AudioSignal.NA, AudioSignal.formatChannels(null))
        assertEquals(AudioSignal.NA, AudioSignal.formatBitrate(null))
        assertEquals(AudioSignal.NA, AudioSignal.formatRate(0))
        assertEquals(AudioSignal.NA, AudioSignal.formatRateCompact(0))
        assertEquals(AudioSignal.NA, AudioSignal.formatDepth(0))
        assertEquals(AudioSignal.NA, AudioSignal.formatChannels(0))
        assertEquals(AudioSignal.NA, AudioSignal.formatLatency(null))
        assertEquals(AudioSignal.NA, AudioSignal.formatEstimatedLoudness(Float.NaN))
        assertEquals(AudioSignal.NA, AudioSignal.signalStatus(null))
    }

    @Test fun `rates format in kilohertz`() {
        assertEquals("44.1 kHz", AudioSignal.formatRate(44_100))
        assertEquals("96.0 kHz", AudioSignal.formatRate(96_000))
        assertEquals("44k", AudioSignal.formatRateCompact(44_100))
    }

    @Test fun `pcm encodings map to bit depth and codec`() {
        assertEquals(8, AudioSignal.bitDepth(PCM_8BIT))
        assertEquals(16, AudioSignal.bitDepth(PCM_16BIT))
        assertEquals(24, AudioSignal.bitDepth(PCM_FLOAT))
        assertNull(AudioSignal.bitDepth(AC3))
        assertEquals("PCM", AudioSignal.codecName(PCM_16BIT))
        assertEquals("24-bit", AudioSignal.formatDepth(PCM_FLOAT))
        assertEquals("Dolby Digital", AudioSignal.codecName(AC3))
        assertEquals("Dolby Digital+", AudioSignal.codecName(E_AC3))
        assertEquals("DTS", AudioSignal.codecName(DTS))
        assertEquals("DTS-HD", AudioSignal.codecName(DTS_HD))
        assertEquals("MP3", AudioSignal.codecName(MP3))
        assertEquals("AAC-LC", AudioSignal.codecName(AAC_LC))
        assertEquals("HE-AAC", AudioSignal.codecName(AAC_HE_V1))
        assertEquals("HE-AAC", AudioSignal.codecName(AAC_HE_V2))
    }

    @Test fun `hi res requires both rate and depth`() {
        assertTrue(AudioSignal.isHiRes(96_000, PCM_FLOAT))
        assertFalse(AudioSignal.isHiRes(48_000, PCM_FLOAT))
        assertFalse(AudioSignal.isHiRes(96_000, PCM_16BIT))
        assertFalse(AudioSignal.isHiRes(96_000, null))
    }

    @Test fun `resampled needs both rates`() {
        assertTrue(AudioSignal.isResampled(44_100, 48_000))
        assertFalse(AudioSignal.isResampled(null, 48_000))
        assertFalse(AudioSignal.isResampled(48_000, 48_000))
    }

    @Test fun `real device capability lists are formatted`() {
        assertEquals("44.1k 48k 96k", AudioSignal.formatRates(listOf(44_100, 48_000, 96_000)))
        assertEquals(AudioSignal.NA, AudioSignal.formatRates(emptyList()))
        assertEquals("44.1k 48k 96k 192k +2", AudioSignal.formatRates(listOf(192_000, 48_000, 44_100, 96_000, 44_100, 352_800, 384_000)))
        assertEquals("PCM / DTS-HD", AudioSignal.formatCodecs(listOf(PCM_16BIT, DTS_HD, PCM_FLOAT)))
        assertEquals(AudioSignal.NA, AudioSignal.formatCodecs(listOf(999, 0)))
    }

    @Test fun `usb ids are printed as hexadecimal`() {
        assertEquals("0x1234", AudioSignal.formatVendorId(0x1234))
        assertEquals("0xFFFF", AudioSignal.formatVendorId(-1))
    }

    @Test fun `bitrate latency loudness and peak status are labelled`() {
        assertEquals("256 kbps", AudioSignal.formatBitrate(256_000))
        assertEquals("12.5 ms (estimated)", AudioSignal.formatLatency(12.5f))
        assertEquals("-14.2 LU (estimated)", AudioSignal.formatEstimatedLoudness(-14.2f))
        assertEquals("Silence", AudioSignal.signalStatus(-9_000))
        assertEquals("Quiet signal", AudioSignal.signalStatus(-5_000))
        assertEquals("Good signal", AudioSignal.signalStatus(-2_000))
        assertEquals("Strong signal", AudioSignal.signalStatus(-500))
        assertEquals("Near clipping", AudioSignal.signalStatus(-50))
    }

    @Test fun `plain records carry no Android types`() {
        val track = NowPlayingInfo(title = "Song", artist = "Artist", hasSession = true)
        assertEquals("Song", track.title)
        assertEquals("Artist", track.artist)
        assertTrue(track.hasSession)
        assertEquals(0x1234, UsbIdentity("Maker", 0x1234, 1).vendorId)
    }
}
