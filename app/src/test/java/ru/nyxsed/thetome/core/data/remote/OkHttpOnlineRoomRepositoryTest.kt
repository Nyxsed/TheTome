package ru.nyxsed.thetome.core.data.remote

import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import ru.nyxsed.thetome.core.domain.models.online.EndReason
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer
import ru.nyxsed.thetome.core.domain.models.online.OnlineException
import ru.nyxsed.thetome.core.domain.models.online.OnlineRoom
import ru.nyxsed.thetome.core.domain.models.online.PublishedRound
import ru.nyxsed.thetome.core.domain.models.online.RoleCard
import ru.nyxsed.thetome.core.domain.models.online.RoleText
import ru.nyxsed.thetome.core.domain.models.online.RoomEvent
import ru.nyxsed.thetome.core.domain.models.online.ScriptCard
import ru.nyxsed.thetome.core.domain.models.online.ScriptText
import java.util.concurrent.CopyOnWriteArrayList

class OkHttpOnlineRoomRepositoryTest {

    private val server = MockWebServer()
    private val repository = OkHttpOnlineRoomRepository(
        OkHttpClient(),
        retryDelaysMillis = listOf(10L),
        rateLimitDelayMillis = 10,
    )
    private val received = CopyOnWriteArrayList<String>()

    private lateinit var url: String
    private lateinit var room: OnlineRoom

    @Before
    fun start() {
        server.start()
        url = server.url("/").toString().trimEnd('/')
        room = OnlineRoom(url, "K7MPQ", "h_secret", "$url/r/K7MPQ")
    }

    @After
    fun stop() {
        server.shutdown()
    }

    private fun run(block: suspend () -> Unit) = runBlocking { withTimeout(10_000) { block() } }

    private fun answer(code: Int, body: String = "") =
        server.enqueue(MockResponse().setResponseCode(code).setBody(body))

