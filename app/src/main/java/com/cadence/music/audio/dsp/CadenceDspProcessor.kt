package com.cadence.music.audio.dsp

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * In-pipeline 64-bit floating-point DSP AudioProcessor for Media3 ExoPlayer.
 * Ported & upgraded from SquigNative's cascaded biquad + ISO 226 engine:
 *  - Exact 64-bit RBJ biquads (PK, LSC, HSC) for AutoEQ/Squiglink PEQ, 9-band GEQ, Bass/Treble, ISO 226 & Clarity
 *  - BS2B (Bauer Stereophonic-to-Binaural) 700 Hz crossfeed for natural IEM imaging
 *  - Click-free 10ms gain/preamp/balance smoothing
 *  - Transparent soft-clip limiter (-0.5 dBFS ceiling)
 *  - True zero-touch pass-through when disabled or auto-bypassed for Bit-Perfect USB DAC playback
 */
@OptIn(UnstableApi::class)
class CadenceDspProcessor : BaseAudioProcessor() {

    private class StereoBiquad {
        var b0 = 1.0; var b1 = 0.0; var b2 = 0.0
        var a1 = 0.0; var a2 = 0.0
        private var xl1 = 0.0; private var xl2 = 0.0; private var yl1 = 0.0; private var yl2 = 0.0
        private var xr1 = 0.0; private var xr2 = 0.0; private var yr1 = 0.0; private var yr2 = 0.0

        fun resetState() {
            xl1 = 0.0; xl2 = 0.0; yl1 = 0.0; yl2 = 0.0
            xr1 = 0.0; xr2 = 0.0; yr1 = 0.0; yr2 = 0.0
        }

