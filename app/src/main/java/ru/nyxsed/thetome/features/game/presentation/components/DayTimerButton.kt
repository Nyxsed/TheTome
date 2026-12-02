package ru.nyxsed.thetome.features.game.presentation.components

import android.os.SystemClock
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import ru.nyxsed.thetome.core.domain.models.GamePhase
import ru.nyxsed.thetome.core.domain.timer.DayTimer
import ru.nyxsed.thetome.ui.theme.DarkPurple

data class DayTimerUi(val timer: DayTimer, val length: Long)

/**
 * Tap starts and pauses, long press resets. The size is fixed and the place is kept
 * outside of the day, so the row around never moves.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DayTimerButton(
    state: DayTimerUi,
    phase: GamePhase,
    onClick: () -> Unit,
    onReset: () -> Unit,
) {
    val (timer, length) = state
    var left by remember(state) { mutableLongStateOf(timer.left(SystemClock.elapsedRealtime(), length)) }
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(state) {
        if (!timer.isRunning || left == 0L) return@LaunchedEffect
        while (left > 0) {
            // wakes up right when the shown second changes
            delay((left - 1) % 1000 + 1)
            left = timer.left(SystemClock.elapsedRealtime(), length)
        }
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val isDay = phase == GamePhase.DAY
    val seconds = (left + 999) / 1000
    val background = when {
        left == 0L -> Color.Red
        timer.isRunning -> DarkPurple
        else -> Color.Transparent
    }
    val shape = RoundedCornerShape(8.dp)
    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 36.dp)
            .alpha(if (isDay) 1f else 0f)
            .clip(shape)
            .background(background)
            .border(1.dp, if (left == 0L) Color.Red else DarkPurple, shape)
            .combinedClickable(enabled = isDay, onClick = onClick, onLongClick = onReset),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "%d:%02d".format(seconds / 60, seconds % 60),
            color = if (background == Color.Transparent) Color.Black else Color.White,
            fontSize = 16.sp,
            maxLines = 1,
            // digits of equal width keep the time still
            style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"),
        )
    }
}
