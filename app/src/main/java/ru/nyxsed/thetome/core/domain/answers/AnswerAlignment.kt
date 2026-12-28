package ru.nyxsed.thetome.core.domain.answers

import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.PlayerAlignment
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.online.DealRules

/** The role the player really has, including the Drunk's and Marionette's hidden role. */
internal fun Player.actualRole(): Role? = DealRules.hiddenRole(this) ?: role

internal fun Player.isRecluse(): Boolean = actualRole()?.roleName == RoleProvider.Recluse.roleName

/**
 * True/evil, false/good, null when a Traveller side has not been chosen.
 * The Spy always counts as good; an explicitly chosen alignment overrides the printed role.
 */
internal fun Player.evilOrNull(): Boolean? {
    val actual = actualRole() ?: return false
    if (actual.roleName == RoleProvider.Spy.roleName) return false
    alignment?.let { return it == PlayerAlignment.EVIL }
    return when (actual.type) {
        RoleType.DEMON, RoleType.MINION -> true
        RoleType.TOWNSFOLK, RoleType.OUTSIDER, RoleType.FABLED -> false
        RoleType.TRAVELLER -> null
    }
}

/** A Recluse that is actually good can register as evil and affect answers. */
internal fun Player.isGoodRecluse(): Boolean = isRecluse() && evilOrNull() != true
