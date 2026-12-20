package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.ConsoleTab
import com.example.audio.ConsoleUiState
import com.example.audio.DeckId
import com.example.audio.DeckUiState
import com.example.ui.components.ConsolePad
import com.example.ui.components.DualScrollingWaveforms
import com.example.ui.components.HorizontalMasterVu
import com.example.ui.components.JogWheel
import com.example.ui.components.LibrarySheet
import com.example.ui.components.MasterCrossfader
import com.example.ui.components.OverviewWaveformBar
import com.example.ui.components.RotaryKnob
import com.example.ui.components.SettingsSheet
import com.example.ui.components.VerticalFader
import com.example.ui.components.VerticalVuMeter
import com.example.ui.theme.ConsoleBackground
import com.example.ui.theme.ConsoleBorder
import com.example.ui.theme.ConsoleSurface
import com.example.ui.theme.ConsoleSurfaceVariant
import com.example.ui.theme.ConsoleWell
import com.example.ui.theme.CueCrimson
import com.example.ui.theme.DeckACyan
import com.example.ui.theme.DeckBAmber
import com.example.ui.theme.FxViolet
import com.example.ui.theme.HotCueColors
import com.example.ui.theme.LoopTeal
import com.example.ui.theme.SyncLime
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DjConsoleScreen(viewModel: DjViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    // Zero-permission SAF audio file picker (MP3, WAV, FLAC, M4A, OGG)
    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importLocalAudio(uri)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0E1118), ConsoleBackground, Color(0xFF08090C))
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 680.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp),
            ) {
                ConsoleTopBar(
                    state = state,
                    onOpenLibrary = { viewModel.openLibrary(DeckId.A) },
                    onOpenSettings = { viewModel.openSettings() },
                )

                // Surface audio engine issues clearly with one-tap recovery
                if (state.engineError != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 4.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CueCrimson.copy(alpha = 0.2f))
                            .border(1.dp, CueCrimson, RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = state.engineError ?: "Audio engine error",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "RETRY",
                            style = MaterialTheme.typography.labelLarge,
                            color = CueCrimson,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { viewModel.retryAudioEngine() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("retry_audio_button"),
                        )
                    }
                }

                // Always-visible real-time dual scrolling waveforms
                DualScrollingWaveforms(
                    deckA = state.deckA,
                    deckB = state.deckB,
                    onSeekA = { viewModel.seekToFrame(DeckId.A, it) },
                    onSeekB = { viewModel.seekToFrame(DeckId.B, it) },
                    modifier = Modifier.padding(top = 4.dp),
                )

                if (isWide) {
                    // Wide / Landscape club booth layout: Deck A | Central Rack | Deck B
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DeckPanel(
                            deck = state.deckA,
                            accentColor = DeckACyan,
                            onTogglePlay = { viewModel.togglePlay(DeckId.A) },
                            onCue = { viewModel.cue(DeckId.A) },
                            onSync = { viewModel.syncDeck(DeckId.A) },
                            onSeekFraction = { viewModel.seekToFraction(DeckId.A, it) },
                            onScratch = { act, vel -> viewModel.setScratching(DeckId.A, act, vel) },
                            onPitchChange = { viewModel.setPitchPercent(DeckId.A, it) },
                            onToggleKeyLock = { viewModel.toggleKeyLock(DeckId.A) },
                            onShiftKey = { viewModel.shiftKey(DeckId.A, it) },
                            onOpenLibrary = { viewModel.openLibrary(DeckId.A) },
                            compact = false,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                        Column(
                            modifier = Modifier
                                .weight(1.1f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            LowerRackTabs(state.activeTab, viewModel::selectTab)
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                LowerRackContent(state, viewModel)
                            }
                            MasterCrossfader(
                                value = state.crossfader,
                                onValueChange = viewModel::setCrossfader,
                            )
                        }
                        DeckPanel(
                            deck = state.deckB,
                            accentColor = DeckBAmber,
                            onTogglePlay = { viewModel.togglePlay(DeckId.B) },
                            onCue = { viewModel.cue(DeckId.B) },
                            onSync = { viewModel.syncDeck(DeckId.B) },
                            onSeekFraction = { viewModel.seekToFraction(DeckId.B, it) },
                            onScratch = { act, vel -> viewModel.setScratching(DeckId.B, act, vel) },
                            onPitchChange = { viewModel.setPitchPercent(DeckId.B, it) },
                            onToggleKeyLock = { viewModel.toggleKeyLock(DeckId.B) },
                            onShiftKey = { viewModel.shiftKey(DeckId.B, it) },
                            onOpenLibrary = { viewModel.openLibrary(DeckId.B) },
                            compact = false,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                } else {
                    // Compact Portrait layout: Dual Decks + Switchable Rack + Persistent Crossfader
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            DeckPanel(
                                deck = state.deckA,
                                accentColor = DeckACyan,
                                onTogglePlay = { viewModel.togglePlay(DeckId.A) },
                                onCue = { viewModel.cue(DeckId.A) },
                                onSync = { viewModel.syncDeck(DeckId.A) },
                                onSeekFraction = { viewModel.seekToFraction(DeckId.A, it) },
                                onScratch = { act, vel -> viewModel.setScratching(DeckId.A, act, vel) },
                                onPitchChange = { viewModel.setPitchPercent(DeckId.A, it) },
                                onToggleKeyLock = { viewModel.toggleKeyLock(DeckId.A) },
                                onShiftKey = { viewModel.shiftKey(DeckId.A, it) },
                                onOpenLibrary = { viewModel.openLibrary(DeckId.A) },
                                compact = true,
                                modifier = Modifier.weight(1f),
                            )
                            DeckPanel(
                                deck = state.deckB,
                                accentColor = DeckBAmber,
                                onTogglePlay = { viewModel.togglePlay(DeckId.B) },
                                onCue = { viewModel.cue(DeckId.B) },
                                onSync = { viewModel.syncDeck(DeckId.B) },
                                onSeekFraction = { viewModel.seekToFraction(DeckId.B, it) },
                                onScratch = { act, vel -> viewModel.setScratching(DeckId.B, act, vel) },
                                onPitchChange = { viewModel.setPitchPercent(DeckId.B, it) },
                                onToggleKeyLock = { viewModel.toggleKeyLock(DeckId.B) },
                                onShiftKey = { viewModel.shiftKey(DeckId.B, it) },
                                onOpenLibrary = { viewModel.openLibrary(DeckId.B) },
                                compact = true,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        LowerRackTabs(state.activeTab, viewModel::selectTab)
                        LowerRackContent(state, viewModel)
                    }

                    // Persistent Crossfader Dock above bottom system gesture bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(bottom = 6.dp, top = 2.dp),
                    ) {
                        MasterCrossfader(
                            value = state.crossfader,
                            onValueChange = viewModel::setCrossfader,
                        )
                    }
                }
            }
        }
    }

    if (state.showLibrarySheet) {
        LibrarySheet(
            tracks = state.library,
            targetDeck = state.libraryTargetDeck,
            isImporting = state.isImportingAudio,
            statusMessage = state.importStatusMessage,
            loadedTrackAId = state.deckA.track?.id,
            loadedTrackBId = state.deckB.track?.id,
            onImportClick = {
                runCatching { audioPicker.launch(arrayOf("audio/*")) }
            },
            onLoadTrack = viewModel::loadTrack,
            onDismiss = viewModel::closeLibrary,
        )
    }

    if (state.showSettingsSheet) {
        SettingsSheet(
            masterGain = state.masterGain,
            crossfaderCurve = state.crossfaderCurve,
            pitchRange = state.deckA.pitchRange,
            audioLatencyMs = state.audioLatencyMs,
            midiDevices = state.midiDevices,
            onMasterGainChange = viewModel::setMasterGain,
            onCrossfaderCurveChange = viewModel::setCrossfaderCurve,
            onPitchRangeChange = viewModel::setPitchRange,
            onDismiss = viewModel::closeSettings,
        )
    }
}

