package ru.nyxsed.thetome.core.domain.usecase

import ru.nyxsed.thetome.core.domain.models.Action
import ru.nyxsed.thetome.core.domain.models.AfterDeath
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.deadAbility
import ru.nyxsed.thetome.core.domain.models.impairedPlayerIds
import javax.inject.Inject

/** The storyteller's hints for the current phase of the game. */
class GetActionListUseCase @Inject constructor() {

    operator fun invoke(state: GameState): List<Action> {
        val phase = state.currentPhase
        val players = state.players.orEmpty()
        val manyPlayers = players.size >= 7

        val impaired = state.impairedPlayerIds()

        // all roles of the game: chosen, held by players and the fabled one
        val roles = (state.chosenRoles.orEmpty() + players.map { it.role } + state.fabled?.role)
            .filterNotNull()
            .distinctBy { it.roleName }

        val roleActions = roles.mapNotNull { role ->
            val holders = players.filter { it.role?.roleName == role.roleName }
            val isDead = holders.isNotEmpty() && holders.none { it.isAlive }
            val silent = isDead && holders.all {
                it.deadAbility(state.currentDay, phase) == AfterDeath.NEVER
            }
            val actionId = actionId(role, phase)
            // dead holders of a duplicate role do not matter while one is alive
            val acting = if (isDead) holders else holders.filter { it.isAlive }
            val isImpaired = acting.any { it.id in impaired }
            if (silent || actionId == 0) {
                null
            } else {
                Action(role = role, res = actionId, isDead = isDead, isImpaired = isImpaired)
            }
        }.sortedBy { it.role?.priorityFor(phase) }

        val startActions = buildList {
            if (phase == GamePhase.PREPARE) {
                add(Action(null, Action.prepareBagId))
                if (manyPlayers) add(Action(null, Action.prepareBluffsId))
            }
            if (phase == GamePhase.FIRST_NIGHT && manyPlayers) {
                add(Action(null, Action.showMinionsId))
                add(Action(null, Action.showDemonId))
            }
        }

        val endActionId = when (phase) {
            GamePhase.PREPARE -> Action.startFirstNightId
            GamePhase.FIRST_NIGHT, GamePhase.SECOND_NIGHT -> Action.startDayId
            GamePhase.DAY -> Action.startNightId
        }

        return startActions + roleActions + Action(null, endActionId)
    }

    private fun actionId(role: Role, phase: GamePhase): Int = when (phase) {
        GamePhase.PREPARE -> role.prepareActionId
        GamePhase.FIRST_NIGHT -> role.firstNightActionId
        GamePhase.SECOND_NIGHT -> role.secondNightActionId
        GamePhase.DAY -> role.dayActionId
    }
}
