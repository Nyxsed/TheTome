package ru.nyxsed.thetome.core.domain.models

import kotlinx.serialization.Serializable

@Serializable
enum class NightYesNo {
    YES,
    NO,
    UNCERTAIN,
}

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
    /** Chambermaid's count (or another numeric answer). */
    val countResult: Int? = null,
    /** Fortune Teller / Seamstress yes/no answer. */
    val yesNoResult: NightYesNo? = null,
)

/** Keeps the night log of the current game: wakes, choices and deaths with their night order. */
object NightLog {

    fun recordWake(game: GameState, role: Role?): GameState {
        if (!game.currentPhase.isNight || role == null) return game
        return game.withEntry(game.currentDay, game.currentPhase, role) {
            it.copy(actorId = actorId(game, role))
        }
    }

    fun recordChoice(
        game: GameState,
        role: Role,
        playerIds: List<Int>,
        countResult: Int? = null,
        yesNoResult: NightYesNo? = null,
    ): GameState {
        if (!game.currentPhase.isNight) return game
        return game.withEntry(game.currentDay, game.currentPhase, role) {
            it.copy(
                chosenPlayerIds = playerIds.distinct(),
                countResult = countResult,
                yesNoResult = yesNoResult,
            )
        }
    }

    fun recordDeath(game: GameState, role: Role?, playerId: Int): GameState {
        if (!game.currentPhase.isNight) return game
        return game.withEntry(game.currentDay, game.currentPhase, role) { entry ->
            entry.copy(deaths = (entry.deaths + playerId).distinct())
        }
    }

    /** Moves a death to the chosen night action, or clears its attribution when [role] is null. */
    fun assignDeath(game: GameState, playerId: Int, role: Role?): GameState {
        val player = game.players.orEmpty().find { it.id == playerId } ?: return game
        val day = player.deathDay ?: return game
        val phase = player.deathPhase ?: return game
        if (!phase.isNight) return game

        val players = game.players.orEmpty().map {
            if (it.id == playerId) it.copy(deathPriority = role?.priorityFor(phase)) else it
        }
        var updated = game.copy(
            players = players,
            nightActions = game.nightActions.map { entry ->
                if (entry.day == day && entry.phase == phase && playerId in entry.deaths) {
                    entry.copy(deaths = entry.deaths - playerId)
                } else {
                    entry
                }
            },
        )
        if (role != null) {
            updated = updated.withEntry(day, phase, role) { entry ->
                entry.copy(deaths = (entry.deaths + playerId).distinct())
            }
        }
        updated = updated.copy(
            nightActions = updated.nightActions.filterNot {
                it.role == null && it.chosenPlayerIds.isEmpty() && it.deaths.isEmpty() &&
                    it.countResult == null && it.yesNoResult == null
            }
        )
        return updated
    }

    fun of(game: GameState, day: Int, phase: GamePhase): List<NightAction> =
        game.nightActions.filter { it.day == day && it.phase == phase }

    private fun GameState.withEntry(
        day: Int,
        phase: GamePhase,
        role: Role?,
        transform: (NightAction) -> NightAction,
    ): GameState {
        val index = nightActions.indexOfLast {
            it.day == day && it.phase == phase && it.role?.roleName == role?.roleName
        }
        val updated = if (index >= 0) {
            nightActions.toMutableList().also { list ->
                list[index] = transform(list[index])
            }
        } else {
            val entry = NightAction(
                day = day,
                phase = phase,
                role = role,
                actorId = role?.let { actorId(this, it) },
                priority = role?.priorityFor(phase),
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
