package com.cadence.music.playback

import androidx.compose.runtime.Immutable
import com.cadence.music.model.Track
import com.cadence.music.nectar.NectarPeer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class ResolvedAudioInfo(
    val videoId: String,
    val shortLabel: String,
    val detailLabel: String,
    val loudnessDb: Float? = null,
)

@Immutable
data class LivePlaybackSnapshot(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isFavorite: Boolean = false,
)

@Immutable
data class RemoteCastBridgeState(
    val active: Boolean = false,
    val peerId: String? = null,
    val peerName: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1f,
)

object CadencePlaybackBridge {
    private val _snapshot = MutableStateFlow(LivePlaybackSnapshot())
    val snapshot: StateFlow<LivePlaybackSnapshot> = _snapshot.asStateFlow()

    private val _resolvedAudioByVideo = MutableStateFlow<Map<String, ResolvedAudioInfo>>(emptyMap())
    val resolvedAudioByVideo: StateFlow<Map<String, ResolvedAudioInfo>> = _resolvedAudioByVideo.asStateFlow()

    private val _remoteCastState = MutableStateFlow(RemoteCastBridgeState())
    val remoteCastState: StateFlow<RemoteCastBridgeState> = _remoteCastState.asStateFlow()

    private val _availableCastPeers = MutableStateFlow<List<NectarPeer>>(emptyList())
    val availableCastPeers: StateFlow<List<NectarPeer>> = _availableCastPeers.asStateFlow()

    fun publishResolvedAudio(info: ResolvedAudioInfo?) {
        if (info == null) return
        _resolvedAudioByVideo.value = _resolvedAudioByVideo.value + (info.videoId to info)
    }

    fun publishRemoteCastState(state: RemoteCastBridgeState) {
        _remoteCastState.value = state
        onRemoteCastStateChanged?.invoke(state)
    }

    fun publishCastPeers(peers: List<NectarPeer>) {
        _availableCastPeers.value = peers
        onCastPeersChanged?.invoke(peers)
    }

    @Volatile var onTogglePlayPause: (() -> Unit)? = null
    @Volatile var onSkipNext: (() -> Unit)? = null
    @Volatile var onSkipPrevious: (() -> Unit)? = null
    @Volatile var onToggleFavorite: (() -> Unit)? = null
    @Volatile var onSeek: ((Float) -> Unit)? = null
    @Volatile var onRemoteSetPlaying: ((Boolean) -> Unit)? = null
    @Volatile var onRemoteSeekMs: ((Long) -> Unit)? = null
    @Volatile var onRemoteSetVolume: ((Float) -> Unit)? = null
    @Volatile var onSelectCastPeerById: ((String) -> Unit)? = null
    @Volatile var onReleaseCastPeer: (() -> Unit)? = null
    @Volatile var onRemoteCastStateChanged: ((RemoteCastBridgeState) -> Unit)? = null
    @Volatile var onCastPeersChanged: ((List<NectarPeer>) -> Unit)? = null
    @Volatile var onNectarPairUri: ((String) -> String?)? = null
    @Volatile var onNectarPairPeer: ((NectarPeer) -> Unit)? = null
    @Volatile var onNectarUnpairDevice: ((String) -> Unit)? = null
    @Volatile var onNectarSetMobileDataEnabled: ((Boolean) -> Unit)? = null
    @Volatile var librarySnapshot: List<Track> = emptyList()
    @Volatile var favoritesSnapshot: List<Track> = emptyList()
    @Volatile var downloadsSnapshot: List<Track> = emptyList()

    fun publish(
        track: Track?,
        isPlaying: Boolean,
        positionMs: Long,
        durationMs: Long,
        isFavorite: Boolean,
    ) {
        _snapshot.value = LivePlaybackSnapshot(
            track = track,
            isPlaying = isPlaying,
            positionMs = positionMs,
            durationMs = durationMs,
            isFavorite = isFavorite,
        )
    }
}
