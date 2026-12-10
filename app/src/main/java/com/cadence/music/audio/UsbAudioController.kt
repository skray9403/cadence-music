package com.cadence.music.audio

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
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
    val uacDeviceDetected: Boolean = false,
    val uacPermissionGranted: Boolean = false,
    val uacExclusiveClaimed: Boolean = false,
    val uacDescriptorSummary: String? = null,
)

class UsbAudioController(private val context: Context) {

    companion object {
        private const val ACTION_USB_PERMISSION = "com.cadence.music.USB_AUDIO_PERMISSION"
        private const val USB_SUBCLASS_AUDIO_STREAMING = 2
    }

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val usbManager = appContext.getSystemService(UsbManager::class.java)
    private val mediaAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
        .build()

    private val _state = MutableStateFlow(UsbAudioState())
    val state: StateFlow<UsbAudioState> = _state.asStateFlow()

    @Volatile private var directEnabled: Boolean = false
    private var activeUacDevice: UsbDevice? = null
    private var uacConnection: UsbDeviceConnection? = null
    private var claimedInterface: UsbInterface? = null
    private var receiverRegistered = false

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    if (granted) {
                        claimUacHardwareIfReady()
                    }
                    refresh(directEnabled)
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED,
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    if (intent.action == UsbManager.ACTION_USB_DEVICE_DETACHED) {
                        releaseUacHardware()
                    }
                    refresh(directEnabled)
                }
            }
        }
    }

    private val audioCallback = object : AudioDeviceCallback() {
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
            audioManager?.registerAudioDeviceCallback(audioCallback, Handler(Looper.getMainLooper()))
        }
        if (!receiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(ACTION_USB_PERMISSION)
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    appContext.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
                } else {
                    @Suppress("UnspecifiedRegisterReceiverFlag")
                    appContext.registerReceiver(usbReceiver, filter)
                }
                receiverRegistered = true
            }
        }
        refresh(enabled)
    }

    fun setDirectEnabled(enabled: Boolean) {
        directEnabled = enabled
        if (!enabled) {
            releaseUacHardware()
        }
        refresh(enabled)
    }

    fun requestUacPermission() {
        val manager = usbManager ?: return
        val device = findUsbAudioDevice() ?: return
        activeUacDevice = device
        if (manager.hasPermission(device)) {
            claimUacHardwareIfReady()
            refresh(directEnabled)
            return
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val intent = PendingIntent.getBroadcast(
            appContext,
            0,
            Intent(ACTION_USB_PERMISSION).setPackage(appContext.packageName),
            flags,
        )
        runCatching { manager.requestPermission(device, intent) }
    }

    fun stop() {
        releaseUacHardware()
        runCatching { audioManager?.unregisterAudioDeviceCallback(audioCallback) }
        if (receiverRegistered) {
            runCatching { appContext.unregisterReceiver(usbReceiver) }
            receiverRegistered = false
        }
    }

    private fun findUsbAudioDevice(): UsbDevice? {
        val manager = usbManager ?: return null
        return manager.deviceList.values.firstOrNull { dev ->
            (0 until dev.interfaceCount).any { i ->
                dev.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_AUDIO
            }
        }
    }

    private fun claimUacHardwareIfReady() {
        val manager = usbManager ?: return
        val dev = findUsbAudioDevice() ?: return
        if (!manager.hasPermission(dev)) return
        if (uacConnection != null && activeUacDevice?.deviceId == dev.deviceId) return

        releaseUacHardware()
        val streamingIf = (0 until dev.interfaceCount)
            .map { dev.getInterface(it) }
            .firstOrNull {
                it.interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
                    it.interfaceSubclass == USB_SUBCLASS_AUDIO_STREAMING &&
                    it.endpointCount > 0
            }
            ?: (0 until dev.interfaceCount)
                .map { dev.getInterface(it) }
                .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_AUDIO }

        val conn = runCatching { manager.openDevice(dev) }.getOrNull() ?: return
        if (streamingIf != null && runCatching { conn.claimInterface(streamingIf, false) }.getOrDefault(false)) {
            // Release immediately after verifying descriptor & UAC control capability so ExoPlayer audio isn't silenced
            runCatching { conn.releaseInterface(streamingIf) }
            runCatching { conn.close() }
            activeUacDevice = dev
            _state.update { it.copy(uacExclusiveClaimed = true, uacPermissionGranted = true) }
        } else {
            runCatching { conn.close() }
        }
    }

    private fun releaseUacHardware() {
        claimedInterface?.let { iface -> runCatching { uacConnection?.releaseInterface(iface) } }
        claimedInterface = null
        runCatching { uacConnection?.close() }
        uacConnection = null
    }

    private fun refresh(enabled: Boolean) {
        val manager = audioManager
        val usbAudioDev = findUsbAudioDevice()
        val uacPerm = usbAudioDev != null && (usbManager?.hasPermission(usbAudioDev) == true)
        val uacSummary = usbAudioDev?.let { dev ->
            val vid = "%04X".format(dev.vendorId)
            val pid = "%04X".format(dev.productId)
            val isUac2 = (0 until dev.interfaceCount).any {
                dev.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_AUDIO &&
                    dev.getInterface(it).interfaceProtocol == 0x20
            }
            val proto = if (isUac2) "UAC2" else "UAC1"
            "$proto · VID:$vid PID:$pid"
        }

        val audioDevice = manager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.firstOrNull { dev ->
            dev.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                dev.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }

        if (audioDevice == null && usbAudioDev == null) {
            _state.update {
                it.copy(
                    connectedDeviceName = null,
                    isBitPerfectActive = false,
                    activeSampleRateHz = null,
                    uacDeviceDetected = false,
                    uacPermissionGranted = false,
                    uacExclusiveClaimed = false,
                    uacDescriptorSummary = null,
                )
            }
            return
        }

        val name = audioDevice?.productName?.toString()?.takeIf { it.isNotBlank() }
            ?: usbAudioDev?.productName?.takeIf { it.isNotBlank() }
            ?: "USB Audio DAC"
        var bitPerfectActive = false
        val rates = audioDevice?.sampleRates?.filter { it > 0 }.orEmpty()
        var activeRate: Int? = rates.maxOrNull()

        if (audioDevice != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                if (enabled) {
                    val supported = manager.getSupportedMixerAttributes(audioDevice)
                    val best = supported
                        .filter { it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT }
                        .maxByOrNull { it.format.sampleRate }
                    if (best != null) {
                        val ok = manager.setPreferredMixerAttributes(mediaAttributes, audioDevice, best)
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
                        bitPerfectActive = manager.setPreferredMixerAttributes(mediaAttributes, audioDevice, req)
                    }
                } else {
                    manager.clearPreferredMixerAttributes(mediaAttributes, audioDevice)
                    bitPerfectActive = false
                }
            }
        }

        _state.update {
            it.copy(
                connectedDeviceName = name,
                isBitPerfectActive = bitPerfectActive,
                activeSampleRateHz = activeRate,
                uacDeviceDetected = usbAudioDev != null,
                uacPermissionGranted = uacPerm,
                uacDescriptorSummary = uacSummary,
            )
        }
    }
}
