package ru.nyxsed.thetome.core.data.remote

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import ru.nyxsed.thetome.core.domain.models.online.EndReason
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer
import ru.nyxsed.thetome.core.domain.models.online.OnlineException
import ru.nyxsed.thetome.core.domain.models.online.OnlineRoom
import ru.nyxsed.thetome.core.domain.models.online.PublishedRound
import ru.nyxsed.thetome.core.domain.models.online.RoomEvent
import ru.nyxsed.thetome.core.domain.models.online.ScriptCard
import ru.nyxsed.thetome.core.domain.repository.OnlineRoomRepository
import java.io.IOException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** REST commands and the host WebSocket. Nothing here is logged: messages carry the host token. */
class OkHttpOnlineRoomRepository(
    private val client: OkHttpClient,
    private val retryDelaysMillis: List<Long> = listOf(1_000, 2_000, 4_000, 8_000, 15_000),
    private val rateLimitDelayMillis: Long = 60_000,
) : OnlineRoomRepository {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    override suspend fun createRoom(serverUrl: String): OnlineRoom {
        val body = json.encodeToString(VersionedRequest())
        val answer = execute(request(serverUrl, "").post(body.toJsonBody()))
        val created = decode<CreateRoomResponse>(answer)
        return OnlineRoom(serverUrl, created.roomCode, created.hostToken, created.joinUrl)
    }

    override suspend fun checkConnection(serverUrl: String) {
        val url = "$serverUrl/health".toHttpUrlOrNull() ?: throw OnlineException(null)
        val health = decode<HealthResponse>(execute(Request.Builder().url(url).get()))
        if (health.status != "ok") throw OnlineException(null)
    }

    override suspend fun removePlayer(room: OnlineRoom, playerId: String) {
        execute(hostRequest(room, "/players/$playerId").delete())
    }

    override suspend fun setSeating(room: OnlineRoom, playerIds: List<String>) {
        val body = json.encodeToString(SeatingRequest(playerIds))
        execute(hostRequest(room, "/seating").put(body.toJsonBody()))
    }

    override suspend fun closeRoom(room: OnlineRoom) {
        execute(hostRequest(room, "").delete())
    }

    override suspend fun putScript(room: OnlineRoom, script: ScriptCard) {
        val body = json.encodeToString(ScriptRequest(script.locale, script.name, script.wikiUrl, script.roles, script.translations))
        execute(hostRequest(room, "/script").put(body.toJsonBody()))
    }

    override suspend fun putRound(room: OnlineRoom, round: PublishedRound) {
        val assignments = round.cards.map { (playerId, card) -> RoleAssignmentDto(playerId, card) }
        val body = json.encodeToString(RoundRequest(round.roundId, round.locale, assignments))
        execute(hostRequest(room, "/round").put(body.toJsonBody()))
    }

    override suspend fun dropRound(room: OnlineRoom) {
        execute(hostRequest(room, "/round").delete())
    }

    private fun request(serverUrl: String, path: String): Request.Builder {
        val url = "$serverUrl/api/v1/rooms$path".toHttpUrlOrNull() ?: throw OnlineException(null)
        return Request.Builder().url(url)
    }

    private fun hostRequest(room: OnlineRoom, path: String) =
        request(room.serverUrl, "/${room.roomCode}$path")
            .header("Authorization", "Bearer ${room.hostToken}")

    private fun String.toJsonBody() = toRequestBody("application/json; charset=utf-8".toMediaType())

    private inline fun <reified T> decode(text: String): T =
        try {
            json.decodeFromString<T>(text)
        } catch (e: SerializationException) {
            // something else answers at this address
            throw OnlineException(null, e)
        } catch (e: IllegalArgumentException) {
            throw OnlineException(null, e)
        }

    /** Returns the body of a successful answer. */
    private suspend fun execute(request: Request.Builder): String =
        suspendCancellableCoroutine { continuation ->
            val call = client.newCall(request.build())
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    continuation.resumeWithException(OnlineException(null, e))
                }

                override fun onResponse(call: Call, response: Response) {
                    val result = runCatching {
                        response.use {
                            val text = it.body?.string().orEmpty()
                            if (!it.isSuccessful) {
                                val code = runCatching { json.decodeFromString<ErrorResponse>(text).error.code }
                                throw OnlineException(code.getOrNull())
                            }
                            text
                        }
                    }
                    result.fold(
                        onSuccess = { continuation.resume(it) },
                        onFailure = {
                            continuation.resumeWithException(it as? OnlineException ?: OnlineException(null, it))
                        },
                    )
                }
            })
        }

    // ---- WebSocket ----

    private sealed interface SocketEvent {
        data class Snapshot(val players: List<LobbyPlayer>) : SocketEvent

        /** [code] is null when the connection broke without a close frame. */
        data class Closed(val code: Int?) : SocketEvent
    }

    override fun observeRoom(room: OnlineRoom): Flow<RoomEvent> = flow {
        var attempt = 0
        while (true) {
            var closeCode: Int? = null
            connectOnce(room).collect { event ->
                when (event) {
                    is SocketEvent.Snapshot -> {
                        attempt = 0
                        emit(RoomEvent.Players(event.players))
                    }

                    is SocketEvent.Closed -> closeCode = event.code
                }
            }
            val ended = endReason(closeCode)
            if (ended != null) {
                emit(RoomEvent.Ended(ended))
                return@flow
            }
            emit(RoomEvent.Offline)
            if (closeCode == CLOSE_RATE_LIMITED) {
                delay(rateLimitDelayMillis)
            } else {
                delay(retryDelaysMillis[attempt.coerceAtMost(retryDelaysMillis.lastIndex)])
                attempt++
            }
        }
    }

    private fun endReason(closeCode: Int?): EndReason? = when (closeCode) {
        CLOSE_UNAUTHORIZED, CLOSE_ROOM_NOT_FOUND, CLOSE_ROOM_CLOSED -> EndReason.ROOM_GONE
        CLOSE_REPLACED -> EndReason.REPLACED
        CLOSE_UNSUPPORTED_PROTOCOL -> EndReason.OUTDATED
        else -> null
    }

    /** One connection from hello to its end. The flow completes after [SocketEvent.Closed]. */
    private fun connectOnce(room: OnlineRoom): Flow<SocketEvent> = callbackFlow {
        fun finish(code: Int?) {
            trySend(SocketEvent.Closed(code))
            close()
        }

        val url = "${room.serverUrl}/ws".toHttpUrlOrNull()
        if (url == null) {
            finish(null)
            awaitClose()
            return@callbackFlow
        }

        // OkHttp takes an http(s) address and upgrades it to a WebSocket
        val socket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(json.encodeToString(HelloMessage(room.roomCode, room.hostToken)))
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val header = json.decodeFromString<MessageHeader>(text)
                    if (header.protocolVersion != PROTOCOL_VERSION) {
                        finish(CLOSE_UNSUPPORTED_PROTOCOL)
                    } else if (header.type == "host.snapshot") {
                        val snapshot = json.decodeFromString<HostSnapshotDto>(text)
                        trySend(SocketEvent.Snapshot(snapshot.players.map {
                            LobbyPlayer(it.playerId, it.name, it.online, it.hasRole, it.seen)
                        }))
                    }
                    // room.closed and error are followed by a close code
                } catch (e: SerializationException) {
                    // not our message
                } catch (e: IllegalArgumentException) {
                    // not our message
                }
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(CLOSE_NORMAL, null)
                finish(code)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                finish(null)
            }
        })

        awaitClose {
            if (!socket.close(CLOSE_NORMAL, null)) socket.cancel()
        }
    }.buffer(Channel.UNLIMITED)

    private companion object {
        const val CLOSE_NORMAL = 1000
        const val CLOSE_UNAUTHORIZED = 4001
        const val CLOSE_UNSUPPORTED_PROTOCOL = 4002
        const val CLOSE_ROOM_NOT_FOUND = 4004
        const val CLOSE_REPLACED = 4008
        const val CLOSE_ROOM_CLOSED = 4010
        const val CLOSE_RATE_LIMITED = 4029
    }
}