    /** A host socket that answers hello with [messages] and then closes with [closeCode]. */
    private fun socket(vararg messages: String, closeCode: Int) {
        server.enqueue(MockResponse().withWebSocketUpgrade(object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                received += text
                messages.forEach { webSocket.send(it) }
                webSocket.close(closeCode, null)
            }

            override fun onOpen(webSocket: WebSocket, response: Response) = Unit
        }))
    }

    private fun snapshot(vararg names: String) = names.joinToString(
        prefix = """{"type":"host.snapshot","protocolVersion":1,"roomCode":"K7MPQ","round":null,"players":[""",
        postfix = "]}",
    ) { """{"playerId":"p_$it","name":"$it","online":true,"hasRole":false,"seen":false}""" }

    @Test
    fun `creating a room sends the version and returns the room`() = run {
        answer(201, """{"protocolVersion":1,"roomCode":"K7MPQ","hostToken":"h_secret","joinUrl":"$url/r/K7MPQ"}""")

        assertEquals(room, repository.createRoom(url))

        val request = server.takeRequest()
        assertEquals("POST /api/v1/rooms HTTP/1.1", request.requestLine)
        assertEquals("""{"protocolVersion":1}""", request.body.readUtf8())
    }

    @Test
    fun `checking the connection reads health and accepts only ok`() = run {
        answer(200, """{"status":"ok"}""")

        repository.checkConnection(url)

        assertEquals("GET /health HTTP/1.1", server.takeRequest().requestLine)

        answer(200, """{"status":"down"}""")
        val bad = runCatching { repository.checkConnection(url) }.exceptionOrNull()
        assertTrue(bad is OnlineException)
        assertEquals(null, (bad as OnlineException).code)
    }

    @Test
    fun `host commands carry the token in a header only`() = run {
        repeat(3) { answer(204) }

        repository.removePlayer(room, "p_1")
        repository.setSeating(room, listOf("p_2", "p_3"))
        repository.closeRoom(room)

        val requests = List(3) { server.takeRequest() }
        assertEquals(
            listOf(
                "DELETE /api/v1/rooms/K7MPQ/players/p_1 HTTP/1.1",
                "PUT /api/v1/rooms/K7MPQ/seating HTTP/1.1",
                "DELETE /api/v1/rooms/K7MPQ HTTP/1.1",
            ),
            requests.map { it.requestLine },
        )
        requests.forEach { assertEquals("Bearer h_secret", it.getHeader("Authorization")) }
        assertEquals("""{"playerIds":["p_2","p_3"],"protocolVersion":1}""", requests[1].body.readUtf8())
    }

    @Test
    fun `a round is sent in the protocol shape and can be dropped`() = run {
        answer(200, """{"protocolVersion":1,"roundId":"id","number":1,"revision":1}""")
        answer(204)
        val card = RoleCard("icon_chef", "Повар", "Способность", "townsfolk", translations = mapOf("en" to RoleText("Chef", "Ability")))

        repository.putRound(room, PublishedRound("K7MPQ", "id", "ru", mapOf("p_1" to card)))
        repository.dropRound(room)

        val put = server.takeRequest()
        assertEquals("PUT /api/v1/rooms/K7MPQ/round HTTP/1.1", put.requestLine)
        assertEquals(
            """{"roundId":"id","locale":"ru","assignments":[{"playerId":"p_1","role":{"key":"icon_chef",""" +
                """"name":"Повар","ability":"Способность","team":"townsfolk","alignment":null,""" +
                """"translations":{"en":{"name":"Chef","ability":"Ability"}}}}],"protocolVersion":1}""",
            put.body.readUtf8(),
        )
        assertEquals("DELETE /api/v1/rooms/K7MPQ/round HTTP/1.1", server.takeRequest().requestLine)
    }

    @Test
    fun `a script is sent with its translations`() = run {
        answer(204)
        val script = ScriptCard(
            locale = "ru",
            name = "Сценарий",
            wikiUrl = "https://ru.example/wiki",
            roles = emptyList(),
            translations = mapOf("en" to ScriptText("Script", "https://en.example/wiki")),
        )

        repository.putScript(room, script)

        val put = server.takeRequest()
        assertEquals("PUT /api/v1/rooms/K7MPQ/script HTTP/1.1", put.requestLine)
        assertEquals(
            """{"locale":"ru","name":"Сценарий","wikiUrl":"https://ru.example/wiki","roles":[],""" +
                """"translations":{"en":{"name":"Script","wikiUrl":"https://en.example/wiki"}},"protocolVersion":1}""",
            put.body.readUtf8(),
        )
    }

    @Test
    fun `failures carry the protocol error code, or none without an answer`() = run {
        suspend fun codeOf(block: suspend () -> Unit): String? = try {
            block()
            fail("expected an error")
            null
        } catch (e: OnlineException) {
            e.code
        }

        answer(404, """{"protocolVersion":1,"error":{"code":"ROOM_NOT_FOUND","message":"No such room"}}""")
        assertEquals("ROOM_NOT_FOUND", codeOf { repository.closeRoom(room) })

        answer(502, "<html>Bad gateway</html>")
        assertEquals(null, codeOf { repository.closeRoom(room) })

        answer(201, "<html>some other site</html>")
        assertEquals(null, codeOf { repository.createRoom(url) })

        assertEquals(null, codeOf { repository.createRoom("not an address") })
        server.shutdown()
        assertEquals(null, codeOf { repository.createRoom(url) })
    }

    @Test
    fun `socket says hello, delivers players and ends when the room is closed`() = run {
        socket(snapshot("Anna"), """{"type":"room.closed","protocolVersion":1,"reason":"closed_by_host"}""", closeCode = 4010)

        val events = repository.observeRoom(room).toList()

        assertEquals(
            listOf(
                RoomEvent.Players(listOf(LobbyPlayer("p_Anna", "Anna", online = true))),
                RoomEvent.Ended(EndReason.ROOM_GONE),
            ),
            events,
        )
        assertEquals(
            """{"roomCode":"K7MPQ","token":"h_secret","type":"hello","role":"host","protocolVersion":1}""",
            received.single(),
        )
        assertFalse("token in the address", "h_secret" in server.takeRequest().requestLine)
    }

    @Test
    fun `a broken or rate limited connection is restored`() = run {
        socket(snapshot("Anna"), closeCode = 1001)
        answer(502)
        socket(closeCode = 4029)
        socket(snapshot("Anna", "Boris"), closeCode = 4008)

        val events = repository.observeRoom(room).toList()

        assertEquals(3, events.count { it == RoomEvent.Offline })
        val lists = events.filterIsInstance<RoomEvent.Players>().map { list -> list.players.map { it.name } }
        assertEquals(listOf(listOf("Anna"), listOf("Anna", "Boris")), lists)
        assertEquals(RoomEvent.Ended(EndReason.REPLACED), events.last())
    }

    @Test
    fun `final close codes stop reconnecting`() = run {
        val expected = mapOf(
            4001 to EndReason.ROOM_GONE,
            4004 to EndReason.ROOM_GONE,
            4002 to EndReason.OUTDATED,
        )
        expected.forEach { (code, reason) ->
            socket(closeCode = code)

            assertEquals(listOf(RoomEvent.Ended(reason)), repository.observeRoom(room).toList())
        }
        assertEquals(expected.size, server.requestCount)
    }

    @Test
    fun `a message of another protocol version ends the connection as outdated`() = run {
        socket("""{"type":"host.snapshot","protocolVersion":2,"players":[]}""", closeCode = 1000)

        assertEquals(listOf(RoomEvent.Ended(EndReason.OUTDATED)), repository.observeRoom(room).toList())
    }

    @Test
    fun `unreadable messages are skipped`() = run {
        socket("oops", """{"type":"later.feature","protocolVersion":1}""", snapshot("Anna"), closeCode = 4010)

        val first = repository.observeRoom(room).first()

        assertTrue(first is RoomEvent.Players)
    }
}
