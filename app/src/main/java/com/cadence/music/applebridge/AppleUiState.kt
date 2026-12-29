package com.cadence.music.applebridge

import androidx.compose.runtime.Immutable
import com.cadence.music.appleui.AppleRepeatMode
import com.cadence.music.appleui.AppleTrack

@Immutable
data class SourceHealthUiRow(
    val providerId: String,
    val displayName: String,
    val state: String,
    val lastLatencyMs: Long = 0L,
    val inCooldown: Boolean = false,
    val lastError: String? = null,
)

@Immutable
data class AppleCollectionSummary(
    val id: String,
    val browseId: String,
    val title: String,
    val subtitle: String,
    val artUrl: String? = null,
    val type: String = "ALBUM",
    val isApplePlaylist: Boolean = false,
)

@Immutable
data class AppleShelf(
    val title: String,
    val tracks: List<AppleTrack> = emptyList(),
    val collections: List<AppleCollectionSummary> = emptyList(),
)

@Immutable
data class AppleCollectionDetailState(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val meta: String? = null,
    val artUrl: String? = null,
    val type: String = "ALBUM",
    val tracks: List<AppleTrack> = emptyList(),
    val albums: List<AppleCollectionSummary> = emptyList(),
    val isLoading: Boolean = false,
)

@Immutable
data class AppleSettingsSnapshot(
    val waitForBestSource: Boolean = false,
    val preferOnlineLosslessOverDownloads: Boolean = false,
    val usbDirectAudio: Boolean = true,
    val bitPerfectActive: Boolean = false,
    val bitPerfectStatusLabel: String = "Standard Output",
    val openSubsonicEnabled: Boolean = false,
    val tidalLosslessEnabled: Boolean = false,
    val qobuzLosslessEnabled: Boolean = false,
    val jioSaavnUpgrade: Boolean = true,
    val skipSilence: Boolean = false,
    val sleepTimerMode: String = "Off",
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val wifiAudioQuality: String = "LOSSLESS",
    val cellularAudioQuality: String = "HIGH",
    val seamlessQualityUpgrade: Boolean = true,
    val appleMusicCrossMatch: Boolean = true,
    val showPlayerCodecLine: Boolean = false,
    val activeLyricsSource: String = "",
)

@Immutable
data class AppleBridgeUiState(
    val tracks: List<AppleTrack> = emptyList(),
    val currentTrack: AppleTrack? = null,
    val queue: List<AppleTrack> = emptyList(),
    val isPlaying: Boolean = false,
    val progressFraction: Float = 0f,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: AppleRepeatMode = AppleRepeatMode.OFF,
    val autoplayEnabled: Boolean = true,
    val vocalLevel: Float = 1f,
    val audioBadge: String = "Lossless",
    val isBitPerfectActive: Boolean = false,
    val isFavorite: Boolean = false,
    val sourceHealthRows: List<SourceHealthUiRow> = emptyList(),
    val settings: AppleSettingsSnapshot = AppleSettingsSnapshot(),
    val searchQuery: String = "",
    val searchResults: List<AppleTrack> = emptyList(),
    val searchArtists: List<AppleCollectionSummary> = emptyList(),
    val searchAlbums: List<AppleCollectionSummary> = emptyList(),
    val searchPlaylists: List<AppleCollectionSummary> = emptyList(),
    val librarySearchResults: List<AppleTrack> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val isSearching: Boolean = false,
    val homeShelves: List<AppleShelf> = emptyList(),
    val recommendedTracks: List<AppleTrack> = emptyList(),
    val recentlyPlayedTracks: List<AppleTrack> = emptyList(),
    val libraryTracks: List<AppleTrack> = emptyList(),
    val libraryPlaylists: List<AppleCollectionSummary> = emptyList(),
    val libraryAlbums: List<AppleCollectionSummary> = emptyList(),
    val favoriteTrackIds: Set<String> = emptySet(),
    val pinnedBrowseIds: Set<String> = emptySet(),
    val activeCollection: AppleCollectionDetailState? = null,
    val isLoadingCollection: Boolean = false,
    val isLoadingHome: Boolean = false,
    val isLoadingLyrics: Boolean = false,
    val toastMessage: String? = null,
    val positionMsProvider: () -> Long = { positionMs },
    val durationMsProvider: () -> Long = { durationMs },
)

interface AppleBridgeActions {
    fun onPlayPause()
    fun onSkipNext()
    fun onSkipPrevious()
    fun onSeekFraction(fraction: Float)
    fun onSelectTrack(track: AppleTrack)
    fun onToggleShuffle()
    fun onCycleRepeat()
    fun onToggleFavorite()
    fun onSearchQueryChange(query: String)
    fun onToggleWaitForBestSource(enabled: Boolean)
    fun onTogglePreferOnlineLossless(enabled: Boolean)
    fun onToggleUsbDirectAudio(enabled: Boolean)
    fun onToggleTidal(enabled: Boolean)
    fun onToggleQobuz(enabled: Boolean)
    fun onToggleJioSaavn(enabled: Boolean)
    fun onToggleSkipSilence(enabled: Boolean)
    fun onSetSleepTimer(mode: String)
    fun onSetSpeedPitch(speed: Float, pitch: Float)
    fun onResetCircuitBreakers()
    fun onSetWifiAudioQuality(quality: String) {}
    fun onSetCellularAudioQuality(quality: String) {}
    fun onToggleSeamlessQualityUpgrade(enabled: Boolean) {}
    fun onToggleAppleMusicCrossMatch(enabled: Boolean) {}
    fun onSelectLyricsProviderForTrack(provider: String?) {}
    fun onToggleAutoplay(enabled: Boolean) {}
    fun onSetVocalLevel(level: Float) {}
    fun onReorderUpcoming(fromIndex: Int, toIndex: Int) {}
    fun onOpenCollection(browseId: String, isApplePlaylist: Boolean = false) {}
    fun onOpenArtistByTrack(track: AppleTrack) {}
    fun onOpenAlbumByTrack(track: AppleTrack) {}
    fun onCloseCollection() {}
    fun onPlayCollectionTracks(tracks: List<AppleTrack>, startTrack: AppleTrack, shuffle: Boolean = false) {}
    fun onStartMoodStation(mood: String) {}
    fun onStartSongRadio(track: AppleTrack) {}
    fun onToggleFavoriteTrack(track: AppleTrack) {}
    fun onTogglePinCollection(collection: AppleCollectionSummary) {}
    fun onPlayNextInQueue(track: AppleTrack) {}
    fun onDownloadTrack(track: AppleTrack) {}
    fun onShuffleAllLibrary() {}
    fun onRefreshHome() {}
    fun onAddRecentSearch(query: String) {}
    fun onClearRecentSearches() {}
}
