package ru.nyxsed.thetome.core.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import ru.nyxsed.thetome.R
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * The night over the table: a blood moon that beats like a heart, crawling fog, bats and eyes
 * watching from the dark. Everything is drawn from one clock, so nothing is recomposed.
 */
@Composable
fun NightSky(modifier: Modifier = Modifier) {
    val moon = ImageBitmap.imageResource(R.drawable.moon)
    val fog = ImageBitmap.imageResource(R.drawable.clouds)
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) withFrameNanos { seconds.floatValue = (it - start) / 1_000_000_000f }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val time = seconds.floatValue
        drawRect(
            Brush.verticalGradient(
                0f to Color(0xF2070512),
                0.45f to Color(0xE6140A1F),
                1f to Color(0xF21F050A),
            )
        )
        val beat = heartbeat(time)
        drawBloodMoon(moon, beat)

        drawFog(fog, time, y = 0.08f, speed = 0.012f, scale = 1.3f, tint = Color(0xFF4A3A66), alpha = 0.35f)
        drawFog(fog, time, y = 0.38f, speed = -0.02f, scale = 1.6f, tint = Color(0xFF5E1F2C), alpha = 0.30f)

        BATS.forEach { drawBat(it, time) }
        EYES.forEach { drawEyes(it, time) }

        drawFog(fog, time, y = 0.72f, speed = 0.03f, scale = 1.8f, tint = Color(0xFF7C8F86), alpha = 0.22f)
        // the dark closes in with every beat
        drawRect(
            Brush.radialGradient(
                0.45f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.65f + 0.2f * beat),
                center = center,
                radius = size.maxDimension * 0.68f,
            )
        )
    }
}

/** Two quick thumps and a long silence, from 0 to 1. */
private fun heartbeat(time: Float): Float {
    val t = time % 3.2f
    fun thump(at: Float) = exp(-((t - at) * (t - at)) / 0.012f)
    return (thump(0.4f) + 0.6f * thump(0.8f)).coerceAtMost(1f)
}

/** In the middle of the table, where it does not get under the buttons. */
private fun DrawScope.drawBloodMoon(moon: ImageBitmap, beat: Float) {
    val place = Offset(size.width * 0.5f, size.height * 0.36f)
    val radius = size.minDimension * 0.21f
    val halo = radius * (2.3f + 0.35f * beat)
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0xFFB3121B).copy(alpha = 0.55f + 0.25f * beat),
            0.45f to Color(0xFF7A0B16).copy(alpha = 0.30f),
            1f to Color.Transparent,
            center = place,
            radius = halo,
        ),
        radius = halo,
        center = place,
    )
    drawImage(
        image = moon,
        dstOffset = IntOffset((place.x - radius).toInt(), (place.y - radius).toInt()),
        dstSize = IntSize((radius * 2).toInt(), (radius * 2).toInt()),
        alpha = 0.85f,
        colorFilter = ColorFilter.tint(Color(0xFFD2453A), BlendMode.Modulate),
    )
}

/** Two copies of the clouds chase each other, so the fog has no seam and never jumps. */
private fun DrawScope.drawFog(
    fog: ImageBitmap,
    time: Float,
    y: Float,
    speed: Float,
    scale: Float,
    tint: Color,
    alpha: Float,
) {
    val width = size.width * scale
    val height = width * fog.height / fog.width
    val shift = (time * speed * size.width).mod(width)
    // slow rising and sinking, like breathing
    val top = size.height * y + sin(time * 0.25f + y * 9f) * size.height * 0.015f
    var left = shift - width
    while (left < size.width) {
        drawImage(
            image = fog,
            dstOffset = IntOffset(left.toInt(), top.toInt()),
            dstSize = IntSize(width.toInt(), height.toInt()),
            alpha = alpha,
            colorFilter = ColorFilter.tint(tint),
        )
        left += width
    }
}

private class Bat(val y: Float, val period: Float, val delay: Float, val span: Float, val leftward: Boolean)

