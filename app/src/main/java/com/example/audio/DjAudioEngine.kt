package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.Process
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Low-latency real-time dual-deck PCM DSP mixing engine backed by Android AudioTrack.
 * Runs on a dedicated URGENT_AUDIO thread with zero allocations in the render loop.
 */
class DjAudioEngine {

    companion object {
        const val SAMPLE_RATE = 44100
        const val BUFFER_FRAMES = 512
    }

    class DeckRuntime(val id: DeckId) {
        val loadedAudio = AtomicReference<LoadedAudio?>(null)

        @Volatile var isPlaying: Boolean = false
        @Volatile var volume: Float = 0.85f
        @Volatile var eqLow: Float = 0f
        @Volatile var eqMid: Float = 0f
        @Volatile var eqHigh: Float = 0f
        @Volatile var filter: Float = 0f
        @Volatile var echoEnabled: Boolean = false
        @Volatile var echoWet: Float = 0.45f
        @Volatile var echoBeats: Float = 0.5f
        @Volatile var reverbEnabled: Boolean = false
        @Volatile var reverbWet: Float = 0.4f
        @Volatile var flangerEnabled: Boolean = false
        @Volatile var flangerWet: Float = 0.5f
        @Volatile var pitchPercent: Float = 0f
        @Volatile var keyLock: Boolean = true
        @Volatile var keyShiftSemitones: Int = 0
        @Volatile var loopActive: Boolean = false
        @Volatile var loopStartFrame: Long = 0L
        @Volatile var loopEndFrame: Long = 0L
        @Volatile var scratchActive: Boolean = false
        @Volatile var scratchVelocity: Double = 0.0
        @Volatile var pitchBendDelta: Float = 0f // Temporary jog wheel nudge

        // Audio-thread owned cursor
        @Volatile var positionFrames: Double = 0.0
        @Volatile var vuLevel: Float = 0f
        @Volatile var platterAngleDeg: Float = 0f

        private var fadeGain = 0f
        private val eq = StereoEq3Band(SAMPLE_RATE.toFloat())
        private val djFilter = StereoDjFilter(SAMPLE_RATE.toFloat())
        private val echo = StereoEcho(SAMPLE_RATE.toFloat())
        private val reverb = StereoReverb(SAMPLE_RATE.toFloat())
        private val flanger = StereoFlanger(SAMPLE_RATE.toFloat())
        private val pitchShifter = StereoPitchShifter(SAMPLE_RATE.toFloat())

        fun resetDsp() {
            eq.reset()
            djFilter.reset()
            echo.reset()
            reverb.reset()
            flanger.reset()
            pitchShifter.reset()
            fadeGain = 0f
            vuLevel = 0f
        }

        fun seekTo(frame: Long) {
            val audio = loadedAudio.get() ?: return
            positionFrames = frame.toDouble().coerceIn(0.0, (audio.totalFrames - 1).coerceAtLeast(0).toDouble())
        }

