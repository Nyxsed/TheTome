package ru.nyxsed.thetome.core.domain.models

import kotlinx.serialization.Contextual
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ru.nyxsed.thetome.core.data.JinxProvider.allJinxes

@Serializable
data class GameState(
    @SerialName("scenery")
    @Contextual
    val scenery: Scenery? = null,
    val players: List<Player>? = emptyList(),
    val chosenRoles: List<Role>? = emptyList(),
    val demonBluffs: List<Role?> = emptyList(),
    val roleDistribution: Map<RoleType, Int>? = emptyMap(),
    val fabled: Player? = null,
    val currentPhase: GamePhase = GamePhase.PREPARE,
    val actions: List<Action> = emptyList(),
    val actionIndex: Int = 0,
    val currentAction: Action? = null,
    val currentDay: Int = 0,
    val notes: String = "",
    val freePosition: Boolean = false,
    val allowMultipleRoles: Boolean = false,
    val pickRoleEnabled: Boolean = false,
    val isOnline: Boolean = false,
    /** Tells one game from the next, so the journal starts anew. */
    val gameId: Long = 0,
    /** Votes of all days, see VotingRules. */
    val nominations: List<Nomination> = emptyList(),
    /** Written by the repository on every save, see Journal. */
    val journal: List<JournalEntry> = emptyList(),
    /** Who woke, chose and died at each night action, in night order. */
    val nightActions: List<NightAction> = emptyList(),
) {
    private val allScenarioRoles = scenery?.roles?.filter { role ->
        role.type !in listOf(RoleType.DEMON, RoleType.MINION)
    } ?: emptyList()
    val availableBluffRoles = allScenarioRoles.filter { role ->
        chosenRoles?.contains(role) != true && role !in demonBluffs
    }
    val jinxes = allJinxes.filter { jinx ->
        val sceneryRoleSet = scenery?.roles?.toSet() ?: emptySet()
        jinx.roles.all { role -> sceneryRoleSet.contains(role) }
    }
    fun getPlayerByRole(role: Role): Player? {
        return players?.find { it.role == role }
    }
}
