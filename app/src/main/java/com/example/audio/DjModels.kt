package com.example.audio

enum class DeckId(val label: String) {
    A("A"),
    B("B"),
}

enum class TrackSource {
    BUILTIN_SYNTH,
    LOCAL_FILE,
}

enum class SynthPreset {
    MIDNIGHT_HOUSE,
    ACID_TECHNO,
    NEON_TRAP,
    SUNSET_BREAKS,
}

enum class CrossfaderCurve(val label: String) {
    SMOOTH("Smooth Blend"),
    SHARP_CUT("Scratch Cut"),
}

enum class ConsoleTab(val label: String) {
    MIXER("MIXER"),
    FX("FX"),
    LOOPS("LOOPS"),
}

data class DjTrack(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val bpm: Float,
    val musicalKey: String,
    val camelotKey: String,
    val durationMs: Long,
    val source: TrackSource,
    val uriString: String? = null,
    val synthPreset: SynthPreset? = null,
)

class WaveformData(
    val bassPeaks: FloatArray,
    val midPeaks: FloatArray,
    val highPeaks: FloatArray,
    val framesPerPeak: Int,
) {
    val size: Int get() = bassPeaks.size
}

class LoadedAudio(
    val track: DjTrack,
    val pcm: ShortArray, // Interleaved stereo PCM16 at sampleRate
    val sampleRate: Int,
    val waveform: WaveformData,
    val beatOffsetFrame: Long,
) {
    val totalFrames: Long get() = (pcm.size / 2).toLong()
}

data class EqState(
    val low: Float = 0f,  // -1f (kill) .. 0f (flat) .. +1f (+6dB)
    val mid: Float = 0f,
    val high: Float = 0f,
)

data class FxState(
    val filter: Float = 0f,       // -1f (LPF) .. 0f (bypass) .. +1f (HPF)
    val echoWet: Float = 0.45f,
    val echoEnabled: Boolean = false,
    val echoBeats: Float = 0.5f,  // 0.25, 0.5, 0.75, 1.0
    val reverbWet: Float = 0.4f,
    val reverbEnabled: Boolean = false,
    val flangerWet: Float = 0.5f,
    val flangerEnabled: Boolean = false,
)

data class LoopState(
    val active: Boolean = false,
    val startFrame: Long = 0L,
    val endFrame: Long = 0L,
    val beats: Float = 4f,
)

data class DeckUiState(
    val deckId: DeckId,
    val track: DjTrack? = null,
    val waveform: WaveformData? = null,
    val totalFrames: Long = 0L,
    val sampleRate: Int = 44100,
    val beatOffsetFrame: Long = 0L,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionFrames: Long = 0L,
    val cueFrame: Long = 0L,
    val hotCues: List<Long?> = listOf(null, null, null, null),
    val volume: Float = 0.85f,
    val eq: EqState = EqState(),
    val fx: FxState = FxState(),
    val loop: LoopState = LoopState(),
    val pitchPercent: Float = 0f,     // -pitchRange .. +pitchRange
    val pitchRange: Float = 12f,      // 6, 12, 25
    val keyLock: Boolean = true,
    val keyShiftSemitones: Int = 0,   // -6 .. +6
    val syncActive: Boolean = false,
    val vuLevel: Float = 0f,
    val scratchActive: Boolean = false,
    val platterAngleDeg: Float = 0f,
) {
    val effectiveBpm: Float
        get() = (track?.bpm ?: 120f) * (1f + pitchPercent / 100f)

    val progressFraction: Float
        get() = if (totalFrames > 0L) (positionFrames.toFloat() / totalFrames.toFloat()).coerceIn(0f, 1f) else 0f

    val elapsedMs: Long
        get() = if (sampleRate > 0) (positionFrames * 1000L) / sampleRate else 0L

    val remainingMs: Long
        get() = if (sampleRate > 0) ((totalFrames - positionFrames).coerceAtLeast(0L) * 1000L) / sampleRate else 0L
}

data class ConsoleUiState(
    val deckA: DeckUiState = DeckUiState(DeckId.A),
    val deckB: DeckUiState = DeckUiState(DeckId.B),
    val crossfader: Float = 0f, // -1f (Deck A) .. 0f (Center) .. +1f (Deck B)
    val crossfaderCurve: CrossfaderCurve = CrossfaderCurve.SMOOTH,
    val masterGain: Float = 0.88f,
    val masterVuLeft: Float = 0f,
    val masterVuRight: Float = 0f,
    val masterPeakClip: Boolean = false,
    val activeTab: ConsoleTab = ConsoleTab.MIXER,
    val library: List<DjTrack> = emptyList(),
    val isImportingAudio: Boolean = false,
    val importStatusMessage: String? = null,
    val showLibrarySheet: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val libraryTargetDeck: DeckId = DeckId.A,
    val midiDevices: List<String> = emptyList(),
    val audioLatencyMs: Float = 11.6f,
    val engineError: String? = null,
)
