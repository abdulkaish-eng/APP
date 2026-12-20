package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.DeckUiState
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleWell
import com.example.ui.theme.CueCrimson
import com.example.ui.theme.DeckACyan
import com.example.ui.theme.DeckBAmber
import com.example.ui.theme.HotCueColors
import com.example.ui.theme.LoopTeal
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.WaveBassA
import com.example.ui.theme.WaveBassB
import com.example.ui.theme.WaveHighA
import com.example.ui.theme.WaveHighB
import com.example.ui.theme.WaveMidA
import com.example.ui.theme.WaveMidB
import kotlin.math.abs

/**
 * Dual stacked real-time scrolling frequency-colored waveforms with beat grid,
 * active loop region, cue flags, center playhead needle, and drag-to-scrub.
 */
@Composable
fun DualScrollingWaveforms(
    deckA: DeckUiState,
    deckB: DeckUiState,
    onSeekA: (Long) -> Unit,
    onSeekB: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ConsoleWell)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp)),
    ) {
        ScrollingWaveformLane(
            deck = deckA,
            bassColor = WaveBassA,
            midColor = WaveMidA,
            highColor = WaveHighA,
            accentColor = DeckACyan,
            badgeText = "A",
            onSeek = onSeekA,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("waveform_deck_a"),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ConsoleBorder),
        )
        ScrollingWaveformLane(
            deck = deckB,
            bassColor = WaveBassB,
            midColor = WaveMidB,
            highColor = WaveHighB,
            accentColor = DeckBAmber,
            badgeText = "B",
            onSeek = onSeekB,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("waveform_deck_b"),
        )
    }
}

@Composable
private fun ScrollingWaveformLane(
    deck: DeckUiState,
    bassColor: Color,
    midColor: Color,
    highColor: Color,
    accentColor: Color,
    badgeText: String,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val curDeck by rememberUpdatedState(deck)
    val curOnSeek by rememberUpdatedState(onSeek)
    // Show ~8 seconds across the waveform viewport for crystal-clear beat alignment
    val windowSeconds = 8.0

    Box(
        modifier = modifier.pointerInput(Unit) {
            detectHorizontalDragGestures { change, dragAmount ->
                change.consume()
                val d = curDeck
                if (d.totalFrames > 0L) {
                    val framesVisible = windowSeconds * d.sampleRate
                    val deltaFrames = (-dragAmount / size.width.coerceAtLeast(1)) * framesVisible
                    val target = (d.positionFrames + deltaFrames.toLong()).coerceIn(0L, d.totalFrames - 1)
                    curOnSeek(target)
                }
            }
        }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cy = h / 2f
            val wf = deck.waveform ?: return@Canvas
            val sr = deck.sampleRate.coerceAtLeast(1)
            val windowFrames = windowSeconds * sr
            val halfWindow = windowFrames * 0.5
            val startFrame = deck.positionFrames - halfWindow
            val endFrame = deck.positionFrames + halfWindow

            // Active loop highlight region
            if (deck.loop.active && deck.loop.endFrame > deck.loop.startFrame) {
                val x0 = (((deck.loop.startFrame - startFrame) / windowFrames) * w).toFloat().coerceIn(0f, w)
                val x1 = (((deck.loop.endFrame - startFrame) / windowFrames) * w).toFloat().coerceIn(0f, w)
                if (x1 > x0) {
                    drawRect(
                        color = LoopTeal.copy(alpha = 0.22f),
                        topLeft = Offset(x0, 0f),
                        size = Size(x1 - x0, h),
                    )
                    drawLine(LoopTeal, Offset(x0, 0f), Offset(x0, h), strokeWidth = 1.8.dp.toPx())
                    drawLine(LoopTeal, Offset(x1, 0f), Offset(x1, h), strokeWidth = 1.8.dp.toPx())
                }
            }

            // Frequency-layered vertical waveform bars
            val barStep = 3.dp.toPx()
            val barW = 2.dp.toPx()
            val maxAmpH = h * 0.44f
            var x = 0f
            while (x < w) {
                val frame = startFrame + (x / w) * windowFrames
                if (frame >= 0.0 && frame < deck.totalFrames) {
                    val pIdx = (frame / wf.framesPerPeak).toInt().coerceIn(0, wf.size - 1)
                    val bass = wf.bassPeaks[pIdx]
                    val mid = wf.midPeaks[pIdx]
                    val high = wf.highPeaks[pIdx]

                    val bH = (bass * maxAmpH).coerceAtLeast(1.dp.toPx())
                    val mH = (mid * maxAmpH * 0.85f)
                    val hH = (high * maxAmpH * 0.55f)
                    val pastAlpha = if (x < w * 0.5f) 0.5f else 0.95f

                    drawLine(
                        color = bassColor.copy(alpha = pastAlpha),
                        start = Offset(x, cy - bH),
                        end = Offset(x, cy + bH),
                        strokeWidth = barW,
                    )
                    if (mH > 1.5f) {
                        drawLine(
                            color = midColor.copy(alpha = pastAlpha * 0.9f),
                            start = Offset(x, cy - mH),
                            end = Offset(x, cy + mH),
                            strokeWidth = barW * 0.8f,
                        )
                    }
                    if (hH > 1.5f) {
                        drawLine(
                            color = highColor.copy(alpha = pastAlpha * 0.85f),
                            start = Offset(x, cy - hH),
                            end = Offset(x, cy + hH),
                            strokeWidth = barW * 0.55f,
                        )
                    }
                }
                x += barStep
            }

            // Beat grid lines
            val bpm = (deck.track?.bpm ?: 120f).coerceAtLeast(60f)
            val framesPerBeat = (sr * 60.0) / bpm
            val offset = deck.beatOffsetFrame.toDouble()
            val firstBeat = kotlin.math.floor((startFrame - offset) / framesPerBeat).toLong()
            val lastBeat = kotlin.math.ceil((endFrame - offset) / framesPerBeat).toLong()
            for (b in firstBeat..lastBeat) {
                if (b < 0L) continue
                val bf = offset + b * framesPerBeat
                val bx = (((bf - startFrame) / windowFrames) * w).toFloat()
                if (bx in 0f..w) {
                    val isDownbeat = (b % 4L) == 0L
                    drawLine(
                        color = if (isDownbeat) TextPrimary.copy(alpha = 0.55f) else TextPrimary.copy(alpha = 0.18f),
                        start = Offset(bx, 0f),
                        end = Offset(bx, h),
                        strokeWidth = if (isDownbeat) 1.5.dp.toPx() else 0.8.dp.toPx(),
                    )
                }
            }

            // Cue marker flag
            val cueX = (((deck.cueFrame - startFrame) / windowFrames) * w).toFloat()
            if (cueX in 0f..w) {
                drawLine(CueCrimson, Offset(cueX, 0f), Offset(cueX, h), strokeWidth = 1.6.dp.toPx())
                val tri = Path().apply {
                    moveTo(cueX, 0f)
                    lineTo(cueX + 7.dp.toPx(), 0f)
                    lineTo(cueX, 8.dp.toPx())
                    close()
                }
                drawPath(tri, CueCrimson)
            }

            // Hot Cue flags
            deck.hotCues.forEachIndexed { idx, hc ->
                if (hc != null) {
                    val hx = (((hc - startFrame) / windowFrames) * w).toFloat()
                    if (hx in 0f..w) {
                        val c = HotCueColors[idx % HotCueColors.size]
                        drawLine(c, Offset(hx, 0f), Offset(hx, h), strokeWidth = 1.4.dp.toPx())
                        drawCircle(c, radius = 3.5.dp.toPx(), center = Offset(hx, h - 5.dp.toPx()))
                    }
                }
            }

            // Center fixed playhead needle
            val center = w / 2f
            drawLine(
                color = accentColor.copy(alpha = 0.35f),
                start = Offset(center, 0f),
                end = Offset(center, h),
                strokeWidth = 5.dp.toPx(),
            )
            drawLine(
                color = TextPrimary,
                start = Offset(center, 0f),
                end = Offset(center, h),
                strokeWidth = 1.8.dp.toPx(),
            )
        }

        // Deck corner badge
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(accentColor.copy(alpha = 0.85f))
                .padding(horizontal = 5.dp, vertical = 1.dp),
        ) {
            Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color(0xFF0A0B0E),
            )
        }
    }
}

