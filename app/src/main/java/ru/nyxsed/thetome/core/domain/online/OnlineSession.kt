package ru.nyxsed.thetome.core.domain.online

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.online.EndReason
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer
import ru.nyxsed.thetome.core.domain.models.online.OnlineException
import ru.nyxsed.thetome.core.domain.models.online.OnlineRoom
import ru.nyxsed.thetome.core.domain.models.online.PublishedRound
import ru.nyxsed.thetome.core.domain.models.online.RoleCard
import ru.nyxsed.thetome.core.domain.models.online.RoomEvent
import ru.nyxsed.thetome.core.domain.models.online.RoundOutbox
import ru.nyxsed.thetome.core.domain.repository.GameStateRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineRoomRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineSettingsRepository
import ru.nyxsed.thetome.core.domain.repository.RoleCardFactory
import java.util.UUID

enum class ConnectionState {
    /** No online game or no room. */
    IDLE,
    CONNECTING,
    CONNECTED,
    OFFLINE,
}

data class SessionState(
    val room: OnlineRoom? = null,
    val connection: ConnectionState = ConnectionState.IDLE,
    /** The latest list from the server, null until the first one arrives. */
    val players: List<LobbyPlayer>? = null,
    /** Set when the connection can't be restored without the host's decision. */
    val ended: EndReason? = null,
    val outbox: RoundOutbox = RoundOutbox(),
)

/**
 * The online side of the current game, one for the whole app: a single host connection, seats
 * that follow the room, the scenario for the players, and delivery of what the host has sent once the network allows it.
 * It works whatever screen is open.
 */
