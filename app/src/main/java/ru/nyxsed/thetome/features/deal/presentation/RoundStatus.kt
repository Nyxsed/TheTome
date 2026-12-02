package ru.nyxsed.thetome.features.deal.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.online.EndReason
import ru.nyxsed.thetome.core.domain.models.online.RoleCard
import ru.nyxsed.thetome.core.domain.online.ConnectionState
import ru.nyxsed.thetome.core.domain.online.RoundPlan
import ru.nyxsed.thetome.core.domain.online.SessionState

/** A problem with the online side of the game that the host should know about. */
data class OnlineProblem(
    @StringRes val text: Int,
    val color: Color,
    /** Nothing is wrong, the host is only told what can be done. */
    val isInfo: Boolean = false,
)

private val ProblemRed = Color(0xFF8C1C13)
private val WaitingOrange = Color(0xFF8A5A00)
private val ReadyPurple = Color(0xFF635A86)

/** Null when everything the host has sent is on the server and the connection is alive. */
fun SessionState.problem(): OnlineProblem? = when {
    room == null -> OnlineProblem(R.string.text_online_no_room, ProblemRed)
    ended == EndReason.ROOM_GONE -> OnlineProblem(R.string.text_lobby_gone_title, ProblemRed)
    ended == EndReason.REPLACED -> OnlineProblem(R.string.text_lobby_replaced_title, ProblemRed)
    ended == EndReason.OUTDATED -> OnlineProblem(R.string.text_lobby_outdated_title, ProblemRed)
    outbox.round?.failure != null -> OnlineProblem(R.string.text_deal_refused, ProblemRed)
    connection != ConnectionState.CONNECTED -> OnlineProblem(
        if (outbox.isPending) R.string.text_online_offline_queued else R.string.text_online_offline,
        ProblemRed,
    )

    outbox.isPending -> OnlineProblem(R.string.text_online_sending, WaitingOrange)
    else -> null
}

/** The most important thing about the online side for the game screen, or null. */
fun onlineNotice(seats: List<Player>, online: SessionState, cardOf: (Role) -> RoleCard): OnlineProblem? {
    online.problem()?.let { return it }
    val plan = RoundPlan(seats, online.players, online.outbox.round, cardOf)
    return when {
        !plan.canSend || !plan.hasUnsentChanges -> null
        online.outbox.round == null -> OnlineProblem(R.string.text_online_ready, ReadyPurple, isInfo = true)
        else -> OnlineProblem(R.string.text_deal_has_changes, WaitingOrange)
    }
}
