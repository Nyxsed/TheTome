package ru.nyxsed.thetome.core.domain.models

import kotlinx.serialization.Serializable

@Serializable
data class Player(
    val id : Int,
    val name : String?,
    val role : Role?,
    val tokens: List<Token> = emptyList(),
    val isAlive : Boolean = true,
    val isDrunk : Boolean = false,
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
)
