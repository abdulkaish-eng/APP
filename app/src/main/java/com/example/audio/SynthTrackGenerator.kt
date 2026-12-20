package com.example.audio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Generates high-energy, authentic, danceable stereo PCM16 club tracks so the DJ
 * can immediately mix, scratch, EQ, loop, and sync two decks on first launch.
 */
object SynthTrackGenerator {

    const val SAMPLE_RATE = 44100

    fun builtInCatalog(): List<DjTrack> = listOf(
        DjTrack(
            id = "synth_house",
            title = "Midnight Pulse",
            artist = "Built-in • Deep House",
            genre = "HOUSE",
            bpm = 128.0f,
            musicalKey = "Am",
            camelotKey = "8A",
            durationMs = 30_000L,
            source = TrackSource.BUILTIN_SYNTH,
            synthPreset = SynthPreset.MIDNIGHT_HOUSE,
        ),
        DjTrack(
            id = "synth_techno",
            title = "Iron Bassline",
            artist = "Built-in • Peak Techno",
            genre = "TECHNO",
            bpm = 124.0f,
            musicalKey = "Em",
            camelotKey = "9A",
            durationMs = 31_000L,
            source = TrackSource.BUILTIN_SYNTH,
            synthPreset = SynthPreset.ACID_TECHNO,
        ),
        DjTrack(
            id = "synth_trap",
            title = "Neon Sub Drop",
            artist = "Built-in • Bass Trap",
            genre = "TRAP",
            bpm = 140.0f,
            musicalKey = "Fm",
            camelotKey = "4A",
            durationMs = 27_400L,
            source = TrackSource.BUILTIN_SYNTH,
            synthPreset = SynthPreset.NEON_TRAP,
        ),
        DjTrack(
            id = "synth_breaks",
            title = "Sunset Horizon",
            artist = "Built-in • Breaks",
            genre = "BREAKS",
            bpm = 118.0f,
            musicalKey = "Dm",
            camelotKey = "7A",
            durationMs = 32_500L,
            source = TrackSource.BUILTIN_SYNTH,
            synthPreset = SynthPreset.SUNSET_BREAKS,
        ),
    )

    fun generate(track: DjTrack): LoadedAudio {
        val preset = track.synthPreset ?: SynthPreset.MIDNIGHT_HOUSE
        val bars = 16
        val bpm = track.bpm
        val beatSec = 60.0 / bpm
        val durationSec = bars * 4.0 * beatSec
        val totalFrames = (durationSec * SAMPLE_RATE).toInt()
        val pcm = ShortArray(totalFrames * 2)
        val rng = Random(preset.ordinal * 1337 + 42)

        when (preset) {
            SynthPreset.MIDNIGHT_HOUSE -> renderHouse(pcm, totalFrames, bpm, rng)
            SynthPreset.ACID_TECHNO -> renderTechno(pcm, totalFrames, bpm, rng)
            SynthPreset.NEON_TRAP -> renderTrap(pcm, totalFrames, bpm, rng)
            SynthPreset.SUNSET_BREAKS -> renderBreaks(pcm, totalFrames, bpm, rng)
        }

        // Exact waveform analysis for synced visuals
        val analysis = BpmDetector.analyze(pcm, SAMPLE_RATE)
        return LoadedAudio(
            track = track.copy(durationMs = (totalFrames * 1000L) / SAMPLE_RATE),
            pcm = pcm,
            sampleRate = SAMPLE_RATE,
            waveform = analysis.waveform,
            beatOffsetFrame = 0L, // Synth grid starts frame-exact on beat 1!
        )
    }

