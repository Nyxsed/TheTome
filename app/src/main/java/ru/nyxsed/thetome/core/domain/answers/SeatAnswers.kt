package ru.nyxsed.thetome.core.domain.answers

import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.PlayerAlignment
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.models.impairedPlayerIds
import ru.nyxsed.thetome.core.domain.models.isNight
import ru.nyxsed.thetome.core.domain.online.DealRules

/** Why a computed answer may differ from what the Storyteller should say. */
enum class AnswerCaveat {
    /** The holder is drunk or poisoned: the answer can be anything. */
    HOLDER_IMPAIRED,
    /** The Recluse can register as evil in a way that affects this answer: ±1. */
    RECLUSE,
    /** A Traveller has no chosen alignment yet and is counted as good. */
    TRAVELLER_ALIGNMENT_UNKNOWN,
    /** No Demon or Minion to measure the Clockmaker distance. */
    NO_PAIR,
}

/**
 * A hint by seating: [count] is null when there is nothing to count.
 * [variance] is the ± band shown next to the number (e.g. with a Recluse in play).
 * [range] is used instead of [variance] when the possible answers are not symmetric (Clockmaker).
 */
data class SeatAnswer(
    val count: Int?,
    val caveats: Set<AnswerCaveat> = emptySet(),
    val variance: Int = 0,
    val range: IntRange? = null,
)

/**
 * Answers for information roles computed from the current seating and actual roles.
 * Only a hint: the Storyteller decides what the player is told.
 */
object SeatAnswers {

    private val recluse = RoleProvider.Recluse.roleName

    fun forCurrentAction(game: GameState): SeatAnswer? {
        val role = game.currentAction?.role ?: return null
        return forRole(game, role)
    }

    fun forRole(game: GameState, role: Role): SeatAnswer? {
        val phase = game.currentPhase
        val players = game.players.orEmpty()
        return when (role.roleName) {
            RoleProvider.Chef.roleName ->
                if (phase == GamePhase.FIRST_NIGHT) chef(game, role, players) else null

            RoleProvider.Clockmaker.roleName ->
                if (phase == GamePhase.FIRST_NIGHT) clockmaker(game, role, players) else null

            RoleProvider.Empath.roleName ->
                if (phase == GamePhase.FIRST_NIGHT || phase == GamePhase.SECOND_NIGHT) {
                    empath(game, role, players)
                } else {
                    null
                }

            RoleProvider.Oracle.roleName ->
                if (phase == GamePhase.SECOND_NIGHT) oracle(game, role, players) else null

            else -> null
        }
    }

    /** Pairs of neighbouring evil players, including the pair across the circle's seam. */
    private fun chef(game: GameState, role: Role, players: List<Player>): SeatAnswer {
        val n = players.size
        val pairs = buildSet {
            if (n >= 2) {
                for (i in 0 until n) {
                    val j = (i + 1) % n
                    if (i != j) add(minOf(i, j) to maxOf(i, j))
                }
            }
        }
        val count = pairs.count { (a, b) -> players[a].isEvilForCount() && players[b].isEvilForCount() }
        val caveats = baseCaveats(game, role, players)
        if (players.any { it.actualRole()?.type == RoleType.TRAVELLER && it.alignment == null }) {
            // only Travellers actually in the game matter; their alignment is used by the Chef
            // (an evil Traveller counts, a good one does not)
            caveats += AnswerCaveat.TRAVELLER_ALIGNMENT_UNKNOWN
        }
        // The Recluse only changes the count if it has an evil neighbour to pair with.
        val recluseCanPair = players.indices.any { index ->
            players[index].isGoodRecluse() && neighboursOf(index, n).any { players[it].isEvilForCount() }
        }
        val variance = if (recluseCanPair) 1 else 0
        if (variance > 0) caveats += AnswerCaveat.RECLUSE
        return SeatAnswer(count, caveats, variance)
    }

    /** Shortest clockwise or counterclockwise number of seated players from Demon to Minion. */
    private fun clockmaker(game: GameState, role: Role, players: List<Player>): SeatAnswer {
        val caveats = baseCaveats(game, role, players)
        val n = players.size
        if (n < 2) return SeatAnswer(null, caveats + AnswerCaveat.NO_PAIR)
        val demons = players.indices.filter { players[it].actualRole()?.type == RoleType.DEMON }
        val minions = players.indices.filter {
            val actual = players[it].actualRole()
            // the Spy always registers as good, so it is not a Minion for the Clockmaker
            actual?.type == RoleType.MINION && actual.roleName != RoleProvider.Spy.roleName
        }
        val recluses = players.indices.filter { players[it].isRecluse() }
        val candidates = mutableSetOf<Int>()

        fun distance(a: Int, b: Int): Int {
            if (a == b) return 0
            val clockwise = (b - a + n) % n
            val counterclockwise = (a - b + n) % n
            return minOf(clockwise, counterclockwise)
        }

        // The actual answer without any special registration.
        demons.flatMap { demon -> minions.map { minion -> distance(demon, minion) } }
            .filter { it > 0 }
            .minOrNull()
            ?.let(candidates::add)

        // The Recluse registers as a Minion: the Demon's nearest Minion may be closer.
        if (demons.isNotEmpty() && recluses.isNotEmpty()) {
            demons.map { demon ->
                val actual = minions.map { minion -> distance(demon, minion) }.filter { it > 0 }.minOrNull()
                val asMinion = recluses.map { recluse -> distance(demon, recluse) }.filter { it > 0 }.minOrNull()
                listOfNotNull(actual, asMinion).minOrNull()
            }.filterNotNull().filter { it > 0 }.minOrNull()?.let(candidates::add)
        }

        // The Recluse registers as the Demon: the Clockmaker measures from its seat instead.
        if (minions.isNotEmpty() && recluses.isNotEmpty()) {
            recluses.forEach { recluse ->
                minions.map { minion -> distance(recluse, minion) }
                    .filter { it > 0 }
                    .minOrNull()
                    ?.let(candidates::add)
            }
        }

        if (candidates.isEmpty()) {
            return SeatAnswer(null, caveats + AnswerCaveat.NO_PAIR)
        }
        val min = candidates.min()
        val max = candidates.max()
        if (recluses.isNotEmpty() && min != max) {
            caveats += AnswerCaveat.RECLUSE
            return SeatAnswer(count = min, caveats = caveats, range = min..max)
        }
        return SeatAnswer(count = min, caveats = caveats)
    }

