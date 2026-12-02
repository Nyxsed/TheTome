package ru.nyxsed.thetome.features.settings.presentation

import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.models.Scenery

data class SettingsState(
    val selectedScenery: Scenery? = null,
    val playerCount: Int = 5,
    val players: List<Player>? = emptyList(),
    val roleDistribution: Map<RoleType, Int> = emptyMap(),
    val chosenRoles: List<Role> = emptyList(),
    val allowMultipleRoles: Boolean = false,
    val pickRoleEnabled: Boolean = false,
    val isOnline: Boolean = false,
    /** Whether the stored game was an online one: only then its seats are carried over. */
    val wasOnline: Boolean = false,
    /** Whether the app settings hold a server address an online game can use. */
    val hasServer: Boolean = false,
)
