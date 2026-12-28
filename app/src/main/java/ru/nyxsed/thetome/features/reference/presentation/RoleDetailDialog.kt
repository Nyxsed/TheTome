package ru.nyxsed.thetome.features.reference.presentation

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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.data.RoleTypeMapper.getDisplayNameId
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.reference.RoleReference
import ru.nyxsed.thetome.ui.theme.DarkPurple

/** Full information about one role: ability, reminders, hints, jinxes and the wiki link. */
@Composable
fun RoleDetailDialog(role: Role, onDismiss: () -> Unit) {
    val roleName = stringResource(role.roleName)
    val hints = remember(role) {
        listOfNotNull(
            role.prepareActionId.takeIf { it != 0 }?.let { R.string.reference_hint_prepare to it },
            role.firstNightActionId.takeIf { it != 0 }?.let { R.string.reference_hint_first_night to it },
            role.secondNightActionId.takeIf { it != 0 }?.let { R.string.reference_hint_other_night to it },
            role.dayActionId.takeIf { it != 0 }?.let { R.string.reference_hint_day to it },
        )
    }
    val tokens = remember(role.tokens) {
        role.tokens.distinct().map { token -> token to role.tokens.count { it == token } }
    }
    val jinxes = remember(role.roleName) { RoleReference.jinxesFor(role) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(role.iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(roleName, fontSize = 20.sp)
                    Text(
                        text = stringResource(role.type.getDisplayNameId()),
                        fontSize = 13.sp,
                        color = DarkPurple,
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SectionTitle(R.string.reference_role_ability)
                Text(stringResource(role.ability), fontSize = 15.sp)

                if (hints.isNotEmpty()) {
                    SectionTitle(R.string.reference_role_hints)
                    hints.forEach { (labelRes, hintRes) ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = stringResource(labelRes),
                                fontSize = 13.sp,
                                color = DarkPurple,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(stringResource(hintRes), fontSize = 14.sp)
                        }
                    }
                }

                if (tokens.isNotEmpty()) {
                    SectionTitle(R.string.reference_role_tokens)
                    tokens.forEach { (token, count) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(token.iconRes),
                                contentDescription = null,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(token.nameResId) + if (count > 1) " ×$count" else "",
                                fontSize = 14.sp,
                            )
                        }
                    }
                }

                if (jinxes.isNotEmpty()) {
                    SectionTitle(R.string.reference_role_jinxes)
                    jinxes.forEach { jinx ->
                        val other = jinx.roles.firstOrNull { it.roleName != role.roleName }
                        Row(verticalAlignment = Alignment.Top) {
                            if (other != null) {
                                Image(
                                    painter = painterResource(other.iconRes),
                                    contentDescription = null,
                                    modifier = Modifier.size(28.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                            }
                            Column(modifier = Modifier.fillMaxWidth()) {
                                if (other != null) {
                                    Text(
                                        text = stringResource(
                                            R.string.reference_jinx_with,
                                            stringResource(other.roleName),
                                        ),
                                        fontSize = 13.sp,
                                        color = DarkPurple,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                                Text(stringResource(jinx.descriptionResId), fontSize = 13.sp)
                            }
                        }
                    }
                }

                WikiTextButton(roleName, label = stringResource(R.string.reference_wiki_examples))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.reference_close))
            }
        },
    )
}

@Composable
private fun SectionTitle(resId: Int) {
    Text(
        text = stringResource(resId),
        fontSize = 14.sp,
        color = DarkPurple,
        fontWeight = FontWeight.SemiBold,
    )
}
