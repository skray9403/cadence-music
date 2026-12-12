package com.cadence.music.audio.dsp

import android.media.audiofx.DynamicsProcessing
import android.os.Build
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

sealed interface WebViewDspStatus {
    data object Idle : WebViewDspStatus
    data class Active(val summary: String) : WebViewDspStatus
    data class Bypassed(val reason: String) : WebViewDspStatus
    data class Unavailable(val reason: String) : WebViewDspStatus
}

/**
 * Applies Cadence's DSP configuration (Preamp, 9-band GEQ, Bass/Treble shelves,
 * Clarity, ISO 226 Equal Loudness, AutoEQ PEQ filters, and Master Limiter) to
 * Android System WebView's MusicKit audio output via Android's API 28+
 * [DynamicsProcessing] effect on output mix session 0.
 *
 * Strictly active ONLY while Apple Music WebView playback is playing, and
 * released immediately on pause/stop or switch to ExoPlayer so Cadence's
 * ExoPlayer [CadenceDspProcessor] is never double-applied.
 */
object WebViewDspBridge {
    private const val TAG = "WebViewDspBridge"
    private val BAND_FREQS = floatArrayOf(
        32f, 64f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f,
    )

    private val mutableStatus = MutableStateFlow<WebViewDspStatus>(WebViewDspStatus.Idle)
    val status: StateFlow<WebViewDspStatus> = mutableStatus.asStateFlow()

    private var effect: DynamicsProcessing? = null
    private var active: Boolean = false

    @Synchronized
    fun setActive(enabled: Boolean, config: CadenceDspConfig = CadenceDspStore.current()) {
        active = enabled
        if (!enabled) {
            releaseLocked()
            mutableStatus.value = WebViewDspStatus.Idle
            return
        }
        applyConfigLocked(config)
    }

    @Synchronized
    fun onConfigUpdated(config: CadenceDspConfig) {
        if (!active) return
        applyConfigLocked(config)
    }

    @Synchronized
    fun release() {
        active = false
        releaseLocked()
        mutableStatus.value = WebViewDspStatus.Idle
    }

    private fun applyConfigLocked(config: CadenceDspConfig) {
        if (!config.enabled) {
            releaseLocked()
            mutableStatus.value = WebViewDspStatus.Bypassed("DSP is off")
            return
        }
        if (config.bypassOnBitPerfectUsb && CadenceDspStore.isUsbBitPerfectActive()) {
            releaseLocked()
            mutableStatus.value = WebViewDspStatus.Bypassed("Bypassed for USB bit-perfect DAC")
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            mutableStatus.value = WebViewDspStatus.Unavailable("Requires Android 9+ DynamicsProcessing")
            return
        }
        runCatching {
            val dp = effect ?: createDynamicsProcessing().also { effect = it }
            val preampDb = config.effectivePreampDb().coerceIn(-18f, 6f)
            dp.setInputGainAllChannelsTo(preampDb)

            val eq = DynamicsProcessing.Eq(true, true, BAND_FREQS.size)
            for (i in BAND_FREQS.indices) {
                val freq = BAND_FREQS[i].toDouble()
                val gainDb = computeCombinedGainDb(config, freq).toFloat().coerceIn(-15f, 15f)
                eq.setBand(
                    i,
                    DynamicsProcessing.EqBand(true, BAND_FREQS[i], gainDb),
                )
            }
            dp.setPreEqAllChannelsTo(eq)

            val limiter = DynamicsProcessing.Limiter(
                true,
                config.limiterEnabled,
                0,
                1.0f,
                60.0f,
                10.0f,
                -0.5f,
                0.0f,
            )
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = true

            val peqInfo = if (config.activePeqCount > 0) " + ${config.activePeqCount} PEQ" else ""
            mutableStatus.value = WebViewDspStatus.Active(
                "DynamicsProcessing active (preamp ${"%.1f".format(preampDb)} dB$peqInfo)",
            )
        }.onFailure { err ->
            Log.w(TAG, "DynamicsProcessing unavailable for WebView output", err)
            releaseLocked()
            mutableStatus.value = WebViewDspStatus.Unavailable(
                err.message?.takeIf { it.isNotBlank() } ?: "AudioFlinger rejected session-0 DynamicsProcessing",
            )
        }
    }

