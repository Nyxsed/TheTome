package ru.nyxsed.thetome.core.domain.voting

import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Nomination
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.models.VoteOutcome

/** A nomination being marked on the table: first the nominator, then the nominee, then the voters. */
data class VotingDraft(
    val nominatorId: Int? = null,
    val nomineeId: Int? = null,
    val voters: Set<Int> = emptySet(),
    /** The number set by hand; tapping players no longer changes the count then. */
    val manualVotes: Int? = null,
) {
    val votes: Int get() = manualVotes ?: voters.size

    val isVoting: Boolean get() = nomineeId != null

    fun tap(playerId: Int): VotingDraft = when {
        nominatorId == null -> copy(nominatorId = playerId)
        nomineeId == null -> copy(nomineeId = playerId)
        playerId in voters -> copy(voters = voters - playerId)
        else -> copy(voters = voters + playerId)
    }

    fun adjust(delta: Int): VotingDraft = copy(manualVotes = (votes + delta).coerceAtLeast(0))
}

/** Breaking a rule is only warned about: roles change the rules. */
enum class VotingWarning {
    DEAD_NOMINATOR,
    ALREADY_NOMINATED,
    ALREADY_WAS_NOMINATED,
    NO_GHOST_VOTE,
}

/**
 * Nominations and votes by the official rules: an execution takes at least half of the living and
 * more votes than any other nominee of the day, an exile takes half of all players.
 */
object VotingRules {

    fun today(game: GameState): List<Nomination> = game.nominations.filter { it.day == game.currentDay }

    fun isExile(game: GameState, nomineeId: Int?): Boolean =
        game.player(nomineeId)?.role?.type == RoleType.TRAVELLER

    fun required(game: GameState, isExile: Boolean): Int {
        val players = game.players.orEmpty()
        val count = if (isExile) players.size else players.count { it.isAlive }
        return ((count + 1) / 2).coerceAtLeast(1)
    }

    /** The nomination whose nominee is to be executed, null on a tie or when nobody has enough. */
    fun onBlock(game: GameState): Nomination? {
        val executions = today(game).filterNot { it.isExile }
        if (executions.any { it.executed }) return null
        val passed = executions.filter { it.passed }
        val most = passed.maxOfOrNull { it.votes } ?: return null
        return passed.singleOrNull { it.votes == most }?.takeIf { it.nomineeId != Nomination.GONE }
    }

    /** Travellers voted out but still at the table. */
    fun pendingExiles(game: GameState): List<Nomination> = today(game).filter {
        it.isExile && it.passed && !it.executed && game.player(it.nomineeId)?.isAlive == true
    }

    fun outcome(game: GameState, nomination: Nomination): VoteOutcome {
        if (nomination.isExile) {
            return if (nomination.passed) VoteOutcome.EXILE_PASSED else VoteOutcome.EXILE_FAILED
        }
        val most = today(game).filter { !it.isExile && it.passed }.maxOfOrNull { it.votes }
        return when {
            !nomination.passed || most == null || nomination.votes < most -> VoteOutcome.NOT_ENOUGH
            today(game).count { !it.isExile && it.votes == most } == 1 -> VoteOutcome.ON_BLOCK
            else -> VoteOutcome.TIE
        }
    }

    fun warnings(game: GameState, draft: VotingDraft): List<VotingWarning> {
        // anyone may call for an exile, as often as they like, and everyone may vote
        if (isExile(game, draft.nomineeId)) return emptyList()
        val earlier = today(game).filterNot { it.isExile }
        return buildList {
            if (game.player(draft.nominatorId)?.isAlive == false) add(VotingWarning.DEAD_NOMINATOR)
            if (earlier.any { it.nominatorId == draft.nominatorId }) add(VotingWarning.ALREADY_NOMINATED)
            if (earlier.any { it.nomineeId == draft.nomineeId }) add(VotingWarning.ALREADY_WAS_NOMINATED)
            if (draft.voters.any { id -> game.player(id)?.let { !it.isAlive && !it.haveGhostVote } == true }) {
                add(VotingWarning.NO_GHOST_VOTE)
            }
        }
    }

    /** The game with the vote written down and the ghost votes of the dead voters spent. */
    fun finish(game: GameState, draft: VotingDraft): GameState {
        val nominatorId = draft.nominatorId ?: return game
        val nomineeId = draft.nomineeId ?: return game
        if (game.currentPhase != GamePhase.DAY) return game
        val isExile = isExile(game, nomineeId)
        val nomination = Nomination(
            id = (game.nominations.maxOfOrNull { it.id } ?: 0) + 1,
            day = game.currentDay,
            nominatorId = nominatorId,
            nomineeId = nomineeId,
            votes = draft.votes,
            required = required(game, isExile),
            isExile = isExile,
        )
        // supporting an exile is not a vote and costs nothing
        val players =
            if (isExile) game.players
            else game.players?.map {
                if (!it.isAlive && it.id in draft.voters) it.copy(haveGhostVote = false) else it
            }
        return game.copy(players = players, nominations = game.nominations + nomination)
    }

    /** Executes or exiles the nominee. The dead can be executed too, they just stay dead. */
    fun execute(game: GameState, nominationId: Int): GameState {
        val nomination = game.nominations.find { it.id == nominationId } ?: return game
        return game.copy(
            nominations = game.nominations.map { if (it.id == nominationId) it.copy(executed = true) else it },
            players = game.players?.map {
                if (it.id == nomination.nomineeId && it.isAlive) {
                    it.copy(
                        isAlive = false,
                        deathDay = game.currentDay,
                        deathPhase = game.currentPhase,
                        deathPriority = null,
                    )
                } else it
            },
        )
    }

    /** Keeps the nominations pointing at the same players when the seats get new numbers. */
    fun renumber(nominations: List<Nomination>, newIds: Map<Int, Int>): List<Nomination> = nominations.map {
        it.copy(
            nominatorId = newIds[it.nominatorId] ?: Nomination.GONE,
            nomineeId = newIds[it.nomineeId] ?: Nomination.GONE,
        )
    }

    private fun GameState.player(id: Int?): Player? = players?.find { it.id == id }
}