@Composable
private fun ConsoleTopBar(
    state: ConsoleUiState,
    onOpenLibrary: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .padding(horizontal = 2.dp),
    ) {
        // Brand emblem
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(listOf(DeckACyan, DeckBAmber))
                    )
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = stringResource(R.string.brand_title),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp,
                ),
                color = TextPrimary,
            )
        }

        Spacer(Modifier.width(12.dp))

        // Live stereo master VU meter
        HorizontalMasterVu(
            left = state.masterVuLeft,
            right = state.masterVuRight,
            clipped = state.masterPeakClip,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 4.dp),
        )

        if (state.midiDevices.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(SyncLime.copy(alpha = 0.2f))
                    .border(1.dp, SyncLime, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text("MIDI", style = MaterialTheme.typography.labelSmall, color = SyncLime)
            }
        }

        IconButton(
            onClick = onOpenLibrary,
            modifier = Modifier.testTag("open_library_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = stringResource(R.string.action_library),
                tint = DeckACyan,
                modifier = Modifier.size(22.dp),
            )
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.testTag("open_settings_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = stringResource(R.string.action_settings),
                tint = TextSecondary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun DeckPanel(
    deck: DeckUiState,
    accentColor: Color,
    onTogglePlay: () -> Unit,
    onCue: () -> Unit,
    onSync: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onScratch: (Boolean, Double) -> Unit,
    onPitchChange: (Float) -> Unit,
    onToggleKeyLock: () -> Unit,
    onShiftKey: (Int) -> Unit,
    onOpenLibrary: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(ConsoleSurface)
            .border(1.dp, if (deck.isPlaying) accentColor.copy(alpha = 0.55f) else ConsoleBorder, RoundedCornerShape(14.dp))
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Track Header (tap to open Library for this deck!)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ConsoleWell)
                .clickable(onClick = onOpenLibrary)
                .testTag("deck_header_${deck.deckId.label}")
                .padding(horizontal = 6.dp, vertical = 5.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(20.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(accentColor),
            ) {
                Text(
                    text = deck.deckId.label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = ConsoleBackground,
                )
            }
            Spacer(Modifier.width(6.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deck.track?.title ?: "Tap to Load",
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 11.sp),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(
                        text = "-${formatRemaining(deck.remainingMs)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = TextSecondary,
                    )
                    Text(
                        text = deck.track?.camelotKey ?: "--",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = accentColor,
                    )
                }
            }
            if (deck.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = accentColor,
                )
            }
        }

        // Overview waveform seek bar
        OverviewWaveformBar(
            deck = deck,
            accentColor = accentColor,
            onSeekFraction = onSeekFraction,
        )

        // Platter centered
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            JogWheel(
                angleDeg = deck.platterAngleDeg,
                progressFraction = deck.progressFraction,
                isPlaying = deck.isPlaying,
                accentColor = accentColor,
                deckLabel = "DECK ${deck.deckId.label}",
                bpmText = String.format("%.1f", deck.effectiveBpm),
                onScratchState = onScratch,
                size = if (compact) 92.dp else 148.dp,
            )
        }

        // Tempo / Pitch slider with Key Lock toggle
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(ConsoleWell)
                .padding(horizontal = 6.dp, vertical = 2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = String.format("%+.1f%%", deck.pitchPercent),
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = if (kotlin.math.abs(deck.pitchPercent) > 0.1f) accentColor else TextSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (deck.keyShiftSemitones == 0) "KEY" else "${if (deck.keyShiftSemitones > 0) "+" else ""}${deck.keyShiftSemitones}st",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = if (deck.keyLock) SyncLime else TextMuted,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onToggleKeyLock)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                    Text(
                        text = "♭",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onShiftKey(-1) }
                            .padding(horizontal = 4.dp),
                    )
                    Text(
                        text = "♯",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = TextSecondary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable { onShiftKey(1) }
                            .padding(horizontal = 4.dp),
                    )
                }
            }
            Slider(
                value = deck.pitchPercent,
                onValueChange = onPitchChange,
                valueRange = -deck.pitchRange..deck.pitchRange,
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = ConsoleSurfaceVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .testTag("pitch_slider_${deck.deckId.label}"),
            )
        }

        // Transport Buttons Row: SYNC | CUE | PLAY
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            ConsolePad(
                label = "SYNC",
                active = deck.syncActive,
                accentColor = SyncLime,
                onClick = onSync,
                testTag = "sync_btn_${deck.deckId.label}",
                modifier = Modifier.weight(1f),
            )
            ConsolePad(
                label = "CUE",
                active = false,
                accentColor = CueCrimson,
                onClick = onCue,
                testTag = "cue_btn_${deck.deckId.label}",
                modifier = Modifier.weight(1f),
            )
        }

        // Primary Play/Pause full-width backlit button
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (deck.isPlaying) accentColor else ConsoleSurfaceVariant)
                .border(
                    width = 1.5.dp,
                    color = accentColor,
                    shape = RoundedCornerShape(10.dp),
                )
                .testTag("play_btn_${deck.deckId.label}")
                .clickable(onClick = onTogglePlay),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(
                    imageVector = if (deck.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (deck.isPlaying) "Pause Deck ${deck.deckId.label}" else "Play Deck ${deck.deckId.label}",
                    tint = if (deck.isPlaying) ConsoleBackground else accentColor,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = if (deck.isPlaying) "PAUSE" else "PLAY",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (deck.isPlaying) ConsoleBackground else accentColor,
                )
            }
        }
    }
}

