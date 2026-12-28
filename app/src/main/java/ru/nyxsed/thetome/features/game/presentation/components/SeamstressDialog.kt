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
import ru.nyxsed.thetome.core.domain.answers.SeamstressAnswers
import ru.nyxsed.thetome.core.domain.models.GameState
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.ui.theme.DarkPurple

/** Chooses two players and shows whether they are on the same side. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeamstressDialog(
    game: GameState,
    onChoiceChanged: (List<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    val players = game.players.orEmpty()
    val holderId = players.firstOrNull {
        it.role?.roleName == RoleProvider.Seamstress.roleName && it.isAlive
    }?.id ?: players.firstOrNull { it.role?.roleName == RoleProvider.Seamstress.roleName }?.id
    val options = players.filter { it.id != holderId }
    val storedChoice = remember {
        game.nightActions.lastOrNull {
            it.day == game.currentDay &&
                it.phase == game.currentPhase &&
                it.role?.roleName == RoleProvider.Seamstress.roleName
        }?.chosenPlayerIds.orEmpty()
            .filter { id -> options.any { it.id == id } }
            .take(2)
    }
    var selected by remember { mutableStateOf(storedChoice) }
    val answer = if (selected.size == 2) {
        remember(game, selected) { SeamstressAnswers.read(game, selected) }
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(RoleProvider.Seamstress.roleName),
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
                    options.forEach { player ->
                        FilterChip(
                            selected = player.id in selected,
                            onClick = {
                                val next = when {
                                    player.id in selected -> selected - player.id
                                    selected.size < 2 -> selected + player.id
                                    else -> selected
                                }
                                if (next != selected) {
                                    selected = next
                                    onChoiceChanged(next)
                                }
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
                    val text = when (answer.sameAlignment) {
                        true -> stringResource(R.string.answer_yes)
                        false -> stringResource(R.string.answer_no)
                        null -> stringResource(R.string.answer_yes_or_no)
                    }
                    Text(
                        text = text,
                        modifier = Modifier.fillMaxWidth(),
                        color = DarkPurple,
                        fontSize = if (answer.sameAlignment == null) 40.sp else 64.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    if (answer.caveats.isNotEmpty()) {
                        answer.caveats.forEach { caveat ->
                            Text(
                                text = "• " + stringResource(caveat.textRes),
                                color = Color(0xFF8C1C13),
                                fontSize = 13.sp,
                            )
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
