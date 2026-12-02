package ru.nyxsed.thetome.core.presentation.components

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.nyxsed.thetome.features.game.presentation.components.PlainIconButton

@Composable
fun AppSettingsButton(tint: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    PlainIconButton(
        modifier = modifier,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "settings",
                modifier = Modifier.size(32.dp),
                tint = tint
            )
        }
    )
}
