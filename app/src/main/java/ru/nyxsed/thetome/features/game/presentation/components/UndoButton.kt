package ru.nyxsed.thetome.features.game.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.undo.UndoAction
import ru.nyxsed.thetome.core.domain.undo.UndoEntry

@Composable
fun UndoButton(entry: UndoEntry, tint: Color, onClick: () -> Unit) {
    val action = stringResource(entry.action.titleRes)
    // a player without a name is told apart by the role, then by the seat number
    val target = entry.player?.let { player ->
        player.name?.takeIf { it.isNotBlank() }
            ?: player.role?.let { stringResource(it.roleName) }
            ?: "№${player.id + 1}"
    }
    Text(
        text = "↶ " + stringResource(R.string.text_undo, if (target == null) action else "$action ($target)"),
        modifier = Modifier
            .fillMaxHeight()
            .clickable(onClick = onClick)
            .wrapContentHeight()
            .padding(horizontal = 16.dp),
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private val UndoAction.titleRes: Int
    get() = when (this) {
        UndoAction.DEATH -> R.string.undo_death
        UndoAction.REVIVAL -> R.string.undo_revival
        UndoAction.GHOST_VOTE -> R.string.undo_ghost_vote
        UndoAction.RENAME -> R.string.undo_rename
        UndoAction.ROLE -> R.string.undo_role
        UndoAction.ALIGNMENT -> R.string.undo_alignment
        UndoAction.RED_HERRING -> R.string.undo_red_herring
        UndoAction.NIGHT_DEATH -> R.string.undo_night_death
        UndoAction.ADD_TOKEN -> R.string.undo_add_token
        UndoAction.DELETE_TOKEN -> R.string.undo_delete_token
        UndoAction.ADD_PLAYER -> R.string.undo_add_player
        UndoAction.DELETE_PLAYER -> R.string.undo_delete_player
        UndoAction.BLUFFS -> R.string.undo_bluffs
        UndoAction.REORDER -> R.string.undo_reorder
        UndoAction.MOVE -> R.string.undo_move
        UndoAction.NOMINATION -> R.string.undo_nomination
        UndoAction.EXECUTION -> R.string.undo_execution
    }