@Composable
private fun LowerRackTabs(
    activeTab: ConsoleTab,
    onSelectTab: (ConsoleTab) -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(ConsoleWell)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(10.dp))
            .padding(3.dp),
    ) {
        ConsoleTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val color = when (tab) {
                ConsoleTab.MIXER -> DeckACyan
                ConsoleTab.FX -> FxViolet
                ConsoleTab.LOOPS -> LoopTeal
            }
            val icon = when (tab) {
                ConsoleTab.MIXER -> Icons.Rounded.Tune
                ConsoleTab.FX -> Icons.Rounded.AutoAwesome
                ConsoleTab.LOOPS -> Icons.Rounded.Loop
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (selected) color.copy(alpha = 0.18f) else Color.Transparent)
                    .border(
                        width = if (selected) 1.dp else 0.dp,
                        color = if (selected) color else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                    )
                    .testTag("tab_${tab.name.lowercase()}")
                    .clickable { onSelectTab(tab) },
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) color else TextMuted,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = tab.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 11.sp),
                    color = if (selected) color else TextSecondary,
                )
            }
        }
    }
}

@Composable
private fun LowerRackContent(
    state: ConsoleUiState,
    viewModel: DjViewModel,
) {
    AnimatedContent(targetState = state.activeTab, label = "rack_tab") { tab ->
        when (tab) {
            ConsoleTab.MIXER -> MixerRackPanel(state, viewModel)
            ConsoleTab.FX -> FxRackPanel(state, viewModel)
            ConsoleTab.LOOPS -> LoopsAndCuesRackPanel(state, viewModel)
        }
    }
}

