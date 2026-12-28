package ru.nyxsed.thetome.core.domain.repository

import kotlinx.coroutines.flow.Flow

/** Preferences of the app, kept between games. */
interface AppSettingsRepository {
    /** Whether the storyteller circle is shown on the game screen. */
    val showStoryteller: Flow<Boolean>
    /** Whether computed seating hints are shown next to role hints. */
    val showSeatingHints: Flow<Boolean>
    val keepScreenOn: Flow<Boolean>
    /** Length of the day timer. */
    val dayTimerMinutes: Flow<Int>
    suspend fun setDayTimerMinutes(minutes: Int)
    suspend fun setShowStoryteller(show: Boolean)
    suspend fun setShowSeatingHints(show: Boolean)
    suspend fun setKeepScreenOn(keep: Boolean)
}
