package ru.nyxsed.thetome.features.lobby.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.online.EndReason
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer
import ru.nyxsed.thetome.core.domain.online.DealRules
import ru.nyxsed.thetome.core.domain.online.Delivery
import ru.nyxsed.thetome.core.domain.online.RoundPlan
import ru.nyxsed.thetome.core.domain.online.SeatIssue
import ru.nyxsed.thetome.core.domain.online.SeatSync.isFree
import ru.nyxsed.thetome.core.presentation.components.GameScreenBackground
import ru.nyxsed.thetome.core.presentation.components.NoticeBanner
import ru.nyxsed.thetome.core.presentation.components.dragReorder
import ru.nyxsed.thetome.core.presentation.components.draggedItem
import ru.nyxsed.thetome.core.presentation.components.outlinedButtonBorder
import ru.nyxsed.thetome.core.presentation.components.rememberDragReorderState
import ru.nyxsed.thetome.features.deal.presentation.DealState
import ru.nyxsed.thetome.features.deal.presentation.DealViewModel
import ru.nyxsed.thetome.features.deal.presentation.problem
import ru.nyxsed.thetome.features.game.presentation.components.RolePickerDialog
import ru.nyxsed.thetome.ui.theme.DarkPurple

private val OnlineGreen = Color(0xFF2E7D32)
private val Gray = Color(0xFF6B6B6B)
private val Red = Color(0xFF8C1C13)
private val Orange = Color(0xFF8A5A00)

private enum class Question { REDEAL, SEND_INCOMPLETE, NEW_GAME, CLOSE_ROOM }

/**
 * The online room: the invitation and one list of the seats. Players may look at it while the
 * roles are hidden; they are, unless the screen was opened for them.
 */
