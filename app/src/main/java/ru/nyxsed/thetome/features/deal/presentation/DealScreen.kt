package ru.nyxsed.thetome.features.deal.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.online.DealRules
import ru.nyxsed.thetome.core.domain.online.Delivery
import ru.nyxsed.thetome.core.domain.online.RoundPlan
import ru.nyxsed.thetome.core.domain.online.SeatIssue
import ru.nyxsed.thetome.core.presentation.components.GameScreenBackground
import ru.nyxsed.thetome.features.game.presentation.components.RolePickerDialog
import ru.nyxsed.thetome.core.presentation.components.outlinedButtonBorder
import ru.nyxsed.thetome.ui.theme.DarkPurple

private val Gray = Color(0xFF6B6B6B)
private val Red = Color(0xFF8C1C13)
private val Green = Color(0xFF2E7D32)
private val Orange = Color(0xFF8A5A00)

/** For the host only: it shows the roles, unlike the lobby that players look at. */
@Composable
fun DealScreen(
    viewModel: DealViewModel = hiltViewModel(),
    onAssignManually: () -> Unit,
    onNewGame: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

    DealContent(
        state = state,
        onDeal = viewModel::dealRandomly,
        onAssignManually = onAssignManually,
        onChooseCover = viewModel::chooseCover,
        onChooseDemon = viewModel::chooseDemon,
        onSend = viewModel::send,
        onNewGame = { viewModel.newGame(onReady = onNewGame) },
    )
}

private enum class Question { REDEAL, SEND_INCOMPLETE, NEW_GAME }

