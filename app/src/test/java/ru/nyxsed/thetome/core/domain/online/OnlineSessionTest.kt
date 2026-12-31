package ru.nyxsed.thetome.core.domain.online

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.Scenery
import ru.nyxsed.thetome.core.domain.models.online.EndReason
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer
import ru.nyxsed.thetome.core.domain.models.online.OnlineException
import ru.nyxsed.thetome.core.domain.models.online.OnlineRoom
import ru.nyxsed.thetome.core.domain.models.online.PublishedRound
import ru.nyxsed.thetome.core.domain.models.online.RoleCard
import ru.nyxsed.thetome.core.domain.models.online.RoomEvent
import ru.nyxsed.thetome.core.domain.models.online.RoundOutbox
import ru.nyxsed.thetome.core.domain.models.online.ScriptCard
import ru.nyxsed.thetome.core.domain.repository.GameStateRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineRoomRepository
import ru.nyxsed.thetome.core.domain.repository.OnlineSettingsRepository
import ru.nyxsed.thetome.core.domain.repository.RoleCardFactory
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

private class FakeGames(game: GameState) : GameStateRepository {
    val game = MutableStateFlow<GameState?>(game)
    override suspend fun saveGameState(gameState: GameState, isUndo: Boolean) {
        game.value = gameState
    }

    override suspend fun loadGameState(): Flow<GameState?> = game
    override suspend fun updateGameState(isUndo: Boolean, transform: (GameState) -> GameState) {
        game.update { it?.let(transform) }
    }
}

private class FakeSettings(room: OnlineRoom?) : OnlineSettingsRepository {
    override val serverUrl = MutableStateFlow("http://server")
    override val room = MutableStateFlow(room)
    override val outbox = MutableStateFlow(RoundOutbox())
    override suspend fun saveServerUrl(url: String) {
        serverUrl.value = url
    }

    override suspend fun saveRoom(room: OnlineRoom?) {
        this.room.value = room
    }

    override suspend fun updateOutbox(transform: (RoundOutbox) -> RoundOutbox) {
        outbox.update(transform)
    }
}

private object FakeCards : RoleCardFactory {
    override val locale = "en"
    override fun card(role: Role) = error("not used by the session")
    override fun script(scenery: Scenery) = ScriptCard(locale, "script-${scenery.sceneryNameRes}", null, emptyList())
}

/** A server that records commands. [failures] are thrown by the next commands, one each. */
private class FakeServer : OnlineRoomRepository {
    val log = CopyOnWriteArrayList<String>()
    val rounds = CopyOnWriteArrayList<PublishedRound>()
    val failures = CopyOnWriteArrayList<String>()
    val connections = AtomicInteger()
    private val events = MutableSharedFlow<RoomEvent>(replay = 1)

    suspend fun emit(event: RoomEvent) = events.emit(event)

    private fun command(name: String) {
        log += name
        if (failures.isNotEmpty()) {
            val code = failures.removeAt(0)
            throw OnlineException(code.takeIf { it != "network" })
        }
    }

    override suspend fun createRoom(serverUrl: String): OnlineRoom {
        command("create")
        return OnlineRoom(serverUrl, "NEW22", "h_new", "$serverUrl/r/NEW22")
    }

    override suspend fun checkConnection(serverUrl: String) = command("check")

    override suspend fun removePlayer(room: OnlineRoom, playerId: String) = command("remove $playerId")
    override suspend fun setSeating(room: OnlineRoom, playerIds: List<String>) = command("seating $playerIds")
    override suspend fun closeRoom(room: OnlineRoom) = command("close")
    override suspend fun putScript(room: OnlineRoom, script: ScriptCard) = command("script ${script.name}")

    override suspend fun putRound(room: OnlineRoom, round: PublishedRound) {
        command("put")
        rounds += round
    }

    override suspend fun dropRound(room: OnlineRoom) = command("drop")
    override fun observeRoom(room: OnlineRoom): Flow<RoomEvent> =
        events.onSubscription { connections.incrementAndGet() }
}

class OnlineSessionTest {

    private val room = OnlineRoom("http://server", "K7MPQ", "h_secret", "http://server/r/K7MPQ")
    private val games = FakeGames(
        GameState(isOnline = true, players = List(3) { Player(id = it, name = null, role = null) })
    )
    private val settings = FakeSettings(room)
    private val server = FakeServer()
    private val ids = AtomicInteger()
    private val scope = CoroutineScope(Job() + Dispatchers.Default)
    private lateinit var session: OnlineSession

