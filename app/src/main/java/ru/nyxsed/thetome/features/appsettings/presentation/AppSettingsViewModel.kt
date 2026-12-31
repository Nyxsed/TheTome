package ru.nyxsed.thetome.features.appsettings.presentation

import androidx.annotation.StringRes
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
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.online.OnlineException
import ru.nyxsed.thetome.core.domain.online.ServerAddress
import ru.nyxsed.thetome.core.domain.repository.AppSettingsRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineRoomRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineSettingsRepository
import ru.nyxsed.thetome.core.domain.timer.DayTimer
import javax.inject.Inject

sealed interface ServerStatus {
    data object Idle : ServerStatus
    data object Checking : ServerStatus
    data object Reachable : ServerStatus
    data object Saved : ServerStatus
    data class Failed(@StringRes val message: Int) : ServerStatus
}

@HiltViewModel
class AppSettingsViewModel @Inject constructor(
    private val appSettings: AppSettingsRepository,
    private val onlineSettings: OnlineSettingsRepository,
    private val onlineRooms: OnlineRoomRepository,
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

    private val _serverStatus = MutableStateFlow<ServerStatus>(ServerStatus.Idle)
    val serverStatus = _serverStatus.asStateFlow()

    private var saveUrlJob: Job? = null
    private var checkJob: Job? = null

    init {
        viewModelScope.launch { _serverUrl.value = onlineSettings.serverUrl.first() }
    }

    /** Keeps the text as typed; a valid address is stored after a short pause. */
    fun changeServerUrl(url: String) {
        _serverUrl.value = url
        checkJob?.cancel()
        _serverStatus.value = ServerStatus.Idle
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

    /** Saves the address from the button and tells the host it is done. */
    fun saveServer() {
        saveUrlJob?.cancel()
        checkJob?.cancel()
        viewModelScope.launch {
            _serverStatus.value = if (saveServerUrl(_serverUrl.value)) {
                ServerStatus.Saved
            } else {
                ServerStatus.Idle
            }
        }
    }

    /** Checks that the server at the typed address answers, without saving it. */
    fun checkServer() {
        val normalized = ServerAddress.normalize(_serverUrl.value, allowHttp = BuildConfig.DEBUG) ?: return
        checkJob?.cancel()
        checkJob = viewModelScope.launch {
            _serverStatus.value = ServerStatus.Checking
            _serverStatus.value = try {
                onlineRooms.checkConnection(normalized)
                ServerStatus.Reachable
            } catch (e: OnlineException) {
                ServerStatus.Failed(errorText(e))
            }
        }
    }

    private suspend fun saveServerUrl(url: String): Boolean {
        val normalized = ServerAddress.normalize(url, allowHttp = BuildConfig.DEBUG) ?: return false
        // finish the write even if the screen is closed right after it
        withContext(NonCancellable) { onlineSettings.saveServerUrl(normalized) }
        return true
    }

    private fun errorText(e: OnlineException): Int = when (e.code) {
        null -> R.string.text_error_network
        OnlineException.RATE_LIMITED -> R.string.text_error_rate_limited
        OnlineException.UNSUPPORTED_PROTOCOL -> R.string.text_error_outdated
        else -> R.string.text_error_server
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
