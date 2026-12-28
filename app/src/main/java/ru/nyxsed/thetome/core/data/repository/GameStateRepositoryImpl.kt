package ru.nyxsed.thetome.core.data.repository

import android.content.Context
import android.util.Log
import androidx.datastore.preferences.core.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import ru.nyxsed.thetome.core.domain.journal.Journal
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.repository.GameStateRepository
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GameStateRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : GameStateRepository {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }
    private val files = GameFileStore(File(context.filesDir, GAMES_DIR))
    private val state = MutableStateFlow<GameState?>(null)
    private val mutex = Mutex()
    private var loaded = false

    override suspend fun saveGameState(gameState: GameState, isUndo: Boolean) {
        ensureLoaded()
        mutex.withLock {
            val current = state.value
            val saved = Journal.record(current, gameState, isUndo)
            write(saved, journalChanged = current == null || current.journal != saved.journal)
        }
    }

    override suspend fun loadGameState(): Flow<GameState?> = flow {
        ensureLoaded()
        emitAll(state)
    }

    override suspend fun updateGameState(isUndo: Boolean, transform: (GameState) -> GameState) {
        ensureLoaded()
        mutex.withLock {
            val current = state.value ?: return@withLock
            val updated = Journal.record(current, transform(current), isUndo)
            if (updated == current) return@withLock
            write(updated, journalChanged = current.journal != updated.journal)
        }
    }

    private suspend fun ensureLoaded() {
        if (loaded) return
        mutex.withLock {
            if (!loaded) loadLocked()
        }
    }

    private suspend fun loadLocked() {
        val loadedGame = withContext(Dispatchers.IO) {
            val fromFiles = runCatching { files.load() }
                .onFailure { Log.w(TAG, "Ignoring unreadable saved game", it) }
                .getOrNull()
            fromFiles ?: migrateLegacy()
        }
        state.value = loadedGame
        loaded = true
    }

    private suspend fun write(game: GameState, journalChanged: Boolean) {
        withContext(Dispatchers.IO) { files.save(game, journalChanged) }
        state.value = game
    }

    /** Moves the game from the old DataStore preferences file once. */
    private suspend fun migrateLegacy(): GameState? {
        val legacyFile = File(context.filesDir, "datastore/${LEGACY_DATASTORE}.preferences_pb")
        if (!legacyFile.isFile) return null
        var savedJson: String? = null
        runCatching {
            context.gameStateDataStore.edit { preferences ->
                savedJson = preferences[KEY_GAME_STATE]
                preferences.remove(KEY_GAME_STATE)
            }
        }.onFailure { Log.w(TAG, "Could not read the old game store", it) }
        val text = savedJson ?: return null
        val game = try {
            json.decodeFromString(GameState.serializer(), text)
        } catch (e: SerializationException) {
            Log.w(TAG, "Ignoring unreadable old saved game", e)
            null
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Ignoring unreadable old saved game", e)
            null
        }
        if (game != null) {
            runCatching { withContext(Dispatchers.IO) { files.save(game) } }
                .onFailure { Log.w(TAG, "Could not save the migrated game", it) }
        }
        return game
    }

    private companion object {
        const val TAG = "GameStateRepository"
        const val GAMES_DIR = "games"
        const val LEGACY_DATASTORE = "game_state"
    }
}
