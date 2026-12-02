package ru.nyxsed.thetome.core.domain.online

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider.Baron
import ru.nyxsed.thetome.core.data.RoleProvider.Chef
import ru.nyxsed.thetome.core.data.RoleProvider.Drunk
import ru.nyxsed.thetome.core.data.RoleProvider.Empath
import ru.nyxsed.thetome.core.data.RoleProvider.Imp
import ru.nyxsed.thetome.core.data.RoleProvider.Lunatic
import ru.nyxsed.thetome.core.data.RoleProvider.Marionette
import ru.nyxsed.thetome.core.data.RoleProvider.Monk
import ru.nyxsed.thetome.core.data.RoleProvider.Po
import ru.nyxsed.thetome.core.data.RoleProvider.Poisoner
import ru.nyxsed.thetome.core.data.RoleProvider.Slayer
import ru.nyxsed.thetome.core.data.RoleProvider.Virgin
import ru.nyxsed.thetome.core.data.RoleProvider.Washerwoman
import ru.nyxsed.thetome.core.data.TokenProvider
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import kotlin.random.Random

class DealRulesTest {

    private val scenery = listOf(Washerwoman, Chef, Empath, Monk, Slayer, Virgin, Drunk, Lunatic, Marionette, Baron, Poisoner, Imp, Po)

    private fun seats(count: Int) = List(count) { Player(id = it, name = "P$it", role = null, remotePlayerId = "r$it") }

    private fun table(vararg roles: Role?) = roles.mapIndexed { i, role -> Player(id = i, name = "P$i", role = role) }

    private fun List<Player>.indexOfHidden(role: Role) = indexOfFirst { DealRules.hiddenRole(it) == role }

    /** What the bag held: the hidden role where there is one, otherwise the grimoire role. */
    private fun List<Player>.dealtRoles() = map { DealRules.hiddenRole(it) ?: it.role!! }.map { it.roleName }.sorted()

    @Test
    fun `plain roles are all dealt once and shown as they are`() {
        val chosen = listOf(Washerwoman, Chef, Empath, Poisoner, Imp)

        repeat(200) { seed ->
            val result = DealRules.deal(seats(5), chosen, scenery, Random(seed))

            assertEquals(chosen.map { it.roleName }.sorted(), result.dealtRoles())
            assertEquals(result.map { it.role }, result.map(DealRules::shownRole))
            assertTrue(result.indices.all { DealRules.issue(result, it) == null })
        }
    }

    @Test
    fun `every seat gets each role sooner or later`() {
        val chosen = listOf(Washerwoman, Chef, Empath, Poisoner, Imp)
        val demonSeats = (0 until 500).map { seed ->
            DealRules.deal(seats(5), chosen, scenery, Random(seed)).indexOfFirst { it.role == Imp }
        }.toSet()

        assertEquals(setOf(0, 1, 2, 3, 4), demonSeats)
    }

    @Test
    fun `the drunk sits as a townsfolk outside the bag, marked by the token`() {
        val chosen = listOf(Washerwoman, Chef, Drunk, Baron, Imp)

        repeat(200) { seed ->
            val result = DealRules.deal(seats(5), chosen, scenery, Random(seed))
            val seat = result[result.indexOfHidden(Drunk)]

            assertEquals(RoleType.TOWNSFOLK, seat.role?.type)
            assertTrue(seat.role !in chosen)
            assertEquals(listOf(TokenProvider.DrunkDrunk), seat.tokens)
            assertEquals(seat.role, DealRules.shownRole(seat))
            assertTrue(result.none { DealRules.shownRole(it) == Drunk })
            assertEquals(chosen.map { it.roleName }.sorted(), result.dealtRoles())
        }
    }

    @Test
    fun `the marionette always touches the demon`() {
        val chosen = listOf(Washerwoman, Chef, Empath, Monk, Slayer, Marionette, Imp)

        repeat(2_000) { seed ->
            val result = DealRules.deal(seats(7), chosen, scenery, Random(seed))
            val marionette = result.indexOfHidden(Marionette)
            val demon = result.indexOfFirst { it.role == Imp }

            assertTrue("seed $seed", marionette in DealRules.neighbors(demon, result.size))
            assertNotEquals(Marionette, DealRules.shownRole(result[marionette]))
            assertEquals(chosen.map { it.roleName }.sorted(), result.dealtRoles())
        }
    }

    @Test
    fun `two special townsfolk never share a cover`() {
        val chosen = listOf(Drunk, Marionette, Washerwoman, Poisoner, Imp)

        repeat(500) { seed ->
            val covers = DealRules.deal(seats(5), chosen, scenery, Random(seed))
                .filter { DealRules.hiddenRole(it) != null }
                .map { it.role }

            assertEquals(2, covers.distinct().size)
        }
    }

