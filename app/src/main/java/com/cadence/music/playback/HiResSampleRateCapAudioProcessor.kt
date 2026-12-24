package com.cadence.music.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * Pure-Kotlin Media3 AudioProcessor capping ultra-hi-res PCM (>192 kHz, e.g. 352.8/384 kHz)
 * down to <=192 kHz via integer-factor decimation to prevent Android AudioTrack hangs,
 * with zero-overhead bypass for <=192 kHz streams.
 */
@UnstableApi
class HiResSampleRateCapAudioProcessor(
    private val maxSampleRateHz: Int = MAX_SUPPORTED_SAMPLE_RATE_HZ,
) : BaseAudioProcessor() {

    private var decimationFactor: Int = 1

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val sr = inputAudioFormat.sampleRate
        if (sr <= maxSampleRateHz || sr == AudioProcessor.AudioFormat.NOT_SET.sampleRate) {
            decimationFactor = 1
            return AudioProcessor.AudioFormat.NOT_SET
        }
        val enc = inputAudioFormat.encoding
        if (enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) {
            decimationFactor = 1
            return AudioProcessor.AudioFormat.NOT_SET
        }
        val factor = computeDecimationFactor(sr, maxSampleRateHz)
        if (factor <= 1) {
            decimationFactor = 1
            return AudioProcessor.AudioFormat.NOT_SET
        }
        decimationFactor = factor
        return AudioProcessor.AudioFormat(
            sr / factor,
            inputAudioFormat.channelCount,
            enc,
        )
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (decimationFactor <= 1) return
        val channels = inputAudioFormat.channelCount
        val bytesPerSample = if (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT) 4 else 2
        val frameBytes = channels * bytesPerSample
        val remaining = inputBuffer.remaining()
        val inputFrames = remaining / frameBytes
        val outFrames = inputFrames / decimationFactor
        if (outFrames <= 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        val out = replaceOutputBuffer(outFrames * frameBytes)
        val basePos = inputBuffer.position()
        for (f in 0 until outFrames) {
            val srcOffset = basePos + (f * decimationFactor) * frameBytes
            for (b in 0 until frameBytes) {
                out.put(inputBuffer.get(srcOffset + b))
            }
        }
        inputBuffer.position(basePos + outFrames * decimationFactor * frameBytes)
        out.flip()
    }

    companion object {
        const val MAX_SUPPORTED_SAMPLE_RATE_HZ: Int = 192_000

        fun computeDecimationFactor(sampleRateHz: Int, maxHz: Int = MAX_SUPPORTED_SAMPLE_RATE_HZ): Int {
            if (sampleRateHz <= maxHz || sampleRateHz <= 0 || maxHz <= 0) return 1
            var factor = 2
            while (sampleRateHz / factor > maxHz) {
                factor *= 2
            }
            return factor
        }
    }
}
