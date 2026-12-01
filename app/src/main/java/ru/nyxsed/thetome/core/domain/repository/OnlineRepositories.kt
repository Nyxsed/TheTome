package ru.nyxsed.thetome.core.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.nyxsed.thetome.core.domain.models.online.OnlineRoom
import ru.nyxsed.thetome.core.domain.models.online.RoomEvent

/** The server of the online mode. Commands throw OnlineException when they fail. */
interface OnlineRoomRepository {
    suspend fun createRoom(serverUrl: String): OnlineRoom
    suspend fun removePlayer(room: OnlineRoom, playerId: String)
    suspend fun setSeating(room: OnlineRoom, playerIds: List<String>)
    suspend fun closeRoom(room: OnlineRoom)

    /** Connects as the host while collected, reconnecting after network failures. */
    fun observeRoom(room: OnlineRoom): Flow<RoomEvent>
}

/** What the online mode remembers between app launches. */
interface OnlineSettingsRepository {
    val serverUrl: Flow<String>
    val room: Flow<OnlineRoom?>
    suspend fun saveServerUrl(url: String)
    suspend fun saveRoom(room: OnlineRoom?)
}
