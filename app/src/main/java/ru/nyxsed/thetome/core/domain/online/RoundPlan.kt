package ru.nyxsed.thetome.core.domain.online

import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer
import ru.nyxsed.thetome.core.domain.models.online.PublishedRound
import ru.nyxsed.thetome.core.domain.models.online.RoleCard

/** Where the role of a seat is on its way to the player's phone. */
enum class Delivery {
    /** A player without a phone: the host shows the role in person. */
    NO_PHONE,
    NOT_SENT,

    /** The grimoire differs from what was sent. */
    CHANGED,

    /** Sent by the host, waiting for the server. */
    QUEUED,
    DELIVERED,
    SEEN,
}

/** Compares the grimoire with what was sent. */
class RoundPlan(
    private val seats: List<Player>,
    /**
     * Players of the room, or null while they are unknown, e.g. after the app has started without
     * a network. The seats are trusted then: delivery drops whoever turns out to have left.
     */
    private val room: List<LobbyPlayer>?,
    private val published: PublishedRound?,
    private val cardOf: (Role) -> RoleCard,
) {
    private val present = room.orEmpty().associateBy { it.id }

    private fun isInRoom(id: String?) = id != null && (room == null || id in present)

    /** Online players of the room who sit somewhere. */
    private val linked = seats.filter { isInRoom(it.remotePlayerId) }

    fun delivery(seat: Player): Delivery {
        val id = seat.remotePlayerId ?: return Delivery.NO_PHONE
        val sent = published?.cards?.get(id) ?: return Delivery.NOT_SENT
        return when {
            DealRules.shownRole(seat)?.let(cardOf) != sent -> Delivery.CHANGED
            !published.isDelivered -> Delivery.QUEUED
            present[id]?.seen == true -> Delivery.SEEN
            else -> Delivery.DELIVERED
        }
    }

    /** Cards for everybody who has a phone and something to see. */
    fun cards(): Map<String, RoleCard> = linked.mapNotNull { seat ->
        DealRules.shownRole(seat)?.let { seat.remotePlayerId!! to cardOf(it) }
    }.toMap()

    /**
     * Indices of seats that forbid sending. A seat without a role matters only if a phone waits
     * there, an unfinished special role matters anywhere.
     */
    fun blockingSeats(): List<Int> = seats.indices.filter { index ->
        when (DealRules.issue(seats, index)) {
            null -> false
            SeatIssue.NO_ROLE -> isInRoom(seats[index].remotePlayerId)
            else -> true
        }
    }

    val canSend: Boolean get() = blockingSeats().isEmpty() && cards().isNotEmpty()

    /** Whether sending would tell the players something new. */
    val hasUnsentChanges: Boolean get() = published == null || published.cards != cards() || published.failure != null

    /** Seats nobody will get a role for: no phone and no name. */
    val freeSeats: Int get() = seats.count { it.remotePlayerId == null && it.name.isNullOrBlank() }

    /** Players in the room without a seat, they get no role. */
    val unseated: List<LobbyPlayer> get() = SeatSync.unseated(seats, room.orEmpty())
}
