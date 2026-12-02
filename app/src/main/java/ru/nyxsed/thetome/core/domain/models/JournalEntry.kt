package ru.nyxsed.thetome.core.domain.models

import kotlinx.serialization.Serializable

enum class JournalEvent {
    DEATH,
    REVIVAL,
    GHOST_VOTE_SPENT,
    GHOST_VOTE_RETURNED,
    RENAME,
    ROLE,
    TOKEN_ADDED,
    TOKEN_REMOVED,
    PLAYER_ADDED,
    PLAYER_REMOVED,
    BLUFFS,
    NOMINATION,
    EXECUTION,
}

/** Whom an entry is about, as they were at the moment of the event. */
@Serializable
data class JournalSubject(
    /** Seat number from zero; [FABLED] or [GONE] for those without a seat. */
    val playerId: Int,
    val name: String? = null,
    val role: Role? = null,
) {
    companion object {
        const val FABLED = 666
        const val GONE = -1
    }
}

/** One line of the journal. Holds no text, so it can be shown in any language. */
@Serializable
data class JournalEntry(
    val event: JournalEvent,
    val day: Int,
    val phase: GamePhase,
    /** Null for events of the whole table. */
    val subject: JournalSubject? = null,
    val token: Token? = null,
    /** The role the token belongs to. */
    val author: Role? = null,
    /** The role before and after [JournalEvent.ROLE]. */
    val oldRole: Role? = null,
    val newRole: Role? = null,
    /** The name before [JournalEvent.RENAME]. */
    val oldName: String? = null,
    /** Demon bluffs before and after [JournalEvent.BLUFFS]. */
    val oldBluffs: List<Role?> = emptyList(),
    val newBluffs: List<Role?> = emptyList(),
    /** The nominee of [JournalEvent.NOMINATION], whose [subject] is the nominator. */
    val target: JournalSubject? = null,
    val nominationId: Int? = null,
    val votes: Int = 0,
    val required: Int = 0,
    val outcome: VoteOutcome? = null,
    val isExile: Boolean = false,
)