@Composable
private fun MixerRackPanel(
    state: ConsoleUiState,
    viewModel: DjViewModel,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ConsoleSurface)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Deck A 3-Band EQ column
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text("CH A EQ", style = MaterialTheme.typography.labelSmall, color = DeckACyan)
            RotaryKnob(
                label = "HI",
                value = state.deckA.eq.high,
                onValueChange = { viewModel.setEqHigh(DeckId.A, it) },
                accentColor = DeckACyan,
                knobSize = 44.dp,
                testTag = "eq_hi_a",
            )
            RotaryKnob(
                label = "MID",
                value = state.deckA.eq.mid,
                onValueChange = { viewModel.setEqMid(DeckId.A, it) },
                accentColor = DeckACyan,
                knobSize = 44.dp,
                testTag = "eq_mid_a",
            )
            RotaryKnob(
                label = "LOW",
                value = state.deckA.eq.low,
                onValueChange = { viewModel.setEqLow(DeckId.A, it) },
                accentColor = DeckACyan,
                knobSize = 44.dp,
                testTag = "eq_low_a",
            )
        }

        // Center Channel Faders & VU meters
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 4.dp),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("VOL", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = DeckACyan)
                VerticalFader(
                    value = state.deckA.volume,
                    onValueChange = { viewModel.setVolume(DeckId.A, it) },
                    accentColor = DeckACyan,
                    testTag = "vol_fader_a",
                    modifier = Modifier.height(172.dp),
                )
            }
            VerticalVuMeter(
                level = state.deckA.vuLevel,
                modifier = Modifier
                    .width(9.dp)
                    .height(152.dp),
            )
            VerticalVuMeter(
                level = state.deckB.vuLevel,
                modifier = Modifier
                    .width(9.dp)
                    .height(152.dp),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("VOL", style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp), color = DeckBAmber)
                VerticalFader(
                    value = state.deckB.volume,
                    onValueChange = { viewModel.setVolume(DeckId.B, it) },
                    accentColor = DeckBAmber,
                    testTag = "vol_fader_b",
                    modifier = Modifier.height(172.dp),
                )
            }
        }

        // Deck B 3-Band EQ column
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text("CH B EQ", style = MaterialTheme.typography.labelSmall, color = DeckBAmber)
            RotaryKnob(
                label = "HI",
                value = state.deckB.eq.high,
                onValueChange = { viewModel.setEqHigh(DeckId.B, it) },
                accentColor = DeckBAmber,
                knobSize = 44.dp,
                testTag = "eq_hi_b",
            )
            RotaryKnob(
                label = "MID",
                value = state.deckB.eq.mid,
                onValueChange = { viewModel.setEqMid(DeckId.B, it) },
                accentColor = DeckBAmber,
                knobSize = 44.dp,
                testTag = "eq_mid_b",
            )
            RotaryKnob(
                label = "LOW",
                value = state.deckB.eq.low,
                onValueChange = { viewModel.setEqLow(DeckId.B, it) },
                accentColor = DeckBAmber,
                knobSize = 44.dp,
                testTag = "eq_low_b",
            )
        }
    }
}

