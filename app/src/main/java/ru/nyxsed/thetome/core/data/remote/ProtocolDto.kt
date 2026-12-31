package ru.nyxsed.thetome.core.data.remote

import kotlinx.serialization.Serializable
import ru.nyxsed.thetome.core.domain.models.online.RoleCard
import ru.nyxsed.thetome.core.domain.models.online.ScriptText

/*
 * Messages of the online protocol. The source of truth is docs/protocol.md
 * in the thetome-server repository.
 */
const val PROTOCOL_VERSION = 1

@Serializable
data class VersionedRequest(val protocolVersion: Int = PROTOCOL_VERSION)

@Serializable
data class CreateRoomResponse(val roomCode: String, val hostToken: String, val joinUrl: String)

@Serializable
data class HealthResponse(val status: String)

@Serializable
data class SeatingRequest(val playerIds: List<String>, val protocolVersion: Int = PROTOCOL_VERSION)

@Serializable
data class ScriptRequest(
    val locale: String,
    val name: String,
    val wikiUrl: String?,
    val roles: List<RoleCard>,
    val translations: Map<String, ScriptText>,
    val protocolVersion: Int = PROTOCOL_VERSION,
)

@Serializable
data class RoundRequest(
    val roundId: String,
    val locale: String,
    val assignments: List<RoleAssignmentDto>,
    val protocolVersion: Int = PROTOCOL_VERSION,
)

@Serializable
data class RoleAssignmentDto(val playerId: String, val role: RoleCard)

@Serializable
data class ErrorResponse(val error: ErrorBody)

@Serializable
data class ErrorBody(val code: String)

@Serializable
data class HelloMessage(
    val roomCode: String,
    val token: String,
    val type: String = "hello",
    val role: String = "host",
    val protocolVersion: Int = PROTOCOL_VERSION,
)

/** Any server message: enough to tell what it is. */
@Serializable
data class MessageHeader(val type: String, val protocolVersion: Int)

@Serializable
data class HostSnapshotDto(val players: List<HostPlayerDto>)

@Serializable
data class HostPlayerDto(
    val playerId: String,
    val name: String,
    val online: Boolean,
    val hasRole: Boolean = false,
    val seen: Boolean = false,
)
