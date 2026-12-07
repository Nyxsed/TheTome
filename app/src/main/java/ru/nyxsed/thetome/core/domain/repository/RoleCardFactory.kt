package ru.nyxsed.thetome.core.domain.repository

import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.Scenery
import ru.nyxsed.thetome.core.domain.models.online.RoleCard
import ru.nyxsed.thetome.core.domain.models.online.ScriptCard

/** Turns a role into the texts and the icon key the server delivers to a player. */
interface RoleCardFactory {
    /** "ru" or "en": the language of the main texts of [card], the other one goes to its translations. */
    val locale: String

    fun card(role: Role): RoleCard

    fun script(scenery: Scenery): ScriptCard
}
