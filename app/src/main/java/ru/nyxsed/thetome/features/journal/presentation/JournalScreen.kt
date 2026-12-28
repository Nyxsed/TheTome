package ru.nyxsed.thetome.features.journal.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.models.JournalEntry
import ru.nyxsed.thetome.core.domain.models.JournalEvent
import ru.nyxsed.thetome.core.domain.models.JournalSubject
import ru.nyxsed.thetome.core.domain.models.VoteOutcome
import ru.nyxsed.thetome.core.presentation.components.GameScreenBackground
import ru.nyxsed.thetome.features.game.presentation.components.PlainIconButton
import ru.nyxsed.thetome.ui.theme.DarkPurple

@Composable
fun JournalScreen(
    viewModel: JournalViewModel = hiltViewModel(),
    onBackClicked: () -> Unit,
) {
    val ui by viewModel.state.collectAsState()
    val entries = ui.entries
    // in the order of the game, even if the storyteller stepped back to an earlier phase
    val groups = remember(entries) {
        entries.groupBy { it.phase to it.day }.entries.sortedBy { (key, _) -> order(key.first, key.second) }
    }
    var showNightLog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    // opens at the latest events
    LaunchedEffect(entries.size) {
        val count = entries.size + groups.size
        if (count > 0) listState.scrollToItem(count - 1)
    }

    GameScreenBackground(null)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top).asPaddingValues())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(modifier = Modifier.widthIn(max = 500.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlainIconButton(
                    onClick = onBackClicked,
                    icon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.text_back),
                            modifier = Modifier.size(32.dp),
                            tint = DarkPurple
                        )
                    }
                )
                Spacer(Modifier.width(16.dp))
                Text(stringResource(R.string.text_journal), fontSize = 22.sp, color = Color.Black)
                if (ui.nightActions.isNotEmpty()) {
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { showNightLog = true }) {
                        Text(stringResource(R.string.night_log_title), color = DarkPurple)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))

            if (entries.isEmpty()) {
                Text(stringResource(R.string.journal_empty), fontSize = 16.sp, color = Color.Black)
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom).asPaddingValues(),
            ) {
                groups.forEach { (key, lines) ->
                    item { Text(title(key.first, key.second), fontSize = 18.sp, color = DarkPurple) }
                    items(lines) { entry ->
                        Text(
                            text = line(entry),
                            fontSize = 16.sp,
                            color = Color.Black,
                            modifier = Modifier.padding(start = 16.dp),
                        )
                    }
                }
            }
        }
    }

    if (showNightLog) {
        NightLogDialog(
            nightActions = ui.nightActions,
            players = ui.players,
            onDismiss = { showNightLog = false },
        )
    }
}

private fun order(phase: GamePhase, day: Int) = when (phase) {
    GamePhase.PREPARE -> 0
    GamePhase.FIRST_NIGHT -> 1
    GamePhase.DAY -> day * 2
    GamePhase.SECOND_NIGHT -> day * 2 + 1
}

@Composable
private fun title(phase: GamePhase, day: Int): String = when (phase) {
    GamePhase.PREPARE -> stringResource(R.string.journal_setup)
    GamePhase.FIRST_NIGHT -> stringResource(R.string.journal_night, 1)
    GamePhase.DAY -> stringResource(R.string.journal_day, day)
    // the night after day N is the night number N + 1
    GamePhase.SECOND_NIGHT -> stringResource(R.string.journal_night, day + 1)
}

@Composable
private fun line(entry: JournalEntry): String {
    if (entry.event == JournalEvent.BLUFFS) {
        val names = entry.newBluffs.filterNotNull().map { stringResource(it.roleName) }.joinToString()
        val none = stringResource(R.string.journal_none)
        return stringResource(R.string.journal_bluffs, names.ifEmpty { none })
    }
    if (entry.event == JournalEvent.NOMINATION) return nominationLine(entry)
    val subject = entry.subject ?: return ""
    if (entry.event == JournalEvent.EXECUTION) {
        val text = if (entry.isExile) R.string.journal_exiled else R.string.journal_executed
        return stringResource(text, who(subject, withRole = true))
    }
    // after a role change the role is in the text itself
    val who = who(subject, withRole = entry.event != JournalEvent.ROLE)
    val token = entry.token?.let { stringResource(it.nameResId) }.orEmpty()
    val what = when (entry.event) {
        JournalEvent.DEATH -> stringResource(R.string.journal_death)
        JournalEvent.REVIVAL -> stringResource(R.string.journal_revival)
        JournalEvent.GHOST_VOTE_SPENT -> stringResource(R.string.journal_ghost_spent)
        JournalEvent.GHOST_VOTE_RETURNED -> stringResource(R.string.journal_ghost_returned)
        JournalEvent.RENAME -> stringResource(R.string.journal_rename, entry.oldName.orEmpty())
        JournalEvent.ROLE -> {
            val role = entry.newRole?.let { stringResource(it.roleName) }
            if (role != null) stringResource(R.string.journal_role, role)
            else stringResource(R.string.journal_role_removed)
        }

        JournalEvent.TOKEN_ADDED -> token
        JournalEvent.TOKEN_REMOVED -> stringResource(R.string.journal_token_removed, token)
        JournalEvent.PLAYER_ADDED -> stringResource(R.string.journal_player_added)
        JournalEvent.PLAYER_REMOVED -> stringResource(R.string.journal_player_removed)
        JournalEvent.BLUFFS, JournalEvent.NOMINATION, JournalEvent.EXECUTION -> ""
    }
    val author = entry.author?.let { stringResource(it.roleName) + " → " }.orEmpty()
    return "$author$who: $what"
}

@Composable
private fun nominationLine(entry: JournalEntry): String {
    val gone = stringResource(R.string.journal_player_removed)
    val nominator = entry.subject?.let { who(it, withRole = false) } ?: gone
    val nominee = entry.target?.let { who(it, withRole = false) } ?: gone
    val outcome = when (entry.outcome) {
        VoteOutcome.ON_BLOCK -> R.string.journal_vote_block
        VoteOutcome.TIE -> R.string.journal_vote_tie
        VoteOutcome.EXILE_PASSED -> R.string.journal_vote_exile
        VoteOutcome.EXILE_FAILED -> R.string.journal_vote_exile_failed
        VoteOutcome.NOT_ENOUGH, null -> R.string.journal_vote_not_enough
    }
    return stringResource(
        R.string.journal_nomination, nominator, nominee, entry.votes, entry.required, stringResource(outcome),
    )
}

/** "Anna (Imp)"; without a name the role, then the seat number. */
@Composable
private fun who(subject: JournalSubject, withRole: Boolean): String {
    if (subject.playerId == JournalSubject.FABLED) return stringResource(R.string.journal_storyteller)
    val name = subject.name?.takeIf { it.isNotBlank() }
    val role = subject.role?.takeIf { withRole }?.let { stringResource(it.roleName) }
    return when {
        name != null && role != null -> "$name ($role)"
        else -> name ?: role ?: "№${subject.playerId + 1}"
    }
}
