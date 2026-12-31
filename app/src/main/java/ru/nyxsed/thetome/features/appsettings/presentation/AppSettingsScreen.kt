package ru.nyxsed.thetome.features.appsettings.presentation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import ru.nyxsed.thetome.BuildConfig
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.online.ServerAddress
import ru.nyxsed.thetome.core.domain.timer.DayTimer
import ru.nyxsed.thetome.core.presentation.components.GameScreenBackground
import ru.nyxsed.thetome.features.game.presentation.components.PlainIconButton
import ru.nyxsed.thetome.ui.theme.DarkPurple
import ru.nyxsed.thetome.ui.theme.ScreenCard

@Composable
fun AppSettingsScreen(
    viewModel: AppSettingsViewModel = hiltViewModel(),
    onBackClicked: () -> Unit,
    onRoleReferenceClicked: () -> Unit,
    onSceneryReferenceClicked: () -> Unit,
) {
    val showStoryteller by viewModel.showStoryteller.collectAsState()
    val showSeatingHints by viewModel.showSeatingHints.collectAsState()
    val keepScreenOn by viewModel.keepScreenOn.collectAsState()
    val dayTimerMinutes by viewModel.dayTimerMinutes.collectAsState()
    val serverUrl by viewModel.serverUrl.collectAsState()
    val serverStatus by viewModel.serverStatus.collectAsState()

    val close = {
        viewModel.commitServerUrl()
        onBackClicked()
    }
    BackHandler(onBack = close)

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
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 500.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlainIconButton(
                    onClick = close,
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
                Text(stringResource(R.string.text_settings), fontSize = 22.sp, color = Color.Black)
            }

            SettingsCard {
                SettingSwitch(R.string.text_show_storyteller, showStoryteller, viewModel::setShowStoryteller)
                SettingSwitch(R.string.text_show_seating_hints, showSeatingHints, viewModel::setShowSeatingHints)
                SettingSwitch(R.string.text_keep_screen_on, keepScreenOn, viewModel::setKeepScreenOn)
                DayTimerSetting(dayTimerMinutes, viewModel::setDayTimerMinutes)
            }

            SettingsCard {
                SectionTitle(R.string.text_online_game)
                ServerAddressField(
                    serverUrl = serverUrl,
                    serverStatus = serverStatus,
                    allowHttp = BuildConfig.DEBUG,
                    onServerUrlChanged = viewModel::changeServerUrl,
                    onCommit = viewModel::commitServerUrl,
                    onSave = viewModel::saveServer,
                    onCheck = viewModel::checkServer,
                )
            }

            SettingsCard {
                SectionTitle(R.string.text_references)
                ReferenceButton(R.string.text_role_reference, onRoleReferenceClicked)
                HorizontalDivider(color = DarkPurple.copy(alpha = 0.15f))
                ReferenceButton(R.string.text_scenery_reference, onSceneryReferenceClicked)
            }

            Spacer(Modifier.height(4.dp))

            CoffeeButton()
        }
    }
}

/** A group of settings on one light card. */
@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = ScreenCard,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

@Composable
private fun SectionTitle(textRes: Int) {
    Text(
        text = stringResource(textRes),
        fontSize = 18.sp,
        color = DarkPurple,
        fontWeight = FontWeight.Medium,
    )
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
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.text_day_timer),
            fontSize = 16.sp,
            color = Color.Black,
            modifier = Modifier.weight(1f)
        )
        StepperButton("−", enabled = minutes > DayTimer.MINUTES.first) { onChange(minutes - 1) }
        Text(
            text = minutes.toString(),
            fontSize = 18.sp,
            color = Color.Black,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(36.dp)
        )
        StepperButton("+", enabled = minutes < DayTimer.MINUTES.last) { onChange(minutes + 1) }
    }
}

/** A compact plus or minus with no frame around it. */
@Composable
private fun StepperButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(CircleShape)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            fontSize = 20.sp,
            color = if (enabled) DarkPurple else Color.Gray.copy(alpha = 0.4f)
        )
    }
}

@Composable
private fun ServerAddressField(
    serverUrl: String,
    serverStatus: ServerStatus,
    allowHttp: Boolean,
    onServerUrlChanged: (String) -> Unit,
    onCommit: () -> Unit,
    onSave: () -> Unit,
    onCheck: () -> Unit,
) {
    val invalid = ServerAddress.normalize(serverUrl, allowHttp = allowHttp) == null
    var hadFocus by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val checking = serverStatus == ServerStatus.Checking
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { state ->
                    if (hadFocus && !state.isFocused) onCommit()
                    hadFocus = state.isFocused
                },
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
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = {
                focusManager.clearFocus()
                onCommit()
            }),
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
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = onSave,
                enabled = !invalid && !checking,
                border = BorderStroke(1.5.dp, DarkPurple),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkPurple),
            ) {
                Text(stringResource(R.string.text_server_save))
            }
            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = onCheck,
                enabled = !invalid && !checking,
                border = BorderStroke(1.5.dp, DarkPurple),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = DarkPurple),
            ) {
                if (checking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = DarkPurple,
                    )
                } else {
                    Text(stringResource(R.string.text_server_check))
                }
            }
        }
        val statusText = when (serverStatus) {
            ServerStatus.Idle -> null
            ServerStatus.Checking -> R.string.text_server_checking
            ServerStatus.Reachable -> R.string.text_server_ok
            ServerStatus.Saved -> R.string.text_server_saved
            is ServerStatus.Failed -> serverStatus.message
        }
        statusText?.let { message ->
            val ok = serverStatus == ServerStatus.Reachable || serverStatus == ServerStatus.Saved
            Text(
                text = stringResource(message),
                fontSize = 14.sp,
                color = when {
                    ok -> Color(0xFF2E7D32)
                    serverStatus == ServerStatus.Checking -> DarkPurple
                    else -> Color(0xFF8C1C13)
                },
            )
        }
    }
}

/** A reference entry: the whole row is a button so it is easy to hit. */
@Composable
private fun ReferenceButton(titleRes: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(titleRes),
            fontSize = 16.sp,
            color = Color.Black,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = DarkPurple
        )
    }
}
