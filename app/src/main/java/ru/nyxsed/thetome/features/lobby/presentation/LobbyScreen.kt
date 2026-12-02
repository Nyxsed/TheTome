package ru.nyxsed.thetome.features.lobby.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.core.domain.models.online.EndReason
import ru.nyxsed.thetome.core.domain.models.online.LobbyPlayer
import ru.nyxsed.thetome.core.domain.online.SeatSync.isFree
import ru.nyxsed.thetome.core.presentation.components.GameScreenBackground
import ru.nyxsed.thetome.core.presentation.components.dragReorder
import ru.nyxsed.thetome.core.presentation.components.draggedItem
import ru.nyxsed.thetome.core.presentation.components.rememberDragReorderState
import ru.nyxsed.thetome.core.presentation.components.outlinedButtonBorder
import ru.nyxsed.thetome.ui.theme.DarkPurple

private val OnlineGreen = Color(0xFF2E7D32)
private val OfflineGray = Color(0xFF8A8A8A)
private val ErrorRed = Color(0xFF8C1C13)

class LobbyActions(
    val onToGame: () -> Unit,
    val onToRoles: () -> Unit,
    val onCreateRoom: () -> Unit,
    val onReconnect: () -> Unit,
    val onCloseRoom: () -> Unit,
    val onRemoveRoomPlayer: (String) -> Unit,
    val onAddPlayerWithoutPhone: (Int, String) -> Unit,
    val onRemovePlayerWithoutPhone: (Int) -> Unit,
    val onReorderSeats: (List<Int>) -> Unit,
)

@Composable
fun LobbyScreen(
    viewModel: LobbyViewModel = hiltViewModel(),
    onToGameClicked: () -> Unit,
    onRolesClicked: () -> Unit,
) {
    val state by viewModel.state.collectAsState()

    LobbyContent(
        state = state,
        actions = LobbyActions(
            onToGame = onToGameClicked,
            onToRoles = onRolesClicked,
            onCreateRoom = viewModel::createRoom,
            onReconnect = viewModel::reconnect,
            onCloseRoom = { viewModel.closeRoom(onClosed = onToGameClicked) },
            onRemoveRoomPlayer = viewModel::removeRoomPlayer,
            onAddPlayerWithoutPhone = viewModel::addPlayerWithoutPhone,
            onRemovePlayerWithoutPhone = viewModel::removePlayerWithoutPhone,
            onReorderSeats = viewModel::reorderSeats,
        )
    )
}

@Composable
fun LobbyContent(state: LobbyState, actions: LobbyActions) {
    GameScreenBackground(null)

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    val modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 16.dp)

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when (val phase = state.phase) {
                LobbyPhase.Creating -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = DarkPurple)
                    Spacer(Modifier.height(16.dp))
                    LobbyText(stringResource(R.string.text_lobby_creating))
                }

                is LobbyPhase.CreateFailed -> LobbyNotice(
                    title = stringResource(R.string.text_lobby_create_failed),
                    text = stringResource(phase.message) + "\n" + state.room?.serverUrl.orEmpty(),
                    button = stringResource(R.string.text_lobby_retry),
                    onClick = actions.onCreateRoom,
                )

                is LobbyPhase.Ended -> EndedNotice(phase.reason, actions)

                LobbyPhase.Open -> if (isLandscape) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) { invitation(state, qrSize = 180) }
                        Spacer(Modifier.width(16.dp))
                        SeatList(state, actions, Modifier.weight(1.4f).fillMaxHeight()) {}
                    }
                } else {
                    SeatList(state, actions, Modifier.fillMaxSize()) { invitation(state, qrSize = 220) }
                }
            }
        }

        if (state.phase == LobbyPhase.Open) {
            Button(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(52.dp),
                onClick = actions.onToRoles,
                colors = ButtonDefaults.buttonColors().copy(containerColor = DarkPurple)
            ) {
                Text(stringResource(R.string.text_lobby_to_roles), color = Color.White, fontSize = 16.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (state.phase == LobbyPhase.Open) {
                CloseRoomButton(Modifier.weight(1f), state.isClosing, actions.onCloseRoom)
            }
            // the game goes on without the server
            OutlinedButton(
                modifier = Modifier.weight(1f).height(56.dp),
                onClick = actions.onToGame,
                border = outlinedButtonBorder(),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkPurple)
            ) {
                Text(stringResource(R.string.text_lobby_to_game), fontSize = 16.sp)
            }
        }
    }
}

