package com.example.core.audio.playback

/**
 * Pure sleep timer state & fade-out gain calculation math (unit-tested in JVM tests).
 */
data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val finishCurrentTrack: Boolean = false,
    val fadeOutSeconds: Int = 10,
    val waitingForTrackEnd: Boolean = false
) {
    /**
     * Smoothly ramps volume down from 1.0 to 0.0 during the final [fadeOutSeconds] seconds.
     */
    fun volumeMultiplier(): Float {
        if (!isActive || waitingForTrackEnd || fadeOutSeconds <= 0) return 1f
        val fadeWindowMs = fadeOutSeconds * 1000L
        if (remainingMs >= fadeWindowMs) return 1f
        return (remainingMs.toFloat() / fadeWindowMs.toFloat()).coerceIn(0f, 1f)
    }

    fun formattedRemaining(): String {
        val totalSec = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
        val mins = totalSec / 60L
        val secs = totalSec % 60L
        return "%d:%02d".format(mins, secs)
    }

    companion object {
        fun start(minutes: Int, finishCurrentTrack: Boolean, fadeOutSeconds: Int = 10): SleepTimerState {
            val ms = minutes.coerceAtLeast(1) * 60_000L
            return SleepTimerState(
                isActive = true,
                remainingMs = ms,
                totalDurationMs = ms,
                finishCurrentTrack = finishCurrentTrack,
                fadeOutSeconds = fadeOutSeconds.coerceAtLeast(0),
                waitingForTrackEnd = false
            )
        }

        fun tick(state: SleepTimerState, elapsedMs: Long): Pair<SleepTimerState, Boolean> {
            if (!state.isActive || state.waitingForTrackEnd) return state to false
            val nextRemaining = (state.remainingMs - elapsedMs).coerceAtLeast(0L)
            if (nextRemaining == 0L) {
                return if (state.finishCurrentTrack) {
                    state.copy(remainingMs = 0L, waitingForTrackEnd = true) to false
                } else {
                    SleepTimerState() to true
                }
            }
            return state.copy(remainingMs = nextRemaining) to false
        }

        fun extend(state: SleepTimerState, addMinutes: Int = 5): SleepTimerState {
            if (!state.isActive) return start(addMinutes, finishCurrentTrack = false)
            val addMs = addMinutes.coerceAtLeast(1) * 60_000L
            return state.copy(
                remainingMs = state.remainingMs + addMs,
                totalDurationMs = maxOf(state.totalDurationMs, state.remainingMs + addMs),
                waitingForTrackEnd = false
            )
        }
    }
}
