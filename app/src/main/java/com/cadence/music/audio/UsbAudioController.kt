package com.cadence.music.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

@Immutable
data class UsbAudioState(
    val connectedDeviceName: String? = null,
    val isBitPerfectActive: Boolean = false,
    val activeSampleRateHz: Int? = null,
    val supportsBitPerfectApi: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE,
)

class UsbAudioController(context: Context) {

    private val audioManager = context.applicationContext.getSystemService(AudioManager::class.java)
    private val mediaAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val _state = MutableStateFlow(UsbAudioState())
    val state: StateFlow<UsbAudioState> = _state.asStateFlow()

    @Volatile private var directEnabled: Boolean = false

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refresh(directEnabled)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            refresh(directEnabled)
        }
    }

    fun start(enabled: Boolean) {
        directEnabled = enabled
        runCatching {
            audioManager?.registerAudioDeviceCallback(callback, Handler(Looper.getMainLooper()))
        }
        refresh(enabled)
    }

    fun setDirectEnabled(enabled: Boolean) {
        directEnabled = enabled
        refresh(enabled)
    }

    fun stop() {
        runCatching { audioManager?.unregisterAudioDeviceCallback(callback) }
    }

    private fun refresh(enabled: Boolean) {
        val manager = audioManager ?: return
        val usbDevice = manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }

        if (usbDevice == null) {
            _state.update {
                it.copy(
                    connectedDeviceName = null,
                    isBitPerfectActive = false,
                    activeSampleRateHz = null,
                )
            }
            return
        }

        val name = usbDevice.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB Audio DAC"
        var bitPerfectActive = false
        var activeRate: Int? = usbDevice.sampleRates.maxOrNull()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                if (enabled) {
                    val supported = manager.getSupportedMixerAttributes(usbDevice)
                    val best = supported
                        .filter { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
                        .maxByOrNull { it.format.sampleRate }
                    if (best != null) {
                        val ok = manager.setPreferredMixerAttributes(mediaAttributes, usbDevice, best)
                        bitPerfectActive = ok
                        activeRate = best.format.sampleRate
                    } else {
                        val fallbackFormat = AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(48000)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                        val req = AudioMixerAttributes.Builder(fallbackFormat)
                            .setMixerBehavior(AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT)
                            .build()
                        bitPerfectActive = manager.setPreferredMixerAttributes(mediaAttributes, usbDevice, req)
                    }
                } else {
                    manager.clearPreferredMixerAttributes(mediaAttributes, usbDevice)
                    bitPerfectActive = false
                }
            }
        }

        _state.update {
            it.copy(
                connectedDeviceName = name,
                isBitPerfectActive = bitPerfectActive,
                activeSampleRateHz = activeRate,
            )
        }
    }
}
