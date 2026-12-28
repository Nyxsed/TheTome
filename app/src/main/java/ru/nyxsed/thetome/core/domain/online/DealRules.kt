package ru.nyxsed.thetome.core.domain.online

import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.TokenProvider
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.models.Token
import kotlin.random.Random

/** Why the role of a seat can't be sent to a player yet. */
enum class SeatIssue {
    NO_ROLE,

    /** The Drunk or the Marionette: the Townsfolk they believe to be is not chosen. */
    NEEDS_COVER,

    /** The Lunatic: the Demon they believe to be is not chosen. */
    NEEDS_DEMON,

    /** The Marionette doesn't sit next to the Demon. */
    MARIONETTE_NOT_NEIGHBOR,
}

/**
 * Roles whose player sees something else. The grimoire keeps the same data as in an offline game:
 * the Drunk and the Marionette are a Townsfolk with a reminder token, the Lunatic stays
 * the Lunatic and only [Player.shownRole] differs.
 */
object DealRules {

    private fun Role.isSame(other: Role) = roleName == other.roleName

    /** Roles that are never shown to their player, with the token that marks such a seat. */
    private val coveredRoles: List<Pair<Role, Token>>
        get() = listOf(
            RoleProvider.Drunk to TokenProvider.DrunkDrunk,
            RoleProvider.Marionette to TokenProvider.MarionetteMarionette,
        )

    /** The role that hides behind the seat's Townsfolk, if any. */
    fun hiddenRole(seat: Player): Role? {
        val role = seat.role ?: return null
        if (role.type != RoleType.TOWNSFOLK) return null
        return coveredRoles.firstOrNull { (_, token) -> token in seat.tokens }?.first
    }

    fun isLunatic(seat: Player): Boolean = seat.role?.isSame(RoleProvider.Lunatic) == true

    private fun needsCover(role: Role) = coveredRoles.any { (covered, _) -> covered.isSame(role) }

    /** What the player's phone shows, or null while there is nothing it may show. */
    fun shownRole(seat: Player): Role? {
        val role = seat.role ?: return null
        return when {
            needsCover(role) -> null
            isLunatic(seat) -> seat.shownRole?.takeIf { it.type == RoleType.DEMON }
            else -> role
        }
    }

    /** Seats are a circle in list order. */
    fun neighbors(index: Int, size: Int): Set<Int> =
        if (size < 2) emptySet() else setOf((index - 1 + size) % size, (index + 1) % size)

    private fun isNextToDemon(seats: List<Player>, index: Int): Boolean =
        neighbors(index, seats.size).any { seats[it].role?.type == RoleType.DEMON }

    fun issue(seats: List<Player>, index: Int): SeatIssue? {
        val seat = seats[index]
        val role = seat.role ?: return SeatIssue.NO_ROLE
        val isMarionette = role.isSame(RoleProvider.Marionette) ||
            hiddenRole(seat)?.isSame(RoleProvider.Marionette) == true
        val demonInPlay = seats.any { it.role?.type == RoleType.DEMON }
        return when {
            isMarionette && demonInPlay && !isNextToDemon(seats, index) -> SeatIssue.MARIONETTE_NOT_NEIGHBOR
            needsCover(role) -> SeatIssue.NEEDS_COVER
            isLunatic(seat) && shownRole(seat) == null -> SeatIssue.NEEDS_DEMON
            else -> null
        }
    }

    /** Gives the seat another role by hand. The marks of a covered role leave with the old one. */
    fun withRole(seat: Player, role: Role?): Player {
        val coverTokens = coveredRoles.map { it.second }.toSet()
        val tokens = if (hiddenRole(seat) != null) seat.tokens.filterNot { it in coverTokens } else seat.tokens
        return seat.copy(role = role, tokens = tokens, shownRole = null)
    }

    /**
     * Chosen roles for the seat: those nobody else holds, one copy for every holder. A covered
     * seat holds the role that hides there, not the Townsfolk shown.
     */
    fun freeRoles(seats: List<Player>, index: Int, chosen: List<Role>): List<Role> {
        val free = chosen.toMutableList()
        seats.filterIndexed { i, _ -> i != index }.forEach { seat ->
            val held = hiddenRole(seat) ?: seat.role ?: return@forEach
            val taken = free.indexOfFirst { it.isSame(held) }
            if (taken >= 0) free.removeAt(taken)
        }
        return free.sortedWith(compareBy({ it.type }, { it.roleName }))
    }

