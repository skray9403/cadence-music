package com.cadence.music.playback

enum class BitPerfectStatus {
    DISABLED,
    UNSUPPORTED_OS,
    NO_USB_DAC,
    ACTIVE,
    FALLBACK_STANDARD,
}

interface UsbMixerAdapter {
    fun hasUsbDac(): Boolean
    fun applyBitPerfect(sampleRateHz: Int, encoding: Int, channelMask: Int): Boolean
    fun clearPreferredMixer()
}

/**
 * Pure-Kotlin policy and resilience guard for Android 14+ (API 34+) bit-perfect USB audio.
 * Ensures DAC rejection or mid-track USB disconnect falls back to standard AudioTrack without throwing.
 */
class BitPerfectUsbHelper(
    private val sdkInt: Int,
    private val adapter: UsbMixerAdapter,
) {
    @Volatile
    var lastStatus: BitPerfectStatus = BitPerfectStatus.DISABLED
        private set

    fun configureForFormat(
        sampleRateHz: Int,
        encoding: Int,
        channelMask: Int,
        enabled: Boolean,
    ): BitPerfectStatus {
        if (!enabled) {
            runCatching { adapter.clearPreferredMixer() }
            lastStatus = BitPerfectStatus.DISABLED
            return lastStatus
        }
        if (sdkInt < MIN_BIT_PERFECT_API) {
            lastStatus = BitPerfectStatus.UNSUPPORTED_OS
            return lastStatus
        }
        if (!adapter.hasUsbDac()) {
            lastStatus = BitPerfectStatus.NO_USB_DAC
            return lastStatus
        }
        val applied = runCatching {
            adapter.applyBitPerfect(sampleRateHz, encoding, channelMask)
        }.getOrElse {
            runCatching { adapter.clearPreferredMixer() }
            false
        }
        lastStatus = if (applied) {
            BitPerfectStatus.ACTIVE
        } else {
            runCatching { adapter.clearPreferredMixer() }
            BitPerfectStatus.FALLBACK_STANDARD
        }
        return lastStatus
    }

    fun onUsbDeviceDisconnected(): BitPerfectStatus {
        runCatching { adapter.clearPreferredMixer() }
        lastStatus = BitPerfectStatus.FALLBACK_STANDARD
        return lastStatus
    }

    companion object {
        const val MIN_BIT_PERFECT_API: Int = 34
    }
}
