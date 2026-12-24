package com.cadence.music.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class HiResSampleRateCapAudioProcessorTest {

    @Test
    fun passesStandardAnd192kHzUntouched() {
        assertEquals(1, HiResSampleRateCapAudioProcessor.computeDecimationFactor(44_100))
        assertEquals(1, HiResSampleRateCapAudioProcessor.computeDecimationFactor(96_000))
        assertEquals(1, HiResSampleRateCapAudioProcessor.computeDecimationFactor(192_000))
    }

    @Test
    fun decimates352kAnd384kToHalfRate() {
        assertEquals(2, HiResSampleRateCapAudioProcessor.computeDecimationFactor(352_800))
        assertEquals(2, HiResSampleRateCapAudioProcessor.computeDecimationFactor(384_000))
        assertEquals(192_000, 384_000 / HiResSampleRateCapAudioProcessor.computeDecimationFactor(384_000))
    }

    @Test
    fun decimates768kByFactorOfFour() {
        assertEquals(4, HiResSampleRateCapAudioProcessor.computeDecimationFactor(768_000))
    }
}
