package ru.nyxsed.thetome.core.data.repository

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import ru.nyxsed.thetome.core.domain.journal.Journal
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.repository.GameStateRepository
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GameStateRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : GameStateRepository {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    override suspend fun saveGameState(gameState: GameState, isUndo: Boolean) {
        context.gameStateDataStore.updateData { preferences ->
            val current = preferences[KEY_GAME_STATE]?.let { decodeGameState(it) }
            val saved = Journal.record(current, gameState, isUndo)
            preferences.toMutablePreferences().apply {
                this[KEY_GAME_STATE] = json.encodeToString(GameState.serializer(), saved)
            }
        }
    }

    override suspend fun loadGameState(): Flow<GameState?> {
        return context.gameStateDataStore.data
            .map { prefs ->
                prefs[KEY_GAME_STATE]?.let { decodeGameState(it) }
            }
    }

    override suspend fun updateGameState(transform: (GameState) -> GameState) {
        context.gameStateDataStore.updateData { preferences ->
            val current = preferences[KEY_GAME_STATE]?.let { decodeGameState(it) }
                ?: return@updateData preferences
            val updated = Journal.record(current, transform(current))
            if (updated == current) return@updateData preferences
            preferences.toMutablePreferences().apply {
                this[KEY_GAME_STATE] = json.encodeToString(GameState.serializer(), updated)
            }
        }
    }

    // A save that can't be read (e.g. the old format with numeric resource ids) counts as no save.
    private fun decodeGameState(jsonString: String): GameState? =
        try {
            json.decodeFromString(GameState.serializer(), jsonString)
        } catch (e: SerializationException) {
            Log.w("GameStateRepository", "Ignoring unreadable saved game", e)
            null
        }
}