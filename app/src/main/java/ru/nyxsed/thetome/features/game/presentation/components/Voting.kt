package ru.nyxsed.thetome.features.game.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Nomination
import ru.nyxsed.thetome.core.domain.voting.VotingDraft
import ru.nyxsed.thetome.core.domain.voting.VotingRules
import ru.nyxsed.thetome.core.domain.voting.VotingWarning
import ru.nyxsed.thetome.ui.theme.DarkPurple

private val PanelShape = RoundedCornerShape(12.dp)

/** The buttons of the voting in the colour of the rest of the game screen. */
@Composable
private fun VotingTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MaterialTheme.colorScheme.copy(
            primary = DarkPurple,
            onPrimary = Color.White,
            // the panels lie right on the light day background
            onSurface = Color.Black,
        ),
        content = content
    )
}

/** A player without a name is told apart by the role, then by the seat number. */
@Composable
private fun playerTitle(game: GameState, id: Int): String {
    val player = game.players?.find { it.id == id }
    return player?.name?.takeIf { it.isNotBlank() }
        ?: player?.role?.let { stringResource(it.roleName) }
        ?: "№${id + 1}"
}

/** Shown during the day: starts a nomination and tells who is about to die. */
@Composable
fun DayVotingBar(
    game: GameState,
    onNominate: () -> Unit,
    onExecute: (Nomination) -> Unit,
) {
    VotingTheme {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = PanelShape,
            color = Color.Transparent,
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(onClick = onNominate) { Text(stringResource(R.string.voting_nominate)) }
                    val block = VotingRules.onBlock(game)
                    Text(
                        text = if (block != null) {
                            stringResource(R.string.voting_on_block, playerTitle(game, block.nomineeId), block.votes)
                        } else {
                            stringResource(R.string.voting_block_empty)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (block != null) {
                        TextButton(onClick = { onExecute(block) }) { Text(stringResource(R.string.voting_execute)) }
                    }
                }
                VotingRules.pendingExiles(game).forEach { exile ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.voting_exile_passed, playerTitle(game, exile.nomineeId)),
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onExecute(exile) }) { Text(stringResource(R.string.voting_exile)) }
                    }
                }
            }
        }
    }
}

/** The big counter in the middle of the table. */
@Composable
fun VoteCounter(game: GameState, draft: VotingDraft) {
    if (!draft.isVoting) return
    Surface(shape = PanelShape) {
        Text(
            text = "${draft.votes} / ${VotingRules.required(game, VotingRules.isExile(game, draft.nomineeId))}",
            fontSize = 36.sp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}

/** Takes the place of the hints while a nomination is being marked. */
@Composable
fun VotingPanel(
    modifier: Modifier,
    game: GameState,
    draft: VotingDraft,
    onAdjust: (Int) -> Unit,
    onFinish: () -> Unit,
    onCancel: () -> Unit,
) {
    VotingTheme {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            shape = PanelShape,
            color = Color.Transparent,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val nominator = draft.nominatorId?.let { playerTitle(game, it) }
                val nominee = draft.nomineeId?.let { playerTitle(game, it) }
                Text(
                    text = when {
                        nominator == null -> stringResource(R.string.voting_pick_nominator)
                        nominee == null -> stringResource(R.string.voting_pick_nominee, nominator)
                        else -> "$nominator → $nominee"
                    },
                    fontSize = 18.sp,
                    textAlign = TextAlign.Center,
                )
                // the buttons stay above the notes, so they are in sight on a small screen
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onCancel) { Text(stringResource(R.string.voting_cancel)) }
                    if (draft.isVoting) {
                        StepButton("−") { onAdjust(-1) }
                        StepButton("+") { onAdjust(+1) }
                        Button(onClick = onFinish) {
                            Text(stringResource(R.string.voting_done), maxLines = 1, softWrap = false)
                        }
                    }
                }
                if (draft.isVoting) {
                    VotingRules.warnings(game, draft).forEach {
                        Text("⚠ " + stringResource(it.textRes), textAlign = TextAlign.Center)
                    }
                    val hint = if (draft.manualVotes == null) R.string.voting_pick_voters else R.string.voting_manual
                    Text(stringResource(hint), textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/** Narrow, so that the whole row of buttons fits the width of a phone. */
@Composable
private fun StepButton(sign: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.width(52.dp),
        contentPadding = PaddingValues(0.dp),
    ) {
        Text(sign, fontSize = 18.sp)
    }
}

/** Asked before the day ends with someone on the block. */
@Composable
fun ExecutionDialog(
    game: GameState,
    nomination: Nomination,
    onExecute: () -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.voting_execute_question, playerTitle(game, nomination.nomineeId))) },
        confirmButton = { TextButton(onClick = onExecute) { Text(stringResource(R.string.voting_yes)) } },
        dismissButton = { TextButton(onClick = onSkip) { Text(stringResource(R.string.voting_no)) } },
    )
}

private val VotingWarning.textRes: Int
    get() = when (this) {
        VotingWarning.DEAD_NOMINATOR -> R.string.voting_warn_dead_nominator
        VotingWarning.ALREADY_NOMINATED -> R.string.voting_warn_nominated
        VotingWarning.ALREADY_WAS_NOMINATED -> R.string.voting_warn_was_nominated
        VotingWarning.NO_GHOST_VOTE -> R.string.voting_warn_no_ghost_vote
    }
