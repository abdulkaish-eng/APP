package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleBorderStrong
import com.example.ui.theme.ConsoleSurfaceVariant
import com.example.ui.theme.ConsoleWell
import com.example.ui.theme.CueCrimson
import com.example.ui.theme.DeckACyan
import com.example.ui.theme.DeckBAmber
import com.example.ui.theme.SyncLime
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Tactile pro-hardware rotary knob.
 * Drag vertically to adjust, double-tap to reset to defaultValue.
 */
@Composable
fun RotaryKnob(
    label: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    minValue: Float = -1f,
    maxValue: Float = 1f,
    defaultValue: Float = 0f,
    bipolar: Boolean = true,
    knobSize: Dp = 46.dp,
    valueText: String? = null,
    testTag: String = "knob_$label",
) {
    val haptics = LocalHapticFeedback.current
    val currentValue by rememberUpdatedState(value)
    val currentCallback by rememberUpdatedState(onValueChange)
    val norm = ((value - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.testTag(testTag),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(maxOf(knobSize, 48.dp))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentCallback(defaultValue)
                        }
                    )
                }
                .pointerInput(minValue, maxValue) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val range = maxValue - minValue
                        val delta = (-dragAmount.y / 145f) * range
                        val next = (currentValue + delta).coerceIn(minValue, maxValue)
                        // Subtle haptic snap near center detent on bipolar knobs
                        if (bipolar && ((currentValue < 0f && next >= 0f) || (currentValue > 0f && next <= 0f))) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        currentCallback(next)
                    }
                },
        ) {
            Canvas(modifier = Modifier.size(knobSize)) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                val arcRadius = radius - 3.dp.toPx()
                val startAngle = 135f
                val totalSweep = 270f

                // Track background arc
                drawArc(
                    color = ConsoleWell,
                    startAngle = startAngle,
                    sweepAngle = totalSweep,
                    useCenter = false,
                    topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                    size = Size(arcRadius * 2f, arcRadius * 2f),
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                )

                // Active LED arc
                if (bipolar) {
                    val midAngle = 270f
                    val sweep = (norm - 0.5f) * totalSweep
                    if (kotlin.math.abs(sweep) > 1f) {
                        drawArc(
                            color = accentColor,
                            startAngle = midAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                            size = Size(arcRadius * 2f, arcRadius * 2f),
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                } else {
                    val sweep = norm * totalSweep
                    if (sweep > 1f) {
                        drawArc(
                            color = accentColor,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = Offset(center.x - arcRadius, center.y - arcRadius),
                            size = Size(arcRadius * 2f, arcRadius * 2f),
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }

                // Brushed anodized aluminum dial cap
                val capRadius = radius - 8.5.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFF2B3140), Color(0xFF151821)),
                        center = Offset(center.x - capRadius * 0.25f, center.y - capRadius * 0.25f),
                        radius = capRadius * 1.4f,
                    ),
                    radius = capRadius,
                    center = center,
                )
                drawCircle(
                    color = ConsoleBorderStrong,
                    radius = capRadius,
                    center = center,
                    style = Stroke(width = 1.dp.toPx()),
                )

                // Luminous indicator needle
                val pointerDeg = startAngle + norm * totalSweep
                val pointerRad = pointerDeg * (PI / 180.0)
                val inner = capRadius * 0.35f
                val outer = capRadius - 1.5.dp.toPx()
                val pStart = Offset(
                    center.x + (cos(pointerRad) * inner).toFloat(),
                    center.y + (sin(pointerRad) * inner).toFloat(),
                )
                val pEnd = Offset(
                    center.x + (cos(pointerRad) * outer).toFloat(),
                    center.y + (sin(pointerRad) * outer).toFloat(),
                )
                val isCentered = bipolar && kotlin.math.abs(value - defaultValue) < 0.04f
                drawLine(
                    color = if (isCentered) TextPrimary else accentColor,
                    start = pStart,
                    end = pEnd,
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Clip,
        )
        if (valueText != null) {
            Text(
                text = valueText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = TextMuted,
                maxLines = 1,
            )
        }
    }
}

