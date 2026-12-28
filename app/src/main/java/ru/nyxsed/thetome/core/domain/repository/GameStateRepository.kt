package ru.nyxsed.thetome.core.domain.repository

import kotlinx.coroutines.flow.Flow
import ru.nyxsed.thetome.core.domain.models.GameState

interface GameStateRepository {
    suspend fun saveGameState(gameState: GameState, isUndo: Boolean = false)
    suspend fun loadGameState(): Flow<GameState?>

    /** Changes the stored game atomically. Does nothing without a stored game. */
    suspend fun updateGameState(isUndo: Boolean = false, transform: (GameState) -> GameState)
}