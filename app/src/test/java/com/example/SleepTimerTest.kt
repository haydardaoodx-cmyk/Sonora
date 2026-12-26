package com.example

import com.example.core.audio.playback.SleepTimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {

    @Test
    fun startAndTick_countsDownAndTriggersPauseAtZero() {
        val initial = SleepTimerState.start(minutes = 1, finishCurrentTrack = false, fadeOutSeconds = 10)
        assertTrue(initial.isActive)
        assertEquals(60_000L, initial.remainingMs)
        assertEquals(1f, initial.volumeMultiplier(), 0.001f)

        val (mid, pauseMid) = SleepTimerState.tick(initial, elapsedMs = 30_000L)
        assertFalse(pauseMid)
        assertEquals(30_000L, mid.remainingMs)
        assertEquals(1f, mid.volumeMultiplier(), 0.001f)
        assertEquals("0:30", mid.formattedRemaining())

        val (done, pauseDone) = SleepTimerState.tick(mid, elapsedMs = 30_000L)
        assertTrue(pauseDone)
        assertFalse(done.isActive)
    }

    @Test
    fun volumeMultiplier_fadesLinearlyInsideFadeWindow() {
        val state = SleepTimerState(
            isActive = true,
            remainingMs = 5_000L,
            totalDurationMs = 60_000L,
            fadeOutSeconds = 10
        )
        assertEquals(0.5f, state.volumeMultiplier(), 0.001f)

        val nearEnd = state.copy(remainingMs = 2_000L)
        assertEquals(0.2f, nearEnd.volumeMultiplier(), 0.001f)

        val zero = state.copy(remainingMs = 0L)
        assertEquals(0f, zero.volumeMultiplier(), 0.001f)
    }

    @Test
    fun finishCurrentTrack_waitsForTrackEndWithoutFadingOut() {
        val initial = SleepTimerState.start(minutes = 1, finishCurrentTrack = true, fadeOutSeconds = 10)
        val (expired, shouldPause) = SleepTimerState.tick(initial, elapsedMs = 60_000L)
        assertFalse(shouldPause)
        assertTrue(expired.isActive)
        assertTrue(expired.waitingForTrackEnd)
        assertEquals(1f, expired.volumeMultiplier(), 0.001f)
    }

    @Test
    fun extend_addsFiveMinutesAndClearsWaitingFlag() {
        val waiting = SleepTimerState(
            isActive = true,
            remainingMs = 0L,
            totalDurationMs = 60_000L,
            finishCurrentTrack = true,
            waitingForTrackEnd = true
        )
        val extended = SleepTimerState.extend(waiting, addMinutes = 5)
        assertTrue(extended.isActive)
        assertFalse(extended.waitingForTrackEnd)
        assertEquals(300_000L, extended.remainingMs)
        assertEquals(300_000L, extended.totalDurationMs)
    }
}
