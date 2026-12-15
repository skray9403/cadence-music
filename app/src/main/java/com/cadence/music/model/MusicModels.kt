package com.cadence.music.model

import androidx.compose.runtime.Immutable
import com.cadence.music.audio.UsbAudioState
import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.nectar.NectarLinkUiState

enum class PunchHoleMode {
    HALO_RING,
    ACOUSTIC_PILL,
    LYRIC_TICKER,
    BARE,
}

enum class AppThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED"),
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    LOSSLESS("Lossless"),
    FAVORITES("Favorites"),
    OFFLINE("Offline"),
}

enum class RepeatMode {
    OFF, ALL, ONE,
}

@Immutable
data class CadencePreferences(
    val nowPlayingBlurStrength: Float = 0.085f,
    val appleMusicCrossMatch: Boolean = true,
    val usbDirectAudio: Boolean = true,
    val ytCookie: String = "",
    val appleMusicToken: String = "",
    val dspConfigJson: String = "",
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val breathingBackdropEnabled: Boolean = true,
    val crossfadeSeconds: Int = 0,
    val gaplessPlayback: Boolean = true,
    val autoplayInfinity: Boolean = true,
    val cleanStudioGuard: Boolean = true,
    val smartCacheCapGb: Int = 2,
    val jioSaavnUpgrade: Boolean = true,
    val showPlayerCodecLine: Boolean = false,
    val recentSearchesJson: String = "",
    val hiddenHomeSectionsCsv: String = "",
    val homeSectionOrderCsv: String = "",
    val tidalLosslessEnabled: Boolean = false,
    val qobuzLosslessEnabled: Boolean = false,
    val skipSilence: Boolean = false,
    val wifiAudioQuality: String = "LOSSLESS",
    val cellularAudioQuality: String = "HIGH",
    val spotifySpdcCookie: String = "",
    val seamlessQualityUpgrade: Boolean = true,
    val replayGainMode: String = "OFF",
    val disableNormalizationOnSpeaker: Boolean = true,
    val fadeOnPlayPause: Boolean = true,
    val sleepTimerFadeOut: Boolean = true,
    val stopOnTaskRemoved: Boolean = false,
    val dontRepeatSessionSongs: Boolean = true,
    val playResetsShuffle: Boolean = false,
    val showQueueHistory: Boolean = true,
    val playNextOnSwipe: Boolean = true,
    val hideStatusBarInPlayer: Boolean = false,
    val lyricsStyle: String = "RISE_GLOW",
    val filterNonMusicAudio: Boolean = true,
    val minLocalDurationSec: Int = 30,
    val skipNomediaFolders: Boolean = true,
    val hideVideosFromHome: Boolean = false,
    // Tier 3 — Power User Audio & Content Preferences
    val continueToNextAlbum: Boolean = true,
    val hideSongStatus: Boolean = false,
    val preferMusicOnlyVersion: Boolean = false,
    val squareVideoThumbnails: Boolean = false,
)

@Immutable
data class StatRankItem(
    val name: String,
    val subtitle: String,
    val artUri: String? = null,
    val playCount: Int = 0,
    val totalMs: Long = 0L,
)

@Immutable
data class ListeningStatsSnapshot(
    val totalPlays: Int = 0,
    val totalMinutes: Int = 0,
    val streakDays: Int = 0,
    val topArtists: List<StatRankItem> = emptyList(),
    val topAlbums: List<StatRankItem> = emptyList(),
)

@Immutable
data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val contentUri: String?,
    val artUri: String?,
    val paletteKey: String = "terracotta",
    val codecLabel: String = "YT Music",
    val isLossless: Boolean = false,
    val lyrics: List<String> = emptyList(),
    val ytVideoId: String? = null,
    val syncedLyrics: List<Pair<Long, String>> = emptyList(),
    val motionPosterUrl: String? = null,
    val appleMusicCatalogId: String? = null,
    val appleMusicLibraryId: String? = null,
) {
    val isAppleMusicTrack: Boolean
        get() = appleMusicCatalogId != null || appleMusicLibraryId != null

    val formattedDuration: String
        get() {
            if (durationMs <= 0L) return ""
            val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return "%d:%02d".format(minutes, seconds)
        }
}

