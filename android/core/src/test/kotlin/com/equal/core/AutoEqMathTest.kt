package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Auto-EQ target/offset math, in dB only. */
class AutoEqMathTest {
    @Test fun `unknown calibration disables correction`() {
        val result = AutoEqMath.desiredOffsets(
            FloatArray(7) { 4f }, AutoEqMath.target("WARM"), 1f, "UNKNOWN", null, 4f,
        )
        assertTrue(result.all { it == 0f })
    }

    @Test fun `post calibration subtracts applied gain`() {
        val relative = FloatArray(7)
        val applied = FloatArray(7) { 3f }
        val pre = AutoEqMath.desiredOffsets(relative, AutoEqMath.target("BALANCED"), 1f, "PRE", applied, 4f)
        val post = AutoEqMath.desiredOffsets(relative, AutoEqMath.target("BALANCED"), 1f, "POST", applied, 4f)
        assertTrue(pre.all { it == 0f })
        assertTrue(post.all { it > 0f })
    }

    @Test fun `hysteresis ignores tiny changes and the rate limit applies`() {
        val current = FloatArray(7)
        val desired = FloatArray(7) { 0.4f }
        assertTrue(AutoEqMath.stepOffsets(current, desired, 0.5f).all { it == 0f })
        val big = FloatArray(7) { 3f }
        val stepped = AutoEqMath.stepOffsets(current, big, 0.5f)
        assertTrue(stepped.all { it == 0.5f })
        assertTrue(stepped.all { it <= 4f })
    }

    @Test fun `total offset is capped to six dB`() {
        assertEquals(6f, AutoEqMath.totalOffsetDb(FloatArray(7) { 4f }), 0.001f)
        assertEquals(-6f, AutoEqMath.totalOffsetDb(FloatArray(7) { -4f }), 0.001f)
    }

    @Test fun `unknown target falls back to balanced and corrections respect strength and cap`() {
        assertEquals("BALANCED", AutoEqMath.target("NOT_A_TARGET").key)
        val relative = FloatArray(7)
        val weak = AutoEqMath.desiredOffsets(relative, AutoEqMath.target("BASS_LOVER"), 0f, "PRE", null, 4f)
        assertTrue(weak.all { it == 0f })
        val capped = AutoEqMath.desiredOffsets(relative, AutoEqMath.target("BASS_LOVER"), 1f, "PRE", null, 1f)
        assertTrue(capped.all { kotlin.math.abs(it) <= 1f })
    }

    @Test fun `reason explains the paused state and the band that needs work`() {
        val offsets = FloatArray(7)
        assertEquals("Paused", AutoEqMath.reason(offsets, "Idle"))
        offsets[0] = 1f
        assertEquals("Bass needs a lift", AutoEqMath.reason(offsets, "Analysing..."))
        offsets[0] = -1f
        assertEquals("Bass is strong", AutoEqMath.reason(offsets, "Analysing..."))
        offsets[0] = 0f
        offsets[4] = 1f
        assertEquals("Vocals need clarity", AutoEqMath.reason(offsets, "Analysing..."))
        offsets[4] = 0f
        offsets[5] = 1f
        assertEquals("Treble needs air", AutoEqMath.reason(offsets, "Analysing..."))
        offsets[5] = 0f
        assertEquals("Balanced", AutoEqMath.reason(offsets, "Analysing..."))
    }
}
