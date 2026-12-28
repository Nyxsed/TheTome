package ru.nyxsed.thetome.core.domain.undo

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.NightAction
import ru.nyxsed.thetome.core.domain.models.Nomination
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.models.Scenery
import javax.inject.Inject
import javax.inject.Singleton

enum class UndoAction {
    DEATH,
    REVIVAL,
    GHOST_VOTE,
    RENAME,
    ROLE,
    ALIGNMENT,
    RED_HERRING,
    NIGHT_DEATH,
    ADD_TOKEN,
    DELETE_TOKEN,
    ADD_PLAYER,
    DELETE_PLAYER,
    BLUFFS,
    REORDER,
    MOVE,
    NOMINATION,
    EXECUTION,
}

/**
 * The part of the game that undo watches. The phase, the current hint and the settings of the
 * screen are not here, so undo never moves them.
 */
data class UndoSnapshot(
    val scenery: Scenery?,
    val chosenRoles: List<Role>?,
    val players: List<Player>?,
    val fabled: Player?,
    val demonBluffs: List<Role?>,
    val roleDistribution: Map<RoleType, Int>?,
    val nominations: List<Nomination>,
    val nightActions: List<NightAction>,
)

fun GameState.undoSnapshot() = UndoSnapshot(
    scenery, chosenRoles, players, fabled, demonBluffs, roleDistribution, nominations, nightActions,
)

private fun GameState.restore(snapshot: UndoSnapshot) = copy(
    players = snapshot.players,
    fabled = snapshot.fabled,
    demonBluffs = snapshot.demonBluffs,
    roleDistribution = snapshot.roleDistribution,
    nominations = snapshot.nominations,
    nightActions = snapshot.nightActions,
)

/** Where the game stands in time. Not compared by [UndoHistory.last]: changing hints keeps undo. */
data class UndoPosition(
    val phase: GamePhase,
    val day: Int,
    val actionIndex: Int,
)

private fun GameState.undoPosition() = UndoPosition(currentPhase, currentDay, actionIndex)

data class UndoEntry(
    val action: UndoAction,
    /** Whom the action was about, null for actions on the whole table. */
    val player: Player?,
    val before: UndoSnapshot,
    val after: UndoSnapshot,
    val beforePosition: UndoPosition,
    val afterPosition: UndoPosition,
)

/**
 * Actions of the storyteller that can be taken back, kept in memory while the app lives.
 * An entry works only while the game is exactly as the action left it: after a change made
 * elsewhere (a new game, a deal, the lobby) bringing the old state back would lose it.
 */
@Singleton
class UndoHistory @Inject constructor() {
    private val _entries = MutableStateFlow<List<UndoEntry>>(emptyList())
    val entries: StateFlow<List<UndoEntry>> = _entries.asStateFlow()

    fun record(action: UndoAction, player: Player?, before: GameState, after: GameState) {
        val old = before.undoSnapshot()
        val new = after.undoSnapshot()
        if (old == new) return
        _entries.update {
            (it + UndoEntry(action, player, old, new, before.undoPosition(), after.undoPosition())).takeLast(LIMIT)
        }
    }

    /** The action that [undo] would take back from [game], null if there is none. */
    fun last(game: GameState, entries: List<UndoEntry> = this.entries.value): UndoEntry? =
        entries.lastOrNull()?.takeIf { it.after == game.undoSnapshot() }

    /** Removes and returns the last action if it still fits [game]. */
    fun take(game: GameState): UndoEntry? {
        val entry = last(game) ?: return null
        _entries.update { it.dropLast(1) }
        return entry
    }

    /** Applies [entry] to [game] without changing the undo stack. */
    fun restore(game: GameState, entry: UndoEntry): GameState {
        val restored = game.restore(entry.before)
        val movedInTime = entry.beforePosition.phase != entry.afterPosition.phase ||
            entry.beforePosition.day != entry.afterPosition.day
        // An action that also ended a phase, like "execute and end day", brings the day back,
        // but only while the game is still in the phase that action left it in.
        val stillRightAfter = game.currentPhase == entry.afterPosition.phase &&
            game.currentDay == entry.afterPosition.day
        return if (movedInTime && stillRightAfter) {
            restored.copy(
                currentPhase = entry.beforePosition.phase,
                currentDay = entry.beforePosition.day,
                actionIndex = entry.beforePosition.actionIndex,
            )
        } else {
            restored
        }
    }

    /** The game without the last action, null if there is nothing to undo. */
    fun undo(game: GameState): GameState? {
        val entry = take(game) ?: return null
        return restore(game, entry)
    }

    fun clear() {
        _entries.value = emptyList()
    }

    companion object {
        const val LIMIT = 50
    }
}