private val BATS = listOf(
    Bat(y = 0.14f, period = 11f, delay = 1f, span = 0.10f, leftward = false),
    Bat(y = 0.19f, period = 11f, delay = 1.7f, span = 0.06f, leftward = false),
    Bat(y = 0.52f, period = 17f, delay = 8f, span = 0.08f, leftward = true),
    Bat(y = 0.30f, period = 23f, delay = 15f, span = 0.14f, leftward = true),
)

/** Crosses the screen in the first half of its period and is gone for the rest. */
private fun DrawScope.drawBat(bat: Bat, time: Float) {
    val flight = ((time - bat.delay).mod(bat.period)) / (bat.period * 0.5f)
    if (time < bat.delay || flight > 1f) return
    val progress = if (bat.leftward) 1f - flight else flight
    val half = size.minDimension * bat.span / 2
    val x = -half * 2 + progress * (size.width + half * 4)
    val y = size.height * bat.y + sin(flight * 4 * PI.toFloat()) * size.height * 0.03f
    val wing = sin(time * 14f + bat.delay) * half * 0.55f

    val path = Path().apply {
        moveTo(0f, -half * 0.12f)
        // ears, then the right wing with its scalloped edge, mirrored on the way back
        lineTo(half * 0.07f, -half * 0.30f)
        lineTo(half * 0.14f, -half * 0.10f)
        quadraticTo(half * 0.55f, -half * 0.45f - wing, half, -wing)
        quadraticTo(half * 0.72f, -wing * 0.5f, half * 0.62f, half * 0.18f - wing * 0.4f)
        quadraticTo(half * 0.42f, 0f, half * 0.30f, half * 0.24f - wing * 0.2f)
        quadraticTo(half * 0.18f, half * 0.10f, 0f, half * 0.34f)
        quadraticTo(-half * 0.18f, half * 0.10f, -half * 0.30f, half * 0.24f - wing * 0.2f)
        quadraticTo(-half * 0.42f, 0f, -half * 0.62f, half * 0.18f - wing * 0.4f)
        quadraticTo(-half * 0.72f, -wing * 0.5f, -half, -wing)
        quadraticTo(-half * 0.55f, -half * 0.45f - wing, -half * 0.14f, -half * 0.10f)
        lineTo(-half * 0.07f, -half * 0.30f)
        close()
    }
    translate(x, y) { drawPath(path, Color.Black.copy(alpha = 0.9f)) }
}

private class Eyes(val x: Float, val y: Float, val period: Float, val delay: Float)

private val EYES = listOf(
    Eyes(x = 0.09f, y = 0.56f, period = 9f, delay = 2f),
    Eyes(x = 0.88f, y = 0.17f, period = 13f, delay = 5f),
    Eyes(x = 0.83f, y = 0.66f, period = 11f, delay = 9f),
    Eyes(x = 0.12f, y = 0.17f, period = 15f, delay = 12f),
)

/** Open slowly, blink once and close again. */
private fun DrawScope.drawEyes(eyes: Eyes, time: Float) {
    val t = (time - eyes.delay).mod(eyes.period)
    if (time < eyes.delay || t > 4f) return
    val glow = minOf(t, 4f - t, 1f)
    val open = if (t in 2.2f..2.4f) 0.15f else 1f
    val unit = size.minDimension * 0.012f
    listOf(-1f, 1f).forEach { side ->
        val eye = Offset(size.width * eyes.x + side * unit * 1.7f, size.height * eyes.y)
        drawCircle(
            brush = Brush.radialGradient(
                0f to Color(0xFFFF2A1F).copy(alpha = 0.55f * glow * open),
                1f to Color.Transparent,
                center = eye,
                radius = unit * 2.6f,
            ),
            radius = unit * 2.6f,
            center = eye,
        )
        drawOval(
            color = Color(0xFFFF6A4D).copy(alpha = glow),
            topLeft = Offset(eye.x - unit, eye.y - unit * 0.55f * open),
            size = Size(unit * 2, unit * 1.1f * open),
        )
    }
}
