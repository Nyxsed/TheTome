package ru.nyxsed.thetome.core.domain.answers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.TokenProvider
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.NightAction
import ru.nyxsed.thetome.core.domain.models.Player

class ChambermaidAnswersTest {

    private val players = listOf(
        Player(id = 0, name = "Maid", role = RoleProvider.Chambermaid),
        Player(id = 1, name = "Fortune", role = RoleProvider.FortuneTeller),
        Player(id = 2, name = "Empath", role = RoleProvider.Empath),
        Player(id = 3, name = "Math", role = RoleProvider.Mathematician),
        Player(id = 4, name = "Dead", role = RoleProvider.Chef, isAlive = false, deathDay = 1, deathPhase = GamePhase.DAY),
    )

    private val game = GameState(
        players = players,
        currentPhase = GamePhase.SECOND_NIGHT,
        currentDay = 1,
        nightActions = listOf(
            NightAction(1, GamePhase.SECOND_NIGHT, RoleProvider.Empath, actorId = 2, priority = 76),
            NightAction(1, GamePhase.SECOND_NIGHT, RoleProvider.FortuneTeller, actorId = 1, priority = 77),
            NightAction(1, GamePhase.SECOND_NIGHT, RoleProvider.Mathematician, actorId = 3, priority = 96),
        ),
    )

    @Test
    fun `counts chosen players who woke before the chambermaid`() {
        assertEquals(2, ChambermaidAnswers.read(game, listOf(1, 2))!!.count)
        // Mathematician wakes after the Chambermaid (96 > 95), so they have not woken yet.
        assertEquals(1, ChambermaidAnswers.read(game, listOf(1, 3))!!.count)
    }

    @Test
    fun `refuses self, dead and non-pair choices`() {
        assertNull(ChambermaidAnswers.read(game, listOf(0, 1)))
        assertNull(ChambermaidAnswers.read(game, listOf(1, 4)))
        assertNull(ChambermaidAnswers.read(game, listOf(1, 1)))
        assertNull(ChambermaidAnswers.read(game, listOf(1)))
    }

    @Test
    fun `impaired chambermaid is reported as a caveat`() {
        val impaired = game.copy(
            players = game.players!!.map {
                if (it.id == 0) it.copy(tokens = listOf(TokenProvider.DrunkDrunk)) else it
            },
        )

        assertTrue(AnswerCaveat.HOLDER_IMPAIRED in ChambermaidAnswers.read(impaired, listOf(1, 2))!!.caveats)
    }
}
