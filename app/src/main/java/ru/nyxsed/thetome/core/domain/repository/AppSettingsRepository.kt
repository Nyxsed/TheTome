package ru.nyxsed.thetome.core.domain.repository

import kotlinx.coroutines.flow.Flow

/** Preferences of the app, kept between games. */
interface AppSettingsRepository {
    /** Whether the storyteller circle is shown on the game screen. */
    val showStoryteller: Flow<Boolean>
    val keepScreenOn: Flow<Boolean>
    /** Length of the day timer. */
    val dayTimerMinutes: Flow<Int>
    suspend fun setDayTimerMinutes(minutes: Int)
    suspend fun setShowStoryteller(show: Boolean)
    suspend fun setKeepScreenOn(keep: Boolean)
}
