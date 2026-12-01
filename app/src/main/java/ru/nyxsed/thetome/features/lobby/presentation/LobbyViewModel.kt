package ru.nyxsed.thetome.features.lobby.presentation

import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.online.OnlineException
import ru.nyxsed.thetome.core.domain.online.ConnectionState
import ru.nyxsed.thetome.core.domain.online.OnlineSession
import ru.nyxsed.thetome.core.domain.online.SeatSync
import ru.nyxsed.thetome.core.domain.online.SessionState
import ru.nyxsed.thetome.core.domain.repository.GameStateRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineSettingsRepository
import ru.nyxsed.thetome.core.domain.usecase.GenerateQrUseCase
import javax.inject.Inject

@HiltViewModel
class LobbyViewModel @Inject constructor(
    private val games: GameStateRepository,
    private val session: OnlineSession,
    private val settings: OnlineSettingsRepository,
    private val generateQrUseCase: GenerateQrUseCase,
) : ViewModel() {

    /** What only this screen knows: a room being made and the last failed command. */
    private data class Local(
        val isCreating: Boolean = true,
        val createError: Int? = null,
        val error: Int? = null,
        val isClosing: Boolean = false,
    )

    private val local = MutableStateFlow(Local())
    private var qr: Pair<String, Bitmap?>? = null

    val state = combine(
        session.state,
        flow { games.loadGameState().filterNotNull().collect { emit(it.players.orEmpty()) } },
        local,
    ) { online, seats, local -> lobbyState(online, seats, local) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, LobbyState())

    init {
        viewModelScope.launch {
            val saved = settings.room.first()
            // a room made on another server is of no use here
            if (saved != null && saved.serverUrl == settings.serverUrl.first()) {
                local.update { it.copy(isCreating = false) }
            } else {
                createRoom()
            }
        }
        viewModelScope.launch {
            // an error from the time without a connection is outdated once it is back
            var wasConnected = false
            session.state.map { it.connection == ConnectionState.CONNECTED }.collect { connected ->
                if (connected && !wasConnected) local.update { it.copy(error = null) }
                wasConnected = connected
            }
        }
    }

    private fun lobbyState(online: SessionState, seats: List<Player>, local: Local): LobbyState {
        val room = online.room
        val phase = when {
            local.createError != null -> LobbyPhase.CreateFailed(local.createError)
            local.isCreating || room == null -> LobbyPhase.Creating
            online.ended != null -> LobbyPhase.Ended(online.ended)
            else -> LobbyPhase.Open
        }
        if (room != null && qr?.first != room.joinUrl) qr = room.joinUrl to generateQrUseCase(room.joinUrl)
        return LobbyState(
            phase = phase,
            room = room,
            qr = qr?.second,
            connection = when (online.connection) {
                ConnectionState.CONNECTED -> LobbyConnection.CONNECTED
                ConnectionState.OFFLINE -> LobbyConnection.OFFLINE
                else -> LobbyConnection.CONNECTING
            },
            roomPlayers = online.players,
            seats = seats,
            error = local.error,
            isClosing = local.isClosing,
        )
    }

    fun createRoom() {
        local.update { it.copy(isCreating = true, createError = null, error = null) }
        viewModelScope.launch {
            try {
                session.createRoom(settings.serverUrl.first())
                local.update { it.copy(isCreating = false) }
            } catch (e: OnlineException) {
                local.update { it.copy(isCreating = false, createError = errorText(e)) }
            }
        }
    }

    fun reconnect() = session.reconnect()

    fun removeRoomPlayer(playerId: String) {
        local.update { it.copy(error = null) }
        viewModelScope.launch {
            try {
                // the seat is freed when the server sends the new list
                session.removePlayer(playerId)
            } catch (e: OnlineException) {
                local.update { it.copy(error = errorText(e)) }
            }
        }
    }

    fun addPlayerWithoutPhone(seatIndex: Int, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { renameSeat(seatIndex, name.trim()) }
    }

    fun removePlayerWithoutPhone(seatIndex: Int) {
        viewModelScope.launch { renameSeat(seatIndex, null) }
    }

    fun moveSeat(from: Int, to: Int) {
        viewModelScope.launch { updateSeats { SeatSync.swap(it, from, to) } }
    }

    fun closeRoom(onClosed: () -> Unit) {
        local.update { it.copy(isClosing = true, error = null) }
        viewModelScope.launch {
            try {
                session.closeRoom()
                onClosed()
            } catch (e: OnlineException) {
                local.update { it.copy(isClosing = false, error = errorText(e)) }
            }
        }
    }

    private suspend fun renameSeat(seatIndex: Int, name: String?) {
        updateSeats { seats ->
            seats.mapIndexed { index, seat ->
                if (index == seatIndex && seat.remotePlayerId == null) seat.copy(name = name) else seat
            }
        }
    }

    private suspend fun updateSeats(transform: (List<Player>) -> List<Player>) {
        games.updateGameState { it.copy(players = transform(it.players.orEmpty())) }
    }

    private fun errorText(e: OnlineException): Int = when (e.code) {
        null -> R.string.text_error_network
        OnlineException.RATE_LIMITED -> R.string.text_error_rate_limited
        OnlineException.UNSUPPORTED_PROTOCOL -> R.string.text_error_outdated
        OnlineException.ROOM_NOT_FOUND, OnlineException.UNAUTHORIZED -> R.string.text_lobby_gone_title
        else -> R.string.text_error_server
    }
}