/**
 * Compact full-track waveform overview bar with tap/drag seeking.
 */
@Composable
fun OverviewWaveformBar(
    deck: DeckUiState,
    accentColor: Color,
    onSeekFraction: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val curSeek by rememberUpdatedState(onSeekFraction)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(ConsoleWell)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(6.dp))
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    curSeek((offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                    curSeek((change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f))
                }
            }
    ) {
        val wf = deck.waveform ?: return@Canvas
        val w = size.width
        val h = size.height
        val bins = 64
        val step = w / bins
        val prog = deck.progressFraction

        for (i in 0 until bins) {
            val idx = ((i.toFloat() / bins) * wf.size).toInt().coerceIn(0, wf.size - 1)
            val amp = maxOf(wf.bassPeaks[idx], wf.midPeaks[idx] * 0.8f)
            val barH = (amp * h * 0.82f).coerceAtLeast(2f)
            val frac = i.toFloat() / bins
            drawLine(
                color = if (frac <= prog) accentColor.copy(alpha = 0.45f) else accentColor.copy(alpha = 0.9f),
                start = Offset(i * step + step * 0.5f, h - barH),
                end = Offset(i * step + step * 0.5f, h),
                strokeWidth = (step * 0.65f).coerceAtLeast(1.5f),
            )
        }

        // Loop highlight
        if (deck.loop.active && deck.totalFrames > 0L) {
            val l0 = (deck.loop.startFrame.toFloat() / deck.totalFrames) * w
            val l1 = (deck.loop.endFrame.toFloat() / deck.totalFrames) * w
            drawRect(LoopTeal.copy(alpha = 0.3f), Offset(l0, 0f), Size((l1 - l0).coerceAtLeast(2f), h))
        }

        // Hot cue ticks
        if (deck.totalFrames > 0L) {
            deck.hotCues.forEachIndexed { idx, hc ->
                if (hc != null) {
                    val hx = (hc.toFloat() / deck.totalFrames) * w
                    drawLine(HotCueColors[idx % HotCueColors.size], Offset(hx, 0f), Offset(hx, h), strokeWidth = 1.5.dp.toPx())
                }
            }
        }

        // Playhead
        val px = prog * w
        drawLine(TextPrimary, Offset(px, 0f), Offset(px, h), strokeWidth = 2.dp.toPx())
    }
}