        fun configure(type: PeqFilterType, freqHz: Double, gainDb: Double, q: Double, sampleRate: Double) {
            val safeFreq = freqHz.coerceIn(18.0, (sampleRate * 0.46).coerceAtLeast(100.0))
            val safeQ = q.coerceIn(0.1, 20.0)
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * safeFreq / sampleRate
            val cosW0 = cos(w0)
            val sinW0 = sin(w0)
            val alpha = sinW0 / (2.0 * safeQ)

            var nb0: Double; var nb1: Double; var nb2: Double
            var na0: Double; var na1: Double; var na2: Double

            when (type) {
                PeqFilterType.PK -> {
                    nb0 = 1.0 + alpha * a
                    nb1 = -2.0 * cosW0
                    nb2 = 1.0 - alpha * a
                    na0 = 1.0 + alpha / a
                    na1 = -2.0 * cosW0
                    na2 = 1.0 - alpha / a
                }
                PeqFilterType.LSC -> {
                    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                    nb0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)
                    nb1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                    nb2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)
                    na0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
                    na1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                    na2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha
                }
                PeqFilterType.HSC -> {
                    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
                    nb0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)
                    nb1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                    nb2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)
                    na0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
                    na1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                    na2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha
                }
            }
            val invA0 = 1.0 / na0
            b0 = nb0 * invA0; b1 = nb1 * invA0; b2 = nb2 * invA0
            a1 = na1 * invA0; a2 = na2 * invA0
        }

        fun processLeft(x: Double): Double {
            val y = b0 * x + b1 * xl1 + b2 * xl2 - a1 * yl1 - a2 * yl2
            xl2 = xl1; xl1 = x; yl2 = yl1; yl1 = y
            return y
        }

        fun processRight(x: Double): Double {
            val y = b0 * x + b1 * xr1 + b2 * xr2 - a1 * yr1 - a2 * yr2
            xr2 = xr1; xr1 = x; yr2 = yr1; yr1 = y
            return y
        }
    }

    private var appliedVersion = -1L
    private var sampleRate = 48000.0
    /**
     * 64-bit Schroeder/Moorer Freeverb stereo tank (8 damped feedback combs + 4 allpasses per side,
     * with right-channel delay offset for stereo decorrelation and a pre-delay line).
     * Zero allocations on the audio thread after [configure]; glides wet/dry over ~25ms for click-free toggling.
     */
    private class SchroederReverbTank {
        private val combBaseDelays = intArrayOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617)
        private val allpassBaseDelays = intArrayOf(556, 441, 341, 225)
        private val stereoSpread = 23

        private var sampleRate = 48000.0
        private var configured = false

        private var combBufL: Array<DoubleArray> = emptyArray()
        private var combBufR: Array<DoubleArray> = emptyArray()
        private var combIdxL = IntArray(8)
        private var combIdxR = IntArray(8)
        private var combLpL = DoubleArray(8)
        private var combLpR = DoubleArray(8)
        private var combFeedbackL = DoubleArray(8)
        private var combFeedbackR = DoubleArray(8)

        private var apBufL: Array<DoubleArray> = emptyArray()
        private var apBufR: Array<DoubleArray> = emptyArray()
        private var apIdxL = IntArray(4)
        private var apIdxR = IntArray(4)

        private var preDelayBufL = DoubleArray(1)
        private var preDelayBufR = DoubleArray(1)
        private var preDelayWriteIdx = 0
        private var preDelaySamples = 0

        private var dampCoeff = 0.25
        private var targetWet = 0.0
        private var currentWet = 0.0
        private var targetWidth = 1.0
        private var wetScale = 0.22
        private var glideCoeff = 0.001

        var outL = 0.0
        var outR = 0.0

        fun configure(sr: Double) {
            if (configured && abs(sr - sampleRate) < 1.0) return
            sampleRate = sr.coerceAtLeast(8000.0)
            val scale = sampleRate / 44100.0
            combBufL = Array(8) { i -> DoubleArray((combBaseDelays[i] * scale).toInt().coerceAtLeast(32)) }
            combBufR = Array(8) { i -> DoubleArray(((combBaseDelays[i] + stereoSpread) * scale).toInt().coerceAtLeast(32)) }
            apBufL = Array(4) { i -> DoubleArray((allpassBaseDelays[i] * scale).toInt().coerceAtLeast(16)) }
            apBufR = Array(4) { i -> DoubleArray(((allpassBaseDelays[i] + stereoSpread) * scale).toInt().coerceAtLeast(16)) }
            val maxPreDelay = ((sampleRate * 0.22).toInt()).coerceAtLeast(64)
            preDelayBufL = DoubleArray(maxPreDelay)
            preDelayBufR = DoubleArray(maxPreDelay)
            glideCoeff = 1.0 - exp(-1.0 / (0.025 * sampleRate))
            reset()
            configured = true
        }

        fun updateParams(enabled: Boolean, decaySec: Float, preDelayMs: Float, dampingHz: Float, mix: Float, width: Float) {
            if (!configured) return
            targetWet = if (enabled) mix.toDouble().coerceIn(0.0, 1.0) else 0.0
            targetWidth = width.toDouble().coerceIn(0.0, 1.0)
            val rt60 = decaySec.toDouble().coerceIn(0.2, 6.0)
            for (i in 0 until 8) {
                val secL = combBufL[i].size / sampleRate
                val secR = combBufR[i].size / sampleRate
                combFeedbackL[i] = 10.0.pow(-3.0 * secL / rt60).coerceIn(0.0, 0.985)
                combFeedbackR[i] = 10.0.pow(-3.0 * secR / rt60).coerceIn(0.0, 0.985)
            }
            val cut = dampingHz.toDouble().coerceIn(800.0, sampleRate * 0.45)
            dampCoeff = exp(-2.0 * PI * cut / sampleRate).coerceIn(0.02, 0.96)
            preDelaySamples = ((preDelayMs.toDouble().coerceIn(0.0, 200.0) / 1000.0) * sampleRate)
                .toInt().coerceIn(0, preDelayBufL.size - 1)
            // Keep perceived loudness consistent between small rooms and large cathedrals
            wetScale = (0.28 / sqrt(rt60.coerceAtLeast(0.5))).coerceIn(0.10, 0.36)
        }

        fun isActive(): Boolean = configured && (targetWet > 1e-4 || currentWet > 1e-4)

        fun process(inL: Double, inR: Double) {
            currentWet += (targetWet - currentWet) * glideCoeff
            if (currentWet < 1e-5 && targetWet == 0.0) {
                currentWet = 0.0
                outL = inL
                outR = inR
                return
            }

            // Pre-delay feed
            val pdSize = preDelayBufL.size
            val readIdx = (preDelayWriteIdx - preDelaySamples + pdSize) % pdSize
            val feedL = preDelayBufL[readIdx]
            val feedR = preDelayBufR[readIdx]
            preDelayBufL[preDelayWriteIdx] = inL
            preDelayBufR[preDelayWriteIdx] = inR
            preDelayWriteIdx = (preDelayWriteIdx + 1) % pdSize

            val monoFeed = 0.5 * (feedL + feedR) * 0.18
            val tankInL = monoFeed + (feedL - feedR) * 0.04
            val tankInR = monoFeed + (feedR - feedL) * 0.04

            var sumL = 0.0
            var sumR = 0.0
            val oneMinusDamp = 1.0 - dampCoeff

            for (i in 0 until 8) {
                val bL = combBufL[i]
                val idxL = combIdxL[i]
                val outCL = bL[idxL]
                val lpL = outCL * oneMinusDamp + combLpL[i] * dampCoeff
                combLpL[i] = lpL
                bL[idxL] = tankInL + lpL * combFeedbackL[i]
                combIdxL[i] = if (idxL + 1 >= bL.size) 0 else idxL + 1
                sumL += outCL

                val bR = combBufR[i]
                val idxR = combIdxR[i]
                val outCR = bR[idxR]
                val lpR = outCR * oneMinusDamp + combLpR[i] * dampCoeff
                combLpR[i] = lpR
                bR[idxR] = tankInR + lpR * combFeedbackR[i]
                combIdxR[i] = if (idxR + 1 >= bR.size) 0 else idxR + 1
                sumR += outCR
            }

            var apL = sumL
            var apR = sumR
            for (i in 0 until 4) {
                val bL = apBufL[i]
                val idxL = apIdxL[i]
                val bufOutL = bL[idxL]
                bL[idxL] = apL + bufOutL * 0.5
                apL = bufOutL - apL * 0.5
                apIdxL[i] = if (idxL + 1 >= bL.size) 0 else idxL + 1

                val bR = apBufR[i]
                val idxR = apIdxR[i]
                val bufOutR = bR[idxR]
                bR[idxR] = apR + bufOutR * 0.5
                apR = bufOutR - apR * 0.5
                apIdxR[i] = if (idxR + 1 >= bR.size) 0 else idxR + 1
            }

            val w1 = 0.5 * (1.0 + targetWidth)
            val w2 = 0.5 * (1.0 - targetWidth)
            val wetL = (apL * w1 + apR * w2) * wetScale
            val wetR = (apR * w1 + apL * w2) * wetScale

            val dry = 1.0 - currentWet
            outL = inL * dry + wetL * currentWet
            outR = inR * dry + wetR * currentWet
        }

        fun reset() {
            for (b in combBufL) b.fill(0.0)
            for (b in combBufR) b.fill(0.0)
            for (b in apBufL) b.fill(0.0)
            for (b in apBufR) b.fill(0.0)
            combIdxL.fill(0); combIdxR.fill(0)
            combLpL.fill(0.0); combLpR.fill(0.0)
            apIdxL.fill(0); apIdxR.fill(0)
            preDelayBufL.fill(0.0); preDelayBufR.fill(0.0)
            preDelayWriteIdx = 0
            currentWet = 0.0
        }
    }

    private val reverbTank = SchroederReverbTank()

    private var biquads: List<StereoBiquad> = emptyList()

    // Smooth gain state (click-free 10ms ramp)
    private var smoothCoeff = 0.002
    private var currentGainL = 1.0
    private var currentGainR = 1.0
    private var targetGainL = 1.0
    private var targetGainR = 1.0

    // BS2B crossfeed state (700 Hz 1-pole low-pass)
    private var crossfeedActive = false
    private var crossfeedMix = 0.0
    private var crossfeedLpCoeff = 0.09
    private var cfLpL = 0.0
    private var cfLpR = 0.0

    // Clarity micro-dynamics envelope
    private var clarityDynamics = 0.0
    private var envFast = 0.0
    private var envSlow = 0.0
    private var vocalReduction = 0.0
    private var vocalSubLp = 0.0

    private var limiterEnabled = true
    private var processingEnabled = false

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.channelCount != 2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate.toDouble().coerceAtLeast(8000.0)
        smoothCoeff = 1.0 - exp(-1.0 / (0.010 * sampleRate))
        crossfeedLpCoeff = 1.0 - exp(-2.0 * PI * 700.0 / sampleRate)
        reverbTank.configure(sampleRate)
        appliedVersion = -1L
        rebuildIfNeeded()
        return inputAudioFormat
    }

    private fun rebuildIfNeeded() {
        val v = CadenceDspStore.version
        if (v == appliedVersion) return
        appliedVersion = v

        val cfg = CadenceDspStore.current()
        val bypassUsb = cfg.bypassOnBitPerfectUsb && CadenceDspStore.isUsbBitPerfectActive()
        processingEnabled = cfg.enabled && !bypassUsb
        if (!processingEnabled) {
            CadenceDspStore.lastRmsDb = -18f
            biquads = emptyList()
            crossfeedActive = false
            clarityDynamics = 0.0
            reverbTank.updateParams(false, 2.2f, 20f, 4500f, 0f, 1f)
            return
        }

        val filters = mutableListOf<StereoBiquad>()
        fun addFilter(type: PeqFilterType, freq: Double, gainDb: Double, q: Double) {
            if (abs(gainDb) < 0.05) return
            filters += StereoBiquad().apply { configure(type, freq, gainDb, q, sampleRate) }
        }

        // 1. Imported AutoEQ / Squiglink PEQ
        cfg.peqFilters.forEach { f ->
            if (f.enabled) addFilter(f.type, f.freqHz, f.gainDb, f.q)
        }

        // 2. 9-Band Graphic EQ
        cfg.graphicBandsDb.forEachIndexed { idx, db ->
            if (idx < CadenceDspStore.GRAPHIC_FREQS.size) {
                addFilter(PeqFilterType.PK, CadenceDspStore.GRAPHIC_FREQS[idx], db.toDouble(), 1.41)
            }
        }

        // 3. Bass & Treble tone shelves
        addFilter(PeqFilterType.LSC, 95.0, cfg.bassDb.toDouble(), 0.707)
        addFilter(PeqFilterType.HSC, 8000.0, cfg.trebleDb.toDouble(), 0.707)

        // 4. Genuine ISO 226:2003 Equal-Loudness Contour (3-band fit)
        if (cfg.equalLoudnessEnabled && cfg.equalLoudnessStrength > 0.02f) {
            val s = cfg.equalLoudnessStrength.toDouble().coerceIn(0.0, 1.0)
            val subGain = (Iso226.compensationDb(55.0) * s).coerceIn(-6.0, 9.0)
            val midLowGain = (Iso226.compensationDb(180.0) * s * 0.55).coerceIn(-4.0, 5.0)
            val airGain = (Iso226.compensationDb(10000.0) * s * 0.75).coerceIn(-4.0, 6.0)
            addFilter(PeqFilterType.LSC, 85.0, subGain, 0.65)
            addFilter(PeqFilterType.PK, 180.0, midLowGain, 0.9)
            addFilter(PeqFilterType.HSC, 9500.0, airGain, 0.707)
        }

        // 5. Clarity & Air (clean lossy-stream enhancer)
        if (cfg.clarityEnabled && cfg.clarityStrength > 0.02f) {
            val s = cfg.clarityStrength.toDouble().coerceIn(0.0, 1.0)
            addFilter(PeqFilterType.PK, 2850.0, s * 2.2, 1.1)
            addFilter(PeqFilterType.HSC, 11500.0, s * 2.8, 0.707)
            clarityDynamics = s * 0.14
        } else {
            clarityDynamics = 0.0
        }

        biquads = filters

        // 6. BS2B Crossfeed
        crossfeedActive = cfg.crossfeedEnabled && cfg.crossfeedStrength > 0.02f
        crossfeedMix = (cfg.crossfeedStrength.toDouble().coerceIn(0.0, 1.0)) * 0.34

        // 7. Auto Preamp + Manual Preamp + L/R Balance
        val preampLin = 10.0.pow(cfg.effectivePreampDb().toDouble() / 20.0)
        val bal = cfg.channelBalance.toDouble().coerceIn(-1.0, 1.0)
        val balL = if (bal > 0.0) (1.0 - bal).coerceAtLeast(0.0) else 1.0
        val balR = if (bal < 0.0) (1.0 + bal).coerceAtLeast(0.0) else 1.0
        targetGainL = preampLin * balL
        targetGainR = preampLin * balR

        reverbTank.updateParams(
            enabled = cfg.reverbEnabled,
            decaySec = cfg.reverbDecaySec,
            preDelayMs = cfg.reverbPreDelayMs,
            dampingHz = cfg.reverbDampingHz,
            mix = cfg.reverbMix,
            width = cfg.reverbWidth,
        )
        limiterEnabled = cfg.limiterEnabled
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        rebuildIfNeeded()

        if (!processingEnabled) {
            // Zero-touch pass-through when disabled or Bit-Perfect USB auto-bypassed
            val out = replaceOutputBuffer(remaining)
            out.put(inputBuffer)
            out.flip()
            return
        }

        val out = replaceOutputBuffer(remaining)
        val isFloat = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        var rmsSumSq = 0.0
        var rmsCount = 0
        val chain = biquads
        val chainSize = chain.size

        if (isFloat) {
            val frames = remaining / 8
            for (i in 0 until frames) {
                var l = inputBuffer.float.toDouble()
                var r = inputBuffer.float.toDouble()
                l = processFrameSample(l, r, chain, chainSize, true)
                r = lastProcessedR
                rmsSumSq += 0.5 * (l * l + r * r); rmsCount++
                out.putFloat(l.toFloat())
                out.putFloat(r.toFloat())
            }
        } else {
            val frames = remaining / 4
            for (i in 0 until frames) {
                var l = inputBuffer.short.toDouble() / 32768.0
                var r = inputBuffer.short.toDouble() / 32768.0
                l = processFrameSample(l, r, chain, chainSize, false)
                r = lastProcessedR
                rmsSumSq += 0.5 * (l * l + r * r); rmsCount++
                out.putShort((l.coerceIn(-1.0, 0.999969) * 32767.0).toInt().toShort())
                out.putShort((r.coerceIn(-1.0, 0.999969) * 32767.0).toInt().toShort())
            }
        }

        if (rmsCount > 0) {
            val rms = sqrt(rmsSumSq / rmsCount).coerceAtLeast(1e-6)
            CadenceDspStore.lastRmsDb = (20.0 * kotlin.math.log10(rms)).toFloat()
        }
        out.flip()
    }

    private var lastProcessedR = 0.0

    private fun processFrameSample(
        inL: Double,
        inR: Double,
        chain: List<StereoBiquad>,
        chainSize: Int,
        @Suppress("UNUSED_PARAMETER") isFloat: Boolean,
    ): Double {
        currentGainL += (targetGainL - currentGainL) * smoothCoeff
        currentGainR += (targetGainR - currentGainR) * smoothCoeff

        var l = inL * currentGainL
        var r = inR * currentGainR

        for (i in 0 until chainSize) {
            val f = chain[i]
            l = f.processLeft(l)
            r = f.processRight(r)
        }

        // Subtle transient micro-dynamics lift when Clarity is enabled
        if (clarityDynamics > 0.0) {
            val mag = 0.5 * (abs(l) + abs(r))
            envFast += (mag - envFast) * 0.025
            envSlow += (mag - envSlow) * 0.0012
            val transient = (envFast - envSlow).coerceIn(0.0, 0.35)
            val lift = 1.0 + transient * clarityDynamics * 2.0
            l *= lift
            r *= lift
        }

        // Apple Music Sing-style mid-side center vocal attenuation (keeps sub-bass <220Hz intact)
        if (vocalReduction > 0.01) {
            val mid = 0.5 * (l + r)
            val side = 0.5 * (l - r)
            vocalSubLp += (mid - vocalSubLp) * 0.028
            val vocalMid = mid - vocalSubLp
            val reducedMid = vocalSubLp + vocalMid * (1.0 - vocalReduction * 0.88)
            l = reducedMid + side
            r = reducedMid - side
        }

        // Spatial audio stereo widening (mid-side expansion when enabled in Settings)
        if (com.cadence.music.data.CadenceFeaturePrefs.spatialAudioEnabled.value) {
            val mid = (l + r) * 0.5
            val side = (l - r) * 0.5 * 1.42
            l = (mid + side).coerceIn(-1.0, 1.0)
            r = (mid - side).coerceIn(-1.0, 1.0)
        }

        // BS2B 700 Hz crossfeed
        if (crossfeedActive) {
            cfLpL += (l - cfLpL) * crossfeedLpCoeff
            cfLpR += (r - cfLpR) * crossfeedLpCoeff
            val norm = 1.0 / (1.0 + crossfeedMix)
            val nl = (l + cfLpR * crossfeedMix) * norm
            val nr = (r + cfLpL * crossfeedMix) * norm
            l = nl
            r = nr
        }

        // 64-bit Schroeder/Moorer algorithmic reverb (zero-touch bypass when off)
        if (reverbTank.isActive()) {
            reverbTank.process(l, r)
            l = reverbTank.outL
            r = reverbTank.outR
        }

        // Transparent soft-clip limiter (-0.5 dBFS ceiling ≈ 0.944)
        if (limiterEnabled) {
            l = softLimit(l)
            r = softLimit(r)
        }

        lastProcessedR = r
        return l
    }

    private fun softLimit(x: Double): Double {
        val threshold = 0.88
        val ax = abs(x)
        if (ax <= threshold) return x
        val sign = if (x >= 0.0) 1.0 else -1.0
        val excess = (ax - threshold) / (1.0 - threshold)
        return sign * (threshold + (1.0 - threshold) * 0.55 * tanh(excess))
    }

    override fun onFlush() {
        biquads.forEach { it.resetState() }
        cfLpL = 0.0
        cfLpR = 0.0
        envFast = 0.0
        envSlow = 0.0
        vocalSubLp = 0.0
        reverbTank.reset()
    }

    override fun onReset() {
        onFlush()
        appliedVersion = -1L
    }
}
