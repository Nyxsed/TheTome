package ru.nyxsed.thetome.features.lobby.presentation

import android.graphics.Bitmap
import androidx.annotation.StringRes
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.online.EndReason
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer
import ru.nyxsed.thetome.core.domain.models.online.OnlineRoom
import ru.nyxsed.thetome.core.domain.online.SeatSync

enum class LobbyConnection { CONNECTING, CONNECTED, OFFLINE }

sealed interface LobbyPhase {
    data object Creating : LobbyPhase
    data class CreateFailed(@StringRes val message: Int, val serverUrl: String) : LobbyPhase
    data object Open : LobbyPhase

    /** The connection can't be restored without the host's decision. */
    data class Ended(val reason: EndReason) : LobbyPhase
}

data class LobbyState(
    val phase: LobbyPhase = LobbyPhase.Creating,
    val room: OnlineRoom? = null,
    val qr: Bitmap? = null,
    val connection: LobbyConnection = LobbyConnection.CONNECTING,
    /** The latest list from the server, null until the first one arrives. */
    val roomPlayers: List<LobbyPlayer>? = null,
    val seats: List<Player> = emptyList(),
    /** A failed command, shown until the next one. */
    @StringRes val error: Int? = null,
    val isClosing: Boolean = false,
) {
    val unseated: List<LobbyPlayer> = SeatSync.unseated(seats, roomPlayers.orEmpty())

    fun playerAt(seat: Player): LobbyPlayer? = roomPlayers?.find { it.id == seat.remotePlayerId }
}
