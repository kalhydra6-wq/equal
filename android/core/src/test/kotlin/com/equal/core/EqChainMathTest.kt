package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The chain that every EQ value passes through before a device sees it. */
class EqChainMathTest {
    @Test fun `bands are clamped to both the device range and the app ceiling`() {
        val final = EqChainMath.finalize(
            rawBandsDb = floatArrayOf(40f, -40f, 5f, 2f, 0f),
            rawPreampDb = 12f,
            minDeviceDb = -15f,
            maxDeviceDb = 15f,
            maxTotalBoostDb = 100f,
        )
        assertTrue(final.bandsDb.all { it <= EqChainMath.APP_MAX_BAND_DB })
        assertTrue(final.bandsDb.all { it >= -EqChainMath.APP_MAX_BAND_DB })
        assertEquals(EqChainMath.APP_MAX_BAND_DB, final.bandsDb[0], 0.001f)
        assertEquals(-EqChainMath.APP_MAX_BAND_DB, final.bandsDb[1], 0.001f)
        assertEquals(EqChainMath.MAX_PREAMP_DB, final.preampDb, 0.001f)
    }

    @Test fun `a narrow device range wins over the wider app ceiling`() {
        val final = EqChainMath.finalize(
            rawBandsDb = floatArrayOf(9f, -9f),
            rawPreampDb = 0f,
            minDeviceDb = -6f,
            maxDeviceDb = 6f,
            maxTotalBoostDb = 100f,
        )
        assertEquals(6f, final.bandsDb[0], 0.001f)
        assertEquals(-6f, final.bandsDb[1], 0.001f)
    }

    @Test fun `the safety cap scales boosts and lowers the preamp`() {
        val raw = floatArrayOf(10f, 12f, 8f, -2f)
        val final = EqChainMath.finalize(raw, 0f, -15f, 15f, 18f)
        assertTrue(final.capped)
        assertEquals(18f, final.bandsDb.sumOf { maxOf(0f, it).toDouble() }.toFloat(), 0.01f)
        assertEquals(18f, final.totalBoostDb, 0.01f)
        assertTrue(final.preampDb < 0f)
        assertEquals(-2f, final.bandsDb[3], 0.001f)
        assertEquals(10f, raw[0], 0.001f) // finalize never mutates the caller's array
    }

    @Test fun `a curve under the cap is left alone`() {
        val final = EqChainMath.finalize(floatArrayOf(4f, 5f, -3f), -2f, -15f, 15f, 18f)
        assertFalse(final.capped)
        assertEquals(9f, final.totalBoostDb, 0.001f)
        assertEquals(-2f, final.preampDb, 0.001f)
    }

    @Test fun `simple bands sum the manual curve, gear curve, tone controls and AI offsets`() {
        val profile = EqChainMath.Profile(
            bandsDb = listOf(1f, 1f, 1f, 1f, 1f),
            gear = EqChainMath.GearCurve.IEM,
            gearCurveEnabled = true,
            vocal = 0.5f,
            aiOffsetsDb = listOf(0.5f, 1f),
        )
        val raw = EqChainMath.rawSimpleBandsDb(profile, 5)
        assertEquals(2.5f, raw[0], 0.001f)
        assertEquals(1f, raw[4], 0.001f) // gear's -1 dB and the +1 dB AI offset cancel
    }

    @Test fun `tone controls at zero and full move the ends of the curve within the cap`() {
        // A gentle base curve so zero stays under the cap and the four tone sliders push it over it,
        // like Amla's BASS_BOOST preset did in the original test.
        val base = EqChainMath.Profile(
            bandsDb = listOf(4f, 3f, 2f, 1f, 0f),
            gear = EqChainMath.GearCurve.IEM,
            gearCurveEnabled = true,
        )
        val zero = base.copy()
        val full = base.copy(punch = 1f, warmth = 1f, vocal = 1f, treble = 1f)
        val zeroRaw = EqChainMath.rawSimpleBandsDb(zero, 5)
        val fullRaw = EqChainMath.rawSimpleBandsDb(full, 5)
        assertTrue(fullRaw[0] > zeroRaw[0])
        assertTrue(fullRaw[4] > zeroRaw[4])

        val zeroFinal = EqChainMath.finalize(zeroRaw, 0f, -15f, 15f, 18f)
        val fullFinal = EqChainMath.finalize(fullRaw, 0f, -15f, 15f, 18f)
        assertTrue(fullFinal.totalBoostDb <= 18f)
        assertTrue(fullFinal.bandsDb.all { it <= 15f })
        assertTrue(fullFinal.capped || fullFinal.totalBoostDb == zeroFinal.totalBoostDb)
    }

    @Test fun `advanced mode uses ten bands unless thirty one were asked for`() {
        val profile = EqChainMath.Profile(advancedGainsDb = List(10) { 1f })
        assertEquals(10, EqChainMath.rawAdvancedBandsDb(profile, 7).size)
        assertEquals(31, EqChainMath.rawAdvancedBandsDb(profile, 31).size)
        // Gains are only applied when their count matches the mode's band count.
        assertTrue(EqChainMath.rawAdvancedBandsDb(profile, 31).all { it == 0f })
    }

    @Test fun `effective combines the chosen mode with the gear compensated preamp`() {
        val profile = EqChainMath.Profile(
            bandsDb = listOf(4f),
            preampDb = -2f,
            gear = EqChainMath.GearCurve.IEM,
            gearCurveEnabled = true,
        )
        assertEquals(-4f, EqChainMath.effectivePreampDb(profile), 0.001f)
        val final = EqChainMath.effective(profile, 1, false, -15f, 15f, 18f)
        // Five gear points resampled to one band average to +0.2 dB.
        assertEquals(4.2f, final.totalBoostDb, 0.001f)
        assertEquals(-4f, final.preampDb, 0.001f)
        assertFalse(final.capped)
    }

    @Test fun `resampling interpolates a five point shape and fills a missing one with silence`() {
        assertEquals(listOf(0f, 0.5f, 1f), EqChainMath.resample(listOf(0f, 1f), 3))
        assertEquals(listOf(0f, 0f, 0f), EqChainMath.resample(emptyList(), 3))
    }
}
