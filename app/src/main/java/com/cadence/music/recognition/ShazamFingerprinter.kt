package com.cadence.music.recognition

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.CRC32
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin

/**
 * Pure-Kotlin 16 kHz mono acoustic fingerprinter generating Shazam Dejavu signatures
 * (2048-point Hann-windowed radix-2 FFT + frequency-band peak hashing) with zero native/SDK deps.
 */
object ShazamFingerprinter {

    private const val SAMPLE_RATE = 16_000
    private const val FFT_SIZE = 2048
    private const val STEP = 128

    data class Signature(val uri: String, val sampleDurationMs: Long)

    fun generate(samples: ShortArray): Signature? {
        if (samples.size < FFT_SIZE) return null
        val gen = Generator()
        var pos = 0
        while (pos + STEP <= samples.size) {
            gen.process(samples, pos)
            pos += STEP
        }
        return gen.build()
    }

    private class Peak(val fftPass: Int, val magnitude: Int, val bin: Int)

    private class Generator {
        private val window = DoubleArray(FFT_SIZE) { i -> 0.5 - 0.5 * cos(2.0 * PI * (i + 1) / (FFT_SIZE + 1)) }
        private val ring = IntArray(FFT_SIZE)
        private var ringPos = 0
        private val real = DoubleArray(FFT_SIZE)
        private val imag = DoubleArray(FFT_SIZE)
        private val fftOutputs = Array(256) { DoubleArray(1025) }
        private var fftPos = 0
        private val spreadOutputs = Array(256) { DoubleArray(1025) }
        private var spreadPos = 0
        private var numSpread = 0
        private var samplesProcessed = 0
        private val bands = Array(4) { mutableListOf<Peak>() }

        fun process(samples: ShortArray, offset: Int) {
            for (i in 0 until STEP) {
                ring[ringPos] = samples[offset + i].toInt()
                ringPos = (ringPos + 1) and (FFT_SIZE - 1)
            }
            samplesProcessed += STEP

            var idx = ringPos
            for (i in 0 until FFT_SIZE) {
                real[i] = ring[idx] * window[i]
                imag[i] = 0.0
                idx = (idx + 1) and (FFT_SIZE - 1)
            }
            fftInPlace(real, imag)

            val mag = fftOutputs[fftPos]
            for (i in 0..1024) {
                val p = (real[i] * real[i] + imag[i] * imag[i]) / (1 shl 17)
                mag[i] = max(p, 1e-10)
            }
            fftPos = (fftPos + 1) and 255

            val spread = spreadOutputs[spreadPos]
            for (i in 0 until 1021) {
                var m = mag[i]
                if (mag[i + 1] > m) m = mag[i + 1]
                if (mag[i + 2] > m) m = mag[i + 2]
                if (mag[i + 3] > m) m = mag[i + 3]
                spread[i] = m
            }
            for (off in intArrayOf(-2, -4, -7)) {
                val target = spreadOutputs[(spreadPos + off) and 255]
                for (i in 0 until 1021) {
                    if (spread[i] > target[i]) target[i] = spread[i]
                }
            }
            spreadPos = (spreadPos + 1) and 255
            numSpread++

            if (numSpread >= 46) {
                val fftIdx = (fftPos - 46) and 255
                val prevSpreadIdx = (spreadPos - 49) and 255
                val curMag = fftOutputs[fftIdx]
                val prevSpread = spreadOutputs[prevSpreadIdx]
                val passNum = numSpread - 46

                for (bin in 10 until 1015) {
                    val v = curMag[bin]
                    if (v > prevSpread[bin] && v > 1.0 / 64.0) {
                        val peakMag = (ln(v) * 1477.3 + 6144.0).toInt().coerceIn(0, 65535)
                        val band = when (bin) {
                            in 10 until 40 -> 0
                            in 40 until 80 -> 1
                            in 80 until 140 -> 2
                            in 140 until 260 -> 3
                            else -> -1
                        }
                        if (band >= 0 && bands[band].size < 255) {
                            bands[band].add(Peak(passNum, peakMag, bin))
                        }
                    }
                }
            }
        }

