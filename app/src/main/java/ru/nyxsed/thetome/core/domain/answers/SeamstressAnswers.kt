package ru.nyxsed.thetome.core.domain.answers

import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.models.impairedPlayerIds
import ru.nyxsed.thetome.core.domain.models.isNight

/** [sameAlignment] is null when an unset Traveller or a good Recluse makes the answer uncertain. */
data class SeamstressAnswer(
    val sameAlignment: Boolean?,
    val caveats: Set<AnswerCaveat> = emptySet(),
)

/** The Seamstress learns whether two chosen players are on the same side. */
object SeamstressAnswers {

    fun read(game: GameState, playerIds: List<Int>): SeamstressAnswer? {
        if (!game.currentPhase.isNight) return null
        val ids = playerIds.distinct()
        if (ids.size != 2) return null
        val players = game.players.orEmpty()
        val chosen = ids.mapNotNull { id -> players.find { it.id == id } }
        if (chosen.size != 2) return null

        val holders = players.filter { it.role?.roleName == RoleProvider.Seamstress.roleName }
        val holderId = (holders.firstOrNull { it.isAlive } ?: holders.firstOrNull())?.id
        if (chosen.any { it.id == holderId }) return null

        val caveats = mutableSetOf<AnswerCaveat>()
        val impaired = game.impairedPlayerIds()
        if (holders.any { it.id in impaired }) caveats += AnswerCaveat.HOLDER_IMPAIRED

        if (chosen.any { it.isGoodRecluse() }) caveats += AnswerCaveat.RECLUSE
        if (chosen.any { it.role?.type == RoleType.TRAVELLER && it.alignment == null }) {
            caveats += AnswerCaveat.TRAVELLER_ALIGNMENT_UNKNOWN
        }
        val sides = chosen.map { it.evilOrNull() }
        if (AnswerCaveat.RECLUSE in caveats || sides.any { it == null }) {
            return SeamstressAnswer(sameAlignment = null, caveats = caveats)
        }
        return SeamstressAnswer(sameAlignment = sides[0] == sides[1], caveats = caveats)
    }
}
