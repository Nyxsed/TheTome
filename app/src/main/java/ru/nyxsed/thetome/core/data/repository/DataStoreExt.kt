package ru.nyxsed.thetome.core.data.repository

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore

// Kept only to migrate the game saved by older versions into the JSON files under files/games.
val Context.gameStateDataStore by preferencesDataStore(name = "game_state")
val KEY_GAME_STATE = stringPreferencesKey("game_state")
