package com.cadence.music.playback

import com.cadence.music.model.Track
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AudioStatsSnapshot(
    val sourceLabel: String = "Idle",
    val codec: String = "—",
    val mimeType: String = "—",
    val sampleRateHz: Int = 0,
    val bitDepth: Int = 0,
    val bitrateKbps: Int = 0,
    val channels: Int = 0,
    val networkLabel: String = "Wi-Fi",
    val qualityCeiling: String = "LOSSLESS",
    val normalizationLabel: String = "Off",
)

data class LivePlaybackSnapshot(
    val track: Track? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val isFavorite: Boolean = false,
)

@androidx.compose.runtime.Immutable
data class TrackSourceOption(
    val id: String,          // "apple", "tidal", "qobuz", "jiosaavn", "youtube", "offline"
    val label: String,       // "Apple Music", "Tidal", "Qobuz", "JioSaavn", "YouTube", "Offline"
    val detail: String,      // "Lossless · ALAC/AAC", "Hi-Res FLAC", "320k AAC", "Opus 160k", etc.
    val available: Boolean,
    val isCurrent: Boolean = false,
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
    private val _audioStats = MutableStateFlow(AudioStatsSnapshot())
    val audioStats: StateFlow<AudioStatsSnapshot> = _audioStats.asStateFlow()

    @Volatile var jioSaavnEnabled: Boolean = true
    @Volatile var tidalLosslessEnabled: Boolean = false
    @Volatile var qobuzLosslessEnabled: Boolean = false
    @Volatile var skipSilenceEnabled: Boolean = false
    @Volatile var wifiAudioQuality: String = "LOSSLESS"
    @Volatile var cellularAudioQuality: String = "HIGH"
    @Volatile var isBitPerfectUsbActive: Boolean = false
    @Volatile var onCrossfadeToNext: ((Track, Int) -> Boolean)? = null
    @Volatile var onCrossfadeCompleted: ((Track) -> Unit)? = null
    @Volatile var onSetJioSaavnUpgrade: ((Boolean) -> Unit)? = null
    @Volatile var onSetTidalLossless: ((Boolean) -> Unit)? = null
    @Volatile var onSetQobuzLossless: ((Boolean) -> Unit)? = null
    @Volatile var onSetSkipSilence: ((Boolean) -> Unit)? = null
    @Volatile var onApplySkipSilence: ((Boolean) -> Unit)? = null
    @Volatile var onSetWifiAudioQuality: ((String) -> Unit)? = null
    @Volatile var onSetCellularAudioQuality: ((String) -> Unit)? = null
    @Volatile var onSetSpotifyCookie: ((String) -> Unit)? = null
    @Volatile var onOpenSpotifyPlaylist: ((com.cadence.music.catalog.SpotifySyncedPlaylist) -> Unit)? = null
    @Volatile var onSetDacHardwareVolumeDb: ((Float) -> Unit)? = null
    @Volatile var smartCacheCapGb: Int = 2
    @Volatile var seamlessQualityUpgrade: Boolean = true
    @Volatile var replayGainMode: String = "OFF"
    @Volatile var disableNormalizationOnSpeaker: Boolean = true
    @Volatile var fadeOnPlayPause: Boolean = true
    @Volatile var sleepTimerFadeOut: Boolean = true
    @Volatile var stopOnTaskRemoved: Boolean = false
    @Volatile var isShuffleEnabled: Boolean = false
    @Volatile var onSetSeamlessQualityUpgrade: ((Boolean) -> Unit)? = null
    @Volatile var onSetReplayGainMode: ((String) -> Unit)? = null
    @Volatile var onSetDisableNormalizationOnSpeaker: ((Boolean) -> Unit)? = null
    @Volatile var onSetFadeOnPlayPause: ((Boolean) -> Unit)? = null
    @Volatile var onSetSleepTimerFadeOut: ((Boolean) -> Unit)? = null
    @Volatile var onSetStopOnTaskRemoved: ((Boolean) -> Unit)? = null
    @Volatile var onApplyNormalization: (() -> Unit)? = null
    @Volatile var onSetSleepFadeMultiplier: ((Float) -> Unit)? = null
    @Volatile var onSmoothPlayPause: ((Boolean) -> Boolean)? = null
    @Volatile var lyricsStyle: String = "RISE_GLOW"
    @Volatile var showQueueHistory: Boolean = true
    @Volatile var queueHistorySnapshot: List<Track> = emptyList()
    @Volatile var onSetDontRepeatSessionSongs: ((Boolean) -> Unit)? = null
    @Volatile var onSetPlayResetsShuffle: ((Boolean) -> Unit)? = null
    @Volatile var onSetShowQueueHistory: ((Boolean) -> Unit)? = null
    @Volatile var onSetPlayNextOnSwipe: ((Boolean) -> Unit)? = null
    @Volatile var onSetHideStatusBarInPlayer: ((Boolean) -> Unit)? = null
    @Volatile var onSetLyricsStyle: ((String) -> Unit)? = null
    @Volatile var onSetFilterNonMusicAudio: ((Boolean) -> Unit)? = null
    @Volatile var onSetMinLocalDurationSec: ((Int) -> Unit)? = null
    @Volatile var onSetSkipNomediaFolders: ((Boolean) -> Unit)? = null
    @Volatile var onSetHideVideosFromHome: ((Boolean) -> Unit)? = null
    // Tier 3 — Power User Audio & Content Preferences
    @Volatile var continueToNextAlbum: Boolean = true
    @Volatile var hideSongStatus: Boolean = false
    @Volatile var preferMusicOnlyVersion: Boolean = false
    @Volatile var squareVideoThumbnails: Boolean = false
    @Volatile var onSetContinueToNextAlbum: ((Boolean) -> Unit)? = null
    @Volatile var onSetHideSongStatus: ((Boolean) -> Unit)? = null
    @Volatile var onSetPreferMusicOnlyVersion: ((Boolean) -> Unit)? = null
    @Volatile var onSetSquareVideoThumbnails: ((Boolean) -> Unit)? = null
    // Landscape side-pane collapse callback (preserves NowPlayingSheet composable signature)
    @Volatile var onCollapseLandscapeSidePane: (() -> Unit)? = null
    @Volatile var onDownloadTrackWithQuality: ((com.cadence.music.model.Track, String) -> Unit)? = null
    val trackMetadataByVideoId: ConcurrentHashMap<String, Track> = ConcurrentHashMap()
    val preferredSourceByVideoId: ConcurrentHashMap<String, String> = ConcurrentHashMap()

    private val _availableSources = MutableStateFlow<List<TrackSourceOption>>(emptyList())
    val availableSources: StateFlow<List<TrackSourceOption>> = _availableSources.asStateFlow()

    private val _isCheckingSources = MutableStateFlow(false)
    val isCheckingSources: StateFlow<Boolean> = _isCheckingSources.asStateFlow()

    @Volatile var onRefreshAvailableSources: (() -> Unit)? = null
    @Volatile var onSwitchCurrentTrackSource: ((String) -> Unit)? = null
    @Volatile var onEvictStreamCache: ((String) -> Unit)? = null
    @Volatile var onPreResolveNextTrack: ((Track) -> Unit)? = null
    @Volatile var onShowToast: ((String) -> Unit)? = null

    fun publishAvailableSources(sources: List<TrackSourceOption>, loading: Boolean) {
        _availableSources.value = sources
        _isCheckingSources.value = loading
    }

    fun publishAudioStats(stats: AudioStatsSnapshot) {
        _audioStats.value = stats
    }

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
