package ru.nyxsed.thetome.core.domain.undo

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import ru.nyxsed.thetome.core.domain.models.GameState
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
)

fun GameState.undoSnapshot() = UndoSnapshot(scenery, chosenRoles, players, fabled, demonBluffs, roleDistribution, nominations)

private fun GameState.restore(snapshot: UndoSnapshot) = copy(
    players = snapshot.players,
    fabled = snapshot.fabled,
    demonBluffs = snapshot.demonBluffs,
    roleDistribution = snapshot.roleDistribution,
    nominations = snapshot.nominations,
)

data class UndoEntry(
    val action: UndoAction,
    /** Whom the action was about, null for actions on the whole table. */
    val player: Player?,
    val before: UndoSnapshot,
    val after: UndoSnapshot,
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
        _entries.update { (it + UndoEntry(action, player, old, new)).takeLast(LIMIT) }
    }

    /** The action that [undo] would take back from [game], null if there is none. */
    fun last(game: GameState, entries: List<UndoEntry> = this.entries.value): UndoEntry? =
        entries.lastOrNull()?.takeIf { it.after == game.undoSnapshot() }

    /** The game without the last action, null if there is nothing to undo. */
    fun undo(game: GameState): GameState? {
        val entry = last(game) ?: return null
        _entries.update { it.dropLast(1) }
        return game.restore(entry.before)
    }

    fun clear() {
        _entries.value = emptyList()
    }

    companion object {
        const val LIMIT = 50
    }
}