@Composable
fun DealContent(
    state: DealState,
    onDeal: () -> Unit,
    onAssignManually: () -> Unit,
    onChooseCover: (Int, Role) -> Unit,
    onChooseDemon: (Int, Role) -> Unit,
    onSend: () -> Unit,
    onNewGame: () -> Unit,
) {
    GameScreenBackground(null)

    var question by remember { mutableStateOf<Question?>(null) }
    /** The seat whose shown role is being picked. */
    var picking by remember { mutableStateOf<Int?>(null) }
    val plan = state.plan ?: return

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item(key = "header") {
                Header(
                    state = state,
                    onDeal = { if (state.hasRoles) question = Question.REDEAL else onDeal() },
                    onAssignManually = onAssignManually,
                )
            }
            itemsIndexed(state.seats, key = { _, seat -> "seat-${seat.id}" }) { index, seat ->
                SeatRole(
                    number = index + 1,
                    seat = seat,
                    issue = DealRules.issue(state.seats, index),
                    delivery = plan.delivery(seat),
                    onPick = { picking = index },
                )
            }
        }

        val blocked = plan.blockingSeats()
        if (state.hasRoles && blocked.isNotEmpty()) {
            Text(
                text = stringResource(R.string.text_deal_blocked, blocked.joinToString { "${it + 1}" }),
                color = Red,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(4.dp))
        Button(
            modifier = Modifier.fillMaxWidth().height(52.dp),
            enabled = plan.canSend && plan.hasUnsentChanges,
            onClick = {
                val incomplete = state.online.outbox.round == null && (plan.freeSeats > 0 || plan.unseated.isNotEmpty())
                if (incomplete) question = Question.SEND_INCOMPLETE else onSend()
            },
            colors = ButtonDefaults.buttonColors()
                .copy(containerColor = DarkPurple, disabledContainerColor = DarkPurple.copy(alpha = 0.4f))
        ) {
            Text(
                text = stringResource(
                    if (state.online.outbox.round == null) R.string.text_deal_send else R.string.text_deal_send_changes
                ),
                color = Color.White,
                fontSize = 16.sp,
            )
        }
        TextButton(onClick = { question = Question.NEW_GAME }) {
            Text(stringResource(R.string.text_deal_new_game), color = DarkPurple)
        }
    }

    question?.let { asked ->
        val (title, message) = when (asked) {
            Question.REDEAL -> stringResource(R.string.text_deal_again_question) to
                stringResource(R.string.text_deal_again_attention)

            Question.SEND_INCOMPLETE -> stringResource(R.string.text_deal_incomplete_question) to
                incompleteText(plan)

            Question.NEW_GAME -> stringResource(R.string.text_deal_new_game_question) to
                stringResource(R.string.text_deal_new_game_attention)
        }
        AlertDialog(
            onDismissRequest = { question = null },
            title = { Text(title) },
            text = { Text(message) },
            confirmButton = {
                TextButton(
                    onClick = {
                        question = null
                        when (asked) {
                            Question.REDEAL -> onDeal()
                            Question.SEND_INCOMPLETE -> onSend()
                            Question.NEW_GAME -> onNewGame()
                        }
                    }
                ) { Text(stringResource(R.string.text_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { question = null }) { Text(stringResource(R.string.text_cancel)) }
            },
        )
    }

    picking?.let { index ->
        val seat = state.seats.getOrNull(index) ?: return@let
        val scenery = state.game.scenery?.roles.orEmpty()
        val lunatic = DealRules.isLunatic(seat)
        val options = if (lunatic) {
            DealRules.demonOptions(scenery)
        } else {
            DealRules.coverOptions(state.seats, index, scenery, state.game.chosenRoles.orEmpty())
        }
        RolePickerDialog(
            availableRoles = options,
            sceneryRoles = scenery,
            onSelectRole = { role ->
                // the dialog can also list other roles, only a fitting one is accepted
                if (role != null && role in options) {
                    if (lunatic) onChooseDemon(index, role) else onChooseCover(index, role)
                }
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun incompleteText(plan: RoundPlan): String {
    val parts = mutableListOf<String>()
    if (plan.freeSeats > 0) parts += stringResource(R.string.text_deal_free_seats, plan.freeSeats)
    if (plan.unseated.isNotEmpty()) {
        parts += stringResource(R.string.text_deal_unseated, plan.unseated.joinToString { it.name })
    }
    return parts.joinToString("\n")
}

@Composable
private fun Header(state: DealState, onDeal: () -> Unit, onAssignManually: () -> Unit) {
    val plan = state.plan ?: return
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.text_deal_title), color = Color.Black, fontSize = 24.sp)

        val problem = state.online.problem()
        if (problem != null) {
            Text(stringResource(problem.text), color = problem.color, textAlign = TextAlign.Center)
        }

        val deliveries = state.seats.map(plan::delivery)
        val summary = when {
            state.online.outbox.round == null -> stringResource(R.string.text_deal_not_sent)
            plan.hasUnsentChanges -> stringResource(R.string.text_deal_has_changes)
            else -> stringResource(
                R.string.text_deal_seen_count,
                deliveries.count { it == Delivery.SEEN },
                state.online.outbox.round?.cards?.size ?: 0,
            )
        }
        Text(summary, color = Color.Black, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                modifier = Modifier.weight(1f),
                enabled = state.canDeal,
                onClick = onDeal,
                colors = ButtonDefaults.buttonColors()
                    .copy(containerColor = DarkPurple, disabledContainerColor = DarkPurple.copy(alpha = 0.4f))
            ) {
                Text(stringResource(R.string.text_deal_random), color = Color.White, textAlign = TextAlign.Center)
            }
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = onAssignManually,
                border = outlinedButtonBorder(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkPurple)
            ) {
                Text(stringResource(R.string.text_deal_manual), textAlign = TextAlign.Center)
            }
        }
        if (!state.canDeal) {
            Text(
                stringResource(R.string.text_deal_count_mismatch, state.seats.size, state.game.chosenRoles?.size ?: 0),
                color = Red,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun SeatRole(number: Int, seat: Player, issue: SeatIssue?, delivery: Delivery, onPick: () -> Unit) {
    val hidden = DealRules.hiddenRole(seat)
    val canPick = hidden != null || DealRules.isLunatic(seat) || issue == SeatIssue.NEEDS_COVER

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("$number", modifier = Modifier.width(24.dp), color = Gray)
        seat.role?.let {
            Image(painterResource(it.iconRes), contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = seat.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.text_lobby_free_seat),
                color = Color.Black,
                fontSize = 16.sp,
            )
            Text(
                text = seat.role?.let { stringResource(it.roleName) } ?: stringResource(R.string.text_no_role),
                color = Color.Black,
                fontSize = 14.sp,
            )
            hidden?.let {
                Text(
                    stringResource(R.string.text_deal_actually, stringResource(it.roleName)),
                    color = Red,
                    fontSize = 13.sp,
                )
            }
            if (DealRules.isLunatic(seat)) {
                DealRules.shownRole(seat)?.let {
                    Text(
                        stringResource(R.string.text_deal_sees, stringResource(it.roleName)),
                        color = Red,
                        fontSize = 13.sp,
                    )
                }
            }
            val issueText = when (issue) {
                SeatIssue.NEEDS_COVER -> R.string.text_deal_needs_cover
                SeatIssue.NEEDS_DEMON -> R.string.text_deal_needs_demon
                SeatIssue.MARIONETTE_NOT_NEIGHBOR -> R.string.text_deal_marionette_far
                SeatIssue.NO_ROLE, null -> null
            }
            issueText?.let { Text(stringResource(it), color = Red, fontSize = 13.sp) }
        }
        Column(horizontalAlignment = Alignment.End) {
            val (statusText, statusColor) = when (delivery) {
                Delivery.NO_PHONE -> R.string.text_lobby_no_phone to Gray
                Delivery.NOT_SENT -> R.string.text_delivery_not_sent to Gray
                Delivery.CHANGED -> R.string.text_delivery_changed to Orange
                Delivery.QUEUED -> R.string.text_delivery_queued to Orange
                Delivery.DELIVERED -> R.string.text_delivery_delivered to Gray
                Delivery.SEEN -> R.string.text_delivery_seen to Green
            }
            Text(stringResource(statusText), color = statusColor, fontSize = 12.sp)
            if (canPick) {
                TextButton(onClick = onPick) { Text(stringResource(R.string.text_deal_choose), color = DarkPurple) }
            }
        }
    }
}
