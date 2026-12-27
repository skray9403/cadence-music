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
import androidx.core.content.ContextCompat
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
    val dacVolumeAvailable: Boolean = false,
    val dacVolumeMinDb: Float = -60f,
    val dacVolumeMaxDb: Float = 0f,
    val dacVolumeCurrentDb: Float = 0f,
)

class UsbAudioController(private val context: Context) {

    companion object {
        private const val ACTION_USB_PERMISSION = "com.cadence.music.USB_AUDIO_PERMISSION"
        private const val USB_SUBCLASS_AUDIO_STREAMING = 2
        private const val DAC_MEMORY_PREFS = "cadence_dac_memory"
        private const val NEW_DAC_SAFE_START_FRACTION = 0.40f
        private const val RECONNECT_DAC_SAFE_CAP_FRACTION = 0.60f
    }

    private fun dacMemoryKey(dev: UsbDevice): String = "dac_${dev.vendorId}_${dev.productId}_db"

    private fun loadSavedDacVolumeDb(dev: UsbDevice): Float? = runCatching {
        val prefs = appContext.getSharedPreferences(DAC_MEMORY_PREFS, Context.MODE_PRIVATE)
        val key = dacMemoryKey(dev)
        if (prefs.contains(key)) prefs.getFloat(key, Float.NaN).takeIf { !it.isNaN() } else null
    }.getOrNull()

