package ru.nyxsed.thetome.core.domain.models

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class SavedGameCompatibilityTest {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    @Test
    fun `a game saved before the online mode is an offline one`() {
        val saved = """{"players":[{"id":0,"name":"Anna","role":null}],"notes":"x"}"""

        val game = json.decodeFromString(GameState.serializer(), saved)

        assertFalse(game.isOnline)
        assertNull(game.players?.single()?.remotePlayerId)
        assertEquals("Anna", game.players?.single()?.name)
    }
}