@Immutable
data class Album(
    val id: Long,
    val title: String,
    val artist: String,
    val artUri: String?,
    val paletteKey: String,
    val trackCount: Int,
)

@Immutable
data class YtCollection(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val artUri: String?,
    val type: String,
)

@Immutable
data class YtCollectionDetail(
    val browseId: String,
    val title: String,
    val subtitle: String,
    val meta: String?,
    val artUri: String?,
    val type: String,
    val tracks: List<Track> = emptyList(),
    val albums: List<YtCollection> = emptyList(),
    val motionPosterUrl: String? = null,
    val upgradedArtUri: String? = null,
)

@Immutable
data class YtShelf(
    val title: String,
    val tracks: List<Track> = emptyList(),
    val collections: List<YtCollection> = emptyList(),
)

@Immutable
data class AppleMusicLibraryPlaylist(
    val id: String,
    val name: String,
    val trackCount: Int?,
    val isLibrary: Boolean = true,
    val artworkUrl: String? = null,
)

@Immutable
data class PlaybackPosition(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
) {
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

data class PlayerUiState(
    val tracks: List<Track> = emptyList(),
    val albums: List<Album> = emptyList(),
    val favoriteIds: Set<Long> = emptySet(),
    val activeFilter: LibraryFilter = LibraryFilter.ALL,
    val searchQuery: String = "",
    val currentTrack: Track? = null,
    val isPlaying: Boolean = false,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val ytHomeTracks: List<Track> = emptyList(),
    val ytSearchResults: List<Track> = emptyList(),
    val ytSearchArtists: List<YtCollection> = emptyList(),
    val ytSearchAlbums: List<YtCollection> = emptyList(),
    val appleSearchPlaylists: List<YtCollection> = emptyList(),
    val ytQueue: List<Track> = emptyList(),
    val queueHistory: List<Track> = emptyList(),
    val isSearchingYt: Boolean = false,
    val appleSearchResults: List<Track> = emptyList(),
    val appleSearchArtists: List<YtCollection> = emptyList(),
    val appleSearchAlbums: List<YtCollection> = emptyList(),
    val appleDirectSearchPlaylists: List<YtCollection> = emptyList(),
    val appleLibrarySearchResults: List<Track> = emptyList(),
    val isSearchingAppleMusic: Boolean = false,
    val isAppleMusicConnected: Boolean = false,
    val appleMusicPlaylists: List<AppleMusicLibraryPlaylist> = emptyList(),
    val appleMusicRecommendedTracks: List<Track> = emptyList(),
    val appleHomeShelves: List<YtShelf> = emptyList(),
    val appleMusicPlaylistTracks: List<Track> = emptyList(),
    val activeAppleMusicPlaylistId: String? = null,
    val isLoadingAppleMusicLibrary: Boolean = false,
    val appleMusicLibraryError: String? = null,
    val isLoadingYtHome: Boolean = false,
    val ytHomeShelves: List<YtShelf> = emptyList(),
    val ytRecommendedTracks: List<Track> = emptyList(),
    val ytAlbums: List<YtCollection> = emptyList(),
    val isLoadingYtBrowse: Boolean = false,
    val activeYtCollection: YtCollectionDetail? = null,
    val ytAccountName: String? = null,
    val ytAccountHandle: String? = null,
    val ytAccountAvatar: String? = null,
    val nectarLink: NectarLinkUiState = NectarLinkUiState(),
    val usbAudio: UsbAudioState = UsbAudioState(),
    val lyricsDoc: LyricsDocument? = null,
    val isLoadingLyrics: Boolean = false,
    val showPronunciation: Boolean = true,
    val downloadedTracks: List<Track> = emptyList(),
    val downloadProgress: Map<String, Float> = emptyMap(),
    val preferences: CadencePreferences = CadencePreferences(),
    val sleepTimerRemainingMs: Long = 0L,
    val sleepTimerMode: String = "Off",
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val pinnedCollections: List<YtCollection> = emptyList(),
    val listeningStats: ListeningStatsSnapshot = ListeningStatsSnapshot(),
    val isAutoMixing: Boolean = false,
    val toastMessage: String? = null,
    val importStatusMessage: String? = null,
) {
    val isYtLoggedIn: Boolean
        get() = preferences.ytCookie.isNotBlank()

    val downloadedVideoIds: Set<String>
        get() = downloadedTracks.mapNotNull { it.ytVideoId }.toSet()

    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    fun activeLyricIndexAt(posMs: Long, durMs: Long = durationMs): Int {
        val doc = lyricsDoc
        if (doc != null && doc.lines.isNotEmpty()) {
            val target = (posMs - doc.offsetMs).coerceAtLeast(0L) + 300L
            var lo = 0
            var hi = doc.lines.lastIndex
            var ans = 0
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (doc.lines[mid].startMs <= target) {
                    ans = mid
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            return ans
        }
        val track = currentTrack ?: return -1
        if (track.syncedLyrics.isNotEmpty()) {
            val target = posMs + 300L
            var lo = 0
            var hi = track.syncedLyrics.lastIndex
            var ans = 0
            while (lo <= hi) {
                val mid = (lo + hi) ushr 1
                if (track.syncedLyrics[mid].first <= target) {
                    ans = mid
                    lo = mid + 1
                } else {
                    hi = mid - 1
                }
            }
            return ans
        }
        if (track.lyrics.isEmpty()) return -1
        val frac = if (durMs > 0L) (posMs.toFloat() / durMs.toFloat()).coerceIn(0f, 1f) else 0f
        return ((frac * track.lyrics.size).toInt()).coerceIn(0, track.lyrics.lastIndex)
    }

    fun activeLyricLineAt(posMs: Long, durMs: Long = durationMs): String {
        val doc = lyricsDoc
        if (doc != null && doc.lines.isNotEmpty()) {
            val idx = activeLyricIndexAt(posMs, durMs)
            return doc.lines.getOrNull(idx)?.text ?: currentTrack?.codecLabel.orEmpty()
        }
        val track = currentTrack ?: return ""
        if (track.syncedLyrics.isNotEmpty()) {
            val idx = activeLyricIndexAt(posMs, durMs)
            return track.syncedLyrics.getOrNull(idx)?.second ?: track.codecLabel
        }
        val idx = activeLyricIndexAt(posMs, durMs)
        if (idx < 0) return track.codecLabel
        return track.lyrics[idx]
    }

    val activeLyricIndex: Int
        get() = activeLyricIndexAt(positionMs, durationMs)

    val activeLyricLine: String
        get() = activeLyricLineAt(positionMs, durationMs)

    val filteredTracks: List<Track>
        get() = when (activeFilter) {
            LibraryFilter.ALL -> tracks
            LibraryFilter.LOSSLESS -> tracks.filter { it.isLossless }
            LibraryFilter.FAVORITES -> tracks.filter { it.id in favoriteIds }
            LibraryFilter.OFFLINE -> downloadedTracks.ifEmpty { tracks.filter { it.ytVideoId == null } }
        }

    val searchResults: List<Track>
        get() {
            val q = searchQuery.trim()
            if (q.isEmpty()) return tracks
            return tracks.filter {
                it.title.contains(q, ignoreCase = true) ||
                    it.artist.contains(q, ignoreCase = true) ||
                    it.album.contains(q, ignoreCase = true)
            }
        }

    val upNextTracks: List<Track>
        get() {
            if (currentTrack?.ytVideoId != null && ytQueue.isNotEmpty()) {
                val curIdx = ytQueue.indexOfFirst { it.ytVideoId == currentTrack.ytVideoId }
                return if (curIdx >= 0) ytQueue.drop(curIdx + 1) else ytQueue
            }
            if (tracks.isEmpty()) return emptyList()
            val curIdx = tracks.indexOfFirst { it.id == currentTrack?.id }
            if (curIdx < 0) return tracks
            return tracks.drop(curIdx + 1) + tracks.take(curIdx)
        }
}
