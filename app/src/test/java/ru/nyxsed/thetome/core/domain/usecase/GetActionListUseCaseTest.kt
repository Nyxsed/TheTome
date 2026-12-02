package ru.nyxsed.thetome.core.domain.usecase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.TokenProvider
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.impairedPlayerIds

class GetActionListUseCaseTest {
    private val getActions = GetActionListUseCase()

    private fun dead(role: Role, day: Int?, phase: GamePhase?) =
        Player(id = 0, name = null, role = role, isAlive = false, deathDay = day, deathPhase = phase)

    private fun night(role: Role, day: Int, vararg players: Player) =
        getActions(GameState(players = players.toList(), currentDay = day, currentPhase = GamePhase.SECOND_NIGHT))
            .find { it.role?.roleName == role.roleName }

    @Test
    fun deadRoleLosesItsHint() {
        val monk = dead(RoleProvider.Monk, 1, GamePhase.SECOND_NIGHT)
        assertNull(night(RoleProvider.Monk, 1, monk))
    }

    @Test
    fun alwaysRoleKeepsItsHintMarkedDead() {
        val spy = dead(RoleProvider.Spy, null, null)
        assertTrue(night(RoleProvider.Spy, 5, spy)!!.isDead)
    }

    @Test
    fun onDeathHintLastsUntilTheNextDayAndNight() {
        val barber = dead(RoleProvider.Barber, 1, GamePhase.SECOND_NIGHT)
        assertNotNull(night(RoleProvider.Barber, 1, barber))
        assertNotNull(night(RoleProvider.Barber, 2, barber))
        assertNull(night(RoleProvider.Barber, 3, barber))
    }

    @Test
    fun ravenkeeperWakesOnlyAfterANightDeath() {
        val executed = dead(RoleProvider.Ravenkeeper, 2, GamePhase.DAY)
        assertNull(night(RoleProvider.Ravenkeeper, 2, executed))
        val killed = dead(RoleProvider.Ravenkeeper, 2, GamePhase.SECOND_NIGHT)
        assertNotNull(night(RoleProvider.Ravenkeeper, 2, killed))
    }

    @Test
    fun abilityTokenKeepsTheHint() {
        val monk = dead(RoleProvider.Monk, 1, GamePhase.SECOND_NIGHT)
            .copy(tokens = listOf(TokenProvider.VigormortisHasAbility))
        assertNotNull(night(RoleProvider.Monk, 4, monk))
    }

    @Test
    fun livingHolderKeepsTheHintOfADuplicateRole() {
        val gone = dead(RoleProvider.Monk, 1, GamePhase.SECOND_NIGHT)
        val alive = Player(id = 1, name = null, role = RoleProvider.Monk)
        assertFalse(night(RoleProvider.Monk, 3, gone, alive)!!.isDead)
    }

    @Test
    fun drunkOrPoisonedHolderMarksTheHint() {
        listOf(TokenProvider.PoisonerPoison, TokenProvider.SailorDrunk).forEach { token ->
            val monk = Player(id = 0, name = null, role = RoleProvider.Monk, tokens = listOf(token))
            assertTrue(night(RoleProvider.Monk, 1, monk)!!.isImpaired)
        }
    }

    @Test
    fun soberTokenOutweighsPoison() {
        val tokens = listOf(TokenProvider.PoisonerPoison, TokenProvider.BaristaSober)
        val monk = Player(id = 0, name = null, role = RoleProvider.Monk, tokens = tokens)
        assertFalse(night(RoleProvider.Monk, 1, monk)!!.isImpaired)
    }

    @Test
    fun everyoneIsDrunkExceptTheMinstrel() {
        val tokens = listOf(TokenProvider.MinstrelEveryoneIsDrunk)
        val minstrel = Player(id = 0, name = null, role = RoleProvider.Minstrel, tokens = tokens)
        val monk = Player(id = 1, name = null, role = RoleProvider.Monk)
        assertEquals(setOf(1), GameState(players = listOf(minstrel, monk)).impairedPlayerIds())
    }
}
