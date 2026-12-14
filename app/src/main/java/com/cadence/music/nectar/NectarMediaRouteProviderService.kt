package com.cadence.music.nectar

import android.media.MediaRoute2Info
import android.media.MediaRoute2ProviderService
import android.media.RouteDiscoveryPreference
import android.media.RoutingSessionInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.RequiresApi
import com.cadence.music.playback.CadencePlaybackBridge

/**
 * Publishes pre-paired and nearby NectarCast devices into Android's native
 * System Sound Output Switcher (MediaRouter2) with Google Cast-style volume control.
 */
@RequiresApi(Build.VERSION_CODES.R)
class NectarMediaRouteProviderService : MediaRoute2ProviderService() {

    companion object {
        const val FEATURE_NECTARCAST = "com.cadence.music.nectar.FEATURE_CAST"
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeSessionId: String? = null
    private var activeRouteId: String? = null
    private var activePeerName: String = "NectarCast"
    private var currentVolume: Int = 100

    override fun onCreate() {
        super.onCreate()
        CadencePlaybackBridge.onCastPeersChanged = { peers ->
            mainHandler.post { publishRoutes(peers) }
        }
        publishRoutes(CadencePlaybackBridge.availableCastPeers.value)
    }

    override fun onDestroy() {
        CadencePlaybackBridge.onCastPeersChanged = null
        super.onDestroy()
    }

    override fun onDiscoveryPreferenceChanged(preference: RouteDiscoveryPreference) {
        publishRoutes(CadencePlaybackBridge.availableCastPeers.value)
    }

    private fun publishRoutes(peers: List<NectarPeer>) {
        val remoteState = CadencePlaybackBridge.remoteCastState.value
        currentVolume = (remoteState.volume * 100f).toInt().coerceIn(0, 100)
        val routes = peers.map { peer ->
            val isSelected = remoteState.active && remoteState.peerId == peer.deviceId
            val routeType = when (peer.platform) {
                NectarPlatform.TIZEN -> MediaRoute2Info.TYPE_REMOTE_TV
                else -> MediaRoute2Info.TYPE_REMOTE_SPEAKER
            }
            MediaRoute2Info.Builder(peer.deviceId, peer.displayName)
                .addFeature(FEATURE_NECTARCAST)
                .addFeature(MediaRoute2Info.FEATURE_REMOTE_PLAYBACK)
                .setDescription(peer.transportLabel)
                .setConnectionState(
                    if (isSelected) MediaRoute2Info.CONNECTION_STATE_CONNECTED
                    else MediaRoute2Info.CONNECTION_STATE_DISCONNECTED,
                )
                .setVolumeHandling(MediaRoute2Info.PLAYBACK_VOLUME_VARIABLE)
                .setVolumeMax(100)
                .setVolume(if (isSelected) currentVolume else 100)
                .apply {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                        setType(routeType)
                    }
                }
                .build()
        }
        notifyRoutes(routes)
    }

    override fun onCreateSession(
        requestId: Long,
        packageName: String,
        routeId: String,
        sessionHints: Bundle?,
    ) {
        val peer = CadencePlaybackBridge.availableCastPeers.value.firstOrNull { it.deviceId == routeId }
        if (peer == null) {
            notifyRequestFailed(requestId, REASON_ROUTE_NOT_AVAILABLE)
            return
        }
        val sessionId = "nectar-session-${peer.deviceId}"
        activeSessionId = sessionId
        activeRouteId = routeId
        activePeerName = peer.displayName
        currentVolume = (CadencePlaybackBridge.remoteCastState.value.volume * 100f).toInt().coerceIn(0, 100)

        val sessionInfo = RoutingSessionInfo.Builder(sessionId, packageName)
            .setName(peer.displayName)
            .addSelectedRoute(routeId)
            .setVolumeHandling(MediaRoute2Info.PLAYBACK_VOLUME_VARIABLE)
            .setVolumeMax(100)
            .setVolume(currentVolume)
            .build()

        CadencePlaybackBridge.onSelectCastPeerById?.invoke(routeId)
        notifySessionCreated(requestId, sessionInfo)
        publishRoutes(CadencePlaybackBridge.availableCastPeers.value)
    }

    override fun onReleaseSession(requestId: Long, sessionId: String) {
        if (activeSessionId == sessionId) {
            activeSessionId = null
            activeRouteId = null
            CadencePlaybackBridge.onReleaseCastPeer?.invoke()
            notifySessionReleased(sessionId)
            publishRoutes(CadencePlaybackBridge.availableCastPeers.value)
        }
    }

    override fun onSelectRoute(requestId: Long, sessionId: String, routeId: String) {
        onCreateSession(requestId, packageName, routeId, null)
    }

    override fun onDeselectRoute(requestId: Long, sessionId: String, routeId: String) {
        onReleaseSession(requestId, sessionId)
    }

    override fun onTransferToRoute(requestId: Long, sessionId: String, routeId: String) {
        onCreateSession(requestId, packageName, routeId, null)
    }

    override fun onSetRouteVolume(requestId: Long, routeId: String, volume: Int) {
        if (routeId != activeRouteId) {
            notifyRequestFailed(requestId, REASON_ROUTE_NOT_AVAILABLE)
            return
        }
        val clamped = volume.coerceIn(0, 100)
        currentVolume = clamped
        CadencePlaybackBridge.onRemoteSetVolume?.invoke(clamped / 100f)
        updateActiveSessionVolume(clamped)
        publishRoutes(CadencePlaybackBridge.availableCastPeers.value)
    }

    override fun onSetSessionVolume(requestId: Long, sessionId: String, volume: Int) {
        if (sessionId != activeSessionId) {
            notifyRequestFailed(requestId, REASON_REJECTED)
            return
        }
        val clamped = volume.coerceIn(0, 100)
        currentVolume = clamped
        CadencePlaybackBridge.onRemoteSetVolume?.invoke(clamped / 100f)
        updateActiveSessionVolume(clamped)
        publishRoutes(CadencePlaybackBridge.availableCastPeers.value)
    }

    private fun updateActiveSessionVolume(vol: Int) {
        val sid = activeSessionId ?: return
        val rid = activeRouteId ?: return
        val updated = RoutingSessionInfo.Builder(sid, packageName)
            .setName(activePeerName)
            .addSelectedRoute(rid)
            .setVolumeHandling(MediaRoute2Info.PLAYBACK_VOLUME_VARIABLE)
            .setVolumeMax(100)
            .setVolume(vol)
            .build()
        notifySessionUpdated(updated)
    }
}
