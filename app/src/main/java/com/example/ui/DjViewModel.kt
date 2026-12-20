package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioFileDecoder
import com.example.audio.ConsoleTab
import com.example.audio.ConsoleUiState
import com.example.audio.CrossfaderCurve
import com.example.audio.DeckId
import com.example.audio.DeckUiState
import com.example.audio.DjAudioEngine
import com.example.audio.DjTrack
import com.example.audio.LoadedAudio
import com.example.audio.LoopState
import com.example.audio.MidiControllerManager
import com.example.audio.SynthTrackGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

class DjViewModel(application: Application) : AndroidViewModel(application) {

    private val engine = DjAudioEngine()
    private val audioCache = mutableMapOf<String, LoadedAudio>()

    private val _uiState = MutableStateFlow(
        ConsoleUiState(
            library = SynthTrackGenerator.builtInCatalog(),
            audioLatencyMs = engine.estimatedLatencyMs,
        )
    )
    val uiState: StateFlow<ConsoleUiState> = _uiState.asStateFlow()

    private val midiManager = MidiControllerManager(
        context = application,
        onDevicesChanged = { devices ->
            _uiState.update { it.copy(midiDevices = devices) }
        },
        onCrossfader = { setCrossfader(it) },
        onVolume = { deck, v -> setVolume(deck, v) },
        onEqLow = { deck, v -> setEqLow(deck, v) },
        onEqMid = { deck, v -> setEqMid(deck, v) },
        onEqHigh = { deck, v -> setEqHigh(deck, v) },
        onTogglePlay = { deck -> togglePlay(deck) },
        onSync = { deck -> syncDeck(deck) },
    )

    init {
        engine.start()
        midiManager.start()

        val initialCatalog = SynthTrackGenerator.builtInCatalog()
        loadTrack(DeckId.A, initialCatalog[0], isInitialAutoLoad = true)
        loadTrack(DeckId.B, initialCatalog[1], isInitialAutoLoad = true)

        // Smooth telemetry loop for waveforms, spinning platters, and VU LED meters
        viewModelScope.launch {
            while (isActive) {
                delay(28L)
                _uiState.update { state ->
                    state.copy(
                        deckA = state.deckA.copy(
                            positionFrames = engine.deckA.positionFrames.toLong(),
                            vuLevel = engine.deckA.vuLevel,
                            platterAngleDeg = engine.deckA.platterAngleDeg,
                        ),
                        deckB = state.deckB.copy(
                            positionFrames = engine.deckB.positionFrames.toLong(),
                            vuLevel = engine.deckB.vuLevel,
                            platterAngleDeg = engine.deckB.platterAngleDeg,
                        ),
                        masterVuLeft = engine.masterVuLeft,
                        masterVuRight = engine.masterVuRight,
                        masterPeakClip = engine.masterPeakClip,
                        audioLatencyMs = engine.estimatedLatencyMs,
                        engineError = engine.errorMessage,
                    )
                }
            }
        }
    }

    private fun runtimeFor(id: DeckId): DjAudioEngine.DeckRuntime =
        if (id == DeckId.A) engine.deckA else engine.deckB

    private fun updateDeck(id: DeckId, transform: (DeckUiState) -> DeckUiState) {
        _uiState.update { state ->
            if (id == DeckId.A) state.copy(deckA = transform(state.deckA))
            else state.copy(deckB = transform(state.deckB))
        }
    }

    private fun deckState(id: DeckId): DeckUiState =
        if (id == DeckId.A) _uiState.value.deckA else _uiState.value.deckB

    fun retryAudioEngine() {
        engine.retry()
        _uiState.update { it.copy(engineError = null) }
    }