    /** Evil players among the nearest alive neighbour on each side. */
    private fun empath(game: GameState, role: Role, players: List<Player>): SeatAnswer? {
        val holders = players.filter { it.role?.roleName == role.roleName }
        val holder = holders.firstOrNull { it.isAlive } ?: holders.firstOrNull() ?: return null
        val holderIndex = players.indexOfFirst { it.id == holder.id }
        val priority = role.priorityFor(game.currentPhase)
        val alive = players.indices.filter { players[it].isAliveAtNight(game, priority) }
        val position = alive.indexOf(holderIndex)
        if (position < 0) return null
        val neighbours = if (alive.size <= 1) {
            emptySet()
        } else {
            setOf(
                alive[(position - 1 + alive.size) % alive.size],
                alive[(position + 1) % alive.size],
            ) - holderIndex
        }
        val count = neighbours.count { players[it].isEvilForCount() }
        val caveats = baseCaveats(game, role, players)
        if (neighbours.any { players[it].actualRole()?.type == RoleType.TRAVELLER && players[it].alignment == null }) {
            caveats += AnswerCaveat.TRAVELLER_ALIGNMENT_UNKNOWN
        }
        // Only a Recluse among the two neighbours can change what the Empath sees.
        val variance = if (neighbours.any { players[it].isGoodRecluse() }) 1 else 0
        if (variance > 0) caveats += AnswerCaveat.RECLUSE
        return SeatAnswer(count, caveats, variance)
    }

    /** Evil players among those dead at the Oracle's point of the night. */
    private fun oracle(game: GameState, role: Role, players: List<Player>): SeatAnswer {
        val priority = role.priorityFor(game.currentPhase)
        val dead = players.filter { it.isDeadAtNight(game, priority) }
        val count = dead.count { it.isEvilForCount() }
        val caveats = baseCaveats(game, role, players)
        if (dead.any { it.actualRole()?.type == RoleType.TRAVELLER && it.alignment == null }) {
            caveats += AnswerCaveat.TRAVELLER_ALIGNMENT_UNKNOWN
        }
        // Only a dead Recluse can add one to the Oracle's count.
        val variance = if (dead.any { it.isGoodRecluse() }) 1 else 0
        if (variance > 0) caveats += AnswerCaveat.RECLUSE
        return SeatAnswer(count, caveats, variance)
    }

    /** Caveats that do not depend on one particular seat: holder state. */
    private fun baseCaveats(game: GameState, role: Role, players: List<Player>): MutableSet<AnswerCaveat> {
        val caveats = mutableSetOf<AnswerCaveat>()
        val impaired = game.impairedPlayerIds()
        val holders = players.filter { it.role?.roleName == role.roleName }
        if (holders.any { it.id in impaired }) caveats += AnswerCaveat.HOLDER_IMPAIRED
        return caveats
    }

    private fun neighboursOf(index: Int, size: Int): List<Int> {
        if (size < 2) return emptyList()
        return listOf((index - 1 + size) % size, (index + 1) % size).distinct()
    }

    private fun Player.actualRole(): Role? = DealRules.hiddenRole(this) ?: role

    private fun Player.isRecluse(): Boolean = actualRole()?.roleName == recluse

    /** A Recluse that is actually good can register as evil and affect the answer. */
    private fun Player.isGoodRecluse(): Boolean = isRecluse() && evilOrNull() != true

    /** Null when the seat is an unnamed Traveller side; treat as good while warning. */
    private fun Player.evilOrNull(): Boolean? {
        val actual = actualRole() ?: return false
        // The Spy always counts as good for information abilities.
        if (actual.roleName == RoleProvider.Spy.roleName) return false
        // An alignment chosen by hand (Traveller or a changed alignment) overrides the printed role.
        alignment?.let { return it == PlayerAlignment.EVIL }
        return when (actual.type) {
            RoleType.DEMON, RoleType.MINION -> true
            RoleType.TOWNSFOLK, RoleType.OUTSIDER, RoleType.FABLED -> false
            RoleType.TRAVELLER -> null
        }
    }

    private fun Player.isEvilForCount(): Boolean = evilOrNull() ?: false

    /** Was this player dead at [priority] of the current night? Deaths later tonight are not yet. */
    private fun Player.isDeadAtNight(game: GameState, priority: Int): Boolean {
        if (isAlive) return false
        if (!game.currentPhase.isNight) return true
        val sameNight = deathPhase == game.currentPhase && deathDay == game.currentDay
        if (sameNight && deathPriority != null && deathPriority > priority) return false
        return true
    }

    private fun Player.isAliveAtNight(game: GameState, priority: Int): Boolean =
        !isDeadAtNight(game, priority)
}
