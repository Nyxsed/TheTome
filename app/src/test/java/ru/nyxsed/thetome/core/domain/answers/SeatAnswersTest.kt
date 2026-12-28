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
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.Token

class SeatAnswersTest {

    private fun player(
        id: Int,
        role: Role,
        alignment: PlayerAlignment? = null,
        alive: Boolean = true,
        deathPhase: GamePhase? = null,
        deathPriority: Int? = null,
        tokens: List<Token> = emptyList(),
    ) = Player(
        id = id,
        name = "P$id",
        role = role,
        alignment = alignment,
        isAlive = alive,
        deathDay = if (alive) null else 1,
        deathPhase = deathPhase,
        deathPriority = deathPriority,
        tokens = tokens,
    )

    private fun game(phase: GamePhase, vararg players: Player) =
        GameState(players = players.toList(), currentPhase = phase, currentDay = 1)

    @Test
    fun `chef counts pairs around the circle including the seam`() {
        val game = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Imp),
            player(1, RoleProvider.Baron),
            player(2, RoleProvider.Chef),
            player(3, RoleProvider.Saint),
            player(4, RoleProvider.Poisoner),
        )

        val answer = SeatAnswers.forRole(game, RoleProvider.Chef)!!

        // Imp-Baron and Poisoner-Imp (across the seam) are both evil pairs.
        assertEquals(2, answer.count)
        assertTrue(answer.caveats.isEmpty())
    }

    @Test
    fun `chef uses a traveller choice and warns when it is missing`() {
        fun answerFor(alignment: PlayerAlignment?) = SeatAnswers.forRole(
            game(
                GamePhase.FIRST_NIGHT,
                player(0, RoleProvider.Chef),
                player(1, RoleProvider.Imp),
                player(2, RoleProvider.Scapegoat, alignment = alignment),
                player(3, RoleProvider.Saint),
            ),
            RoleProvider.Chef,
        )!!

        assertEquals(1, answerFor(PlayerAlignment.EVIL).count)
        assertEquals(0, answerFor(PlayerAlignment.GOOD).count)

        val unknown = answerFor(null)
        assertEquals(0, unknown.count)
        assertTrue(AnswerCaveat.TRAVELLER_ALIGNMENT_UNKNOWN in unknown.caveats)
    }

    @Test
    fun `clockmaker finds the shortest way from demon to minion`() {
        val game = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Imp),
            player(1, RoleProvider.Chef),
            player(2, RoleProvider.Washerwoman),
            player(3, RoleProvider.Poisoner),
            player(4, RoleProvider.Saint),
        )

        val answer = SeatAnswers.forRole(game, RoleProvider.Clockmaker)!!

        // Clockwise Imp-Chef-Washerwoman-Poisoner is 3, counterclockwise Imp-Saint-Poisoner is 2.
        assertEquals(2, answer.count)
    }

    @Test
    fun `clockmaker with a recluse shows the possible range instead of plus or minus one`() {
        val game = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Imp),
            player(1, RoleProvider.Recluse),
            player(2, RoleProvider.Chef),
            player(3, RoleProvider.Washerwoman),
            player(4, RoleProvider.Poisoner),
            player(5, RoleProvider.Saint),
            player(6, RoleProvider.Mayor),
            player(7, RoleProvider.Oracle),
        )

        val answer = SeatAnswers.forRole(game, RoleProvider.Clockmaker)!!

        // Actual distance is 4; Recluse next to the Demon could make it 1 (as Minion) or 3 (as Demon).
        assertEquals(1, answer.count)
        assertEquals(1..4, answer.range)
        assertEquals(0, answer.variance)
        assertTrue(AnswerCaveat.RECLUSE in answer.caveats)
    }

    @Test
    fun `clockmaker has no distance without a minion even with an evil traveller`() {
        val game = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Clockmaker),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Scapegoat, alignment = PlayerAlignment.EVIL),
            player(3, RoleProvider.Washerwoman),
            player(4, RoleProvider.Saint),
        )

        val answer = SeatAnswers.forRole(game, RoleProvider.Clockmaker)!!

        assertNull(answer.count)
        assertTrue(AnswerCaveat.NO_PAIR in answer.caveats)
    }

    @Test
    fun `empath counts both alive neighbours and skips an earlier death tonight`() {
        val alive = game(
            GamePhase.SECOND_NIGHT,
            player(0, RoleProvider.Empath),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Chef),
            player(3, RoleProvider.Washerwoman),
            player(4, RoleProvider.Poisoner),
        )
        assertEquals(2, SeatAnswers.forRole(alive, RoleProvider.Empath)!!.count)

        val deadEarlier = game(
            GamePhase.SECOND_NIGHT,
            player(0, RoleProvider.Empath),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Chef),
            player(3, RoleProvider.Washerwoman),
            player(4, RoleProvider.Poisoner, alive = false, deathPhase = GamePhase.SECOND_NIGHT, deathPriority = 50),
        )
        // Poisoner died earlier tonight, so the next alive neighbour is the good Washerwoman.
        assertEquals(1, SeatAnswers.forRole(deadEarlier, RoleProvider.Empath)!!.count)
    }

    @Test
    fun `empath treats a death later in the night as not yet happened`() {
        val deadLater = game(
            GamePhase.SECOND_NIGHT,
            player(0, RoleProvider.Empath),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Chef),
            player(3, RoleProvider.Washerwoman),
            player(4, RoleProvider.Poisoner, alive = false, deathPhase = GamePhase.SECOND_NIGHT, deathPriority = 99),
        )

        // Poisoner acts after the Empath, so the Empath still saw them alive.
        assertEquals(2, SeatAnswers.forRole(deadLater, RoleProvider.Empath)!!.count)
    }

    @Test
    fun `oracle counts only deaths before its place in the night`() {
        val deadLater = game(
            GamePhase.SECOND_NIGHT,
            player(0, RoleProvider.Oracle),
            player(1, RoleProvider.Imp, alive = false, deathPhase = GamePhase.SECOND_NIGHT, deathPriority = 50),
            player(2, RoleProvider.Saint, alive = false, deathPhase = GamePhase.DAY),
            player(3, RoleProvider.Poisoner, alive = false, deathPhase = GamePhase.SECOND_NIGHT, deathPriority = 99),
            player(4, RoleProvider.Washerwoman),
        )

        // Imp died earlier tonight (evil), Saint died before (good), Poisoner is later (not dead yet).
        assertEquals(1, SeatAnswers.forRole(deadLater, RoleProvider.Oracle)!!.count)

        val deadBeforeOracle = game(
            GamePhase.SECOND_NIGHT,
            player(0, RoleProvider.Oracle),
            player(1, RoleProvider.Imp, alive = false, deathPhase = GamePhase.SECOND_NIGHT, deathPriority = 50),
            player(2, RoleProvider.Saint, alive = false, deathPhase = GamePhase.DAY),
            player(3, RoleProvider.Poisoner, alive = false, deathPhase = GamePhase.SECOND_NIGHT, deathPriority = 80),
            player(4, RoleProvider.Washerwoman),
        )
        assertEquals(2, SeatAnswers.forRole(deadBeforeOracle, RoleProvider.Oracle)!!.count)
    }

    @Test
    fun `spy always counts as good`() {
        val chefGame = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Imp),
            player(1, RoleProvider.Spy),
            player(2, RoleProvider.Chef),
            player(3, RoleProvider.Saint),
            player(4, RoleProvider.Washerwoman),
        )
        val chefAnswer = SeatAnswers.forRole(chefGame, RoleProvider.Chef)!!
        // Imp next to the Spy is not an evil pair because the Spy always registers as good.
        assertEquals(0, chefAnswer.count)
        assertTrue(chefAnswer.caveats.isEmpty())

        val clockmakerGame = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Imp),
            player(1, RoleProvider.Clockmaker),
            player(2, RoleProvider.Spy),
            player(3, RoleProvider.Washerwoman),
            player(4, RoleProvider.Saint),
        )
        val clockmakerAnswer = SeatAnswers.forRole(clockmakerGame, RoleProvider.Clockmaker)!!
        // The Spy is not a Minion for the Clockmaker either.
        assertNull(clockmakerAnswer.count)
        assertTrue(AnswerCaveat.NO_PAIR in clockmakerAnswer.caveats)
    }

    @Test
    fun `recluse gives a plus or minus one band`() {
        val game = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Chef),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Recluse),
            player(3, RoleProvider.Saint),
            player(4, RoleProvider.Washerwoman),
        )

        val answer = SeatAnswers.forRole(game, RoleProvider.Chef)!!

        assertEquals(0, answer.count)
        assertEquals(1, answer.variance)
        assertTrue(AnswerCaveat.RECLUSE in answer.caveats)
    }

    @Test
    fun `empath gets the recluse band when the recluse is a neighbour`() {
        val game = game(
            GamePhase.SECOND_NIGHT,
            player(0, RoleProvider.Empath),
            player(1, RoleProvider.Recluse),
            player(2, RoleProvider.Chef),
            player(3, RoleProvider.Imp),
            player(4, RoleProvider.Washerwoman),
        )

        val answer = SeatAnswers.forRole(game, RoleProvider.Empath)!!

        assertEquals(0, answer.count)
        assertEquals(1, answer.variance)
        assertTrue(AnswerCaveat.RECLUSE in answer.caveats)
    }

    @Test
    fun `chef does not get a band when the recluse has only good neighbours`() {
        val game = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Chef),
            player(1, RoleProvider.Saint),
            player(2, RoleProvider.Recluse),
            player(3, RoleProvider.Washerwoman),
            player(4, RoleProvider.Mayor),
        )
        val answer = SeatAnswers.forRole(game, RoleProvider.Chef)!!
        assertEquals(0, answer.variance)
        assertTrue(AnswerCaveat.RECLUSE !in answer.caveats)
    }

    @Test
    fun `empath does not get a band for a distant living recluse`() {
        val game = game(
            GamePhase.SECOND_NIGHT,
            player(0, RoleProvider.Empath),
            player(1, RoleProvider.Chef),
            player(2, RoleProvider.Recluse),
            player(3, RoleProvider.Imp),
            player(4, RoleProvider.Washerwoman),
        )

        val answer = SeatAnswers.forRole(game, RoleProvider.Empath)!!

        assertEquals(0, answer.variance)
        assertTrue(AnswerCaveat.RECLUSE !in answer.caveats)
    }

    @Test
    fun `oracle gets a band only for a dead recluse`() {
        fun answerFor(alive: Boolean) = SeatAnswers.forRole(
            game(
                GamePhase.SECOND_NIGHT,
                player(0, RoleProvider.Oracle),
                player(1, RoleProvider.Recluse, alive = alive, deathPhase = GamePhase.SECOND_NIGHT, deathPriority = 50),
                player(2, RoleProvider.Chef),
                player(3, RoleProvider.Washerwoman),
                player(4, RoleProvider.Saint),
            ),
            RoleProvider.Oracle,
        )!!

        assertEquals(0, answerFor(true).variance)
        assertTrue(AnswerCaveat.RECLUSE !in answerFor(true).caveats)
        assertEquals(1, answerFor(false).variance)
        assertTrue(AnswerCaveat.RECLUSE in answerFor(false).caveats)
    }

    @Test
    fun `alignment override changes the calculated side`() {
        val normal = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Chef),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Saint),
            player(3, RoleProvider.Washerwoman),
            player(4, RoleProvider.Mayor),
        )
        assertEquals(0, SeatAnswers.forRole(normal, RoleProvider.Chef)!!.count)

        val changed = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Chef),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Saint, alignment = PlayerAlignment.EVIL),
            player(3, RoleProvider.Washerwoman),
            player(4, RoleProvider.Mayor),
        )
        assertEquals(1, SeatAnswers.forRole(changed, RoleProvider.Chef)!!.count)

        val spyMadeEvil = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Chef),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Spy, alignment = PlayerAlignment.EVIL),
            player(3, RoleProvider.Washerwoman),
            player(4, RoleProvider.Mayor),
        )
        assertEquals(0, SeatAnswers.forRole(spyMadeEvil, RoleProvider.Chef)!!.count)
    }

    @Test
    fun `impaired holder is reported as a caveat`() {
        val game = game(
            GamePhase.FIRST_NIGHT,
            player(0, RoleProvider.Chef, tokens = listOf(TokenProvider.DrunkDrunk)),
            player(1, RoleProvider.Imp),
            player(2, RoleProvider.Recluse),
            player(3, RoleProvider.Saint),
            player(4, RoleProvider.Washerwoman),
        )

        val answer = SeatAnswers.forRole(game, RoleProvider.Chef)!!

        assertTrue(AnswerCaveat.HOLDER_IMPAIRED in answer.caveats)
        assertTrue(AnswerCaveat.RECLUSE in answer.caveats)
    }

    @Test
    fun `no answer for roles outside the supported list`() {
        val game = game(GamePhase.SECOND_NIGHT, player(0, RoleProvider.Empath))

        assertNull(SeatAnswers.forRole(game, RoleProvider.Mayor))
    }
}