    fun loadTrack(deckId: DeckId, track: DjTrack, isInitialAutoLoad: Boolean = false) {
        updateDeck(deckId) { it.copy(isLoading = true, track = track) }
        viewModelScope.launch(Dispatchers.Default) {
            val cached = synchronized(audioCache) { audioCache[track.id] }
            val loaded = runCatching {
                cached ?: when {
                    track.synthPreset != null -> SynthTrackGenerator.generate(track).also {
                        synchronized(audioCache) { audioCache[track.id] = it }
                    }
                    track.uriString != null -> {
                        val uri = Uri.parse(track.uriString)
                        AudioFileDecoder.decodeUri(getApplication(), uri).getOrNull()?.also {
                            synchronized(audioCache) { audioCache[track.id] = it }
                        }
                    }
                    else -> null
                }
            }.getOrNull()

            if (loaded != null) {
                val rt = runtimeFor(deckId)
                val keepPlaying = isInitialAutoLoad && rt.isPlaying
                if (!keepPlaying) {
                    rt.isPlaying = false
                }
                rt.loopActive = false
                rt.loadedAudio.set(loaded)
                rt.positionFrames = loaded.beatOffsetFrame.toDouble()
                rt.pitchPercent = 0f
                rt.keyShiftSemitones = 0
                rt.resetDsp()

                updateDeck(deckId) {
                    it.copy(
                        track = loaded.track,
                        waveform = loaded.waveform,
                        totalFrames = loaded.totalFrames,
                        sampleRate = loaded.sampleRate,
                        beatOffsetFrame = loaded.beatOffsetFrame,
                        isPlaying = keepPlaying,
                        isLoading = false,
                        positionFrames = loaded.beatOffsetFrame,
                        cueFrame = loaded.beatOffsetFrame,
                        hotCues = listOf(null, null, null, null),
                        loop = LoopState(),
                        pitchPercent = 0f,
                        keyShiftSemitones = 0,
                        syncActive = false,
                        platterAngleDeg = 0f,
                    )
                }
            } else {
                updateDeck(deckId) { it.copy(isLoading = false) }
            }
        }
    }

    fun importLocalAudio(uri: Uri) {
        val targetDeck = _uiState.value.libraryTargetDeck
        _uiState.update { it.copy(isImportingAudio = true, importStatusMessage = "Decoding & analyzing BPM…") }
        viewModelScope.launch(Dispatchers.IO) {
            val result = AudioFileDecoder.decodeUri(getApplication(), uri)
            result.onSuccess { loaded ->
                synchronized(audioCache) { audioCache[loaded.track.id] = loaded }
                val rt = runtimeFor(targetDeck)
                rt.isPlaying = false
                rt.loopActive = false
                rt.loadedAudio.set(loaded)
                rt.positionFrames = loaded.beatOffsetFrame.toDouble()
                rt.pitchPercent = 0f
                rt.keyShiftSemitones = 0
                rt.resetDsp()

                _uiState.update { state ->
                    val updatedLib = listOf(loaded.track) + state.library.filterNot { it.id == loaded.track.id }
                    val updatedDeck = deckState(targetDeck).copy(
                        track = loaded.track,
                        waveform = loaded.waveform,
                        totalFrames = loaded.totalFrames,
                        sampleRate = loaded.sampleRate,
                        beatOffsetFrame = loaded.beatOffsetFrame,
                        isPlaying = false,
                        isLoading = false,
                        positionFrames = loaded.beatOffsetFrame,
                        cueFrame = loaded.beatOffsetFrame,
                        hotCues = listOf(null, null, null, null),
                        loop = LoopState(),
                        pitchPercent = 0f,
                        keyShiftSemitones = 0,
                        syncActive = false,
                        platterAngleDeg = 0f,
                    )
                    state.copy(
                        library = updatedLib,
                        deckA = if (targetDeck == DeckId.A) updatedDeck else state.deckA,
                        deckB = if (targetDeck == DeckId.B) updatedDeck else state.deckB,
                        isImportingAudio = false,
                        importStatusMessage = "Loaded ${loaded.track.title} (${loaded.track.bpm} BPM) → Deck ${targetDeck.label}",
                        showLibrarySheet = false,
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isImportingAudio = false,
                        importStatusMessage = "Could not decode file: ${err.message ?: "Unsupported format"}",
                    )
                }
            }
        }
    }

    fun togglePlay(deckId: DeckId) {
        val rt = runtimeFor(deckId)
        val next = !rt.isPlaying
        rt.isPlaying = next
        updateDeck(deckId) { it.copy(isPlaying = next) }
    }

