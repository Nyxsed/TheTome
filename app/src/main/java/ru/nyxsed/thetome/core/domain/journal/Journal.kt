package ru.nyxsed.thetome.core.domain.journal

import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.JournalEntry
import ru.nyxsed.thetome.core.domain.models.JournalEvent
import ru.nyxsed.thetome.core.domain.models.JournalSubject
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Token
import ru.nyxsed.thetome.core.domain.voting.VotingRules

/**
 * Writes the journal from the difference between the stored game and the one being saved,
 * so no way of changing the game can be missed.
 */
object Journal {

    /**
     * [new] with the journal continued from [old]. The journal [new] came with is ignored: a screen
     * may hold an outdated copy. Another [GameState.gameId] starts an empty journal.
     *
     * A change taken back within the same phase leaves no trace. With [isUndo] that holds for
     * a change of any phase.
     */
    fun record(old: GameState?, new: GameState, isUndo: Boolean = false): GameState {
        if (old == null || old.gameId != new.gameId) return new.copy(journal = emptyList())

        val oldPlayers = old.players.orEmpty()
        val newPlayers = new.players.orEmpty()
        val removed = if (newPlayers.size == oldPlayers.size - 1) extraSeat(oldPlayers, newPlayers) else null
        val inserted = if (newPlayers.size == oldPlayers.size + 1) extraSeat(newPlayers, oldPlayers) else null

        val journal = old.journal.toMutableList()
        fun add(entry: JournalEntry) = merge(journal, entry, isUndo)
        fun entry(event: JournalEvent, player: Player? = null) =
            JournalEntry(event, new.currentDay, new.currentPhase, player?.let { subject(it) })

        // seats after a removed or inserted one change their numbers
        if (removed != null) {
            val id = oldPlayers[removed].id
            add(entry(JournalEvent.PLAYER_REMOVED, oldPlayers[removed]))
            journal.renumber { if (it == id) JournalSubject.GONE else if (it > id) it - 1 else it }
        }
        if (inserted != null) {
            val id = newPlayers[inserted].id
            journal.renumber { if (it >= id) it + 1 else it }
            add(entry(JournalEvent.PLAYER_ADDED, newPlayers[inserted]))
        }

        // votes go before the deaths they lead to
        val oldVotes = old.nominations.associateBy { it.id }
        val newVoteIds = new.nominations.map { it.id }.toSet()
        journal.removeAll { it.nominationId != null && it.nominationId !in newVoteIds }
        new.nominations.forEach { vote ->
            fun seat(id: Int) = newPlayers.find { it.id == id }?.let { subject(it) }
            fun voteEntry(event: JournalEvent, who: Int) =
                entry(event).copy(subject = seat(who), nominationId = vote.id, isExile = vote.isExile)

            val before = oldVotes[vote.id]
            if (before == null) {
                journal.add(
                    voteEntry(JournalEvent.NOMINATION, vote.nominatorId).copy(
                        target = seat(vote.nomineeId),
                        votes = vote.votes,
                        required = vote.required,
                        outcome = VotingRules.outcome(new, vote),
                    )
                )
            }
            if (vote.executed && before?.executed != true) {
                journal.add(voteEntry(JournalEvent.EXECUTION, vote.nomineeId))
            } else if (!vote.executed && before?.executed == true) {
                journal.removeAll { it.event == JournalEvent.EXECUTION && it.nominationId == vote.id }
            }
        }

        // pairs of the same player before and after, found by the number in the shorter list
        val longer = if (inserted != null) newPlayers else oldPlayers
        val skipped = inserted ?: removed
        val kept = if (skipped != null) longer.filterIndexed { index, _ -> index != skipped } else longer
        val befores = if (inserted != null) oldPlayers else kept
        val afters = if (inserted != null) kept else newPlayers
        val seats = if (skipped != null) {
            befores.zip(afters)
        } else {
            val byId = befores.associateBy { it.id }
            afters.mapNotNull { now -> byId[now.id]?.let { it to now } }
        }
        val fabled = old.fabled?.let { was -> new.fabled?.let { was to it } }

        (seats + listOfNotNull(fabled)).forEach { (was, now) ->
            if (was.role != now.role) {
                add(entry(JournalEvent.ROLE, now).copy(oldRole = was.role, newRole = now.role))
            }
            // naming a free seat is setting the table up, not an event of the game
            if (was.name != now.name && !was.name.isNullOrBlank()) {
                add(entry(JournalEvent.RENAME, now).copy(oldName = was.name))
            }
            if (was.isAlive != now.isAlive) {
                add(entry(if (now.isAlive) JournalEvent.REVIVAL else JournalEvent.DEATH, now))
            }
            if (was.haveGhostVote != now.haveGhostVote) {
                val event = if (now.haveGhostVote) JournalEvent.GHOST_VOTE_RETURNED else JournalEvent.GHOST_VOTE_SPENT
                add(entry(event, now))
            }
            was.tokens.without(now.tokens).forEach {
                add(entry(JournalEvent.TOKEN_REMOVED, now).copy(token = it, author = author(new, it)))
            }
            now.tokens.without(was.tokens).forEach {
                add(entry(JournalEvent.TOKEN_ADDED, now).copy(token = it, author = author(new, it)))
            }
        }

        if (old.demonBluffs != new.demonBluffs) {
            add(entry(JournalEvent.BLUFFS).copy(oldBluffs = old.demonBluffs, newBluffs = new.demonBluffs))
        }

        return new.copy(journal = journal)
    }