    /** Townsfolk the Drunk or the Marionette of this seat may believe to be. */
    fun coverOptions(seats: List<Player>, index: Int, scenery: List<Role>, chosen: List<Role>): List<Role> {
        val taken = seats.filterIndexed { i, _ -> i != index }.mapNotNull { it.role }
        return scenery.filter { candidate ->
            candidate.type == RoleType.TOWNSFOLK &&
                chosen.none { it.isSame(candidate) } &&
                taken.none { it.isSame(candidate) }
        }.distinctBy { it.roleName }
    }

    /** Demons the Lunatic may believe to be. */
    fun demonOptions(scenery: List<Role>): List<Role> =
        scenery.filter { it.type == RoleType.DEMON }.distinctBy { it.roleName }

    /** Puts [cover] on a seat of the Drunk or the Marionette, adding the reminder token. */
    fun withCover(seat: Player, cover: Role): Player {
        val role = seat.role ?: return seat
        val token = coveredRoles.firstOrNull { (covered, _) -> covered.isSame(role) }?.second
        val tokens = if (token != null && token !in seat.tokens) seat.tokens + token else seat.tokens
        return seat.copy(role = cover, tokens = tokens, shownRole = null)
    }

    fun withShownDemon(seat: Player, demon: Role): Player =
        if (isLunatic(seat)) seat.copy(shownRole = demon) else seat

    /**
     * Deals the chosen roles over the seats at random. The Marionette lands next to a Demon.
     * Covers and the Lunatic's Demon are picked at random too, the host can change them.
     * Everything that belonged to the previous deal is removed from the seats.
     * Requires as many roles as seats.
     */
    fun deal(seats: List<Player>, chosen: List<Role>, scenery: List<Role>, random: Random = Random): List<Player> {
        require(seats.size == chosen.size) { "${chosen.size} roles for ${seats.size} seats" }

        val roles = arrange(chosen, random)
        var result = seats.mapIndexed { index, seat ->
            seat.copy(
                role = roles[index],
                shownRole = null,
                tokens = emptyList(),
                isAlive = true,
                deathDay = null,
                deathPhase = null,
                deathPriority = null,
                alignment = null,
                haveGhostVote = true,
            )
        }

        result.indices.forEach { index ->
            val seat = result[index]
            val updated = when {
                needsCover(seat.role!!) ->
                    coverOptions(result, index, scenery, chosen).randomOrNull(random)?.let { withCover(seat, it) }

                isLunatic(seat) -> {
                    val inPlay = chosen.filter { it.type == RoleType.DEMON }
                    inPlay.ifEmpty { demonOptions(scenery) }.randomOrNull(random)?.let { withShownDemon(seat, it) }
                }

                else -> null
            }
            // without a suitable role the seat stays unresolved and blocks sending
            if (updated != null) result = result.toMutableList().apply { this[index] = updated }
        }
        return result
    }

    /** A random order of the roles in which every Marionette, if possible, touches a Demon. */
    private fun arrange(chosen: List<Role>, random: Random): List<Role> {
        val marionettes = chosen.filter { it.isSame(RoleProvider.Marionette) }
        val demon = chosen.filter { it.type == RoleType.DEMON }.randomOrNull(random)
        if (marionettes.isEmpty() || demon == null || chosen.size < 2) return chosen.shuffled(random)

        val places = arrayOfNulls<Role>(chosen.size)
        val demonIndex = random.nextInt(chosen.size)
        places[demonIndex] = demon
        val beside = neighbors(demonIndex, chosen.size).shuffled(random)
        marionettes.zip(beside).forEach { (marionette, index) -> places[index] = marionette }

        val rest = chosen.toMutableList().apply {
            remove(demon)
            repeat(minOf(marionettes.size, beside.size)) { remove(marionettes.first()) }
        }.shuffled(random).iterator()
        return places.map { it ?: rest.next() }
    }

    /** Back to an empty grimoire, names and places stay. */
    fun clearRoles(seats: List<Player>): List<Player> = seats.map {
        Player(id = it.id, name = it.name, role = null, x = it.x, y = it.y, remotePlayerId = it.remotePlayerId)
    }
}
