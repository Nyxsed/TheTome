package ru.nyxsed.thetome.core.domain.answers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.TokenProvider
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.Token

class FortuneTellerAnswersTest {

    private fun player(
        id: Int,
        role: Role,
        tokens: List<Token> = emptyList(),
        shownRole: Role? = null,
    ) = Player(id = id, name = "P$id", role = role, tokens = tokens, shownRole = shownRole)

    private fun game(vararg players: Player) = GameState(
        players = players.toList(),
        currentPhase = GamePhase.FIRST_NIGHT,
        currentDay = 0,
    )

    @Test
    fun `yes when one of the chosen is the demon`() {
        val state = game(
            player(0, RoleProvider.FortuneTeller),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Chef),
            player(3, RoleProvider.Washerwoman),
        )

        val answer = FortuneTellerAnswers.read(state, listOf(1, 2))!!

        assertEquals(FortuneTellerResult.YES, answer.result)
    }

    @Test
    fun `no when two good players are chosen and the spy still counts as good`() {
        val state = game(
            player(0, RoleProvider.FortuneTeller),
            player(1, RoleProvider.Spy),
            player(2, RoleProvider.Chef),
            player(3, RoleProvider.Washerwoman),
        )

        val answer = FortuneTellerAnswers.read(state, listOf(1, 2))!!

        assertEquals(FortuneTellerResult.NO, answer.result)
    }

    @Test
    fun `yes when the red herring is chosen`() {
        val state = game(
            player(0, RoleProvider.FortuneTeller),
            player(1, RoleProvider.Chef, tokens = listOf(TokenProvider.FortuneTellerRedHerring)),
            player(2, RoleProvider.Washerwoman),
            player(3, RoleProvider.Imp),
        )

        assertEquals(FortuneTellerResult.YES, FortuneTellerAnswers.read(state, listOf(1, 2))!!.result)
    }

    @Test
    fun `recluse makes a no uncertain unless the demon is also chosen`() {
        val state = game(
            player(0, RoleProvider.FortuneTeller),
            player(1, RoleProvider.Recluse),
            player(2, RoleProvider.Chef),
            player(3, RoleProvider.Imp),
        )

        val uncertain = FortuneTellerAnswers.read(state, listOf(1, 2))!!
        assertEquals(FortuneTellerResult.UNCERTAIN, uncertain.result)
        assertTrue(AnswerCaveat.RECLUSE in uncertain.caveats)

        val withDemon = FortuneTellerAnswers.read(state, listOf(1, 3))!!
        assertEquals(FortuneTellerResult.YES, withDemon.result)
    }

    @Test
    fun `lunatic is not the demon even when shown a demon role`() {
        val state = game(
            player(0, RoleProvider.FortuneTeller),
            player(1, RoleProvider.Lunatic, shownRole = RoleProvider.Imp),
            player(2, RoleProvider.Chef),
        )

        assertEquals(FortuneTellerResult.NO, FortuneTellerAnswers.read(state, listOf(1, 2))!!.result)
    }

    @Test
    fun `impaired fortune teller is reported as a caveat`() {
        val state = game(
            player(0, RoleProvider.FortuneTeller, tokens = listOf(TokenProvider.DrunkDrunk)),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Chef),
        )

        val answer = FortuneTellerAnswers.read(state, listOf(1, 2))!!

        assertTrue(AnswerCaveat.HOLDER_IMPAIRED in answer.caveats)
    }

    @Test
    fun `needs exactly two different existing players`() {
        val state = game(
            player(0, RoleProvider.FortuneTeller),
            player(1, RoleProvider.Imp),
        )

        assertNull(FortuneTellerAnswers.read(state, listOf(1)))
        assertNull(FortuneTellerAnswers.read(state, listOf(1, 1)))
        assertNull(FortuneTellerAnswers.read(state, listOf(1, 99)))
    }
}
