package com.example.audio

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Computes multi-band waveform peaks (bass/mid/high) for real-time colored waveforms
 * and estimates track BPM + first downbeat phase using onset flux autocorrelation.
 */
object BpmDetector {

    data class AnalysisResult(
        val bpm: Float,
        val beatOffsetFrame: Long,
        val waveform: WaveformData,
    )

    fun analyze(pcm: ShortArray, sampleRate: Int): AnalysisResult {
        val totalFrames = pcm.size / 2
        if (totalFrames < sampleRate) {
            val empty = FloatArray(16)
            return AnalysisResult(
                bpm = 120f,
                beatOffsetFrame = 0L,
                waveform = WaveformData(empty, empty, empty, max(1, totalFrames / 16)),
            )
        }

        // Target ~86 waveform peaks per second (~512 frames per peak at 44.1kHz)
        val framesPerPeak = 512
        val numPeaks = (totalFrames / framesPerPeak).coerceAtLeast(1)
        val bassPeaks = FloatArray(numPeaks)
        val midPeaks = FloatArray(numPeaks)
        val highPeaks = FloatArray(numPeaks)
        val onsetEnv = FloatArray(numPeaks)

        // Lightweight 1-pole band splitters for fast analysis
        var lpState = 0f
        var hpPrevIn = 0f
        var hpState = 0f
        var prevBass = 0f
        var maxGlobal = 0.001f

        val lpCoeff = 0.032f // ~230 Hz
        val hpCoeff = 0.82f  // ~1.6 kHz

        for (p in 0 until numPeaks) {
            val startFrame = p * framesPerPeak
            val endFrame = ((p + 1) * framesPerPeak).coerceAtMost(totalFrames)
            var bassAcc = 0f
            var midAcc = 0f
            var highAcc = 0f
            var count = 0

            // Stride by 2 samples inside analysis window for snappy speed
            var f = startFrame
            while (f < endFrame) {
                val idx = f * 2
                val mono = (pcm[idx].toFloat() + pcm[idx + 1].toFloat()) * (0.5f / 32768f)

                lpState += (mono - lpState) * lpCoeff
                val bass = lpState

                val high = hpCoeff * (hpState + mono - hpPrevIn)
                hpPrevIn = mono
                hpState = high

                val mid = mono - bass - high * 0.6f

                bassAcc += bass * bass
                midAcc += mid * mid
                highAcc += high * high
                count++
                f += 2
            }

            val inv = if (count > 0) 1f / count else 0f
            val bRms = sqrt(bassAcc * inv)
            val mRms = sqrt(midAcc * inv)
            val hRms = sqrt(highAcc * inv)

            bassPeaks[p] = bRms
            midPeaks[p] = mRms
            highPeaks[p] = hRms

            val flux = max(0f, bRms - prevBass) * 1.4f + max(0f, mRms - prevBass) * 0.2f
            onsetEnv[p] = flux
            prevBass = bRms * 0.72f + prevBass * 0.28f

            val total = max(bRms, max(mRms, hRms))
            if (total > maxGlobal) maxGlobal = total
        }

        // Normalize waveform bands for crisp visual height
        val norm = 0.92f / maxGlobal
        for (p in 0 until numPeaks) {
            bassPeaks[p] = (bassPeaks[p] * norm * 1.15f).coerceIn(0f, 1f)
            midPeaks[p] = (midPeaks[p] * norm * 1.05f).coerceIn(0f, 1f)
            highPeaks[p] = (highPeaks[p] * norm * 1.35f).coerceIn(0f, 1f)
        }

        // Autocorrelation over BPM range 80..165 using onset envelope
        val envRate = sampleRate.toFloat() / framesPerPeak.toFloat()
        val analyzeLen = numPeaks.coerceAtMost((envRate * 45f).toInt())
        val startOffset = if (numPeaks > analyzeLen + 400) 400 else 0

        var bestBpm = 124f
        var bestScore = -1f
        val minLag = (envRate * 60f / 165f).toInt().coerceAtLeast(8)
        val maxLag = (envRate * 60f / 80f).toInt().coerceAtMost(analyzeLen / 2)

        for (lag in minLag..maxLag) {
            var corr = 0f
            val limit = startOffset + analyzeLen - lag
            var i = startOffset
            while (i < limit) {
                corr += onsetEnv[i] * onsetEnv[i + lag]
                i++
            }
            // Slight perceptual preference toward standard DJ club tempo (115..140 BPM)
            val candidateBpm = envRate * 60f / lag
            val clubBias = if (candidateBpm in 115f..140f) 1.08f else 1.0f
            val score = corr * clubBias
            if (score > bestScore) {
                bestScore = score
                bestBpm = candidateBpm
            }
        }

        // Fold tempo nicely into playable range
        while (bestBpm < 85f) bestBpm *= 2f
        while (bestBpm > 165f) bestBpm *= 0.5f

        val roundedBpm = (kotlin.math.round(bestBpm * 10f) / 10f)

        // Detect downbeat phase offset by folding onset energy modulo beat length
        val beatPeriodPeaks = (envRate * 60f / roundedBpm).toInt().coerceAtLeast(1)
        val phaseBuckets = FloatArray(beatPeriodPeaks)
        for (i in 0 until minOf(numPeaks, (envRate * 30f).toInt())) {
            phaseBuckets[i % beatPeriodPeaks] += onsetEnv[i]
        }
        var bestPhase = 0
        var maxBucket = -1f
        for (b in phaseBuckets.indices) {
            if (phaseBuckets[b] > maxBucket) {
                maxBucket = phaseBuckets[b]
                bestPhase = b
            }
        }

        return AnalysisResult(
            bpm = roundedBpm,
            beatOffsetFrame = (bestPhase.toLong() * framesPerPeak),
            waveform = WaveformData(bassPeaks, midPeaks, highPeaks, framesPerPeak),
        )
    }

    fun estimateKeyFromIndex(seed: Int): Pair<String, String> {
        val keys = listOf(
            "Am" to "8A",
            "Cm" to "5A",
            "Fm" to "4A",
            "Gm" to "6A",
            "Dm" to "7A",
            "Em" to "9A",
            "Bm" to "10A",
            "F#m" to "11A",
        )
        return keys[abs(seed) % keys.size]
    }
}
