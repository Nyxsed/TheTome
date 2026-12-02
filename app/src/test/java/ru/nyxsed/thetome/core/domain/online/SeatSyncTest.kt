package ru.nyxsed.thetome.core.domain.online

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer

class SeatSyncTest {

    private fun seat(id: Int, name: String? = null, remote: String? = null) =
        Player(id = id, name = name, role = null, remotePlayerId = remote)

    private fun online(id: String, name: String) = LobbyPlayer(id, name, online = true)

    private fun List<Player>.view() = map { it.name to it.remotePlayerId }

    @Test
    fun `new players take free seats in the order they joined`() {
        val seats = listOf(seat(0), seat(1), seat(2))

        val result = SeatSync.link(seats, listOf(online("a", "Anna"), online("b", "Boris")))

        assertEquals(listOf("Anna" to "a", "Boris" to "b", null to null), result.view())
    }

    @Test
    fun `a player without a phone keeps the seat`() {
        val seats = listOf(seat(0, "Vera"), seat(1))

        val result = SeatSync.link(seats, listOf(online("a", "Anna")))

        assertEquals(listOf("Vera" to null, "Anna" to "a"), result.view())
    }

    @Test
    fun `a seat with the same name is taken first, whatever the case`() {
        val seats = listOf(seat(0), seat(1, "anna "))

        val result = SeatSync.link(seats, listOf(online("a", "Anna")))

        assertEquals(listOf(null to null, "Anna" to "a"), result.view())
    }

    @Test
    fun `a player who left frees the seat and the seat keeps game data`() {
        val seats = listOf(seat(0, "Anna", "a").copy(isAlive = false, x = 0.5f), seat(1, "Boris", "b"))

        val result = SeatSync.link(seats, listOf(online("b", "Boris")))

        assertEquals(listOf(null to null, "Boris" to "b"), result.view())
        assertEquals(false, result[0].isAlive)
        assertEquals(0.5f, result[0].x)
    }

    @Test
    fun `a name changed by the host stays`() {
        val seats = listOf(seat(0, "Anya the Great", "a"))

        assertEquals(seats, SeatSync.link(seats, listOf(online("a", "Anna"))))
    }

    @Test
    fun `linking twice changes nothing`() {
        val room = listOf(online("a", "Anna"), online("b", "Boris"), online("c", "Carl"))
        val once = SeatSync.link(listOf(seat(0, "carl"), seat(1)), room)

        assertEquals(once, SeatSync.link(once, room))
    }

    @Test
    fun `players without a seat are reported`() {
        val room = listOf(online("a", "Anna"), online("b", "Boris"))
        val seats = SeatSync.link(listOf(seat(0)), room)

        assertEquals(listOf("b"), SeatSync.unseated(seats, room).map { it.id })
    }

    @Test
    fun `server order follows the seats and lists everybody once`() {
        val room = listOf(online("a", "Anna"), online("b", "Boris"), online("c", "Carl"))
        val seats = listOf(seat(0, "Boris", "b"), seat(1, "Vera"), seat(2, "Anna", "a"), seat(3, "Old", "gone"))

        assertEquals(listOf("b", "a", "c"), SeatSync.serverOrder(seats, room))
    }

    @Test
    fun `unlinking keeps names in their seats`() {
        val seats = listOf(seat(0, "Anna", "a"), seat(1))

        assertEquals(listOf("Anna" to null, null to null), SeatSync.unlinkAll(seats).view())
    }

    @Test
    fun `reorder moves whole seats into the given order`() {
        val seats = listOf(seat(0, "Anna", "a"), seat(1, "Vera"))

        assertEquals(listOf("Vera" to null, "Anna" to "a"), SeatSync.reorder(seats, listOf(seats[1].id, seats[0].id)).view())
        assertEquals(seats, SeatSync.reorder(seats, emptyList()))
    }

    @Test
    fun `new online game keeps people of the previous online one`() {
        val previous = listOf(seat(0, "Anna", "a"), seat(1), seat(2, "Vera"))
            .map { it.copy(isAlive = false) }

        val result = SeatSync.seatsForNewGame(previous, previousWasOnline = true, count = 4)

        assertEquals(listOf("Anna" to "a", null to null, "Vera" to null, null to null), result.view())
        assertEquals(listOf(0, 1, 2, 3), result.map { it.id })
        assertEquals(true, result.all { it.isAlive && it.role == null })
    }

    @Test
    fun `fewer seats drop free ones first`() {
        val previous = listOf(seat(0), seat(1, "Anna", "a"), seat(2), seat(3, "Vera"))

        val result = SeatSync.seatsForNewGame(previous, previousWasOnline = true, count = 2)

        assertEquals(listOf("Anna" to "a", "Vera" to null), result.view())
    }

    @Test
    fun `names of an offline game don't block seats`() {
        val previous = listOf(seat(0, "Old name"), seat(1, "Other"))

        val result = SeatSync.seatsForNewGame(previous, previousWasOnline = false, count = 2)

        assertEquals(listOf(null to null, null to null), result.view())
    }
}
