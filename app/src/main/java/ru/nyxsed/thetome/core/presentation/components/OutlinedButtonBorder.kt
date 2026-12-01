package ru.nyxsed.thetome.core.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

/** Border of the app's outlined buttons. The default of newer Material 3 versions is much paler. */
@Composable
fun outlinedButtonBorder() = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
