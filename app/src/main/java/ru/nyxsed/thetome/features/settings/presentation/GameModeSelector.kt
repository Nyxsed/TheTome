package ru.nyxsed.thetome.features.settings.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.ui.theme.DarkPurple

/** Offline or online game. An online one needs a server address from the app settings. */
@Composable
fun GameModeSelector(
    isOnline: Boolean,
    hasServer: Boolean,
    onOnlineModeChanged: (Boolean) -> Unit,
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

        if (isOnline && !hasServer) {
            Text(
                text = stringResource(R.string.text_server_address_missing),
                color = Color.Red,
                textAlign = TextAlign.Center,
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
