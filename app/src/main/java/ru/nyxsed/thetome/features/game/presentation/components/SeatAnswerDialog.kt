package ru.nyxsed.thetome.features.game.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.answers.AnswerCaveat
import ru.nyxsed.thetome.core.domain.answers.SeatAnswer
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.ui.theme.DarkPurple

/** The big number to show a player at the table, with the reasons it may differ. */
@Composable
fun SeatAnswerDialog(role: Role, answer: SeatAnswer, onDismiss: () -> Unit) {
    val range = answer.range
    val isWide = range != null && range.first != range.last
    val value = when {
        isWide -> "${range!!.first}–${range.last}"
        answer.count != null && answer.variance > 0 -> "${answer.count} ± ${answer.variance}"
        else -> answer.count?.toString() ?: "—"
    }
    val wide = isWide || answer.variance > 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(role.roleName),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 20.sp,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = value,
                    fontSize = if (wide) 72.sp else 96.sp,
                    lineHeight = if (wide) 80.sp else 104.sp,
                    fontWeight = FontWeight.Bold,
                    color = DarkPurple,
                )
                if (answer.caveats.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.answer_may_differ_title),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = Color(0xFF8C1C13),
                        )
                        answer.caveats.forEach { caveat ->
                            Text(
                                text = "• " + stringResource(caveat.textRes),
                                fontSize = 13.sp,
                                color = Color(0xFF8C1C13),
                            )
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.answer_hint_note),
                    fontSize = 12.sp,
                    color = Color(0xFF6B6B6B),
                    textAlign = TextAlign.Center,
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

val AnswerCaveat.textRes: Int
    get() = when (this) {
        AnswerCaveat.HOLDER_IMPAIRED -> R.string.answer_caveat_impaired
        AnswerCaveat.RECLUSE -> R.string.answer_caveat_recluse
        AnswerCaveat.TRAVELLER_ALIGNMENT_UNKNOWN -> R.string.answer_caveat_traveller
        AnswerCaveat.NO_PAIR -> R.string.answer_caveat_no_pair
    }