    private val chef = RoleCard("icon_chef", "Chef", "…", "townsfolk")
    private val imp = RoleCard("icon_imp", "Imp", "…", "demon")

    @Before
    fun start() {
        session = OnlineSession(games, server, settings, FakeCards, scope, retryDelayMillis = 20) { "round-${ids.incrementAndGet()}" }
    }

    @After
    fun stop() {
        scope.cancel()
    }

    private fun run(block: suspend () -> Unit) = runBlocking { withTimeout(10_000) { block() } }

    private suspend fun until(condition: () -> Boolean) {
        while (!condition()) delay(5)
    }

    private suspend fun settle() = delay(150)

    private suspend fun connect(vararg ids: String) {
        server.emit(RoomEvent.Players(ids.map { LobbyPlayer(it, it, online = true) }))
        until { session.state.value.players?.map { it.id } == ids.toList() }
        until { games.game.value!!.players!!.mapNotNull { it.remotePlayerId }.toSet() == ids.toSet() }
    }

    private suspend fun goOffline() {
        server.emit(RoomEvent.Offline)
        until { session.state.value.connection == ConnectionState.OFFLINE }
    }

    private fun commands() = server.log.filterNot { it.startsWith("seating") }

    private suspend fun delivered() = settings.outbox.first { it.round?.isDelivered == true }

    @Test
    fun `the scenario is sent when it changes and after a reconnection`() = run {
        connect("a")
        games.updateGameState { it.copy(scenery = Scenery(sceneryNameRes = 1, roles = emptyList())) }
        until { commands() == listOf("script script-1") }

        games.updateGameState { it.copy(scenery = Scenery(sceneryNameRes = 2, roles = emptyList())) }
        until { commands().size == 2 }
        goOffline()
        connect("a")

        until { commands().size == 3 }
        assertEquals(listOf("script script-1", "script script-2", "script script-2"), commands())
    }

    @Test
    fun `a failed scenario is sent again`() = run {
        connect("a")
        server.failures += "network"

        games.updateGameState { it.copy(scenery = Scenery(sceneryNameRes = 1, roles = emptyList())) }

        until { commands().size == 2 }
        settle()
        assertEquals(listOf("script script-1", "script script-1"), commands())
    }

    @Test
    fun `players take seats without any screen`() = run {
        connect("a", "b")

        assertEquals(listOf("a", "b", null), games.game.value!!.players!!.map { it.remotePlayerId })
    }

    @Test
    fun `published roles are sent and marked as delivered`() = run {
        connect("a", "b")

        session.publish(mapOf("a" to chef, "b" to imp), "ru")

        delivered()
        assertEquals(listOf("put"), commands())
        assertEquals("round-1", server.rounds.single().roundId)
        assertEquals("ru", server.rounds.single().locale)
    }

    @Test
    fun `without a connection the roles wait and go out once it is back`() = run {
        connect("a")
        goOffline()

        session.publish(mapOf("a" to chef), "ru")
        settle()
        assertEquals(emptyList<String>(), commands())
        assertTrue(settings.outbox.value.isPending)

        connect("a")

        delivered()
        assertEquals(listOf("put"), commands())
    }

    @Test
    fun `a failed request is repeated with the same round`() = run {
        connect("a")
        server.failures += listOf("network", "RATE_LIMITED")

        session.publish(mapOf("a" to chef), "ru")

        delivered()
        assertEquals(listOf("put", "put", "put"), commands())
        assertEquals("round-1", server.rounds.single().roundId)
    }

    @Test
    fun `an update keeps the round and an unchanged one sends nothing`() = run {
        connect("a")
        session.publish(mapOf("a" to chef), "ru")
        delivered()

        session.publish(mapOf("a" to chef), "ru")
        settle()
        assertEquals(listOf("put"), commands())

        session.publish(mapOf("a" to imp), "ru")

        until { server.rounds.size == 2 }
        assertEquals(listOf("round-1", "round-1"), server.rounds.map { it.roundId })
    }

    @Test
    fun `new game reaches the server later if there is no connection`() = run {
        connect("a")
        session.publish(mapOf("a" to chef), "ru")
        delivered()
        goOffline()

        session.endRound()
        settle()
        assertTrue(settings.outbox.value.isDropPending)
        connect("a")

        settings.outbox.first { !it.isPending }
        assertEquals(listOf("put", "drop"), commands())
        assertNull(settings.outbox.value.round)
    }

