package ru.nyxsed.thetome.core.domain.undo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player

class UndoHistoryTest {

    private val history = UndoHistory()
    private val start = GameState(players = listOf(Player(id = 0, name = "Anna", role = null)))

    private fun GameState.renamed(name: String) = copy(players = players?.map { it.copy(name = name) })

    private fun rename(game: GameState, name: String): GameState =
        game.renamed(name).also { history.record(UndoAction.RENAME, null, game, it) }

    @Test
    fun `actions are undone from the last one`() {
        val first = rename(start, "Boris")
        val second = rename(first, "Vera")

        assertEquals(first, history.undo(second))
        assertEquals(start, history.undo(first))
        assertNull(history.undo(start))
    }

    @Test
    fun `the current hint stays where it is`() {
        val after = rename(start, "Boris").copy(actionIndex = 3, currentDay = 1)

        assertEquals(start.copy(actionIndex = 3, currentDay = 1), history.undo(after))
    }

    @Test
    fun `a change made elsewhere is not overwritten`() {
        val after = rename(start, "Boris")

        assertNull(history.undo(after.renamed("Gleb")))
    }

    @Test
    fun `undoing an action that ended the day brings the day back`() {
        val before = start.copy(currentPhase = GamePhase.DAY, currentDay = 1, actionIndex = 4)
        val after = before.renamed("Boris").copy(currentPhase = GamePhase.SECOND_NIGHT, actionIndex = 0)
        history.record(UndoAction.EXECUTION, null, before, after)

        assertEquals(before, history.undo(after))
    }

    @Test
    fun `an ended day is not brought back after moving on`() {
        val before = start.copy(currentPhase = GamePhase.DAY, currentDay = 1, actionIndex = 4)
        val after = before.renamed("Boris").copy(currentPhase = GamePhase.SECOND_NIGHT, actionIndex = 0)
        history.record(UndoAction.EXECUTION, null, before, after)

        val movedOn = after.copy(currentPhase = GamePhase.DAY, currentDay = 2, actionIndex = 0)
        assertEquals(before.copy(currentPhase = GamePhase.DAY, currentDay = 2, actionIndex = 0), history.undo(movedOn))
    }

    @Test
    fun `an action that changes nothing is not recorded`() {
        rename(start, "Anna")

        assertEquals(emptyList<UndoEntry>(), history.entries.value)
    }

    @Test
    fun `the oldest actions are forgotten`() {
        var game = start
        repeat(UndoHistory.LIMIT + 5) { game = rename(game, "name $it") }

        assertEquals(UndoHistory.LIMIT, history.entries.value.size)
    }
}
