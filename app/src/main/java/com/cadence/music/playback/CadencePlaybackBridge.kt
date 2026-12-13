package com.cadence.music.playback

import com.cadence.music.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ResolvedAudioInfo(
    val videoId: String,
    val shortLabel: String,
    val detailLabel: String,
    val loudnessDb: Float? = null,
)

data class LivePlaybackSnapshot(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isFavorite: Boolean = false,
)

object CadencePlaybackBridge {
    private val _snapshot = MutableStateFlow(LivePlaybackSnapshot())
    val snapshot: StateFlow<LivePlaybackSnapshot> = _snapshot.asStateFlow()

    private val _resolvedAudio = MutableStateFlow<ResolvedAudioInfo?>(null)
    val resolvedAudio: StateFlow<ResolvedAudioInfo?> = _resolvedAudio.asStateFlow()

    fun publishResolvedAudio(info: ResolvedAudioInfo?) {
        _resolvedAudio.value = info
    }

    @Volatile var onTogglePlayPause: (() -> Unit)? = null
    @Volatile var onSkipNext: (() -> Unit)? = null
    @Volatile var onSkipPrevious: (() -> Unit)? = null
    @Volatile var onToggleFavorite: (() -> Unit)? = null
    @Volatile var onSeek: ((Float) -> Unit)? = null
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
