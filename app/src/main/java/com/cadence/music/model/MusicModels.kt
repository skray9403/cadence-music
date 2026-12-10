package com.cadence.music.model

import androidx.compose.runtime.Immutable
import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.nectar.NectarLinkUiState

enum class DockStyle(
    val title: String,
    val subtitle: String
) {
    SCROLL_MORPH(
        title = "Scroll-Morph",
        subtitle = "Zero-sum row: nav pill collapses into a squircle while the disc expands into a mini-player on scroll"
    ),
    VINYL_NOTCH(
        title = "Vinyl Notch",
        subtitle = "Peeking 58dp album sleeve with live rounded-rect progress collar and active track pill; flick sleeve to skip"
    ),
    SPLIT_DECK(
        title = "Split Deck",
        subtitle = "Permanent dual-island row pairing a compact 3-icon nav squircle with a pill transport deck"
    )
}

enum class PunchHoleMode(
    val title: String,
    val subtitle: String
) {
    HALO_RING(
        title = "Halo Ring",
        subtitle = "2.5dp progress arc hugging the camera lens in album accent color; tap to play/pause"
    ),
    ACOUSTIC_PILL(
        title = "Acoustic Pill",
        subtitle = "OLED-black pill around the lens with micro artwork dot and 3 live equalizer bars"
    ),
    LYRIC_TICKER(
        title = "Lyric Ticker",
        subtitle = "Slim OLED-black capsule showing active synced lyric or codec tag; tap for Now Playing"
    ),
    BARE(
        title = "Bare",
        subtitle = "Standard unobstructed status bar with no cutout chrome"
    )
}

enum class MotionPreset(val label: String) {
    EXPRESSIVE("Expressive"),
    STANDARD("Standard")
}

enum class ThemePreference(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class LibraryFilter(val label: String) {
    ALL("All"),
    LOSSLESS("Lossless"),
    FAVORITES("Favorites")
}

enum class RepeatMode {
    OFF, ALL, ONE
}

@Immutable
data class CadencePreferences(
    val dockStyle: DockStyle = DockStyle.SCROLL_MORPH,
    val punchHoleMode: PunchHoleMode = PunchHoleMode.HALO_RING,
    val motionPreset: MotionPreset = MotionPreset.EXPRESSIVE,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val dynamicColor: Boolean = false,
    val nowPlayingBlurStrength: Float = 0.085f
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
    val codecLabel: String = "FLAC 24-bit",
    val isLossless: Boolean = true,
    val lyrics: List<String> = emptyList(),
    val ytVideoId: String? = null,
    val syncedLyrics: List<Pair<Long, String>> = emptyList(),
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
    val trackCount: Int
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
data class YtShelf(
    val title: String,
    val tracks: List<Track> = emptyList(),
    val collections: List<YtCollection> = emptyList(),
)

@Immutable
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
    val isUsingSampleLibrary: Boolean = true,
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    val ytHomeTracks: List<Track> = emptyList(),
    val ytSearchResults: List<Track> = emptyList(),
    val ytQueue: List<Track> = emptyList(),
    val isSearchingYt: Boolean = false,
    val isLoadingYtHome: Boolean = false,
    val ytHomeShelves: List<YtShelf> = emptyList(),
    val ytRecommendedTracks: List<Track> = emptyList(),
    val ytAlbums: List<YtCollection> = emptyList(),
    val isLoadingYtBrowse: Boolean = false,
    val nectarLink: NectarLinkUiState = NectarLinkUiState(),
    val lyricsDoc: LyricsDocument? = null,
    val isLoadingLyrics: Boolean = false,
    val showPronunciation: Boolean = true,
    val downloadedTracks: List<Track> = emptyList(),
    val downloadProgress: Map<String, Float> = emptyMap(),
    val preferences: CadencePreferences = CadencePreferences()
) {
    val downloadedVideoIds: Set<String>
        get() = downloadedTracks.mapNotNull { it.ytVideoId }.toSet()

    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

    val activeLyricIndex: Int
        get() {
            val doc = lyricsDoc
            if (doc != null && doc.lines.isNotEmpty()) {
                val adj = (positionMs - doc.offsetMs).coerceAtLeast(0L)
                return doc.lines.indexOfLast { it.startMs <= adj + 300L }.coerceAtLeast(0)
            }
            val track = currentTrack ?: return -1
            if (track.syncedLyrics.isNotEmpty()) {
                return track.syncedLyrics.indexOfLast { it.first <= positionMs + 300L }.coerceAtLeast(0)
            }
            if (track.lyrics.isEmpty()) return -1
            return ((progress * track.lyrics.size).toInt()).coerceIn(0, track.lyrics.lastIndex)
        }

    val activeLyricLine: String
        get() {
            val doc = lyricsDoc
            if (doc != null && doc.lines.isNotEmpty()) {
                val idx = activeLyricIndex
                return doc.lines.getOrNull(idx)?.text ?: currentTrack?.codecLabel.orEmpty()
            }
            val track = currentTrack ?: return ""
            if (track.syncedLyrics.isNotEmpty()) {
                val idx = activeLyricIndex
                return track.syncedLyrics.getOrNull(idx)?.second ?: track.codecLabel
            }
            val idx = activeLyricIndex
            if (idx < 0) return track.codecLabel
            return track.lyrics[idx]
        }

    val filteredTracks: List<Track>
        get() = when (activeFilter) {
            LibraryFilter.ALL -> tracks
            LibraryFilter.LOSSLESS -> tracks.filter { it.isLossless }
            LibraryFilter.FAVORITES -> tracks.filter { it.id in favoriteIds }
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
