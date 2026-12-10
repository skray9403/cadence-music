package com.cadence.music.playback

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.cadence.music.data.MediaStoreScanner
import com.cadence.music.data.PreferencesRepository
import com.cadence.music.model.Album
import com.cadence.music.model.DockStyle
import com.cadence.music.model.LibraryFilter
import com.cadence.music.model.MotionPreset
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.PunchHoleMode
import com.cadence.music.model.RepeatMode
import com.cadence.music.model.ThemePreference
import com.cadence.music.model.Track
import com.enes.innertube.InnerTube
import com.enes.innertube.LrcLib
import com.enes.innertube.hiResThumbnail
import com.enes.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var controller: MediaController? = null
    private var searchJob: Job? = null
    private var lyricsJob: Job? = null
    private var radioJob: Job? = null

    init {
        val initialTracks = MediaStoreScanner.sampleTracks()
        _uiState.update {
            it.copy(
                tracks = initialTracks,
                albums = buildAlbums(initialTracks),
                favoriteIds = setOf(101L, 103L, 105L),
                currentTrack = initialTracks.firstOrNull(),
                durationMs = initialTracks.firstOrNull()?.durationMs ?: 0L,
                isUsingSampleLibrary = true
            )
        }

        observePreferences()
        connectMediaController()
        startProgressTicker()
        loadYouTubeMusicHome()
    }

    private fun loadYouTubeMusicHome() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingYtHome = true) }
            val picks = withContext(Dispatchers.IO) {
                runCatching {
                    InnerTube.home(maxPages = 1)
                        .flatMap { shelf -> shelf.items.filterIsInstance<SongItem>() }
                        .distinctBy { it.id }
                        .take(18)
                        .map { it.toCadenceTrack() }
                }.getOrDefault(emptyList())
            }
            _uiState.update {
                it.copy(
                    ytHomeTracks = picks,
                    isLoadingYtHome = false,
                )
            }
        }
    }

    private fun observePreferences() {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
            }
        }
    }

    private fun connectMediaController() {
        viewModelScope.launch {
            val ctx = getApplication<Application>()
            val token = SessionToken(ctx, ComponentName(ctx, CadencePlaybackService::class.java))
            val mediaController = runCatching {
                MediaController.Builder(ctx, token).buildAsync().await()
            }.getOrNull() ?: return@launch

            controller = mediaController
            mediaController.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (_uiState.value.currentTrack?.contentUri != null) {
                        _uiState.update { it.copy(isPlaying = isPlaying) }
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED && _uiState.value.currentTrack?.contentUri != null) {
                        skipNext()
                    }
                }
            })
        }
    }

    private fun startProgressTicker() {
        viewModelScope.launch {
            while (isActive) {
                delay(250L)
                val state = _uiState.value
                val track = state.currentTrack ?: continue
                if (track.contentUri != null && controller != null) {
                    val pos = (controller?.currentPosition ?: state.positionMs).coerceAtLeast(0L)
                    val rawDur = controller?.duration ?: -1L
                    val dur = if (rawDur > 0L) rawDur else track.durationMs.coerceAtLeast(1L)
                    _uiState.update { it.copy(positionMs = pos, durationMs = dur) }
                } else if (state.isPlaying) {
                    val nextPos = state.positionMs + 250L
                    if (nextPos >= track.durationMs) {
                        skipNext()
                    } else {
                        _uiState.update { it.copy(positionMs = nextPos) }
                    }
                }
            }
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasAudioPermission = granted) }
        if (granted) refreshLocalLibrary()
    }

    fun refreshLocalLibrary() {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true) }
            val scanned = MediaStoreScanner.scanLocalAudio(getApplication())
            if (scanned.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        tracks = scanned,
                        albums = buildAlbums(scanned),
                        currentTrack = it.currentTrack?.takeIf { cur ->
                            cur.ytVideoId != null || scanned.any { s -> s.id == cur.id }
                        } ?: scanned.first(),
                        durationMs = it.currentTrack?.durationMs ?: scanned.first().durationMs,
                        isUsingSampleLibrary = false,
                        isScanning = false
                    )
                }
            } else {
                _uiState.update { it.copy(isScanning = false) }
            }
        }
    }

    fun playTrack(track: Track) {
        _uiState.update {
            it.copy(
                currentTrack = track,
                positionMs = 0L,
                durationMs = track.durationMs,
                isPlaying = true
            )
        }
        val uri = track.contentUri
        val mediaController = controller
        if (uri != null && mediaController != null) {
            val item = MediaItem.Builder()
                .setMediaId(track.ytVideoId ?: track.id.toString())
                .setUri(Uri.parse(uri))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(track.title)
                        .setArtist(track.artist)
                        .setAlbumTitle(track.album)
                        .setArtworkUri(track.artUri?.let(Uri::parse))
                        .build()
                )
                .build()
            mediaController.setMediaItem(item)
            mediaController.prepare()
            mediaController.play()
        } else {
            mediaController?.pause()
        }

        // If this is a YouTube Music track, fetch real synced lyrics + Up Next radio queue!
        val videoId = track.ytVideoId
        if (videoId != null) {
            fetchYouTubeLyrics(track, videoId)
            fetchYouTubeRadio(track, videoId)
        }
    }

    private fun fetchYouTubeLyrics(track: Track, videoId: String) {
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            val fetched = withContext(Dispatchers.IO) {
                val durSec = (track.durationMs / 1000L).toInt().takeIf { it > 0 }
                runCatching { LrcLib.lyrics(track.title, track.artist, durSec) }.getOrNull()
                    ?: runCatching { InnerTube.lyrics(videoId) }.getOrNull()
            } ?: return@launch

            val syncedPairs = fetched.synced?.map { it.timeMs to it.text }.orEmpty()
            val plainLines = when {
                syncedPairs.isNotEmpty() -> syncedPairs.map { it.second }
                !fetched.plain.isNullOrBlank() -> fetched.plain.orEmpty().lines().filter { it.isNotBlank() }
                else -> emptyList()
            }
            if (plainLines.isNotEmpty()) {
                _uiState.update { state ->
                    if (state.currentTrack?.ytVideoId == videoId) {
                        state.copy(
                            currentTrack = state.currentTrack.copy(
                                lyrics = plainLines,
                                syncedLyrics = syncedPairs,
                            )
                        )
                    } else state
                }
            }
        }
    }

    private fun fetchYouTubeRadio(track: Track, videoId: String) {
        if (_uiState.value.ytQueue.any { it.ytVideoId == videoId }) return
        radioJob?.cancel()
        radioJob = viewModelScope.launch {
            val radioTracks = withContext(Dispatchers.IO) {
                runCatching {
                    InnerTube.radio(videoId)
                        .distinctBy { it.id }
                        .take(20)
                        .map { it.toCadenceTrack() }
                }.getOrDefault(emptyList())
            }
            if (radioTracks.isNotEmpty()) {
                val merged = (listOf(track) + radioTracks.filter { it.ytVideoId != videoId })
                _uiState.update { it.copy(ytQueue = merged) }
            }
        }
    }

    fun togglePlayPause() {
        val current = _uiState.value.currentTrack ?: _uiState.value.tracks.firstOrNull() ?: return
        if (_uiState.value.currentTrack == null) {
            playTrack(current)
            return
        }
        val nextPlaying = !_uiState.value.isPlaying
        _uiState.update { it.copy(isPlaying = nextPlaying) }
        if (current.contentUri != null) {
            if (nextPlaying) controller?.play() else controller?.pause()
        }
    }

    fun skipNext() {
        val state = _uiState.value
        val cur = state.currentTrack
        val list = if (cur?.ytVideoId != null && state.ytQueue.isNotEmpty()) state.ytQueue else state.tracks
        if (list.isEmpty()) return
        if (state.repeatMode == RepeatMode.ONE && cur != null) {
            playTrack(cur)
            return
        }
        if (state.isShuffleEnabled && list.size > 1) {
            val candidates = list.filter { it.id != cur?.id }
            playTrack(candidates.random())
            return
        }
        val curIdx = list.indexOfFirst { it.id == cur?.id }
        playTrack(list[(curIdx + 1).mod(list.size)])
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(isShuffleEnabled = !it.isShuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _uiState.update { state ->
            val next = when (state.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            state.copy(repeatMode = next)
        }
    }

    fun skipPrevious() {
        val state = _uiState.value
        val cur = state.currentTrack
        val list = if (cur?.ytVideoId != null && state.ytQueue.isNotEmpty()) state.ytQueue else state.tracks
        if (list.isEmpty()) return
        if (state.positionMs > 3_500L) {
            seekTo(0f)
            return
        }
        val curIdx = list.indexOfFirst { it.id == cur?.id }
        playTrack(list[(curIdx - 1).mod(list.size)])
    }

    fun shuffleAll() {
        val list = _uiState.value.tracks
        if (list.isEmpty()) return
        playTrack(list.random())
    }

    fun seekTo(fraction: Float) {
        val dur = _uiState.value.durationMs.coerceAtLeast(1L)
        val targetMs = (fraction.coerceIn(0f, 1f) * dur).toLong()
        _uiState.update { it.copy(positionMs = targetMs) }
        if (_uiState.value.currentTrack?.contentUri != null) {
            controller?.seekTo(targetMs)
        }
    }

    fun setFilter(filter: LibraryFilter) {
        _uiState.update { it.copy(activeFilter = filter) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val trimmed = query.trim()
        if (trimmed.length < 2) {
            _uiState.update { it.copy(ytSearchResults = emptyList(), isSearchingYt = false) }
            return
        }
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingYt = true) }
            delay(350L)
            val results = withContext(Dispatchers.IO) {
                runCatching {
                    InnerTube.searchSongs(trimmed)
                        .distinctBy { it.id }
                        .take(20)
                        .map { it.toCadenceTrack() }
                }.getOrDefault(emptyList())
            }
            _uiState.update { it.copy(ytSearchResults = results, isSearchingYt = false) }
        }
    }

    fun toggleFavorite(trackId: Long) {
        _uiState.update { state ->
            val updated = if (trackId in state.favoriteIds) state.favoriteIds - trackId else state.favoriteIds + trackId
            state.copy(favoriteIds = updated)
        }
    }

    fun setDockStyle(style: DockStyle) { viewModelScope.launch { prefsRepo.setDockStyle(style) } }
    fun setPunchHoleMode(mode: PunchHoleMode) { viewModelScope.launch { prefsRepo.setPunchHoleMode(mode) } }
    fun setMotionPreset(preset: MotionPreset) { viewModelScope.launch { prefsRepo.setMotionPreset(preset) } }
    fun setThemePreference(theme: ThemePreference) { viewModelScope.launch { prefsRepo.setThemePreference(theme) } }
    fun setDynamicColor(enabled: Boolean) { viewModelScope.launch { prefsRepo.setDynamicColor(enabled) } }

    private fun buildAlbums(tracks: List<Track>): List<Album> =
        tracks.groupBy { it.albumId }.map { (albumId, items) ->
            val first = items.first()
            Album(
                id = albumId,
                title = first.album,
                artist = first.artist,
                artUri = first.artUri,
                paletteKey = first.paletteKey,
                trackCount = items.size
            )
        }

    override fun onCleared() {
        controller?.release()
        controller = null
        super.onCleared()
    }
}

private fun SongItem.toCadenceTrack(): Track {
    val durMs = parseDurationMs(durationText)
    val numericId = id.hashCode().toLong() and 0x7FFFFFFFL or 0x40000000L
    return Track(
        id = numericId,
        title = title,
        artist = artists.ifBlank { "YouTube Music" },
        album = album ?: "YouTube Music",
        albumId = (albumId ?: id).hashCode().toLong(),
        durationMs = if (durMs > 0L) durMs else 210_000L,
        contentUri = CadencePlaybackService.ytPlaceholderUri(id),
        artUri = thumbnailUrl?.let { hiResThumbnail(it, 544) },
        paletteKey = "cobalt",
        codecLabel = "YT Music",
        isLossless = true,
        lyrics = emptyList(),
        ytVideoId = id,
        syncedLyrics = emptyList(),
    )
}

private fun parseDurationMs(text: String?): Long {
    if (text.isNullOrBlank()) return 0L
    val parts = text.trim().split(":").mapNotNull { it.toLongOrNull() }
    return when (parts.size) {
        2 -> (parts[0] * 60L + parts[1]) * 1000L
        3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]) * 1000L
        else -> 0L
    }
}
