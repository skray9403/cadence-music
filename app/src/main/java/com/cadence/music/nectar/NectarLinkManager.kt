package com.cadence.music.nectar

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ext.SdkExtensions
import androidx.compose.runtime.Immutable
import com.cadence.music.model.Track
import io.nectarcast.sdk.NectarCastSdk
import io.nectarcast.sdk.NectarIdentityInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.DataInputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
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
data class NectarPeer(
    val deviceId: String,
    val displayName: String,
    val platform: NectarPlatform,
    val host: String,
    val port: Int,
    val transportLabel: String = "Wi-Fi · LAN",
    val isManual: Boolean = false,
)

@Immutable
data class NectarLinkUiState(
    val deviceName: String = "",
    val localEndpoint: String = "",
    val isScanning: Boolean = false,
    val peers: List<NectarPeer> = emptyList(),
    val activePeer: NectarPeer? = null,
    val remoteControllingUs: String? = null,
    val transferringDeviceId: String? = null,
    val lastError: String? = null,
    val isNativeSdkLoaded: Boolean = false,
    val ed25519ShortId: String? = null,
    val clockRttMs: Long? = null,
    val clockOffsetMs: Long? = null,
)

data class IncomingHandoff(
    val controllerName: String,
    val activeVideoId: String,
    val positionMs: Long,
    val isPlaying: Boolean,
    val queue: List<Track>,
)

class NectarLinkManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onIncomingHandoff: (IncomingHandoff) -> Unit,
    private val onIncomingCommand: (action: String, positionMs: Long?) -> Unit,
) {
    companion object {
        const val MDNS_SERVICE_TYPE = "_nectarcast._udp."
        private const val MAX_FRAME_BYTES = 512 * 1024
    }

    private val prefs = context.applicationContext.getSharedPreferences("nectarcast_id", Context.MODE_PRIVATE)
    private val nsd: NsdManager? = context.getSystemService(NsdManager::class.java)
    private val peersMap = ConcurrentHashMap<String, NectarPeer>()
    private val transferSeq = AtomicLong(System.currentTimeMillis())
    private val stateVersion = AtomicLong(1L)

    private val v2Identity: NectarIdentityInfo? by lazy {
        NectarCastSdk.loadOrCreateIdentity(context, deviceName)
    }

    val deviceId: String by lazy {
        v2Identity?.deviceId
            ?: prefs.getString("device_id", null)
            ?: ByteArray(16)
                .also { SecureRandom().nextBytes(it) }
                .joinToString("") { "%02x".format(it) }
                .also { prefs.edit().putString("device_id", it).apply() }
    }

    val deviceName: String
        get() = prefs.getString("device_name", null)
            ?: "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}".trim()

    private val _state = MutableStateFlow(NectarLinkUiState(deviceName = deviceName))
    val state: StateFlow<NectarLinkUiState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private var regListener: NsdManager.RegistrationListener? = null
    private var discListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    fun start() {
        if (serverJob?.isActive == true) return
        serverJob = scope.launch(Dispatchers.IO) {
            val server = runCatching { ServerSocket(0) }.getOrNull() ?: return@launch
            serverSocket = server
            val port = server.localPort
            val ip = findLanIpv4()
            val idInfo = v2Identity
            _state.update {
                it.copy(
                    deviceName = deviceName,
                    localEndpoint = if (ip != null) "$ip:$port" else "Port $port",
                    isNativeSdkLoaded = NectarCastSdk.isNativeLoaded,
                    ed25519ShortId = idInfo?.ed25519PubHex?.take(10),
                )
            }
            registerMdns(port)
            startDiscovery()

            while (isActive && !server.isClosed) {
                val client = runCatching { server.accept() }.getOrNull() ?: break
                launch(Dispatchers.IO) { handleClient(client) }
            }
        }
    }

    fun rescan() {
        stopDiscovery()
        val manualPeers = peersMap.values.filter { it.isManual }
        peersMap.clear()
        manualPeers.forEach { peersMap[it.deviceId] = it }
        publishPeers()
        _state.update { it.copy(lastError = null) }
        startDiscovery()
    }

    fun stop() {
        stopDiscovery()
        regListener?.let { l -> runCatching { nsd?.unregisterService(l) } }
        regListener = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        serverJob?.cancel()
        serverJob = null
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
                .put("controllerDeviceId", deviceId)
                .put("controllerName", deviceName)
                .put("controllerPort", serverSocket?.localPort ?: 0)
                .put("activeVideoId", videoId)
                .put("positionMs", positionMs)
                .put("isPlaying", isPlaying)
                .put("volume", 1.0)
                .put("repeatMode", 0)
                .put("queueTitle", "Cadence")
                .put("queue", queueArray)
                .put("queueIndex", 0)

            val result = sendFrame(peer.host, peer.port, json)
            result.fold(
                onSuccess = {
                    _state.update {
                        it.copy(
                            activePeer = peer,
                            transferringDeviceId = null,
                            lastError = null,
                        )
                    }
                    // Run 4-timestamp NTP/PTP clock sample via NectarCast v2 native core
                    scope.launch(Dispatchers.IO) { syncClockWithPeer(peer) }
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

    fun sendRemoteCommand(action: String, positionMs: Long? = null) {
        val peer = _state.value.activePeer ?: return
        scope.launch {
            val json = JSONObject()
                .put("type", "command")
                .put("senderDeviceId", deviceId)
                .put("stateVersion", stateVersion.incrementAndGet())
                .put("action", action)
            positionMs?.let { json.put("positionMs", it) }
            sendFrame(peer.host, peer.port, json)
        }
    }

    fun returnToPhone(onResumeLocal: () -> Unit) {
        val peer = _state.value.activePeer ?: return
        scope.launch {
            val json = JSONObject()
                .put("type", "release")
                .put("senderDeviceId", deviceId)
            sendFrame(peer.host, peer.port, json)
            _state.update { it.copy(activePeer = null, lastError = null) }
            onResumeLocal()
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
            setAttribute("nc", "2")
            v2Identity?.ed25519PubHex?.take(16)?.let { setAttribute("ed", it) }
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
                resolveService(manager, service)
            }

            override fun onServiceLost(service: NsdServiceInfo) {
                val removed = peersMap.values.filter {
                    !it.isManual && it.deviceId.startsWith(service.serviceName.removePrefix("Nectar-"))
                }
                removed.forEach { peersMap.remove(it.deviceId) }
                publishPeers()
            }

            override fun onDiscoveryStopped(serviceType: String) {
                _state.update { it.copy(isScanning = false) }
            }

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                discListener = null
                _state.update { it.copy(isScanning = false) }
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                discListener = null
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

    @Suppress("DEPRECATION")
    private fun resolveService(manager: NsdManager, service: NsdServiceInfo) {
        val resolveListener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
            override fun onServiceResolved(info: NsdServiceInfo) {
                val host = info.host?.hostAddress ?: return
                val port = info.port
                if (port <= 0) return
                val attrs = info.attributes
                val id = attrs["id"]?.decodeToString()?.takeIf { it.isNotBlank() } ?: info.serviceName
                if (id == deviceId) return
                val name = attrs["name"]?.decodeToString()?.takeIf { it.isNotBlank() } ?: info.serviceName
                val platOrd = attrs["plat"]?.decodeToString()?.toIntOrNull() ?: NectarPlatform.UNKNOWN.ordinal
                val peer = NectarPeer(
                    deviceId = id,
                    displayName = name,
                    platform = NectarPlatform.fromOrdinal(platOrd),
                    host = host,
                    port = port,
                )
                peersMap[id] = peer
                publishPeers()
            }
        }
        Handler(Looper.getMainLooper()).post {
            runCatching { manager.resolveService(service, resolveListener) }
        }
    }

    private fun stopDiscovery() {
        discListener?.let { l -> runCatching { nsd?.stopServiceDiscovery(l) } }
        discListener = null
        runCatching { multicastLock?.takeIf { it.isHeld }?.release() }
        multicastLock = null
        _state.update { it.copy(isScanning = false) }
    }

    private fun publishPeers() {
        val sorted = peersMap.values.sortedBy { it.displayName.lowercase() }
        _state.update { it.copy(peers = sorted) }
    }

    private suspend fun sendFrame(host: String, port: Int, json: JSONObject): Result<JSONObject> =
        withContext(Dispatchers.IO) {
            runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, port), 3_500)
                    socket.soTimeout = 4_000
                    val body = json.toString().encodeToByteArray()
                    val out = DataOutputStream(socket.getOutputStream())
                    out.writeInt(body.size)
                    out.write(body)
                    out.flush()

                    val input = DataInputStream(socket.getInputStream())
                    val ackLen = input.readInt()
                    require(ackLen in 1..MAX_FRAME_BYTES) { "Invalid response from peer" }
                    val ackBytes = ByteArray(ackLen)
                    input.readFully(ackBytes)
                    val ackJson = JSONObject(ackBytes.decodeToString())
                    if (!ackJson.optBoolean("accepted", false)) {
                        error(ackJson.optString("error").ifBlank { "Peer declined request" })
                    }
                    ackJson
                }
            }
        }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 4_000
                val input = DataInputStream(s.getInputStream())
                val output = DataOutputStream(s.getOutputStream())
                val len = input.readInt()
                if (len !in 1..MAX_FRAME_BYTES) return
                val bytes = ByteArray(len)
                input.readFully(bytes)
                val json = JSONObject(bytes.decodeToString())

                val accepted = when (json.optString("type")) {
                    "handoff" -> {
                        val activeVideoId = json.optString("activeVideoId")
                        val controllerName = json.optString("controllerName", "NectarLink Device")
                        val pos = json.optLong("positionMs", 0L)
                        val playing = json.optBoolean("isPlaying", true)
                        val queueArr = json.optJSONArray("queue") ?: JSONArray()
                        val tracks = List(queueArr.length()) { idx ->
                            val o = queueArr.getJSONObject(idx)
                            val vid = o.optString("videoId")
                            val artistsArr = o.optJSONArray("artists")
                            val artist = if (artistsArr != null && artistsArr.length() > 0) {
                                (0 until artistsArr.length()).joinToString(", ") { artistsArr.optString(it) }
                            } else {
                                "YouTube Music"
                            }
                            Track(
                                id = vid.hashCode().toLong() and 0x7FFFFFFFL,
                                title = o.optString("title", "YouTube Track"),
                                artist = artist,
                                album = "NectarLink",
                                albumId = 0L,
                                durationMs = o.optInt("durationSec", 0) * 1000L,
                                contentUri = "yt://$vid",
                                artUri = o.optString("thumbnailUrl").takeIf { it.isNotBlank() && it != "null" },
                                paletteKey = "midnight",
                                codecLabel = "NectarLink",
                                isLossless = false,
                                ytVideoId = vid,
                            )
                        }.filter { !it.ytVideoId.isNullOrBlank() }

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

                    "command" -> {
                        val action = json.optString("action")
                        val pos = if (json.has("positionMs")) json.optLong("positionMs") else null
                        onIncomingCommand(action, pos)
                        true
                    }

                    "release" -> {
                        _state.update { it.copy(remoteControllingUs = null) }
                        onIncomingCommand("pause", null)
                        true
                    }

                    "clock_ping" -> {
                        val t2Us = NectarCastSdk.monotonicUs()
                        val t3Us = NectarCastSdk.monotonicUs()
                        val pong = JSONObject()
                            .put("accepted", true)
                            .put("t2Us", t2Us)
                            .put("t3Us", t3Us)
                        val outBytes = pong.toString().encodeToByteArray()
                        output.writeInt(outBytes.size)
                        output.write(outBytes)
                        output.flush()
                        return
                    }

                    else -> false
                }

                val ack = JSONObject().put("accepted", accepted)
                val outBytes = ack.toString().encodeToByteArray()
                output.writeInt(outBytes.size)
                output.write(outBytes)
                output.flush()
            }
        }
    }

    private suspend fun syncClockWithPeer(peer: NectarPeer) {
        val t1Us = NectarCastSdk.monotonicUs()
        val ping = JSONObject()
            .put("type", "clock_ping")
            .put("t1Us", t1Us)
        val res = sendFrame(peer.host, peer.port, ping)
        val t4Us = NectarCastSdk.monotonicUs()
        res.onSuccess { ack ->
            val t2Us = ack.optLong("t2Us", t1Us)
            val t3Us = ack.optLong("t3Us", t4Us)
            val sample = NectarCastSdk.computeClockSample(t1Us, t2Us, t3Us, t4Us)
            if (sample != null) {
                _state.update {
                    it.copy(
                        clockRttMs = (sample.rttUs / 1_000L).coerceAtLeast(0L),
                        clockOffsetMs = sample.offsetUs / 1_000L,
                    )
                }
            }
        }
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
