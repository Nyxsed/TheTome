package ru.nyxsed.thetome.core.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.online.RoleCard
import ru.nyxsed.thetome.core.domain.repository.RoleCardFactory
import javax.inject.Inject

class AndroidRoleCardFactory @Inject constructor(
    @ApplicationContext private val context: Context,
) : RoleCardFactory {

    // the same language Android picks for the string resources
    override val locale: String
        get() = if (context.resources.configuration.locales[0].language == "ru") "ru" else "en"

    override fun card(role: Role) = RoleCard(
        // the server keeps a copy of the app's images under the drawable names
        key = context.resources.getResourceEntryName(role.iconRes),
        name = context.getString(role.roleName),
        ability = context.getString(role.ability),
        // a traveller's alignment is the host's secret choice, the app doesn't store it
        team = role.type.name.lowercase(),
    )
}
