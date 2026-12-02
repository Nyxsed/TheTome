package ru.nyxsed.thetome.core.domain.models

import kotlinx.serialization.Serializable

/** A finished vote. Players are told by their seat numbers, [GONE] for a deleted one. */
@Serializable
data class Nomination(
    val id: Int,
    val day: Int,
    val nominatorId: Int,
    val nomineeId: Int,
    val votes: Int,
    /** The votes needed at the moment of the voting. */
    val required: Int,
    /** A traveller is exiled, not executed. */
    val isExile: Boolean = false,
    /** The nominee was executed or exiled. */
    val executed: Boolean = false,
) {
    val passed: Boolean get() = votes >= required

    companion object {
        const val GONE = -1
    }
}

enum class VoteOutcome {
    NOT_ENOUGH,
    ON_BLOCK,
    TIE,
    EXILE_PASSED,
    EXILE_FAILED,
}
