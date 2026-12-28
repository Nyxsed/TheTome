package ru.nyxsed.thetome.core.domain.models

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider

class NightLogTest {

    private val players = listOf(
        Player(id = 0, name = "Anna", role = RoleProvider.Empath),
        Player(id = 1, name = "Boris", role = RoleProvider.Imp),
        Player(id = 2, name = "Vera", role = RoleProvider.FortuneTeller),
    )

    @Test
    fun `wake uses the priority of the current night phase`() {
        val first = NightLog.recordWake(
            GameState(players = players, currentPhase = GamePhase.FIRST_NIGHT, currentDay = 0),
            RoleProvider.Empath,
        )
        val other = NightLog.recordWake(
            GameState(players = players, currentPhase = GamePhase.SECOND_NIGHT, currentDay = 1),
            RoleProvider.Empath,
        )

        assertEquals(56, first.nightActions.single().priority)
        assertEquals(0, first.nightActions.single().actorId)
        assertEquals(76, other.nightActions.single().priority)
        assertEquals(1, other.nightActions.single().day)
    }

    @Test
    fun `choice and death are added to the same night action once`() {
        val start = GameState(players = players, currentPhase = GamePhase.SECOND_NIGHT, currentDay = 1)
        var state = NightLog.recordWake(start, RoleProvider.FortuneTeller)
        state = NightLog.recordChoice(state, RoleProvider.FortuneTeller, listOf(0, 1, 1))
        state = NightLog.recordDeath(state, RoleProvider.FortuneTeller, 0)
        state = NightLog.recordDeath(state, RoleProvider.FortuneTeller, 0)

        val action = state.nightActions.single()
        assertEquals(listOf(0, 1), action.chosenPlayerIds)
        assertEquals(listOf(0), action.deaths)
        assertEquals(2, action.actorId)
    }

    @Test
    fun `day changes do not add the wake to the night log`() {
        val state = GameState(players = players, currentPhase = GamePhase.DAY, currentDay = 1)

        assertTrue(NightLog.recordWake(state, RoleProvider.Empath).nightActions.isEmpty())
    }

    @Test
    fun `a death marked after the next hint can be assigned to its night action`() {
        val dead = Player(id = 1, name = "Boris", role = RoleProvider.Imp, isAlive = false, deathDay = 1, deathPhase = GamePhase.SECOND_NIGHT)
        val all = players.map { if (it.id == 1) dead else it }
        var state = GameState(players = all, currentPhase = GamePhase.SECOND_NIGHT, currentDay = 1)
        state = NightLog.recordWake(state, RoleProvider.Imp)
        state = NightLog.recordWake(state, RoleProvider.Empath)
        state = NightLog.recordDeath(state, null, 1)

        val assigned = NightLog.assignDeath(state, 1, RoleProvider.Imp)

        assertEquals(40, assigned.players!!.first { it.id == 1 }.deathPriority)
        assertEquals(listOf(1), assigned.nightActions.single { it.role?.roleName == RoleProvider.Imp.roleName }.deaths)
        assertTrue(assigned.nightActions.none { it.role == null })

        val cleared = NightLog.assignDeath(assigned, 1, null)
        assertTrue(cleared.players!!.first { it.id == 1 }.deathPriority == null)
        assertTrue(cleared.nightActions.all { it.deaths.isEmpty() })
    }

    @Test
    fun `night actions can be read by night`() {
        var state = GameState(players = players, currentPhase = GamePhase.FIRST_NIGHT, currentDay = 0)
        state = NightLog.recordWake(state, RoleProvider.Empath)
        state = state.copy(currentPhase = GamePhase.SECOND_NIGHT, currentDay = 1)
        state = NightLog.recordWake(state, RoleProvider.FortuneTeller)

        assertEquals(1, NightLog.of(state, 0, GamePhase.FIRST_NIGHT).size)
        assertEquals(1, NightLog.of(state, 1, GamePhase.SECOND_NIGHT).size)
    }
}
