package ru.nyxsed.thetome.features.game.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.data.RoleProvider
import ru.nyxsed.thetome.core.domain.answers.FortuneTellerAnswers
import ru.nyxsed.thetome.core.domain.answers.FortuneTellerResult
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.ui.theme.DarkPurple

/** Chooses the two players, marks the red herring and shows the Fortune Teller's yes/no answer. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FortuneTellerDialog(
    game: GameState,
    onChoiceChanged: (List<Int>) -> Unit,
    onRedHerringChanged: (Player?) -> Unit,
    onDismiss: () -> Unit,
) {
    val players = game.players.orEmpty()
    val storedChoice = remember {
        game.nightActions.lastOrNull {
            it.day == game.currentDay &&
                it.phase == game.currentPhase &&
                it.role?.roleName == RoleProvider.FortuneTeller.roleName
        }?.chosenPlayerIds.orEmpty()
            .filter { id -> players.any { it.id == id } }
            .take(2)
    }
    var selected by remember { mutableStateOf(storedChoice) }
    val redHerringId = players.firstOrNull { player ->
        player.tokens.any { it.nameResId == R.string.token_red_herring }
    }?.id
    val answer = if (selected.size == 2) {
        remember(game, selected) { FortuneTellerAnswers.read(game, selected) }
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(RoleProvider.FortuneTeller.roleName),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.fortune_teller_pick_two),
                    fontWeight = FontWeight.Medium,
                    color = Color.Black,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    players.forEach { player ->
                        FilterChip(
                            selected = player.id in selected,
                            onClick = {
                                val newSelection = when {
                                    player.id in selected -> selected - player.id
                                    selected.size < 2 -> selected + player.id
                                    else -> selected
                                }
                                if (newSelection != selected) {
                                    selected = newSelection
                                    onChoiceChanged(newSelection)
                                }
                            },
                            label = { Text(playerLabel(player)) },
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.fortune_teller_red_herring),
                    fontWeight = FontWeight.Medium,
                    color = Color.Black,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    players.forEach { player ->
                        FilterChip(
                            selected = player.id == redHerringId,
                            onClick = {
                                onRedHerringChanged(if (player.id == redHerringId) null else player)
                            },
                            label = { Text(playerLabel(player)) },
                        )
                    }
                }

                if (answer == null) {
                    Text(
                        text = stringResource(R.string.fortune_teller_pick_two_result),
                        color = Color(0xFF6B6B6B),
                        fontSize = 13.sp,
                    )
                } else {
                    Text(
                        text = when (answer.result) {
                            FortuneTellerResult.YES -> stringResource(R.string.answer_yes)
                            FortuneTellerResult.NO -> stringResource(R.string.answer_no)
                            FortuneTellerResult.UNCERTAIN -> stringResource(R.string.answer_yes_or_no)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = DarkPurple,
                        fontSize = if (answer.result == FortuneTellerResult.UNCERTAIN) 40.sp else 64.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    if (answer.caveats.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            answer.caveats.forEach { caveat ->
                                Text(
                                    text = "• " + stringResource(caveat.textRes),
                                    color = Color(0xFF8C1C13),
                                    fontSize = 13.sp,
                                )
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.answer_hint_note),
                    fontSize = 12.sp,
                    color = Color(0xFF6B6B6B),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.text_ok))
            }
        },
    )
}

@Composable
private fun playerLabel(player: Player): String =
    player.name?.takeIf { it.isNotBlank() }
        ?: player.role?.let { stringResource(it.roleName) }
        ?: "№${player.id + 1}"