    private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun renderHouse(pcm: ShortArray, totalFrames: Int, bpm: Float, rng: Random) {
        val beatSec = 60.0 / bpm
        val barSec = beatSec * 4.0
        val bassRoots = intArrayOf(45, 45, 41, 43) // Am, Am, F, G
        val chords = arrayOf(
            intArrayOf(57, 60, 64, 67), // Am7
            intArrayOf(57, 60, 64, 69), // Am
            intArrayOf(53, 57, 60, 64), // Fmaj7
            intArrayOf(55, 59, 62, 67), // G7
        )
        var chordLpL = 0.0
        var chordLpR = 0.0
        var bassLp = 0.0

        for (i in 0 until totalFrames) {
            val t = i.toDouble() / SAMPLE_RATE
            val barIdx = (t / barSec).toInt()
            val barPhase = t % barSec
            val beatIdx = (t / beatSec).toInt()
            val beatPhase = t % beatSec
            val eighthPhase = t % (beatSec * 0.5)
            val sixteenthIdx = (t / (beatSec * 0.25)).toInt() % 16
            val sixteenthPhase = t % (beatSec * 0.25)

            // Structure: groove (0..5), breakdown (6..7), drop (8..13), outro (14..15)
            val isBreak = barIdx in 6..7
            val isDrop = barIdx in 8..13
            val hasKick = !isBreak
            val hasClap = barIdx >= 2 && !isBreak && barIdx < 15
            val hasHats = barIdx >= 1 && !isBreak

            var outL = 0.0
            var outR = 0.0

            // Sidechain ducking from kick
            val sidechain = if (hasKick) (1.0 - exp(-beatPhase * 12.0)).coerceIn(0.25, 1.0) else 1.0

            // Punchy 4-on-the-floor kick
            if (hasKick) {
                val kickFreq = 48.0 + 145.0 * exp(-beatPhase * 34.0)
                val kickEnv = exp(-beatPhase * 7.8)
                val kick = sin(2.0 * PI * (48.0 * beatPhase + (145.0 / 34.0) * (1.0 - exp(-beatPhase * 34.0)))) * kickEnv * 0.72
                outL += kick
                outR += kick
            }

            // Crisp house offbeat open hat & sixteenth groove
            if (hasHats) {
                val isOffbeat = (t % beatSec) > (beatSec * 0.48)
                if (isOffbeat) {
                    val hatEnv = exp(-(eighthPhase) * 26.0)
                    val noise = (rng.nextDouble() * 2.0 - 1.0) * hatEnv * 0.16
                    outL += noise * 1.05
                    outR += noise * 0.85
                }
                if (isDrop && sixteenthIdx % 2 == 1) {
                    val tickEnv = exp(-sixteenthPhase * 65.0)
                    val tick = (rng.nextDouble() * 2.0 - 1.0) * tickEnv * 0.08
                    outL += tick * 0.8
                    outR += tick * 1.1
                }
            }

            // Snappy clap on 2 and 4
            if (hasClap && (beatIdx % 2 == 1) && beatPhase < 0.16) {
                val env = exp(-beatPhase * 28.0) + if (beatPhase > 0.012 && beatPhase < 0.025) 0.4 else 0.0
                val clap = (rng.nextDouble() * 2.0 - 1.0) * env * 0.24
                outL += clap
                outR += clap * 0.96
            }

            // Rolling groovy bassline
            val rootMidi = bassRoots[barIdx % bassRoots.size]
            val bassPattern = if (sixteenthIdx == 0 || sixteenthIdx == 3 || sixteenthIdx == 6 ||
                sixteenthIdx == 10 || sixteenthIdx == 14
            ) 1.0 else 0.0
            if (bassPattern > 0.0 || !isBreak) {
                val bassFreq = midiToHz(rootMidi - 12 + if (sixteenthIdx == 14) 3 else 0)
                val saw = (2.0 * ((t * bassFreq) % 1.0) - 1.0) * 0.65 + sin(2.0 * PI * bassFreq * t) * 0.7
                val bEnv = if (sixteenthIdx % 4 == 2 || sixteenthIdx % 4 == 3) exp(-sixteenthPhase * 12.0) else exp(-sixteenthPhase * 16.0)
                val rawBass = saw * bEnv * sidechain * if (isBreak) 0.15 else 0.34
                bassLp += (rawBass - bassLp) * 0.11
                outL += bassLp
                outR += bassLp
            }

            // Warm house chord stabs
            val chordNotes = chords[barIdx % chords.size]
            val stabTrigger = sixteenthIdx == 0 || sixteenthIdx == 3 || sixteenthIdx == 6 || sixteenthIdx == 11
            val stabEnv = if (isBreak) {
                0.55 + 0.35 * sin(2.0 * PI * barPhase / barSec)
            } else if (stabTrigger) {
                exp(-sixteenthPhase * 9.5) * 0.85
            } else {
                0.08
            }
            var chL = 0.0
            var chR = 0.0
            for (nIdx in chordNotes.indices) {
                val f = midiToHz(chordNotes[nIdx])
                val detune = if (nIdx % 2 == 0) 1.003 else 0.997
                val osc = sin(2.0 * PI * f * t) + 0.35 * sin(2.0 * PI * f * detune * t * 2.0)
                if (nIdx % 2 == 0) chL += osc else chR += osc
            }
            val filterOpen = if (isBreak) (0.06 + 0.25 * ((barIdx - 6) + barPhase / barSec) / 2.0) else if (isDrop) 0.24 else 0.14
            chordLpL += (chL * stabEnv * 0.11 * sidechain - chordLpL) * filterOpen
            chordLpR += (chR * stabEnv * 0.11 * sidechain - chordLpR) * filterOpen
            outL += chordLpL
            outR += chordLpR

            // Bright lead arp on drop
            if (isDrop) {
                val arpNote = chordNotes[sixteenthIdx % chordNotes.size] + 12
                val arpF = midiToHz(arpNote)
                val arpEnv = exp(-sixteenthPhase * 18.0) * 0.13 * sidechain
                val arp = sin(2.0 * PI * arpF * t) * arpEnv
                val pan = 0.5 + 0.4 * sin(2.0 * PI * barPhase / barSec)
                outL += arp * (1.0 - pan * 0.5)
                outR += arp * (0.5 + pan * 0.5)
            }

            // Riser sweep before drop (bar 7)
            if (barIdx == 7) {
                val prog = barPhase / barSec
                val riser = (rng.nextDouble() * 2.0 - 1.0) * prog * prog * 0.22 +
                    sin(2.0 * PI * (220.0 + prog * 1400.0) * t) * prog * 0.12
                outL += riser
                outR += riser
            }

            // Fade in/out edges cleanly
            val edgeFade = minOf(1.0, minOf(t / 0.12, (totalFrames - i).toDouble() / (SAMPLE_RATE * 0.5)))
            pcm[i * 2] = (tanh(outL * 1.1) * edgeFade * 29000.0).toInt().coerceIn(-32767, 32767).toShort()
            pcm[i * 2 + 1] = (tanh(outR * 1.1) * edgeFade * 29000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun renderTechno(pcm: ShortArray, totalFrames: Int, bpm: Float, rng: Random) {
        val beatSec = 60.0 / bpm
        val barSec = beatSec * 4.0
        val acidSeq = intArrayOf(40, 40, 52, 40, 43, 40, 47, 40, 40, 50, 40, 43, 45, 40, 47, 42)
        var acidLp = 0.0
        var rumLp = 0.0

        for (i in 0 until totalFrames) {
            val t = i.toDouble() / SAMPLE_RATE
            val barIdx = (t / barSec).toInt()
            val barPhase = t % barSec
            val beatIdx = (t / beatSec).toInt()
            val beatPhase = t % beatSec
            val sixteenthIdx = (t / (beatSec * 0.25)).toInt() % 16
            val sixteenthPhase = t % (beatSec * 0.25)

            val isBreak = barIdx in 6..7
            val isDrop = barIdx in 8..13
            var outL = 0.0
            var outR = 0.0

            // Heavy warehouse kick + low rumble
            if (!isBreak) {
                val kickEnv = exp(-beatPhase * 6.5)
                val kick = sin(2.0 * PI * (46.0 * beatPhase + (175.0 / 38.0) * (1.0 - exp(-beatPhase * 38.0)))) * kickEnv * 0.80
                outL += kick
                outR += kick

                val rumbleRaw = (rng.nextDouble() * 2.0 - 1.0) * exp(-(beatSec - beatPhase).coerceAtLeast(0.0) * 3.0) * 0.35
                rumLp += (rumbleRaw - rumLp) * 0.03
                outL += rumLp
                outR += rumLp
            }

            // Sharp 909 hi-hats
            if (barIdx >= 2 && !isBreak) {
                val isOpen = sixteenthIdx % 4 == 2
                val hatEnv = exp(-sixteenthPhase * if (isOpen) 18.0 else 55.0)
                val hat = (rng.nextDouble() * 2.0 - 1.0) * hatEnv * if (isOpen) 0.17 else 0.09
                outL += hat * 0.9
                outR += hat * 1.1
            }

            // Driving clap on 2 and 4
            if (barIdx >= 4 && !isBreak && beatIdx % 2 == 1 && beatPhase < 0.15) {
                val clap = (rng.nextDouble() * 2.0 - 1.0) * exp(-beatPhase * 26.0) * 0.24
                outL += clap
                outR += clap
            }

            // Acid 303 bassline
            val note = acidSeq[(sixteenthIdx + (barIdx % 2) * 3) % acidSeq.size]
            val f = midiToHz(note)
            val saw = 2.0 * ((t * f) % 1.0) - 1.0
            val cutoffSweep = if (isDrop) 0.32 else if (isBreak) (0.08 + 0.35 * ((barIdx - 6) + barPhase / barSec) / 2.0) else 0.18
            val env = exp(-sixteenthPhase * 11.0)
            val sidechain = if (!isBreak) (1.0 - exp(-beatPhase * 10.0)).coerceIn(0.2, 1.0) else 1.0
            acidLp += (saw * env * 0.55 * sidechain - acidLp) * (0.04 + cutoffSweep * env)
            val acid = tanh(acidLp * 2.6) * 0.36
            val stereoW = sin(2.0 * PI * t * 0.4) * 0.22
            outL += acid * (1.0 - stereoW)
            outR += acid * (1.0 + stereoW)

            // Dark metallic rave stab
            if ((barIdx >= 8 && !isBreak) && (sixteenthIdx == 0 || sixteenthIdx == 6)) {
                val stabEnv = exp(-sixteenthPhase * 12.0) * 0.14
                val stab = sin(2.0 * PI * midiToHz(64) * t) + sin(2.0 * PI * midiToHz(67) * t) + sin(2.0 * PI * midiToHz(71) * t)
                outL += stab * stabEnv * 0.4
                outR += stab * stabEnv * 0.35
            }

            val edgeFade = minOf(1.0, minOf(t / 0.12, (totalFrames - i).toDouble() / (SAMPLE_RATE * 0.5)))
            pcm[i * 2] = (tanh(outL * 1.15) * edgeFade * 29000.0).toInt().coerceIn(-32767, 32767).toShort()
            pcm[i * 2 + 1] = (tanh(outR * 1.15) * edgeFade * 29000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun renderTrap(pcm: ShortArray, totalFrames: Int, bpm: Float, rng: Random) {
        val beatSec = 60.0 / bpm
        val barSec = beatSec * 4.0
        val subNotes = intArrayOf(41, 41, 37, 39) // F, F, C#, D#
        val bellNotes = intArrayOf(65, 68, 72, 75, 72, 68, 63, 67)

        for (i in 0 until totalFrames) {
            val t = i.toDouble() / SAMPLE_RATE
            val barIdx = (t / barSec).toInt()
            val beatPhase = t % beatSec
            val eighthIdx = (t / (beatSec * 0.5)).toInt() % 8
            val eighthPhase = t % (beatSec * 0.5)
            val tripletPhase = t % (beatSec / 3.0)

            val isBreak = barIdx in 6..7
            var outL = 0.0
            var outR = 0.0

            // Booming 808 sub bass + kick
            val hit808 = eighthIdx == 0 || eighthIdx == 3 || eighthIdx == 6
            if (!isBreak && hit808) {
                val f808 = midiToHz(subNotes[barIdx % subNotes.size] - 12)
                val subEnv = exp(-eighthPhase * 2.4)
                val punch = exp(-eighthPhase * 32.0) * 110.0
                val s = sin(2.0 * PI * (f808 * eighthPhase + (punch / 32.0))) * subEnv * 0.72
                outL += tanh(s * 1.35) * 0.75
                outR += tanh(s * 1.35) * 0.75
            }

            // Half-time snare on beat 3 (eighth 4)
            if (!isBreak && eighthIdx == 4 && eighthPhase < 0.22) {
                val env = exp(-eighthPhase * 18.0)
                val snare = (rng.nextDouble() * 2.0 - 1.0) * env * 0.34 +
                    sin(2.0 * PI * 195.0 * eighthPhase) * exp(-eighthPhase * 30.0) * 0.25
                outL += snare
                outR += snare
            }

            // Rapid trap hi-hat rolls
            if (barIdx >= 2 && !isBreak) {
                val roll = (barIdx % 4 == 3 && eighthIdx >= 6) || (barIdx >= 8 && eighthIdx == 5)
                val phase = if (roll) tripletPhase else eighthPhase
                val hat = (rng.nextDouble() * 2.0 - 1.0) * exp(-phase * 48.0) * 0.14
                outL += hat * 1.1
                outR += hat * 0.9
            }

            // Dark synth bell melody
            val bellNote = bellNotes[(eighthIdx + barIdx) % bellNotes.size]
            val bf = midiToHz(bellNote)
            val bellEnv = exp(-eighthPhase * 7.5) * if (isBreak) 0.22 else 0.16
            val bell = (sin(2.0 * PI * bf * t) + 0.4 * sin(2.0 * PI * bf * 2.0 * t)) * bellEnv
            outL += bell * 0.85
            outR += bell * 1.1

            val edgeFade = minOf(1.0, minOf(t / 0.12, (totalFrames - i).toDouble() / (SAMPLE_RATE * 0.5)))
            pcm[i * 2] = (tanh(outL) * edgeFade * 29000.0).toInt().coerceIn(-32767, 32767).toShort()
            pcm[i * 2 + 1] = (tanh(outR) * edgeFade * 29000.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }

    private fun renderBreaks(pcm: ShortArray, totalFrames: Int, bpm: Float, rng: Random) {
        val beatSec = 60.0 / bpm
        val barSec = beatSec * 4.0
        val padChords = arrayOf(
            intArrayOf(50, 53, 57, 60), // Dm7
            intArrayOf(46, 50, 53, 57), // Bbmaj7
            intArrayOf(48, 52, 55, 59), // Cmaj7
            intArrayOf(45, 48, 52, 55), // Am7
        )
        var lpL = 0.0
        var lpR = 0.0

        for (i in 0 until totalFrames) {
            val t = i.toDouble() / SAMPLE_RATE
            val barIdx = (t / barSec).toInt()
            val barPhase = t % barSec
            val eighthIdx = (t / (beatSec * 0.5)).toInt() % 8
            val eighthPhase = t % (beatSec * 0.5)
            val isBreak = barIdx in 6..7

            var outL = 0.0
            var outR = 0.0

            // Syncopated breakbeat kick
            val kickHit = eighthIdx == 0 || eighthIdx == 5 || (eighthIdx == 6 && barIdx % 2 == 1)
            if (!isBreak && kickHit) {
                val kick = sin(2.0 * PI * (50.0 * eighthPhase + (130.0 / 32.0) * (1.0 - exp(-eighthPhase * 32.0)))) *
                    exp(-eighthPhase * 8.0) * 0.68
                outL += kick
                outR += kick
            }

            // Break snare
            if (!isBreak && (eighthIdx == 2 || eighthIdx == 6) && eighthPhase < 0.2) {
                val sn = (rng.nextDouble() * 2.0 - 1.0) * exp(-eighthPhase * 22.0) * 0.24
                outL += sn
                outR += sn * 0.94
            }

            // Shimmer shaker
            if (barIdx >= 2) {
                val sh = (rng.nextDouble() * 2.0 - 1.0) * exp(-eighthPhase * 38.0) * 0.09
                outL += sh * 0.85
                outR += sh * 1.15
            }

            // Lush sunset analog pad
            val chord = padChords[barIdx % padChords.size]
            var pL = 0.0
            var pR = 0.0
            for (nIdx in chord.indices) {
                val f = midiToHz(chord[nIdx])
                val v = sin(2.0 * PI * f * t) + 0.3 * sin(2.0 * PI * f * 1.004 * t)
                if (nIdx % 2 == 0) pL += v else pR += v
            }
            val swell = 0.65 + 0.35 * sin(2.0 * PI * barPhase / barSec)
            lpL += (pL * 0.09 * swell - lpL) * 0.09
            lpR += (pR * 0.09 * swell - lpR) * 0.09
            outL += lpL
            outR += lpR

            // Warm sub bass
            val bassF = midiToHz(chord[0] - 12)
            val bass = sin(2.0 * PI * bassF * t) * 0.32 * if (isBreak) 0.5 else 1.0
            outL += bass
            outR += bass

            val edgeFade = minOf(1.0, minOf(t / 0.12, (totalFrames - i).toDouble() / (SAMPLE_RATE * 0.5)))
            pcm[i * 2] = (tanh(outL) * edgeFade * 28500.0).toInt().coerceIn(-32767, 32767).toShort()
            pcm[i * 2 + 1] = (tanh(outR) * edgeFade * 28500.0).toInt().coerceIn(-32767, 32767).toShort()
        }
    }
}
