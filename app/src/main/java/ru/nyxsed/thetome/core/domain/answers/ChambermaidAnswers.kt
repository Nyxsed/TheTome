package ru.nyxsed.thetome.core.domain.answers

import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.impairedPlayerIds
import ru.nyxsed.thetome.core.domain.models.isNight

/** The Chambermaid's count of how many of two alive players woke tonight. */
object ChambermaidAnswers {

    fun read(game: GameState, playerIds: List<Int>): SeatAnswer? {
        if (!game.currentPhase.isNight) return null
        val ids = playerIds.distinct()
        if (ids.size != 2) return null
        val players = game.players.orEmpty()
        val chosen = ids.mapNotNull { id -> players.find { it.id == id } }
        if (chosen.size != 2) return null

        val holders = players.filter { it.role?.roleName == RoleProvider.Chambermaid.roleName }
        val holderId = (holders.firstOrNull { it.isAlive } ?: holders.firstOrNull())?.id
        if (chosen.any { it.id == holderId || !it.isAlive }) return null

        val caveats = mutableSetOf<AnswerCaveat>()
        val impaired = game.impairedPlayerIds()
        if (holders.any { it.id in impaired }) caveats += AnswerCaveat.HOLDER_IMPAIRED

        val role = RoleProvider.Chambermaid
        val priority = role.priorityFor(game.currentPhase)
        // Only actions before the Chambermaid's place in the night have happened yet.
        val wokeTonight = game.nightActions
            .filter {
                it.day == game.currentDay &&
                    it.phase == game.currentPhase &&
                    it.role != null &&
                    it.actorId != null &&
                    (it.priority ?: Int.MAX_VALUE) <= priority
            }
            .mapNotNull { it.actorId }
            .toSet()
        val count = chosen.count { it.id in wokeTonight }
        return SeatAnswer(count, caveats)
    }
}
