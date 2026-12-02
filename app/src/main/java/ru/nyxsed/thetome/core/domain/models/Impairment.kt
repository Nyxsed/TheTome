package ru.nyxsed.thetome.core.domain.models

import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.data.RoleProvider

/**
 * Ids of the players who are drunk or poisoned. The state follows from the reminder tokens,
 * the storyteller marks nothing else. A sober token outweighs the others.
 */
fun GameState.impairedPlayerIds(): Set<Int> {
    val players = players.orEmpty()
    val everyoneIsDrunk = (players + listOfNotNull(fabled))
        .any { it.has(R.string.token_everyone_is_drunk) }

    return players.filter { player ->
        // the Minstrel leaves themselves and the travellers sober
        val drunkWithEveryone = everyoneIsDrunk &&
            player.role?.roleName != RoleProvider.Minstrel.roleName &&
            player.role?.type != RoleType.TRAVELLER
        !player.has(R.string.token_sober) &&
            (drunkWithEveryone || player.has(R.string.token_drunk) || player.has(R.string.token_poison))
    }.map { it.id }.toSet()
}

private fun Player.has(nameResId: Int) = tokens.any { it.nameResId == nameResId }