        fun renderBlock(outL: FloatArray, outR: FloatArray) {
            val audio = loadedAudio.get()
            if (audio == null || audio.pcm.size < 4) {
                outL.fill(0f)
                outR.fill(0f)
                vuLevel *= 0.85f
                return
            }

            val pcm = audio.pcm
            val totalFrames = audio.totalFrames.toInt()
            val bpm = audio.track.bpm * (1f + pitchPercent / 100f)

            eq.update(eqLow, eqMid, eqHigh)

            val speedRatio = if (scratchActive) {
                val v = scratchVelocity
                scratchVelocity *= 0.82 // Natural friction decay if user pauses finger
                v
            } else {
                ((1f + pitchPercent / 100f) + pitchBendDelta).coerceIn(0.4f, 1.8f).toDouble()
            }

            // Compensation pitch factor for Key Lock & manual semitone key shift
            val keyShiftFactor = 2.0.pow(keyShiftSemitones / 12.0).toFloat()
            val effectivePitchRatio = if (scratchActive) {
                1f // Keep classic vinyl pitch sweep when scratching!
            } else if (keyLock) {
                (keyShiftFactor / speedRatio.toFloat().coerceAtLeast(0.4f)).coerceIn(0.5f, 2.0f)
            } else {
                keyShiftFactor
            }

            val playing = isPlaying || scratchActive
            val targetFade = if (playing) 1f else 0f
            val loopOn = loopActive && loopEndFrame > loopStartFrame + 1024L && loopEndFrame <= totalFrames
            val lStart = loopStartFrame.toDouble()
            val lEnd = loopEndFrame.toDouble()
            val lLen = (lEnd - lStart).coerceAtLeast(1024.0)

            var pos = positionFrames
            var peak = 0f

            for (i in 0 until BUFFER_FRAMES) {
                fadeGain += (targetFade - fadeGain) * 0.018f
                var dryL = 0f
                var dryR = 0f

                if (fadeGain > 0.0005f || echoEnabled || reverbEnabled) {
                    if (fadeGain > 0.0005f) {
                        // Cubic/linear interpolation reading interleaved stereo ShortArray
                        var readPos = pos
                        if (readPos < 0.0) readPos = 0.0
                        if (readPos >= totalFrames - 2) readPos = (totalFrames - 2).toDouble()
                        val i0 = readPos.toInt()
                        val i1 = (i0 + 1).coerceAtMost(totalFrames - 1)
                        val frac = (readPos - i0).toFloat()

                        val s0L = pcm[i0 * 2].toFloat() * (1f / 32768f)
                        val s0R = pcm[i0 * 2 + 1].toFloat() * (1f / 32768f)
                        val s1L = pcm[i1 * 2].toFloat() * (1f / 32768f)
                        val s1R = pcm[i1 * 2 + 1].toFloat() * (1f / 32768f)

                        dryL = (s0L + (s1L - s0L) * frac) * fadeGain
                        dryR = (s0R + (s1R - s0R) * frac) * fadeGain

                        pos += speedRatio * (audio.sampleRate.toDouble() / SAMPLE_RATE.toDouble())

                        if (loopOn && !scratchActive) {
                            while (pos >= lEnd) pos -= lLen
                            while (pos < lStart) pos += lLen
                        } else if (pos >= totalFrames - 2) {
                            if (isPlaying && !scratchActive) {
                                pos = 0.0 // Continuous seamless end wrap
                            } else {
                                pos = (totalFrames - 2).toDouble()
                            }
                        } else if (pos < 0.0) {
                            pos = 0.0
                        }
                    }

                    // Key Lock / Musical Key Shift
                    pitchShifter.process(dryL, dryR, effectivePitchRatio)
                    val pL = pitchShifter.outL
                    val pR = pitchShifter.outR

                    // 3-band EQ (Low / Mid / High)
                    eq.process(pL, pR)

                    // Bipolar resonant DJ filter
                    djFilter.process(eq.outL, eq.outR, filter)

                    // Flanger
                    flanger.process(djFilter.outL, djFilter.outR, flangerEnabled, flangerWet)

                    // Echo (beat-synced)
                    echo.process(flanger.outL, flanger.outR, echoEnabled, echoWet, bpm, echoBeats)

                    // Stereo Algorithmic Reverb
                    reverb.process(echo.outL, echo.outR, reverbEnabled, reverbWet)

                    val fL = reverb.outL * volume
                    val fR = reverb.outR * volume
                    outL[i] = fL
                    outR[i] = fR
                    val absMax = max(abs(fL), abs(fR))
                    if (absMax > peak) peak = absMax
                } else {
                    outL[i] = 0f
                    outR[i] = 0f
                }
            }

            val deltaFrames = pos - positionFrames
            positionFrames = pos
            if (playing) {
                // Spin platter at authentic 33.3 RPM (~200 deg/sec) relative to playback speed
                val degDelta = (deltaFrames / SAMPLE_RATE.toDouble()) * 200.0
                platterAngleDeg = ((platterAngleDeg + degDelta.toFloat()) % 360f + 360f) % 360f
            }
            vuLevel = max(peak, vuLevel * 0.86f).coerceIn(0f, 1.2f)
        }
    }

    val deckA = DeckRuntime(DeckId.A)
    val deckB = DeckRuntime(DeckId.B)

    @Volatile var crossfader: Float = 0f // -1 (A) .. 0 (center) .. +1 (B)
    @Volatile var crossfaderCurve: CrossfaderCurve = CrossfaderCurve.SMOOTH
    @Volatile var masterGain: Float = 0.88f

    @Volatile var masterVuLeft: Float = 0f
    @Volatile var masterVuRight: Float = 0f
    @Volatile var masterPeakClip: Boolean = false
    @Volatile var estimatedLatencyMs: Float = (BUFFER_FRAMES * 1000f) / SAMPLE_RATE
    @Volatile var errorMessage: String? = null

    private val running = AtomicBoolean(false)
    private var audioThread: Thread? = null
    private var audioTrack: AudioTrack? = null

