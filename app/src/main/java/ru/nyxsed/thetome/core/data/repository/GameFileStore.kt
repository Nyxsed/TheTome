package ru.nyxsed.thetome.core.data.repository

import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.JournalEntry
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Stores the current game and its journal as separate JSON files under [directory].
 * The journal is not rewritten when only the game state changes (seats, notes, etc.).
 */
class GameFileStore(
    private val directory: File,
    private val json: Json = Json { encodeDefaults = true; ignoreUnknownKeys = true },
) {
    private val stateFile = File(directory, STATE_FILE)
    private val journalFile = File(directory, JOURNAL_FILE)

    /** Throws [IOException] or [SerializationException] when the state file is unreadable. */
    fun load(): GameState? {
        if (!stateFile.isFile) return null
        val state = json.decodeFromString(GameState.serializer(), stateFile.readText(Charsets.UTF_8))
        val journal = try {
            if (journalFile.isFile) {
                json.decodeFromString(ListSerializer(JournalEntry.serializer()), journalFile.readText(Charsets.UTF_8))
            } else {
                state.journal
            }
        } catch (e: IOException) {
            emptyList()
        } catch (e: SerializationException) {
            emptyList()
        } catch (e: IllegalArgumentException) {
            emptyList()
        }
        return state.copy(journal = journal)
    }

    fun save(game: GameState, journalChanged: Boolean = true) {
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw IOException("Can't create ${directory.path}")
        }
        writeAtomically(
            stateFile,
            json.encodeToString(GameState.serializer(), game.copy(journal = emptyList())),
        )
        if (journalChanged || !journalFile.isFile) {
            writeAtomically(
                journalFile,
                json.encodeToString(ListSerializer(JournalEntry.serializer()), game.journal),
            )
        }
    }

    private fun writeAtomically(target: File, text: String) {
        val temp = File(target.parentFile, "${target.name}.tmp")
        try {
            temp.writeText(text, Charsets.UTF_8)
            try {
                Files.move(
                    temp.toPath(),
                    target.toPath(),
                    StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING,
                )
            } catch (e: AtomicMoveNotSupportedException) {
                Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
        } finally {
            if (temp.exists()) temp.delete()
        }
    }

    private companion object {
        const val STATE_FILE = "current_state.json"
        const val JOURNAL_FILE = "current_journal.json"
    }
}
