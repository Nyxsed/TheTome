package ru.nyxsed.thetome.core.domain.answers

import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.models.impairedPlayerIds
import ru.nyxsed.thetome.core.domain.online.DealRules

enum class FortuneTellerResult {
    YES,
    NO,

    /** A Recluse was chosen without a Demon or red herring: it may or may not register as a Demon. */
    UNCERTAIN,
}

data class FortuneTellerAnswer(
    val result: FortuneTellerResult,
    val caveats: Set<AnswerCaveat> = emptySet(),
)

/** The Fortune Teller's yes/no answer for the two chosen players. */
object FortuneTellerAnswers {

    fun read(game: GameState, playerIds: List<Int>): FortuneTellerAnswer? {
        val ids = playerIds.distinct()
        if (ids.size != 2) return null
        val players = game.players.orEmpty()
        val chosen = ids.mapNotNull { id -> players.find { it.id == id } }
        if (chosen.size != 2) return null

        val caveats = mutableSetOf<AnswerCaveat>()
        val holders = players.filter { it.role?.roleName == RoleProvider.FortuneTeller.roleName }
        val impaired = game.impairedPlayerIds()
        if (holders.any { it.id in impaired }) caveats += AnswerCaveat.HOLDER_IMPAIRED

        val actualRoles = chosen.map { player -> DealRules.hiddenRole(player) ?: player.role }
        // The red herring is a good player marked with the token; it registers as a Demon.
        val hasRedHerring = chosen.any { player ->
            player.tokens.any { it.nameResId == R.string.token_red_herring }
        }
        val hasDemon = actualRoles.any { it?.type == RoleType.DEMON }
        // The Spy always registers as good, and a Spy is a Minion, not a Demon: it never makes "yes".
        if (hasDemon || hasRedHerring) {
            return FortuneTellerAnswer(FortuneTellerResult.YES, caveats)
        }

        val hasRecluse = actualRoles.any { it?.roleName == RoleProvider.Recluse.roleName }
        return if (hasRecluse) {
            caveats += AnswerCaveat.RECLUSE
            FortuneTellerAnswer(FortuneTellerResult.UNCERTAIN, caveats)
        } else {
            FortuneTellerAnswer(FortuneTellerResult.NO, caveats)
        }
    }
}
