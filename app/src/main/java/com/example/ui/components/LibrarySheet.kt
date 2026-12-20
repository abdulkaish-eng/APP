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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.DeckId
import com.example.audio.DjTrack
import com.example.audio.TrackSource
import com.example.ui.theme.ConsoleBackground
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
fun LibrarySheet(
    tracks: List<DjTrack>,
    targetDeck: DeckId,
    isImporting: Boolean,
    statusMessage: String?,
    loadedTrackAId: String?,
    loadedTrackBId: String?,
    onImportClick: () -> Unit,
    onLoadTrack: (DeckId, DjTrack) -> Unit,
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
                .padding(bottom = 24.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.GraphicEq,
                    contentDescription = null,
                    tint = if (targetDeck == DeckId.A) DeckACyan else DeckBAmber,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.action_library),
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = "Built-in studio tracks & local audio import",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_library_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close library",
                        tint = TextSecondary,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Local audio import card (uses zero-permission SAF OpenDocument)
            Button(
                onClick = onImportClick,
                enabled = !isImporting,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (targetDeck == DeckId.A) DeckACyan else DeckBAmber,
                    contentColor = ConsoleBackground,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("import_local_audio_button"),
            ) {
                if (isImporting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = ConsoleBackground,
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Decoding & Detecting BPM…", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "IMPORT AUDIO → DECK ${targetDeck.label}",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = statusMessage ?: stringResource(R.string.import_hint),
                style = MaterialTheme.typography.bodySmall,
                color = if (statusMessage != null && statusMessage.startsWith("Could not")) {
                    MaterialTheme.colorScheme.error
                } else if (statusMessage != null) {
                    SyncLime
                } else {
                    TextMuted
                },
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
            ) {
                items(tracks, key = { it.id }) { track ->
                    val onA = track.id == loadedTrackAId
                    val onB = track.id == loadedTrackBId
                    TrackRowCard(
                        track = track,
                        isLoadedA = onA,
                        isLoadedB = onB,
                        onLoadA = { onLoadTrack(DeckId.A, track); onDismiss() },
                        onLoadB = { onLoadTrack(DeckId.B, track); onDismiss() },
                    )
                }
            }
        }
    }
}

@Composable
private fun TrackRowCard(
    track: DjTrack,
    isLoadedA: Boolean,
    isLoadedB: Boolean,
    onLoadA: () -> Unit,
    onLoadB: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ConsoleSurfaceVariant)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(ConsoleWell),
        ) {
            Icon(
                imageVector = if (track.source == TrackSource.LOCAL_FILE) {
                    Icons.Rounded.AudioFile
                } else {
                    Icons.Rounded.GraphicEq
                },
                contentDescription = null,
                tint = if (isLoadedA) DeckACyan else if (isLoadedB) DeckBAmber else TextSecondary,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = String.format("%.1f BPM", track.bpm),
                    style = MaterialTheme.typography.labelSmall,
                    color = SyncLime,
                )
                Text(
                    text = "${track.musicalKey} • ${track.camelotKey}",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
                Text(
                    text = formatDuration(track.durationMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        // Load A button (>= 48dp touch target)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(48.dp)
                .width(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isLoadedA) DeckACyan.copy(alpha = 0.25f) else ConsoleWell)
                .border(1.dp, if (isLoadedA) DeckACyan else ConsoleBorder, RoundedCornerShape(8.dp))
                .testTag("load_a_${track.id}")
                .clickable(onClick = onLoadA),
        ) {
            Text(
                text = "A",
                style = MaterialTheme.typography.labelLarge,
                color = DeckACyan,
            )
        }
        Spacer(Modifier.width(6.dp))
        // Load B button (>= 48dp touch target)
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(48.dp)
                .width(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (isLoadedB) DeckBAmber.copy(alpha = 0.25f) else ConsoleWell)
                .border(1.dp, if (isLoadedB) DeckBAmber else ConsoleBorder, RoundedCornerShape(8.dp))
                .testTag("load_b_${track.id}")
                .clickable(onClick = onLoadB),
        ) {
            Text(
                text = "B",
                style = MaterialTheme.typography.labelLarge,
                color = DeckBAmber,
            )
        }
    }
}

private fun formatDuration(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return String.format("%d:%02d", min, sec)
}
