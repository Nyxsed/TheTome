package ru.nyxsed.thetome.features.appsettings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.nyxsed.thetome.BuildConfig
import ru.nyxsed.thetome.core.domain.online.ServerAddress
import ru.nyxsed.thetome.core.domain.repository.AppSettingsRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineSettingsRepository
import ru.nyxsed.thetome.core.domain.timer.DayTimer
import javax.inject.Inject

@HiltViewModel
class AppSettingsViewModel @Inject constructor(
    private val appSettings: AppSettingsRepository,
    private val onlineSettings: OnlineSettingsRepository,
) : ViewModel() {

    val showStoryteller = appSettings.showStoryteller
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)
    val showSeatingHints = appSettings.showSeatingHints
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), true)
    val keepScreenOn = appSettings.keepScreenOn
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

    val dayTimerMinutes = appSettings.dayTimerMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), DayTimer.DEFAULT_MINUTES)

    /** As typed by the host, see ServerAddress. */
    private val _serverUrl = MutableStateFlow("")
    val serverUrl = _serverUrl.asStateFlow()

    private var saveUrlJob: Job? = null

    init {
        viewModelScope.launch { _serverUrl.value = onlineSettings.serverUrl.first() }
    }

    /** Keeps the text as typed; a valid address is stored after a short pause. */
    fun changeServerUrl(url: String) {
        _serverUrl.value = url
        saveUrlJob?.cancel()
        saveUrlJob = viewModelScope.launch {
            delay(SAVE_URL_DELAY_MS)
            saveServerUrl(url)
        }
    }

    /** Saves right away, e.g. when the field loses focus or the screen closes. */
    fun commitServerUrl() {
        saveUrlJob?.cancel()
        viewModelScope.launch { saveServerUrl(_serverUrl.value) }
    }

    private suspend fun saveServerUrl(url: String) {
        val normalized = ServerAddress.normalize(url, allowHttp = BuildConfig.DEBUG) ?: return
        // finish the write even if the screen is closed right after it
        withContext(NonCancellable) { onlineSettings.saveServerUrl(normalized) }
    }

    fun setDayTimerMinutes(minutes: Int) {
        viewModelScope.launch { appSettings.setDayTimerMinutes(minutes) }
    }

    fun setShowStoryteller(show: Boolean) {
        viewModelScope.launch { appSettings.setShowStoryteller(show) }
    }

    fun setShowSeatingHints(show: Boolean) {
        viewModelScope.launch { appSettings.setShowSeatingHints(show) }
    }

    fun setKeepScreenOn(keep: Boolean) {
        viewModelScope.launch { appSettings.setKeepScreenOn(keep) }
    }

    private companion object {
        const val SAVE_URL_DELAY_MS = 600L
    }
}