    private fun saveDacVolumeDb(dev: UsbDevice, db: Float) {
        runCatching {
            appContext.getSharedPreferences(DAC_MEMORY_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putFloat(dacMemoryKey(dev), db)
                .apply()
        }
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
    @Volatile private var activeUacDevice: UsbDevice? = null
    private var uacConnection: UsbDeviceConnection? = null
    private var claimedInterface: UsbInterface? = null
    private var receiverRegistered = false
    private val usbIoExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "CadenceUsbIo").apply { isDaemon = true }
    }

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
                ContextCompat.registerReceiver(
                    appContext,
                    usbReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED,
                )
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
        usbIoExecutor.execute { claimUacHardwareInternal() }
    }

    private fun claimUacHardwareInternal() {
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
            val volSnap = try {
                val rawDesc = runCatching { conn.rawDescriptors }.getOrNull()
                val feat = rawDesc?.let { parseUacVolumeFeature(it) }
                activeUacFeature = feat
                if (feat != null) readUacVolume(conn, feat) else null
            } finally {
                // Release immediately after verifying descriptor & UAC control capability so ExoPlayer audio isn't silenced
                runCatching { conn.releaseInterface(streamingIf) }
                runCatching { conn.close() }
            }
            activeUacDevice = dev
            _state.update {
                it.copy(
                    uacExclusiveClaimed = true,
                    uacPermissionGranted = true,
                    dacVolumeAvailable = volSnap != null,
                    dacVolumeMinDb = volSnap?.first ?: it.dacVolumeMinDb,
                    dacVolumeMaxDb = volSnap?.second ?: it.dacVolumeMaxDb,
                    dacVolumeCurrentDb = volSnap?.third ?: it.dacVolumeCurrentDb,
                )
            }
            if (volSnap != null && volSnap.second > volSnap.first) {
                val (minDb, maxDb, curDb) = volSnap
                val span = maxDb - minDb
                val savedDb = loadSavedDacVolumeDb(dev)
                val targetSafeDb = if (savedDb != null) {
                    savedDb.coerceIn(minDb, minDb + span * RECONNECT_DAC_SAFE_CAP_FRACTION)
                } else {
                    val safeStartDb = minDb + span * NEW_DAC_SAFE_START_FRACTION
                    if (curDb > safeStartDb) safeStartDb else null
                }
                if (targetSafeDb != null && kotlin.math.abs(targetSafeDb - curDb) > 0.25f) {
                    setDacHardwareVolumeDb(targetSafeDb)
                }
            }
        } else {
            runCatching { conn.close() }
        }
    }

    private data class UacVolumeFeature(
        val unitId: Int,
        val controlInterface: Int,
        val isUac2: Boolean,
        val channels: List<Int>,
    )

    @Volatile private var activeUacFeature: UacVolumeFeature? = null

    /**
     * Adjusts the connected USB DAC's hardware Feature Unit attenuator in 1/256 dB steps
     * without scaling a single PCM sample in software.
     */
    fun setDacHardwareVolumeDb(targetDb: Float): Boolean {
        val manager = usbManager ?: return false
        val dev = activeUacDevice ?: findUsbAudioDevice() ?: return false
        val feat = activeUacFeature ?: return false
        if (!manager.hasPermission(dev)) return false
        val st = _state.value
        val clamped = targetDb.coerceIn(st.dacVolumeMinDb, st.dacVolumeMaxDb)
        if (Looper.myLooper() == Looper.getMainLooper()) {
            _state.update { it.copy(dacVolumeCurrentDb = clamped) }
            usbIoExecutor.execute { setDacHardwareVolumeDbBlocking(manager, dev, feat, clamped) }
            return true
        }
        return setDacHardwareVolumeDbBlocking(manager, dev, feat, clamped)
    }

    private fun setDacHardwareVolumeDbBlocking(
        manager: UsbManager,
        dev: UsbDevice,
        feat: UacVolumeFeature,
        clamped: Float,
    ): Boolean {
        val raw = (clamped * 256f).toInt().coerceIn(-32768, 32767)
        val payload = byteArrayOf((raw and 0xFF).toByte(), ((raw ushr 8) and 0xFF).toByte())

        val conn = runCatching { manager.openDevice(dev) }.getOrNull() ?: return false
        return try {
            val req = 0x01 // UAC1 SET_CUR / UAC2 CUR
            val reqType = 0x21 // Host-to-device | Class | Interface
            val index = (feat.unitId shl 8) or (feat.controlInterface and 0xFF)
            var ok = false
            for (ch in feat.channels) {
                val value = (0x02 shl 8) or (ch and 0xFF) // FU_VOLUME_CONTROL = 0x02
                val sent = conn.controlTransfer(reqType, req, value, index, payload, payload.size, 300)
                if (sent >= 0) ok = true
            }
            if (ok) {
                saveDacVolumeDb(dev, clamped)
                _state.update { it.copy(dacVolumeCurrentDb = clamped) }
            }
            ok
        } finally {
            runCatching { conn.close() }
        }
    }

    private fun readUacVolume(conn: UsbDeviceConnection, feat: UacVolumeFeature): Triple<Float, Float, Float>? = runCatching {
        val reqTypeIn = 0xA1 // Device-to-host | Class | Interface
        val index = (feat.unitId shl 8) or (feat.controlInterface and 0xFF)
        val ch = feat.channels.firstOrNull() ?: 0
        val value = (0x02 shl 8) or (ch and 0xFF)
        if (feat.isUac2) {
            val rangeBuf = ByteArray(14)
            val rLen = conn.controlTransfer(reqTypeIn, 0x02, value, index, rangeBuf, rangeBuf.size, 300)
            val curBuf = ByteArray(2)
            val cLen = conn.controlTransfer(reqTypeIn, 0x01, value, index, curBuf, curBuf.size, 300)
            if (rLen < 8 || cLen < 2) return@runCatching null
            val minDb = readS16LE(rangeBuf, 2) / 256f
            val maxDb = readS16LE(rangeBuf, 4) / 256f
            val curDb = readS16LE(curBuf, 0) / 256f
            if (maxDb <= minDb) null else Triple(minDb, maxDb, curDb.coerceIn(minDb, maxDb))
        } else {
            val minBuf = ByteArray(2)
            val maxBuf = ByteArray(2)
            val curBuf = ByteArray(2)
            val rMin = conn.controlTransfer(reqTypeIn, 0x82, value, index, minBuf, 2, 300)
            val rMax = conn.controlTransfer(reqTypeIn, 0x83, value, index, maxBuf, 2, 300)
            val rCur = conn.controlTransfer(reqTypeIn, 0x81, value, index, curBuf, 2, 300)
            if (rMin < 2 || rMax < 2 || rCur < 2) return@runCatching null
            val minDb = readS16LE(minBuf, 0) / 256f
            val maxDb = readS16LE(maxBuf, 0) / 256f
            val curDb = readS16LE(curBuf, 0) / 256f
            if (maxDb <= minDb) null else Triple(minDb, maxDb, curDb.coerceIn(minDb, maxDb))
        }
    }.getOrNull()

    private fun readS16LE(buf: ByteArray, offset: Int): Int {
        val lo = buf[offset].toInt() and 0xFF
        val hi = buf[offset + 1].toInt()
        return (hi shl 8) or lo
    }

    /**
     * Parses raw USB Audio Control descriptors (UAC1 & UAC2) to find a playback Feature Unit
     * exposing a hardware volume control, skipping microphone/capture units.
     */
    private fun parseUacVolumeFeature(raw: ByteArray): UacVolumeFeature? {
        var offset = 0
        var inAudioControl = false
        var controlInterface = 0
        var isUac2 = false
        while (offset + 2 <= raw.size) {
            val len = raw[offset].toInt() and 0xFF
            if (len < 2 || offset + len > raw.size) break
            val descType = raw[offset + 1].toInt() and 0xFF
            if (descType == 0x04 && len >= 9) { // Interface Descriptor
                val ifNum = raw[offset + 2].toInt() and 0xFF
                val ifClass = raw[offset + 5].toInt() and 0xFF
                val ifSub = raw[offset + 6].toInt() and 0xFF
                val ifProto = raw[offset + 7].toInt() and 0xFF
                inAudioControl = (ifClass == UsbConstants.USB_CLASS_AUDIO && ifSub == 0x01)
                if (inAudioControl) {
                    controlInterface = ifNum
                    isUac2 = (ifProto == 0x20)
                }
            } else if (inAudioControl && descType == 0x24 && len >= 7) { // CS_INTERFACE
                val subType = raw[offset + 2].toInt() and 0xFF
                if (subType == 0x06) { // FEATURE_UNIT
                    val unitId = raw[offset + 3].toInt() and 0xFF
                    if (isUac2 && len >= 10) {
                        val masterControls = readU32LE(raw, offset + 5)
                        if (((masterControls ushr 2) and 0x03) == 0x03) {
                            return UacVolumeFeature(unitId, controlInterface, true, listOf(0))
                        }
                        if (len >= 18) {
                            val ch1 = readU32LE(raw, offset + 9)
                            val ch2 = readU32LE(raw, offset + 13)
                            if (((ch1 ushr 2) and 0x03) == 0x03 && ((ch2 ushr 2) and 0x03) == 0x03) {
                                return UacVolumeFeature(unitId, controlInterface, true, listOf(1, 2))
                            }
                        }
                    } else if (!isUac2 && len >= 8) {
                        val controlSize = (raw[offset + 5].toInt() and 0xFF).coerceAtLeast(1)
                        val master = raw[offset + 6].toInt() and 0xFF
                        if ((master and 0x02) != 0) {
                            return UacVolumeFeature(unitId, controlInterface, false, listOf(0))
                        }
                        if (offset + 6 + controlSize * 2 < offset + len) {
                            val ch1 = raw[offset + 6 + controlSize].toInt() and 0xFF
                            val ch2 = raw[offset + 6 + controlSize * 2].toInt() and 0xFF
                            if ((ch1 and 0x02) != 0 && (ch2 and 0x02) != 0) {
                                return UacVolumeFeature(unitId, controlInterface, false, listOf(1, 2))
                            }
                        }
                    }
                }
            }
            offset += len
        }
        return null
    }

    private fun readU32LE(buf: ByteArray, offset: Int): Int {
        return (buf[offset].toInt() and 0xFF) or
            ((buf[offset + 1].toInt() and 0xFF) shl 8) or
            ((buf[offset + 2].toInt() and 0xFF) shl 16) or
            ((buf[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun releaseUacHardware() {
        claimedInterface?.let { iface -> runCatching { uacConnection?.releaseInterface(iface) } }
        claimedInterface = null
        runCatching { uacConnection?.close() }
        uacConnection = null
        activeUacFeature = null
        activeUacDevice = null
        _state.update {
            it.copy(
                uacExclusiveClaimed = false,
                dacVolumeAvailable = false,
            )
        }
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
