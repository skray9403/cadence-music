package com.cadence.music.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BitPerfectUsbHelperTest {

    @Test
    fun returnsUnsupportedBelowApi34() {
        val adapter = FakeUsbMixerAdapter(usbConnected = true, shouldSucceed = true)
        val helper = BitPerfectUsbHelper(sdkInt = 33, adapter = adapter)

        val status = helper.configureForFormat(
            sampleRateHz = 96_000,
            encoding = 22,
            channelMask = 12,
            enabled = true,
        )

        assertEquals(BitPerfectStatus.UNSUPPORTED_OS, status)
        assertEquals(0, adapter.applyCalls)
    }

    @Test
    fun fallsBackCleanlyWhenDacRejectsBitPerfect() {
        val adapter = FakeUsbMixerAdapter(usbConnected = true, throwOnApply = IllegalArgumentException("DAC rejected"))
        val helper = BitPerfectUsbHelper(sdkInt = 34, adapter = adapter)

        val status = helper.configureForFormat(
            sampleRateHz = 192_000,
            encoding = 22,
            channelMask = 12,
            enabled = true,
        )

        assertEquals(BitPerfectStatus.FALLBACK_STANDARD, status)
        assertTrue(adapter.clearCalls >= 1)
    }

    @Test
    fun activatesBitPerfectOnSupportedApi34UsbDac() {
        val adapter = FakeUsbMixerAdapter(usbConnected = true, shouldSucceed = true)
        val helper = BitPerfectUsbHelper(sdkInt = 34, adapter = adapter)

        val status = helper.configureForFormat(
            sampleRateHz = 96_000,
            encoding = 22,
            channelMask = 12,
            enabled = true,
        )

        assertEquals(BitPerfectStatus.ACTIVE, status)
        assertEquals(1, adapter.applyCalls)
    }

    @Test
    fun clearsMixerAndFallsBackOnUsbDisconnect() {
        val adapter = FakeUsbMixerAdapter(usbConnected = true, shouldSucceed = true)
        val helper = BitPerfectUsbHelper(sdkInt = 34, adapter = adapter)
        helper.configureForFormat(44_100, 2, 12, enabled = true)

        val status = helper.onUsbDeviceDisconnected()

        assertEquals(BitPerfectStatus.FALLBACK_STANDARD, status)
        assertEquals(1, adapter.clearCalls)
    }

    private class FakeUsbMixerAdapter(
        private val usbConnected: Boolean,
        private val shouldSucceed: Boolean = false,
        private val throwOnApply: Throwable? = null,
    ) : UsbMixerAdapter {
        var applyCalls = 0
        var clearCalls = 0

        override fun hasUsbDac(): Boolean = usbConnected
        override fun applyBitPerfect(sampleRateHz: Int, encoding: Int, channelMask: Int): Boolean {
            applyCalls++
            throwOnApply?.let { throw it }
            return shouldSucceed
        }
        override fun clearPreferredMixer() {
            clearCalls++
        }
    }
}