    fun start() {
        if (running.getAndSet(true)) return
        errorMessage = null
        audioThread = Thread(::runAudioLoop, "PulseDeck-AudioEngine").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun retry() {
        release()
        start()
    }

    fun release() {
        running.set(false)
        audioThread?.join(500)
        audioThread = null
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
    }

    private fun buildAudioTrackWithFallback(): AudioTrack? {
        val minBufBytes = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(BUFFER_FRAMES * 4)

        val candidates = listOf(
            // Preferred: Low-latency AudioTrack
            Triple(max(minBufBytes, BUFFER_FRAMES * 4 * 2), true, AudioAttributes.USAGE_MEDIA),
            // Fallback 1: Standard latency larger buffer (much safer on emulators & older devices)
            Triple(max(minBufBytes * 2, BUFFER_FRAMES * 4 * 4), false, AudioAttributes.USAGE_MEDIA),
        )

        for ((bufBytes, lowLatency, usage) in candidates) {
            val candidate = runCatching {
                val builder = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(usage)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(bufBytes)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && lowLatency) {
                    builder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
                }
                builder.build()
            }.getOrNull()

            if (candidate != null && candidate.state == AudioTrack.STATE_INITIALIZED) {
                estimatedLatencyMs = (bufBytes / 4f) * 1000f / SAMPLE_RATE
                return candidate
            } else {
                runCatching { candidate?.release() }
            }
        }
        return null
    }

    private fun runAudioLoop() {
        runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }

        val initialTrack = buildAudioTrackWithFallback()
        if (initialTrack == null) {
            errorMessage = "Audio output could not initialize on this device."
            running.set(false)
            return
        }

        var track: AudioTrack = initialTrack
        audioTrack = track
        errorMessage = null
        runCatching { track.play() }

        val aL = FloatArray(BUFFER_FRAMES)
        val aR = FloatArray(BUFFER_FRAMES)
        val bL = FloatArray(BUFFER_FRAMES)
        val bR = FloatArray(BUFFER_FRAMES)
        val outShorts = ShortArray(BUFFER_FRAMES * 2)
        var consecutiveWriteErrors = 0

        while (running.get()) {
            if (track.playState != AudioTrack.PLAYSTATE_PLAYING) {
                runCatching { track.play() }
            }

            deckA.renderBlock(aL, aR)
            deckB.renderBlock(bL, bR)

            val cf = crossfader.coerceIn(-1f, 1f)
            val norm = (cf + 1f) * 0.5f // 0..1
            val gainA: Float
            val gainB: Float
            if (crossfaderCurve == CrossfaderCurve.SMOOTH) {
                gainA = cos(norm * (PI / 2.0)).toFloat() * 1.15f
                gainB = sin(norm * (PI / 2.0)).toFloat() * 1.15f
            } else {
                gainA = if (cf > 0.85f) (1f - cf) / 0.15f else 1f
                gainB = if (cf < -0.85f) (1f + cf) / 0.15f else 1f
            }

            val mGain = masterGain.coerceIn(0f, 1.3f)
            var peakL = 0f
            var peakR = 0f
            var clipped = false

            for (i in 0 until BUFFER_FRAMES) {
                var rawL = (aL[i] * gainA + bL[i] * gainB) * mGain
                var rawR = (aR[i] * gainA + bR[i] * gainB) * mGain
                if (!rawL.isFinite()) rawL = 0f
                if (!rawR.isFinite()) rawR = 0f
                if (abs(rawL) > 1.08f || abs(rawR) > 1.08f) clipped = true

                val limL = tanh(rawL.toDouble()).toFloat()
                val limR = tanh(rawR.toDouble()).toFloat()

                val al = abs(limL)
                val ar = abs(limR)
                if (al > peakL) peakL = al
                if (ar > peakR) peakR = ar

                outShorts[i * 2] = (limL * 32000f).toInt().coerceIn(-32767, 32767).toShort()
                outShorts[i * 2 + 1] = (limR * 32000f).toInt().coerceIn(-32767, 32767).toShort()
            }

            masterVuLeft = max(peakL, masterVuLeft * 0.84f).coerceIn(0f, 1f)
            masterVuRight = max(peakR, masterVuRight * 0.84f).coerceIn(0f, 1f)
            masterPeakClip = clipped

            val written = runCatching { track.write(outShorts, 0, outShorts.size) }.getOrDefault(-1)
            if (written < 0) {
                consecutiveWriteErrors++
                if (consecutiveWriteErrors >= 15) {
                    runCatching { track.release() }
                    val rebuilt = buildAudioTrackWithFallback()
                    if (rebuilt != null) {
                        track = rebuilt
                        audioTrack = rebuilt
                        runCatching { rebuilt.play() }
                        consecutiveWriteErrors = 0
                        errorMessage = null
                    } else {
                        errorMessage = "Audio stream lost. Tap Retry Audio."
                        Thread.sleep(50)
                    }
                } else {
                    Thread.sleep(10)
                }
            } else {
                consecutiveWriteErrors = 0
            }
        }
    }
}
