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
import ru.nyxsed.thetome.core.domain.models.PlayerAlignment

class SeamstressAnswersTest {

    private val players = listOf(
        Player(id = 0, name = "Seamstress", role = RoleProvider.Seamstress),
        Player(id = 1, name = "Imp", role = RoleProvider.Imp),
        Player(id = 2, name = "Chef", role = RoleProvider.Chef),
        Player(id = 3, name = "Spy", role = RoleProvider.Spy),
        Player(id = 4, name = "Recluse", role = RoleProvider.Recluse),
        Player(id = 5, name = "Traveller", role = RoleProvider.Scapegoat),
        Player(id = 6, name = "Evil traveller", role = RoleProvider.Scapegoat, alignment = PlayerAlignment.EVIL),
    )

    private val game = GameState(
        players = players,
        currentPhase = GamePhase.SECOND_NIGHT,
        currentDay = 1,
    )

    @Test
    fun `compares alignments and keeps the spy good`() {
        assertEquals(true, SeamstressAnswers.read(game, listOf(2, 3))!!.sameAlignment)
        assertEquals(false, SeamstressAnswers.read(game, listOf(1, 2))!!.sameAlignment)
        assertEquals(false, SeamstressAnswers.read(game, listOf(1, 3))!!.sameAlignment)
        assertEquals(true, SeamstressAnswers.read(game, listOf(1, 6))!!.sameAlignment)
    }

    @Test
    fun `recluse or unset traveller makes the answer uncertain`() {
        val withRecluse = SeamstressAnswers.read(game, listOf(2, 4))!!
        assertNull(withRecluse.sameAlignment)
        assertTrue(AnswerCaveat.RECLUSE in withRecluse.caveats)

        val withTraveller = SeamstressAnswers.read(game, listOf(2, 5))!!
        assertNull(withTraveller.sameAlignment)
        assertTrue(AnswerCaveat.TRAVELLER_ALIGNMENT_UNKNOWN in withTraveller.caveats)
    }

    @Test
    fun `refuses self, duplicates and wrong size`() {
        assertNull(SeamstressAnswers.read(game, listOf(0, 1)))
        assertNull(SeamstressAnswers.read(game, listOf(1, 1)))
        assertNull(SeamstressAnswers.read(game, listOf(1)))
    }

    @Test
    fun `impaired seamstress is reported as a caveat`() {
        val impaired = game.copy(
            players = game.players!!.map {
                if (it.id == 0) it.copy(tokens = listOf(TokenProvider.DrunkDrunk)) else it
            },
        )

        assertTrue(AnswerCaveat.HOLDER_IMPAIRED in SeamstressAnswers.read(impaired, listOf(1, 2))!!.caveats)
    }
}