@Composable
fun RoomScreen(
    startWithRoles: Boolean,
    onToGame: () -> Unit,
    onNewGame: () -> Unit,
    lobbyViewModel: LobbyViewModel = hiltViewModel(),
    dealViewModel: DealViewModel = hiltViewModel(),
) {
    val lobby by lobbyViewModel.state.collectAsState()
    val deal by dealViewModel.state.collectAsState()
    val plan = deal.plan
    val seats = deal.seats

    var rolesHidden by rememberSaveable { mutableStateOf(!startWithRoles) }
    // with no roles assigned there is nothing to hide
    val showRoles = !rolesHidden || !deal.hasRoles

    var question by remember { mutableStateOf<Question?>(null) }
    /** The seat whose shown role is being picked. */
    var picking by remember { mutableStateOf<Int?>(null) }
    /** The seat whose role is being assigned by hand. */
    var assigning by remember { mutableStateOf<Int?>(null) }
    var namingSeat by remember { mutableStateOf<Int?>(null) }
    var removing by remember { mutableStateOf<LobbyPlayer?>(null) }

    val listState = rememberLazyListState()
    val reorder = rememberDragReorderState(listState, seats.map { "seat-${it.id}" })
    val seatsByKey = seats.associateBy { "seat-${it.id}" }

    fun dealRoles() {
        rolesHidden = false
        dealViewModel.dealRandomly()
    }

    GameScreenBackground(null)
    if (plan == null) return

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp

    val header: LazyListScope.() -> Unit = {
        item(key = "invitation") {
            Invitation(
                state = lobby,
                qrSize = if (isLandscape) 180 else 220,
                onCreateRoom = lobbyViewModel::createRoom,
                onReconnect = lobbyViewModel::reconnect,
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp),
    ) {
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (isLandscape) {
                LazyColumn(modifier = Modifier.weight(1f).fillMaxHeight(), content = header)
                Spacer(Modifier.width(16.dp))
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1.4f).fillMaxHeight().dragReorder(reorder) { keys ->
                    dealViewModel.reorderSeats(keys.mapNotNull { seatsByKey[it]?.id })
                },
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!isLandscape) header()

                item(key = "controls") {
                    DealControls(
                        lobby = lobby,
                        deal = deal,
                        showRoles = showRoles,
                        onDeal = { if (deal.hasRoles) question = Question.REDEAL else dealRoles() },
                    )
                }

                itemsIndexed(reorder.keys, key = { _, key -> key }) { index, key ->
                    val seat = seatsByKey[key] ?: return@itemsIndexed
                    // the stored place, which the shown one may be ahead of while dragging
                    val stored = seats.indexOf(seat)
                    val player = lobby.playerAt(seat)
                    SeatRow(
                        modifier = Modifier.draggedItem(reorder, key),
                        number = index + 1,
                        seat = seat,
                        player = player,
                        // without a connection nothing is known about who is online now
                        isLive = lobby.connection == LobbyConnection.CONNECTED,
                        showRoles = showRoles,
                        issue = DealRules.issue(seats, stored),
                        delivery = plan.delivery(seat),
                        onClick = { assigning = stored },
                        onPick = { picking = stored },
                        onAdd = { namingSeat = stored },
                        onRemove = {
                            if (player != null) removing = player
                            else lobbyViewModel.removePlayerWithoutPhone(stored)
                        },
                    )
                }

                if (lobby.unseated.isNotEmpty()) {
                    item(key = "unseated-title") {
                        Text(stringResource(R.string.text_lobby_unseated), color = Red)
                    }
                    lobby.unseated.forEach { player ->
                        item(key = "unseated-${player.id}") {
                            SeatCard {
                                StatusDot(lobby.connection == LobbyConnection.CONNECTED && player.online)
                                Text(player.name, modifier = Modifier.weight(1f), color = Color.Black)
                                RowButton(Icons.Default.Close, R.string.text_lobby_remove) { removing = player }
                            }
                        }
                    }
                }

                item(key = "room-actions") {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        TextButton(onClick = { question = Question.NEW_GAME }) {
                            Text(stringResource(R.string.text_deal_new_game))
                        }
                        if (lobby.phase == LobbyPhase.Open) {
                            TextButton(enabled = !lobby.isClosing, onClick = { question = Question.CLOSE_ROOM }) {
                                Text(stringResource(R.string.text_lobby_close))
                            }
                        }
                    }
                }
            }
        }

        val blocked = plan.blockingSeats()
        if (showRoles && deal.hasRoles && blocked.isNotEmpty()) {
            Text(
                text = stringResource(R.string.text_deal_blocked, blocked.joinToString { "${it + 1}" }),
                modifier = Modifier.fillMaxWidth(),
                color = Red,
                textAlign = TextAlign.Center,
            )
        }
        if (deal.hasRoles) {
            Button(
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp).height(52.dp),
                enabled = plan.canSend && plan.hasUnsentChanges,
                onClick = {
                    val incomplete = deal.online.outbox.round == null &&
                        (plan.freeSeats > 0 || plan.unseated.isNotEmpty())
                    if (incomplete) question = Question.SEND_INCOMPLETE else dealViewModel.send()
                },
            ) {
                Text(
                    text = stringResource(
                        if (deal.online.outbox.round == null) R.string.text_deal_send
                        else R.string.text_deal_send_changes
                    ),
                    fontSize = 16.sp,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (deal.hasRoles) {
                BottomButton(
                    text = if (rolesHidden) R.string.text_lobby_to_roles else R.string.text_deal_hide,
                    onClick = { rolesHidden = !rolesHidden },
                )
            }
            // the game goes on without the server
            BottomButton(text = R.string.text_lobby_to_game, onClick = onToGame)
        }
    }

    question?.let { asked ->
        val (title, message) = when (asked) {
            Question.REDEAL -> R.string.text_deal_again_question to
                stringResource(R.string.text_deal_again_attention)

            Question.SEND_INCOMPLETE -> R.string.text_deal_incomplete_question to incompleteText(plan)

            Question.NEW_GAME -> R.string.text_deal_new_game_question to
                stringResource(R.string.text_deal_new_game_attention)

            Question.CLOSE_ROOM -> R.string.text_lobby_close_question to
                stringResource(R.string.text_lobby_close_attention)
        }
        ConfirmDialog(
            title = stringResource(title),
            text = message,
            onConfirm = {
                question = null
                when (asked) {
                    Question.REDEAL -> dealRoles()
                    Question.SEND_INCOMPLETE -> dealViewModel.send()
                    Question.NEW_GAME -> dealViewModel.newGame(onReady = onNewGame)
                    Question.CLOSE_ROOM -> lobbyViewModel.closeRoom(onClosed = onToGame)
                }
            },
            onDismiss = { question = null },
        )
    }

    namingSeat?.let { index ->
        NameDialog(
            onConfirm = { name ->
                lobbyViewModel.addPlayerWithoutPhone(index, name)
                namingSeat = null
            },
            onDismiss = { namingSeat = null },
        )
    }

    removing?.let { player ->
        ConfirmDialog(
            title = stringResource(R.string.text_lobby_remove_question, player.name),
            text = null,
            onConfirm = {
                lobbyViewModel.removeRoomPlayer(player.id)
                removing = null
            },
            onDismiss = { removing = null },
        )
    }

    assigning?.let { index ->
        if (index !in seats.indices) return@let
        RolePickerDialog(
            availableRoles = DealRules.freeRoles(seats, index, deal.game.chosenRoles.orEmpty()),
            sceneryRoles = deal.game.scenery?.roles,
            onSelectRole = { role ->
                rolesHidden = false
                dealViewModel.changeRole(index, role)
                assigning = null
            },
            onDismiss = { assigning = null },
        )
    }

    picking?.let { index ->
        val seat = seats.getOrNull(index) ?: return@let
        val scenery = deal.game.scenery?.roles.orEmpty()
        val lunatic = DealRules.isLunatic(seat)
        val options = if (lunatic) {
            DealRules.demonOptions(scenery)
        } else {
            DealRules.coverOptions(seats, index, scenery, deal.game.chosenRoles.orEmpty())
        }
        RolePickerDialog(
            availableRoles = options,
            sceneryRoles = scenery,
            onSelectRole = { role ->
                // the dialog can also list other roles, only a fitting one is accepted
                if (role != null && role in options) {
                    if (lunatic) dealViewModel.chooseDemon(index, role) else dealViewModel.chooseCover(index, role)
                }
                picking = null
            },
            onDismiss = { picking = null },
        )
    }
}

