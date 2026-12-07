package ru.nyxsed.thetome.core.domain.models.online

import kotlinx.serialization.Serializable

/**
 * A role as the player's page shows it: texts in the host's language, and [translations]
 * into the other languages of the app, so every player reads the role in their own.
 */
@Serializable
data class RoleCard(
    val key: String,
    val name: String,
    val ability: String,
    val team: String,
    val alignment: String? = null,
    /** By locale, without the host's own one. */
    val translations: Map<String, RoleText> = emptyMap(),
) {
    // roles must not end up in logs
    override fun toString() = "RoleCard(hidden)"
}

@Serializable
data class RoleText(val name: String, val ability: String) {
    override fun toString() = "RoleText(hidden)"
}

/** Every role of the scenario. Players may read it at any time, it is the same for all of them. */
@Serializable
data class ScriptCard(
    val locale: String,
    val name: String,
    /** The page of the scenario on the wiki in the same language. */
    val wikiUrl: String?,
    val roles: List<RoleCard>,
    /** By locale, without [locale] itself. */
    val translations: Map<String, ScriptText> = emptyMap(),
)

@Serializable
data class ScriptText(val name: String, val wikiUrl: String?)

/** What the host has pressed "send" for. Later edits of the grimoire don't change it. */
@Serializable
data class PublishedRound(
    val roomCode: String,
    val roundId: String,
    val locale: String,
    /** By id of the online player. */
    val cards: Map<String, RoleCard>,
    /** The server has confirmed exactly this content. */
    val isDelivered: Boolean = false,
    /** Error code of the protocol if the server refused the content for good. */
    val failure: String? = null,
)

/** What still has to reach the server. Kept on disk, so a restart of the app loses nothing. */
@Serializable
data class RoundOutbox(
    val round: PublishedRound? = null,
    /** "New game" has not reached the server yet. */
    val isDropPending: Boolean = false,
) {
    val isPending: Boolean get() = isDropPending || (round != null && !round.isDelivered && round.failure == null)
}
