package ru.nyxsed.thetome.core.data.repository

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import ru.nyxsed.thetome.core.domain.repository.AppSettingsRepository
import ru.nyxsed.thetome.core.domain.timer.DayTimer
import javax.inject.Inject
import javax.inject.Singleton

private val Context.appSettingsDataStore by preferencesDataStore(name = "app_settings")
private val KEY_SHOW_STORYTELLER = booleanPreferencesKey("show_storyteller")
private val KEY_SHOW_SEATING_HINTS = booleanPreferencesKey("show_seating_hints")
private val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
private val KEY_DAY_TIMER_MINUTES = intPreferencesKey("day_timer_minutes")

@Singleton
class AppSettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : AppSettingsRepository {

    override val showStoryteller: Flow<Boolean> = flag(KEY_SHOW_STORYTELLER, false)
    override val showSeatingHints: Flow<Boolean> = flag(KEY_SHOW_SEATING_HINTS, true)
    override val keepScreenOn: Flow<Boolean> = flag(KEY_KEEP_SCREEN_ON, false)

    override val dayTimerMinutes: Flow<Int> = context.appSettingsDataStore.data
        .map { it[KEY_DAY_TIMER_MINUTES] ?: DayTimer.DEFAULT_MINUTES }
        .distinctUntilChanged()

    override suspend fun setDayTimerMinutes(minutes: Int) {
        context.appSettingsDataStore.edit { it[KEY_DAY_TIMER_MINUTES] = minutes.coerceIn(DayTimer.MINUTES) }
    }

    override suspend fun setShowStoryteller(show: Boolean) = save(KEY_SHOW_STORYTELLER, show)
    override suspend fun setShowSeatingHints(show: Boolean) = save(KEY_SHOW_SEATING_HINTS, show)
    override suspend fun setKeepScreenOn(keep: Boolean) = save(KEY_KEEP_SCREEN_ON, keep)

    private fun flag(key: Preferences.Key<Boolean>, default: Boolean): Flow<Boolean> =
        context.appSettingsDataStore.data.map { it[key] ?: default }.distinctUntilChanged()

    private suspend fun save(key: Preferences.Key<Boolean>, value: Boolean) {
        context.appSettingsDataStore.edit { it[key] = value }
    }
}
