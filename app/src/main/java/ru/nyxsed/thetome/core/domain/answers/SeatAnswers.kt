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
    /** The Recluse can register as evil: the number may be off by one. */
    RECLUSE,
    /** A Traveller has no chosen alignment yet and is counted as good. */
    TRAVELLER_ALIGNMENT_UNKNOWN,
    /** No Demon or Minion to measure the Clockmaker distance. */
    NO_PAIR,
}

/**
 * A hint by seating: [count] is null when there is nothing to count.
 * [variance] is the ± band shown next to the number (e.g. with a Recluse in play).
 */
data class SeatAnswer(
    val count: Int?,
    val caveats: Set<AnswerCaveat> = emptySet(),
    val variance: Int = 0,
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
        val caveats = caveatsFor(game, role, players)
        if (players.any { it.actualRole()?.type == RoleType.TRAVELLER && it.alignment == null }) {
            // only Travellers actually in the game matter; their alignment is used by the Chef
            // (an evil Traveller counts, a good one does not)
            caveats += AnswerCaveat.TRAVELLER_ALIGNMENT_UNKNOWN
        }
        return SeatAnswer(count, caveats, varianceFor(players))
    }

    /** Shortest clockwise or counterclockwise number of seated players from Demon to Minion. */
    private fun clockmaker(game: GameState, role: Role, players: List<Player>): SeatAnswer {
        val caveats = caveatsFor(game, role, players)
        val n = players.size
        val demons = players.indices.filter { players[it].actualRole()?.type == RoleType.DEMON }
        val minions = players.indices.filter {
            val actual = players[it].actualRole()
            // the Spy always registers as good, so it is not a Minion for the Clockmaker
            actual?.type == RoleType.MINION && actual.roleName != RoleProvider.Spy.roleName
        }
        if (demons.isEmpty() || minions.isEmpty() || n < 2) {
            return SeatAnswer(null, caveats + AnswerCaveat.NO_PAIR, varianceFor(players))
        }
        val distance = demons.flatMap { demon ->
            minions.mapNotNull { minion ->
                val clockwise = (minion - demon + n) % n
                val counterclockwise = (demon - minion + n) % n
                minOf(clockwise, counterclockwise).takeIf { it > 0 }
            }
        }.minOrNull() ?: return SeatAnswer(null, caveats + AnswerCaveat.NO_PAIR, varianceFor(players))
        return SeatAnswer(distance, caveats, varianceFor(players))
    }

    /** Evil players among the nearest alive neighbour on each side. */
    private fun empath(game: GameState, role: Role, players: List<Player>): SeatAnswer? {
        val holders = players.filter { it.role?.roleName == role.roleName }
        val holder = holders.firstOrNull { it.isAlive } ?: holders.firstOrNull() ?: return null
        val holderIndex = players.indexOfFirst { it.id == holder.id }
        val priority = role.nightPriority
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
        val caveats = caveatsFor(game, role, players)
        if (neighbours.any { players[it].actualRole()?.type == RoleType.TRAVELLER && players[it].alignment == null }) {
            caveats += AnswerCaveat.TRAVELLER_ALIGNMENT_UNKNOWN
        }
        return SeatAnswer(count, caveats, varianceFor(players))
    }

    /** Evil players among those dead at the Oracle's point of the night. */
    private fun oracle(game: GameState, role: Role, players: List<Player>): SeatAnswer {
        val priority = role.nightPriority
        val dead = players.filter { it.isDeadAtNight(game, priority) }
        val count = dead.count { it.isEvilForCount() }
        val caveats = caveatsFor(game, role, players)
        if (dead.any { it.actualRole()?.type == RoleType.TRAVELLER && it.alignment == null }) {
            caveats += AnswerCaveat.TRAVELLER_ALIGNMENT_UNKNOWN
        }
        return SeatAnswer(count, caveats, varianceFor(players))
    }

    /** Caveats that do not depend on one particular neighbour: holder state and Recluse in play. */
    private fun caveatsFor(game: GameState, role: Role, players: List<Player>): MutableSet<AnswerCaveat> {
        val caveats = mutableSetOf<AnswerCaveat>()
        val impaired = game.impairedPlayerIds()
        val holders = players.filter { it.role?.roleName == role.roleName }
        if (holders.any { it.id in impaired }) caveats += AnswerCaveat.HOLDER_IMPAIRED
        if (varianceFor(players) > 0) caveats += AnswerCaveat.RECLUSE
        return caveats
    }

    /** The Recluse can register as evil, so the computed number gets a ±1 band. */
    private fun varianceFor(players: List<Player>): Int =
        if (players.any { it.actualRole()?.roleName == recluse }) 1 else 0

    private fun Player.actualRole(): Role? = DealRules.hiddenRole(this) ?: role

    /** Null when the seat is an unnamed Traveller side; treat as good while warning. */
    private fun Player.evilOrNull(): Boolean? {
        val actual = actualRole() ?: return false
        // The Spy always counts as good for information abilities.
        if (actual.roleName == RoleProvider.Spy.roleName) return false
        return when (actual.type) {
            RoleType.DEMON, RoleType.MINION -> true
            RoleType.TOWNSFOLK, RoleType.OUTSIDER, RoleType.FABLED -> false
            RoleType.TRAVELLER -> when (alignment) {
                PlayerAlignment.GOOD -> false
                PlayerAlignment.EVIL -> true
                null -> null
            }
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
