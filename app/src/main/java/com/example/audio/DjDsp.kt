package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure Kotlin zero-allocation real-time DSP primitives for dual-deck DJ mixing.
 */
class BiquadFilter {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f

    private var x1 = 0f
    private var x2 = 0f
    private var y1 = 0f
    private var y2 = 0f

    fun reset() {
        x1 = 0f; x2 = 0f; y1 = 0f; y2 = 0f
    }

    fun setLowShelf(sampleRate: Float, freqHz: Float, dbGain: Float, slope: Float = 0.9f) {
        val a = 10.0.pow(dbGain / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = ((a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0).toFloat()
        b1 = ((2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0).toFloat()
        b2 = ((a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0).toFloat()
        a1 = ((-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0).toFloat()
        a2 = (((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0).toFloat()
    }

    fun setHighShelf(sampleRate: Float, freqHz: Float, dbGain: Float, slope: Float = 0.9f) {
        val a = 10.0.pow(dbGain / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2.0 * sqrt((a + 1.0 / a) * (1.0 / slope - 1.0) + 2.0)
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = ((a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0).toFloat()
        b1 = ((-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0).toFloat()
        b2 = ((a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0).toFloat()
        a1 = ((2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0).toFloat()
        a2 = (((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0).toFloat()
    }

    fun setPeaking(sampleRate: Float, freqHz: Float, dbGain: Float, q: Float = 1.0f) {
        val a = 10.0.pow(dbGain / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q)

        val a0 = 1.0 + alpha / a
        b0 = ((1.0 + alpha * a) / a0).toFloat()
        b1 = ((-2.0 * cosW0) / a0).toFloat()
        b2 = ((1.0 - alpha * a) / a0).toFloat()
        a1 = ((-2.0 * cosW0) / a0).toFloat()
        a2 = ((1.0 - alpha / a) / a0).toFloat()
    }

    fun setLowPass(sampleRate: Float, freqHz: Float, q: Float = 1.4f) {
        val clamped = freqHz.coerceIn(40f, sampleRate * 0.45f)
        val w0 = 2.0 * PI * clamped / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        b0 = (((1.0 - cosW0) / 2.0) / a0).toFloat()
        b1 = ((1.0 - cosW0) / a0).toFloat()
        b2 = (((1.0 - cosW0) / 2.0) / a0).toFloat()
        a1 = ((-2.0 * cosW0) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun setHighPass(sampleRate: Float, freqHz: Float, q: Float = 1.4f) {
        val clamped = freqHz.coerceIn(30f, sampleRate * 0.42f)
        val w0 = 2.0 * PI * clamped / sampleRate
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val a0 = 1.0 + alpha
        b0 = (((1.0 + cosW0) / 2.0) / a0).toFloat()
        b1 = ((-(1.0 + cosW0)) / a0).toFloat()
        b2 = (((1.0 + cosW0) / 2.0) / a0).toFloat()
        a1 = ((-2.0 * cosW0) / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun copyCoeffsFrom(other: BiquadFilter) {
        b0 = other.b0; b1 = other.b1; b2 = other.b2; a1 = other.a1; a2 = other.a2
    }

    fun process(x: Float): Float {
        val y = b0 * x + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
        // Prevent denormals
        val cleanY = if (abs(y) < 1e-20f) 0f else y
        x2 = x1
        x1 = x
        y2 = y1
        y1 = cleanY
        return cleanY
    }
}

class StereoEq3Band(private val sampleRate: Float) {
    private val lowL = BiquadFilter()
    private val lowR = BiquadFilter()
    private val midL = BiquadFilter()
    private val midR = BiquadFilter()
    private val highL = BiquadFilter()
    private val highR = BiquadFilter()

    private var lastLow = -99f
    private var lastMid = -99f
    private var lastHigh = -99f

    var outL = 0f
    var outR = 0f

    private fun knobToDb(knob: Float): Float =
        if (knob <= 0f) knob * 26f else knob * 7.5f

    fun update(low: Float, mid: Float, high: Float) {
        if (abs(low - lastLow) > 0.004f) {
            lastLow = low
            lowL.setLowShelf(sampleRate, 240f, knobToDb(low))
            lowR.copyCoeffsFrom(lowL)
        }
        if (abs(mid - lastMid) > 0.004f) {
            lastMid = mid
            midL.setPeaking(sampleRate, 1100f, knobToDb(mid), 0.95f)
            midR.copyCoeffsFrom(midL)
        }
        if (abs(high - lastHigh) > 0.004f) {
            lastHigh = high
            highL.setHighShelf(sampleRate, 4200f, knobToDb(high))
            highR.copyCoeffsFrom(highL)
        }
    }

    fun process(inL: Float, inR: Float) {
        var l = inL
        var r = inR
        // True isolator-style attenuation when knob near -1
        l = highL.process(midL.process(lowL.process(l)))
        r = highR.process(midR.process(lowR.process(r)))
        outL = l
        outR = r
    }

    fun reset() {
        lowL.reset(); lowR.reset(); midL.reset(); midR.reset(); highL.reset(); highR.reset()
    }
}

class StereoDjFilter(private val sampleRate: Float) {
    private val lpL = BiquadFilter()
    private val lpR = BiquadFilter()
    private val hpL = BiquadFilter()
    private val hpR = BiquadFilter()

    private var smoothFilter = 0f
    private var coeffCountdown = 0
    private var currentWetMix = 0f
    private var usingLowPass = false
    var outL = 0f
    var outR = 0f

    fun process(inL: Float, inR: Float, targetFilter: Float) {
        smoothFilter += (targetFilter - smoothFilter) * 0.015f
        val amount = abs(smoothFilter)
        if (amount < 0.02f) {
            outL = inL
            outR = inR
            coeffCountdown = 0
            return
        }

        if (coeffCountdown <= 0) {
            coeffCountdown = 16
            val t = amount.coerceIn(0f, 1f)
            currentWetMix = (t * 6f).coerceIn(0f, 1f)
            if (smoothFilter < 0f) {
                usingLowPass = true
                val freq = 16000f * (160f / 16000f).pow(t)
                lpL.setLowPass(sampleRate, freq, 1.5f)
                lpR.copyCoeffsFrom(lpL)
            } else {
                usingLowPass = false
                val freq = 45f * (5200f / 45f).pow(t)
                hpL.setHighPass(sampleRate, freq, 1.5f)
                hpR.copyCoeffsFrom(hpL)
            }
        } else {
            coeffCountdown--
        }

        if (usingLowPass) {
            outL = inL * (1f - currentWetMix) + lpL.process(inL) * currentWetMix
            outR = inR * (1f - currentWetMix) + lpR.process(inR) * currentWetMix
        } else {
            outL = inL * (1f - currentWetMix) + hpL.process(inL) * currentWetMix
            outR = inR * (1f - currentWetMix) + hpR.process(inR) * currentWetMix
        }
    }

    fun reset() {
        lpL.reset(); lpR.reset(); hpL.reset(); hpR.reset()
        smoothFilter = 0f
        coeffCountdown = 0
    }
}

class StereoEcho(private val sampleRate: Float) {
    private val maxSamples = (sampleRate * 2.2f).toInt()
    private val bufL = FloatArray(maxSamples)
    private val bufR = FloatArray(maxSamples)
    private var writeIdx = 0
    private var smoothWet = 0f
    private var lpL = 0f
    private var lpR = 0f

    var outL = 0f
    var outR = 0f

    fun process(inL: Float, inR: Float, enabled: Boolean, wet: Float, bpm: Float, beats: Float) {
        val targetWet = if (enabled) wet.coerceIn(0f, 0.9f) else 0f
        smoothWet += (targetWet - smoothWet) * 0.004f

        val beatSec = 60f / bpm.coerceIn(60f, 200f)
        val delaySamples = (beatSec * beats.coerceIn(0.125f, 2f) * sampleRate)
            .toInt().coerceIn(256, maxSamples - 2)
        val readIdxL = (writeIdx - delaySamples + maxSamples) % maxSamples
        val readIdxR = (writeIdx - (delaySamples * 0.985f).toInt().coerceAtLeast(128) + maxSamples) % maxSamples

        val dL = bufL[readIdxL]
        val dR = bufR[readIdxR]

        // Warm analog feedback damping
        lpL += (dL - lpL) * 0.42f
        lpR += (dR - lpR) * 0.42f

        val feedback = if (enabled) 0.56f else 0.25f
        val sendL = if (enabled) inL else 0f
        val sendR = if (enabled) inR else 0f

        bufL[writeIdx] = (sendL + lpR * feedback).coerceIn(-1.5f, 1.5f)
        bufR[writeIdx] = (sendR + lpL * feedback).coerceIn(-1.5f, 1.5f)
        writeIdx = (writeIdx + 1) % maxSamples

        outL = inL + lpL * smoothWet
        outR = inR + lpR * smoothWet
    }

    fun reset() {
        bufL.fill(0f); bufR.fill(0f); lpL = 0f; lpR = 0f; writeIdx = 0; smoothWet = 0f
    }
}

class StereoReverb(sampleRate: Float) {
    private val scale = sampleRate / 44100f
    private val combDelaysL = intArrayOf(
        (1116 * scale).toInt(), (1188 * scale).toInt(), (1277 * scale).toInt(), (1356 * scale).toInt()
    )
    private val combDelaysR = intArrayOf(
        (1139 * scale).toInt(), (1211 * scale).toInt(), (1300 * scale).toInt(), (1379 * scale).toInt()
    )
    private val apDelaysL = intArrayOf((556 * scale).toInt(), (441 * scale).toInt())
    private val apDelaysR = intArrayOf((579 * scale).toInt(), (464 * scale).toInt())

    private val combsL = Array(4) { FloatArray(combDelaysL[it]) }
    private val combsR = Array(4) { FloatArray(combDelaysR[it]) }
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private val combStoreL = FloatArray(4)
    private val combStoreR = FloatArray(4)

    private val apsL = Array(2) { FloatArray(apDelaysL[it]) }
    private val apsR = Array(2) { FloatArray(apDelaysR[it]) }
    private val apIdxL = IntArray(2)
    private val apIdxR = IntArray(2)

    private var smoothWet = 0f
    var outL = 0f
    var outR = 0f

    fun process(inL: Float, inR: Float, enabled: Boolean, wet: Float) {
        val targetWet = if (enabled) wet.coerceIn(0f, 0.85f) else 0f
        smoothWet += (targetWet - smoothWet) * 0.004f
        if (smoothWet < 0.002f && !enabled) {
            outL = inL; outR = inR
            return
        }

        val inputMono = (inL + inR) * 0.18f
        val damp = 0.25f
        val room = 0.82f

        var sumL = 0f
        var sumR = 0f
        for (i in 0 until 4) {
            val idxL = combIdxL[i]
            val bufL = combsL[i]
            val outCL = bufL[idxL]
            combStoreL[i] = outCL * (1f - damp) + combStoreL[i] * damp
            bufL[idxL] = inputMono + combStoreL[i] * room
            combIdxL[i] = (idxL + 1) % bufL.size
            sumL += outCL

            val idxR = combIdxR[i]
            val bufR = combsR[i]
            val outCR = bufR[idxR]
            combStoreR[i] = outCR * (1f - damp) + combStoreR[i] * damp
            bufR[idxR] = inputMono + combStoreR[i] * room
            combIdxR[i] = (idxR + 1) % bufR.size
            sumR += outCR
        }

        for (i in 0 until 2) {
            val aBufL = apsL[i]
            val aIdxL = apIdxL[i]
            val bufOutL = aBufL[aIdxL]
            val vL = -sumL + bufOutL
            aBufL[aIdxL] = sumL + bufOutL * 0.5f
            apIdxL[i] = (aIdxL + 1) % aBufL.size
            sumL = vL

            val aBufR = apsR[i]
            val aIdxR = apIdxR[i]
            val bufOutR = aBufR[aIdxR]
            val vR = -sumR + bufOutR
            aBufR[aIdxR] = sumR + bufOutR * 0.5f
            apIdxR[i] = (aIdxR + 1) % aBufR.size
            sumR = vR
        }

        outL = inL * (1f - smoothWet * 0.25f) + sumL * smoothWet
        outR = inR * (1f - smoothWet * 0.25f) + sumR * smoothWet
    }

    fun reset() {
        combsL.forEach { it.fill(0f) }; combsR.forEach { it.fill(0f) }
        apsL.forEach { it.fill(0f) }; apsR.forEach { it.fill(0f) }
        combStoreL.fill(0f); combStoreR.fill(0f)
        smoothWet = 0f
    }
}

class StereoFlanger(private val sampleRate: Float) {
    private val bufSize = (sampleRate * 0.02f).toInt().coerceAtLeast(256)
    private val bufL = FloatArray(bufSize)
    private val bufR = FloatArray(bufSize)
    private var writeIdx = 0
    private var lfoPhase = 0f
    private var smoothWet = 0f

    var outL = 0f
    var outR = 0f

    fun process(inL: Float, inR: Float, enabled: Boolean, wet: Float) {
        val targetWet = if (enabled) wet.coerceIn(0f, 0.9f) else 0f
        smoothWet += (targetWet - smoothWet) * 0.004f
        if (smoothWet < 0.002f && !enabled) {
            outL = inL; outR = inR
            return
        }

        lfoPhase += (0.38f / sampleRate)
        if (lfoPhase >= 1f) lfoPhase -= 1f
        val lfoL = 0.5f + 0.5f * sin(2.0 * PI * lfoPhase).toFloat()
        val lfoR = 0.5f + 0.5f * sin(2.0 * PI * (lfoPhase + 0.22f)).toFloat()

        val delayL = (0.0008f + lfoL * 0.0055f) * sampleRate
        val delayR = (0.0008f + lfoR * 0.0055f) * sampleRate

        val flL = readInterpolated(bufL, delayL)
        val flR = readInterpolated(bufR, delayR)

        bufL[writeIdx] = (inL + flL * 0.55f).coerceIn(-1.5f, 1.5f)
        bufR[writeIdx] = (inR + flR * 0.55f).coerceIn(-1.5f, 1.5f)
        writeIdx = (writeIdx + 1) % bufSize

        outL = inL * (1f - smoothWet * 0.45f) + flL * smoothWet
        outR = inR * (1f - smoothWet * 0.45f) + flR * smoothWet
    }

    private fun readInterpolated(buf: FloatArray, delaySamples: Float): Float {
        var r = writeIdx - delaySamples
        while (r < 0f) r += bufSize
        val i0 = r.toInt() % bufSize
        val i1 = (i0 + 1) % bufSize
        val frac = r - r.toInt()
        return buf[i0] + (buf[i1] - buf[i0]) * frac
    }

    fun reset() {
        bufL.fill(0f); bufR.fill(0f); writeIdx = 0; lfoPhase = 0f; smoothWet = 0f
    }
}

/**
 * Dual-grain Hann-windowed overlap-add pitch shifter for real-time Key Lock
 * and musical key transposition (-6..+6 semitones) without distortion.
 */
class StereoPitchShifter(sampleRate: Float) {
    private val bufSize = 8192
    private val windowSize = (sampleRate * 0.042f).toInt().coerceIn(512, 2400)
    private val bufL = FloatArray(bufSize)
    private val bufR = FloatArray(bufSize)
    private var writeIdx = 0
    private var phase = 0f

    var outL = 0f
    var outR = 0f

    fun process(inL: Float, inR: Float, pitchRatio: Float) {
        bufL[writeIdx] = inL
        bufR[writeIdx] = inR

        if (abs(pitchRatio - 1f) < 0.008f) {
            writeIdx = (writeIdx + 1) % bufSize
            outL = inL
            outR = inR
            return
        }

        // Advance phase proportional to (1 - pitchRatio) so grains compensate tempo pitch shift
        val delta = (1f - pitchRatio) / windowSize
        phase += delta
        while (phase >= 1f) phase -= 1f
        while (phase < 0f) phase += 1f

        val phase2 = if (phase >= 0.5f) phase - 0.5f else phase + 0.5f
        val d1 = phase * windowSize
        val d2 = phase2 * windowSize

        val w1 = 0.5f - 0.5f * cos(2.0 * PI * phase).toFloat()
        val w2 = 0.5f - 0.5f * cos(2.0 * PI * phase2).toFloat()

        val l1 = read(bufL, d1)
        val l2 = read(bufL, d2)
        val r1 = read(bufR, d1)
        val r2 = read(bufR, d2)

        writeIdx = (writeIdx + 1) % bufSize
        outL = l1 * w1 + l2 * w2
        outR = r1 * w1 + r2 * w2
    }

    private fun read(buf: FloatArray, delay: Float): Float {
        var r = writeIdx - delay
        while (r < 0f) r += bufSize
        val i0 = r.toInt() % bufSize
        val i1 = (i0 + 1) % bufSize
        val f = r - r.toInt()
        return buf[i0] + (buf[i1] - buf[i0]) * f
    }

    fun reset() {
        bufL.fill(0f); bufR.fill(0f); writeIdx = 0; phase = 0f
    }
}
