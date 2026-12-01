package ru.nyxsed.thetome.features.lobby.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.online.OnlineException
import ru.nyxsed.thetome.core.domain.models.online.OnlineRoom
import ru.nyxsed.thetome.core.domain.models.online.RoomEvent
import ru.nyxsed.thetome.core.domain.online.SeatSync
import ru.nyxsed.thetome.core.domain.repository.GameStateRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineRoomRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineSettingsRepository
import ru.nyxsed.thetome.core.domain.usecase.GenerateQrUseCase
import javax.inject.Inject

@HiltViewModel
class LobbyViewModel @Inject constructor(
    private val games: GameStateRepository,
    private val rooms: OnlineRoomRepository,
    private val settings: OnlineSettingsRepository,
    private val generateQrUseCase: GenerateQrUseCase,
) : ViewModel() {

    private val _state = MutableStateFlow(LobbyState())
    val state = _state.asStateFlow()

    private var connection: Job? = null

    init {
        viewModelScope.launch {
            games.loadGameState()
                .filterNotNull()
                .collect { game -> _state.update { it.copy(seats = game.players.orEmpty()) } }
        }
        viewModelScope.launch { keepInSync() }
        viewModelScope.launch {
            val saved = settings.room.first()
            // a room made on another server is of no use here
            if (saved != null && saved.serverUrl == settings.serverUrl.first()) open(saved) else createRoom()
        }
    }

    /** Seats follow the room, and the server learns the seating from the app. */
    private suspend fun keepInSync() {
        _state
            // a stale list must not move anybody, so only a live connection counts
            .map { state ->
                val players = state.roomPlayers
                if (state.connection == LobbyConnection.CONNECTED && players != null) state.seats to players else null
            }
            .distinctUntilChanged()
            .filterNotNull()
            .collect { (seats, players) ->
                if (SeatSync.link(seats, players) != seats) {
                    // the stored game changes, and this block runs again with the new seats
                    updateSeats { SeatSync.link(it, players) }
                    return@collect
                }
                val order = SeatSync.serverOrder(seats, players)
                val room = _state.value.room
                if (room != null && order != players.map { it.id }) {
                    try {
                        rooms.setSeating(room, order)
                    } catch (e: OnlineException) {
                        // the next change of seats or players sends it again
                    }
                }
            }
    }

    fun createRoom() {
        connection?.cancel()
        _state.update {
            it.copy(phase = LobbyPhase.Creating, room = null, qr = null, roomPlayers = null, error = null)
        }
        viewModelScope.launch {
            val serverUrl = settings.serverUrl.first()
            try {
                val room = rooms.createRoom(serverUrl)
                // ids of an earlier room mean nothing in this one
                updateSeats { SeatSync.unlinkAll(it) }
                settings.saveRoom(room)
                open(room)
            } catch (e: OnlineException) {
                _state.update { it.copy(phase = LobbyPhase.CreateFailed(errorText(e))) }
            }
        }
    }

    private fun open(room: OnlineRoom) {
        connection?.cancel()
        _state.update {
            it.copy(
                phase = LobbyPhase.Open,
                room = room,
                qr = generateQrUseCase(room.joinUrl),
                connection = LobbyConnection.CONNECTING,
                // reconnecting to the same room keeps what was known about it
                roomPlayers = if (it.room == room) it.roomPlayers else null,
                error = null,
            )
        }
        connection = viewModelScope.launch {
            rooms.observeRoom(room).collect { event ->
                _state.update {
                    when (event) {
                        is RoomEvent.Players -> it.copy(
                            connection = LobbyConnection.CONNECTED,
                            roomPlayers = event.players,
                            // an error from the time without a connection is outdated
                            error = if (it.connection == LobbyConnection.CONNECTED) it.error else null,
                        )

                        RoomEvent.Offline -> it.copy(connection = LobbyConnection.OFFLINE)
                        is RoomEvent.Ended -> it.copy(phase = LobbyPhase.Ended(event.reason))
                    }
                }
            }
        }
    }

    /** After another device took the room over. */
    fun reconnect() {
        _state.value.room?.let(::open)
    }

    fun removeRoomPlayer(playerId: String) {
        val room = _state.value.room ?: return
        _state.update { it.copy(error = null) }
        viewModelScope.launch {
            try {
                // the seat is freed when the server sends the new list
                rooms.removePlayer(room, playerId)
            } catch (e: OnlineException) {
                _state.update { it.copy(error = errorText(e)) }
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
        val room = _state.value.room ?: return
        _state.update { it.copy(isClosing = true, error = null) }
        // otherwise the server's goodbye would look like a lost room
        connection?.cancel()
        viewModelScope.launch {
            try {
                rooms.closeRoom(room)
            } catch (e: OnlineException) {
                if (e.code != OnlineException.ROOM_NOT_FOUND && e.code != OnlineException.UNAUTHORIZED) {
                    open(room)
                    _state.update { it.copy(isClosing = false, error = errorText(e)) }
                    return@launch
                }
            }
            settings.saveRoom(null)
            games.updateGameState { game ->
                game.copy(isOnline = false, players = SeatSync.unlinkAll(game.players.orEmpty()))
            }
            onClosed()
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
        games.updateGameState { game: GameState -> game.copy(players = transform(game.players.orEmpty())) }
    }

    private fun errorText(e: OnlineException): Int = when (e.code) {
        null -> R.string.text_error_network
        OnlineException.RATE_LIMITED -> R.string.text_error_rate_limited
        OnlineException.UNSUPPORTED_PROTOCOL -> R.string.text_error_outdated
        OnlineException.ROOM_NOT_FOUND, OnlineException.UNAUTHORIZED -> R.string.text_lobby_gone_title
        else -> R.string.text_error_server
    }
}
