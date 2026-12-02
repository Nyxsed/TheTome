package ru.nyxsed.thetome.features.game.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.gameend.GameEndNote
import ru.nyxsed.thetome.core.domain.gameend.GameEndReason
import ru.nyxsed.thetome.core.domain.gameend.GameEndReminder
import ru.nyxsed.thetome.core.presentation.components.NoticeBanner
import ru.nyxsed.thetome.ui.theme.DarkPurple

/** Nothing at all while the game goes on. Tapping the banner tells why and lets hide it. */
@Composable
fun GameEndNotice(reminders: List<GameEndReminder>, onHide: () -> Unit) {
    val first = reminders.firstOrNull() ?: return
    var showDetails by remember { mutableStateOf(false) }

    NoticeBanner(
        text = stringResource(first.titleRes),
        color = DarkPurple,
        icon = Icons.Default.Warning,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        filled = true,
        onClick = { showDetails = true },
    )

    if (showDetails) {
        AlertDialog(
            onDismissRequest = { showDetails = false },
            title = { Text(stringResource(R.string.game_end_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    reminders.forEach { reminder ->
                        Text(stringResource(reminder.titleRes), fontWeight = FontWeight.Bold)
                        Text(stringResource(reminder.reason.textRes))
                        reminder.notes.forEach { Text("⚠ " + stringResource(it.textRes)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDetails = false }) { Text(stringResource(R.string.game_end_close)) }
            },
            dismissButton = {
                TextButton(onClick = {
                    showDetails = false
                    onHide()
                }) { Text(stringResource(R.string.game_end_hide)) }
            },
        )
    }
}

private val GameEndReminder.titleRes: Int
    get() = if (goodWins) R.string.game_end_good else R.string.game_end_evil

private val GameEndReason.textRes: Int
    get() = when (this) {
        GameEndReason.SAINT_EXECUTED -> R.string.game_end_saint
        GameEndReason.DEMON_DEAD -> R.string.game_end_demon_dead
        GameEndReason.TWO_ALIVE -> R.string.game_end_two_alive
        GameEndReason.MAYOR -> R.string.game_end_mayor
    }

private val GameEndNote.textRes: Int
    get() = when (this) {
        GameEndNote.SCARLET_WOMAN -> R.string.game_end_note_scarlet_woman
        GameEndNote.MASTERMIND -> R.string.game_end_note_mastermind
        GameEndNote.IMP_SELF_KILL -> R.string.game_end_note_imp
        GameEndNote.EVIL_TWIN -> R.string.game_end_note_evil_twin
        GameEndNote.ZOMBUUL -> R.string.game_end_note_zombuul
        GameEndNote.IMPAIRED -> R.string.game_end_note_impaired
    }
