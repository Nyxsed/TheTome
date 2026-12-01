package ru.nyxsed.thetome.core.domain.repository

import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.online.RoleCard

/** Turns a role into the texts and the icon key the server delivers to a player. */
interface RoleCardFactory {
    /** "ru" or "en": the language of the texts of [card]. */
    val locale: String

    fun card(role: Role): RoleCard
}
