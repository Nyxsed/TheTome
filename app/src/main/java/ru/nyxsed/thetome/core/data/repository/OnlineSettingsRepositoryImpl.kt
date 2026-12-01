package ru.nyxsed.thetome.core.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import ru.nyxsed.thetome.BuildConfig
import ru.nyxsed.thetome.core.domain.models.online.OnlineRoom
import ru.nyxsed.thetome.core.domain.models.online.RoundOutbox
import ru.nyxsed.thetome.core.domain.repository.OnlineSettingsRepository
import javax.inject.Inject
import javax.inject.Singleton

// A separate file: it holds the host token and is excluded from backups, see res/xml
private val Context.onlineDataStore by preferencesDataStore(name = "online")
private val KEY_SERVER_URL = stringPreferencesKey("server_url")
private val KEY_ROOM = stringPreferencesKey("room")
private val KEY_OUTBOX = stringPreferencesKey("outbox")

@Singleton
class OnlineSettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
) : OnlineSettingsRepository {

    private val json = Json { ignoreUnknownKeys = true }

    override val serverUrl: Flow<String> = context.onlineDataStore.data
        .map { it[KEY_SERVER_URL] ?: BuildConfig.DEFAULT_SERVER_URL }
        .distinctUntilChanged()

    override val room: Flow<OnlineRoom?> = context.onlineDataStore.data
        .map { prefs -> prefs[KEY_ROOM]?.let(::decodeRoom) }
        .distinctUntilChanged()

    override suspend fun saveServerUrl(url: String) {
        context.onlineDataStore.edit { prefs ->
            // keeping the default unsaved lets an app update change it
            if (url == BuildConfig.DEFAULT_SERVER_URL) prefs.remove(KEY_SERVER_URL) else prefs[KEY_SERVER_URL] = url
        }
    }

    override suspend fun saveRoom(room: OnlineRoom?) {
        context.onlineDataStore.edit { prefs ->
            if (room == null) {
                prefs.remove(KEY_ROOM)
            } else {
                prefs[KEY_ROOM] = json.encodeToString(OnlineRoom.serializer(), room)
            }
        }
    }

    override val outbox: Flow<RoundOutbox> = context.onlineDataStore.data
        .map { decodeOutbox(it[KEY_OUTBOX]) }
        .distinctUntilChanged()

    override suspend fun updateOutbox(transform: (RoundOutbox) -> RoundOutbox) {
        context.onlineDataStore.edit { prefs ->
            val current = decodeOutbox(prefs[KEY_OUTBOX])
            val updated = transform(current)
            if (updated != current) prefs[KEY_OUTBOX] = json.encodeToString(RoundOutbox.serializer(), updated)
        }
    }

    private fun decodeOutbox(text: String?): RoundOutbox =
        try {
            text?.let { json.decodeFromString(RoundOutbox.serializer(), it) } ?: RoundOutbox()
        } catch (e: SerializationException) {
            RoundOutbox()
        }

    private fun decodeRoom(text: String): OnlineRoom? =
        try {
            json.decodeFromString(OnlineRoom.serializer(), text)
        } catch (e: SerializationException) {
            null
        }
}
