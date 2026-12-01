package ru.nyxsed.thetome.core.domain.online

import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer

/**
 * How players of an online room sit in the game. The app is the source of truth for seats.
 * A seat is one of three kinds: taken by an online player (has [Player.remotePlayerId]),
 * by a player without a phone (only a name), or free (neither).
 */
object SeatSync {

    val Player.isFree: Boolean get() = remotePlayerId == null && name.isNullOrBlank()

    /**
     * Brings seats in line with the room: seats of players who left become free, new players
     * take the seat that already has their name, otherwise the first free one.
     * A name changed by the host stays. Applying it twice changes nothing.
     */
    fun link(seats: List<Player>, room: List<LobbyPlayer>): List<Player> {
        val present = room.mapTo(mutableSetOf()) { it.id }
        val result = seats.map {
            if (it.remotePlayerId != null && it.remotePlayerId !in present) {
                it.copy(remotePlayerId = null, name = null)
            } else {
                it
            }
        }.toMutableList()

        unseated(result, room).forEach { newcomer ->
            val index = result.indexOfFirst {
                it.remotePlayerId == null && it.name?.trim().equals(newcomer.name, ignoreCase = true)
            }.takeIf { it >= 0 } ?: result.indexOfFirst { it.isFree }
            if (index >= 0) {
                result[index] = result[index].copy(remotePlayerId = newcomer.id, name = newcomer.name)
            }
        }
        return result
    }

    /** Online players for whom there is no seat. */
    fun unseated(seats: List<Player>, room: List<LobbyPlayer>): List<LobbyPlayer> {
        val seated = seats.mapNotNullTo(mutableSetOf()) { it.remotePlayerId }
        return room.filterNot { it.id in seated }
    }

    /** The seating the server should have: it must list everybody in the room exactly once. */
    fun serverOrder(seats: List<Player>, room: List<LobbyPlayer>): List<String> {
        val present = room.mapTo(mutableSetOf()) { it.id }
        val seated = seats.mapNotNull { it.remotePlayerId }.filter { it in present }.distinct()
        return seated + unseated(seats, room).map { it.id }
    }

    /** For a new room: ids of the old one mean nothing there, names stay in their seats. */
    fun unlinkAll(seats: List<Player>): List<Player> = seats.map { it.copy(remotePlayerId = null) }

    fun swap(seats: List<Player>, first: Int, second: Int): List<Player> {
        if (first !in seats.indices || second !in seats.indices) return seats
        return seats.toMutableList().apply {
            this[first] = seats[second]
            this[second] = seats[first]
        }
    }

    /**
     * Seats for a new online game of [count] players. People of the previous online game keep
     * their seats; when there are fewer seats, free ones are dropped first.
     * Names left from an offline game are not taken, they would block the seats.
     */
    fun seatsForNewGame(previous: List<Player>, previousWasOnline: Boolean, count: Int): List<Player> {
        val kept = if (previousWasOnline) previous.toMutableList() else mutableListOf()
        while (kept.size > count) {
            val free = kept.indexOfLast { it.isFree }
            kept.removeAt(if (free >= 0) free else kept.lastIndex)
        }
        return List(count) { index ->
            val old = kept.getOrNull(index)
            Player(id = index, name = old?.name, role = null, remotePlayerId = old?.remotePlayerId)
        }
    }
}
