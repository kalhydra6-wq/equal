package com.equal.core

/**
 * Pure hysteresis logic for the shared "audio active" signal — adapted from Amla (MIT, kalhydra6-wq), see THIRD_PARTY_NOTICES.md.
 *
 * A level meter alone flickers around its threshold and a playback callback alone misses quiet passages, so a
 * signal is considered active only after it has stayed above threshold for [ACTIVATE_MS], and inactive only
 * after [DEACTIVATE_MS] without either source. No timers or Android services: each tick is a pure [step].
 */
object AudioActivityLogic {

    const val LEVEL_THRESHOLD_DBFS = -50f
    const val ACTIVATE_MS = 1_000L
    const val DEACTIVATE_MS = 2_000L

    /** [aboveMs] and [belowMs] are capped at their thresholds; [source] is only a display string. */
    data class State(
        val active: Boolean = false,
        val aboveMs: Long = 0L,
        val belowMs: Long = 0L,
        val source: String = "level",
    )

    /** Advances the state machine by [deltaMs], given a level reading (or null) and a playback callback. */
    fun step(state: State, levelDbFs: Float?, playbackCallbackActive: Boolean, deltaMs: Long): State {
        val hasLevel = levelDbFs != null && levelDbFs > LEVEL_THRESHOLD_DBFS
        val activeNow = hasLevel || playbackCallbackActive
        val source = when {
            hasLevel && playbackCallbackActive -> "level + playback callback"
            hasLevel -> "level > -50 dBFS"
            playbackCallbackActive -> "playback callback"
            else -> "silent"
        }
        return if (activeNow) {
            val above = (state.aboveMs + deltaMs).coerceAtMost(ACTIVATE_MS)
            if (!state.active && above >= ACTIVATE_MS) {
                State(true, above, 0L, source)
            } else {
                State(state.active, above, 0L, source)
            }
        } else {
            val below = (state.belowMs + deltaMs).coerceAtMost(DEACTIVATE_MS)
            if (state.active && below >= DEACTIVATE_MS) {
                State(false, 0L, below, source)
            } else {
                State(state.active, 0L, below, source)
            }
        }
    }
}