/** QR code, room code and the state of the connection. */
private fun LazyListScope.invitation(state: LobbyState, qrSize: Int) {
    item(key = "invitation") {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(8.dp))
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
            state.error?.let {
                Text(stringResource(it), color = ErrorRed, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SeatList(
    state: LobbyState,
    actions: LobbyActions,
    modifier: Modifier,
    header: LazyListScope.() -> Unit,
) {
    var namingSeat by remember { mutableStateOf<Int?>(null) }
    var removing by remember { mutableStateOf<LobbyPlayer?>(null) }

    val listState = rememberLazyListState()
    val reorder = rememberDragReorderState(listState, state.seats.map { "seat-${it.id}" })
    val seatsByKey = state.seats.associateBy { "seat-${it.id}" }

    LazyColumn(
        state = listState,
        modifier = modifier.dragReorder(reorder) { keys ->
            actions.onReorderSeats(keys.mapNotNull { seatsByKey[it]?.id })
        },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        header()

        item(key = "count") {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                LobbyText(
                    stringResource(R.string.text_lobby_seats, state.seats.size, state.roomPlayers?.size ?: 0)
                )
            }
        }

        itemsIndexed(reorder.keys, key = { _, key -> key }) { index, key ->
            val seat = seatsByKey[key] ?: return@itemsIndexed
            val player = state.playerAt(seat)
            SeatRow(
                modifier = Modifier.draggedItem(reorder, key),
                number = index + 1,
                seat = seat,
                player = player,
                // without a connection nothing is known about who is online now
                isLive = state.connection == LobbyConnection.CONNECTED,
                // the actions address the stored order, which the shown one may be ahead of
                onAdd = { namingSeat = state.seats.indexOf(seat) },
                onRemove = {
                    if (player != null) removing = player
                    else actions.onRemovePlayerWithoutPhone(state.seats.indexOf(seat))
                },
            )
        }

        if (state.unseated.isNotEmpty()) {
            item(key = "unseated-title") {
                Text(stringResource(R.string.text_lobby_unseated), color = ErrorRed)
            }
            state.unseated.forEach { player ->
                item(key = "unseated-${player.id}") {
                    SeatCard {
                        StatusDot(state.connection == LobbyConnection.CONNECTED && player.online)
                        Text(player.name, modifier = Modifier.weight(1f), color = Color.Black)
                        RowButton(Icons.Default.Close, R.string.text_lobby_remove) { removing = player }
                    }
                }
            }
        }
    }

    namingSeat?.let { index ->
        NameDialog(
            onConfirm = { name ->
                actions.onAddPlayerWithoutPhone(index, name)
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
                actions.onRemoveRoomPlayer(player.id)
                removing = null
            },
            onDismiss = { removing = null },
        )
    }
}

@Composable
private fun SeatRow(
    modifier: Modifier,
    number: Int,
    seat: Player,
    player: LobbyPlayer?,
    isLive: Boolean,
    onAdd: () -> Unit,
    onRemove: () -> Unit,
) {
    SeatCard(modifier) {
        Text("$number", modifier = Modifier.width(24.dp), color = OfflineGray)
        if (seat.remotePlayerId != null) StatusDot(isLive && player?.online == true)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (seat.isFree) stringResource(R.string.text_lobby_free_seat) else seat.name.orEmpty(),
                color = if (seat.isFree) OfflineGray else Color.Black,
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
            status?.let { Text(stringResource(it), color = OfflineGray, fontSize = 12.sp) }
        }
        if (seat.isFree) {
            RowButton(Icons.Default.Edit, R.string.text_lobby_add, onClick = onAdd)
        } else {
            RowButton(Icons.Default.Close, R.string.text_lobby_remove, onClick = onRemove)
        }
    }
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
            .background(if (online) OnlineGreen else OfflineGray, CircleShape)
    )
}

@Composable
private fun ConnectionStatus(connection: LobbyConnection) {
    val (textRes, color) = when (connection) {
        LobbyConnection.CONNECTING -> R.string.text_lobby_connecting to OfflineGray
        LobbyConnection.CONNECTED -> R.string.text_lobby_connected to OnlineGreen
        LobbyConnection.OFFLINE -> R.string.text_lobby_offline to ErrorRed
    }
    Text(stringResource(textRes), color = color, textAlign = TextAlign.Center)
}

@Composable
private fun EndedNotice(reason: EndReason, actions: LobbyActions) {
    when (reason) {
        EndReason.ROOM_GONE -> LobbyNotice(
            title = stringResource(R.string.text_lobby_gone_title),
            text = stringResource(R.string.text_lobby_gone_text),
            button = stringResource(R.string.text_lobby_new_room),
            onClick = actions.onCreateRoom,
        )

        EndReason.REPLACED -> LobbyNotice(
            title = stringResource(R.string.text_lobby_replaced_title),
            text = null,
            button = stringResource(R.string.text_lobby_reconnect),
            onClick = actions.onReconnect,
        )

        EndReason.OUTDATED -> LobbyNotice(
            title = stringResource(R.string.text_lobby_outdated_title),
            text = stringResource(R.string.text_error_outdated),
            button = stringResource(R.string.text_lobby_retry),
            onClick = actions.onReconnect,
        )
    }
}

@Composable
private fun LobbyNotice(title: String, text: String?, button: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        LobbyText(title, size = 22)
        text?.let { LobbyText(it) }
        Button(onClick = onClick, colors = ButtonDefaults.buttonColors().copy(containerColor = DarkPurple)) {
            Text(button, color = Color.White)
        }
    }
}

@Composable
private fun LobbyText(text: String, size: Int = 16) {
    Text(text = text, color = Color.Black, fontSize = size.sp, textAlign = TextAlign.Center)
}

@Composable
private fun CloseRoomButton(modifier: Modifier, isClosing: Boolean, onCloseRoom: () -> Unit) {
    var asking by remember { mutableStateOf(false) }

    OutlinedButton(
        modifier = modifier.height(56.dp),
        enabled = !isClosing,
        onClick = { asking = true },
        border = outlinedButtonBorder(),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkPurple)
    ) {
        Text(stringResource(R.string.text_lobby_close), textAlign = TextAlign.Center)
    }

    if (asking) {
        ConfirmDialog(
            title = stringResource(R.string.text_lobby_close_question),
            text = stringResource(R.string.text_lobby_close_attention),
            onConfirm = {
                asking = false
                onCloseRoom()
            },
            onDismiss = { asking = false },
        )
    }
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
