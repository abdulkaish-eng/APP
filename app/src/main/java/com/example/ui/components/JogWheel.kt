package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ConsoleBorderStrong
import com.example.ui.theme.ConsoleWell
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interactive tactile DJ vinyl jog wheel platter.
 * Rotates live at 33.3 RPM during playback, displays progress LED ring,
 * and supports real-time touch-to-scratch directly on the platter surface.
 */
@Composable
fun JogWheel(
    angleDeg: Float,
    progressFraction: Float,
    isPlaying: Boolean,
    accentColor: Color,
    deckLabel: String,
    bpmText: String,
    onScratchState: (active: Boolean, velocity: Double) -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 118.dp,
) {
    val curScratch by rememberUpdatedState(onScratchState)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .testTag("jog_wheel_$deckLabel")
            .pointerInput(Unit) {
                var prevAngle = 0.0
                detectDragGestures(
                    onDragStart = { offset ->
                        val cx = this.size.width / 2f
                        val cy = this.size.height / 2f
                        prevAngle = atan2((offset.y - cy).toDouble(), (offset.x - cx).toDouble())
                        curScratch(true, 0.0)
                    },
                    onDragEnd = {
                        curScratch(false, 0.0)
                    },
                    onDragCancel = {
                        curScratch(false, 0.0)
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val cx = this.size.width / 2f
                        val cy = this.size.height / 2f
                        val curAngle = atan2((change.position.y - cy).toDouble(), (change.position.x - cx).toDouble())
                        var delta = curAngle - prevAngle
                        while (delta > PI) delta -= 2.0 * PI
                        while (delta < -PI) delta += 2.0 * PI
                        prevAngle = curAngle
                        // Convert angular swipe to authentic scratch velocity
                        val velocity = (delta * 14.0).coerceIn(-6.0, 6.0)
                        curScratch(true, velocity)
                    }
                )
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val r = this.size.minDimension / 2f
            val center = Offset(this.size.width / 2f, this.size.height / 2f)

            // Outer recessed aluminum housing
            drawCircle(
                color = ConsoleWell,
                radius = r,
                center = center,
            )

            // Progress LED ring around rim
            val ringR = r - 3.dp.toPx()
            drawCircle(
                color = Color(0xFF1F2430),
                radius = ringR,
                center = center,
                style = Stroke(width = 3.5.dp.toPx()),
            )
            drawArc(
                color = if (isPlaying) accentColor else accentColor.copy(alpha = 0.5f),
                startAngle = -90f,
                sweepAngle = progressFraction.coerceIn(0f, 1f) * 360f,
                useCenter = false,
                topLeft = Offset(center.x - ringR, center.y - ringR),
                size = Size(ringR * 2f, ringR * 2f),
                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
            )

            // Strobe dots around platter rim
            val strobeR = r - 8.5.dp.toPx()
            val dotCount = 24
            for (i in 0 until dotCount) {
                val a = (angleDeg + i * (360f / dotCount)) * (PI / 180.0)
                val dx = center.x + (cos(a) * strobeR).toFloat()
                val dy = center.y + (sin(a) * strobeR).toFloat()
                drawCircle(
                    color = if (i % 6 == 0) accentColor.copy(alpha = 0.85f) else ConsoleBorderStrong,
                    radius = if (i % 6 == 0) 1.8.dp.toPx() else 1.1.dp.toPx(),
                    center = Offset(dx, dy),
                )
            }

            // Deep vinyl platter disc with grooves
            val vinylR = r - 13.dp.toPx()
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF222733), Color(0xFF0C0E13), Color(0xFF1B1F2A)),
                    center = center,
                    radius = vinylR,
                ),
                radius = vinylR,
                center = center,
            )
            for (g in 1..4) {
                val gr = vinylR * (0.58f + g * 0.095f)
                drawCircle(
                    color = Color.White.copy(alpha = 0.055f),
                    radius = gr,
                    center = center,
                    style = Stroke(width = 0.9.dp.toPx()),
                )
            }

            // Spinning cue needle marker line on platter
            val rad = (angleDeg - 90f) * (PI / 180.0)
            val innerM = vinylR * 0.44f
            val outerM = vinylR - 2.dp.toPx()
            drawLine(
                color = accentColor,
                start = Offset(
                    center.x + (cos(rad) * innerM).toFloat(),
                    center.y + (sin(rad) * innerM).toFloat(),
                ),
                end = Offset(
                    center.x + (cos(rad) * outerM).toFloat(),
                    center.y + (sin(rad) * outerM).toFloat(),
                ),
                strokeWidth = 3.dp.toPx(),
                cap = StrokeCap.Round,
            )

            // Center spindle LCD badge
            val hubR = vinylR * 0.46f
            drawCircle(
                color = Color(0xFF12151C),
                radius = hubR,
                center = center,
            )
            drawCircle(
                color = if (isPlaying) accentColor else ConsoleBorderStrong,
                radius = hubR,
                center = center,
                style = Stroke(width = 1.6.dp.toPx()),
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = bpmText,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                color = TextPrimary,
                maxLines = 1,
            )
            Text(
                text = if (isPlaying) "PLAY" else deckLabel,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                color = if (isPlaying) accentColor else TextMuted,
                maxLines = 1,
            )
        }
    }
}
