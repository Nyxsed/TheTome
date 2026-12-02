package ru.nyxsed.thetome.core.domain.timer

/**
 * Countdown of one day. Times are milliseconds of a monotonic clock, so the timer
 * doesn't drift while the screen is not shown.
 */
data class DayTimer(
    val gameId: Long = 0,
    val day: Int = 0,
    /** Set while running. */
    val endsAt: Long? = null,
    /** Set while paused. Both are null before the start. */
    val pausedLeft: Long? = null,
) {
    val isRunning: Boolean get() = endsAt != null

    /** Every day starts with a fresh timer. */
    fun forDay(gameId: Long, day: Int): DayTimer =
        if (this.gameId == gameId && this.day == day) this else DayTimer(gameId, day)

    fun left(now: Long, length: Long): Long =
        endsAt?.let { (it - now).coerceAtLeast(0) } ?: pausedLeft ?: length

    fun pause(now: Long): DayTimer =
        if (endsAt == null) this else copy(endsAt = null, pausedLeft = (endsAt - now).coerceAtLeast(0))

    /** Starts, pauses or continues; a finished timer starts over. */
    fun toggle(now: Long, length: Long): DayTimer {
        val left = left(now, length)
        return when {
            left == 0L -> copy(endsAt = now + length, pausedLeft = null)
            isRunning -> pause(now)
            else -> copy(endsAt = now + left, pausedLeft = null)
        }
    }

    companion object {
        const val DEFAULT_MINUTES = 5
        val MINUTES = 1..30
    }
}
