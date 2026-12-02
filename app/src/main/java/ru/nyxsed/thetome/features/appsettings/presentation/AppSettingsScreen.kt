package ru.nyxsed.thetome.features.appsettings.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.online.ServerAddress
import ru.nyxsed.thetome.core.domain.timer.DayTimer
import ru.nyxsed.thetome.core.presentation.components.GameScreenBackground
import ru.nyxsed.thetome.features.game.presentation.components.PlainIconButton
import ru.nyxsed.thetome.ui.theme.DarkPurple

@Composable
fun AppSettingsScreen(
    viewModel: AppSettingsViewModel = hiltViewModel(),
    onBackClicked: () -> Unit,
) {
    val showStoryteller by viewModel.showStoryteller.collectAsState()
    val keepScreenOn by viewModel.keepScreenOn.collectAsState()
    val dayTimerMinutes by viewModel.dayTimerMinutes.collectAsState()
    val serverUrl by viewModel.serverUrl.collectAsState()
    val uriHandler = LocalUriHandler.current
    val wikiUrl = stringResource(R.string.url_wiki)
    val openWiki = { page: String ->
        // fails on a device without a browser, there is nothing to open then
        runCatching { uriHandler.openUri(wikiUrl + page.replace(" ", "_")) }
        Unit
    }

    GameScreenBackground(null)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                WindowInsets.safeDrawing
                    .only(WindowInsetsSides.Top)
                    .asPaddingValues()
            )
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PlainIconButton(
                    onClick = onBackClicked,
                    icon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "back",
                            modifier = Modifier.size(32.dp),
                            tint = DarkPurple
                        )
                    }
                )
                Spacer(Modifier.width(16.dp))
                Text(stringResource(R.string.text_settings), fontSize = 22.sp, color = Color.Black)
            }

            SettingSwitch(R.string.text_show_storyteller, showStoryteller, viewModel::setShowStoryteller)
            SettingSwitch(R.string.text_keep_screen_on, keepScreenOn, viewModel::setKeepScreenOn)
            DayTimerSetting(dayTimerMinutes, viewModel::setDayTimerMinutes)

            SectionTitle(R.string.text_online_game)
            ServerAddressField(serverUrl, viewModel::changeServerUrl)

            SectionTitle(R.string.text_wiki)
            Column {
                WikiLink(stringResource(R.string.text_wiki_main)) { openWiki("") }
                viewModel.listScenery.forEach { scenery ->
                    val name = stringResource(scenery.sceneryNameRes)
                    WikiLink(name) { openWiki(name) }
                }
            }

            CoffeeButton()
        }
    }
}

@Composable
private fun SectionTitle(textRes: Int) {
    Text(stringResource(textRes), fontSize = 18.sp, color = DarkPurple)
}

@Composable
private fun SettingSwitch(textRes: Int, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(textRes),
            fontSize = 16.sp,
            color = Color.Black,
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = DarkPurple,
                checkedTrackColor = DarkPurple.copy(alpha = 0.5f),
                uncheckedThumbColor = Color.Gray,
                uncheckedTrackColor = Color.Gray.copy(alpha = 0.5f)
            )
        )
    }
}

@Composable
private fun DayTimerSetting(minutes: Int, onChange: (Int) -> Unit) {
    val colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkPurple)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(R.string.text_day_timer),
            fontSize = 16.sp,
            color = Color.Black,
            modifier = Modifier.weight(1f)
        )
        OutlinedButton(
            onClick = { onChange(minutes - 1) },
            enabled = minutes > DayTimer.MINUTES.first,
            colors = colors,
        ) { Text("−") }
        Text(
            text = minutes.toString(),
            fontSize = 18.sp,
            color = Color.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(32.dp)
        )
        OutlinedButton(
            onClick = { onChange(minutes + 1) },
            enabled = minutes < DayTimer.MINUTES.last,
            colors = colors,
        ) { Text("+") }
    }
}

@Composable
private fun ServerAddressField(serverUrl: String, onServerUrlChanged: (String) -> Unit) {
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

@Composable
private fun WikiLink(title: String, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        colors = ButtonDefaults.textButtonColors(contentColor = DarkPurple)
    ) {
        Text(title, fontSize = 16.sp)
    }
}
