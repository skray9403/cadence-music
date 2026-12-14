package com.cadence.music.playback

import com.cadence.music.model.Track
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

    @Volatile var onTogglePlayPause: (() -> Unit)? = null
    @Volatile var onSkipNext: (() -> Unit)? = null
    @Volatile var onSkipPrevious: (() -> Unit)? = null
    @Volatile var onToggleFavorite: (() -> Unit)? = null
    @Volatile var onSeek: ((Float) -> Unit)? = null
    @Volatile var librarySnapshot: List<Track> = emptyList()
    @Volatile var favoritesSnapshot: List<Track> = emptyList()
    @Volatile var downloadsSnapshot: List<Track> = emptyList()
    @Volatile var jioSaavnEnabled: Boolean = true
    @Volatile var isBitPerfectUsbActive: Boolean = false
    @Volatile var onCrossfadeToNext: ((Track, Int) -> Boolean)? = null
    @Volatile var onCrossfadeCompleted: ((Track) -> Unit)? = null
    @Volatile var onSetJioSaavnUpgrade: ((Boolean) -> Unit)? = null
    @Volatile var onSetDacHardwareVolumeDb: ((Float) -> Unit)? = null
    val trackMetadataByVideoId: ConcurrentHashMap<String, Track> = ConcurrentHashMap()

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
