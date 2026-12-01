package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Rough RMS-based estimates; the UI labels them as estimates, not calibrated LUFS. */
class LoudnessMathTest {
    @Test fun `a full scale signal estimates around zero LU`() {
        val samples = ShortArray(1000) { Short.MAX_VALUE }
        val lufs = LoudnessMath.estimatedLufs(LoudnessMath.rms(samples))
        assertTrue(lufs != null)
        assertEquals(0f, lufs!!, 0.5f)
    }

    @Test fun `silence and invalid values return null`() {
        assertNull(LoudnessMath.estimatedLufs(0f))
        assertNull(LoudnessMath.estimatedLufs(Float.NaN))
        assertNull(LoudnessMath.estimatedLufs(1.5f))
        assertEquals(0f, LoudnessMath.rms(ShortArray(0)), 0f)
    }

    @Test fun `gain is clamped to a safe range`() {
        assertEquals(-15f, LoudnessMath.gainForTarget(-14f, -40f), 0f)
        assertEquals(15f, LoudnessMath.gainForTarget(-14f, 20f), 0f)
        assertEquals(0f, LoudnessMath.gainForTarget(-14f, -14f), 0f)
    }

    @Test fun `db conversion is symmetric`() {
        assertEquals(1f, LoudnessMath.dbToLinear(0f), 0.001f)
        assertEquals(2f, LoudnessMath.dbToLinear(6.0206f), 0.01f)
        assertEquals(0.5f, LoudnessMath.dbToLinear(-6.0206f), 0.01f)
    }
}
