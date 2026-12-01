package com.equal.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Hysteresis: a flickering level must not flip the shared audio-active signal. */
class AudioActivityLogicTest {
    @Test fun `level above threshold activates after one second`() {
        var state = AudioActivityLogic.State()
        state = AudioActivityLogic.step(state, -30f, false, 500L)
        assertFalse(state.active)
        state = AudioActivityLogic.step(state, -30f, false, 600L)
        assertTrue(state.active)
        assertTrue(state.source.contains("level"))
    }

    @Test fun `silence deactivates after two seconds`() {
        var state = AudioActivityLogic.State(active = true)
        state = AudioActivityLogic.step(state, -60f, false, 1_000L)
        assertTrue(state.active)
        state = AudioActivityLogic.step(state, -60f, false, 1_100L)
        assertFalse(state.active)
    }

    @Test fun `playback callback keeps audio active without a level`() {
        var state = AudioActivityLogic.State()
        state = AudioActivityLogic.step(state, null, true, 1_000L)
        assertTrue(state.active)
        assertTrue(state.source.contains("playback"))
    }

    @Test fun `flicker does not immediately flip state`() {
        var state = AudioActivityLogic.State(active = true)
        state = AudioActivityLogic.step(state, -60f, false, 500L)
        assertTrue(state.active)
        state = AudioActivityLogic.step(state, -30f, false, 500L)
        assertTrue(state.active)
        assertTrue(state.source.contains("level"))
    }

    @Test fun `both sources are named and timers are capped`() {
        val state = AudioActivityLogic.step(
            AudioActivityLogic.State(), -30f, true, 9_999L,
        )
        assertTrue(state.active)
        assertTrue(state.source.contains("level + playback callback"))
        assertEqualsMs(AudioActivityLogic.ACTIVATE_MS, state.aboveMs)
        val quiet = AudioActivityLogic.step(state, -60f, false, 9_999L)
        assertEqualsMs(AudioActivityLogic.DEACTIVATE_MS, quiet.belowMs)
        assertFalse(quiet.active)
    }

    private fun assertEqualsMs(expected: Long, actual: Long) = assertEquals(expected, actual)
}
