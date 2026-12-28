package ru.nyxsed.thetome.core.domain.voting

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.domain.journal.Journal
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.JournalEvent
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.VoteOutcome

class VotingRulesTest {

    private val start = GameState(
        players = List(5) { Player(id = it, name = "P$it", role = null) },
        currentPhase = GamePhase.DAY,
        currentDay = 1,
    )

    private fun GameState.vote(nominator: Int, nominee: Int, votes: Int) =
        VotingRules.finish(this, VotingDraft(nominator, nominee, manualVotes = votes))

    @Test
    fun `half of the living puts on the block`() {
        assertNull(VotingRules.onBlock(start.vote(0, 1, 2)))
        assertEquals(1, VotingRules.onBlock(start.vote(0, 1, 3))?.nomineeId)
    }

    @Test
    fun `a tie clears the block until someone gets more`() {
        val tie = start.vote(0, 1, 3).vote(1, 2, 3)

        assertNull(VotingRules.onBlock(tie))
        assertEquals(VoteOutcome.TIE, VotingRules.outcome(tie, tie.nominations.last()))
        assertEquals(3, VotingRules.onBlock(tie.vote(2, 3, 4))?.nomineeId)
    }

    @Test
    fun `living travellers count toward the execution threshold`() {
        val players = start.players!!.toMutableList()
        players[4] = players[4].copy(role = RoleProvider.Scapegoat)
        val game = start.copy(players = players)

        // 5 living players including a Traveller need 3 votes, not 2.
        assertEquals(3, VotingRules.required(game, isExile = false))
    }

    @Test
    fun `a dead voter spends the ghost vote`() {
        val game = start.copy(players = start.players!!.map { if (it.id == 4) it.copy(isAlive = false) else it })
        val after = VotingRules.finish(game, VotingDraft(0, 1, voters = setOf(2, 4)))

        assertEquals(false, after.players!![4].haveGhostVote)
        assertEquals(true, after.players!![2].haveGhostVote)
        assertEquals(2, after.nominations.single().votes)
    }

    @Test
    fun `a number set by hand is not changed by taps`() {
        val draft = VotingDraft(0, 1).tap(2).adjust(+1).adjust(+1).tap(3)

        assertEquals(3, draft.votes)
        assertEquals(setOf(2, 3), draft.voters)
    }

    @Test
    fun `a second nomination is warned about`() {
        val game = start.vote(0, 1, 0)

        assertEquals(
            listOf(VotingWarning.ALREADY_NOMINATED, VotingWarning.ALREADY_WAS_NOMINATED),
            VotingRules.warnings(game, VotingDraft(0, 1)),
        )
    }

    @Test
    fun `an execution kills and ends the block`() {
        val game = start.vote(0, 1, 3)
        val after = VotingRules.execute(game, game.nominations.single().id)

        assertEquals(false, after.players!![1].isAlive)
        assertNull(VotingRules.onBlock(after))
    }

    @Test
    fun `the journal gets the vote and the execution, and loses them with undo`() {
        val voted = Journal.record(start, start.vote(0, 1, 3))
        val executed = Journal.record(voted, VotingRules.execute(voted, 1))

        assertEquals(VoteOutcome.ON_BLOCK, voted.journal.single().outcome)
        assertEquals(
            listOf(JournalEvent.NOMINATION, JournalEvent.EXECUTION, JournalEvent.DEATH),
            executed.journal.map { it.event },
        )
        assertEquals(0, Journal.record(voted, start, isUndo = true).journal.size)
    }
}
