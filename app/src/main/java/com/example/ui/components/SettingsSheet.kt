package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.CrossfaderCurve
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceVariant
import com.example.ui.theme.ConsoleWell
import com.example.ui.theme.DeckACyan
import com.example.ui.theme.DeckBAmber
import com.example.ui.theme.SyncLime
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    masterGain: Float,
    crossfaderCurve: CrossfaderCurve,
    pitchRange: Float,
    audioLatencyMs: Float,
    midiDevices: List<String>,
    onMasterGainChange: (Float) -> Unit,
    onCrossfaderCurveChange: (CrossfaderCurve) -> Unit,
    onPitchRangeChange: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ConsoleSurface,
        contentColor = TextPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = DeckACyan, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_settings),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss, modifier = Modifier.testTag("close_settings_button")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close settings", tint = TextSecondary)
                }
            }

            // Master Output Gain
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ConsoleSurfaceVariant)
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("MASTER OUTPUT", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(
                        text = "${(masterGain * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = SyncLime,
                    )
                }
                Slider(
                    value = masterGain,
                    onValueChange = onMasterGainChange,
                    valueRange = 0f..1.2f,
                    colors = SliderDefaults.colors(
                        thumbColor = SyncLime,
                        activeTrackColor = SyncLime,
                        inactiveTrackColor = ConsoleWell,
                    ),
                    modifier = Modifier.testTag("master_gain_slider"),
                )
                Text(
                    text = "Soft-knee analog limiter active on master bus",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextMuted,
                )
            }

            // Crossfader curve
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("CROSSFADER CURVE", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    CrossfaderCurve.entries.forEach { curve ->
                        val active = curve == crossfaderCurve
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) DeckACyan.copy(alpha = 0.2f) else ConsoleWell)
                                .border(1.dp, if (active) DeckACyan else ConsoleBorder, RoundedCornerShape(10.dp))
                                .testTag("curve_${curve.name.lowercase()}")
                                .clickable { onCrossfaderCurveChange(curve) },
                        ) {
                            Text(
                                text = curve.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) DeckACyan else TextSecondary,
                            )
                        }
                    }
                }
            }

            // Tempo Pitch Range
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("TEMPO / PITCH RANGE", style = MaterialTheme.typography.titleSmall, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(6f, 12f, 25f).forEach { range ->
                        val active = pitchRange == range
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) DeckBAmber.copy(alpha = 0.2f) else ConsoleWell)
                                .border(1.dp, if (active) DeckBAmber else ConsoleBorder, RoundedCornerShape(10.dp))
                                .testTag("pitch_range_${range.toInt()}")
                                .clickable { onPitchRangeChange(range) },
                        ) {
                            Text(
                                text = "±${range.toInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (active) DeckBAmber else TextSecondary,
                            )
                        }
                    }
                }
            }

            // Engine & MIDI Hardware Diagnostics
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ConsoleWell)
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                Icon(Icons.Rounded.Memory, contentDescription = null, tint = SyncLime, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("PCM LOW-LATENCY ENGINE", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    Text(
                        text = String.format("44.1 kHz Stereo • ~%.1f ms buffer • 32-bit DSP", audioLatencyMs),
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(ConsoleWell)
                    .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
            ) {
                Icon(
                    Icons.Rounded.Usb,
                    contentDescription = null,
                    tint = if (midiDevices.isNotEmpty()) DeckACyan else TextMuted,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("MIDI CONTROLLER SUPPORT", style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    Text(
                        text = if (midiDevices.isNotEmpty()) {
                            "Connected: ${midiDevices.joinToString(", ")}"
                        } else {
                            stringResource(R.string.no_midi_devices)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (midiDevices.isNotEmpty()) SyncLime else TextMuted,
                    )
                }
            }
        }
    }
}