    fun cue(deckId: DeckId) {
        val rt = runtimeFor(deckId)
        val ds = deckState(deckId)
        if (rt.isPlaying) {
            // Classic DJ CUE behavior: stop and snap back to cue point
            rt.isPlaying = false
            rt.seekTo(ds.cueFrame)
            updateDeck(deckId) { it.copy(isPlaying = false, positionFrames = ds.cueFrame) }
        } else {
            val pos = rt.positionFrames.toLong()
            val dist = kotlin.math.abs(pos - ds.cueFrame)
            if (dist < ds.sampleRate / 10) {
                // Already at cue point -> jump back to track beat start if not at start
                val start = ds.beatOffsetFrame
                rt.seekTo(start)
                updateDeck(deckId) { it.copy(cueFrame = start, positionFrames = start) }
            } else {
                // Set new cue point at current position
                updateDeck(deckId) { it.copy(cueFrame = pos) }
            }
        }
    }

    fun triggerHotCue(deckId: DeckId, slot: Int) {
        val ds = deckState(deckId)
        val existing = ds.hotCues.getOrNull(slot)
        val rt = runtimeFor(deckId)
        if (existing != null) {
            rt.seekTo(existing)
            updateDeck(deckId) { it.copy(positionFrames = existing) }
        } else {
            val pos = rt.positionFrames.toLong()
            val updated = ds.hotCues.toMutableList().apply { this[slot] = pos }
            updateDeck(deckId) { it.copy(hotCues = updated) }
        }
    }

    fun clearHotCue(deckId: DeckId, slot: Int) {
        val ds = deckState(deckId)
        val updated = ds.hotCues.toMutableList().apply { this[slot] = null }
        updateDeck(deckId) { it.copy(hotCues = updated) }
    }

    fun seekToFrame(deckId: DeckId, frame: Long) {
        val rt = runtimeFor(deckId)
        rt.seekTo(frame)
        updateDeck(deckId) { it.copy(positionFrames = rt.positionFrames.toLong()) }
    }

    fun seekToFraction(deckId: DeckId, fraction: Float) {
        val total = deckState(deckId).totalFrames
        if (total <= 0L) return
        val target = (fraction.coerceIn(0f, 1f) * total).toLong()
        seekToFrame(deckId, target)
    }

    fun setScratching(deckId: DeckId, active: Boolean, velocity: Double) {
        val rt = runtimeFor(deckId)
        rt.scratchActive = active
        rt.scratchVelocity = velocity
        updateDeck(deckId) { it.copy(scratchActive = active) }
    }

    fun setVolume(deckId: DeckId, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        runtimeFor(deckId).volume = clamped
        updateDeck(deckId) { it.copy(volume = clamped) }
    }

    fun setEqLow(deckId: DeckId, value: Float) {
        val v = value.coerceIn(-1f, 1f)
        runtimeFor(deckId).eqLow = v
        updateDeck(deckId) { it.copy(eq = it.eq.copy(low = v)) }
    }

    fun setEqMid(deckId: DeckId, value: Float) {
        val v = value.coerceIn(-1f, 1f)
        runtimeFor(deckId).eqMid = v
        updateDeck(deckId) { it.copy(eq = it.eq.copy(mid = v)) }
    }

    fun setEqHigh(deckId: DeckId, value: Float) {
        val v = value.coerceIn(-1f, 1f)
        runtimeFor(deckId).eqHigh = v
        updateDeck(deckId) { it.copy(eq = it.eq.copy(high = v)) }
    }

    fun setFilter(deckId: DeckId, value: Float) {
        val v = value.coerceIn(-1f, 1f)
        runtimeFor(deckId).filter = v
        updateDeck(deckId) { it.copy(fx = it.fx.copy(filter = v)) }
    }

    fun toggleEcho(deckId: DeckId) {
        val rt = runtimeFor(deckId)
        val next = !rt.echoEnabled
        rt.echoEnabled = next
        updateDeck(deckId) { it.copy(fx = it.fx.copy(echoEnabled = next)) }
    }

    fun setEchoWet(deckId: DeckId, wet: Float) {
        val v = wet.coerceIn(0f, 1f)
        runtimeFor(deckId).echoWet = v
        updateDeck(deckId) { it.copy(fx = it.fx.copy(echoWet = v)) }
    }

    fun setEchoBeats(deckId: DeckId, beats: Float) {
        runtimeFor(deckId).echoBeats = beats
        updateDeck(deckId) { it.copy(fx = it.fx.copy(echoBeats = beats)) }
    }