@Composable
private fun RowScope.BottomButton(text: Int, onClick: () -> Unit) {
    OutlinedButton(
        modifier = Modifier.weight(1f).height(52.dp),
        onClick = onClick,
        border = outlinedButtonBorder(),
    ) {
        Text(stringResource(text), fontSize = 16.sp, textAlign = TextAlign.Center)
    }
}

/** QR code, room code and the state of the connection, or what is wrong with the room. */
@Composable
private fun Invitation(state: LobbyState, qrSize: Int, onCreateRoom: () -> Unit, onReconnect: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(8.dp))
        when (val phase = state.phase) {
            LobbyPhase.Creating -> {
                CircularProgressIndicator()
                Spacer(Modifier.height(16.dp))
                LobbyText(stringResource(R.string.text_lobby_creating))
            }

            is LobbyPhase.CreateFailed -> LobbyNotice(
                title = stringResource(R.string.text_lobby_create_failed),
                text = stringResource(phase.message) + "\n" + state.room?.serverUrl.orEmpty(),
                button = stringResource(R.string.text_lobby_retry),
                onClick = onCreateRoom,
            )

            is LobbyPhase.Ended -> EndedNotice(phase.reason, onCreateRoom, onReconnect)

            LobbyPhase.Open -> {
                state.qr?.let { qr ->
                    Image(
                        modifier = Modifier.size(qrSize.dp),
                        bitmap = qr.asImageBitmap(),
                        contentDescription = stringResource(R.string.text_lobby_qr),
                        // keeps the modules sharp for the camera
                        filterQuality = FilterQuality.None,
                    )
                }
                Spacer(Modifier.height(8.dp))
                LobbyText(stringResource(R.string.text_lobby_title))
                Text(
                    text = state.room?.roomCode.orEmpty(),
                    color = Color.Black,
                    fontSize = 40.sp,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 6.sp,
                )
                LobbyText(state.room?.joinUrl.orEmpty(), size = 13)
                Spacer(Modifier.height(8.dp))
                ConnectionStatus(state.connection)
            }
        }
        state.error?.let { Text(stringResource(it), color = Red, textAlign = TextAlign.Center) }
        Spacer(Modifier.height(8.dp))
    }
}

