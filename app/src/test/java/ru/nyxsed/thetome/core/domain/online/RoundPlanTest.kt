package ru.nyxsed.thetome.core.domain.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider.Chef
import ru.nyxsed.thetome.core.data.RoleProvider.Drunk
import ru.nyxsed.thetome.core.data.RoleProvider.Imp
import ru.nyxsed.thetome.core.data.RoleProvider.Lunatic
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer
import ru.nyxsed.thetome.core.domain.models.online.PublishedRound
import ru.nyxsed.thetome.core.domain.models.online.RoleCard

class RoundPlanTest {

    private fun card(role: Role) = RoleCard("key${role.roleName}", "name", "ability", role.type.name.lowercase())

    private fun seat(id: Int, role: Role?, remote: String? = null, name: String? = remote) =
        Player(id = id, name = name, role = role, remotePlayerId = remote)

    private fun online(id: String, seen: Boolean = false) = LobbyPlayer(id, id, online = true, seen = seen)

    private fun published(cards: Map<String, RoleCard>, delivered: Boolean = true) =
        PublishedRound("K7MPQ", "id", "ru", cards, isDelivered = delivered)

    private fun plan(seats: List<Player>, room: List<LobbyPlayer>?, round: PublishedRound? = null) =
        RoundPlan(seats, room, round, ::card)

    @Test
    fun `cards go to online players only and carry the shown role`() {
        val lunatic = seat(0, Lunatic, "a").copy(shownRole = Imp)
        val plan = plan(listOf(lunatic, seat(1, Chef, name = "Vera"), seat(2, Imp, "gone")), listOf(online("a")))

        assertEquals(mapOf("a" to card(Imp)), plan.cards())
    }

    @Test
    fun `delivery follows the role from the grimoire to the phone`() {
        val seats = listOf(seat(0, Chef, "a"), seat(1, Imp, name = "Vera"))
        val room = listOf(online("a"))
        val sent = mapOf("a" to card(Chef))

        assertEquals(Delivery.NOT_SENT, plan(seats, room).delivery(seats[0]))
        assertEquals(Delivery.NO_PHONE, plan(seats, room).delivery(seats[1]))
        assertEquals(Delivery.QUEUED, plan(seats, room, published(sent, delivered = false)).delivery(seats[0]))
        assertEquals(Delivery.DELIVERED, plan(seats, room, published(sent)).delivery(seats[0]))
        assertEquals(Delivery.SEEN, plan(seats, listOf(online("a", seen = true)), published(sent)).delivery(seats[0]))
        // a change in the grimoire wins over the "seen" mark of the old role
        val changed = seats[0].copy(role = Imp)
        assertEquals(
            Delivery.CHANGED,
            plan(listOf(changed), listOf(online("a", seen = true)), published(sent)).delivery(changed),
        )
    }

    @Test
    fun `unsent changes appear with an edit, a late joiner or a refusal`() {
        val seats = listOf(seat(0, Chef, "a"))
        val room = listOf(online("a"))
        val round = published(mapOf("a" to card(Chef)))

        assertFalse(plan(seats, room, round).hasUnsentChanges)
        assertTrue(plan(listOf(seat(0, Imp, "a")), room, round).hasUnsentChanges)
        assertTrue(plan(seats + seat(1, Imp, "b"), room + online("b"), round).hasUnsentChanges)
        assertTrue(plan(seats, room, round.copy(failure = "INVALID_ROLE")).hasUnsentChanges)
    }

    @Test
    fun `sending is blocked by a phone without a role and by unfinished special roles`() {
        val room = listOf(online("a"), online("b"))

        val noRole = plan(listOf(seat(0, Chef, "a"), seat(1, null, "b")), room)
        assertEquals(listOf(1), noRole.blockingSeats())
        assertFalse(noRole.canSend)

        // even a player without a phone: the host would send an inconsistent game
        assertEquals(listOf(1), plan(listOf(seat(0, Chef, "a"), seat(1, Drunk, name = "Vera")), room).blockingSeats())

        // an empty seat without a role is no obstacle
        assertTrue(plan(listOf(seat(0, Chef, "a"), seat(1, null)), room).canSend)
        assertFalse("nobody to send to", plan(listOf(seat(0, Chef, name = "Vera")), room).canSend)
    }

    @Test
    fun `without a list from the server roles can still be queued for the seated players`() {
        // the app has started without a network
        val seats = listOf(seat(0, Chef, "a"), seat(1, Imp, name = "Vera"))

        val plan = plan(seats, room = null)

        assertTrue(plan.canSend)
        assertEquals(mapOf("a" to card(Chef)), plan.cards())
        assertEquals(emptyList<LobbyPlayer>(), plan.unseated)
        assertEquals(listOf(0), plan(listOf(seat(0, null, "a")), room = null).blockingSeats())
    }

    @Test
    fun `free seats and players without a seat are counted`() {
        val plan = plan(listOf(seat(0, Chef, "a"), seat(1, Imp)), listOf(online("a"), online("b")))

        assertEquals(1, plan.freeSeats)
        assertEquals(listOf("b"), plan.unseated.map { it.id })
    }
}