    @Test
    fun `the lunatic stays in the grimoire and sees the demon in play`() {
        val chosen = listOf(Washerwoman, Chef, Lunatic, Poisoner, Imp)

        val result = DealRules.deal(seats(5), chosen, scenery, Random(1))
        val lunatic = result.single { it.role == Lunatic }

        assertEquals(Imp, lunatic.shownRole)
        assertEquals(Imp, DealRules.shownRole(lunatic))
        assertEquals(Po, DealRules.shownRole(DealRules.withShownDemon(lunatic, Po)))
    }

    @Test
    fun `a new deal removes what the previous one left and keeps people in their seats`() {
        val dirty = seats(5).map {
            it.copy(tokens = listOf(TokenProvider.DrunkDrunk), isAlive = false, shownRole = Po, x = 0.1f)
        }

        val result = DealRules.deal(dirty, listOf(Washerwoman, Chef, Empath, Poisoner, Imp), scenery, Random(3))

        assertTrue(result.all { it.tokens.isEmpty() && it.isAlive && it.shownRole == null && it.x == 0.1f })
        assertEquals(dirty.map { it.remotePlayerId to it.name }, result.map { it.remotePlayerId to it.name })
    }

    @Test
    fun `without a townsfolk to hide behind the drunk blocks sending`() {
        val chosen = listOf(Washerwoman, Drunk)

        val result = DealRules.deal(seats(2), chosen, listOf(Washerwoman, Drunk), Random(1))
        val drunk = result.indexOfFirst { it.role == Drunk }

        assertEquals(SeatIssue.NEEDS_COVER, DealRules.issue(result, drunk))
        assertNull(DealRules.shownRole(result[drunk]))
    }

    @Test
    fun `roles assigned by hand report what is missing`() {
        val table = table(Drunk, Lunatic, null, Imp, Marionette)

        assertEquals(SeatIssue.NEEDS_COVER, DealRules.issue(table, 0))
        assertEquals(SeatIssue.NEEDS_DEMON, DealRules.issue(table, 1))
        assertEquals(SeatIssue.NO_ROLE, DealRules.issue(table, 2))
        // seat 4 touches seats 3 and 0
        assertEquals(SeatIssue.NEEDS_COVER, DealRules.issue(table, 4))
        assertNull(DealRules.shownRole(table[0]))
        assertNull(DealRules.shownRole(table[1]))
    }

    @Test
    fun `a marionette away from the demon is reported before and after the cover`() {
        val table = table(Imp, Chef, Marionette, Empath, Monk)
        assertEquals(SeatIssue.MARIONETTE_NOT_NEIGHBOR, DealRules.issue(table, 2))

        val covered = table.toMutableList().apply { this[2] = DealRules.withCover(this[2], Slayer) }

        assertEquals(SeatIssue.MARIONETTE_NOT_NEIGHBOR, DealRules.issue(covered, 2))
        assertNull(DealRules.issue(SeatSync.reorder(covered, listOf(0, 2, 1) + (3 until covered.size)), 1))
    }

    @Test
    fun `cover options leave out roles of the bag and of other seats`() {
        val table = table(Drunk, Chef, Imp)

        val options = DealRules.coverOptions(table, 0, scenery, chosen = listOf(Drunk, Washerwoman, Imp))

        assertEquals(listOf(Empath, Monk, Slayer, Virgin), options)
    }

    @Test
    fun `a role given by hand drops the marks of a cover`() {
        val drunk = DealRules.withCover(table(Drunk)[0], Chef)

        val changed = DealRules.withRole(drunk, Monk)

        assertEquals(Monk, changed.role)
        assertTrue(changed.tokens.isEmpty())
    }

    @Test
    fun `roles held by other seats are not offered, a hidden one included`() {
        val seats = table(Drunk, Imp, null).toMutableList()
        seats[0] = DealRules.withCover(seats[0], Chef)

        assertEquals(listOf(Monk), DealRules.freeRoles(seats, 2, listOf(Drunk, Imp, Monk)))
        assertEquals(listOf(Monk, Drunk).toSet(), DealRules.freeRoles(seats, 0, listOf(Drunk, Imp, Monk)).toSet())
    }

    @Test
    fun `clearing roles keeps names, places and online players`() {
        val dealt = DealRules.deal(seats(5), listOf(Washerwoman, Chef, Drunk, Baron, Imp), scenery, Random(1))

        assertEquals(seats(5), DealRules.clearRoles(dealt))
    }
}