/**
 * Recessed vertical hardware channel volume / tempo fader.
 */
@Composable
fun VerticalFader(
    value: Float,
    onValueChange: (Float) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
    minValue: Float = 0f,
    maxValue: Float = 1f,
    defaultValue: Float = 0.85f,
    centerDetent: Boolean = false,
    testTag: String = "vertical_fader",
) {
    val haptics = LocalHapticFeedback.current
    val currentCallback by rememberUpdatedState(onValueChange)
    val norm = ((value - minValue) / (maxValue - minValue)).coerceIn(0f, 1f)

    Box(
        modifier = modifier
            .width(48.dp)
            .testTag(testTag)
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentCallback(defaultValue)
                    }
                )
            }
            .pointerInput(minValue, maxValue) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val pad = 12.dp.toPx()
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        val frac = 1f - ((offset.y - pad) / usable).coerceIn(0f, 1f)
                        currentCallback(minValue + frac * (maxValue - minValue))
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        val pad = 12.dp.toPx()
                        val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                        val frac = 1f - ((change.position.y - pad) / usable).coerceIn(0f, 1f)
                        currentCallback(minValue + frac * (maxValue - minValue))
                    }
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val pad = 12.dp.toPx()
            val trackH = (size.height - pad * 2f).coerceAtLeast(1f)

            // Subtle scale ticks
            for (i in 0..6) {
                val y = pad + trackH * (i / 6f)
                val isCenter = centerDetent && i == 3
                val tickW = if (isCenter) 14.dp.toPx() else 8.dp.toPx()
                drawLine(
                    color = if (isCenter) TextSecondary else ConsoleBorderStrong,
                    start = Offset(cx - tickW - 4.dp.toPx(), y),
                    end = Offset(cx - 5.dp.toPx(), y),
                    strokeWidth = if (isCenter) 1.5.dp.toPx() else 1.dp.toPx(),
                )
                drawLine(
                    color = if (isCenter) TextSecondary else ConsoleBorderStrong,
                    start = Offset(cx + 5.dp.toPx(), y),
                    end = Offset(cx + tickW + 4.dp.toPx(), y),
                    strokeWidth = if (isCenter) 1.5.dp.toPx() else 1.dp.toPx(),
                )
            }

            // Recessed slot
            val slotW = 5.dp.toPx()
            drawRoundRect(
                color = ConsoleWell,
                topLeft = Offset(cx - slotW / 2f, pad),
                size = Size(slotW, trackH),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )

            // Active fill
            val thumbY = pad + (1f - norm) * trackH
            if (centerDetent) {
                val midY = pad + trackH * 0.5f
                val top = minOf(thumbY, midY)
                val h = kotlin.math.abs(thumbY - midY)
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(cx - slotW / 2f, top),
                    size = Size(slotW, h),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
            } else {
                drawRoundRect(
                    color = accentColor,
                    topLeft = Offset(cx - slotW / 2f, thumbY),
                    size = Size(slotW, (pad + trackH) - thumbY),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
            }

            // Heavy chamfered hardware fader cap
            val capW = 30.dp.toPx()
            val capH = 14.dp.toPx()
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF424B5E), Color(0xFF1E232E)),
                    startY = thumbY - capH / 2f,
                    endY = thumbY + capH / 2f,
                ),
                topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(3.dp.toPx()),
            )
            drawRoundRect(
                color = ConsoleBorderStrong,
                topLeft = Offset(cx - capW / 2f, thumbY - capH / 2f),
                size = Size(capW, capH),
                cornerRadius = CornerRadius(3.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawLine(
                color = accentColor,
                start = Offset(cx - capW / 2f + 4.dp.toPx(), thumbY),
                end = Offset(cx + capW / 2f - 4.dp.toPx(), thumbY),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Full-width club Master Crossfader with Deck A cyan / Deck B amber glow.
 */
@Composable
fun MasterCrossfader(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val currentCallback by rememberUpdatedState(onValueChange)
    val norm = ((value + 1f) * 0.5f).coerceIn(0f, 1f)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ConsoleWell)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp),
    ) {
        Text(
            text = "A",
            style = MaterialTheme.typography.titleMedium,
            color = if (value <= 0.25f) DeckACyan else TextMuted,
            modifier = Modifier
                .width(20.dp)
                .testTag("crossfader_label_a"),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("master_crossfader")
                .pointerInput(Unit) {
                    detectTapGestures(
                        onDoubleTap = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            currentCallback(0f)
                        }
                    )
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            val pad = 18.dp.toPx()
                            val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                            val frac = ((offset.x - pad) / usable).coerceIn(0f, 1f)
                            currentCallback(frac * 2f - 1f)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pad = 18.dp.toPx()
                            val usable = (size.width - pad * 2f).coerceAtLeast(1f)
                            val frac = ((change.position.x - pad) / usable).coerceIn(0f, 1f)
                            val next = frac * 2f - 1f
                            currentCallback(if (kotlin.math.abs(next) < 0.04f) 0f else next)
                        }
                    )
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height / 2f
                val pad = 18.dp.toPx()
                val trackW = (size.width - pad * 2f).coerceAtLeast(1f)

                // Scale ticks
                for (i in 0..8) {
                    val x = pad + trackW * (i / 8f)
                    val isCenter = i == 4
                    val h = if (isCenter) 14.dp.toPx() else 7.dp.toPx()
                    drawLine(
                        color = if (isCenter) TextPrimary.copy(alpha = 0.7f) else ConsoleBorderStrong,
                        start = Offset(x, cy - h - 5.dp.toPx()),
                        end = Offset(x, cy - 6.dp.toPx()),
                        strokeWidth = if (isCenter) 2.dp.toPx() else 1.dp.toPx(),
                    )
                    drawLine(
                        color = if (isCenter) TextPrimary.copy(alpha = 0.7f) else ConsoleBorderStrong,
                        start = Offset(x, cy + 6.dp.toPx()),
                        end = Offset(x, cy + h + 5.dp.toPx()),
                        strokeWidth = if (isCenter) 2.dp.toPx() else 1.dp.toPx(),
                    )
                }

                // Dual-color gradient recessed rail
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(DeckACyan.copy(alpha = 0.55f), ConsoleBorder, DeckBAmber.copy(alpha = 0.55f)),
                        startX = pad,
                        endX = pad + trackW,
                    ),
                    topLeft = Offset(pad, cy - 3.dp.toPx()),
                    size = Size(trackW, 6.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )

                // Heavy crossfader cap
                val thumbX = pad + norm * trackW
                val capW = 28.dp.toPx()
                val capH = 34.dp.toPx()
                val glowColor = when {
                    value < -0.1f -> DeckACyan
                    value > 0.1f -> DeckBAmber
                    else -> TextPrimary
                }
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(Color(0xFF3E4658), Color(0xFF1F2430), Color(0xFF3E4658)),
                        startX = thumbX - capW / 2f,
                        endX = thumbX + capW / 2f,
                    ),
                    topLeft = Offset(thumbX - capW / 2f, cy - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5.dp.toPx()),
                )
                drawRoundRect(
                    color = glowColor.copy(alpha = 0.75f),
                    topLeft = Offset(thumbX - capW / 2f, cy - capH / 2f),
                    size = Size(capW, capH),
                    cornerRadius = CornerRadius(5.dp.toPx()),
                    style = Stroke(width = 1.2.dp.toPx()),
                )
                drawLine(
                    color = glowColor,
                    start = Offset(thumbX, cy - capH / 2f + 5.dp.toPx()),
                    end = Offset(thumbX, cy + capH / 2f - 5.dp.toPx()),
                    strokeWidth = 2.6.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = "B",
            style = MaterialTheme.typography.titleMedium,
            color = if (value >= -0.25f) DeckBAmber else TextMuted,
            modifier = Modifier
                .width(20.dp)
                .testTag("crossfader_label_b"),
        )
    }
}

