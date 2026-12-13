package com.cadence.music.nectar

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ext.SdkExtensions
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Immutable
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
import java.security.SecureRandom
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
    val title: String? = null,
    val artist: String? = null,
)

class NectarLinkManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onIncomingHandoff: (IncomingHandoff) -> Unit,
    private val onIncomingCommand: (action: String, positionMs: Long?) -> Unit,
    private val getLocalPlaybackState: () -> RemotePlaybackState = { RemotePlaybackState() },
    private val onRemoteStateSync: (RemotePlaybackState) -> Unit = {},
) {
    companion object {
        const val MDNS_SERVICE_TYPE = "_nectarcast._udp."
        private const val MAX_FRAME_BYTES = 512 * 1024
        private const val STATUS_POLL_INTERVAL_MS = 2_500L
    }

    private val prefs = context.applicationContext.getSharedPreferences("nectarcast_id", Context.MODE_PRIVATE)
    private val nsd: NsdManager? = context.getSystemService(NsdManager::class.java)
    private val peersMap = ConcurrentHashMap<String, NectarPeer>()
    private val transferSeq = AtomicLong(System.currentTimeMillis())
    private val stateVersion = AtomicLong(1L)
    private val discoveryLock = Any()

    // API < 34 serialized resolve queue to prevent FAILURE_ALREADY_ACTIVE
    private val legacyResolveQueue = ConcurrentLinkedQueue<NsdServiceInfo>()
    private val legacyResolving = AtomicBoolean(false)

    // API 34+ active ServiceInfoCallbacks keyed by serviceName
    private val serviceInfoCallbacks = ConcurrentHashMap<String, Any>()

    val deviceId: String by lazy {
        prefs.getString("device_id", null) ?: ByteArray(16)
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
    private var statusSyncJob: Job? = null
    private var regListener: NsdManager.RegistrationListener? = null
    private var discListener: NsdManager.DiscoveryListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile private var activeControllerDeviceId: String? = null
    private val validVideoIdRegex = Regex("^[A-Za-z0-9_-]{6,16}$")
    private val trustedArtHosts = listOf("ytimg.com", "ggpht.com", "googleusercontent.com", "mzstatic.com")

    private fun sanitizeArtUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: return null
        val uri = runCatching { android.net.Uri.parse(trimmed) }.getOrNull() ?: return null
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
            _state.update {
                it.copy(
                    deviceName = deviceName,
                    localEndpoint = if (ip != null) "$ip:$port" else "Port $port",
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
        if (serverJob?.isActive != true) {
            start()
            return
        }
        stopDiscovery()
        val manualPeers = peersMap.values.filter { it.isManual }
        peersMap.clear()
        manualPeers.forEach { peersMap[it.deviceId] = it }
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
                .put("senderDeviceId", deviceId)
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
                    startStatusSync(peer)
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
            val ack = sendFrame(peer.host, peer.port, json).getOrNull()
            ack?.let(::parseRemoteState)?.let(onRemoteStateSync)
        }
    }

    fun returnToPhone(onResumeLocal: (RemotePlaybackState?) -> Unit) {
        val peer = _state.value.activePeer ?: return
        stopStatusSync()
        scope.launch {
            val json = JSONObject()
                .put("type", "release")
                .put("senderDeviceId", deviceId)
            val ack = sendFrame(peer.host, peer.port, json).getOrNull()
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
                val ack = sendFrame(peer.host, peer.port, req).getOrNull() ?: continue
                parseRemoteState(ack)?.let { remote ->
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
        if (!ack.has("positionMs") && !ack.has("activeVideoId") && !ack.has("isPlaying")) return null
        val vid = ack.optString("activeVideoId").trim().takeIf { validVideoIdRegex.matches(it) }
        return RemotePlaybackState(
            activeVideoId = vid,
            positionMs = ack.optLong("positionMs", 0L).coerceAtLeast(0L),
            durationMs = ack.optLong("durationMs", 0L).coerceAtLeast(0L),
            isPlaying = ack.optBoolean("isPlaying", false),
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
        snap.title?.let { ack.put("title", it) }
        snap.artist?.let { ack.put("artist", it) }
        return ack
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
                val remoteAddr = s.inetAddress
                if (remoteAddr == null || !(remoteAddr.isSiteLocalAddress || remoteAddr.isLoopbackAddress)) {
                    return
                }
                s.soTimeout = 4_000
                val input = DataInputStream(s.getInputStream())
                val output = DataOutputStream(s.getOutputStream())
                val len = input.readInt()
                if (len !in 1..MAX_FRAME_BYTES) return
                val bytes = ByteArray(len)
                input.readFully(bytes)
                val json = JSONObject(bytes.decodeToString())
                val senderId = json.optString("senderDeviceId").trim()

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
                        val allowedActions = setOf("play", "pause", "toggle", "next", "previous", "seek")
                        val action = json.optString("action").trim()
                        if (expected == null || senderId != expected) {
                            false
                        } else if (action !in allowedActions) {
                            false
                        } else {
                            val pos = if (json.has("positionMs")) json.optLong("positionMs").coerceAtLeast(0L) else null
                            onIncomingCommand(action, pos)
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
                            onIncomingCommand("pause", null)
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
