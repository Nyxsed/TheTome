package ru.nyxsed.thetome.features.settings.presentation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.interaction.Interaction
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

// The round thumb and the thin track of the older Material 3 sliders: newer versions draw both differently.

@Composable
fun RoundSliderThumb(interactionSource: MutableInteractionSource, color: Color) {
    val interactions = remember { mutableStateListOf<Interaction>() }
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> interactions.add(interaction)
                is PressInteraction.Release -> interactions.remove(interaction.press)
                is PressInteraction.Cancel -> interactions.remove(interaction.press)
                is DragInteraction.Start -> interactions.add(interaction)
                is DragInteraction.Stop -> interactions.remove(interaction.start)
                is DragInteraction.Cancel -> interactions.remove(interaction.start)
            }
        }
    }

    Spacer(
        Modifier
            .size(20.dp)
            .indication(interactionSource, ripple(bounded = false, radius = 20.dp))
            .hoverable(interactionSource)
            .shadow(if (interactions.isEmpty()) 1.dp else 6.dp, CircleShape, clip = false)
            .background(color, CircleShape)
    )
}

/** [fraction] is the position of the value in the range, [steps] is the same as in the slider. */
@Composable
fun ThinSliderTrack(fraction: Float, steps: Int, activeColor: Color, inactiveColor: Color) {
    val activeTickColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.38f)
    val inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(4.dp)
    ) {
        val isRtl = layoutDirection == LayoutDirection.Rtl
        val left = Offset(0f, center.y)
        val right = Offset(size.width, center.y)
        val start = if (isRtl) right else left
        val end = if (isRtl) left else right
        fun at(position: Float) = Offset(start.x + (end.x - start.x) * position, center.y)

        drawLine(inactiveColor, start, end, 4.dp.toPx(), StrokeCap.Round)
        drawLine(activeColor, start, at(fraction), 4.dp.toPx(), StrokeCap.Round)

        val (activeTicks, inactiveTicks) = (0..steps + 1)
            .map { it.toFloat() / (steps + 1) }
            .partition { it <= fraction }
        drawPoints(activeTicks.map(::at), PointMode.Points, activeTickColor, 2.dp.toPx(), StrokeCap.Round)
        drawPoints(inactiveTicks.map(::at), PointMode.Points, inactiveTickColor, 2.dp.toPx(), StrokeCap.Round)
    }
}
