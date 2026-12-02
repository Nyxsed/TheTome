package ru.nyxsed.thetome.core.domain.gameend

import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.TokenProvider
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.models.impairedPlayerIds
import ru.nyxsed.thetome.core.domain.models.isNight

enum class GameEndReason {
    SAINT_EXECUTED,
    DEMON_DEAD,
    TWO_ALIVE,
    MAYOR,
}

/** Why the game may not be over after all. */
enum class GameEndNote {
    SCARLET_WOMAN,
    MASTERMIND,
    IMP_SELF_KILL,
    EVIL_TWIN,
    ZOMBUUL,
    IMPAIRED,
}

data class GameEndReminder(
    val reason: GameEndReason,
    val notes: List<GameEndNote> = emptyList(),
    /** Set for a reminder that is about one day only. */
    val day: Int? = null,
) {
    val goodWins: Boolean get() = reason == GameEndReason.DEMON_DEAD || reason == GameEndReason.MAYOR
}

/** Spots the moments when the game may be over. The storyteller decides, nothing ends by itself. */
object GameEndRules {

    fun reminders(game: GameState): List<GameEndReminder> {
        if (game.currentPhase == GamePhase.PREPARE) return emptyList()
        return listOfNotNull(saint(game), demonDead(game), twoAlive(game), mayor(game))
    }

    private fun saint(game: GameState): GameEndReminder? {
        val saint = executedToday(game).firstOrNull { it.isA(RoleProvider.Saint) && !it.isAlive } ?: return null
        return GameEndReminder(GameEndReason.SAINT_EXECUTED, impairedNote(game, saint), game.currentDay)
    }

    private fun demonDead(game: GameState): GameEndReminder? {
        val players = game.players.orEmpty()
        val demons = players.filter { it.role?.type == RoleType.DEMON }
        if (demons.isEmpty() || demons.any { it.isAlive }) return null

        val living = players.filter { it.isAlive }
        val notes = buildList {
            // five alive before the death of the demon, travellers not counted
            if (living.any { it.isA(RoleProvider.ScarletWoman) } && living.count { !it.isTraveller } >= 4) {
                add(GameEndNote.SCARLET_WOMAN)
            }
            if (living.any { it.isA(RoleProvider.Mastermind) } &&
                executedToday(game).any { it.role?.type == RoleType.DEMON }
            ) {
                add(GameEndNote.MASTERMIND)
            }
            if (demons.any { it.isA(RoleProvider.Imp) && it.deathPhase?.isNight == true } &&
                living.any { it.role?.type == RoleType.MINION }
            ) {
                add(GameEndNote.IMP_SELF_KILL)
            }
            if (living.any { it.isA(RoleProvider.EvilTwin) } &&
                living.any { TokenProvider.EvilTwinTwin in it.tokens }
            ) {
                add(GameEndNote.EVIL_TWIN)
            }
            if (demons.any { it.isA(RoleProvider.Zombuul) }) add(GameEndNote.ZOMBUUL)
        }
        return GameEndReminder(GameEndReason.DEMON_DEAD, notes)
    }

    private fun twoAlive(game: GameState): GameEndReminder? {
        val living = game.players.orEmpty().filter { it.isAlive && !it.isTraveller }
        if (living.size > 2 || living.none { it.role?.type == RoleType.DEMON }) return null
        return GameEndReminder(GameEndReason.TWO_ALIVE)
    }

    /** Shown through the day and the night after it, while nobody has been executed. */
    private fun mayor(game: GameState): GameEndReminder? {
        if (game.currentPhase != GamePhase.DAY && game.currentPhase != GamePhase.SECOND_NIGHT) return null
        if (executedToday(game).isNotEmpty()) return null

        // those who died this night were still alive when the day ended
        val atDayEnd = game.players.orEmpty().filter {
            it.isAlive || game.currentPhase.isNight &&
                it.deathDay == game.currentDay && it.deathPhase == GamePhase.SECOND_NIGHT
        }
        if (atDayEnd.size != 3) return null
        val mayor = atDayEnd.firstOrNull { it.isA(RoleProvider.Mayor) && it.isAlive } ?: return null
        return GameEndReminder(GameEndReason.MAYOR, impairedNote(game, mayor), game.currentDay)
    }

    private fun executedToday(game: GameState): List<Player> =
        game.nominations
            .filter { it.day == game.currentDay && it.executed && !it.isExile }
            .mapNotNull { nomination -> game.players?.find { it.id == nomination.nomineeId } }

    private fun impairedNote(game: GameState, player: Player) =
        if (player.id in game.impairedPlayerIds()) listOf(GameEndNote.IMPAIRED) else emptyList()

    private fun Player.isA(other: Role) = role?.roleName == other.roleName

    private val Player.isTraveller: Boolean get() = role?.type == RoleType.TRAVELLER
}
