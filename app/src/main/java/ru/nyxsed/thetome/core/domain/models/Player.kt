package ru.nyxsed.thetome.core.domain.models

import kotlinx.serialization.Serializable

/** Actual alignment when it differs from the printed role (a Traveller or a changed alignment). */
enum class PlayerAlignment {
    GOOD,
    EVIL,
}

@Serializable
data class Player(
    val id : Int,
    val name : String?,
    val role : Role?,
    val tokens: List<Token> = emptyList(),
    val isAlive : Boolean = true,
    val haveGhostVote: Boolean = true,
    val x: Float? = null,
    val y: Float? = null,
    /** Online mode: id of the server player who sits here. */
    val remotePlayerId: String? = null,
    /** Set when the player must see another role than [role], see DealRules. */
    val shownRole: Role? = null,
    /** When the player died, null for the living. */
    val deathDay: Int? = null,
    val deathPhase: GamePhase? = null,
    /**
     * Chosen by the Storyteller: for Travellers, or when an ability changes the alignment.
     * Null means the alignment of the printed role (for Travellers: not chosen yet).
     */
    val alignment: PlayerAlignment? = null,
    /** Night priority of the action during which the player died, for night-order-aware hints. */
    val deathPriority: Int? = null,
)
