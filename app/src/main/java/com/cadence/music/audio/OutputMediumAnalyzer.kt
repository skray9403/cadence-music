package com.cadence.music.audio

import android.Manifest
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothCodecConfig
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class OutputMediumKind {
    USB_DAC,
    WIRED_ANALOG,
    BT_HI_RES,   // LDAC, LHDC, aptX HD, aptX Adaptive, aptX Lossless
    BT_APTX,     // Standard aptX
    BT_AAC,      // Bluetooth AAC
    BT_SBC,      // Bluetooth SBC
    SPEAKER,
}

@Immutable
data class OutputMediumSnapshot(
    val kind: OutputMediumKind = OutputMediumKind.SPEAKER,
    val deviceName: String = "Phone speaker",
    val codecName: String = "PCM",
    val sampleRateHz: Int = 48_000,
    val recommendedCeiling: String = "HIGH",
    val optimizationHint: String = "Balanced for speaker",
) {
    val summaryLabel: String
        get() = when (kind) {
            OutputMediumKind.USB_DAC -> "$deviceName · USB Lossless"
            OutputMediumKind.WIRED_ANALOG -> "$deviceName · Wired Lossless"
            OutputMediumKind.BT_HI_RES,
            OutputMediumKind.BT_APTX,
            OutputMediumKind.BT_AAC,
            OutputMediumKind.BT_SBC -> "$deviceName · $codecName (${sampleRateHz / 1000} kHz)"
            OutputMediumKind.SPEAKER -> "Phone speaker"
        }
}

/**
 * Inspects active Android audio output hardware and Bluetooth A2DP codec status
 * to optimize source selection and quality ceiling per output medium.
 */
object OutputMediumAnalyzer {
    private val _snapshot = MutableStateFlow(OutputMediumSnapshot())
    val snapshot: StateFlow<OutputMediumSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var a2dpProxy: BluetoothA2dp? = null

    @Volatile
    private var started = false