    fun toggleReverb(deckId: DeckId) {
        val rt = runtimeFor(deckId)
        val next = !rt.reverbEnabled
        rt.reverbEnabled = next
        updateDeck(deckId) { it.copy(fx = it.fx.copy(reverbEnabled = next)) }
    }

    fun setReverbWet(deckId: DeckId, wet: Float) {
        val v = wet.coerceIn(0f, 1f)
        runtimeFor(deckId).reverbWet = v
        updateDeck(deckId) { it.copy(fx = it.fx.copy(reverbWet = v)) }
    }

    fun toggleFlanger(deckId: DeckId) {
        val rt = runtimeFor(deckId)
        val next = !rt.flangerEnabled
        rt.flangerEnabled = next
        updateDeck(deckId) { it.copy(fx = it.fx.copy(flangerEnabled = next)) }
    }

    fun setFlangerWet(deckId: DeckId, wet: Float) {
        val v = wet.coerceIn(0f, 1f)
        runtimeFor(deckId).flangerWet = v
        updateDeck(deckId) { it.copy(fx = it.fx.copy(flangerWet = v)) }
    }

    fun toggleBeatLoop(deckId: DeckId, beats: Float) {
        val ds = deckState(deckId)
        val rt = runtimeFor(deckId)
        if (ds.loop.active && ds.loop.beats == beats) {
            exitLoop(deckId)
            return
        }
        val bpm = (ds.track?.bpm ?: 120f).coerceAtLeast(60f)
        val framesPerBeat = (ds.sampleRate * 60.0) / bpm
        val curPos = rt.positionFrames
        val beatOffset = ds.beatOffsetFrame.toDouble()
        // Snap loop start cleanly to nearest beat
        val beatIndex = ((curPos - beatOffset) / framesPerBeat).toLong().coerceAtLeast(0L)
        val start = (beatOffset + beatIndex * framesPerBeat).toLong().coerceAtLeast(0L)
        val len = (framesPerBeat * beats).roundToLong().coerceAtLeast(1024L)
        val end = (start + len).coerceAtMost(ds.totalFrames)

        if (end > start + 1024L) {
            rt.loopStartFrame = start
            rt.loopEndFrame = end
            rt.loopActive = true
            updateDeck(deckId) {
                it.copy(loop = LoopState(active = true, startFrame = start, endFrame = end, beats = beats))
            }
        }
    }

    fun exitLoop(deckId: DeckId) {
        val rt = runtimeFor(deckId)
        rt.loopActive = false
        updateDeck(deckId) { it.copy(loop = it.loop.copy(active = false)) }
    }

    fun halveLoop(deckId: DeckId) {
        val ds = deckState(deckId)
        if (!ds.loop.active) return
        val nextBeats = (ds.loop.beats * 0.5f).coerceAtLeast(0.25f)
        val len = ((ds.loop.endFrame - ds.loop.startFrame) / 2L).coerceAtLeast(1024L)
        val end = ds.loop.startFrame + len
        runtimeFor(deckId).loopEndFrame = end
        updateDeck(deckId) { it.copy(loop = it.loop.copy(endFrame = end, beats = nextBeats)) }
    }

    fun doubleLoop(deckId: DeckId) {
        val ds = deckState(deckId)
        if (!ds.loop.active) return
        val nextBeats = (ds.loop.beats * 2f).coerceAtMost(16f)
        val len = (ds.loop.endFrame - ds.loop.startFrame) * 2L
        val end = (ds.loop.startFrame + len).coerceAtMost(ds.totalFrames)
        runtimeFor(deckId).loopEndFrame = end
        updateDeck(deckId) { it.copy(loop = it.loop.copy(endFrame = end, beats = nextBeats)) }
    }

    fun setPitchPercent(deckId: DeckId, percent: Float) {
        val range = deckState(deckId).pitchRange
        val clamped = percent.coerceIn(-range, range)
        runtimeFor(deckId).pitchPercent = clamped
        updateDeck(deckId) { it.copy(pitchPercent = clamped, syncActive = false) }
    }

    fun toggleKeyLock(deckId: DeckId) {
        val rt = runtimeFor(deckId)
        val next = !rt.keyLock
        rt.keyLock = next
        updateDeck(deckId) { it.copy(keyLock = next) }
    }

