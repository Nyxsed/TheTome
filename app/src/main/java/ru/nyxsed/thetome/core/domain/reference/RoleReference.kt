package ru.nyxsed.thetome.core.domain.reference

import ru.nyxsed.thetome.core.data.JinxProvider
import ru.nyxsed.thetome.core.domain.models.Jinx
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.models.Scenery

/** Searching and filtering for the role reference. */
object RoleReference {

    fun filter(
        roles: List<Role>,
        query: String,
        type: RoleType?,
        scenery: Scenery?,
        nameOf: (Role) -> String,
        abilityOf: (Role) -> String,
    ): List<Role> {
        val needle = query.trim()
        return roles.filter { role ->
            (type == null || role.type == type) &&
                (scenery == null || scenery.roles.any { it.roleName == role.roleName }) &&
                (needle.isEmpty() ||
                    nameOf(role).contains(needle, ignoreCase = true) ||
                    abilityOf(role).contains(needle, ignoreCase = true))
        }
    }

    fun jinxesFor(role: Role, allJinxes: List<Jinx> = JinxProvider.allJinxes): List<Jinx> =
        allJinxes.filter { jinx -> jinx.roles.any { it.roleName == role.roleName } }
}