        fun build(): Signature? {
            if (bands.all { it.isEmpty() }) return null
            val body = ByteArrayOutputStream()
            val tmp = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)

            fun writeInt(v: Int) {
                tmp.clear()
                tmp.putInt(v)
                body.write(tmp.array(), 0, 4)
            }

            fun writeShort(v: Int) {
                tmp.clear()
                tmp.putShort(v.toShort())
                body.write(tmp.array(), 0, 2)
            }

            // Header fields (36 bytes following magic + crc32)
            writeInt(0x94119C00.toInt()) // shifted sample rate (16 kHz)
            writeInt(0)
            writeInt(0)
            writeInt((samplesProcessed + (SAMPLE_RATE * 0.24).toInt()))
            writeInt((15 shl 19) + 0x40000)
            writeInt(0x40000000)

            val peaksOut = ByteArrayOutputStream()
            for (b in 0 until 4) {
                val list = bands[b]
                if (list.isEmpty()) continue
                val bandStream = ByteArrayOutputStream()
                var lastPass = 0
                for (p in list) {
                    var delta = p.fftPass - lastPass
                    if (delta >= 255) {
                        bandStream.write(0xFF)
                        val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(p.fftPass)
                        bandStream.write(buf.array())
                        lastPass = p.fftPass
                        delta = 0
                    }
                    bandStream.write(delta and 0xFF)
                    val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
                    buf.putShort(p.magnitude.toShort())
                    buf.putShort((p.bin * 64).toShort())
                    bandStream.write(buf.array())
                    lastPass = p.fftPass
                }
                while (bandStream.size() % 4 != 0) bandStream.write(0)
                val bandBytes = bandStream.toByteArray()
                val hdr = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
                hdr.putInt(0x60030040 + b)
                hdr.putInt(bandBytes.size)
                peaksOut.write(hdr.array())
                peaksOut.write(bandBytes)
            }
            val peakBytes = peaksOut.toByteArray()
            writeInt(peakBytes.size + 8)
            writeInt(0x40000000)
            body.write(peakBytes)

            val bodyBytes = body.toByteArray()
            val crc = CRC32().apply { update(bodyBytes) }.value.toInt()
            val full = ByteBuffer.allocate(8 + bodyBytes.size).order(ByteOrder.LITTLE_ENDIAN)
            full.putInt(0xCAFE2580.toInt())
            full.putInt(crc)
            full.put(bodyBytes)

            val b64 = Base64.encodeToString(full.array(), Base64.NO_WRAP)
            val durMs = (samplesProcessed * 1000L) / SAMPLE_RATE
            return Signature("data:audio/vnd.shazam.sig;base64,$b64", durMs)
        }

        private fun fftInPlace(re: DoubleArray, im: DoubleArray) {
            val n = re.size
            var j = 0
            for (i in 1 until n) {
                var bit = n shr 1
                while (j and bit != 0) {
                    j = j xor bit
                    bit = bit shr 1
                }
                j = j xor bit
                if (i < j) {
                    val tr = re[i]; re[i] = re[j]; re[j] = tr
                    val ti = im[i]; im[i] = im[j]; im[j] = ti
                }
            }
            var len = 2
            while (len <= n) {
                val ang = -2.0 * PI / len
                val wLenRe = cos(ang)
                val wLenIm = sin(ang)
                var i = 0
                while (i < n) {
                    var wRe = 1.0
                    var wIm = 0.0
                    for (k in 0 until len / 2) {
                        val uRe = re[i + k]
                        val uIm = im[i + k]
                        val vRe = re[i + k + len / 2] * wRe - im[i + k + len / 2] * wIm
                        val vIm = re[i + k + len / 2] * wIm + im[i + k + len / 2] * wRe
                        re[i + k] = uRe + vRe
                        im[i + k] = uIm + vIm
                        re[i + k + len / 2] = uRe - vRe
                        im[i + k + len / 2] = uIm - vIm
                        val nextWRe = wRe * wLenRe - wIm * wLenIm
                        wIm = wRe * wLenIm + wIm * wLenRe
                        wRe = nextWRe
                    }
                    i += len
                }
                len = len shl 1
            }
        }
    }
}