    fun shiftKey(deckId: DeckId, delta: Int) {
        val current = deckState(deckId).keyShiftSemitones
        val next = (current + delta).coerceIn(-6, 6)
        runtimeFor(deckId).keyShiftSemitones = next
        updateDeck(deckId) { it.copy(keyShiftSemitones = next) }
    }

    fun setPitchRange(range: Float) {
        val r = range.coerceIn(6f, 25f)
        _uiState.update { state ->
            val pA = state.deckA.pitchPercent.coerceIn(-r, r)
            val pB = state.deckB.pitchPercent.coerceIn(-r, r)
            engine.deckA.pitchPercent = pA
            engine.deckB.pitchPercent = pB
            state.copy(
                deckA = state.deckA.copy(pitchRange = r, pitchPercent = pA),
                deckB = state.deckB.copy(pitchRange = r, pitchPercent = pB),
            )
        }
    }

    /**
     * Real beat-sync: matches target deck's tempo to master deck's effective BPM
     * and phase-aligns the playhead so both kicks land in lockstep.
     */
    fun syncDeck(targetId: DeckId) {
        val otherId = if (targetId == DeckId.A) DeckId.B else DeckId.A
        val target = deckState(targetId)
        val other = deckState(otherId)
        val targetBpm = target.track?.bpm ?: return
        val otherEffBpm = other.effectiveBpm
        if (targetBpm <= 0f || otherEffBpm <= 0f) return

        val desiredPitch = ((otherEffBpm / targetBpm) - 1f) * 100f
        val range = if (kotlin.math.abs(desiredPitch) > target.pitchRange) 25f else target.pitchRange
        val clampedPitch = desiredPitch.coerceIn(-range, range)

        val rtTarget = runtimeFor(targetId)
        val rtOther = runtimeFor(otherId)
        rtTarget.pitchPercent = clampedPitch

        // Align beat phase if the other deck is playing
        if (rtOther.isPlaying && target.totalFrames > 0L && other.sampleRate > 0) {
            val otherFramesPerBeat = (other.sampleRate * 60.0) / (other.track?.bpm ?: 120f)
            val otherBeatPos = ((rtOther.positionFrames - other.beatOffsetFrame) / otherFramesPerBeat)
            val otherPhase = ((otherBeatPos % 1.0) + 1.0) % 1.0

            val targetFramesPerBeat = (target.sampleRate * 60.0) / targetBpm
            val targetBeatPos = ((rtTarget.positionFrames - target.beatOffsetFrame) / targetFramesPerBeat)
            val curBeatFloor = kotlin.math.floor(targetBeatPos)
            val alignedFrame = (target.beatOffsetFrame + (curBeatFloor + otherPhase) * targetFramesPerBeat)
                .toLong().coerceIn(0L, target.totalFrames - 1)
            rtTarget.seekTo(alignedFrame)
        }

        updateDeck(targetId) {
            it.copy(
                pitchPercent = clampedPitch,
                pitchRange = range,
                syncActive = true,
                positionFrames = rtTarget.positionFrames.toLong(),
            )
        }
    }

    fun setCrossfader(value: Float) {
        val v = value.coerceIn(-1f, 1f)
        engine.crossfader = v
        _uiState.update { it.copy(crossfader = v) }
    }

    fun setCrossfaderCurve(curve: CrossfaderCurve) {
        engine.crossfaderCurve = curve
        _uiState.update { it.copy(crossfaderCurve = curve) }
    }

    fun setMasterGain(gain: Float) {
        val v = gain.coerceIn(0f, 1.2f)
        engine.masterGain = v
        _uiState.update { it.copy(masterGain = v) }
    }

    fun selectTab(tab: ConsoleTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun openLibrary(targetDeck: DeckId = DeckId.A) {
        _uiState.update { it.copy(showLibrarySheet = true, libraryTargetDeck = targetDeck, importStatusMessage = null) }
    }

    fun closeLibrary() {
        _uiState.update { it.copy(showLibrarySheet = false) }
    }

    fun openSettings() {
        _uiState.update { it.copy(showSettingsSheet = true) }
    }

    fun closeSettings() {
        _uiState.update { it.copy(showSettingsSheet = false) }
    }

    override fun onCleared() {
        super.onCleared()
        midiManager.release()
        engine.release()
    }
}