/**
 * Segmented vertical LED VU meter for deck channels.
 */
@Composable
fun VerticalVuMeter(
    level: Float,
    modifier: Modifier = Modifier,
    segments: Int = 10,
) {
    Canvas(modifier = modifier) {
        val gap = 2.dp.toPx()
        val segH = ((size.height - gap * (segments - 1)) / segments).coerceAtLeast(1f)
        val litCount = (level.coerceIn(0f, 1.05f) * segments).toInt()
        for (i in 0 until segments) {
            val fromBottom = i
            val y = size.height - (i + 1) * segH - i * gap
            val color = when {
                fromBottom >= segments - 1 -> CueCrimson
                fromBottom >= segments - 3 -> DeckBAmber
                else -> SyncLime
            }
            val isLit = fromBottom < litCount
            drawRoundRect(
                color = if (isLit) color else ConsoleWell,
                topLeft = Offset(0f, y),
                size = Size(size.width, segH),
                cornerRadius = CornerRadius(1.5.dp.toPx()),
            )
        }
    }
}

/**
 * Compact horizontal stereo LED VU meter bar for the console top bar.
 */
@Composable
fun HorizontalMasterVu(
    left: Float,
    right: Float,
    clipped: Boolean,
    modifier: Modifier = Modifier,
    segments: Int = 12,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        listOf(left, right).forEach { lvl ->
            Canvas(modifier = Modifier.fillMaxWidth().height(5.dp)) {
                val gap = 2.dp.toPx()
                val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(1f)
                val lit = (lvl.coerceIn(0f, 1f) * segments).toInt()
                for (i in 0 until segments) {
                    val x = i * (segW + gap)
                    val color = when {
                        i >= segments - 1 -> if (clipped || i < lit) CueCrimson else ConsoleWell
                        i >= segments - 3 -> DeckBAmber
                        else -> SyncLime
                    }
                    val active = i < lit || (i == segments - 1 && clipped)
                    drawRoundRect(
                        color = if (active) color else ConsoleWell,
                        topLeft = Offset(x, 0f),
                        size = Size(segW, size.height),
                        cornerRadius = CornerRadius(1.dp.toPx()),
                    )
                }
            }
        }
    }
}