/** Random dealing and what the players have received. */
@Composable
private fun DealControls(lobby: LobbyState, deal: DealState, showRoles: Boolean, onDeal: () -> Unit) {
    val plan = deal.plan ?: return
    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        // a lost connection is told by the invitation, here is what else may be wrong
        val problem = deal.online.problem()
        if (problem != null && lobby.phase == LobbyPhase.Open && lobby.connection == LobbyConnection.CONNECTED) {
            NoticeBanner(
                text = stringResource(problem.text),
                color = problem.color,
                icon = Icons.Default.Warning,
                filled = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        LobbyText(stringResource(R.string.text_lobby_seats, deal.seats.size, lobby.roomPlayers?.size ?: 0))

        if (deal.hasRoles) {
            val summary = when {
                deal.online.outbox.round == null -> stringResource(R.string.text_deal_not_sent)
                plan.hasUnsentChanges -> stringResource(R.string.text_deal_has_changes)
                else -> stringResource(
                    R.string.text_deal_seen_count,
                    deal.seats.count { plan.delivery(it) == Delivery.SEEN },
                    deal.online.outbox.round?.cards?.size ?: 0,
                )
            }
            Text(summary, color = Color.Black, textAlign = TextAlign.Center)
        }

        Button(modifier = Modifier.fillMaxWidth(), enabled = deal.canDeal, onClick = onDeal) {
            Text(stringResource(R.string.text_deal_random), textAlign = TextAlign.Center)
        }
        if (!deal.canDeal) {
            Text(
                stringResource(R.string.text_deal_count_mismatch, deal.seats.size, deal.game.chosenRoles?.size ?: 0),
                color = Red,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
            )
        }
        if (showRoles) {
            Text(stringResource(R.string.text_deal_hint), color = Gray, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SeatRow(
    modifier: Modifier,
    number: Int,
    seat: Player,
    player: LobbyPlayer?,
    isLive: Boolean,
    showRoles: Boolean,
    issue: SeatIssue?,
    delivery: Delivery,
    onClick: () -> Unit,
    onPick: () -> Unit,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
) {
    SeatCard(modifier.clip(RoundedCornerShape(12.dp)).clickable(enabled = showRoles, onClick = onClick)) {
        Text("$number", modifier = Modifier.width(24.dp), color = Gray)
        if (seat.remotePlayerId != null) StatusDot(isLive && player?.online == true)
        val role = seat.role?.takeIf { showRoles }
        role?.let {
            Image(painterResource(it.iconRes), contentDescription = null, modifier = Modifier.size(40.dp))
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(
                text = if (seat.isFree) stringResource(R.string.text_lobby_free_seat) else seat.name.orEmpty(),
                color = if (seat.isFree) Gray else Color.Black,
                fontSize = 17.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val status = when {
                seat.isFree -> null
                seat.remotePlayerId == null -> R.string.text_lobby_no_phone
                !isLive -> null
                player?.online == true -> R.string.text_lobby_player_online
                else -> R.string.text_lobby_player_offline
            }
            status?.let { Text(stringResource(it), color = Gray, fontSize = 12.sp) }
            if (showRoles) RoleLines(seat, issue)
        }
        Column(horizontalAlignment = Alignment.End) {
            val sent = when (delivery) {
                Delivery.NO_PHONE -> null
                Delivery.NOT_SENT -> R.string.text_delivery_not_sent to Gray
                Delivery.CHANGED -> R.string.text_delivery_changed to Orange
                Delivery.QUEUED -> R.string.text_delivery_queued to Orange
                Delivery.DELIVERED -> R.string.text_delivery_delivered to Gray
                Delivery.SEEN -> R.string.text_delivery_seen to OnlineGreen
            }
            if (seat.role != null) {
                sent?.let { (text, color) -> Text(stringResource(text), color = color, fontSize = 12.sp) }
            }
            val canPick = DealRules.hiddenRole(seat) != null || DealRules.isLunatic(seat) ||
                issue == SeatIssue.NEEDS_COVER
            if (showRoles && canPick) {
                TextButton(onClick = onPick) { Text(stringResource(R.string.text_deal_choose)) }
            }
        }
        if (seat.isFree) {
            RowButton(Icons.Default.Edit, R.string.text_lobby_add, onClick = onAdd)
        } else {
            RowButton(Icons.Default.Close, R.string.text_lobby_remove, onClick = onRemove)
        }
    }
}

@Composable
private fun RoleLines(seat: Player, issue: SeatIssue?) {
    Text(
        text = seat.role?.let { stringResource(it.roleName) } ?: stringResource(R.string.text_no_role),
        color = Color.Black,
        fontSize = 14.sp,
    )
    DealRules.hiddenRole(seat)?.let {
        Text(stringResource(R.string.text_deal_actually, stringResource(it.roleName)), color = Red, fontSize = 13.sp)
    }
    if (DealRules.isLunatic(seat)) {
        DealRules.shownRole(seat)?.let {
            Text(stringResource(R.string.text_deal_sees, stringResource(it.roleName)), color = Red, fontSize = 13.sp)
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

@Composable
private fun SeatCard(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(Color.White.copy(alpha = 0.85f), RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = 4.dp)
            .heightIn(min = 52.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun RowButton(
    icon: ImageVector,
    descriptionRes: Int,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(descriptionRes),
            tint = DarkPurple,
        )
    }
}

@Composable
private fun StatusDot(online: Boolean) {
    Box(
        Modifier
            .padding(end = 8.dp)
            .size(10.dp)
            .background(if (online) OnlineGreen else Gray, CircleShape)
    )
}

@Composable
private fun ConnectionStatus(connection: LobbyConnection) {
    val (textRes, color) = when (connection) {
        LobbyConnection.CONNECTING -> R.string.text_lobby_connecting to Gray
        LobbyConnection.CONNECTED -> R.string.text_lobby_connected to OnlineGreen
        LobbyConnection.OFFLINE -> R.string.text_lobby_offline to Red
    }
    Text(stringResource(textRes), color = color, textAlign = TextAlign.Center)
}

@Composable
private fun EndedNotice(reason: EndReason, onCreateRoom: () -> Unit, onReconnect: () -> Unit) {
    when (reason) {
        EndReason.ROOM_GONE -> LobbyNotice(
            title = stringResource(R.string.text_lobby_gone_title),
            text = stringResource(R.string.text_lobby_gone_text),
            button = stringResource(R.string.text_lobby_new_room),
            onClick = onCreateRoom,
        )

        EndReason.REPLACED -> LobbyNotice(
            title = stringResource(R.string.text_lobby_replaced_title),
            text = null,
            button = stringResource(R.string.text_lobby_reconnect),
            onClick = onReconnect,
        )

        EndReason.OUTDATED -> LobbyNotice(
            title = stringResource(R.string.text_lobby_outdated_title),
            text = stringResource(R.string.text_error_outdated),
            button = stringResource(R.string.text_lobby_retry),
            onClick = onReconnect,
        )
    }
}

@Composable
private fun LobbyNotice(title: String, text: String?, button: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth()
            // clear of the settings button in the corner
            .padding(start = 40.dp, end = 40.dp, top = 8.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LobbyText(title, size = 22)
        text?.let { LobbyText(it) }
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors()) {
            Text(button, color = Color.White)
        }
    }
}

@Composable
private fun LobbyText(text: String, size: Int = 16) {
    Text(text = text, color = Color.Black, fontSize = size.sp, textAlign = TextAlign.Center)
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
private fun ConfirmDialog(title: String, text: String?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = text?.let { { Text(it) } },
        confirmButton = { TextButton(onClick = onConfirm) { Text(stringResource(R.string.text_yes)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.text_cancel)) } },
    )
}

@Composable
private fun NameDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.text_lobby_add_manual)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(24) },
                label = { Text(stringResource(R.string.text_name)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onConfirm(name) }) {
                Text(stringResource(R.string.text_ok))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.text_cancel)) } },
    )
}
