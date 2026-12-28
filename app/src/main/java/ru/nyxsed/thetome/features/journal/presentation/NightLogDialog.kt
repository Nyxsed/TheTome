package ru.nyxsed.thetome.features.journal.presentation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.NightAction
import ru.nyxsed.thetome.core.domain.models.NightYesNo
import ru.nyxsed.thetome.core.domain.models.Player
import ru.nyxsed.thetome.ui.theme.DarkPurple

/** All recorded night actions grouped by night: who woke, whom they chose and who died. */
@Composable
fun NightLogDialog(
    nightActions: List<NightAction>,
    players: List<Player>,
    onDismiss: () -> Unit,
) {
    val groups = remember(nightActions) {
        nightActions
            .groupBy { it.day to it.phase }
            .toList()
            .sortedWith(compareBy({ it.first.first }, { if (it.first.second == GamePhase.FIRST_NIGHT) 0 else 1 }))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.night_log_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (groups.isEmpty()) {
                    Text(stringResource(R.string.night_log_empty), color = Color(0xFF6B6B6B))
                }
                groups.forEach { (key, actions) ->
                    val (day, phase) = key
                    Text(
                        text = if (phase == GamePhase.FIRST_NIGHT) {
                            stringResource(R.string.journal_night, 1)
                        } else {
                            stringResource(R.string.journal_night, day + 1)
                        },
                        color = DarkPurple,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    )
                    actions.sortedBy { it.priority ?: Int.MAX_VALUE }.forEach { action ->
                        NightActionRow(action, players)
                    }
                }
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
private fun NightActionRow(action: NightAction, players: List<Player>) {
    val actor = action.actorId?.let { playerName(players, it) }
    Row(verticalAlignment = Alignment.Top) {
        action.role?.let { role ->
            Image(
                painter = painterResource(role.iconRes),
                contentDescription = null,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val title = action.role?.let { stringResource(it.roleName) }
                ?: stringResource(R.string.journal_storyteller)
            Text(
                text = if (actor != null) "$title ($actor)" else title,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = Color.Black,
            )
            if (action.chosenPlayerIds.isEmpty() && action.deaths.isEmpty() && action.role != null) {
                Text(stringResource(R.string.night_log_woke), fontSize = 13.sp, color = Color(0xFF6B6B6B))
            }
            if (action.chosenPlayerIds.isNotEmpty()) {
                val chosenNames = mutableListOf<String>()
                for (id in action.chosenPlayerIds) {
                    chosenNames += playerName(players, id)
                }
                Text(
                    text = stringResource(R.string.night_log_chose, chosenNames.joinToString()),
                    fontSize = 13.sp,
                )
            }
            if (action.deaths.isNotEmpty()) {
                val deathNames = mutableListOf<String>()
                for (id in action.deaths) {
                    deathNames += playerName(players, id)
                }
                Text(
                    text = stringResource(R.string.night_log_deaths, deathNames.joinToString()),
                    fontSize = 13.sp,
                    color = Color(0xFF8C1C13),
                )
            }
            action.yesNoResult?.let { result ->
                val text = when (result) {
                    NightYesNo.YES -> stringResource(R.string.answer_yes)
                    NightYesNo.NO -> stringResource(R.string.answer_no)
                    NightYesNo.UNCERTAIN -> stringResource(R.string.answer_yes_or_no)
                }
                Text(
                    text = stringResource(R.string.night_log_result, text),
                    fontSize = 13.sp,
                    color = DarkPurple,
                )
            }
            action.countResult?.let { count ->
                Text(
                    text = stringResource(R.string.night_log_result, count.toString()),
                    fontSize = 13.sp,
                    color = DarkPurple,
                )
            }
        }
    }
}

@Composable
private fun playerName(players: List<Player>, id: Int): String {
    val player = players.find { it.id == id }
    return player?.name?.takeIf { it.isNotBlank() }
        ?: player?.role?.let { stringResource(it.roleName) }
        ?: "№${id + 1}"
}
