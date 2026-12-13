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


enum class DownloadStatus {
    QUEUED,
    DOWNLOADING,
    COMPLETED,
    FAILED,
}

@Immutable
data class DownloadQueueItem(
    val videoId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val artUri: String? = null,
    val status: DownloadStatus = DownloadStatus.QUEUED,
    val progress: Float = 0f,
    val error: String? = null,
    val exportedToMusic: Boolean = false,
)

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
    val autoDownloadOnPlay: Boolean = true,
    val exportDownloadsToMusicFolder: Boolean = true,
    val searchHistoryRaw: String = "",
) {
    fun searchHistoryList(): List<String> = recentSearchEntries().map { it.title }.distinct().take(12)

    fun recentSearchEntries(): List<RecentSearchEntry> = searchHistoryRaw
        .split("\n")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { line -> RecentSearchEntry.decode(line) }
        .distinctBy { "${it.type}:${it.targetId.lowercase()}" }
        .take(15)
}

@Immutable
data class RecentSearchEntry(
    val type: String, // "QUERY" | "ARTIST" | "ALBUM" | "PLAYLIST" | "SONG" | "LOCAL_ALBUM"
    val targetId: String,
    val title: String,
    val subtitle: String = "",
    val artUri: String? = null,
) {
    fun encode(): String {
        fun clean(s: String?) = s.orEmpty().replace("\t", " ").replace("\n", " ").trim()
        return listOf(clean(type), clean(targetId), clean(title), clean(subtitle), clean(artUri)).joinToString("\t")
    }

    companion object {
        fun decode(line: String): RecentSearchEntry {
            val parts = line.split("\t")
            return if (parts.size >= 3) {
                RecentSearchEntry(
                    type = parts[0].ifBlank { "QUERY" },
                    targetId = parts[1],
                    title = parts[2].ifBlank { parts[1] },
                    subtitle = parts.getOrNull(3).orEmpty(),
                    artUri = parts.getOrNull(4)?.takeIf { it.isNotBlank() },
                )
            } else {
                RecentSearchEntry(type = "QUERY", targetId = line, title = line)
            }
        }
    }
}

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
) {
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
data class HomeMoodChip(
    val title: String,
    val params: String,
)

enum class ShelfStyle {
    STANDARD,
    TOP_PICKS_HERO,
    QUICK_PICKS_ROWS,
    LISTEN_AGAIN_GRID,
    LIVE_WIDE,
}

@Immutable
data class YtShelf(
    val title: String,
    val tracks: List<Track> = emptyList(),
    val collections: List<YtCollection> = emptyList(),
    val style: ShelfStyle = ShelfStyle.STANDARD,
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
    val isSearchingYt: Boolean = false,
    val isLoadingYtHome: Boolean = false,
    val ytHomeShelves: List<YtShelf> = emptyList(),
    val homeChips: List<HomeMoodChip> = emptyList(),
    val selectedHomeChip: String? = null,
    val isLoadingMoreHome: Boolean = false,
    val canLoadMoreHome: Boolean = false,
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
    val downloadQueue: List<DownloadQueueItem> = emptyList(),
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