    private fun createDynamicsProcessing(): DynamicsProcessing {
        val cfg = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2,
            true,
            BAND_FREQS.size,
            false,
            0,
            false,
            0,
            true,
        ).build()
        return DynamicsProcessing(0, 0, cfg)
    }

    private fun releaseLocked() {
        runCatching { effect?.enabled = false }
        runCatching { effect?.release() }
        effect = null
    }

    private fun computeCombinedGainDb(config: CadenceDspConfig, freqHz: Double): Double {
        var total = 0.0

        // 1. 9-band graphic EQ interpolated across the 10 DynamicsProcessing bands
        val geqFreqs = CadenceDspStore.GRAPHIC_FREQS
        val geqGains = config.graphicBandsDb
        if (geqGains.size == geqFreqs.size) {
            total += interpolateGraphicEq(freqHz, geqFreqs, geqGains)
        }

        // 2. Bass low-shelf (below ~150 Hz) and Treble high-shelf (above ~4 kHz)
        if (abs(config.bassDb) > 0.05f) {
            val weight = 1.0 / (1.0 + (freqHz / 130.0).pow(2.0))
            total += config.bassDb * weight
        }
        if (abs(config.trebleDb) > 0.05f) {
            val weight = 1.0 / (1.0 + (4500.0 / freqHz).pow(2.0))
            total += config.trebleDb * weight
        }

        // 3. Clarity presence lift around 3.2 kHz
        if (config.clarityEnabled && config.clarityStrength > 0.01f) {
            val octDist = ln(freqHz / 3200.0) / ln(2.0)
            total += config.clarityStrength * 3.0 * kotlin.math.exp(-0.5 * octDist * octDist)
        }

        // 4. Equal-loudness low/high contour approximation
        if (config.equalLoudnessEnabled && config.equalLoudnessStrength > 0.01f) {
            val lowWeight = 1.0 / (1.0 + (freqHz / 95.0).pow(2.0))
            val highWeight = 1.0 / (1.0 + (8500.0 / freqHz).pow(2.0))
            total += config.equalLoudnessStrength * (4.0 * lowWeight + 2.0 * highWeight)
        }

        // 5. AutoEQ parametric filters evaluated at freqHz using exact RBJ biquad magnitude
        for (filter in config.peqFilters) {
            if (!filter.enabled || abs(filter.gainDb) < 0.05) continue
            total += evaluateBiquadGainDb(filter, freqHz)
        }
        return total
    }

    private fun interpolateGraphicEq(freqHz: Double, freqs: DoubleArray, gains: List<Float>): Double {
        if (freqHz <= freqs.first()) return gains.first().toDouble()
        if (freqHz >= freqs.last()) return gains.last().toDouble()
        for (i in 0 until freqs.lastIndex) {
            if (freqHz in freqs[i]..freqs[i + 1]) {
                val t = (ln(freqHz) - ln(freqs[i])) / (ln(freqs[i + 1]) - ln(freqs[i]))
                return gains[i] * (1.0 - t) + gains[i + 1] * t
            }
        }
        return 0.0
    }

    private fun evaluateBiquadGainDb(filter: PeqFilter, freqHz: Double, sampleRate: Double = 48000.0): Double {
        val fc = filter.freqHz.coerceIn(10.0, sampleRate * 0.45)
        val q = filter.q.coerceIn(0.1, 20.0)
        val a = 10.0.pow(filter.gainDb / 40.0)
        val w0 = 2.0 * Math.PI * fc / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q)

        val b0: Double
        val b1: Double
        val b2: Double
        val a0: Double
        val a1: Double
        val a2: Double
        when (filter.type) {
            PeqFilterType.PK -> {
                b0 = 1.0 + alpha * a
                b1 = -2.0 * cosW0
                b2 = 1.0 - alpha * a
                a0 = 1.0 + alpha / a
                a1 = -2.0 * cosW0
                a2 = 1.0 - alpha / a
            }
            PeqFilterType.LSC -> {
                val twoSqrtA = 2.0 * sqrt(a) * alpha
                b0 = a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtA)
                b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtA)
                a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtA
                a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW0)
                a2 = (a + 1.0) + (a - 1.0) * cosW0 - twoSqrtA
            }
            PeqFilterType.HSC -> {
                val twoSqrtA = 2.0 * sqrt(a) * alpha
                b0 = a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtA)
                b1 = -2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)
                b2 = a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtA)
                a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtA
                a1 = 2.0 * ((a - 1.0) - (a + 1.0) * cosW0)
                a2 = (a + 1.0) - (a - 1.0) * cosW0 - twoSqrtA
            }
        }
        val w = 2.0 * Math.PI * freqHz / sampleRate
        val cosW = cos(w)
        val sinW = sin(w)
        val cos2W = cos(2.0 * w)
        val sin2W = sin(2.0 * w)
        val numRe = b0 + b1 * cosW + b2 * cos2W
        val numIm = -(b1 * sinW + b2 * sin2W)
        val denRe = a0 + a1 * cosW + a2 * cos2W
        val denIm = -(a1 * sinW + a2 * sin2W)
        val mag2 = (numRe * numRe + numIm * numIm) / (denRe * denRe + denIm * denIm).coerceAtLeast(1e-18)
        return 10.0 * log10(mag2.coerceAtLeast(1e-18))
    }
}
