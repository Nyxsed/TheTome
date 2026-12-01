package ru.nyxsed.thetome.core.domain.models.online

import kotlinx.serialization.Serializable

/** The room this device hosts. [hostToken] is a secret: never log or show it. */
@Serializable
data class OnlineRoom(
    val serverUrl: String,
    val roomCode: String,
    val hostToken: String,
    val joinUrl: String,
) {
    override fun toString() = "OnlineRoom($roomCode on $serverUrl)"
}

/** A player as the server knows them. The list order is the seating on the server. */
data class LobbyPlayer(
    val id: String,
    val name: String,
    val online: Boolean,
    val hasRole: Boolean = false,
    val seen: Boolean = false,
)

sealed interface RoomEvent {
    /** The latest state of the room. Also means that the connection is alive. */
    data class Players(val players: List<LobbyPlayer>) : RoomEvent

    /** The connection is lost, it is being restored automatically. */
    data object Offline : RoomEvent

    /** No more reconnection attempts. */
    data class Ended(val reason: EndReason) : RoomEvent
}

enum class EndReason {
    /** The server doesn't have this room anymore or doesn't accept the token. */
    ROOM_GONE,

    /** Another device has connected as the host. */
    REPLACED,

    /** The app and the server speak different protocol versions. */
    OUTDATED,
}

/** A failed server command. [code] is the error code of the protocol, null if there was no answer. */
class OnlineException(val code: String?, cause: Throwable? = null) :
    Exception(code ?: "No answer from the server", cause) {

    companion object {
        const val ROOM_NOT_FOUND = "ROOM_NOT_FOUND"
        const val UNAUTHORIZED = "UNAUTHORIZED"
        const val RATE_LIMITED = "RATE_LIMITED"
        const val UNSUPPORTED_PROTOCOL = "UNSUPPORTED_PROTOCOL"
        const val PLAYERS_CHANGED = "PLAYERS_CHANGED"
        const val ROUND_FINISHED = "ROUND_FINISHED"
        const val INVALID_ROLE = "INVALID_ROLE"
        const val BAD_REQUEST = "BAD_REQUEST"
    }
}
