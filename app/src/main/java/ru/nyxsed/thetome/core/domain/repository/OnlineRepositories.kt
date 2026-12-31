package ru.nyxsed.thetome.core.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.nyxsed.thetome.core.domain.models.online.OnlineRoom
import ru.nyxsed.thetome.core.domain.models.online.PublishedRound
import ru.nyxsed.thetome.core.domain.models.online.RoomEvent
import ru.nyxsed.thetome.core.domain.models.online.RoundOutbox
import ru.nyxsed.thetome.core.domain.models.online.ScriptCard

/** The server of the online mode. Commands throw OnlineException when they fail. */
interface OnlineRoomRepository {
    suspend fun createRoom(serverUrl: String): OnlineRoom

    /** Checks that the server answers at [serverUrl]. Throws OnlineException otherwise. */
    suspend fun checkConnection(serverUrl: String)

    suspend fun removePlayer(room: OnlineRoom, playerId: String)
    suspend fun setSeating(room: OnlineRoom, playerIds: List<String>)
    suspend fun closeRoom(room: OnlineRoom)

    /** The scenario the players can read. Safe to repeat. */
    suspend fun putScript(room: OnlineRoom, script: ScriptCard)

    /** Sends a round, replacing the current one. Safe to repeat. */
    suspend fun putRound(room: OnlineRoom, round: PublishedRound)

    /** "New game": every player goes back to waiting. Safe to repeat. */
    suspend fun dropRound(room: OnlineRoom)

    /** Connects as the host while collected, reconnecting after network failures. */
    fun observeRoom(room: OnlineRoom): Flow<RoomEvent>
}

/** What the online mode remembers between app launches. */
interface OnlineSettingsRepository {
    val serverUrl: Flow<String>
    val room: Flow<OnlineRoom?>
    suspend fun saveServerUrl(url: String)
    suspend fun saveRoom(room: OnlineRoom?)

    val outbox: Flow<RoundOutbox>

    /** Changes the outbox atomically. */
    suspend fun updateOutbox(transform: (RoundOutbox) -> RoundOutbox)
}
