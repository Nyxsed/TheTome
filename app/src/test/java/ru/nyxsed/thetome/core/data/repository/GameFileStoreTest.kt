package ru.nyxsed.thetome.core.data.repository

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.JournalEntry
import ru.nyxsed.thetome.core.domain.models.JournalEvent
import ru.nyxsed.thetome.core.domain.models.JournalSubject
import ru.nyxsed.thetome.core.domain.models.Player
import java.io.File

class GameFileStoreTest {

    private lateinit var directory: File
    private lateinit var store: GameFileStore

    @Before
    fun setUp() {
        directory = createTempDir("thetome-games")
        store = GameFileStore(directory)
    }

    @After
    fun tearDown() {
        directory.deleteRecursively()
    }

    private val game = GameState(
        players = listOf(Player(id = 0, name = "Anna", role = null)),
        currentPhase = GamePhase.DAY,
        currentDay = 2,
        notes = "remember the Mayor",
        gameId = 42,
        journal = listOf(
            JournalEntry(
                event = JournalEvent.DEATH,
                day = 1,
                phase = GamePhase.DAY,
                subject = JournalSubject(playerId = 0, name = "Anna"),
            ),
        ),
    )

    @Test
    fun `load returns null before the first save`() {
        assertNull(store.load())
    }

    @Test
    fun `state and journal survive a round trip in separate files`() {
        store.save(game)

        val loaded = store.load()

        assertEquals(game, loaded)
        assertTrue(File(directory, "current_state.json").isFile)
        assertTrue(File(directory, "current_journal.json").isFile)
    }

    @Test
    fun `a corrupt journal keeps the game state`() {
        store.save(game)
        File(directory, "current_journal.json").writeText("not json")

        val loaded = store.load()

        assertEquals(game.copy(journal = emptyList()), loaded)
    }

    @Test
    fun `skipping the journal write keeps the old journal file`() {
        store.save(game)
        val journalFile = File(directory, "current_journal.json")
        val journalBefore = journalFile.readText()

        store.save(game.copy(notes = "changed"), journalChanged = false)

        assertEquals(journalBefore, journalFile.readText())
    }

    @Test
    fun `a corrupt state is reported instead of returning a half game`() {
        store.save(game)
        File(directory, "current_state.json").writeText("not json")

        val failed = runCatching { store.load() }.isFailure

        assertTrue(failed)
    }

    private fun createTempDir(prefix: String): File =
        java.nio.file.Files.createTempDirectory(prefix).toFile()
}