    /** What is left after taking away one equal token for each of [other]. */
    private fun List<Token>.without(other: List<Token>): List<Token> =
        toMutableList().also { rest -> other.forEach { rest.remove(it) } }

    /** The place in [longer] of the seat that [shorter] doesn't have. */
    private fun extraSeat(longer: List<Player>, shorter: List<Player>): Int =
        shorter.indices.firstOrNull { longer[it].copy(id = 0) != shorter[it].copy(id = 0) } ?: longer.lastIndex

    private fun subject(player: Player) = JournalSubject(player.id, player.name, player.role)

    private fun author(game: GameState, token: Token) =
        (game.players.orEmpty().mapNotNull { it.role } + game.chosenRoles.orEmpty() + game.scenery?.roles.orEmpty())
            .firstOrNull { token in it.tokens }

    private fun MutableList<JournalEntry>.renumber(newId: (Int) -> Int) {
        fun JournalSubject.moved() =
            if (playerId == JournalSubject.FABLED || playerId == JournalSubject.GONE) this
            else copy(playerId = newId(playerId))
        indices.forEach { index ->
            val entry = this[index]
            this[index] = entry.copy(subject = entry.subject?.moved(), target = entry.target?.moved())
        }
    }

    private fun opposite(event: JournalEvent): JournalEvent? = when (event) {
        JournalEvent.DEATH -> JournalEvent.REVIVAL
        JournalEvent.REVIVAL -> JournalEvent.DEATH
        JournalEvent.GHOST_VOTE_SPENT -> JournalEvent.GHOST_VOTE_RETURNED
        JournalEvent.GHOST_VOTE_RETURNED -> JournalEvent.GHOST_VOTE_SPENT
        JournalEvent.TOKEN_ADDED -> JournalEvent.TOKEN_REMOVED
        JournalEvent.TOKEN_REMOVED -> JournalEvent.TOKEN_ADDED
        JournalEvent.PLAYER_ADDED -> JournalEvent.PLAYER_REMOVED
        JournalEvent.PLAYER_REMOVED -> JournalEvent.PLAYER_ADDED
        JournalEvent.RENAME, JournalEvent.ROLE, JournalEvent.BLUFFS,
        JournalEvent.NOMINATION, JournalEvent.EXECUTION -> null
    }

    /** Adds [entry], or folds it into an earlier one about the same thing. */
    private fun merge(journal: MutableList<JournalEntry>, entry: JournalEntry, isUndo: Boolean) {
        val index = journal.indexOfLast { earlier ->
            (isUndo || earlier.day == entry.day && earlier.phase == entry.phase) &&
                (earlier.event == entry.event || earlier.event == opposite(entry.event)) &&
                earlier.token == entry.token &&
                sameSubject(earlier, entry)
        }
        if (index < 0) {
            journal.add(entry)
            return
        }
        val earlier = journal[index]
        when {
            earlier.event == opposite(entry.event) -> journal.removeAt(index)

            entry.event == JournalEvent.ROLE ->
                if (earlier.oldRole == entry.newRole) journal.removeAt(index)
                else journal[index] = earlier.copy(subject = entry.subject, newRole = entry.newRole)

            entry.event == JournalEvent.RENAME ->
                if (earlier.oldName == entry.subject?.name) journal.removeAt(index)
                else journal[index] = earlier.copy(subject = entry.subject)

            entry.event == JournalEvent.BLUFFS ->
                if (earlier.oldBluffs == entry.newBluffs) journal.removeAt(index)
                else journal[index] = earlier.copy(newBluffs = entry.newBluffs)

            // a second token of the same kind and the like
            else -> journal.add(entry)
        }
    }

    private fun sameSubject(a: JournalEntry, b: JournalEntry): Boolean {
        // a removed seat has no number any more, only who sat there tells them apart
        if (b.event == JournalEvent.PLAYER_ADDED || b.event == JournalEvent.PLAYER_REMOVED) {
            return a.subject?.name == b.subject?.name && a.subject?.role == b.subject?.role
        }
        return a.subject?.playerId == b.subject?.playerId
    }
}