/**
 * Tactile backlit hardware pad button with >=48dp touch target and spring color state.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ConsolePad(
    label: String,
    active: Boolean,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subLabel: String? = null,
    onLongClick: (() -> Unit)? = null,
    testTag: String = "pad_$label",
) {
    val haptics = LocalHapticFeedback.current
    val bg by animateColorAsState(
        targetValue = if (active) accentColor.copy(alpha = 0.22f) else ConsoleSurfaceVariant,
        animationSpec = spring(stiffness = 600f),
        label = "pad_bg",
    )
    val border by animateColorAsState(
        targetValue = if (active) accentColor else ConsoleBorder,
        animationSpec = spring(stiffness = 600f),
        label = "pad_border",
    )
    val textColor = if (active) accentColor else TextPrimary

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(width = if (active) 1.5.dp else 1.dp, color = border, shape = RoundedCornerShape(10.dp))
            .testTag(testTag)
            .let { mod ->
                if (onLongClick != null) {
                    mod.combinedClickable(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLongClick()
                        },
                    )
                } else {
                    mod.clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onClick()
                    }
                }
            }
            .padding(horizontal = 6.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
            if (subLabel != null) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (active) accentColor.copy(alpha = 0.9f) else TextMuted,
                    maxLines = 1,
                )
            }
        }
    }
}
