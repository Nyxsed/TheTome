package ru.nyxsed.thetome.features.appsettings.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.ui.theme.ScreenCard

private const val TIPS_URL = "https://pay.cloudtips.ru/p/a19650e0"

// the same in every theme: latte with an espresso text
private val Cream = Color(0xFFF6E9DA)
private val Espresso = Color(0xFF4B2E1F)

/** A thank-you for the app: opens the tips page in the browser. */
@Composable
fun CoffeeButton() {
    val uriHandler = LocalUriHandler.current
    Surface(
        onClick = { runCatching { uriHandler.openUri(TIPS_URL) } },
        modifier = Modifier
            .fillMaxWidth()
            .semantics { role = Role.Button },
        shape = MaterialTheme.shapes.large,
        color = ScreenCard,
        contentColor = Espresso,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier.size(48.dp).background(Cream, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_coffee_cup), contentDescription = null, modifier = Modifier.size(30.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.settings_coffee_title), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.settings_coffee_description), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
