package ru.nyxsed.thetome.core.domain.gameend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.voting.VotingDraft
import ru.nyxsed.thetome.core.domain.voting.VotingRules

class GameEndRulesTest {

    private fun game(vararg roles: Role) = GameState(
        players = roles.mapIndexed { index, role -> Player(id = index, name = null, role = role) },
        currentPhase = GamePhase.DAY,
        currentDay = 1,
    )

    private fun GameState.kill(vararg ids: Int, phase: GamePhase = GamePhase.DAY) = copy(
        players = players!!.map {
            if (it.id in ids) it.copy(isAlive = false, deathDay = currentDay, deathPhase = phase) else it
        },
    )

    private fun GameState.execute(nominee: Int): GameState {
        val voted = VotingRules.finish(this, VotingDraft(0, nominee, manualVotes = 5))
        return VotingRules.execute(voted, voted.nominations.last().id)
    }

    private fun GameState.reasons() = GameEndRules.reminders(this).map { it.reason }

    private val five = with(RoleProvider) { game(Imp, Mayor, Saint, ScarletWoman, Chef) }

    @Test
    fun `nothing while the demon lives among three or more`() {
        assertEquals(emptyList<GameEndReason>(), five.reasons())
    }

    @Test
    fun `a dead demon warns about the scarlet woman`() {
        val reminder = GameEndRules.reminders(five.kill(0)).single()

        assertEquals(GameEndReason.DEMON_DEAD, reminder.reason)
        assertEquals(listOf(GameEndNote.SCARLET_WOMAN), reminder.notes)
    }

    @Test
    fun `an imp dead at night may have passed the demon on`() {
        val reminder = GameEndRules.reminders(five.kill(0, 1, phase = GamePhase.SECOND_NIGHT)).single()

        assertEquals(listOf(GameEndNote.IMP_SELF_KILL), reminder.notes)
    }

    @Test
    fun `two alive with a demon`() {
        assertEquals(listOf(GameEndReason.TWO_ALIVE), five.kill(1, 2, 3).reasons())
    }

    @Test
    fun `a traveller counts as a player for the mayor victory`() {
        val withTraveller = game(RoleProvider.Imp, RoleProvider.Mayor, RoleProvider.Scapegoat)

        assertTrue(GameEndReason.MAYOR in withTraveller.reasons())
    }

    @Test
    fun `a traveller does not stop two alive from ending the game`() {
        val withTraveller = game(RoleProvider.Imp, RoleProvider.Scapegoat, RoleProvider.Beggar)

        assertEquals(listOf(GameEndReason.TWO_ALIVE), withTraveller.reasons())
    }

    @Test
    fun `an executed saint`() {
        assertEquals(listOf(GameEndReason.SAINT_EXECUTED), five.execute(2).reasons())
    }

    @Test
    fun `a saint who only died is not reported`() {
        assertEquals(emptyList<GameEndReason>(), five.kill(2).reasons())
    }

    @Test
    fun `mayor with three alive and no execution, into the night`() {
        val day = five.kill(3, 4)
        val night = day.copy(currentPhase = GamePhase.SECOND_NIGHT).kill(2, phase = GamePhase.SECOND_NIGHT)

        assertEquals(listOf(GameEndReason.MAYOR), day.reasons())
        assertEquals(listOf(GameEndReason.TWO_ALIVE, GameEndReason.MAYOR), night.reasons())
        assertEquals(false, GameEndReason.MAYOR in day.execute(4).reasons())
    }
}
