package ru.nyxsed.thetome.features.appsettings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import ru.nyxsed.thetome.core.domain.online.ServerAddress
import ru.nyxsed.thetome.core.domain.repository.AppSettingsRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineSettingsRepository
import ru.nyxsed.thetome.core.domain.timer.DayTimer
import ru.nyxsed.thetome.core.domain.usecase.GetListSceneryUseCase
import javax.inject.Inject

@HiltViewModel
class AppSettingsViewModel @Inject constructor(
    private val appSettings: AppSettingsRepository,
    private val onlineSettings: OnlineSettingsRepository,
    getListSceneryUseCase: GetListSceneryUseCase,
) : ViewModel() {

    val listScenery = getListSceneryUseCase()

    val showStoryteller = appSettings.showStoryteller
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)
    val keepScreenOn = appSettings.keepScreenOn
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), false)

    val dayTimerMinutes = appSettings.dayTimerMinutes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), DayTimer.DEFAULT_MINUTES)

    /** As typed by the host, see ServerAddress. */
    private val _serverUrl = MutableStateFlow("")
    val serverUrl = _serverUrl.asStateFlow()

    init {
        viewModelScope.launch { _serverUrl.value = onlineSettings.serverUrl.first() }
    }

    /** Only a valid address is stored, so a cleared field never replaces the last good one. */
    fun changeServerUrl(url: String) {
        _serverUrl.value = url
        val normalized = ServerAddress.normalize(url) ?: return
        viewModelScope.launch { onlineSettings.saveServerUrl(normalized) }
    }

    fun setDayTimerMinutes(minutes: Int) {
        viewModelScope.launch { appSettings.setDayTimerMinutes(minutes) }
    }

    fun setShowStoryteller(show: Boolean) {
        viewModelScope.launch { appSettings.setShowStoryteller(show) }
    }

    fun setKeepScreenOn(keep: Boolean) {
        viewModelScope.launch { appSettings.setKeepScreenOn(keep) }
    }
}
