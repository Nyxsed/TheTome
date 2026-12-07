package ru.nyxsed.thetome.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Parchment = Color(0xFFF7F0E1)
private val Ink = Color(0xFF1C1721)

/** Always light and the same on every phone: the screens are drawn on parchment. */
private val ParchmentColorScheme = lightColorScheme(
    primary = DarkPurple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4DDF0),
    onPrimaryContainer = DarkPurple,
    secondary = BrightPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4DDF0),
    onSecondaryContainer = DarkPurple,
    tertiary = BrightPurple,
    background = Parchment,
    onBackground = Ink,
    surface = Parchment,
    onSurface = Ink,
    surfaceVariant = Color(0xFFECE2CD),
    onSurfaceVariant = Color(0xFF50485A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBF6EA),
    surfaceContainer = Parchment,
    surfaceContainerHigh = Parchment,
    surfaceContainerHighest = Color(0xFFECE2CD),
    outline = Color(0xFF7A7084),
    outlineVariant = Color(0xFFCFC4B0),
)

@Composable
fun TheTomeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ParchmentColorScheme,
        typography = Typography,
        content = content
    )
}