    @Test
    fun `roles sent after a new game replace the pending drop and get a new round id`() = run {
        connect("a")
        session.publish(mapOf("a" to chef), "ru")
        delivered()
        goOffline()
        session.endRound()

        session.publish(mapOf("a" to imp), "ru")
        connect("a")

        delivered()
        assertEquals(listOf("put", "put"), commands())
        assertEquals(listOf("round-1", "round-2"), server.rounds.map { it.roundId })
    }

    @Test
    fun `new game without sent roles does nothing`() = run {
        connect("a")

        session.endRound()
        settle()

        assertEquals(emptyList<String>(), commands())
    }

    @Test
    fun `a player who has left is dropped from the queued round`() = run {
        connect("a", "b")
        goOffline()
        session.publish(mapOf("a" to chef, "b" to imp), "ru")

        connect("a")

        delivered()
        assertEquals(setOf("a"), server.rounds.single().cards.keys)
    }

    @Test
    fun `a finished round id is replaced and sent again`() = run {
        connect("a")
        server.failures += "ROUND_FINISHED"

        session.publish(mapOf("a" to chef), "ru")

        delivered()
        assertEquals("round-2", server.rounds.single().roundId)
    }

    @Test
    fun `refused content is not repeated`() = run {
        connect("a")
        server.failures += "INVALID_ROLE"

        session.publish(mapOf("a" to chef), "ru")

        settings.outbox.first { it.round?.failure == "INVALID_ROLE" }
        settle()
        assertEquals(listOf("put"), commands())

        // pressing "send" again tries once more
        session.publish(mapOf("a" to chef), "ru")
        delivered()
    }

    @Test
    fun `a round made for another room is never sent`() = run {
        settings.outbox.value = RoundOutbox(PublishedRound("OLD22", "round-0", "ru", mapOf("a" to chef)))

        connect("a")
        settle()

        assertEquals(emptyList<String>(), commands())
    }

    @Test
    fun `a new room forgets the old round and frees the links`() = run {
        connect("a")
        session.publish(mapOf("a" to chef), "ru")
        delivered()

        session.createRoom("http://server")

        assertEquals("NEW22", settings.room.value?.roomCode)
        assertEquals(RoundOutbox(), settings.outbox.value)
    }

    @Test
    fun `closing the room makes the game offline and keeps names`() = run {
        connect("a")
        session.publish(mapOf("a" to chef), "ru")
        delivered()

        session.closeRoom()

        assertNull(settings.room.value)
        assertEquals(RoundOutbox(), settings.outbox.value)
        val game = games.game.value!!
        assertEquals(false, game.isOnline)
        assertEquals("a", game.players!!.first().name)
        assertTrue(game.players!!.all { it.remotePlayerId == null })
        until { session.state.value.connection == ConnectionState.IDLE }
    }

    @Test
    fun `a room that can't be closed stays and reconnects`() = run {
        connect("a")
        server.failures += "network"

        val error = runCatching { session.closeRoom() }.exceptionOrNull()

        assertTrue(error is OnlineException)
        assertEquals(room, settings.room.value)
        assertEquals(true, games.game.value!!.isOnline)
        until { server.connections.get() >= 2 }
    }

    @Test
    fun `an offline game doesn't connect`() = run {
        connect("a")

        games.updateGameState { it.copy(isOnline = false) }

        until { session.state.value.connection == ConnectionState.IDLE }
    }

    @Test
    fun `a room of an old server is forgotten and not connected`() = run {
        connect("a")
        session.publish(mapOf("a" to chef), "ru")
        delivered()
        val connectionsBefore = server.connections.get()

        settings.saveServerUrl("http://other")

        settings.room.first { it == null }
        until { session.state.value.room == null }
        until { session.state.value.connection == ConnectionState.IDLE }
        assertEquals(RoundOutbox(), settings.outbox.value)
        assertTrue(games.game.value!!.players!!.all { it.remotePlayerId == null })
        settle()
        assertEquals(connectionsBefore, server.connections.get())
    }

    @Test
    fun `a replaced host connects again only when asked`() = run {
        connect("a")
        server.emit(RoomEvent.Ended(EndReason.REPLACED))
        until { session.state.value.ended == EndReason.REPLACED }
        val before = server.connections.get()

        session.reconnect()

        until { server.connections.get() > before }
    }
}
