package com.cadence.music.nectar

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ext.SdkExtensions
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import com.cadence.music.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.Inet6Address
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

enum class NectarPlatform(val label: String) {
    ANDROID("Android"),
    WINDOWS("Windows"),
    LINUX("Linux"),
    TIZEN("TV"),
    UNKNOWN("Device");

    companion object {
        fun fromOrdinal(ord: Int): NectarPlatform = entries.getOrElse(ord) { UNKNOWN }
    }
}

@Immutable
data class NectarPairedDevice(
    val deviceId: String,
    val displayName: String,
    val platform: NectarPlatform = NectarPlatform.LINUX,
    val lanHost: String = "",
    val lanPort: Int = 0,
    val btAddress: String = "",
    val relayEndpoint: String = "",
    val pairingToken: String = "",
)

@Immutable
data class NectarPeer(
    val deviceId: String,
    val displayName: String,
    val platform: NectarPlatform,
    val host: String,
    val port: Int,
    val transportLabel: String = "Wi-Fi · LAN",
    val isManual: Boolean = false,
    val isPaired: Boolean = false,
    val btAddress: String? = null,
    val relayEndpoint: String? = null,
    val pairingToken: String? = null,
)

@Immutable
data class NectarLinkUiState(
    val deviceName: String = "",
    val localEndpoint: String = "",
    val localPairingUri: String = "",
    val mobileDataEnabled: Boolean = false,
    val isScanning: Boolean = false,
    val peers: List<NectarPeer> = emptyList(),
    val pairedDevices: List<NectarPairedDevice> = emptyList(),
    val activePeer: NectarPeer? = null,
    val remoteVolume: Float = 1f,
    val remoteControllingUs: String? = null,
    val transferringDeviceId: String? = null,
    val lastError: String? = null,
)

data class IncomingHandoff(
    val controllerName: String,
    val activeVideoId: String,
    val positionMs: Long,
    val isPlaying: Boolean,
    val queue: List<Track>,
)

data class RemotePlaybackState(
    val activeVideoId: String? = null,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val volume: Float = 1f,
    val title: String? = null,
    val artist: String? = null,
)

class NectarLinkManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onIncomingHandoff: (IncomingHandoff) -> Unit,
    private val onIncomingCommand: (action: String, positionMs: Long?, volume: Float?) -> Unit,
    private val getLocalPlaybackState: () -> RemotePlaybackState = { RemotePlaybackState() },
    private val onRemoteStateSync: (RemotePlaybackState) -> Unit = {},
) {
    companion object {
        const val MDNS_SERVICE_TYPE = "_nectarcast._udp."
        val NECTAR_BT_SPP_UUID: UUID = UUID.fromString("a8d7e910-4b2c-4f3a-9c1d-7e6f5a4b3c2d")
        private const val MAX_FRAME_BYTES = 512 * 1024
        private const val MAX_CONCURRENT_CLIENTS = 16
        private const val STATUS_POLL_INTERVAL_MS = 2_500L
        private const val KEY_PAIRED_DEVICES = "paired_devices_json"
        private const val KEY_MOBILE_DATA = "mobile_data_enabled"
        private const val KEY_PAIRING_TOKEN = "local_pairing_token"
    }

    private val prefs = context.applicationContext.getSharedPreferences("nectarcast_id", Context.MODE_PRIVATE)
    private val nsd: NsdManager? = context.getSystemService(NsdManager::class.java)
    private val peersMap = ConcurrentHashMap<String, NectarPeer>()
    private val pairedMap = ConcurrentHashMap<String, NectarPairedDevice>()
    private val transferSeq = AtomicLong(System.currentTimeMillis())
    private val stateVersion = AtomicLong(1L)
    private val discoveryLock = Any()
    private val clientSemaphore = Semaphore(MAX_CONCURRENT_CLIENTS)

    private val legacyResolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val legacyResolving = AtomicBoolean(false)
    private val serviceInfoCallbacks = ConcurrentHashMap<String, Any>()

    val deviceId: String by lazy {
        prefs.getString("device_id", null) ?: randomHex(16)
            .also { prefs.edit().putString("device_id", it).apply() }
    }

    val isNativeCoreLoaded: Boolean
        get() = NectarCoreJni.isAvailable

    val v2IdentityJson: String? by lazy {
        prefs.getString("v2_identity_json", null) ?: run {
            if (!NectarCoreJni.isAvailable) return@run null
            runCatching { NectarCoreJni.nativeGenerateIdentity(deviceName) }
                .getOrNull()
                ?.takeIf { it.isNotBlank() }
                ?.also { prefs.edit().putString("v2_identity_json", it).apply() }
        }
    }

    fun computeNativeClockSample(t1Us: Long, t2Us: Long, t3Us: Long, t4Us: Long): Pair<Long, Long>? {
        if (!NectarCoreJni.isAvailable) return null
        return runCatching {
            val obj = JSONObject(NectarCoreJni.nativeClockComputeSample(t1Us, t2Us, t3Us, t4Us))
            obj.getLong("rttUs") to obj.getLong("offsetUs")
        }.getOrNull()
    }

    val localPairingToken: String by lazy {
        prefs.getString(KEY_PAIRING_TOKEN, null) ?: randomHex(16)
            .also { prefs.edit().putString(KEY_PAIRING_TOKEN, it).apply() }
    }

    val deviceName: String
        get() = prefs.getString("device_name", null)
            ?: "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".trim()

    private val _state = MutableStateFlow(
        NectarLinkUiState(
            deviceName = deviceName,
            mobileDataEnabled = prefs.getBoolean(KEY_MOBILE_DATA, false),
        ),
    )
    val state: StateFlow<NectarLinkUiState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var btServerSocket: BluetoothServerSocket? = null
    private var serverJob: Job? = null
    private var btServerJob: Job? = null
    private var statusSyncJob: Job? = null
    private var regListener: NsdManager.RegistrationListener? = null
    private var discListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile private var activeControllerDeviceId: String? = null
    private val validVideoIdRegex = Regex("^[A-Za-z0-9_-]{6,16}$")
    private val trustedArtHosts = listOf("ytimg.com", "ggpht.com", "googleusercontent.com", "mzstatic.com")

    init {
        loadPairedDevices()
        publishPeers()
    }

    private fun randomHex(bytes: Int): String = ByteArray(bytes)
        .also { SecureRandom().nextBytes(it) }
        .joinToString("") { "%02x".format(it) }

    private fun constantTimeTokenEquals(provided: String, expected: String): Boolean {
        if (provided.isBlank() || expected.isBlank()) return false
        return MessageDigest.isEqual(
            provided.toByteArray(Charsets.UTF_8),
            expected.toByteArray(Charsets.UTF_8),
        )
    }

    private fun hasBluetoothConnectPermission(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT,
            ) == PackageManager.PERMISSION_GRANTED
    }

    private fun isTrustedLocalOrTailscale(addr: InetAddress): Boolean {
        if (addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress) return true
        val bytes = addr.address
        if (addr is Inet4Address && bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            // Tailscale / CGNAT 100.64.0.0/10
            if (b0 == 100 && (b1 and 0xC0) == 64) return true
        }
        if (addr is Inet6Address && bytes.size == 16) {
            val b0 = bytes[0].toInt() and 0xFF
            // IPv6 Unique Local Address fc00::/7
            if ((b0 and 0xFE) == 0xFC) return true
        }
        return false
    }

    private fun sanitizeArtUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return null
        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = uri.host?.lowercase() ?: return null
        return if (trustedArtHosts.any { host == it || host.endsWith(".$it") }) trimmed else null
    }

    fun start() {
        if (serverJob?.isActive == true) return
        serverJob = scope.launch(Dispatchers.IO) {
            val server = runCatching { ServerSocket(0) }.getOrNull() ?: return@launch
            serverSocket = server
            val port = server.localPort
            val ip = findLanIpv4()
            val endpoint = if (ip != null) "$ip:$port" else "Port $port"
            val pairingUri = buildPairingUri(ip ?: "0.0.0.0", port)
            _state.update {
                it.copy(
                    deviceName = deviceName,
                    localEndpoint = endpoint,
                    localPairingUri = pairingUri,
                )
            }
            registerMdns(port)
            startDiscovery()
            scanBluetoothBondedPeers()
            startBluetoothRfcommServer()

            while (isActive && !server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                if (!clientSemaphore.tryAcquire()) {
                    runCatching { client.close() }
                    continue
                }
                launch(Dispatchers.IO) {
                    try {
                        handleTcpClient(client)
                    } finally {
                        clientSemaphore.release()
                    }
                }
            }
        }
    }

    fun rescan() {
        if (serverJob?.isActive != true) {
            start()
            return
        }
        stopDiscovery()
        val manualPeers = peersMap.values.filter { it.isManual }
        peersMap.clear()
        manualPeers.forEach { peersMap[it.deviceId] = it }
        scanBluetoothBondedPeers()
        publishPeers()
        _state.update { it.copy(lastError = null) }
        startDiscovery()
    }

    fun stop() {
        stopStatusSync()
        stopDiscovery()
        regListener?.let { l -> runCatching { nsd?.unregisterService(l) } }
        regListener = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { btServerSocket?.close() }
        btServerSocket = null
        serverJob?.cancel()
        serverJob = null
        btServerJob?.cancel()
        btServerJob = null
    }

    fun setMobileDataEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MOBILE_DATA, enabled).apply()
        _state.update { it.copy(mobileDataEnabled = enabled) }
        publishPeers()
    }

    private fun buildPairingUri(host: String, port: Int): String {
        val encName = Uri.encode(deviceName)
        return "nectar://$deviceId@$host:$port?name=$encName&token=$localPairingToken"
    }

    /**
     * Parses a pairing URI from nectarcast-gnome or another Cadence device:
     * nectar://<deviceId>@<host>:<port>?name=<name>&bt=<MAC>&relay=<host:port>&token=<token>&plat=2
     */
    fun pairFromUri(rawInput: String): String? {
        val cleaned = rawInput.trim()
        if (cleaned.isBlank()) return "Paste a pairing link (nectar://...) or host:port"
        val uri = if (cleaned.startsWith("nectar://", ignoreCase = true)) {
            runCatching { Uri.parse(cleaned) }.getOrNull()
                ?: return "Invalid NectarCast pairing link"
        } else {
            val parts = cleaned.split(":")
            val host = parts.getOrNull(0)?.trim().orEmpty()
            val port = parts.getOrNull(1)?.trim()?.toIntOrNull()
            if (host.isBlank() || port == null || port !in 1..65535) {
                return "Enter nectar://... or host:port (e.g. 192.168.1.42:41234)"
            }
            Uri.parse("nectar://paired-$host-$port@$host:$port?name=${Uri.encode("NectarCast ($host)")}")
        }

        val id = uri.userInfo?.trim().takeIf { !it.isNullOrBlank() }
            ?: "paired-${uri.host}-${uri.port}"
        val host = uri.host?.trim().orEmpty()
        val port = uri.port.takeIf { it in 1..65535 } ?: 0
        val name = uri.getQueryParameter("name")?.trim().takeIf { !it.isNullOrBlank() }
            ?: "NectarCast ($host)"
        val bt = uri.getQueryParameter("bt")?.trim().orEmpty()
        val relay = uri.getQueryParameter("relay")?.trim().orEmpty()
        val token = uri.getQueryParameter("token")?.trim().orEmpty()
        val platOrd = uri.getQueryParameter("plat")?.toIntOrNull() ?: NectarPlatform.LINUX.ordinal

        if (host.isBlank() && bt.isBlank() && relay.isBlank()) {
            return "Pairing link has no LAN, Bluetooth, or Relay endpoint"
        }

        val device = NectarPairedDevice(
            deviceId = id,
            displayName = name,
            platform = NectarPlatform.fromOrdinal(platOrd),
            lanHost = host,
            lanPort = port,
            btAddress = bt,
            relayEndpoint = relay,
            pairingToken = token,
        )
        pairedMap[device.deviceId] = device
        savePairedDevices()
        publishPeers()
        return null
    }

    fun pairPeer(peer: NectarPeer) {
        val existing = pairedMap[peer.deviceId]
        val updated = NectarPairedDevice(
            deviceId = peer.deviceId,
            displayName = peer.displayName,
            platform = peer.platform,
            lanHost = peer.host.ifBlank { existing?.lanHost.orEmpty() },
            lanPort = if (peer.port > 0) peer.port else (existing?.lanPort ?: 0),
            btAddress = peer.btAddress?.ifBlank { existing?.btAddress.orEmpty() } ?: existing?.btAddress.orEmpty(),
            relayEndpoint = peer.relayEndpoint?.ifBlank { existing?.relayEndpoint.orEmpty() } ?: existing?.relayEndpoint.orEmpty(),
            pairingToken = peer.pairingToken?.ifBlank { existing?.pairingToken.orEmpty() } ?: existing?.pairingToken.orEmpty(),
        )
        pairedMap[updated.deviceId] = updated
        savePairedDevices()
        publishPeers()
    }

    fun unpairDevice(targetDeviceId: String) {
        pairedMap.remove(targetDeviceId)
        savePairedDevices()
        publishPeers()
    }

    private fun loadPairedDevices() {
        val raw = prefs.getString(KEY_PAIRED_DEVICES, null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val dev = NectarPairedDevice(
                    deviceId = o.optString("deviceId"),
                    displayName = o.optString("displayName", "NectarCast Device"),
                    platform = NectarPlatform.fromOrdinal(o.optInt("platform", NectarPlatform.LINUX.ordinal)),
                    lanHost = o.optString("lanHost"),
                    lanPort = o.optInt("lanPort", 0),
                    btAddress = o.optString("btAddress"),
                    relayEndpoint = o.optString("relayEndpoint"),
                    pairingToken = o.optString("pairingToken"),
                )
                if (dev.deviceId.isNotBlank()) {
                    pairedMap[dev.deviceId] = dev
                }
            }
        }
    }

    private fun savePairedDevices() {
        val arr = JSONArray()
        pairedMap.values.forEach { d ->
            arr.put(
                JSONObject()
                    .put("deviceId", d.deviceId)
                    .put("displayName", d.displayName)
                    .put("platform", d.platform.ordinal)
                    .put("lanHost", d.lanHost)
                    .put("lanPort", d.lanPort)
                    .put("btAddress", d.btAddress)
                    .put("relayEndpoint", d.relayEndpoint)
                    .put("pairingToken", d.pairingToken),
            )
        }
        prefs.edit().putString(KEY_PAIRED_DEVICES, arr.toString()).apply()
    }

    fun addManualPeer(hostPortInput: String): NectarPeer? {
        val cleaned = hostPortInput.trim()
        val parts = cleaned.split(":")
        val host = parts.getOrNull(0)?.trim().orEmpty()
        val port = parts.getOrNull(1)?.trim()?.toIntOrNull()
        if (host.isBlank() || port == null || port !in 1..65535) {
            _state.update { it.copy(lastError = "Enter host:port (e.g. 192.168.1.42:41234)") }
            return null
        }
        val peer = NectarPeer(
            deviceId = "manual-$host-$port",
            displayName = "NectarLink ($host)",
            platform = NectarPlatform.UNKNOWN,
            host = host,
            port = port,
            transportLabel = "Direct · TCP",
            isManual = true,
        )
        peersMap[peer.deviceId] = peer
        publishPeers()
        _state.update { it.copy(lastError = null) }
        return peer
    }

    fun handoffToPeer(
        peer: NectarPeer,
        currentTrack: Track?,
        positionMs: Long,
        isPlaying: Boolean,
        queue: List<Track>,
        onHandoffAccepted: () -> Unit,
    ) {
        val videoId = currentTrack?.ytVideoId
        if (videoId == null) {
            _state.update { it.copy(lastError = "Play a YouTube Music track to cast via NectarLink") }
            return
        }
        scope.launch {
            _state.update { it.copy(transferringDeviceId = peer.deviceId, lastError = null) }
            val queueTracks = buildList {
                add(currentTrack)
                queue.forEach { t ->
                    if (t.ytVideoId != null && t.ytVideoId != videoId) add(t)
                }
            }.take(30)

            val queueArray = JSONArray().apply {
                queueTracks.forEach { t ->
                    put(
                        JSONObject()
                            .put("videoId", t.ytVideoId ?: "")
                            .put("title", t.title)
                            .put("artists", JSONArray(listOf(t.artist)))
                            .put("durationSec", (t.durationMs / 1000L).toInt().coerceAtLeast(0))
                            .put("thumbnailUrl", t.artUri ?: JSONObject.NULL),
                    )
                }
            }

            val json = JSONObject()
                .put("type", "handoff")
                .put("transferId", transferSeq.incrementAndGet())
                .put("stateVersion", stateVersion.incrementAndGet())
                .put("sentAtUnixMs", System.currentTimeMillis())
                .put("senderDeviceId", deviceId)
                .put("controllerDeviceId", deviceId)
                .put("controllerName", deviceName)
                .put("controllerPort", serverSocket?.localPort ?: 0)
                .put("activeVideoId", videoId)
                .put("positionMs", positionMs)
                .put("isPlaying", isPlaying)
                .put("volume", _state.value.remoteVolume.toDouble())
                .put("repeatMode", 0)
                .put("queueTitle", "Cadence")
                .put("queue", queueArray)
                .put("queueIndex", 0)
            peer.pairingToken?.takeIf { it.isNotBlank() }?.let { json.put("pairingToken", it) }

            val result = sendFrameMultiTransport(peer, json)
            result.fold(
                onSuccess = { (ack, usedTransport) ->
                    val connectedPeer = peer.copy(transportLabel = usedTransport)
                    val remoteVol = ack.optDouble("volume", _state.value.remoteVolume.toDouble())
                        .toFloat().coerceIn(0f, 1f)
                    _state.update {
                        it.copy(
                            activePeer = connectedPeer,
                            remoteVolume = remoteVol,
                            transferringDeviceId = null,
                            lastError = null,
                        )
                    }
                    startStatusSync(connectedPeer)
                    onHandoffAccepted()
                },
                onFailure = { err ->
                    _state.update {
                        it.copy(
                            transferringDeviceId = null,
                            lastError = err.message ?: "Could not reach ${peer.displayName}",
                        )
                    }
                },
            )
        }
    }

    fun sendRemoteCommand(action: String, positionMs: Long? = null, volume: Float? = null) {
        val peer = _state.value.activePeer ?: return
        if (volume != null) {
            _state.update { it.copy(remoteVolume = volume.coerceIn(0f, 1f)) }
        }
        scope.launch {
            val json = JSONObject()
                .put("type", "command")
                .put("senderDeviceId", deviceId)
                .put("stateVersion", stateVersion.incrementAndGet())
                .put("action", action)
            positionMs?.let { json.put("positionMs", it) }
            volume?.let { json.put("volume", it.coerceIn(0f, 1f).toDouble()) }
            peer.pairingToken?.takeIf { it.isNotBlank() }?.let { json.put("pairingToken", it) }
            val ack = sendFrameMultiTransport(peer, json).getOrNull()?.first
            ack?.let(::parseRemoteState)?.let { remote ->
                _state.update { it.copy(remoteVolume = remote.volume) }
                onRemoteStateSync(remote)
            }
        }
    }

    fun sendRemoteVolume(volume: Float) {
        sendRemoteCommand("set_volume", volume = volume.coerceIn(0f, 1f))
    }

    fun returnToPhone(onResumeLocal: (RemotePlaybackState?) -> Unit) {
        val peer = _state.value.activePeer ?: return
        stopStatusSync()
        scope.launch {
            val json = JSONObject()
                .put("type", "release")
                .put("senderDeviceId", deviceId)
            peer.pairingToken?.takeIf { it.isNotBlank() }?.let { json.put("pairingToken", it) }
            val ack = sendFrameMultiTransport(peer, json).getOrNull()?.first
            val finalState = ack?.let(::parseRemoteState)
            _state.update { it.copy(activePeer = null, lastError = null) }
            onResumeLocal(finalState)
        }
    }

    private fun startStatusSync(peer: NectarPeer) {
        stopStatusSync()
        statusSyncJob = scope.launch(Dispatchers.IO) {
            while (isActive && _state.value.activePeer?.deviceId == peer.deviceId) {
                delay(STATUS_POLL_INTERVAL_MS)
                val req = JSONObject()
                    .put("type", "status")
                    .put("senderDeviceId", deviceId)
                peer.pairingToken?.takeIf { it.isNotBlank() }?.let { req.put("pairingToken", it) }
                val ack = sendFrameMultiTransport(peer, req).getOrNull()?.first ?: continue
                parseRemoteState(ack)?.let { remote ->
                    _state.update { it.copy(remoteVolume = remote.volume) }
                    withContext(Dispatchers.Main) { onRemoteStateSync(remote) }
                }
            }
        }
    }

    private fun stopStatusSync() {
        statusSyncJob?.cancel()
        statusSyncJob = null
    }

    private fun parseRemoteState(ack: JSONObject): RemotePlaybackState? {
        if (!ack.has("positionMs") && !ack.has("activeVideoId") && !ack.has("isPlaying") && !ack.has("volume")) {
            return null
        }
        val vid = ack.optString("activeVideoId").trim().takeIf { validVideoIdRegex.matches(it) }
        val vol = if (ack.has("volume")) {
            ack.optDouble("volume", 1.0).toFloat().coerceIn(0f, 1f)
        } else {
            _state.value.remoteVolume
        }
        return RemotePlaybackState(
            activeVideoId = vid,
            positionMs = ack.optLong("positionMs", 0L).coerceAtLeast(0L),
            durationMs = ack.optLong("durationMs", 0L).coerceAtLeast(0L),
            isPlaying = ack.optBoolean("isPlaying", false),
            volume = vol,
            title = ack.optString("title").trim().takeIf { it.isNotBlank() }?.take(128),
            artist = ack.optString("artist").trim().takeIf { it.isNotBlank() }?.take(128),
        )
    }

    private fun attachLocalStateToAck(ack: JSONObject): JSONObject {
        val snap = runCatching { getLocalPlaybackState() }.getOrNull() ?: return ack
        snap.activeVideoId?.let { ack.put("activeVideoId", it) }
        ack.put("positionMs", snap.positionMs.coerceAtLeast(0L))
        ack.put("durationMs", snap.durationMs.coerceAtLeast(0L))
        ack.put("isPlaying", snap.isPlaying)
        ack.put("volume", snap.volume.coerceIn(0f, 1f).toDouble())
        snap.title?.let { ack.put("title", it) }
        snap.artist?.let { ack.put("artist", it) }
        return ack
    }

    // ── Multi-transport delivery: 1. LAN TCP -> 2. Bluetooth RFCOMM -> 3. Mobile Data / Relay ──

    private suspend fun sendFrameMultiTransport(
        peer: NectarPeer,
        json: JSONObject,
    ): Result<Pair<JSONObject, String>> = withContext(Dispatchers.IO) {
        var lastErr: Throwable? = null

        // 1. LAN / Direct TCP
        if (peer.host.isNotBlank() && peer.port in 1..65535) {
            val lan = sendTcpFrame(peer.host, peer.port, json)
            if (lan.isSuccess) return@withContext Result.success(lan.getOrThrow() to "Wi-Fi · LAN")
            lastErr = lan.exceptionOrNull()
        }

        // 2. Bluetooth RFCOMM (SPP)
        val btMac = peer.btAddress?.takeIf { it.isNotBlank() }
        if (btMac != null) {
            val bt = sendBluetoothFrame(btMac, json)
            if (bt.isSuccess) return@withContext Result.success(bt.getOrThrow() to "Bluetooth · RFCOMM")
            lastErr = bt.exceptionOrNull()
        }

        // 3. Mobile Data / Remote Relay endpoint (when enabled in Settings)
        val relay = peer.relayEndpoint?.takeIf { it.isNotBlank() && _state.value.mobileDataEnabled }
        if (relay != null) {
            val parts = relay.split(":")
            val rHost = parts.getOrNull(0)?.trim().orEmpty()
            val rPort = parts.getOrNull(1)?.trim()?.toIntOrNull()
            if (rHost.isNotBlank() && rPort != null && rPort in 1..65535) {
                val wan = sendTcpFrame(rHost, rPort, json)
                if (wan.isSuccess) return@withContext Result.success(wan.getOrThrow() to "Mobile Data · Relay")
                lastErr = wan.exceptionOrNull()
            }
        }

        Result.failure(lastErr ?: IllegalStateException("Could not reach ${peer.displayName} via LAN, Bluetooth, or Mobile Data"))
    }

    private fun sendTcpFrame(host: String, port: Int, json: JSONObject): Result<JSONObject> = runCatching {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(host, port), 2_500)
            socket.soTimeout = 4_000
            writeAndReadFrame(DataOutputStream(socket.getOutputStream()), DataInputStream(socket.getInputStream()), json)
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendBluetoothFrame(btAddress: String, json: JSONObject): Result<JSONObject> = runCatching {
        if (!hasBluetoothConnectPermission()) error("Bluetooth permission not granted")
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: error("Bluetooth unavailable")
        if (!adapter.isEnabled) error("Bluetooth is off")
        val device = adapter.getRemoteDevice(btAddress)
        val sock: BluetoothSocket = device.createRfcommSocketToServiceRecord(NECTAR_BT_SPP_UUID)
        sock.use { s ->
            s.connect()
            writeAndReadFrame(DataOutputStream(s.outputStream), DataInputStream(s.inputStream), json)
        }
    }

    private fun writeAndReadFrame(
        out: DataOutputStream,
        input: DataInputStream,
        json: JSONObject,
    ): JSONObject {
        val body = json.toString().encodeToByteArray()
        out.writeInt(body.size)
        out.write(body)
        out.flush()

        val ackLen = input.readInt()
        require(ackLen in 1..MAX_FRAME_BYTES) { "Invalid response from peer" }
        val ackBytes = ByteArray(ackLen)
        input.readFully(ackBytes)
        val ackJson = JSONObject(ackBytes.decodeToString())
        if (!ackJson.optBoolean("accepted", false)) {
            error(ackJson.optString("error").ifBlank { "Peer declined request" })
        }
        return ackJson
    }

    @SuppressLint("MissingPermission")
    private fun scanBluetoothBondedPeers() {
        if (!hasBluetoothConnectPermission()) return
        runCatching {
            val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return
            if (!adapter.isEnabled) return
            val bonded = adapter.bondedDevices ?: return
            // Match bonded BT devices against pre-paired NectarCast devices by MAC or name
            pairedMap.values.forEach { paired ->
                val btMatch = bonded.firstOrNull { d ->
                    (paired.btAddress.isNotBlank() && d.address.equals(paired.btAddress, ignoreCase = true)) ||
                        (!d.name.isNullOrBlank() && d.name.equals(paired.displayName, ignoreCase = true))
                }
                if (btMatch != null && paired.btAddress.isBlank()) {
                    pairedMap[paired.deviceId] = paired.copy(btAddress = btMatch.address)
                    savePairedDevices()
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startBluetoothRfcommServer() {
        if (btServerJob?.isActive == true || !hasBluetoothConnectPermission()) return
        btServerJob = scope.launch(Dispatchers.IO) {
            val server = runCatching {
                val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter ?: return@runCatching null
                if (!adapter.isEnabled) return@runCatching null
                adapter.listenUsingRfcommWithServiceRecord("NectarCast", NECTAR_BT_SPP_UUID)
            }.getOrNull() ?: return@launch
            btServerSocket = server
            while (isActive) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                if (!clientSemaphore.tryAcquire()) {
                    runCatching { client.close() }
                    continue
                }
                launch(Dispatchers.IO) {
                    try {
                        client.use { s ->
                            runCatching {
                                handleFramedStream(
                                    input = DataInputStream(s.inputStream),
                                    output = DataOutputStream(s.outputStream),
                                    requirePairingToken = true,
                                )
                            }
                        }
                    } finally {
                        clientSemaphore.release()
                    }
                }
            }
        }
    }

    private fun registerMdns(listenPort: Int) {
        val manager = nsd ?: return
        if (regListener != null) return
        val info = NsdServiceInfo().apply {
            serviceName = "Nectar-${deviceId.take(6)}"
            serviceType = MDNS_SERVICE_TYPE
            port = listenPort
            setAttribute("id", deviceId)
            setAttribute("name", deviceName)
            setAttribute("plat", NectarPlatform.ANDROID.ordinal.toString())
            setAttribute("t", "tcp")
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                regListener = null
            }
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
        }
        regListener = listener
        runCatching { manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
            .onFailure { regListener = null }
    }

    private fun startDiscovery() {
        synchronized(discoveryLock) {
            val manager = nsd ?: return
            if (discListener != null) return
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                SdkExtensions.getExtensionVersion(Build.VERSION_CODES.TIRAMISU) < 7
            ) {
                runCatching {
                    val lock = context.applicationContext
                        .getSystemService(WifiManager::class.java)
                        ?.createMulticastLock("cadence-nectar-mdns")
                    lock?.setReferenceCounted(false)
                    lock?.acquire()
                    multicastLock = lock
                }
            }

            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    _state.update { it.copy(isScanning = true) }
                }

                override fun onServiceFound(service: NsdServiceInfo) {
                    if (!service.serviceType.contains("_nectarcast")) return
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        resolveServiceApi34(manager, service)
                    } else {
                        legacyResolveQueue.add(service)
                        drainLegacyResolveQueue(manager)
                    }
                }

                override fun onServiceLost(service: NsdServiceInfo) {
                    removeServiceByName(service.serviceName)
                }

                override fun onDiscoveryStopped(serviceType: String) {
                    _state.update { it.copy(isScanning = false) }
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    synchronized(discoveryLock) { discListener = null }
                    _state.update { it.copy(isScanning = false) }
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    synchronized(discoveryLock) { discListener = null }
                }
            }
            discListener = listener
            runCatching {
                manager.discoverServices(MDNS_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            }.onFailure {
                discListener = null
                _state.update { s -> s.copy(isScanning = false) }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun resolveServiceApi34(manager: NsdManager, service: NsdServiceInfo) {
        val key = service.serviceName
        if (serviceInfoCallbacks.containsKey(key)) return
        val cb = object : NsdManager.ServiceInfoCallback {
            override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) {
                serviceInfoCallbacks.remove(key)
            }
            override fun onServiceUpdated(serviceInfo: NsdServiceInfo) {
                val addr = pickBestHostAddress(serviceInfo.hostAddresses) ?: return
                upsertResolvedPeer(serviceInfo, addr)
            }
            override fun onServiceLost() {
                removeServiceByName(key)
            }
            override fun onServiceInfoCallbackUnregistered() {
                serviceInfoCallbacks.remove(key)
            }
        }
        serviceInfoCallbacks[key] = cb
        runCatching {
            manager.registerServiceInfoCallback(service, { it.run() }, cb)
        }.onFailure {
            serviceInfoCallbacks.remove(key)
        }
    }

    private fun pickBestHostAddress(addresses: List<InetAddress>): String? {
        val ipv4 = addresses.filterIsInstance<Inet4Address>()
            .firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?: addresses.filterIsInstance<Inet4Address>().firstOrNull { !it.isLoopbackAddress }
        return (ipv4 ?: addresses.firstOrNull())?.hostAddress
    }

    private fun upsertResolvedPeer(info: NsdServiceInfo, host: String) {
        val port = info.port
        if (port <= 0) return
        val attrs = info.attributes
        val id = attrs["id"]?.decodeToString()?.takeIf { it.isNotBlank() } ?: info.serviceName
        if (id == deviceId) return
        val name = attrs["name"]?.decodeToString()?.takeIf { it.isNotBlank() } ?: info.serviceName
        val platOrd = attrs["plat"]?.decodeToString()?.toIntOrNull() ?: NectarPlatform.UNKNOWN.ordinal
        val btMac = attrs["bt"]?.decodeToString()?.takeIf { it.isNotBlank() }
        val existingPaired = pairedMap[id]
        if (existingPaired != null) {
            pairedMap[id] = existingPaired.copy(
                displayName = name,
                lanHost = host,
                lanPort = port,
                btAddress = btMac ?: existingPaired.btAddress,
            )
            savePairedDevices()
        }
        val peer = NectarPeer(
            deviceId = id,
            displayName = name,
            platform = NectarPlatform.fromOrdinal(platOrd),
            host = host,
            port = port,
            transportLabel = "Wi-Fi · LAN",
            isPaired = existingPaired != null,
            btAddress = btMac ?: existingPaired?.btAddress?.takeIf { it.isNotBlank() },
            relayEndpoint = existingPaired?.relayEndpoint?.takeIf { it.isNotBlank() },
            pairingToken = existingPaired?.pairingToken?.takeIf { it.isNotBlank() },
        )
        peersMap[id] = peer
        publishPeers()
    }

    private fun removeServiceByName(serviceName: String) {
        val prefix = serviceName.removePrefix("Nectar-")
        val removed = peersMap.values.filter {
            !it.isManual && (it.deviceId == serviceName || it.deviceId.startsWith(prefix))
        }
        if (removed.isNotEmpty()) {
            removed.forEach { peersMap.remove(it.deviceId) }
            publishPeers()
        }
    }

    @Suppress("DEPRECATION")
    private fun drainLegacyResolveQueue(manager: NsdManager) {
        if (!legacyResolving.compareAndSet(false, true)) return
        val next = legacyResolveQueue.poll()
        if (next == null) {
            legacyResolving.set(false)
            return
        }
        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                legacyResolving.set(false)
                drainLegacyResolveQueue(manager)
            }
            override fun onServiceResolved(info: NsdServiceInfo) {
                val host = info.host?.hostAddress
                if (host != null) upsertResolvedPeer(info, host)
                legacyResolving.set(false)
                drainLegacyResolveQueue(manager)
            }
        }
        Handler(Looper.getMainLooper()).post {
            runCatching { manager.resolveService(next, resolveListener) }
                .onFailure {
                    legacyResolving.set(false)
                    drainLegacyResolveQueue(manager)
                }
        }
    }

    private fun stopDiscovery(): Unit = synchronized(discoveryLock) {
        discListener?.let { l -> runCatching { nsd?.stopServiceDiscovery(l) } }
        discListener = null
        legacyResolveQueue.clear()
        legacyResolving.set(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            serviceInfoCallbacks.values.forEach { cb ->
                runCatching { nsd?.unregisterServiceInfoCallback(cb as NsdManager.ServiceInfoCallback) }
            }
            serviceInfoCallbacks.clear()
        }
        runCatching { multicastLock?.takeIf { it.isHeld }?.release() }
        multicastLock = null
        _state.update { it.copy(isScanning = false) }
    }

    private fun publishPeers() {
        val mobileEnabled = _state.value.mobileDataEnabled
        val merged = LinkedHashMap<String, NectarPeer>()

        // Always surface pre-paired devices first with their available transport summary
        pairedMap.values.sortedBy { it.displayName.lowercase() }.forEach { paired ->
            val live = peersMap[paired.deviceId]
            val paths = buildList {
                if (live != null || (paired.lanHost.isNotBlank() && paired.lanPort > 0)) add("LAN")
                if (paired.btAddress.isNotBlank()) add("BT")
                if (mobileEnabled && paired.relayEndpoint.isNotBlank()) add("Mobile Data")
            }
            val label = if (live != null) {
                "Paired · ${paths.joinToString(" + ").ifBlank { "Wi-Fi · LAN" }}"
            } else {
                "Paired · ${paths.joinToString(" + ").ifBlank { "Saved" }}"
            }
            merged[paired.deviceId] = NectarPeer(
                deviceId = paired.deviceId,
                displayName = live?.displayName ?: paired.displayName,
                platform = live?.platform ?: paired.platform,
                host = live?.host ?: paired.lanHost,
                port = live?.port ?: paired.lanPort,
                transportLabel = label,
                isManual = false,
                isPaired = true,
                btAddress = live?.btAddress ?: paired.btAddress.takeIf { it.isNotBlank() },
                relayEndpoint = paired.relayEndpoint.takeIf { it.isNotBlank() },
                pairingToken = paired.pairingToken.takeIf { it.isNotBlank() },
            )
        }

        // Add any nearby/manual unpaired peers
        peersMap.values.sortedBy { it.displayName.lowercase() }.forEach { p ->
            if (!merged.containsKey(p.deviceId)) {
                merged[p.deviceId] = p
            }
        }

        _state.update {
            it.copy(
                peers = merged.values.toList(),
                pairedDevices = pairedMap.values.sortedBy { d -> d.displayName.lowercase() },
            )
        }
    }

    private fun handleTcpClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                val remoteAddr = s.inetAddress ?: return
                val isLocal = isTrustedLocalOrTailscale(remoteAddr)
                if (!isLocal && !_state.value.mobileDataEnabled) return
                s.soTimeout = 4_000
                handleFramedStream(
                    input = DataInputStream(s.getInputStream()),
                    output = DataOutputStream(s.getOutputStream()),
                    requirePairingToken = true,
                )
            }
        }
    }

    private fun handleFramedStream(
        input: DataInputStream,
        output: DataOutputStream,
        requirePairingToken: Boolean,
    ) {
        val len = input.readInt()
        if (len !in 1..MAX_FRAME_BYTES) return
        val bytes = ByteArray(len)
        input.readFully(bytes)
        val json = JSONObject(bytes.decodeToString())
        val senderId = json.optString("senderDeviceId").trim()
        val token = json.optString("pairingToken").trim()

        if (requirePairingToken && !constantTimeTokenEquals(token, localPairingToken)) {
            val reject = JSONObject().put("accepted", false).put("error", "Pairing required — pair using this device's NectarCast link first")
            val outBytes = reject.toString().encodeToByteArray()
            output.writeInt(outBytes.size)
            output.write(outBytes)
            output.flush()
            return
        }

        var includeStateInAck = false
        val accepted = when (json.optString("type")) {
            "handoff" -> {
                val activeVideoId = json.optString("activeVideoId").trim()
                val controllerId = json.optString("controllerDeviceId").ifBlank { senderId }.trim()
                if (!validVideoIdRegex.matches(activeVideoId) || controllerId.isBlank()) {
                    false
                } else {
                    val controllerName = json.optString("controllerName", "NectarLink Device").take(64)
                    val pos = json.optLong("positionMs", 0L).coerceAtLeast(0L)
                    val playing = json.optBoolean("isPlaying", true)
                    val queueArr = json.optJSONArray("queue") ?: JSONArray()
                    val cappedCount = queueArr.length().coerceAtMost(30)
                    val tracks = List(cappedCount) { idx ->
                        val o = queueArr.getJSONObject(idx)
                        val vid = o.optString("videoId").trim()
                        if (!validVideoIdRegex.matches(vid)) return@List null
                        val artistsArr = o.optJSONArray("artists")
                        val artist = if (artistsArr != null && artistsArr.length() > 0) {
                            (0 until artistsArr.length().coerceAtMost(8)).joinToString(", ") {
                                artistsArr.optString(it).take(64)
                            }
                        } else {
                            "YouTube Music"
                        }
                        Track(
                            id = vid.hashCode().toLong() and 0x7FFFFFFFL,
                            title = o.optString("title", "YouTube Track").take(128),
                            artist = artist,
                            album = "NectarLink",
                            albumId = 0L,
                            durationMs = o.optInt("durationSec", 0).coerceIn(0, 36_000) * 1000L,
                            contentUri = "yt://$vid",
                            artUri = sanitizeArtUrl(o.optString("thumbnailUrl")),
                            paletteKey = "midnight",
                            codecLabel = "NectarLink",
                            isLossless = false,
                            ytVideoId = vid,
                        )
                    }.filterNotNull()

                    stopStatusSync()
                    activeControllerDeviceId = controllerId
                    _state.update { it.copy(remoteControllingUs = controllerName, activePeer = null) }
                    onIncomingHandoff(
                        IncomingHandoff(
                            controllerName = controllerName,
                            activeVideoId = activeVideoId,
                            positionMs = pos,
                            isPlaying = playing,
                            queue = tracks,
                        ),
                    )
                    true
                }
            }

            "command" -> {
                val expected = activeControllerDeviceId
                val allowedActions = setOf("play", "pause", "toggle", "next", "previous", "seek", "set_volume")
                val action = json.optString("action").trim()
                if (expected == null || senderId != expected || action !in allowedActions) {
                    false
                } else {
                    val pos = if (json.has("positionMs")) json.optLong("positionMs").coerceAtLeast(0L) else null
                    val vol = if (json.has("volume")) json.optDouble("volume").toFloat().coerceIn(0f, 1f) else null
                    onIncomingCommand(action, pos, vol)
                    includeStateInAck = true
                    true
                }
            }

            "status" -> {
                val expected = activeControllerDeviceId
                if (expected == null || senderId != expected) {
                    false
                } else {
                    includeStateInAck = true
                    true
                }
            }

            "release" -> {
                val expected = activeControllerDeviceId
                if (expected == null || senderId != expected) {
                    false
                } else {
                    includeStateInAck = true
                    activeControllerDeviceId = null
                    _state.update { it.copy(remoteControllingUs = null) }
                    onIncomingCommand("pause", null, null)
                    true
                }
            }

            else -> false
        }

        val ack = JSONObject().put("accepted", accepted)
        if (accepted && includeStateInAck) {
            attachLocalStateToAck(ack)
        }
        val outBytes = ack.toString().encodeToByteArray()
        output.writeInt(outBytes.size)
        output.write(outBytes)
        output.flush()
    }

    private fun findLanIpv4(): String? = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList()
            ?.filter { it.isUp && !it.isLoopback }
            ?.flatMap { it.inetAddresses.toList() }
            ?.filterIsInstance<Inet4Address>()
            ?.firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
            ?.hostAddress
    }.getOrNull()
}