@Composable
private fun FxRackPanel(
    state: ConsoleUiState,
    viewModel: DjViewModel,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ConsoleSurface)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(14.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DeckFxColumn(
            deck = state.deckA,
            accentColor = DeckACyan,
            onFilter = { viewModel.setFilter(DeckId.A, it) },
            onToggleEcho = { viewModel.toggleEcho(DeckId.A) },
            onEchoWet = { viewModel.setEchoWet(DeckId.A, it) },
            onEchoBeats = { viewModel.setEchoBeats(DeckId.A, it) },
            onToggleReverb = { viewModel.toggleReverb(DeckId.A) },
            onReverbWet = { viewModel.setReverbWet(DeckId.A, it) },
            onToggleFlanger = { viewModel.toggleFlanger(DeckId.A) },
            onFlangerWet = { viewModel.setFlangerWet(DeckId.A, it) },
            modifier = Modifier.weight(1f),
        )
        Box(modifier = Modifier.width(1.dp).height(190.dp).background(ConsoleBorder))
        DeckFxColumn(
            deck = state.deckB,
            accentColor = DeckBAmber,
            onFilter = { viewModel.setFilter(DeckId.B, it) },
            onToggleEcho = { viewModel.toggleEcho(DeckId.B) },
            onEchoWet = { viewModel.setEchoWet(DeckId.B, it) },
            onEchoBeats = { viewModel.setEchoBeats(DeckId.B, it) },
            onToggleReverb = { viewModel.toggleReverb(DeckId.B) },
            onReverbWet = { viewModel.setReverbWet(DeckId.B, it) },
            onToggleFlanger = { viewModel.toggleFlanger(DeckId.B) },
            onFlangerWet = { viewModel.setFlangerWet(DeckId.B, it) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DeckFxColumn(
    deck: DeckUiState,
    accentColor: Color,
    onFilter: (Float) -> Unit,
    onToggleEcho: () -> Unit,
    onEchoWet: (Float) -> Unit,
    onEchoBeats: (Float) -> Unit,
    onToggleReverb: () -> Unit,
    onReverbWet: (Float) -> Unit,
    onToggleFlanger: () -> Unit,
    onFlangerWet: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier,
    ) {
        Text("DECK ${deck.deckId.label} FX", style = MaterialTheme.typography.labelSmall, color = accentColor)
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            RotaryKnob(
                label = "FILTER",
                value = deck.fx.filter,
                onValueChange = onFilter,
                accentColor = accentColor,
                knobSize = 44.dp,
                valueText = when {
                    deck.fx.filter < -0.05f -> "LPF"
                    deck.fx.filter > 0.05f -> "HPF"
                    else -> "OFF"
                },
                testTag = "fx_filter_${deck.deckId.label}",
            )
            RotaryKnob(
                label = "ECHO",
                value = deck.fx.echoWet,
                onValueChange = onEchoWet,
                accentColor = FxViolet,
                minValue = 0f,
                maxValue = 1f,
                defaultValue = 0.45f,
                bipolar = false,
                knobSize = 44.dp,
                valueText = "${(deck.fx.echoWet * 100).toInt()}%",
                testTag = "fx_echo_wet_${deck.deckId.label}",
            )
        }
        Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
            RotaryKnob(
                label = "REVERB",
                value = deck.fx.reverbWet,
                onValueChange = onReverbWet,
                accentColor = FxViolet,
                minValue = 0f,
                maxValue = 1f,
                defaultValue = 0.4f,
                bipolar = false,
                knobSize = 44.dp,
                testTag = "fx_reverb_wet_${deck.deckId.label}",
            )
            RotaryKnob(
                label = "FLANGE",
                value = deck.fx.flangerWet,
                onValueChange = onFlangerWet,
                accentColor = FxViolet,
                minValue = 0f,
                maxValue = 1f,
                defaultValue = 0.5f,
                bipolar = false,
                knobSize = 44.dp,
                testTag = "fx_flanger_wet_${deck.deckId.label}",
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            ConsolePad(
                label = "ECHO",
                subLabel = "${deck.fx.echoBeats}B",
                active = deck.fx.echoEnabled,
                accentColor = FxViolet,
                onClick = onToggleEcho,
                onLongClick = {
                    val next = when (deck.fx.echoBeats) {
                        0.25f -> 0.5f
                        0.5f -> 1f
                        else -> 0.25f
                    }
                    onEchoBeats(next)
                },
                modifier = Modifier.weight(1f),
                testTag = "fx_echo_btn_${deck.deckId.label}",
            )
            ConsolePad(
                label = "REV",
                active = deck.fx.reverbEnabled,
                accentColor = FxViolet,
                onClick = onToggleReverb,
                modifier = Modifier.weight(1f),
                testTag = "fx_rev_btn_${deck.deckId.label}",
            )
            ConsolePad(
                label = "FLG",
                active = deck.fx.flangerEnabled,
                accentColor = FxViolet,
                onClick = onToggleFlanger,
                modifier = Modifier.weight(1f),
                testTag = "fx_flg_btn_${deck.deckId.label}",
            )
        }
    }
}

@Composable
private fun LoopsAndCuesRackPanel(
    state: ConsoleUiState,
    viewModel: DjViewModel,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ConsoleSurface)
            .border(1.dp, ConsoleBorder, RoundedCornerShape(14.dp))
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        DeckLoopsColumn(
            deck = state.deckA,
            accentColor = DeckACyan,
            onBeatLoop = { viewModel.toggleBeatLoop(DeckId.A, it) },
            onHalve = { viewModel.halveLoop(DeckId.A) },
            onDouble = { viewModel.doubleLoop(DeckId.A) },
            onExit = { viewModel.exitLoop(DeckId.A) },
            onHotCue = { viewModel.triggerHotCue(DeckId.A, it) },
            onClearHotCue = { viewModel.clearHotCue(DeckId.A, it) },
            modifier = Modifier.weight(1f),
        )
        Box(modifier = Modifier.width(1.dp).height(190.dp).background(ConsoleBorder))
        DeckLoopsColumn(
            deck = state.deckB,
            accentColor = DeckBAmber,
            onBeatLoop = { viewModel.toggleBeatLoop(DeckId.B, it) },
            onHalve = { viewModel.halveLoop(DeckId.B) },
            onDouble = { viewModel.doubleLoop(DeckId.B) },
            onExit = { viewModel.exitLoop(DeckId.B) },
            onHotCue = { viewModel.triggerHotCue(DeckId.B, it) },
            onClearHotCue = { viewModel.clearHotCue(DeckId.B, it) },
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun DeckLoopsColumn(
    deck: DeckUiState,
    accentColor: Color,
    onBeatLoop: (Float) -> Unit,
    onHalve: () -> Unit,
    onDouble: () -> Unit,
    onExit: () -> Unit,
    onHotCue: (Int) -> Unit,
    onClearHotCue: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = modifier,
    ) {
        Text("DECK ${deck.deckId.label} LOOPS", style = MaterialTheme.typography.labelSmall, color = accentColor)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(0.5f to "1/2", 1f to "1", 2f to "2").forEach { (beats, label) ->
                ConsolePad(
                    label = label,
                    active = deck.loop.active && deck.loop.beats == beats,
                    accentColor = LoopTeal,
                    onClick = { onBeatLoop(beats) },
                    modifier = Modifier.weight(1f),
                    testTag = "loop_${label}_${deck.deckId.label}",
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(4f to "4", 8f to "8").forEach { (beats, label) ->
                ConsolePad(
                    label = label,
                    active = deck.loop.active && deck.loop.beats == beats,
                    accentColor = LoopTeal,
                    onClick = { onBeatLoop(beats) },
                    modifier = Modifier.weight(1f),
                    testTag = "loop_${label}_${deck.deckId.label}",
                )
            }
            ConsolePad(
                label = "EXIT",
                active = deck.loop.active,
                accentColor = CueCrimson,
                onClick = onExit,
                modifier = Modifier.weight(1f),
                testTag = "loop_exit_${deck.deckId.label}",
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            ConsolePad(
                label = "½×",
                active = false,
                accentColor = LoopTeal,
                onClick = onHalve,
                modifier = Modifier.weight(1f),
                testTag = "loop_half_${deck.deckId.label}",
            )
            ConsolePad(
                label = "2×",
                active = false,
                accentColor = LoopTeal,
                onClick = onDouble,
                modifier = Modifier.weight(1f),
                testTag = "loop_double_${deck.deckId.label}",
            )
        }
        Text("HOT CUES (HOLD TO CLR)", style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp), color = TextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
            for (i in 0 until 4) {
                val hasCue = deck.hotCues.getOrNull(i) != null
                ConsolePad(
                    label = "C${i + 1}",
                    active = hasCue,
                    accentColor = HotCueColors[i],
                    onClick = { onHotCue(i) },
                    onLongClick = { onClearHotCue(i) },
                    modifier = Modifier.weight(1f),
                    testTag = "hotcue_${i + 1}_${deck.deckId.label}",
                )
            }
        }
    }
}

private fun formatRemaining(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    val tenths = (ms % 1000L) / 100L
    return String.format("%02d:%02d.%d", min, sec, tenths)
}
