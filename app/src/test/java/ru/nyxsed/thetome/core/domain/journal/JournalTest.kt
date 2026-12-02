package ru.nyxsed.thetome.core.domain.journal

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.data.TokenProvider
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.JournalEvent
import ru.nyxsed.thetome.core.domain.models.JournalSubject
import ru.nyxsed.thetome.core.domain.models.Player

class JournalTest {

    private val start = GameState(
        players = listOf("Anna", "Boris", "Vera").mapIndexed { id, name -> Player(id = id, name = name, role = null) },
        chosenRoles = listOf(RoleProvider.Poisoner),
        currentPhase = GamePhase.FIRST_NIGHT,
    )

    private fun GameState.seat(index: Int, change: (Player) -> Player) =
        copy(players = players?.mapIndexed { i, p -> if (i == index) change(p) else p })

    private fun GameState.then(isUndo: Boolean = false, change: (GameState) -> GameState) =
        Journal.record(this, change(this), isUndo)

    private fun GameState.toggleAlive(index: Int) = then { it.seat(index) { p -> p.copy(isAlive = !p.isAlive) } }

    private fun GameState.without(index: Int) = then {
        it.copy(players = it.players!!.filterIndexed { i, _ -> i != index }.mapIndexed { i, p -> p.copy(id = i) })
    }

    private fun GameState.nextDay() = then { it.copy(currentPhase = GamePhase.DAY, currentDay = 1) }

    @Test
    fun `a death is written with the phase`() {
        val entry = start.toggleAlive(1).journal.single()

        assertEquals(JournalEvent.DEATH, entry.event)
        assertEquals(GamePhase.FIRST_NIGHT, entry.phase)
        assertEquals("Boris", entry.subject?.name)
    }

    @Test
    fun `a token is written with its author`() {
        val game = start.then { it.seat(0) { p -> p.copy(tokens = listOf(TokenProvider.PoisonerPoison)) } }

        assertEquals(RoleProvider.Poisoner, game.journal.single().author)
    }

    @Test
    fun `a fix within a phase leaves no trace`() {
        assertEquals(0, start.toggleAlive(1).toggleAlive(1).journal.size)
    }

    @Test
    fun `a revival in a later phase is an event`() {
        val game = start.toggleAlive(1).nextDay().toggleAlive(1)

        assertEquals(listOf(JournalEvent.DEATH, JournalEvent.REVIVAL), game.journal.map { it.event })
    }

    @Test
    fun `undo removes an entry of an earlier phase`() {
        val day = start.toggleAlive(1).nextDay()
        val undone = day.then(isUndo = true) { it.seat(1) { p -> p.copy(isAlive = true) } }

        assertEquals(0, undone.journal.size)
    }

    @Test
    fun `role changes of one phase become one`() {
        val game = start
            .then { it.seat(0) { p -> p.copy(role = RoleProvider.Chef) } }
            .then { it.seat(0) { p -> p.copy(role = RoleProvider.Monk) } }

        assertEquals(RoleProvider.Monk, game.journal.single().newRole)
    }

    @Test
    fun `an outdated journal of a screen is ignored`() {
        val saved = start.toggleAlive(1)

        assertEquals(saved.journal, Journal.record(saved, saved.copy(journal = emptyList())).journal)
    }

    @Test
    fun `a new game starts an empty journal`() {
        val saved = start.toggleAlive(1)

        assertEquals(0, Journal.record(saved, saved.copy(gameId = 1)).journal.size)
    }

    @Test
    fun `deleting a player writes only the deletion and renumbers the rest`() {
        val game = start.toggleAlive(2).without(0)

        assertEquals(listOf(JournalEvent.DEATH, JournalEvent.PLAYER_REMOVED), game.journal.map { it.event })
        assertEquals(1, game.journal.first().subject?.playerId)
        assertEquals(JournalSubject.GONE, game.journal.last().subject?.playerId)
    }

    @Test
    fun `undoing a deletion restores the journal`() {
        val killed = start.toggleAlive(0).toggleAlive(2)
        val undone = killed.without(0).then(isUndo = true) { it.copy(players = killed.players) }

        assertEquals(listOf(JournalEvent.DEATH, JournalEvent.DEATH), undone.journal.map { it.event })
        assertEquals(2, undone.journal.last().subject?.playerId)
    }
}
