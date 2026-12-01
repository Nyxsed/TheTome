package ru.nyxsed.thetome.features.settings.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.online.ServerAddress
import ru.nyxsed.thetome.ui.theme.DarkPurple

/** Offline or online game. The server address is asked only for an online one. */
@Composable
fun GameModeSelector(
    isOnline: Boolean,
    serverUrl: String,
    onOnlineModeChanged: (Boolean) -> Unit,
    onServerUrlChanged: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ModeButton(R.string.text_mode_offline, !isOnline) { onOnlineModeChanged(false) }
            ModeButton(R.string.text_mode_online, isOnline) { onOnlineModeChanged(true) }
        }

        if (isOnline) {
            val invalid = ServerAddress.normalize(serverUrl) == null
            OutlinedTextField(
                modifier = Modifier.fillMaxWidth(),
                value = serverUrl,
                onValueChange = onServerUrlChanged,
                label = { Text(stringResource(R.string.text_server_address)) },
                supportingText = if (invalid) {
                    { Text(stringResource(R.string.text_server_address_invalid)) }
                } else {
                    null
                },
                isError = invalid && serverUrl.isNotBlank(),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                // the screen has a light background in both themes
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.Black,
                    unfocusedTextColor = Color.Black,
                    focusedLabelColor = DarkPurple,
                    unfocusedLabelColor = DarkPurple,
                    focusedBorderColor = DarkPurple,
                    unfocusedBorderColor = DarkPurple.copy(alpha = 0.5f),
                    cursorColor = DarkPurple,
                )
            )
        }
    }
}

@Composable
private fun ModeButton(textRes: Int, selected: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        modifier = Modifier.widthIn(min = 120.dp),
        onClick = onClick,
        border = BorderStroke(2.dp, DarkPurple),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (selected) DarkPurple else Color.Transparent,
            contentColor = if (selected) Color.White else DarkPurple,
        )
    ) {
        Text(stringResource(textRes))
    }
}
