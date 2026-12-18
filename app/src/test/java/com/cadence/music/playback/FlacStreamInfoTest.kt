package com.cadence.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlacStreamInfoTest {
    @Test
    fun parsesSampleRateAndBitDepthFromStreamInfo() {
        val header = ByteArray(42)
        header[0] = 'f'.code.toByte()
        header[1] = 'L'.code.toByte()
        header[2] = 'a'.code.toByte()
        header[3] = 'C'.code.toByte()
        header[4] = 0
        header[7] = 34

        val sampleRateHz = 96_000L
        val channelsMinusOne = 1L
        val bitDepthMinusOne = 23L
        val packed = (sampleRateHz shl 44) or
            (channelsMinusOne shl 41) or
            (bitDepthMinusOne shl 36)

        for (index in 0..7) {
            header[18 + index] = (packed ushr (56 - index * 8)).toByte()
        }

        val parsed = FlacStreamInfo.parse(header)
        assertEquals(96_000, parsed?.sampleRateHz)
        assertEquals(24, parsed?.bitDepth)
    }

    @Test
    fun rejectsNonFlacAndInvalidStreamInfo() {
        assertNull(FlacStreamInfo.parse(ByteArray(64)))

        val invalid = ByteArray(42)
        invalid[0] = 'f'.code.toByte()
        invalid[1] = 'L'.code.toByte()
        invalid[2] = 'a'.code.toByte()
        invalid[3] = 'C'.code.toByte()
        invalid[7] = 34
        assertNull(FlacStreamInfo.parse(invalid))
    }
}
