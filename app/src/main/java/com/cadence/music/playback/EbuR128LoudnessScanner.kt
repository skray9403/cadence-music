package com.cadence.music.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin ITU-R BS.1770-4 K-weighted loudness estimator (Sound Check)
 * and honest gain clamp [-15, +15] dB -> linear multiplier.
 */
object EbuR128LoudnessScanner {
    const val TARGET_LUFS: Double = -16.0
    const val MIN_GAIN_DB: Float = -15f
    const val MAX_GAIN_DB: Float = 15f

    private class Biquad(
        private val b0: Double,
        private val b1: Double,
        private val b2: Double,
        private val a1: Double,
        private val a2: Double,
    ) {
        private var z1 = 0.0
        private var z2 = 0.0

        fun process(x: Double): Double {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }
    }

    /**
     * Computes integrated K-weighted loudness (LUFS) for interleaved Float PCM [-1, 1].
     * Uses exact BS.1770-4 Stage 1 high-shelf (+4 dB @ 1681.97 Hz) and Stage 2 RLB high-pass (38.14 Hz)
     * computed dynamically for the given sample rate.
     */
    fun measureIntegratedLufs(samples: FloatArray, channels: Int, sampleRateHz: Int): Double {
        if (samples.isEmpty() || channels <= 0 || sampleRateHz <= 0) return -70.0
        val frames = samples.size / channels
        if (frames <= 0) return -70.0

        val shelf = Array(channels) { createPreFilter(sampleRateHz.toDouble()) }
        val highpass = Array(channels) { createRlbFilter(sampleRateHz.toDouble()) }

        var sumSquares = 0.0
        for (f in 0 until frames) {
            val base = f * channels
            for (c in 0 until channels) {
                val x = samples[base + c].toDouble()
                val kWeighted = highpass[c].process(shelf[c].process(x))
                sumSquares += kWeighted * kWeighted
            }
        }
        val meanSquare = sumSquares / frames.toDouble()
        if (meanSquare <= 1e-12) return -70.0
        return -0.691 + 10.0 * log10(meanSquare)
    }

    fun computeSoundCheckGainDb(measuredLufs: Double, targetLufs: Double = TARGET_LUFS): Float =
        (targetLufs - measuredLufs).toFloat().coerceIn(MIN_GAIN_DB, MAX_GAIN_DB)

    fun dbToLinearGain(db: Float): Float =
        10.0.pow(db.coerceIn(MIN_GAIN_DB, MAX_GAIN_DB) / 20.0).toFloat()

    private fun createPreFilter(fs: Double): Biquad {
        val db = 3.999843853973347
        val f0 = 1681.974450955533
        val q = 0.7071752369554196
        val k = kotlin.math.tan(PI * f0 / fs)
        val vh = 10.0.pow(db / 20.0)
        val vb = vh.pow(0.4996667741545416)
        val a0 = 1.0 + k / q + k * k
        return Biquad(
            b0 = (vh + vb * k / q + k * k) / a0,
            b1 = 2.0 * (k * k - vh) / a0,
            b2 = (vh - vb * k / q + k * k) / a0,
            a1 = 2.0 * (k * k - 1.0) / a0,
            a2 = (1.0 - k / q + k * k) / a0,
        )
    }

    private fun createRlbFilter(fs: Double): Biquad {
        val f0 = 38.13547087602444
        val q = 0.5003270373238773
        val k = kotlin.math.tan(PI * f0 / fs)
        val a0 = 1.0 + k / q + k * k
        return Biquad(
            b0 = 1.0 / a0,
            b1 = -2.0 / a0,
            b2 = 1.0 / a0,
            a1 = 2.0 * (k * k - 1.0) / a0,
            a2 = (1.0 - k / q + k * k) / a0,
        )
    }
}

data class AudioFidelityReport(
    val sourceFormatLabel: String,
    val outputPathLabel: String,
    val isResampled: Boolean,
    val isBitPerfect: Boolean,
)

object AudioFidelityInspector {
    fun inspect(
        codec: String,
        bitDepth: Int,
        sampleRateHz: Int,
        outputSampleRateHz: Int,
        isBitPerfectUsb: Boolean,
    ): AudioFidelityReport {
        val srKhz = if (sampleRateHz % 1000 == 0) "${sampleRateHz / 1000} kHz" else "${sampleRateHz / 1000.0} kHz"
        val source = "${codec.ifBlank { "PCM" }} · ${bitDepth}-bit / $srKhz"
        val resampled = !isBitPerfectUsb && outputSampleRateHz > 0 && sampleRateHz != outputSampleRateHz
        val output = when {
            isBitPerfectUsb -> "USB DAC · Bit-Perfect Direct"
            resampled -> "Android Mixer · Resampled to ${outputSampleRateHz / 1000.0} kHz"
            else -> "Android AudioTrack · Native Rate"
        }
        return AudioFidelityReport(source, output, resampled, isBitPerfectUsb)
    }
}
