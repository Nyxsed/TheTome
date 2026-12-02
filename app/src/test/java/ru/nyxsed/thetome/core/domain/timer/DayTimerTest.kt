package ru.nyxsed.thetome.core.domain.timer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val LENGTH = 300_000L

class DayTimerTest {
    @Test
    fun startsPausesAndContinues() {
        val started = DayTimer().toggle(now = 1_000, length = LENGTH)
        assertTrue(started.isRunning)

        val paused = started.toggle(now = 61_000, length = LENGTH)
        assertFalse(paused.isRunning)
        assertEquals(240_000L, paused.left(now = 999_000, length = LENGTH))

        val resumed = paused.toggle(now = 100_000, length = LENGTH)
        assertEquals(230_000L, resumed.left(now = 110_000, length = LENGTH))
    }

    @Test
    fun finishedTimerStartsOver() {
        val finished = DayTimer().toggle(now = 0, length = LENGTH)
        assertEquals(0L, finished.left(now = LENGTH + 5, length = LENGTH))
        assertEquals(LENGTH, finished.toggle(now = 400_000, length = LENGTH).left(400_000, LENGTH))
    }

    @Test
    fun anotherDayGetsAFreshTimer() {
        val timer = DayTimer(gameId = 1, day = 1).toggle(now = 0, length = LENGTH)
        assertEquals(timer, timer.forDay(1, 1))
        assertEquals(DayTimer(1, 2), timer.forDay(1, 2))
    }
}
