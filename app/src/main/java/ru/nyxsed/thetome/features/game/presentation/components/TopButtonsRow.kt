package ru.nyxsed.thetome.features.game.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.Role


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TopButtonsRow(
    modifier: Modifier = Modifier,
    menuItems: List<CardsMenuItem> = emptyList(),
    sceneryRoles: List<Role>?,
    positionMode: Boolean,
    iconTint: Color,
    onEditClicked: () -> Unit,
    onMemoClicked: () -> Unit,
    onShareClicked: () -> Unit,
    onAddPlayerClicked: () -> Unit,
    onLockClicked: () -> Unit,
    onJournalClicked: () -> Unit,
    /** Set in online games, shows the button that opens the lobby. */
    onLobbyClicked: (() -> Unit)? = null,
) {
    var isMenuExpanded by remember { mutableStateOf(false) }
    var isDialogVisible by remember { mutableStateOf(false) }
    var dialogItem by remember { mutableStateOf<CardsMenuItem?>(null) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, start = 8.dp, end = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlainIconButton(
            onClick = {
                onLockClicked()
            },
            icon = {
                Icon(
                    contentDescription = "Lock",
                    // open while the circles can be moved freely
                    painter = if (positionMode) {
                        painterResource(R.drawable.ic_lock_open)
                    } else {
                        rememberVectorPainter(Icons.Default.Lock)
                    },
                    modifier = Modifier.size(32.dp),
                    tint = iconTint
                )
            }
        )

        Spacer(modifier = Modifier.width(4.dp))
        PlainIconButton(
            onClick = {
                isMenuExpanded = true
            },
            icon = {
                Icon(
                    contentDescription = "Cards",
                    imageVector = Icons.Default.DateRange,
                    modifier = Modifier.size(32.dp),
                    tint = iconTint
                )
            }
        )

        DropdownMenu(
            expanded = isMenuExpanded,
            onDismissRequest = { isMenuExpanded = false }
        ) {
            menuItems.forEach { item ->
                DropdownMenuItem(
                    text = { Text(stringResource(item.titleId)) },
                    onClick = {
                        isMenuExpanded = false

                        if (item.showPickerDialog) {
                            dialogItem = item
                            isDialogVisible = true
                        } else {
                            item.onClick(null)
                        }
                    }
                )
            }
        }

//        Spacer(modifier = Modifier.width(4.dp))
//        PlainIconButton(
//            onClick = onMemoClicked,
//            icon = {
//                Icon(
//                    contentDescription = "memo",
//                    imageVector = Icons.Default.Edit,
//                    tint = Color.White
//                )
//            }
//        ) // not used often

        Spacer(modifier = Modifier.width(4.dp))
        PlainIconButton(
            onClick = onEditClicked,
            icon = {
                Icon(
                    contentDescription = "edit",
                    imageVector = Icons.Default.Edit,
                    modifier = Modifier.size(32.dp),
                    tint = iconTint
                )
            }
        )

        Spacer(modifier = Modifier.width(4.dp))
        PlainIconButton(
            onClick = onAddPlayerClicked,
            icon = {
                Icon(
                    contentDescription = "add player",
                    imageVector = Icons.Default.Add,
                    modifier = Modifier.size(32.dp),
                    tint = iconTint
                )
            }
        )

        Spacer(modifier = Modifier.width(4.dp))
        PlainIconButton(
            onClick = onJournalClicked,
            icon = {
                Icon(
                    contentDescription = "journal",
                    imageVector = Icons.AutoMirrored.Filled.List,
                    modifier = Modifier.size(32.dp),
                    tint = iconTint
                )
            }
        )

        if (onLobbyClicked != null) {
            Spacer(modifier = Modifier.width(4.dp))
            PlainIconButton(
                onClick = onLobbyClicked,
                icon = {
                    Icon(
                        contentDescription = "lobby",
                        imageVector = Icons.Default.Person,
                        modifier = Modifier.size(32.dp),
                        tint = iconTint
                    )
                }
            )
        }

//        Spacer(modifier = Modifier.width(4.dp))
//        PlainIconButton(
//            onClick = onShareClicked,
//            icon = {
//                Icon(
//                    contentDescription = "share",
//                    imageVector = Icons.Default.Share,
//                    tint = Color.White
//                )
//            }
//        ) // not used often

        if (isDialogVisible) {
            RolePickerDialog(
                availableRoles = sceneryRoles,
                onSelectRole = {
                    dialogItem?.onClick(it)
                    isDialogVisible = false
                    dialogItem = null
                },
                onDismiss = {
                    isDialogVisible = false
                    dialogItem = null
                }
            )
        }
    }
}

data class CardsMenuItem(
    val titleId: Int,
    val showPickerDialog: Boolean = false,
    val onClick: (Role?) -> Unit,
)