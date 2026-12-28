package ru.nyxsed.thetome.core.domain.models

import kotlinx.serialization.Serializable

/** What happened during one night action: who woke, whom they chose and who died then. */
@Serializable
data class NightAction(
    val day: Int,
    val phase: GamePhase,
    val role: Role? = null,
    val actorId: Int? = null,
    val priority: Int? = null,
    val chosenPlayerIds: List<Int> = emptyList(),
    val deaths: List<Int> = emptyList(),
)

/** Keeps the night log of the current game: wakes, choices and deaths with their night order. */
object NightLog {

    fun recordWake(game: GameState, role: Role?): GameState {
        if (!game.currentPhase.isNight || role == null) return game
        return game.withEntry(role) { it.copy(actorId = actorId(game, role)) }
    }

    fun recordChoice(game: GameState, role: Role, playerIds: List<Int>): GameState {
        if (!game.currentPhase.isNight) return game
        return game.withEntry(role) { it.copy(chosenPlayerIds = playerIds.distinct()) }
    }

    fun recordDeath(game: GameState, role: Role?, playerId: Int): GameState {
        if (!game.currentPhase.isNight) return game
        return game.withEntry(role) { entry ->
            entry.copy(deaths = (entry.deaths + playerId).distinct())
        }
    }

    fun of(game: GameState, day: Int, phase: GamePhase): List<NightAction> =
        game.nightActions.filter { it.day == day && it.phase == phase }

    private fun GameState.withEntry(role: Role?, transform: (NightAction) -> NightAction): GameState {
        val index = nightActions.indexOfLast {
            it.day == currentDay && it.phase == currentPhase && it.role?.roleName == role?.roleName
        }
        val updated = if (index >= 0) {
            nightActions.toMutableList().also { list ->
                list[index] = transform(list[index])
            }
        } else {
            val entry = NightAction(
                day = currentDay,
                phase = currentPhase,
                role = role,
                actorId = role?.let { actorId(this, it) },
                priority = role?.priorityFor(currentPhase),
            )
            nightActions + transform(entry)
        }
        return copy(nightActions = updated)
    }

    private fun actorId(game: GameState, role: Role): Int? {
        val holders = game.players.orEmpty().filter { it.role?.roleName == role.roleName }
        return (holders.firstOrNull { it.isAlive } ?: holders.firstOrNull())?.id
    }
}
