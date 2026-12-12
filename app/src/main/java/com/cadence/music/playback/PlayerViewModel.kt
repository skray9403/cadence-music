package com.cadence.music.playback

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.webkit.CookieManager
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.cadence.music.audio.UsbAudioController
import com.cadence.music.audio.dsp.CadenceDspConfig
import com.cadence.music.audio.dsp.CadenceDspStore
import com.cadence.music.applemusic.AppleMusicQueueEntry
import com.cadence.music.applemusic.AppleMusicDirectSessionManager
import com.cadence.music.applemusic.AppleMusicDirectState
import com.druware.musickit.MusicPlaybackState
import com.druware.musickit.MusicSong
import com.druware.musickit.artworkUrl
import com.cadence.music.catalog.AppleMusicMatch
import com.cadence.music.catalog.AppleMusicMatcher
import com.cadence.music.data.MediaStoreScanner
import com.cadence.music.data.PreferencesRepository
import com.cadence.music.download.CadenceDownloadManager
import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.lyrics.LyricsRepository
import com.cadence.music.lyrics.LyricsRomanizer
import com.cadence.music.lyrics.SyncedLyricLine
import com.cadence.music.model.Album
import com.cadence.music.model.AppleMusicLibraryPlaylist
import com.cadence.music.model.LibraryFilter
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.RepeatMode
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.model.YtCollectionDetail
import com.cadence.music.model.YtShelf
import com.cadence.music.nectar.IncomingHandoff
import com.cadence.music.nectar.NectarLinkManager
import com.cadence.music.nectar.NectarPeer
import com.enes.innertube.InnerTube
import com.enes.innertube.hiResThumbnail
import com.enes.innertube.models.CollectionItem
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
    private var activeAppleQueueEntries: List<AppleMusicQueueEntry> = emptyList()
    private var searchJob: Job? = null
    private var lyricsJob: Job? = null
    private var radioJob: Job? = null
    private var appleMatchJob: Job? = null
    private var appleMusicSearchJob: Job? = null
    private var appleMusicStateJob: Job? = null
    private var appleMusicPlayerJob: Job? = null
    private var appleMusicSongJob: Job? = null
    private var appleMusicLibraryJob: Job? = null
    private var appleMusicDirectManager: AppleMusicDirectSessionManager? = null
    private var localTracks: List<Track> = emptyList()
    private var lastAppliedCookie: String? = null
    private var dspRestored = false

    private val usbAudioController = UsbAudioController(application.applicationContext)

    private val nectarLinkManager = NectarLinkManager(
        context = application.applicationContext,
        scope = viewModelScope,
        onIncomingHandoff = ::handleIncomingNectarHandoff,
        onIncomingCommand = ::handleIncomingNectarCommand,
    )

    init {
        val downloaded = CadenceDownloadManager.loadDownloadedTracks(application.applicationContext)
        _uiState.update {
            it.copy(
                tracks = downloaded,
                albums = buildAlbums(downloaded),
                currentTrack = downloaded.firstOrNull(),
                durationMs = downloaded.firstOrNull()?.durationMs ?: 0L,
                downloadedTracks = downloaded,
            )
        }

        downloaded.firstOrNull()?.let { resolveLyricsForTrack(it) }
        observePreferences()
        connectMediaController()
        startProgressTicker()
        // Deferred: NectarLink NSD starts on demand when user opens NectarLink (avoids Android 17 NsdPickerActivity on cold start)
        usbAudioController.start(enabled = true)
        viewModelScope.launch {
            nectarLinkManager.state.collect { nlState ->
                _uiState.update { it.copy(nectarLink = nlState) }
            }
        }
        viewModelScope.launch {
            usbAudioController.state.collect { usbState ->
                CadenceDspStore.setUsbBitPerfectActive(usbState.isBitPerfectActive)
                _uiState.update { it.copy(usbAudio = usbState) }
            }
        }
    }


    fun attachAppleMusicDirectManager(manager: AppleMusicDirectSessionManager) {
        if (appleMusicDirectManager === manager) return
        appleMusicDirectManager = manager
        appleMusicStateJob?.cancel()
        appleMusicPlayerJob?.cancel()
        appleMusicSongJob?.cancel()

        appleMusicStateJob = viewModelScope.launch {
            manager.state.collect { connection ->
                _uiState.update { it.copy(isAppleMusicConnected = connection is AppleMusicDirectState.Connected) }
                if (connection !is AppleMusicDirectState.Connected) {
                    appleMusicLibraryJob?.cancel()
                    _uiState.update {
                        it.copy(
                            appleSearchResults = emptyList(),
                            appleLibrarySearchResults = emptyList(),
                            isSearchingAppleMusic = false,
                            appleMusicPlaylists = emptyList(),
                            appleMusicPlaylistTracks = emptyList(),
                            activeAppleMusicPlaylistId = null,
                            isLoadingAppleMusicLibrary = false,
                            appleMusicLibraryError = null,
                        )
                    }
                } else {
                    val query = _uiState.value.searchQuery.trim()
                    if (query.length >= 2) searchAppleMusicCatalog(query)
                    refreshAppleMusicLibrary()
                }
            }
        }
        appleMusicPlayerJob = viewModelScope.launch {
            manager.playbackState.collect { playback ->
                if (_uiState.value.currentTrack?.isAppleMusicTrack == true) {
                    _uiState.update {
                        it.copy(isPlaying = playback == MusicPlaybackState.Playing ||
                            playback == MusicPlaybackState.Loading ||
                            playback == MusicPlaybackState.Waiting)
                    }
                }
            }
        }
        appleMusicSongJob = viewModelScope.launch {
            manager.currentSong.collect { song ->
                if (song != null && _uiState.value.currentTrack?.isAppleMusicTrack == true) {
                    val track = song.toAppleCadenceTrack()
                    _uiState.update {
                        if (it.currentTrack?.isAppleMusicTrack == true) {
                            it.copy(currentTrack = track, durationMs = track.durationMs)
                        } else it
                    }
                }
            }
        }
    }

    fun refreshAppleMusicLibrary() {
        val manager = appleMusicDirectManager ?: return
        if (!manager.isReadyForCatalog || !_uiState.value.isAppleMusicConnected) return
        appleMusicLibraryJob?.cancel()
        appleMusicLibraryJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingAppleMusicLibrary = true, appleMusicLibraryError = null) }
            runCatching {
                manager.getLibraryPlaylists().map { playlist ->
                    AppleMusicLibraryPlaylist(
                        id = playlist.id,
                        name = playlist.name,
                        trackCount = playlist.trackCount,
                        isLibrary = playlist.isLibrary,
                    )
                }
            }.onSuccess { playlists ->
                _uiState.update {
                    it.copy(
                        appleMusicPlaylists = playlists,
                        isLoadingAppleMusicLibrary = false,
                        appleMusicLibraryError = null,
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isLoadingAppleMusicLibrary = false,
                        appleMusicLibraryError = error.message ?: "Could not load Apple Music library.",
                    )
                }
            }
        }
    }

    fun openAppleMusicPlaylist(playlistId: String) {
        val manager = appleMusicDirectManager ?: return
        appleMusicLibraryJob?.cancel()
        appleMusicLibraryJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeAppleMusicPlaylistId = playlistId,
                    appleMusicPlaylistTracks = emptyList(),
                    isLoadingAppleMusicLibrary = true,
                    appleMusicLibraryError = null,
                )
            }
            runCatching {
                manager.getLibraryPlaylistTracks(playlistId).map { it.toAppleCadenceTrack() }
            }.onSuccess { tracks ->
                _uiState.update { state ->
                    if (state.activeAppleMusicPlaylistId == playlistId) {
                        state.copy(
                            appleMusicPlaylistTracks = tracks,
                            isLoadingAppleMusicLibrary = false,
                            appleMusicLibraryError = null,
                        )
                    } else state
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    if (state.activeAppleMusicPlaylistId == playlistId) {
                        state.copy(
                            isLoadingAppleMusicLibrary = false,
                            appleMusicLibraryError = error.message ?: "Could not load this Apple Music playlist.",
                        )
                    } else state
                }
            }
        }
    }

    fun closeAppleMusicPlaylist() {
        appleMusicLibraryJob?.cancel()
        _uiState.update {
            it.copy(
                activeAppleMusicPlaylistId = null,
                appleMusicPlaylistTracks = emptyList(),
                isLoadingAppleMusicLibrary = false,
                appleMusicLibraryError = null,
            )
        }
    }

    fun playAppleMusicLibraryTrack(track: Track) {
        val state = _uiState.value
        val tracks = state.appleMusicPlaylistTracks
        val startIndex = tracks.indexOfFirst { it.id == track.id }.takeIf { it >= 0 } ?: 0
        if (tracks.isEmpty()) {
            playTrack(track)
            return
        }
        val manager = appleMusicDirectManager ?: return
        controller?.stop()
        controller?.clearMediaItems()
        _uiState.update {
            it.copy(
                currentTrack = track,
                positionMs = 0L,
                durationMs = track.durationMs,
                isPlaying = true,
                lyricsDoc = null,
            )
        }
        resolveLyricsForTrack(track)
        viewModelScope.launch {
            runCatching { manager.playCadenceTracksQueue(tracks, startIndex) }.onFailure { error ->
                _uiState.update { it.copy(isPlaying = false) }
                Toast.makeText(
                    getApplication(),
                    error.message ?: "Apple Music playlist playback failed",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun searchAppleMusicCatalog(query: String) {
        appleMusicSearchJob?.cancel()
        val manager = appleMusicDirectManager
        if (manager == null || !manager.isReadyForCatalog || query.length < 2) {
            _uiState.update {
                it.copy(
                    appleSearchResults = emptyList(),
                    appleLibrarySearchResults = emptyList(),
                    isSearchingAppleMusic = false,
                )
            }
            return
        }
        appleMusicSearchJob = viewModelScope.launch {
            delay(250L)
            _uiState.update { it.copy(isSearchingAppleMusic = true) }
            val results = runCatching {
                manager.searchCatalogSongs(query, 12).map { it.toAppleCadenceTrack() }
            }.getOrDefault(emptyList())
            val libraryResults = if (_uiState.value.isAppleMusicConnected) {
                runCatching {
                    manager.searchLibrarySongs(query, 12).map { it.toAppleCadenceTrack() }
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            if (_uiState.value.searchQuery.trim() == query) {
                _uiState.update {
                    it.copy(
                        appleSearchResults = results,
                        appleLibrarySearchResults = libraryResults,
                        isSearchingAppleMusic = false,
                    )
                }
            }
        }
    }

    fun refreshYouTubeHome() {
        loadYouTubeMusicHome()
    }

    private fun loadYouTubeMusicHome() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingYtHome = true) }
            val (shelves, allSongs, allCollections) = withContext(Dispatchers.IO) {
                val homeShelves = runCatching { InnerTube.home(maxPages = 2) }.getOrDefault(emptyList())
                val exploreShelves = runCatching { InnerTube.explore() }.getOrDefault(emptyList())
                val chartShelves = runCatching { InnerTube.charts() }.getOrDefault(emptyList())
                val historySongs = if (InnerTube.isLoggedIn) {
                    runCatching { InnerTube.history().take(18).map { it.toCadenceTrack() } }.getOrDefault(emptyList())
                } else emptyList()
                val likedPlaylists = if (InnerTube.isLoggedIn) {
                    runCatching { InnerTube.library("FEmusic_liked_playlists").map { it.toYtCollection() } }.getOrDefault(emptyList())
                } else emptyList()
                val likedAlbums = if (InnerTube.isLoggedIn) {
                    runCatching { InnerTube.library("FEmusic_liked_albums").map { it.toYtCollection() } }.getOrDefault(emptyList())
                } else emptyList()

                val merged = (homeShelves + exploreShelves + chartShelves)
                    .filter { it.items.isNotEmpty() }
                    .distinctBy { it.title.lowercase() }

                val baseShelves = merged.mapNotNull { shelf ->
                    val songs = shelf.items.filterIsInstance<SongItem>()
                        .distinctBy { it.id }
                        .take(18)
                        .map { it.toCadenceTrack() }
                    val cols = shelf.items.filterIsInstance<CollectionItem>()
                        .distinctBy { it.browseId }
                        .take(14)
                        .map { it.toYtCollection() }
                    if (songs.isEmpty() && cols.isEmpty()) null
                    else YtShelf(
                        title = shelf.title.ifBlank { "Recommended" },
                        tracks = songs,
                        collections = cols,
                    )
                }

                val mappedShelves = buildList {
                    if (historySongs.isNotEmpty()) {
                        add(YtShelf(title = "Listen Again", tracks = historySongs))
                    }
                    if (likedPlaylists.isNotEmpty()) {
                        add(YtShelf(title = "Your YouTube Playlists", collections = likedPlaylists))
                    }
                    addAll(baseShelves)
                }.take(8)

                val songsFlat = (historySongs + mappedShelves.flatMap { it.tracks }).distinctBy { it.ytVideoId ?: it.id }
                val colsFlat = (likedAlbums + likedPlaylists + mappedShelves.flatMap { it.collections }).distinctBy { it.browseId }
                Triple(mappedShelves, songsFlat, colsFlat)
            }

            _uiState.update { state ->
                val mergedLibrary = (localTracks + state.downloadedTracks + allSongs).distinctBy { it.ytVideoId ?: it.id }
                val nextCurrent = state.currentTrack ?: mergedLibrary.firstOrNull()
                state.copy(
                    tracks = mergedLibrary,
                    albums = buildAlbums(mergedLibrary),
                    currentTrack = nextCurrent,
                    durationMs = nextCurrent?.durationMs ?: state.durationMs,
                    ytHomeTracks = allSongs.take(24),
                    ytHomeShelves = shelves,
                    ytRecommendedTracks = if (state.ytRecommendedTracks.isEmpty()) allSongs.take(18) else state.ytRecommendedTracks,
                    ytAlbums = allCollections,
                    isLoadingYtHome = false,
                )
            }
        }
    }

    fun openYtCollection(browseId: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoadingYtBrowse = true,
                    activeYtCollection = YtCollectionDetail(
                        browseId = browseId,
                        title = "Loading…",
                        subtitle = "",
                        meta = null,
                        artUri = null,
                        type = "ALBUM",
                    ),
                )
            }
            val detail = withContext(Dispatchers.IO) {
                runCatching {
                    val page = InnerTube.browse(browseId)
                    val directSongs = page.songs.map { it.toCadenceTrack() }
                    val shelfSongs = page.shelves.flatMap { it.items.filterIsInstance<SongItem>() }
                        .distinctBy { it.id }
                        .map { it.toCadenceTrack() }
                    val tracks = if (directSongs.isNotEmpty()) directSongs else shelfSongs
                    val subAlbums = page.shelves
                        .flatMap { it.items.filterIsInstance<com.enes.innertube.models.CollectionItem>() }
                        .distinctBy { it.browseId }
                        .take(16)
                        .map {
                            YtCollection(
                                browseId = it.browseId,
                                title = it.title,
                                subtitle = it.subtitle ?: it.type.name.lowercase().replaceFirstChar { c -> c.uppercase() },
                                artUri = it.thumbnailUrl,
                                type = it.type.name,
                            )
                        }
                    YtCollectionDetail(
                        browseId = page.browseId,
                        title = page.title.ifBlank { "Collection" },
                        subtitle = page.strapline ?: page.subtitle ?: "",
                        meta = page.meta,
                        artUri = page.thumbnailUrl ?: tracks.firstOrNull()?.artUri,
                        type = page.type.name,
                        tracks = tracks,
                        albums = subAlbums,
                    )
                }.getOrNull()
            }
            if (detail != null) {
                _uiState.update { it.copy(isLoadingYtBrowse = false, activeYtCollection = detail) }
                // Only enrich ALBUM and ARTIST with Apple Music curated portraits & Motion Posters (NEVER PLAYLIST!)
                val isArtist = detail.type.equals("ARTIST", ignoreCase = true)
                val isPlaylist = detail.type.equals("PLAYLIST", ignoreCase = true)
                if (!isPlaylist) {
                    launch {
                        val match = AppleMusicMatcher.matchCollection(
                            title = detail.title,
                            subtitle = detail.subtitle,
                            isArtist = isArtist,
                        )
                        if (match != null && (match.motionPosterUrl != null || match.artworkUrl != null)) {
                            _uiState.update { state ->
                                val cur = state.activeYtCollection
                                if (cur != null && cur.browseId == detail.browseId) {
                                    val enrichedMeta = cur.meta ?: listOfNotNull(match.genre, match.releaseYear)
                                        .takeIf { it.isNotEmpty() }?.joinToString(" · ")
                                    state.copy(
                                        activeYtCollection = cur.copy(
                                            upgradedArtUri = match.artworkUrl,
                                            motionPosterUrl = match.motionPosterUrl,
                                            meta = enrichedMeta,
                                        ),
                                    )
                                } else {
                                    state
                                }
                            }
                        }
                    }
                }
            } else {
                _uiState.update { it.copy(isLoadingYtBrowse = false, activeYtCollection = null) }
                Toast.makeText(ctx, "Couldn't load page", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openArtistForTrack(track: Track) {
        val primaryArtist = track.artist.split(",", "&", "feat.", "ft.", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty()
        if (primaryArtist.isBlank() || primaryArtist.equals("YouTube Music", ignoreCase = true)) return
        viewModelScope.launch {
            val browseId = withContext(Dispatchers.IO) {
                runCatching {
                    val res = InnerTube.search(primaryArtist)
                    res.topCollection?.takeIf { it.type.name == "ARTIST" }?.browseId
                        ?: res.artists.firstOrNull()?.browseId
                }.getOrNull()
            }
            if (!browseId.isNullOrBlank()) {
                openYtCollection(browseId)
            }
        }
    }

    fun openAlbumForTrack(track: Track) {
        val albumName = track.album.trim()
        if (albumName.isBlank() || albumName.equals("YouTube Music", ignoreCase = true)) return
        val primaryArtist = track.artist.split(",", "&", "feat.", "ft.", ignoreCase = true)
            .firstOrNull()?.trim().orEmpty()
        viewModelScope.launch {
            val browseId = withContext(Dispatchers.IO) {
                runCatching {
                    val res = InnerTube.search("$albumName $primaryArtist".trim())
                    res.topCollection?.takeIf { it.type.name == "ALBUM" }?.browseId
                        ?: res.albums.firstOrNull()?.browseId
                }.getOrNull()
            }
            if (!browseId.isNullOrBlank()) {
                openYtCollection(browseId)
            }
        }
    }

    fun closeYtCollection() {
        _uiState.update { it.copy(activeYtCollection = null, isLoadingYtBrowse = false) }
    }

    fun playFromYtCollection(tracks: List<Track>, startTrack: Track) {
        if (tracks.isEmpty()) return
        _uiState.update { it.copy(ytQueue = tracks) }
        playTrack(startTrack)
    }

    private fun observePreferences() {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                _uiState.update { it.copy(preferences = prefs) }
                usbAudioController.setDirectEnabled(prefs.usbDirectAudio)
                if (!dspRestored && prefs.dspConfigJson.isNotBlank()) {
                    dspRestored = true
                    CadenceDspStore.deserialize(prefs.dspConfigJson)?.let { CadenceDspStore.update(it) }
                }
                if (lastAppliedCookie != prefs.ytCookie) {
                    lastAppliedCookie = prefs.ytCookie
                    InnerTube.cookie = prefs.ytCookie.ifBlank { null }
                    if (prefs.ytCookie.isNotBlank()) {
                        fetchYouTubeAccountInfo()
                    } else {
                        _uiState.update {
                            it.copy(
                                ytAccountName = null,
                                ytAccountHandle = null,
                                ytAccountAvatar = null,
                            )
                        }
                    }
                    loadYouTubeMusicHome()
                }
            }
        }
    }

    private fun fetchYouTubeAccountInfo() {
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) {
                runCatching { InnerTube.accountInfo() }.getOrNull()
            }
            if (info != null) {
                _uiState.update {
                    it.copy(
                        ytAccountName = info.name,
                        ytAccountHandle = info.handle,
                        ytAccountAvatar = info.photoUrl,
                    )
                }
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
                    if (_uiState.value.currentTrack != null && _uiState.value.currentTrack?.isAppleMusicTrack != true) {
                        _uiState.update { it.copy(isPlaying = isPlaying) }
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val adamId = mediaItem?.mediaId
                        ?.takeIf { it.startsWith("apple:") }
                        ?.removePrefix("apple:")
                    val entry = adamId?.let { id ->
                        activeAppleQueueEntries.firstOrNull { it.adamId == id }
                    }
                    if (entry != null) {
                        _uiState.update {
                            it.copy(
                                currentTrack = entry.track,
                                positionMs = 0L,
                                durationMs = entry.track.durationMs,
                                isPlaying = mediaController.isPlaying,
                                lyricsDoc = null,
                            )
                        }
                        resolveLyricsForTrack(entry.track)
                    } else if (adamId == null) {
                        activeAppleQueueEntries = emptyList()
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED &&
                        activeAppleQueueEntries.isEmpty() &&
                        _uiState.value.currentTrack?.contentUri != null
                    ) {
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
                if (track.isAppleMusicTrack) {
                    val manager = appleMusicDirectManager ?: continue
                    val position = runCatching { manager.playbackPosition() }.getOrNull() ?: continue
                    val positionMs = (position.positionSeconds * 1000.0).toLong().coerceAtLeast(0L)
                    val durationMs = (position.durationSeconds * 1000.0).toLong()
                        .takeIf { it > 0L } ?: track.durationMs
                    _uiState.update {
                        if (it.currentTrack?.id == track.id && it.currentTrack.isAppleMusicTrack) {
                            it.copy(positionMs = positionMs, durationMs = durationMs)
                        } else it
                    }
                    continue
                }
                if (controller?.currentMediaItem != null) {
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
            localTracks = scanned
            if (scanned.isNotEmpty()) {
                _uiState.update {
                    val combined = (scanned + it.downloadedTracks + it.ytHomeTracks).distinctBy { t -> t.ytVideoId ?: t.id }
                    it.copy(
                        tracks = combined,
                        albums = buildAlbums(combined),
                        currentTrack = it.currentTrack ?: combined.firstOrNull(),
                        durationMs = it.currentTrack?.durationMs ?: combined.firstOrNull()?.durationMs ?: 0L,
                        isScanning = false
                    )
                }
            } else {
                _uiState.update { it.copy(isScanning = false) }
            }
        }
    }

    fun playTrack(track: Track) {
        if (track.isAppleMusicTrack) {
            playDirectAppleMusicTrack(track)
            return
        }
        activeAppleQueueEntries = emptyList()
        controller?.shuffleModeEnabled = false
        controller?.repeatMode = Player.REPEAT_MODE_OFF
        val ctx = getApplication<Application>()
        val offlineFile = track.ytVideoId?.let { CadenceDownloadManager.localFileFor(ctx, it) }
        val resolvedTrack = if (offlineFile != null) {
            track.copy(
                contentUri = Uri.fromFile(offlineFile).toString(),
                codecLabel = "Offline",
            )
        } else {
            track
        }

        _uiState.update {
            it.copy(
                currentTrack = resolvedTrack,
                positionMs = 0L,
                durationMs = resolvedTrack.durationMs,
                isPlaying = true,
                lyricsDoc = null,
            )
        }
        val uri = resolvedTrack.contentUri
        val mediaController = controller
        if (uri != null && mediaController != null) {
            val item = MediaItem.Builder()
                .setMediaId(resolvedTrack.ytVideoId ?: resolvedTrack.id.toString())
                .setUri(Uri.parse(uri))
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(resolvedTrack.title)
                        .setArtist(resolvedTrack.artist)
                        .setAlbumTitle(resolvedTrack.album)
                        .setArtworkUri(resolvedTrack.artUri?.let(Uri::parse))
                        .build()
                )
                .build()
            mediaController.setMediaItem(item)
            mediaController.prepare()
            mediaController.play()
        } else {
            mediaController?.pause()
        }

        resolveLyricsForTrack(resolvedTrack)
        if (_uiState.value.preferences.appleMusicCrossMatch) {
            crossMatchWithAppleMusic(resolvedTrack)
        }
        val videoId = resolvedTrack.ytVideoId
        if (videoId != null) {
            fetchYouTubeRadio(resolvedTrack, videoId)
        }
    }


    private fun playDirectAppleMusicTrack(track: Track) {
        val manager = appleMusicDirectManager
        if (manager == null || !manager.isReadyForCatalog) {
            Toast.makeText(getApplication(), "Connect Apple Music in Settings first", Toast.LENGTH_SHORT).show()
            return
        }
        activeAppleQueueEntries = emptyList()
        controller?.stop()
        controller?.clearMediaItems()
        _uiState.update {
            it.copy(
                currentTrack = track,
                positionMs = 0L,
                durationMs = track.durationMs,
                isPlaying = true,
                lyricsDoc = null,
            )
        }
        resolveLyricsForTrack(track)
        viewModelScope.launch {
            runCatching { manager.play(track) }.onFailure { error ->
                _uiState.update { it.copy(isPlaying = false) }
                Toast.makeText(
                    getApplication(),
                    error.message ?: "Apple Music playback failed",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    /**
     * Play an Apple Music catalog track through the existing MediaSession.
     *
     * The library/catalog resolver supplies the numeric Apple Adam ID. No
     * Apple Music app is launched and no second player is created.
     */
    /**
     * Play an existing Apple catalog match against its original Cadence track.
     * Cross-match artwork enrichment remains separate and does not replace
     * YouTube audio unless this method is explicitly called.
     */
    fun playAppleMusicMatch(track: Track, match: AppleMusicMatch) {
        val adamId = match.adamId ?: return
        val appleTrack = track.copy(
            title = match.title,
            artist = match.artist,
            album = match.album,
            artUri = match.artworkUrl ?: track.artUri,
            motionPosterUrl = match.motionPosterUrl ?: track.motionPosterUrl,
            durationMs = if (match.durationMs > 0L) match.durationMs else track.durationMs,
        )
        playTrack(appleTrack.copy(appleMusicCatalogId = adamId, codecLabel = "Apple Music · MusicKit"))
    }

    fun playAppleMusicTrack(track: Track, adamId: String) {
        playTrack(track.copy(appleMusicCatalogId = adamId, codecLabel = "Apple Music · MusicKit"))
    }

    /**
     * Replace the current queue with Apple Music catalog items. Media3 continues
     * to own queue navigation, lock-screen controls, Bluetooth controls and
     * notification playback state. The caller supplies library metadata + IDs.
     */
    fun playAppleMusicQueue(
        entries: List<AppleMusicQueueEntry>,
        startIndex: Int = 0,
    ) {
        if (entries.isEmpty() || startIndex !in entries.indices) return
        val manager = appleMusicDirectManager
        if (manager == null || !manager.isReadyForCatalog) {
            Toast.makeText(getApplication(), "Connect Apple Music in Settings first", Toast.LENGTH_SHORT).show()
            return
        }
        val tracks = entries.map { entry ->
            entry.track.copy(
                appleMusicCatalogId = entry.adamId,
                codecLabel = "Apple Music · MusicKit",
            )
        }
        activeAppleQueueEntries = emptyList()
        controller?.stop()
        controller?.clearMediaItems()
        val selectedTrack = tracks[startIndex]
        _uiState.update {
            it.copy(
                currentTrack = selectedTrack,
                positionMs = 0L,
                durationMs = selectedTrack.durationMs,
                isPlaying = true,
                lyricsDoc = null,
            )
        }
        resolveLyricsForTrack(selectedTrack)
        viewModelScope.launch {
            runCatching { manager.playCadenceTracksQueue(tracks, startIndex) }.onFailure { error ->
                _uiState.update { it.copy(isPlaying = false) }
                Toast.makeText(
                    getApplication(),
                    error.message ?: "Apple Music queue failed",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    private fun resolveLyricsForTrack(track: Track) {
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLyrics = true) }
            val doc = LyricsRepository.resolveLyrics(getApplication(), track)
            _uiState.update { state ->
                if (state.currentTrack?.id == track.id && state.currentTrack.ytVideoId == track.ytVideoId) {
                    state.copy(lyricsDoc = doc, isLoadingLyrics = false)
                } else {
                    state.copy(isLoadingLyrics = false)
                }
            }
        }
    }

    private fun crossMatchWithAppleMusic(track: Track) {
        appleMatchJob?.cancel()
        appleMatchJob = viewModelScope.launch {
            val matched = AppleMusicMatcher.match(track) ?: return@launch
            val upgraded = track.copy(
                title = matched.title,
                artist = matched.artist,
                album = matched.album,
                artUri = matched.artworkUrl ?: track.artUri,
                motionPosterUrl = matched.motionPosterUrl ?: track.motionPosterUrl,
                durationMs = if (track.durationMs <= 0L) matched.durationMs else track.durationMs,
                codecLabel = when {
                    matched.motionPosterUrl != null -> "Motion Poster"
                    track.codecLabel == "Offline" -> "Offline · Apple Match"
                    else -> "YT · Apple Match"
                },
            )
            var shouldRefreshLyrics = false
            _uiState.update { state ->
                if (state.currentTrack?.id == track.id && state.currentTrack.ytVideoId == track.ytVideoId) {
                    shouldRefreshLyrics = (track.title != upgraded.title || track.artist != upgraded.artist) &&
                        (state.lyricsDoc == null || !state.lyricsDoc.isSynced)
                    state.copy(currentTrack = upgraded)
                } else {
                    state
                }
            }
            if (shouldRefreshLyrics) {
                resolveLyricsForTrack(upgraded)
            }
        }
    }

    fun togglePronunciation() {
        _uiState.update { it.copy(showPronunciation = !it.showPronunciation) }
    }

    fun nudgeLyricsOffset(deltaMs: Long) {
        val state = _uiState.value
        val track = state.currentTrack ?: return
        val doc = state.lyricsDoc ?: return
        val updated = doc.copy(offsetMs = (doc.offsetMs + deltaMs).coerceIn(-30_000L, 30_000L))
        LyricsRepository.saveOverride(getApplication(), track, updated)
        _uiState.update { it.copy(lyricsDoc = updated) }
    }

    fun editLyricLine(
        index: Int,
        newText: String,
        deltaStartMs: Long,
        insertInterludeAfter: Boolean,
    ) {
        val state = _uiState.value
        val track = state.currentTrack ?: return
        val doc = state.lyricsDoc ?: return
        if (index !in doc.lines.indices) return

        val mutable = doc.lines.toMutableList()
        val old = mutable[index]
        val newStart = (old.startMs + deltaStartMs).coerceAtLeast(0L)
        val newEnd = (old.endMs + deltaStartMs).coerceAtLeast(newStart + 400L)
        val trimmed = newText.trim().ifEmpty { "• • •" }
        mutable[index] = old.copy(
            startMs = newStart,
            endMs = newEnd,
            text = trimmed,
            words = emptyList(),
            romanization = LyricsRomanizer.romanizeIfNonLatin(trimmed),
        )
        if (insertInterludeAfter) {
            val interStart = newEnd
            val interEnd = (mutable.getOrNull(index + 1)?.startMs ?: (interStart + 4000L))
                .coerceAtLeast(interStart + 1000L)
            mutable.add(
                index + 1,
                SyncedLyricLine(
                    startMs = interStart,
                    endMs = interEnd,
                    text = "• • •",
                    romanization = null,
                ),
            )
        }
        val updated = doc.copy(lines = mutable, source = "Edited", isWordSynced = false)
        LyricsRepository.saveOverride(getApplication(), track, updated)
        _uiState.update { it.copy(lyricsDoc = updated) }
    }

    fun resetLyricsEdits() {
        val track = _uiState.value.currentTrack ?: return
        LyricsRepository.clearOverride(getApplication(), track)
        resolveLyricsForTrack(track)
    }

    fun exportCurrentLyrics() {
        val state = _uiState.value
        val track = state.currentTrack ?: return
        val doc = state.lyricsDoc ?: return
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                LyricsRepository.exportLrcToMusicFolder(track, doc)
            }
            val msg = if (file != null) "Saved ${file.name} to Music/Cadence" else "Failed to export .lrc"
            Toast.makeText(getApplication(), msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun downloadTrack(track: Track) {
        val videoId = track.ytVideoId ?: return
        val ctx = getApplication<Application>()
        if (_uiState.value.downloadProgress.containsKey(videoId)) return
        if (videoId in _uiState.value.downloadedVideoIds) {
            deleteDownload(videoId)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(downloadProgress = it.downloadProgress + (videoId to 0.02f)) }
            val result = CadenceDownloadManager.downloadTrack(ctx, track) { pct ->
                _uiState.update { it.copy(downloadProgress = it.downloadProgress + (videoId to pct)) }
            }
            val refreshed = withContext(Dispatchers.IO) {
                CadenceDownloadManager.loadDownloadedTracks(ctx)
            }
            _uiState.update {
                it.copy(
                    downloadProgress = it.downloadProgress - videoId,
                    downloadedTracks = refreshed,
                )
            }
            val msg = if (result != null) "Downloaded ${track.title}" else "Download failed"
            Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()
        }
    }

    fun deleteDownload(videoId: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                CadenceDownloadManager.deleteDownload(ctx, videoId)
            }
            val refreshed = withContext(Dispatchers.IO) {
                CadenceDownloadManager.loadDownloadedTracks(ctx)
            }
            _uiState.update { it.copy(downloadedTracks = refreshed) }
            Toast.makeText(ctx, "Removed offline download", Toast.LENGTH_SHORT).show()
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
                val filtered = radioTracks.filter { it.ytVideoId != videoId }
                val merged = listOf(track) + filtered
                _uiState.update {
                    it.copy(
                        ytQueue = merged,
                        ytRecommendedTracks = filtered.take(18),
                    )
                }
            }
        }
    }

    fun togglePlayPause() {
        val current = _uiState.value.currentTrack ?: _uiState.value.tracks.firstOrNull() ?: return
        if (current.isAppleMusicTrack) {
            val manager = appleMusicDirectManager ?: return
            viewModelScope.launch {
                if (_uiState.value.isPlaying) manager.pause() else manager.resume()
            }
            return
        }
        if (_uiState.value.currentTrack == null) {
            playTrack(current)
            return
        }
        val nextPlaying = !_uiState.value.isPlaying
        _uiState.update { it.copy(isPlaying = nextPlaying) }
        if (_uiState.value.nectarLink.activePeer != null) {
            nectarLinkManager.sendRemoteCommand(if (nextPlaying) "play" else "pause")
            return
        }
        if (current.contentUri != null || activeAppleQueueEntries.isNotEmpty()) {
            if (nextPlaying) controller?.play() else controller?.pause()
        }
    }

    fun skipNext() {
        val state = _uiState.value
        if (state.currentTrack?.isAppleMusicTrack == true) {
            viewModelScope.launch {
                runCatching { appleMusicDirectManager?.skipToNext() }
                    .onFailure { Toast.makeText(getApplication(), it.message ?: "Could not skip track", Toast.LENGTH_SHORT).show() }
            }
            return
        }
        if (activeAppleQueueEntries.isNotEmpty()) {
            if (state.repeatMode == RepeatMode.ONE) {
                controller?.seekToDefaultPosition()
                controller?.play()
            } else {
                controller?.seekToNextMediaItem()
            }
            return
        }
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
        val enabled = !_uiState.value.isShuffleEnabled
        _uiState.update { it.copy(isShuffleEnabled = enabled) }
        if (activeAppleQueueEntries.isNotEmpty()) {
            controller?.shuffleModeEnabled = enabled
        }
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
        _uiState.update { it.copy(repeatMode = next) }
        if (activeAppleQueueEntries.isNotEmpty()) {
            controller?.repeatMode = when (next) {
                RepeatMode.OFF -> Player.REPEAT_MODE_OFF
                RepeatMode.ALL -> Player.REPEAT_MODE_ALL
                RepeatMode.ONE -> Player.REPEAT_MODE_ONE
            }
        }
    }

    fun skipPrevious() {
        val state = _uiState.value
        val cur = state.currentTrack
        if (cur?.isAppleMusicTrack == true) {
            val manager = appleMusicDirectManager ?: return
            viewModelScope.launch {
                runCatching {
                    if (state.positionMs > 3_500L) manager.seekTo(0L)
                    else manager.skipToPrevious()
                }.onFailure {
                    Toast.makeText(getApplication(), it.message ?: "Could not go to previous track", Toast.LENGTH_SHORT).show()
                }
            }
            return
        }
        if (state.positionMs > 3_500L) {
            seekTo(0f)
            return
        }
        if (activeAppleQueueEntries.isNotEmpty()) {
            controller?.seekToPreviousMediaItem()
            return
        }
        val list = if (cur?.ytVideoId != null && state.ytQueue.isNotEmpty()) state.ytQueue else state.tracks
        if (list.isEmpty()) return
        val curIdx = list.indexOfFirst { it.id == cur?.id }
        playTrack(list[(curIdx - 1).mod(list.size)])
    }

    fun shuffleAll() {
        val list = _uiState.value.tracks
        if (list.isEmpty()) return
        playTrack(list.random())
    }

    fun seekTo(fraction: Float) {
        val state = _uiState.value
        if (state.currentTrack?.isAppleMusicTrack == true) {
            val targetMs = (fraction.coerceIn(0f, 1f) * state.durationMs.coerceAtLeast(1L)).toLong()
            _uiState.update { it.copy(positionMs = targetMs) }
            val manager = appleMusicDirectManager ?: return
            viewModelScope.launch {
                runCatching { manager.seekTo(targetMs) }.onFailure {
                    Toast.makeText(getApplication(), it.message ?: "Could not seek in Apple Music", Toast.LENGTH_SHORT).show()
                }
            }
            return
        }
        val dur = _uiState.value.durationMs.coerceAtLeast(1L)
        val targetMs = (fraction.coerceIn(0f, 1f) * dur).toLong()
        _uiState.update { it.copy(positionMs = targetMs) }
        if (_uiState.value.nectarLink.activePeer != null) {
            nectarLinkManager.sendRemoteCommand("seek", targetMs)
            return
        }
        if (_uiState.value.currentTrack?.contentUri != null || activeAppleQueueEntries.isNotEmpty()) {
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
            appleMusicSearchJob?.cancel()
            _uiState.update {
                it.copy(
                    appleSearchResults = emptyList(),
                    appleLibrarySearchResults = emptyList(),
                    isSearchingAppleMusic = false,
                    ytSearchResults = emptyList(),
                    ytSearchArtists = emptyList(),
                    ytSearchAlbums = emptyList(),
                    isSearchingYt = false,
                )
            }
            return
        }
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingYt = true) }
            delay(320L)
            val bundle = withContext(Dispatchers.IO) {
                runCatching {
                    val res = InnerTube.search(trimmed)
                    val songs = buildList {
                        res.topSong?.let { add(it) }
                        addAll(res.songs)
                    }.distinctBy { it.id }.take(20).map { it.toCadenceTrack() }

                    val artists = buildList {
                        res.topCollection?.takeIf { it.type.name == "ARTIST" }?.let { add(it) }
                        addAll(res.artists)
                    }.distinctBy { it.browseId }.take(10).map {
                        YtCollection(
                            browseId = it.browseId,
                            title = it.title,
                            subtitle = it.subtitle ?: "Artist",
                            artUri = it.thumbnailUrl,
                            type = "ARTIST",
                        )
                    }

                    val albums = buildList {
                        res.topCollection?.takeIf { it.type.name == "ALBUM" }?.let { add(it) }
                        addAll(res.albums)
                    }.distinctBy { it.browseId }.take(12).map {
                        YtCollection(
                            browseId = it.browseId,
                            title = it.title,
                            subtitle = it.subtitle ?: "Album",
                            artUri = it.thumbnailUrl,
                            type = "ALBUM",
                        )
                    }
                    Triple(songs, artists, albums)
                }.getOrElse {
                    val fallbackSongs = runCatching {
                        InnerTube.searchSongs(trimmed).distinctBy { it.id }.take(20).map { it.toCadenceTrack() }
                    }.getOrDefault(emptyList())
                    Triple(fallbackSongs, emptyList(), emptyList())
                }
            }
            _uiState.update {
                it.copy(
                    ytSearchResults = bundle.first,
                    ytSearchArtists = bundle.second,
                    ytSearchAlbums = bundle.third,
                    isSearchingYt = false,
                )
            }
        }
        searchAppleMusicCatalog(trimmed)
    }

    fun toggleFavorite(trackId: Long) {
        _uiState.update { state ->
            val updated = if (trackId in state.favoriteIds) state.favoriteIds - trackId else state.favoriteIds + trackId
            state.copy(favoriteIds = updated)
        }
    }

    fun setNowPlayingBlurStrength(strength: Float) { viewModelScope.launch { prefsRepo.setNowPlayingBlurStrength(strength) } }
    fun setAppleMusicCrossMatch(enabled: Boolean) { viewModelScope.launch { prefsRepo.setAppleMusicCrossMatch(enabled) } }
    fun setUsbDirectAudio(enabled: Boolean) {
        usbAudioController.setDirectEnabled(enabled)
        viewModelScope.launch { prefsRepo.setUsbDirectAudio(enabled) }
    }

    fun updateDspConfig(config: CadenceDspConfig) {
        CadenceDspStore.update(config)
        viewModelScope.launch {
            prefsRepo.setDspConfigJson(CadenceDspStore.serialize(config))
        }
    }

    fun requestUsbDacPermission() {
        usbAudioController.requestUacPermission()
    }

    fun signInYouTube(cookie: String) {
        viewModelScope.launch {
            prefsRepo.setYtCookie(cookie)
            Toast.makeText(getApplication(), "Signed in to YouTube Music", Toast.LENGTH_SHORT).show()
        }
    }

    fun signOutYouTube() {
        viewModelScope.launch {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            }
            prefsRepo.setYtCookie("")
            Toast.makeText(getApplication(), "Signed out of YouTube Music", Toast.LENGTH_SHORT).show()
        }
    }

    fun nectarSelectPeer(peer: NectarPeer) {
        val state = _uiState.value
        nectarLinkManager.handoffToPeer(
            peer = peer,
            currentTrack = state.currentTrack,
            positionMs = state.positionMs,
            isPlaying = state.isPlaying,
            queue = state.upNextTracks,
            onHandoffAccepted = {
                controller?.pause()
            },
        )
    }

    fun nectarReturnToPhone() {
        nectarLinkManager.returnToPhone {
            controller?.play()
            _uiState.update { it.copy(isPlaying = true) }
        }
    }

    fun nectarRescan() {
        nectarLinkManager.start()
        nectarLinkManager.rescan()
    }

    fun nectarManualConnect(hostPort: String) {
        nectarLinkManager.start()
        val peer = nectarLinkManager.addManualPeer(hostPort) ?: return
        nectarSelectPeer(peer)
    }

    fun seedBenchmarkCatalog() {
        if (_uiState.value.tracks.size >= 500) return
        val palettes = listOf("terracotta", "cobalt", "amber", "sage")
        val seededTracks = List(520) { i ->
            val albumIdx = i / 12
            com.cadence.music.model.Track(
                id = 900_000L + i,
                title = "Benchmark Track ${i + 1}",
                artist = "Artist ${(albumIdx % 25) + 1}",
                album = "Album ${albumIdx + 1}",
                albumId = 800_000L + albumIdx,
                durationMs = 215_000L,
                contentUri = null,
                artUri = null,
                paletteKey = palettes[albumIdx % palettes.size],
                codecLabel = "FLAC · 24-bit",
                isLossless = true,
            )
        }
        val seededLyrics = LyricsDocument(
            lines = List(80) { idx ->
                SyncedLyricLine(
                    startMs = idx * 2_500L,
                    endMs = (idx + 1) * 2_500L,
                    text = "Synced lyric line ${idx + 1} for benchmark scrolling verification",
                )
            },
            isSynced = true,
            source = "Benchmark",
        )
        _uiState.update {
            it.copy(
                tracks = seededTracks,
                albums = buildAlbums(seededTracks),
                currentTrack = seededTracks.first(),
                isPlaying = true,
                durationMs = 215_000L,
                positionMs = 12_500L,
                lyricsDoc = seededLyrics,
                isScanning = false,
                isLoadingYtHome = false,
            )
        }
    }

    private fun handleIncomingNectarHandoff(handoff: IncomingHandoff) {
        viewModelScope.launch {
            val target = handoff.queue.firstOrNull { it.ytVideoId == handoff.activeVideoId }
                ?: handoff.queue.firstOrNull()
                ?: Track(
                    id = handoff.activeVideoId.hashCode().toLong() and 0x7FFFFFFFL or 0x40000000L,
                    title = "NectarLink Stream",
                    artist = handoff.controllerName,
                    album = "NectarLink",
                    albumId = 0L,
                    durationMs = 210_000L,
                    contentUri = CadencePlaybackService.ytPlaceholderUri(handoff.activeVideoId),
                    artUri = null,
                    paletteKey = "cobalt",
                    codecLabel = "NectarLink",
                    isLossless = false,
                    ytVideoId = handoff.activeVideoId,
                )
            if (handoff.queue.isNotEmpty()) {
                _uiState.update { it.copy(ytQueue = handoff.queue) }
            }
            playTrack(target)
            if (handoff.positionMs > 0L) {
                delay(400L)
                controller?.seekTo(handoff.positionMs)
                _uiState.update { it.copy(positionMs = handoff.positionMs) }
            }
            if (!handoff.isPlaying) {
                controller?.pause()
                _uiState.update { it.copy(isPlaying = false) }
            }
        }
    }

    private fun handleIncomingNectarCommand(action: String, positionMs: Long?) {
        viewModelScope.launch {
            when (action) {
                "play" -> {
                    controller?.play()
                    _uiState.update { it.copy(isPlaying = true) }
                }
                "pause" -> {
                    controller?.pause()
                    _uiState.update { it.copy(isPlaying = false) }
                }
                "next" -> skipNext()
                "previous" -> skipPrevious()
                "seek" -> positionMs?.let { pos ->
                    controller?.seekTo(pos)
                    _uiState.update { it.copy(positionMs = pos) }
                }
            }
        }
    }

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
        nectarLinkManager.stop()
        usbAudioController.stop()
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
        durationMs = durMs,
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


private fun CollectionItem.toYtCollection(): YtCollection = YtCollection(
    browseId = browseId,
    title = title,
    subtitle = subtitle.orEmpty().ifBlank { type.name.lowercase().replaceFirstChar { it.uppercase() } },
    artUri = thumbnailUrl?.let { hiResThumbnail(it, 544) },
    type = type.name,
)

private fun MusicSong.toAppleCadenceTrack(): Track {
    val identity = catalogId ?: libraryId ?: id
    val numericId = (identity.hashCode().toLong() and 0x7FFFFFFFL) or 0x60000000L
    val resolvedCatalogId = catalogId ?: id.takeIf { !it.startsWith("i.") }
    val resolvedLibraryId = libraryId ?: id.takeIf { it.startsWith("i.") }
    val duration = duration?.inWholeMilliseconds ?: 0L
    return Track(
        id = numericId,
        title = title,
        artist = artistName.ifBlank { "Apple Music" },
        album = albumName ?: "Apple Music",
        albumId = (albumName.orEmpty() + artistName).hashCode().toLong(),
        durationMs = duration,
        contentUri = null,
        artUri = artworkUrl(1200),
        paletteKey = "cobalt",
        codecLabel = "Apple Music · MusicKit",
        isLossless = false,
        appleMusicCatalogId = resolvedCatalogId,
        appleMusicLibraryId = resolvedLibraryId,
    )
}