    fun start(context: Context) {
        val appCtx = context.applicationContext
        if (started) {
            refresh(appCtx)
            return
        }
        started = true
        val am = appCtx.getSystemService(AudioManager::class.java)
        runCatching {
            am?.registerAudioDeviceCallback(
                object : AudioDeviceCallback() {
                    override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                        refresh(appCtx)
                    }

                    override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                        refresh(appCtx)
                    }
                },
                Handler(Looper.getMainLooper()),
            )
        }
        bindBluetoothProxy(appCtx)
        refresh(appCtx)
    }

    private fun bindBluetoothProxy(context: Context) {
        if (!hasBtConnectPermission(context)) return
        val bm = context.getSystemService(BluetoothManager::class.java) ?: return
        val adapter: BluetoothAdapter = bm.adapter ?: return
        runCatching {
            adapter.getProfileProxy(
                context,
                object : BluetoothProfile.ServiceListener {
                    override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                        if (profile == BluetoothProfile.A2DP) {
                            a2dpProxy = proxy as? BluetoothA2dp
                            refresh(context)
                        }
                    }

                    override fun onServiceDisconnected(profile: Int) {
                        if (profile == BluetoothProfile.A2DP) {
                            a2dpProxy = null
                            refresh(context)
                        }
                    }
                },
                BluetoothProfile.A2DP,
            )
        }
    }

    private fun hasBtConnectPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT,
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun refresh(context: Context): OutputMediumSnapshot {
        val am = context.getSystemService(AudioManager::class.java)
        val devices = am?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()

        val usbDev = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        if (usbDev != null) {
            val maxSr = usbDev.sampleRates.maxOrNull()?.takeIf { it > 0 } ?: 96_000
            val snap = OutputMediumSnapshot(
                kind = OutputMediumKind.USB_DAC,
                deviceName = usbDev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "USB Audio",
                codecName = "USB PCM",
                sampleRateHz = maxSr,
                recommendedCeiling = "LOSSLESS",
                optimizationHint = "Auto-Lossless for USB DAC",
            )
            _snapshot.value = snap
            return snap
        }

        val wiredDev = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_LINE_ANALOG ||
                it.type == AudioDeviceInfo.TYPE_AUX_LINE
        }
        if (wiredDev != null) {
            val maxSr = wiredDev.sampleRates.maxOrNull()?.takeIf { it > 0 } ?: 48_000
            val snap = OutputMediumSnapshot(
                kind = OutputMediumKind.WIRED_ANALOG,
                deviceName = wiredDev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Wired Headphones",
                codecName = "Analog",
                sampleRateHz = maxSr,
                recommendedCeiling = "LOSSLESS",
                optimizationHint = "Auto-Lossless for wired output",
            )
            _snapshot.value = snap
            return snap
        }

        val btDev = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        if (btDev != null) {
            val devName = btDev.productName?.toString()?.takeIf { it.isNotBlank() } ?: "Bluetooth Audio"
            val detected = detectBluetoothCodec(context, btDev)
            _snapshot.value = detected.copy(deviceName = devName)
            return _snapshot.value
        }

        val speakerSnap = OutputMediumSnapshot(
            kind = OutputMediumKind.SPEAKER,
            deviceName = "Phone speaker",
            codecName = "PCM",
            sampleRateHz = 48_000,
            recommendedCeiling = "HIGH",
            optimizationHint = "Balanced for speaker",
        )
        _snapshot.value = speakerSnap
        return speakerSnap
    }

    @Suppress("DEPRECATION")
    private fun detectBluetoothCodec(context: Context, device: AudioDeviceInfo): OutputMediumSnapshot {
        // 1. Try BluetoothA2dp.getCodecStatus when BLUETOOTH_CONNECT is granted
        if (hasBtConnectPermission(context)) {
            val proxy = a2dpProxy
            if (proxy != null) {
                val cfg: BluetoothCodecConfig? = runCatching {
                    val activeBt = proxy.connectedDevices.firstOrNull()
                    if (activeBt != null) {
                        val statusMethod = proxy.javaClass.getMethod("getCodecStatus", android.bluetooth.BluetoothDevice::class.java)
                        val status = statusMethod.invoke(proxy, activeBt)
                        val cfgMethod = status?.javaClass?.getMethod("getCodecConfig")
                        cfgMethod?.invoke(status) as? BluetoothCodecConfig
                    } else null
                }.getOrNull()

                if (cfg != null) {
                    val srHz = when (cfg.sampleRate) {
                        BluetoothCodecConfig.SAMPLE_RATE_96000 -> 96_000
                        BluetoothCodecConfig.SAMPLE_RATE_88200 -> 88_200
                        BluetoothCodecConfig.SAMPLE_RATE_48000 -> 48_000
                        else -> 44_100
                    }
                    return when (cfg.codecType) {
                        BluetoothCodecConfig.SOURCE_CODEC_TYPE_LDAC -> OutputMediumSnapshot(
                            kind = OutputMediumKind.BT_HI_RES,
                            codecName = "LDAC",
                            sampleRateHz = srHz,
                            recommendedCeiling = "LOSSLESS",
                            optimizationHint = "Hi-Res Lossless for LDAC",
                        )
                        BluetoothCodecConfig.SOURCE_CODEC_TYPE_APTX_HD -> OutputMediumSnapshot(
                            kind = OutputMediumKind.BT_HI_RES,
                            codecName = "aptX HD",
                            sampleRateHz = srHz,
                            recommendedCeiling = "LOSSLESS",
                            optimizationHint = "Lossless for aptX HD",
                        )
                        BluetoothCodecConfig.SOURCE_CODEC_TYPE_APTX -> OutputMediumSnapshot(
                            kind = OutputMediumKind.BT_APTX,
                            codecName = "aptX",
                            sampleRateHz = srHz,
                            recommendedCeiling = "LOSSLESS",
                            optimizationHint = "CD / High quality for aptX",
                        )
                        BluetoothCodecConfig.SOURCE_CODEC_TYPE_AAC -> OutputMediumSnapshot(
                            kind = OutputMediumKind.BT_AAC,
                            codecName = "AAC",
                            sampleRateHz = srHz,
                            recommendedCeiling = "HIGH",
                            optimizationHint = "AAC-matched source",
                        )
                        BluetoothCodecConfig.SOURCE_CODEC_TYPE_SBC -> OutputMediumSnapshot(
                            kind = OutputMediumKind.BT_SBC,
                            codecName = "SBC",
                            sampleRateHz = srHz,
                            recommendedCeiling = "HIGH",
                            optimizationHint = "Optimized for SBC",
                        )
                        else -> {
                            // Covers OEM codecs like LHDC / LLAC / LC3 / Opus (codecType >= 5)
                            val isHiResRate = srHz >= 88_200 || device.sampleRates.any { it >= 88_200 }
                            if (isHiResRate) {
                                OutputMediumSnapshot(
                                    kind = OutputMediumKind.BT_HI_RES,
                                    codecName = "LHDC / Hi-Res BT",
                                    sampleRateHz = srHz,
                                    recommendedCeiling = "LOSSLESS",
                                    optimizationHint = "Hi-Res Lossless for wireless",
                                )
                            } else {
                                OutputMediumSnapshot(
                                    kind = OutputMediumKind.BT_AAC,
                                    codecName = "Bluetooth",
                                    sampleRateHz = srHz,
                                    recommendedCeiling = "HIGH",
                                    optimizationHint = "Optimized for wireless",
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Fallback heuristic using AudioDeviceInfo sampleRates when BluetoothA2dp proxy isn't permitted
        val maxRate = device.sampleRates.maxOrNull()?.takeIf { it > 0 } ?: 48_000
        return if (maxRate >= 88_200) {
            OutputMediumSnapshot(
                kind = OutputMediumKind.BT_HI_RES,
                codecName = "LDAC / LHDC",
                sampleRateHz = maxRate,
                recommendedCeiling = "LOSSLESS",
                optimizationHint = "Hi-Res Lossless for wireless",
            )
        } else {
            OutputMediumSnapshot(
                kind = OutputMediumKind.BT_AAC,
                codecName = if (maxRate == 44_100) "AAC / SBC" else "Bluetooth",
                sampleRateHz = maxRate,
                recommendedCeiling = "HIGH",
                optimizationHint = "Balanced for wireless",
            )
        }
    }
}