class OnlineSession(
    private val games: GameStateRepository,
    private val rooms: OnlineRoomRepository,
    private val settings: OnlineSettingsRepository,
    private val cards: RoleCardFactory,
    private val scope: CoroutineScope,
    private val retryDelayMillis: Long = 5_000,
    private val newRoundId: () -> String = { UUID.randomUUID().toString() },
) {
    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = _state.asStateFlow()

    /** Changing it restarts the connection. */
    private val attempt = MutableStateFlow(0)

    /** True while the room is being closed, so its goodbye isn't taken for a lost room. */
    private val closing = MutableStateFlow(false)

    /** Wakes up the delivery after a failed try. */
    private val retry = MutableStateFlow(0)
    private var retryJob: Job? = null

    private val delivering = Mutex()
    private val roomChanges = Mutex()

    init {
        scope.launch { runConnection() }
        scope.launch { keepSeatsInSync() }
        scope.launch { keepScriptSent() }
        scope.launch { settings.outbox.collect { outbox -> _state.update { it.copy(outbox = outbox) } } }
        scope.launch { runDelivery() }
        scope.launch { abandonRoomOnAnotherServer() }
    }

    private suspend fun runConnection() {
        val isOnlineGame = games.loadGameState().map { it?.isOnline == true }.distinctUntilChanged()
        combine(settings.room, settings.serverUrl, isOnlineGame, closing, attempt) { room, serverUrl, online, isClosing, number ->
            // a room made on another server is of no use here
            val current = room?.takeIf { it.serverUrl == serverUrl }
            Triple(current.takeIf { online && !isClosing }, current, number)
        }
            .distinctUntilChanged()
            .collectLatest { (target, room, _) ->
                _state.update {
                    val same = it.room == room
                    it.copy(
                        room = room,
                        connection = if (target == null) ConnectionState.IDLE else ConnectionState.CONNECTING,
                        // reconnecting to the same room keeps what was known about it
                        players = if (same) it.players else null,
                        ended = null,
                    )
                }
                if (target == null) return@collectLatest
                rooms.observeRoom(target).collect { event ->
                    _state.update {
                        when (event) {
                            is RoomEvent.Players ->
                                it.copy(connection = ConnectionState.CONNECTED, players = event.players)

                            RoomEvent.Offline -> it.copy(connection = ConnectionState.OFFLINE)
                            is RoomEvent.Ended ->
                                it.copy(connection = ConnectionState.OFFLINE, ended = event.reason)
                        }
                    }
                }
            }
    }

    /** Seats follow the room, and the server learns the seating from the app. */
    private suspend fun keepSeatsInSync() {
        val seats = games.loadGameState().filterNotNull().map { it.players.orEmpty() }
        combine(seats, state) { current, session ->
            // a stale list must not move anybody, so only a live connection counts
            val live = session.connection == ConnectionState.CONNECTED
            val room = session.room
            val players = session.players
            if (live && room != null && players != null) Triple(current, room, players) else null
        }
            .distinctUntilChanged()
            .filterNotNull()
            .collect { (current, room, players) ->
                if (SeatSync.link(current, players) != current) {
                    // the stored game changes and this runs again with the new seats
                    updateSeats { SeatSync.link(it, players) }
                    return@collect
                }
                val order = SeatSync.serverOrder(current, players)
                if (order != players.map { it.id }) {
                    try {
                        rooms.setSeating(room, order)
                    } catch (e: OnlineException) {
                        // the next change of seats or players sends it again
                    }
                }
            }
    }

    private suspend fun updateSeats(transform: (List<Player>) -> List<Player>) {
        games.updateGameState { it.copy(players = transform(it.players.orEmpty())) }
    }

    // ---- script ----

    /** Sends the scenario on every connection and when it changes. */
    private suspend fun keepScriptSent() {
        val sceneries = games.loadGameState().map { it?.scenery }.distinctUntilChanged()
        combine(sceneries, state) { scenery, session ->
            val room = session.room.takeIf { session.connection == ConnectionState.CONNECTED }
            if (room != null && scenery != null) room to scenery else null
        }
            .distinctUntilChanged()
            .collectLatest { target ->
                val (room, scenery) = target ?: return@collectLatest
                val script = cards.script(scenery)
                while (true) {
                    try {
                        rooms.putScript(room, script)
                        break
                    } catch (e: OnlineException) {
                        if (e.code in REFUSALS) break
                        delay(retryDelayMillis)
                    }
                }
            }
    }

    // ---- delivery ----

    private suspend fun runDelivery() {
        combine(state, retry) { session, number ->
            val live = session.connection == ConnectionState.CONNECTED && session.outbox.isPending
            if (live) Triple(session.outbox, session.players?.map { it.id }?.toSet(), number) else null
        }
            .distinctUntilChanged()
            .collect { if (it != null) deliver() }
    }

    private suspend fun deliver() = delivering.withLock {
        val room = state.value.room ?: return@withLock
        val present = state.value.players?.mapTo(mutableSetOf()) { it.id } ?: return@withLock
        // the stored value, the one in the state may be a step behind
        val outbox = settings.outbox.first()
        try {
            if (outbox.isDropPending) {
                rooms.dropRound(room)
                settings.updateOutbox { it.copy(isDropPending = false) }
            }
            val round = outbox.round?.takeIf { !it.isDelivered && it.failure == null && it.roomCode == room.roomCode }
                ?: return@withLock
            // the server refuses the whole round if it mentions somebody who has left
            val sent = round.copy(cards = round.cards.filterKeys { it in present })
            rooms.putRound(room, sent)
            // the host may have pressed "send" again in the meantime
            replaceRound(round, sent.copy(isDelivered = true))
        } catch (e: OnlineException) {
            onDeliveryFailed(e, outbox)
        }
    }

    private suspend fun onDeliveryFailed(e: OnlineException, outbox: RoundOutbox) {
        val round = outbox.round
        when (e.code) {
            // the server already has a newer game under this id, so this is a new round
            OnlineException.ROUND_FINISHED ->
                if (round != null) replaceRound(round, round.copy(roundId = newRoundId()))

            // sending the same content again can't help
            in REFUSALS ->
                if (round != null) replaceRound(round, round.copy(failure = e.code))

            // no network, a limit, a player who has just left: try again later
            else -> {
                retryJob?.cancel()
                retryJob = scope.launch {
                    delay(retryDelayMillis)
                    retry.update { it + 1 }
                }
            }
        }
    }

    private suspend fun replaceRound(expected: PublishedRound, replacement: PublishedRound) {
        settings.updateOutbox { if (it.round == expected) it.copy(round = replacement) else it }
    }

    // ---- commands of the host ----

    /** Makes a new room. Players of the old one have to scan the new code. */
    suspend fun createRoom(serverUrl: String) = roomChanges.withLock {
        val oldRoom = settings.room.first()
        val room = rooms.createRoom(serverUrl)
        // ids of an earlier room mean nothing in this one
        updateSeats(SeatSync::unlinkAll)
        settings.updateOutbox { RoundOutbox() }
        settings.saveRoom(room)
        // Closing the old room is best effort: the new one must not wait for an unreachable server.
        if (oldRoom != null && oldRoom != room) {
            scope.launch { runCatching { rooms.closeRoom(oldRoom) } }
        }
    }

    /** After another device took the room over. */
    fun reconnect() {
        attempt.update { it + 1 }
    }

    /** Forgets a room of a server the app no longer uses. */
    private suspend fun abandonRoomOnAnotherServer() {
        combine(settings.room, settings.serverUrl) { room, serverUrl -> room to serverUrl }
            .collect { (room, serverUrl) ->
                if (room == null || room.serverUrl == serverUrl) return@collect
                roomChanges.withLock {
                    // the room may have been replaced while this waited
                    if (settings.room.first() != room) return@withLock
                    if (settings.serverUrl.first() == room.serverUrl) return@withLock
                    settings.saveRoom(null)
                    settings.updateOutbox { RoundOutbox() }
                    updateSeats(SeatSync::unlinkAll)
                    // Closing the old room is best effort: it may be unreachable now.
                    scope.launch { runCatching { rooms.closeRoom(room) } }
                }
            }
    }

    suspend fun removePlayer(playerId: String) {
        val room = state.value.room ?: return
        rooms.removePlayer(room, playerId)
    }

    /**
     * Queues the roles for the players. The first send of a game starts a new round,
     * later ones update it, so untouched players notice nothing.
     */
    suspend fun publish(cards: Map<String, RoleCard>, locale: String) {
        val room = settings.room.first() ?: return
        settings.updateOutbox { outbox ->
            val previous = outbox.round?.takeIf { it.roomCode == room.roomCode }
            val unchanged = previous != null && previous.cards == cards && previous.locale == locale &&
                previous.failure == null
            val round = if (unchanged) {
                previous
            } else {
                PublishedRound(room.roomCode, previous?.roundId ?: newRoundId(), locale, cards)
            }
            // a new round replaces whatever the server has, a pending "new game" is not needed
            RoundOutbox(round = round)
        }
    }

    /** "New game": the players go back to waiting. Does nothing if no roles were sent. */
    suspend fun endRound() {
        settings.updateOutbox {
            if (it.round == null) it else RoundOutbox(isDropPending = true)
        }
    }

    /** Throws if the server can't be told, then the room stays. */
    suspend fun closeRoom() = roomChanges.withLock {
        val room = settings.room.first() ?: return@withLock
        closing.value = true
        try {
            // wait until the socket is really gone, only then ask the server
            state.first { it.connection == ConnectionState.IDLE }
            try {
                rooms.closeRoom(room)
            } catch (e: OnlineException) {
                val alreadyGone =
                    e.code == OnlineException.ROOM_NOT_FOUND || e.code == OnlineException.UNAUTHORIZED
                if (!alreadyGone) throw e
            }
            settings.saveRoom(null)
            settings.updateOutbox { RoundOutbox() }
            games.updateGameState { it.copy(isOnline = false, players = SeatSync.unlinkAll(it.players.orEmpty())) }
        } finally {
            closing.value = false
        }
    }

    private companion object {
        /** Error codes that mean the content will never be accepted. */
        val REFUSALS = setOf(
            OnlineException.INVALID_ROLE,
            OnlineException.BAD_REQUEST,
            OnlineException.UNSUPPORTED_PROTOCOL,
        )
    }
}
