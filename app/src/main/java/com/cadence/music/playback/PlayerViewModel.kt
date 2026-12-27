package com.cadence.music.playback

import com.cadence.music.data.HomeFeedDiskCache

import com.cadence.music.audio.OutputMediumAnalyzer
import com.cadence.music.audio.OutputMediumKind
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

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
import androidx.media3.common.PlaybackParameters
import com.cadence.music.applemusic.AppleMusicDirectSessionManager
import com.cadence.music.applemusic.AppleMusicDirectState
import com.cadence.music.applemusic.AppleMusicQueueEntry
import com.cadence.music.model.AppleMusicLibraryPlaylist
import com.druware.musickit.MusicPlaybackState
import com.druware.musickit.MusicSong
import com.druware.musickit.artworkUrl
import com.cadence.music.catalog.AppleMusicMatch
import com.cadence.music.catalog.AppleMusicMatcher
import com.cadence.music.data.CadenceExtrasStore
import com.cadence.music.data.CleanStudioGuard
import com.cadence.music.data.PlaylistImporter
import com.cadence.music.model.AppThemeMode
import com.cadence.music.widget.CadenceWidgetProvider
import com.cadence.music.data.MediaStoreScanner
import com.cadence.music.data.PreferencesRepository
import com.cadence.music.download.CadenceDownloadManager
import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.lyrics.LyricsRepository
import com.cadence.music.lyrics.LyricsRomanizer
import com.cadence.music.lyrics.SyncedLyricLine
import com.cadence.music.model.Album
import com.cadence.music.model.LibraryFilter
import com.cadence.music.model.PlaybackPosition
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
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.withContext

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _playbackPosition = MutableStateFlow(PlaybackPosition())
    val playbackPosition: StateFlow<PlaybackPosition> = _playbackPosition.asStateFlow()

    private var controller: MediaController? = null
    private var activeAppleQueueEntries: List<AppleMusicQueueEntry> = emptyList()
    private var searchJob: Job? = null
    private var lyricsJob: Job? = null
    private var radioJob: Job? = null
    private var appleMatchJob: Job? = null
    private var appleMusicSearchJob: Job? = null
    private var appleMusicStateJob: Job? = null
    private var appleMusicPlayerJob: Job? = null
    private var appleMusicPositionJob: Job? = null
    private var appleMusicSongJob: Job? = null
    private var lastApplePositionPushMs: Long = 0L
    private var appleMusicLibraryJob: Job? = null
    private var appleMusicDirectManager: AppleMusicDirectSessionManager? = null
    private var sleepTimerJob: Job? = null
    private var crossfadeTriggeredTrackKey: String? = null
    private var localTracks: List<Track> = emptyList()
    private val sessionPlayedKeys = linkedSetOf<String>()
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
        com.cadence.music.data.CadenceFeaturePrefs.ensureLoaded(application)
        CadencePlaybackBridge.onShowToast = { msg -> showToast(msg) }
        val appCtx = application.applicationContext
        // Offload startup disk I/O off the main thread so cold start TTID/TTFD is unblocked
        viewModelScope.launch {
            val (downloaded, pins, stats) = withContext(Dispatchers.IO) {
                Triple(
                    CadenceDownloadManager.loadDownloadedTracks(appCtx),
                    CadenceExtrasStore.loadPins(appCtx),
                    CadenceExtrasStore.loadStats(appCtx),
                )
            }
            val cachedHome = withContext(Dispatchers.IO) { HomeFeedDiskCache.load(appCtx) }
            _uiState.update { st ->
                val cachedSongs = cachedHome?.tracks.orEmpty()
                val baseTracks = (downloaded + cachedSongs).distinctBy { t -> t.ytVideoId ?: t.id }
                val combined = if (st.tracks.isEmpty()) baseTracks else (st.tracks + baseTracks).distinctBy { t -> t.ytVideoId ?: t.id }
                val cur = st.currentTrack ?: downloaded.firstOrNull() ?: cachedSongs.firstOrNull()
                st.copy(
                    tracks = combined,
                    albums = if (st.tracks.isEmpty()) buildAlbums(combined) else st.albums,
                    currentTrack = cur,
                    durationMs = if (st.durationMs > 0L) st.durationMs else (cur?.durationMs ?: 0L),
                    downloadedTracks = downloaded,
                    pinnedCollections = pins,
                    listeningStats = stats,
                    ytHomeTracks = if (st.ytHomeTracks.isEmpty() && cachedSongs.isNotEmpty()) cachedSongs.take(24) else st.ytHomeTracks,
                    ytHomeShelves = if (st.ytHomeShelves.isEmpty() && cachedHome != null) cachedHome.shelves else st.ytHomeShelves,
                    ytRecommendedTracks = if (st.ytRecommendedTracks.isEmpty() && cachedSongs.isNotEmpty()) cachedSongs.take(18) else st.ytRecommendedTracks,
                    ytAlbums = if (st.ytAlbums.isEmpty() && cachedHome != null) cachedHome.collections else st.ytAlbums,
                    isLoadingYtHome = if (cachedHome != null && cachedHome.shelves.isNotEmpty()) false else st.isLoadingYtHome,
                )
            }
            val first = _uiState.value.currentTrack
            if (first != null && _playbackPosition.value.durationMs == 0L) {
                _playbackPosition.value = PlaybackPosition(0L, first.durationMs)
            }
            if (first != null && _uiState.value.lyricsDoc == null) {
                resolveLyricsForTrack(first)
            }
        }

        observePreferences()
        connectMediaController()
        startProgressTicker()
        // Deferred: NectarLink NSD starts on demand when user opens NectarLink (avoids Android 17 NsdPickerActivity on cold start)
        usbAudioController.start(enabled = true)
        OutputMediumAnalyzer.start(appCtx)
        CadencePlaybackBridge.onRefreshAvailableSources = ::refreshAvailableSourcesForCurrentTrack
        CadencePlaybackBridge.onSwitchCurrentTrackSource = ::switchCurrentTrackSource
        viewModelScope.launch {
            nectarLinkManager.state.collect { nlState ->
                _uiState.update { it.copy(nectarLink = nlState) }
            }
        }
        viewModelScope.launch {
            usbAudioController.state.collect { usbState ->
                CadenceDspStore.setUsbBitPerfectActive(usbState.isBitPerfectActive)
                CadencePlaybackBridge.isBitPerfectUsbActive = usbState.isBitPerfectActive
                CadencePlaybackBridge.onApplyNormalization?.invoke()
                _uiState.update { it.copy(usbAudio = usbState) }
            }
        }
        CadencePlaybackBridge.onTogglePlayPause = { togglePlayPause() }
        CadencePlaybackBridge.onSkipNext = { skipNext() }
        CadencePlaybackBridge.onSkipPrevious = { skipPrevious() }
        CadencePlaybackBridge.onToggleFavorite = {
            _uiState.value.currentTrack?.let { toggleFavorite(it.id) }
        }
        CadencePlaybackBridge.onSeek = { frac -> seekTo(frac) }
        CadencePlaybackBridge.onSetJioSaavnUpgrade = { enabled -> setJioSaavnUpgrade(enabled) }
        CadencePlaybackBridge.onSetTidalLossless = { enabled -> setTidalLosslessEnabled(enabled) }
        CadencePlaybackBridge.onSetQobuzLossless = { enabled -> setQobuzLosslessEnabled(enabled) }
        CadencePlaybackBridge.onSetSkipSilence = { enabled -> setSkipSilence(enabled) }
        CadencePlaybackBridge.onSetWifiAudioQuality = { q -> setWifiAudioQuality(q) }
        CadencePlaybackBridge.onSetCellularAudioQuality = { q -> setCellularAudioQuality(q) }
        CadencePlaybackBridge.onSetSpotifyCookie = { cookie -> setSpotifyCookie(cookie) }
        CadencePlaybackBridge.onOpenSpotifyPlaylist = { pl -> openSpotifyPlaylist(pl) }
        CadencePlaybackBridge.onSetDacHardwareVolumeDb = { db -> setDacHardwareVolumeDb(db) }
        CadencePlaybackBridge.onSetSeamlessQualityUpgrade = { enabled -> setSeamlessQualityUpgrade(enabled) }
        CadencePlaybackBridge.onSetReplayGainMode = { mode -> setReplayGainMode(mode) }
        CadencePlaybackBridge.onSetDisableNormalizationOnSpeaker = { enabled -> setDisableNormalizationOnSpeaker(enabled) }
        CadencePlaybackBridge.onSetFadeOnPlayPause = { enabled -> setFadeOnPlayPause(enabled) }
        CadencePlaybackBridge.onSetSleepTimerFadeOut = { enabled -> setSleepTimerFadeOut(enabled) }
        CadencePlaybackBridge.onSetStopOnTaskRemoved = { enabled -> setStopOnTaskRemoved(enabled) }
        CadencePlaybackBridge.onSetDontRepeatSessionSongs = { enabled -> setDontRepeatSessionSongs(enabled) }
        CadencePlaybackBridge.onSetPlayResetsShuffle = { enabled -> setPlayResetsShuffle(enabled) }
        CadencePlaybackBridge.onSetShowQueueHistory = { enabled -> setShowQueueHistory(enabled) }
        CadencePlaybackBridge.onSetPlayNextOnSwipe = { enabled -> setPlayNextOnSwipe(enabled) }
        CadencePlaybackBridge.onSetHideStatusBarInPlayer = { enabled -> setHideStatusBarInPlayer(enabled) }
        CadencePlaybackBridge.onSetLyricsStyle = { style -> setLyricsStyle(style) }
        CadencePlaybackBridge.onSetFilterNonMusicAudio = { enabled -> setFilterNonMusicAudio(enabled) }
        CadencePlaybackBridge.onSetMinLocalDurationSec = { sec -> setMinLocalDurationSec(sec) }
        CadencePlaybackBridge.onSetSkipNomediaFolders = { enabled -> setSkipNomediaFolders(enabled) }
        CadencePlaybackBridge.onSetHideVideosFromHome = { enabled -> setHideVideosFromHome(enabled) }
        CadencePlaybackBridge.onSetContinueToNextAlbum = { enabled -> setContinueToNextAlbum(enabled) }
        CadencePlaybackBridge.onSetHideSongStatus = { enabled -> setHideSongStatus(enabled) }
        CadencePlaybackBridge.onSetPreferMusicOnlyVersion = { enabled -> setPreferMusicOnlyVersion(enabled) }
        CadencePlaybackBridge.onSetSquareVideoThumbnails = { enabled -> setSquareVideoThumbnails(enabled) }
        CadencePlaybackBridge.onDownloadTrackWithQuality = { track, q -> downloadTrackWithQuality(track, q) }
        CadencePlaybackBridge.onCrossfadeCompleted = { nextTrack ->
            _uiState.update { it.copy(currentTrack = nextTrack, isPlaying = true) }
        }
        viewModelScope.launch {
            var lastWidgetKey: Triple<String?, String?, Boolean>? = null
            _uiState.collect { st ->
                val cur = st.currentTrack
                val pos = _playbackPosition.value
                CadencePlaybackBridge.isShuffleEnabled = st.isShuffleEnabled
                CadencePlaybackBridge.librarySnapshot = st.tracks
                CadencePlaybackBridge.queueHistorySnapshot = st.queueHistory
                CadencePlaybackBridge.favoritesSnapshot = st.tracks.filter { it.id in st.favoriteIds }
                CadencePlaybackBridge.downloadsSnapshot = st.downloadedTracks
                cur?.ytVideoId?.let { vid -> CadencePlaybackBridge.trackMetadataByVideoId[vid] = cur }
                st.ytQueue.forEach { qt -> qt.ytVideoId?.let { vid -> CadencePlaybackBridge.trackMetadataByVideoId[vid] = qt } }
                CadencePlaybackBridge.publish(
                    track = cur,
                    isPlaying = st.isPlaying,
                    positionMs = pos.positionMs,
                    durationMs = pos.durationMs.coerceAtLeast(st.durationMs),
                    isFavorite = cur != null && cur.id in st.favoriteIds,
                )
                val widgetKey = Triple(cur?.title, cur?.artist, st.isPlaying)
                if (widgetKey != lastWidgetKey) {
                    lastWidgetKey = widgetKey
                    CadenceWidgetProvider.updateAll(appCtx, cur?.title, cur?.artist, st.isPlaying)
                }
            }
        }
    }

    fun attachAppleMusicDirectManager(manager: AppleMusicDirectSessionManager) {
        if (appleMusicDirectManager === manager) return
        appleMusicDirectManager = manager
        appleMusicStateJob?.cancel()
        appleMusicPlayerJob?.cancel()
        appleMusicPositionJob?.cancel()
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
                            appleMusicRecommendedTracks = emptyList(),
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
                        it.copy(
                            isPlaying = playback == MusicPlaybackState.Playing ||
                                playback == MusicPlaybackState.Loading ||
                                playback == MusicPlaybackState.Waiting
                        )
                    }
                }
            }
        }
        appleMusicPositionJob = viewModelScope.launch {
            manager.playbackPosition.collect { pos ->
                val cur = _uiState.value.currentTrack ?: return@collect
                if (!cur.isAppleMusicTrack) return@collect
                val posMs = (pos.positionSeconds * 1000.0).toLong().coerceAtLeast(0L)
                val durMs = (pos.durationSeconds * 1000.0).toLong().takeIf { it > 0L }
                    ?: _playbackPosition.value.durationMs.takeIf { it > 0L }
                    ?: cur.durationMs
                lastApplePositionPushMs = android.os.SystemClock.elapsedRealtime()
                _playbackPosition.value = PlaybackPosition(posMs, durMs)
            }
        }
        appleMusicSongJob = viewModelScope.launch {
            manager.currentSong.collect { song ->
                if (song != null && _uiState.value.currentTrack?.isAppleMusicTrack == true) {
                    val incoming = song.toAppleCadenceTrack()
                    _uiState.update { state ->
                        val cur = state.currentTrack
                        if (cur?.isAppleMusicTrack == true) {
                            val sameTrack = cur.title.equals(incoming.title, ignoreCase = true) &&
                                cur.artist.equals(incoming.artist, ignoreCase = true)
                            val merged = incoming.copy(
                                artUri = incoming.artUri?.takeIf { it.isNotBlank() } ?: if (sameTrack) cur.artUri else null,
                                motionPosterUrl = if (sameTrack) (cur.motionPosterUrl ?: incoming.motionPosterUrl) else incoming.motionPosterUrl,
                            )
                            state.copy(currentTrack = merged, durationMs = merged.durationMs)
                        } else state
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
            val recsDeferred = async {
                runCatching {
                    manager.getRecommendedSongs(20).map { it.toAppleCadenceTrack() }
                }.getOrDefault(emptyList())
            }
            val shelvesDeferred = async {
                runCatching {
                    manager.getHomeShelves { it.toAppleCadenceTrack() }
                }.getOrDefault(emptyList())
            }
            runCatching {
                manager.getLibraryPlaylists().map { playlist ->
                    AppleMusicLibraryPlaylist(
                        id = playlist.id,
                        name = playlist.name,
                        trackCount = playlist.trackCount,
                        isLibrary = playlist.isLibrary,
                        artworkUrl = playlist.artworkUrl(600),
                    )
                }
            }.onSuccess { playlists ->
                val recs = recsDeferred.await()
                val appleShelves = shelvesDeferred.await()
                _uiState.update {
                    it.copy(
                        appleMusicPlaylists = playlists,
                        appleMusicRecommendedTracks = recs,
                        appleHomeShelves = appleShelves,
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
        if (isDspOrDirectOutputActive()) {
            playAppleTrackViaExoPipeline(track)
            return
        }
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
        publishAppleMusicAudioStats()
        _playbackPosition.value = PlaybackPosition(0L, track.durationMs)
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
        if (_uiState.value.preferences.appleMusicCrossMatch) {
            crossMatchWithAppleMusic(track)
        }
        viewModelScope.launch {
            runCatching { manager.playCadenceTracksQueue(tracks, startIndex) }.onFailure { error ->
                _uiState.update { it.copy(isPlaying = false) }
                showToast("Couldn't start Apple Music playlist. Try again.")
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
                    appleSearchArtists = emptyList(),
                    appleSearchAlbums = emptyList(),
                    appleDirectSearchPlaylists = emptyList(),
                    appleLibrarySearchResults = emptyList(),
                    isSearchingAppleMusic = false,
                )
            }
            return
        }
        appleMusicSearchJob = viewModelScope.launch {
            delay(250L)
            _uiState.update { it.copy(isSearchingAppleMusic = true) }
            val catalog = runCatching {
                manager.searchCatalogAll(query, 12)
            }.getOrNull()
            val results = catalog?.songs?.map { it.toAppleCadenceTrack() }.orEmpty()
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
                        appleSearchArtists = catalog?.artists.orEmpty(),
                        appleSearchAlbums = catalog?.albums.orEmpty(),
                        appleDirectSearchPlaylists = catalog?.playlists.orEmpty(),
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
                val mergedLibrary = (state.downloadedTracks + allSongs).distinctBy { it.ytVideoId ?: it.id }
                val nextCurrent = state.currentTrack ?: mergedLibrary.firstOrNull()
                state.copy(
                    tracks = mergedLibrary,
                    albums = buildAlbums(mergedLibrary),
                    currentTrack = nextCurrent,
                    durationMs = nextCurrent?.durationMs ?: state.durationMs,
                    ytHomeTracks = CleanStudioGuard.filterIfEnabled(allSongs, state.preferences.cleanStudioGuard).take(24),
                    ytHomeShelves = shelves,
                    ytRecommendedTracks = if (state.ytRecommendedTracks.isEmpty()) CleanStudioGuard.filterIfEnabled(allSongs, state.preferences.cleanStudioGuard).take(18) else state.ytRecommendedTracks,
                    ytAlbums = allCollections,
                    isLoadingYtHome = false,
                )
            }
            if (shelves.isNotEmpty() || allSongs.isNotEmpty() || allCollections.isNotEmpty()) {
                withContext(Dispatchers.IO) {
                    HomeFeedDiskCache.save(getApplication(), shelves, allSongs, allCollections)
                }
            }
            enrichAppleArtInBackground(allSongs.take(48))
            enrichCollectionsAppleArtInBackground(allCollections.take(32))
            val amToken = _uiState.value.preferences.appleMusicToken
            if (amToken.isNotBlank()) syncAppleMusicLibrary(amToken)
            if (com.cadence.music.data.CadenceFeaturePrefs.appleHomeEnabled.value && _uiState.value.appleHomeShelves.isEmpty()) {
                loadPublicAppleEditorialShelves()
            }
        }
    }

    private fun loadPublicAppleEditorialShelves() {
        viewModelScope.launch {
            val editorial = runCatching { AppleMusicMatcher.fetchPublicEditorialShelves() }.getOrDefault(emptyList())
            if (editorial.isNotEmpty()) {
                _uiState.update { st ->
                    if (st.appleHomeShelves.isEmpty()) st.copy(appleHomeShelves = editorial) else st
                }
            }
        }
    }

    private fun enrichAppleArtInBackground(candidates: List<Track>) {
        if (!_uiState.value.preferences.appleMusicCrossMatch) return
        viewModelScope.launch {
            for (t in candidates) {
                val cached = AppleMusicMatcher.cachedArtworkUrl(t.title, t.artist, t.ytVideoId)
                val art = cached ?: AppleMusicMatcher.resolveArtworkOnly(t) ?: continue
                if (art == t.artUri) continue
                // Only patch immediately if the track had no thumbnail yet (prevents visible delayed thumbnail swaps)
                if (!t.artUri.isNullOrBlank()) continue
                fun patch(item: Track): Track =
                    if (item.id == t.id && item.ytVideoId == t.ytVideoId && item.artUri.isNullOrBlank()) item.copy(artUri = art) else item
                _uiState.update { state ->
                    state.copy(
                        tracks = state.tracks.map(::patch),
                        ytHomeTracks = state.ytHomeTracks.map(::patch),
                        ytRecommendedTracks = state.ytRecommendedTracks.map(::patch),
                        ytSearchResults = state.ytSearchResults.map(::patch),
                        ytHomeShelves = state.ytHomeShelves.map { sh -> sh.copy(tracks = sh.tracks.map(::patch)) },
                        currentTrack = state.currentTrack?.let(::patch),
                    )
                }
            }
        }
    }

    private fun enrichCollectionsAppleArtInBackground(candidates: List<YtCollection>) {
        if (!_uiState.value.preferences.appleMusicCrossMatch) return
        viewModelScope.launch {
            for (c in candidates) {
                val isArtist = c.type.equals("ARTIST", ignoreCase = true)
                val cached = AppleMusicMatcher.cachedCollectionArtworkUrl(c.title, c.subtitle, isArtist)
                val art = cached ?: AppleMusicMatcher.resolveCollectionArtworkOnly(c.title, c.subtitle, isArtist) ?: continue
                if (art == c.artUri) continue
                // Only patch immediately if the card had no thumbnail yet (prevents visible delayed thumbnail swaps)
                if (!c.artUri.isNullOrBlank()) continue
                fun patchCol(col: YtCollection): YtCollection =
                    if (col.browseId == c.browseId && col.artUri.isNullOrBlank()) col.copy(artUri = art) else col
                _uiState.update { state ->
                    state.copy(
                        ytAlbums = state.ytAlbums.map(::patchCol),
                        ytSearchAlbums = state.ytSearchAlbums.map(::patchCol),
                        ytSearchArtists = state.ytSearchArtists.map(::patchCol),
                        ytHomeShelves = state.ytHomeShelves.map { sh -> sh.copy(collections = sh.collections.map(::patchCol)) },
                    )
                }
            }
        }
    }

    fun openYtCollection(browseId: String) {
        if (browseId.startsWith("APPLE_CAT_PL:") || browseId.startsWith("APPLE_CAT_ALB:") || browseId.startsWith("APPLE_CAT_ART:")) {
            val manager = appleMusicDirectManager
            val stateNow = _uiState.value
            val cachedCard = (stateNow.appleHomeShelves.flatMap { it.collections } +
                stateNow.appleSearchArtists +
                stateNow.appleSearchAlbums +
                stateNow.appleDirectSearchPlaylists)
                .firstOrNull { it.browseId == browseId }
            val kindType = when {
                browseId.startsWith("APPLE_CAT_ART:") -> "ARTIST"
                browseId.startsWith("APPLE_CAT_ALB:") -> "ALBUM"
                else -> "PLAYLIST"
            }
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        isLoadingYtBrowse = true,
                        activeYtCollection = YtCollectionDetail(
                            browseId = browseId,
                            title = cachedCard?.title ?: "Loading…",
                            subtitle = cachedCard?.subtitle ?: "Apple Music",
                            meta = "Apple Music",
                            artUri = cachedCard?.artUri,
                            type = kindType,
                        ),
                    )
                }
                val detail = if (manager != null && manager.isReadyForCatalog) {
                    runCatching {
                        manager.getCatalogCollectionDetail(browseId, cachedCard) { it.toAppleCadenceTrack() }
                    }.getOrNull()
                } else null
                _uiState.update {
                    it.copy(
                        activeYtCollection = detail ?: it.activeYtCollection,
                        isLoadingYtBrowse = false,
                    )
                }
            }
            return
        }
        if (browseId.startsWith("APPLE_LIB_PL:") || browseId.startsWith("APPLE_LIB_ALB:")) {
            val isAlbum = browseId.startsWith("APPLE_LIB_ALB:")
            val plId = browseId.removePrefix("APPLE_LIB_PL:").removePrefix("APPLE_LIB_ALB:")
            val token = _uiState.value.preferences.appleMusicToken
            val cachedCard = _uiState.value.ytAlbums.firstOrNull { it.browseId == browseId }
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        isLoadingYtBrowse = true,
                        activeYtCollection = YtCollectionDetail(
                            browseId = browseId,
                            title = cachedCard?.title ?: "Loading…",
                            subtitle = "Apple Music Library",
                            meta = "Synced Playlist",
                            artUri = cachedCard?.artUri,
                            type = "PLAYLIST",
                        ),
                    )
                }
                val detail = withContext(Dispatchers.IO) {
                    val queries = AppleMusicMatcher.fetchLibraryPlaylistTracks(token, plId, isAlbum = isAlbum).take(60)
                    val resolved = mutableListOf<Track>()
                    val seenVid = HashSet<String>()
                    for (chunk in queries.chunked(8)) {
                        val hits = coroutineScope {
                            chunk.map { q ->
                                async { runCatching { InnerTube.searchSongs(q).firstOrNull()?.toCadenceTrack() }.getOrNull() }
                            }.awaitAll()
                        }
                        for (hit in hits) {
                            val vid = hit?.ytVideoId ?: continue
                            if (seenVid.add(vid)) resolved.add(hit)
                        }
                    }
                    YtCollectionDetail(
                        browseId = browseId,
                        title = cachedCard?.title ?: "Library Playlist",
                        subtitle = "Apple Music Library",
                        meta = "${resolved.size} songs",
                        artUri = cachedCard?.artUri,
                        type = "PLAYLIST",
                        tracks = resolved,
                    )
                }
                _uiState.update { it.copy(activeYtCollection = detail, isLoadingYtBrowse = false) }
            }
            return
        }
        if (browseId.startsWith("APPLE_PL:")) {
            val appleUrl = browseId.removePrefix("APPLE_PL:")
            val cachedCard = (_uiState.value.appleHomeShelves.flatMap { it.collections } + _uiState.value.appleSearchPlaylists).firstOrNull { it.browseId == browseId }
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        isLoadingYtBrowse = true,
                        activeYtCollection = YtCollectionDetail(
                            browseId = browseId,
                            title = cachedCard?.title ?: "Loading…",
                            subtitle = cachedCard?.subtitle ?: "Apple Music",
                            meta = "Apple Music Playlist",
                            artUri = cachedCard?.artUri,
                            type = "PLAYLIST",
                        ),
                    )
                }
                val detail = withContext(Dispatchers.IO) {
                    val (apiQueries, motionUrl) = coroutineScope {
                        val qDef = async { AppleMusicMatcher.fetchCatalogPlaylistTracks(appleUrl) }
                        val mDef = async { AppleMusicMatcher.fetchCatalogPlaylistMotionVideo(appleUrl) }
                        qDef.await() to mDef.await()
                    }
                    if (!motionUrl.isNullOrBlank()) {
                        _uiState.update { state ->
                            val cur = state.activeYtCollection
                            if (cur != null && cur.browseId == browseId) {
                                state.copy(activeYtCollection = cur.copy(motionPosterUrl = motionUrl))
                            } else state
                        }
                    }
                    val parsed = if (apiQueries.isEmpty() && appleUrl.startsWith("http")) PlaylistImporter.parseUrl(appleUrl) else null
                    val queries = (if (apiQueries.isNotEmpty()) apiQueries else parsed?.trackQueries.orEmpty()).take(60)
                    val resolved = mutableListOf<Track>()
                    val seenVid = HashSet<String>()
                    for (chunk in queries.chunked(8)) {
                        val hits = coroutineScope {
                            chunk.map { q ->
                                async { runCatching { InnerTube.searchSongs(q).firstOrNull()?.toCadenceTrack() }.getOrNull() }
                            }.awaitAll()
                        }
                        for (hit in hits) {
                            val vid = hit?.ytVideoId ?: continue
                            if (seenVid.add(vid)) resolved.add(hit)
                        }
                    }
                    YtCollectionDetail(
                        browseId = browseId,
                        title = parsed?.playlistName ?: cachedCard?.title ?: "Apple Music Playlist",
                        subtitle = cachedCard?.subtitle ?: "Apple Music",
                        meta = "${resolved.size} songs · Apple Music",
                        artUri = parsed?.artUri ?: cachedCard?.artUri,
                        motionPosterUrl = motionUrl,
                        type = "PLAYLIST",
                        tracks = resolved,
                    )
                }
                _uiState.update { it.copy(activeYtCollection = detail, isLoadingYtBrowse = false) }
            }
            return
        }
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
                showToast("Couldn't load page. Check your connection.")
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
        _uiState.update {
            it.copy(
                ytQueue = tracks,
                isShuffleEnabled = if (it.preferences.playResetsShuffle) false else it.isShuffleEnabled,
            )
        }
        playTrack(startTrack)
    }

    private fun observePreferences() {
        viewModelScope.launch {
            prefsRepo.preferencesFlow.collect { prefs ->
                CadencePlaybackBridge.jioSaavnEnabled = prefs.jioSaavnUpgrade
                CadencePlaybackBridge.tidalLosslessEnabled = prefs.tidalLosslessEnabled
                CadencePlaybackBridge.qobuzLosslessEnabled = prefs.qobuzLosslessEnabled
                CadencePlaybackBridge.skipSilenceEnabled = prefs.skipSilence
                CadencePlaybackBridge.onApplySkipSilence?.invoke(prefs.skipSilence)
                CadencePlaybackBridge.wifiAudioQuality = prefs.wifiAudioQuality
                CadencePlaybackBridge.cellularAudioQuality = prefs.cellularAudioQuality
                CadencePlaybackBridge.smartCacheCapGb = prefs.smartCacheCapGb
                CadencePlaybackBridge.seamlessQualityUpgrade = prefs.seamlessQualityUpgrade
                CadencePlaybackBridge.replayGainMode = prefs.replayGainMode
                CadencePlaybackBridge.disableNormalizationOnSpeaker = prefs.disableNormalizationOnSpeaker
                CadencePlaybackBridge.fadeOnPlayPause = prefs.fadeOnPlayPause
                CadencePlaybackBridge.sleepTimerFadeOut = prefs.sleepTimerFadeOut
                CadencePlaybackBridge.stopOnTaskRemoved = prefs.stopOnTaskRemoved
                CadencePlaybackBridge.lyricsStyle = prefs.lyricsStyle
                CadencePlaybackBridge.showQueueHistory = prefs.showQueueHistory
                CadencePlaybackBridge.continueToNextAlbum = prefs.continueToNextAlbum
                CadencePlaybackBridge.hideSongStatus = prefs.hideSongStatus
                CadencePlaybackBridge.preferMusicOnlyVersion = prefs.preferMusicOnlyVersion
                CadencePlaybackBridge.squareVideoThumbnails = prefs.squareVideoThumbnails
                CadencePlaybackBridge.onApplyNormalization?.invoke()
                com.cadence.music.catalog.SpotifySyncManager.updateCookie(prefs.spotifySpdcCookie)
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
                    if (_uiState.value.currentTrack != null) {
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
                        _playbackPosition.value = PlaybackPosition(0L, entry.track.durationMs)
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
                    if (!state.isPlaying) continue
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastApplePositionPushMs < 900L) continue
                    val manager = appleMusicDirectManager ?: continue
                    val position = runCatching { manager.playbackPosition() }.getOrNull() ?: continue
                    val posMs = (position.positionSeconds * 1000.0).toLong().coerceAtLeast(0L)
                    val durMs = (position.durationSeconds * 1000.0).toLong().takeIf { it > 0L }
                        ?: _playbackPosition.value.durationMs.takeIf { it > 0L }
                        ?: track.durationMs
                    _playbackPosition.value = PlaybackPosition(posMs, durMs)
                    continue
                }
                val prev = _playbackPosition.value
                var nextPos = prev.positionMs
                var nextDur = prev.durationMs.coerceAtLeast(track.durationMs)
                if (controller?.currentMediaItem != null) {
                    if (!state.isPlaying && prev.durationMs > 0L) continue
                    nextPos = (controller?.currentPosition ?: prev.positionMs).coerceAtLeast(0L)
                    val rawDur = controller?.duration ?: -1L
                    nextDur = if (rawDur > 0L) rawDur else track.durationMs.coerceAtLeast(1L)
                    if (nextPos != prev.positionMs || nextDur != prev.durationMs) {
                        _playbackPosition.value = PlaybackPosition(nextPos, nextDur)
                    }
                } else if (state.isPlaying) {
                    nextPos = prev.positionMs + 250L
                    nextDur = track.durationMs.coerceAtLeast(1L)
                    if (nextPos >= nextDur) {
                        skipNext()
                        continue
                    } else {
                        _playbackPosition.value = PlaybackPosition(nextPos, nextDur)
                    }
                } else {
                    continue
                }
                val cfSec = state.preferences.crossfadeSeconds
                val mediaCtrl = controller
                if (cfSec > 0 && state.isPlaying && !state.usbAudio.isBitPerfectActive && nextDur > 20_000L && mediaCtrl != null) {
                    val remainingMs = nextDur - nextPos
                    val cfMs = cfSec * 1000L
                    val trackKey = track.ytVideoId ?: track.id.toString()
                    if (remainingMs in 1..cfMs && crossfadeTriggeredTrackKey != trackKey) {
                        val nextCandidate = peekNextTrack(state)
                        if (nextCandidate != null && CadencePlaybackBridge.onCrossfadeToNext?.invoke(nextCandidate, cfSec) == true) {
                            crossfadeTriggeredTrackKey = trackKey
                        } else {
                            val frac = (remainingMs.toFloat() / cfMs.toFloat()).coerceIn(0.08f, 1f)
                            mediaCtrl.volume = frac
                            if (remainingMs <= 450L) {
                                crossfadeTriggeredTrackKey = trackKey
                                skipNext()
                                mediaCtrl.volume = 1f
                            }
                        }
                    } else if (remainingMs > cfMs && mediaCtrl.volume < 0.99f) {
                        mediaCtrl.volume = 1f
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
        localTracks = emptyList()
        _uiState.update { it.copy(isScanning = false) }
    }

    private fun isDspOrDirectOutputActive(): Boolean {
        val dspOn = com.cadence.music.audio.dsp.CadenceDspStore.current().enabled
        // Only exclude Apple Music when Bit-Perfect USB Direct is ACTUALLY active (DAC connected),
        // not merely because the usbDirectAudio preference toggle defaults to true on System output.
        val usbDirect = CadencePlaybackBridge.isBitPerfectUsbActive
        return dspOn || usbDirect
    }

    private fun publishAppleMusicAudioStats() {
        val quality = _uiState.value.preferences.wifiAudioQuality
        CadencePlaybackBridge.publishAudioStats(
            AudioStatsSnapshot(
                sourceLabel = "Apple Music · Direct",
                codec = "AAC / ALAC (MusicKit)",
                mimeType = "audio/mp4",
                sampleRateHz = 44_100,
                bitDepth = 16,
                bitrateKbps = 256,
                channels = 2,
                networkLabel = "Wi-Fi",
                qualityCeiling = quality,
                normalizationLabel = "Apple Music",
            )
        )
    }

    private fun playAppleTrackViaExoPipeline(track: Track) {
        viewModelScope.launch {
            val query = "${AppleMusicMatcher.cleanTitle(track.title)} ${track.artist}".trim()
            val ytMatch = runCatching {
                com.enes.innertube.InnerTube.searchSongs(query).firstOrNull()?.toCadenceTrack()
            }.getOrNull()
            if (ytMatch != null) {
                val bridged = ytMatch.copy(
                    title = track.title,
                    artist = track.artist,
                    album = track.album.ifBlank { ytMatch.album },
                    artUri = track.artUri ?: ytMatch.artUri,
                    motionPosterUrl = track.motionPosterUrl ?: ytMatch.motionPosterUrl,
                    appleMusicCatalogId = null,
                    appleMusicLibraryId = null,
                )
                playTrackInternal(bridged, allowAppleAuto = false)
            } else {
                showToast("No alternate stream available for DSP/USB Direct")
            }
        }
    }

    private var autoSourceJob: Job? = null

    fun playTrack(track: Track) {
        autoSourceJob?.cancel()
        val dspOrDirect = isDspOrDirectOutputActive()
        if (track.isAppleMusicTrack) {
            if (dspOrDirect) {
                playAppleTrackViaExoPipeline(track)
            } else {
                playDirectAppleMusicTrack(track)
            }
            return
        }
        val manager = appleMusicDirectManager
        val canAutoApple = !dspOrDirect &&
            track.ytVideoId != null &&
            manager != null &&
            manager.isReadyForCatalog &&
            manager.isPlaybackAuthorized
        val ctx = getApplication<Application>()
        val isOffline = track.ytVideoId?.let { CadenceDownloadManager.localFileFor(ctx, it) } != null
        if (canAutoApple && !isOffline) {
            autoSourceJob = viewModelScope.launch {
                val prefs = _uiState.value.preferences
                val medium = OutputMediumAnalyzer.refresh(ctx)
                val isSbcOnly = medium.kind == OutputMediumKind.BT_SBC
                val autoLosslessMedium = medium.kind == OutputMediumKind.USB_DAC ||
                    medium.kind == OutputMediumKind.WIRED_ANALOG ||
                    medium.kind == OutputMediumKind.BT_HI_RES
                val losslessWanted = !isSbcOnly &&
                    (prefs.tidalLosslessEnabled || prefs.qobuzLosslessEnabled) &&
                    (autoLosslessMedium || prefs.wifiAudioQuality == "LOSSLESS")
                val losslessHit = if (losslessWanted) {
                    runCatching {
                        com.cadence.music.catalog.LosslessAudioResolver.resolve(
                            cacheKey = track.ytVideoId!!,
                            title = track.title,
                            artist = track.artist,
                            durationMs = track.durationMs,
                            enableQobuz = prefs.qobuzLosslessEnabled,
                            enableTidal = prefs.tidalLosslessEnabled,
                        )
                    }.getOrNull()
                } else null
                if (losslessHit != null || isSbcOnly) {
                    playTrackInternal(track, allowAppleAuto = false)
                } else {
                    val canonTitle = AppleMusicMatcher.canonicalTitle(track.title)
                    val canonLower = canonTitle.lowercase().trim()
                    val artistTokens = track.artist
                        .split(",", "·", "&", "feat.", "ft.", ignoreCase = true)
                        .map { it.trim().lowercase() }
                        .filter { it.length >= 2 }
                    val primaryArtist = artistTokens.firstOrNull().orEmpty()
                    fun matchesSong(song: com.druware.musickit.MusicSong): Boolean {
                        val tNorm = AppleMusicMatcher.canonicalTitle(song.title).lowercase().trim()
                        val aNorm = song.artistName.lowercase().trim()
                        val titleOk = tNorm == canonLower || tNorm.contains(canonLower) || canonLower.contains(tNorm)
                        val artistOk = artistTokens.isEmpty() || artistTokens.any { tok -> aNorm.contains(tok) || tok.contains(aNorm) }
                        return titleOk && artistOk
                    }
                    val appleCandidate = runCatching {
                        val primaryHits = manager.searchCatalogSongs("$canonTitle $primaryArtist".trim(), 8)
                        primaryHits.firstOrNull(::matchesSong)
                            ?: if (primaryArtist.isNotBlank()) {
                                manager.searchCatalogSongs(canonTitle, 6).firstOrNull(::matchesSong)
                            } else null
                    }.getOrNull()
                    if (appleCandidate != null) {
                        val appleTrack = appleCandidate.toAppleCadenceTrack().copy(
                            motionPosterUrl = track.motionPosterUrl,
                        )
                        playDirectAppleMusicTrack(appleTrack)
                    } else {
                        playTrackInternal(track, allowAppleAuto = false)
                    }
                }
            }
            return
        }
        playTrackInternal(track, allowAppleAuto = false)
    }

    private fun playTrackInternal(track: Track, @Suppress("UNUSED_PARAMETER") allowAppleAuto: Boolean) {
        activeAppleQueueEntries = emptyList()
        controller?.shuffleModeEnabled = false
        controller?.repeatMode = Player.REPEAT_MODE_OFF
        val ctx = getApplication<Application>()
        val offlineFile = track.ytVideoId?.let { CadenceDownloadManager.localFileFor(ctx, it) }
        val preferOnlineLossless = offlineFile != null &&
            com.cadence.music.data.CadenceFeaturePrefs.preferOnlineLosslessOverDownloads.value &&
            offlineFile.extension.lowercase() !in setOf("flac", "wav", "alac", "aif", "aiff") &&
            (_uiState.value.preferences.qobuzLosslessEnabled ||
                _uiState.value.preferences.tidalLosslessEnabled ||
                AudioSourceModulePrefs.openSubsonicEnabled) &&
            runCatching {
                val cm = ctx.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
                val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                caps != null && (caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) ||
                    caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
            }.getOrDefault(false)
        val resolvedTrack = if (offlineFile != null && !preferOnlineLossless) {
            track.copy(
                contentUri = Uri.fromFile(offlineFile).toString(),
                codecLabel = "Offline",
            )
        } else {
            track
        }

        val appleEnabled = _uiState.value.preferences.appleMusicCrossMatch
        val cachedAppleArt = if (appleEnabled) {
            AppleMusicMatcher.cachedArtworkUrl(resolvedTrack.title, resolvedTrack.artist, resolvedTrack.ytVideoId)
        } else null
        val cachedMotion = if (appleEnabled) {
            AppleMusicMatcher.cachedMotionPosterUrl(resolvedTrack.title, resolvedTrack.artist, resolvedTrack.ytVideoId)
        } else null
        val hasAuthoritativeAppleArt = resolvedTrack.artUri?.contains("mzstatic.com", ignoreCase = true) == true
        val initialDisplayTrack = when {
            hasAuthoritativeAppleArt -> resolvedTrack.copy(
                motionPosterUrl = resolvedTrack.motionPosterUrl ?: cachedMotion,
            )
            cachedAppleArt != null -> resolvedTrack.copy(
                artUri = cachedAppleArt,
                motionPosterUrl = cachedMotion ?: resolvedTrack.motionPosterUrl,
            )
            appleEnabled -> resolvedTrack.copy(
                artUri = null,
                motionPosterUrl = cachedMotion ?: resolvedTrack.motionPosterUrl,
            )
            else -> resolvedTrack
        }

        val prevTrack = _uiState.value.currentTrack
        val newKey = resolvedTrack.ytVideoId ?: "local:${resolvedTrack.id}"
        sessionPlayedKeys.add(newKey)
        if (prevTrack != null && (prevTrack.ytVideoId ?: "local:${prevTrack.id}") != newKey) {
            _uiState.update { st ->
                val prevKey = prevTrack.ytVideoId ?: "local:${prevTrack.id}"
                val updatedHistory = (listOf(prevTrack) + st.queueHistory.filterNot { (it.ytVideoId ?: "local:${it.id}") == prevKey }).take(25)
                st.copy(queueHistory = updatedHistory)
            }
        }
        PlaybackPerfTracer.onPlayTapped()
        _playbackPosition.value = PlaybackPosition(0L, resolvedTrack.durationMs)
        _uiState.update {
            it.copy(
                currentTrack = initialDisplayTrack,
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

        crossfadeTriggeredTrackKey = null
        controller?.volume = 1f
        viewModelScope.launch {
            val updatedStats = CadenceExtrasStore.recordPlay(getApplication(), resolvedTrack)
            _uiState.update { it.copy(listeningStats = updatedStats) }
        }
        if (_uiState.value.sleepTimerMode.equals("End of track", ignoreCase = true)) {
            _uiState.update { it.copy(sleepTimerMode = "Off", sleepTimerRemainingMs = 0L) }
            controller?.pause()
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

    private var sourceProbeJob: Job? = null

    fun refreshAvailableSourcesForCurrentTrack() {
        val track = _uiState.value.currentTrack ?: return
        sourceProbeJob?.cancel()
        sourceProbeJob = viewModelScope.launch {
            val ctx = getApplication<Application>()
            val stats = CadencePlaybackBridge.audioStats.value
            val currentSrcLabel = stats.sourceLabel.lowercase()
            val dspOrDirect = isDspOrDirectOutputActive()
            val manager = appleMusicDirectManager
            val hasApple = !dspOrDirect && manager != null && manager.isReadyForCatalog && manager.isPlaybackAuthorized
            val isOffline = track.ytVideoId?.let { CadenceDownloadManager.localFileFor(ctx, it) } != null

            val initial = buildList {
                if (isOffline) {
                    add(TrackSourceOption("offline", "Offline", "Downloaded file", true, currentSrcLabel.contains("offline")))
                }
                add(
                    TrackSourceOption(
                        id = "apple",
                        label = "Apple Music",
                        detail = if (dspOrDirect) "Disabled with DSP/USB Direct" else if (hasApple) "Checking…" else "Connect in Settings",
                        available = track.isAppleMusicTrack && !dspOrDirect,
                        isCurrent = track.isAppleMusicTrack && !dspOrDirect,
                    ),
                )
                add(TrackSourceOption("tidal", "Tidal", if (com.cadence.music.catalog.LosslessProvider.Tidal.session.verified.value) "Checking…" else "Not verified", false, currentSrcLabel.contains("tidal")))
                add(TrackSourceOption("qobuz", "Qobuz", if (com.cadence.music.catalog.LosslessProvider.Qobuz.session.verified.value) "Checking…" else "Not verified", false, currentSrcLabel.contains("qobuz")))
                add(TrackSourceOption("jiosaavn", "JioSaavn", "Checking…", false, currentSrcLabel.contains("jiosaavn")))
                add(TrackSourceOption("youtube", "YouTube Music", "Opus / AAC", true, !track.isAppleMusicTrack && !currentSrcLabel.contains("tidal") && !currentSrcLabel.contains("qobuz") && !currentSrcLabel.contains("jiosaavn") && !currentSrcLabel.contains("offline")))
            }
            CadencePlaybackBridge.publishAvailableSources(initial, loading = true)

            val canonTitle = AppleMusicMatcher.canonicalTitle(track.title)
            val artistTokens = track.artist
                .split(",", "·", "&", "feat.", "ft.", ignoreCase = true)
                .map { it.trim().lowercase() }
                .filter { it.length >= 2 }
            val primaryArtist = artistTokens.firstOrNull().orEmpty()
            val cacheKey = track.ytVideoId ?: "am:${track.appleMusicCatalogId ?: track.id}"

            val probed = withContext(Dispatchers.IO) {
                coroutineScope {
                    val appleDef = async {
                        if (!hasApple) false to (if (dspOrDirect) "Disabled with DSP/USB Direct" else "Connect in Settings")
                        else if (track.isAppleMusicTrack) true to "Lossless · ALAC/AAC"
                        else {
                            val hit = runCatching {
                                manager!!.searchCatalogSongs("$canonTitle $primaryArtist".trim(), 6)
                                    .firstOrNull { song ->
                                        val tn = AppleMusicMatcher.canonicalTitle(song.title).lowercase()
                                        val an = song.artistName.lowercase()
                                        (tn.contains(canonTitle.lowercase()) || canonTitle.lowercase().contains(tn)) &&
                                            (artistTokens.isEmpty() || artistTokens.any { an.contains(it) || it.contains(an) })
                                    }
                            }.getOrNull()
                            if (hit != null) true to "Lossless · ALAC/AAC" else false to "No catalog match"
                        }
                    }
                    val tidalDef = async {
                        if (!com.cadence.music.catalog.LosslessProvider.Tidal.session.verified.value) {
                            false to "Verify in Settings"
                        } else {
                            val hit = runCatching {
                                com.cadence.music.catalog.LosslessAudioResolver.resolve(
                                    cacheKey = cacheKey,
                                    title = track.title,
                                    artist = track.artist,
                                    durationMs = track.durationMs,
                                    enableQobuz = false,
                                    enableTidal = true,
                                )
                            }.getOrNull()
                            if (hit != null) true to "${hit.second.bitDepth ?: 16}-bit/${(hit.second.sampleRateHz ?: 44100) / 1000}kHz FLAC"
                            else false to "No match"
                        }
                    }
                    val qobuzDef = async {
                        if (!com.cadence.music.catalog.LosslessProvider.Qobuz.session.verified.value) {
                            false to "Verify in Settings"
                        } else {
                            val hit = runCatching {
                                com.cadence.music.catalog.LosslessAudioResolver.resolve(
                                    cacheKey = cacheKey,
                                    title = track.title,
                                    artist = track.artist,
                                    durationMs = track.durationMs,
                                    enableQobuz = true,
                                    enableTidal = false,
                                )
                            }.getOrNull()
                            if (hit != null) true to "${hit.second.bitDepth ?: 16}-bit/${(hit.second.sampleRateHz ?: 44100) / 1000}kHz FLAC"
                            else false to "No match"
                        }
                    }
                    val saavnDef = async {
                        val hit = runCatching {
                            com.cadence.music.catalog.JioSaavnResolver.resolve(
                                cacheKey = cacheKey,
                                title = track.title,
                                artist = track.artist,
                                durationMs = track.durationMs,
                            )
                        }.getOrNull()
                        if (hit != null) true to "${hit.bitrate / 1000}k AAC" else false to "No match"
                    }
                    val ytDef = async {
                        val vid = track.ytVideoId ?: runCatching {
                            com.enes.innertube.InnerTube.searchSongs("$canonTitle $primaryArtist".trim()).firstOrNull()?.id
                        }.getOrNull()
                        if (vid != null) true to "Opus / AAC" else false to "Unavailable"
                    }

                    val (appleOk, appleDetail) = appleDef.await()
                    val (tidalOk, tidalDetail) = tidalDef.await()
                    val (qobuzOk, qobuzDetail) = qobuzDef.await()
                    val (saavnOk, saavnDetail) = saavnDef.await()
                    val (ytOk, ytDetail) = ytDef.await()

                    buildList {
                        if (isOffline) {
                            add(TrackSourceOption("offline", "Offline", "Downloaded file", true, currentSrcLabel.contains("offline")))
                        }
                        add(TrackSourceOption("apple", "Apple Music", appleDetail, appleOk, track.isAppleMusicTrack && !dspOrDirect))
                        add(TrackSourceOption("tidal", "Tidal", tidalDetail, tidalOk, currentSrcLabel.contains("tidal")))
                        add(TrackSourceOption("qobuz", "Qobuz", qobuzDetail, qobuzOk, currentSrcLabel.contains("qobuz")))
                        add(TrackSourceOption("jiosaavn", "JioSaavn", saavnDetail, saavnOk, currentSrcLabel.contains("jiosaavn")))
                        add(TrackSourceOption("youtube", "YouTube Music", ytDetail, ytOk, !track.isAppleMusicTrack && !currentSrcLabel.contains("tidal") && !currentSrcLabel.contains("qobuz") && !currentSrcLabel.contains("jiosaavn") && !currentSrcLabel.contains("offline")))
                    }
                }
            }
            CadencePlaybackBridge.publishAvailableSources(probed, loading = false)
        }
    }

    fun switchCurrentTrackSource(sourceId: String) {
        val track = _uiState.value.currentTrack ?: return
        val resumeMs = _playbackPosition.value.positionMs.coerceAtLeast(0L)
        viewModelScope.launch {
            val canonTitle = AppleMusicMatcher.canonicalTitle(track.title)
            val primaryArtist = track.artist.split(",", "·", "&", "feat.", "ft.", ignoreCase = true)
                .firstOrNull()?.trim().orEmpty()
            if (sourceId == "apple") {
                val manager = appleMusicDirectManager ?: return@launch
                if (isDspOrDirectOutputActive()) {
                    showToast("Turn off DSP/USB Direct in Audio settings to play Apple Music")
                    return@launch
                }
                val appleTrack = if (track.isAppleMusicTrack) {
                    track
                } else {
                    val hit = withContext(Dispatchers.IO) {
                        runCatching {
                            manager.searchCatalogSongs("$canonTitle $primaryArtist".trim(), 6).firstOrNull()
                        }.getOrNull()
                    } ?: return@launch
                    hit.toAppleCadenceTrack().copy(
                        artUri = track.artUri ?: hit.artworkUrl(1200),
                        motionPosterUrl = track.motionPosterUrl,
                    )
                }
                playDirectAppleMusicTrack(appleTrack)
                if (resumeMs > 1500L) {
                    delay(600L)
                    runCatching { manager.seekTo(resumeMs) }
                }
                refreshAvailableSourcesForCurrentTrack()
                return@launch
            }

            // Switching to an ExoPlayer-backed source (Tidal, Qobuz, JioSaavn, YouTube, Offline)
            val ytTrack = if (track.ytVideoId != null) {
                track.copy(appleMusicCatalogId = null, appleMusicLibraryId = null)
            } else {
                val hit = withContext(Dispatchers.IO) {
                    runCatching {
                        com.enes.innertube.InnerTube.searchSongs("$canonTitle $primaryArtist".trim())
                            .firstOrNull()?.toCadenceTrack()
                    }.getOrNull()
                } ?: return@launch
                hit.copy(
                    title = track.title,
                    artist = track.artist,
                    album = track.album.ifBlank { hit.album },
                    artUri = track.artUri ?: hit.artUri,
                    motionPosterUrl = track.motionPosterUrl ?: hit.motionPosterUrl,
                    appleMusicCatalogId = null,
                    appleMusicLibraryId = null,
                )
            }
            val vid = ytTrack.ytVideoId ?: return@launch
            if (sourceId == "offline") {
                CadencePlaybackBridge.preferredSourceByVideoId.remove(vid)
            } else {
                CadencePlaybackBridge.preferredSourceByVideoId[vid] = sourceId
            }
            CadencePlaybackBridge.onEvictStreamCache?.invoke(vid)
            CadencePlaybackBridge.trackMetadataByVideoId[vid] = ytTrack
            appleMusicDirectManager?.pause()
            playTrackInternal(ytTrack, allowAppleAuto = false)
            if (resumeMs > 1500L) {
                delay(450L)
                controller?.seekTo(resumeMs)
            }
            delay(500L)
            refreshAvailableSourcesForCurrentTrack()
        }
    }

    private fun playDirectAppleMusicTrack(track: Track) {
        val manager = appleMusicDirectManager
        if (manager == null || !manager.isReadyForCatalog) {
            showToast("Connect Apple Music in Settings to play")
            return
        }
        activeAppleQueueEntries = emptyList()
        controller?.stop()
        controller?.clearMediaItems()
        publishAppleMusicAudioStats()
        _playbackPosition.value = PlaybackPosition(0L, track.durationMs)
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
        if (_uiState.value.preferences.appleMusicCrossMatch) {
            crossMatchWithAppleMusic(track)
        }
        viewModelScope.launch {
            runCatching { manager.play(track) }.onFailure { error ->
                _uiState.update { it.copy(isPlaying = false) }
                showToast("Couldn't play Apple Music track. Try again.")
            }
        }
    }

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

    fun playAppleMusicQueue(
        entries: List<AppleMusicQueueEntry>,
        startIndex: Int = 0,
    ) {
        if (entries.isEmpty() || startIndex !in entries.indices) return
        val manager = appleMusicDirectManager
        if (manager == null || !manager.isReadyForCatalog) {
            showToast("Connect Apple Music in Settings to play")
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
        _playbackPosition.value = PlaybackPosition(0L, selectedTrack.durationMs)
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
                showToast("Couldn't start Apple Music queue. Try again.")
            }
        }
    }

    private fun resolveLyricsForTrack(track: Track, forcedProvider: String? = null) {
        lyricsJob?.cancel()
        lyricsJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingLyrics = true) }
            val doc = LyricsRepository.resolveLyrics(getApplication(), track, forcedProvider = forcedProvider)
            _uiState.update { state ->
                if (state.currentTrack?.id == track.id && state.currentTrack.ytVideoId == track.ytVideoId) {
                    state.copy(lyricsDoc = doc ?: state.lyricsDoc, isLoadingLyrics = false)
                } else {
                    state.copy(isLoadingLyrics = false)
                }
            }
        }
    }

    fun reloadLyricsFromProvider(provider: String?) {
        val current = _uiState.value.currentTrack ?: return
        LyricsRepository.invalidateTrack(current)
        resolveLyricsForTrack(current, forcedProvider = provider)
    }

    private fun crossMatchWithAppleMusic(track: Track) {
        appleMatchJob?.cancel()
        appleMatchJob = viewModelScope.launch {
            val trackHasAppleArt = track.artUri?.contains("mzstatic.com", ignoreCase = true) == true
            val quickAppleArt = if (trackHasAppleArt) {
                track.artUri
            } else {
                withTimeoutOrNull(950L) {
                    AppleMusicMatcher.resolveArtworkOnly(track)
                }
            }
            if (!trackHasAppleArt && !quickAppleArt.isNullOrBlank()) {
                _uiState.update { state ->
                    val isSame = state.currentTrack?.id == track.id && state.currentTrack.ytVideoId == track.ytVideoId
                    val curHasAppleArt = state.currentTrack?.artUri?.contains("mzstatic.com", ignoreCase = true) == true
                    if (isSame && !curHasAppleArt && state.currentTrack?.artUri != quickAppleArt) {
                        state.copy(currentTrack = state.currentTrack?.copy(artUri = quickAppleArt))
                    } else state
                }
            }
            val matched = AppleMusicMatcher.match(track)
            if (matched == null) {
                // Only fall back to YouTube artwork when Apple Music returns no match
                val fallbackArt = quickAppleArt ?: track.artUri
                if (!fallbackArt.isNullOrBlank()) {
                    _uiState.update { state ->
                        val isSame = state.currentTrack?.id == track.id && state.currentTrack.ytVideoId == track.ytVideoId
                        if (isSame && state.currentTrack?.artUri.isNullOrBlank()) {
                            state.copy(currentTrack = state.currentTrack?.copy(artUri = fallbackArt))
                        } else state
                    }
                }
                return@launch
            }
            val existingArt = _uiState.value.currentTrack
                ?.takeIf { it.id == track.id && it.ytVideoId == track.ytVideoId }
                ?.artUri
            val stableArt = if (!existingArt.isNullOrBlank() && existingArt.contains("mzstatic.com")) {
                existingArt
            } else {
                matched.artworkUrl ?: quickAppleArt ?: track.artUri
            }
            val upgraded = track.copy(
                title = matched.title,
                artist = matched.artist,
                album = matched.album,
                artUri = stableArt,
                motionPosterUrl = matched.motionPosterUrl ?: track.motionPosterUrl,
                durationMs = if (track.durationMs <= 0L) matched.durationMs else track.durationMs,
                codecLabel = when {
                    matched.motionPosterUrl != null -> "Motion Poster"
                    track.codecLabel == "Offline" -> "Offline · Apple Match"
                    else -> "YT · Apple Match"
                },
            )
            var shouldRefreshLyrics = false
            val appleArt = if (trackHasAppleArt) stableArt else matched.artworkUrl?.takeIf { it.isNotBlank() }
            fun applyAppleArt(t: Track): Track =
                if (appleArt != null && t.id == track.id && t.ytVideoId == track.ytVideoId && t.artUri?.contains("mzstatic.com", ignoreCase = true) != true) {
                    t.copy(artUri = appleArt)
                } else t

            if (appleArt != null) {
                controller?.let { mediaCtrl ->
                    val idx = mediaCtrl.currentMediaItemIndex
                    if (idx >= 0 && idx < mediaCtrl.mediaItemCount) {
                        val curItem = mediaCtrl.getMediaItemAt(idx)
                        val updatedItem = curItem.buildUpon()
                            .setMediaMetadata(
                                curItem.mediaMetadata.buildUpon()
                                    .setTitle(upgraded.title)
                                    .setArtist(upgraded.artist)
                                    .setAlbumTitle(upgraded.album)
                                    .setArtworkUri(Uri.parse(appleArt))
                                    .build(),
                            )
                            .build()
                        runCatching { mediaCtrl.replaceMediaItem(idx, updatedItem) }
                    }
                }
            }
            _uiState.update { state ->
                val isSameCurrent = state.currentTrack?.id == track.id && state.currentTrack.ytVideoId == track.ytVideoId
                if (isSameCurrent) {
                    shouldRefreshLyrics = (track.title != upgraded.title || track.artist != upgraded.artist) &&
                        (state.lyricsDoc == null || !state.lyricsDoc.isSynced)
                }
                state.copy(
                    currentTrack = if (isSameCurrent) upgraded else state.currentTrack,
                    ytQueue = if (appleArt != null) state.ytQueue.map(::applyAppleArt) else state.ytQueue,
                    ytRecommendedTracks = if (appleArt != null) state.ytRecommendedTracks.map(::applyAppleArt) else state.ytRecommendedTracks,
                    ytHomeTracks = if (appleArt != null) state.ytHomeTracks.map(::applyAppleArt) else state.ytHomeTracks,
                    ytHomeShelves = if (appleArt != null) state.ytHomeShelves.map { sh -> sh.copy(tracks = sh.tracks.map(::applyAppleArt)) } else state.ytHomeShelves,
                )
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
            showToast(msg)
        }
    }

    fun downloadTrack(track: Track) = downloadTrackWithQuality(track, "HIGH")

    fun downloadTrackWithQuality(track: Track, qualityKey: String) {
        val videoId = track.ytVideoId ?: return
        val ctx = getApplication<Application>()
        if (_uiState.value.downloadProgress.containsKey(videoId)) return
        if (videoId in _uiState.value.downloadedVideoIds) {
            deleteDownload(videoId)
            return
        }
        val quality = com.cadence.music.download.DownloadQuality.fromKey(qualityKey)

        viewModelScope.launch {
            _uiState.update { it.copy(downloadProgress = it.downloadProgress + (videoId to 0.02f)) }
            val result = CadenceDownloadManager.downloadTrack(ctx, track, quality) { pct ->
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
            val msg = if (result != null) "Downloaded ${track.title} (${result.codecLabel})" else "Download failed"
            showToast(msg)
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
            showToast("Removed offline download")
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
                val dedupSession = _uiState.value.preferences.dontRepeatSessionSongs
                val baseFiltered = radioTracks.filter {
                    it.ytVideoId != videoId && !com.cadence.music.data.CadenceFeaturePrefs.isArtistBlocked(it.artist)
                }
                val noRepeats = if (dedupSession) {
                    baseFiltered.filterNot { (it.ytVideoId ?: "local:${it.id}") in sessionPlayedKeys }
                } else {
                    baseFiltered
                }
                val filtered = noRepeats.ifEmpty { baseFiltered }
                val merged = listOf(track) + filtered
                _uiState.update {
                    it.copy(
                        ytQueue = merged,
                        ytRecommendedTracks = filtered.take(18),
                    )
                }
                filtered.firstOrNull()?.let { nextUp ->
                    CadencePlaybackBridge.onPreResolveNextTrack?.invoke(nextUp)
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
            val handledSmooth = CadencePlaybackBridge.onSmoothPlayPause?.invoke(nextPlaying) == true
            if (!handledSmooth) {
                if (nextPlaying) controller?.play() else controller?.pause()
            }
        }
    }

    fun skipNext() {
        val state = _uiState.value
        if (state.currentTrack?.isAppleMusicTrack == true) {
            viewModelScope.launch {
                runCatching { appleMusicDirectManager?.skipToNext() }
                    .onFailure { showToast("Couldn't skip track") }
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
        if (cur?.isAppleMusicTrack == true) {
            val manager = appleMusicDirectManager ?: return
            viewModelScope.launch {
                runCatching {
                    if (_playbackPosition.value.positionMs > 3_500L) manager.seekTo(0L)
                    else manager.skipToPrevious()
                }.onFailure {
                    showToast("Couldn't go to previous track")
                }
            }
            return
        }
        val list = if (cur?.ytVideoId != null && state.ytQueue.isNotEmpty()) state.ytQueue else state.tracks
        if (list.isEmpty()) return
        if (_playbackPosition.value.positionMs > 3_500L) {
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
        val state = _uiState.value
        if (state.currentTrack?.isAppleMusicTrack == true) {
            val dur = _playbackPosition.value.durationMs.coerceAtLeast(state.durationMs).coerceAtLeast(1L)
            val targetMs = (fraction.coerceIn(0f, 1f) * dur).toLong()
            _playbackPosition.value = PlaybackPosition(targetMs, dur)
            val manager = appleMusicDirectManager ?: return
            viewModelScope.launch {
                runCatching { manager.seekTo(targetMs) }.onFailure {
                    showToast("Couldn't seek in Apple Music")
                }
            }
            return
        }
        val dur = _playbackPosition.value.durationMs.coerceAtLeast(_uiState.value.durationMs).coerceAtLeast(1L)
        val targetMs = (fraction.coerceIn(0f, 1f) * dur).toLong()
        _playbackPosition.value = PlaybackPosition(targetMs, dur)
        if (_uiState.value.nectarLink.activePeer != null) {
            nectarLinkManager.sendRemoteCommand("seek", targetMs)
            return
        }
        if (_uiState.value.currentTrack?.contentUri != null || activeAppleQueueEntries.isNotEmpty()) {
            controller?.takeIf { it.isCommandAvailable(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM) }?.seekTo(targetMs)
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
                    appleSearchPlaylists = emptyList(),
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
            val applePlaylists = runCatching {
                AppleMusicMatcher.searchEditorialPlaylists(trimmed)
            }.getOrDefault(emptyList())
            _uiState.update {
                it.copy(
                    ytSearchResults = bundle.first,
                    ytSearchArtists = bundle.second,
                    ytSearchAlbums = bundle.third,
                    appleSearchPlaylists = applePlaylists,
                    isSearchingYt = false,
                )
            }
            enrichAppleArtInBackground(bundle.first.take(12))
            enrichCollectionsAppleArtInBackground((bundle.third + bundle.second).take(10))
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
            showToast("Signed in to YouTube Music")
        }
    }

    fun signOutYouTube() {
        viewModelScope.launch {
            runCatching {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
            }
            prefsRepo.setYtCookie("")
            showToast("Signed out of YouTube Music")
        }
    }

    fun nectarSelectPeer(peer: NectarPeer) {
        val state = _uiState.value
        nectarLinkManager.handoffToPeer(
            peer = peer,
            currentTrack = state.currentTrack,
            positionMs = _playbackPosition.value.positionMs,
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

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    private var toastJob: kotlinx.coroutines.Job? = null

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            kotlinx.coroutines.delay(2200L)
            _uiState.update { if (it.toastMessage == message) it.copy(toastMessage = null) else it }
        }
    }

    fun setBreathingBackdropEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBreathingBackdropEnabled(enabled) }
    }

    fun setVocalReduction(amount: Float) {
        com.cadence.music.audio.dsp.CadenceDspStore.update(
            com.cadence.music.audio.dsp.CadenceDspStore.current().copy(
                vocalReductionAmount = amount.coerceIn(0f, 1f),
            ),
        )
    }

    fun setAppleMusicToken(token: String) {
        viewModelScope.launch {
            val cleaned = token.trim()
            prefsRepo.setAppleMusicToken(cleaned)
            if (cleaned.isBlank()) {
                _uiState.update { state ->
                    state.copy(
                        ytAlbums = state.ytAlbums.filterNot { it.browseId.startsWith("APPLE_LIB_PL:") || it.browseId.startsWith("APPLE_LIB_ALB:") },
                        toastMessage = "Apple Music disconnected",
                    )
                }
                delay(2200L)
                _uiState.update { if (it.toastMessage == "Apple Music disconnected") it.copy(toastMessage = null) else it }
            } else {
                syncAppleMusicLibrary(cleaned)
            }
        }
    }

    private fun syncAppleMusicLibrary(token: String) {
        if (token.isBlank()) return
        viewModelScope.launch {
            val playlists = AppleMusicMatcher.fetchLibraryPlaylists(token)
            if (playlists.isNotEmpty()) {
                _uiState.update { state ->
                    val merged = (playlists + state.ytAlbums.filterNot { it.browseId.startsWith("APPLE_LIB_PL:") || it.browseId.startsWith("APPLE_LIB_ALB:") })
                        .distinctBy { it.browseId }
                    state.copy(
                        ytAlbums = merged,
                        toastMessage = "Synced ${playlists.size} Apple Music library items",
                    )
                }
            } else {
                _uiState.update { it.copy(toastMessage = AppleMusicMatcher.lastAppleLibraryError ?: "No Apple Music playlists or albums found") }
            }
            delay(2600L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch { prefsRepo.setCrossfadeSeconds(seconds) }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setGaplessPlayback(enabled) }
    }

    fun setAutoplayInfinity(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoplayInfinity(enabled) }
    }

    fun setCleanStudioGuard(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setCleanStudioGuard(enabled) }
    }

    fun setSmartCacheCapGb(gb: Int) {
        CadencePlaybackBridge.smartCacheCapGb = gb
        viewModelScope.launch { prefsRepo.setSmartCacheCapGb(gb) }
    }

    fun setSleepTimer(mode: String) {
        sleepTimerJob?.cancel()
        CadencePlaybackBridge.onSetSleepFadeMultiplier?.invoke(1.0f)
        when {
            mode.equals("Off", ignoreCase = true) ->
                _uiState.update { it.copy(sleepTimerMode = "Off", sleepTimerRemainingMs = 0L) }
            mode.equals("End of track", ignoreCase = true) ->
                _uiState.update { it.copy(sleepTimerMode = "End of track", sleepTimerRemainingMs = 0L) }
            mode.equals("End of album", ignoreCase = true) ->
                _uiState.update { it.copy(sleepTimerMode = "End of album", sleepTimerRemainingMs = 0L) }
            else -> {
                val mins = Regex("\\d+").find(mode)?.value?.toIntOrNull()?.coerceAtLeast(1) ?: 15
                val totalMs = mins * 60_000L
                _uiState.update { it.copy(sleepTimerMode = mode, sleepTimerRemainingMs = totalMs) }
                sleepTimerJob = viewModelScope.launch {
                    var left = totalMs
                    val fadeWindowMs = 30_000L
                    try {
                        while (left > 0L) {
                            delay(1_000L)
                            left = (left - 1_000L).coerceAtLeast(0L)
                            _uiState.update { it.copy(sleepTimerRemainingMs = left) }
                            if (CadencePlaybackBridge.sleepTimerFadeOut &&
                                !CadencePlaybackBridge.isBitPerfectUsbActive &&
                                left <= fadeWindowMs
                            ) {
                                val frac = (left.toFloat() / fadeWindowMs.toFloat()).coerceIn(0f, 1f)
                                CadencePlaybackBridge.onSetSleepFadeMultiplier?.invoke(frac)
                            }
                        }
                        controller?.pause()
                        runCatching { appleMusicDirectManager?.pause() }
                        if (_uiState.value.nectarLink.activePeer != null) {
                            runCatching { nectarLinkManager.sendRemoteCommand("pause") }
                        }
                        _uiState.update { it.copy(isPlaying = false, sleepTimerMode = "Off", sleepTimerRemainingMs = 0L) }
                    } finally {
                        CadencePlaybackBridge.onSetSleepFadeMultiplier?.invoke(1.0f)
                    }
                }
            }
        }
    }

    fun setPlaybackSpeedPitch(speed: Float, pitch: Float) {
        val s = speed.coerceIn(0.5f, 2.0f)
        val p = pitch.coerceIn(0.75f, 1.35f)
        controller?.setPlaybackParameters(PlaybackParameters(s, p))
        _uiState.update { it.copy(playbackSpeed = s, playbackPitch = p) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (fromIndex == toIndex) return
        _uiState.update { st ->
            val cur = st.currentTrack
            if (cur?.ytVideoId != null && st.ytQueue.isNotEmpty()) {
                val curIdx = st.ytQueue.indexOfFirst { it.ytVideoId == cur.ytVideoId }
                val baseOffset = if (curIdx >= 0) curIdx + 1 else 0
                val list = st.ytQueue.toMutableList()
                val realFrom = baseOffset + fromIndex
                val realTo = baseOffset + toIndex
                if (realFrom in list.indices && realTo in list.indices) {
                    val moved = list.removeAt(realFrom)
                    list.add(realTo, moved)
                    return@update st.copy(ytQueue = list)
                }
            } else if (cur != null && st.tracks.isNotEmpty()) {
                val curIdx = st.tracks.indexOfFirst { it.id == cur.id }
                val baseOffset = if (curIdx >= 0) curIdx + 1 else 0
                val list = st.tracks.toMutableList()
                val realFrom = baseOffset + fromIndex
                val realTo = baseOffset + toIndex
                if (realFrom in list.indices && realTo in list.indices) {
                    val moved = list.removeAt(realFrom)
                    list.add(realTo, moved)
                    runCatching { controller?.moveMediaItem(realFrom, realTo) }
                    return@update st.copy(tracks = list)
                }
            }
            st
        }
    }

    fun removeFromQueue(track: Track) {
        _uiState.update { st ->
            if (track.ytVideoId != null && st.ytQueue.any { it.ytVideoId == track.ytVideoId }) {
                st.copy(ytQueue = st.ytQueue.filterNot { it.id == track.id && it.ytVideoId == track.ytVideoId })
            } else {
                val removeIdx = st.tracks.indexOfFirst { it.id == track.id }
                if (removeIdx >= 0) {
                    runCatching { controller?.removeMediaItem(removeIdx) }
                    st.copy(tracks = st.tracks.filterNot { it.id == track.id })
                } else {
                    st
                }
            }
        }
    }

    fun playNextInQueue(track: Track) {
        val playNext = _uiState.value.preferences.playNextOnSwipe
        showToast(if (playNext) "Playing Next · ${track.title}" else "Added to Queue · ${track.title}")
        _uiState.update { st ->
            val list = st.ytQueue.filterNot { it.id == track.id && it.ytVideoId == track.ytVideoId }.toMutableList()
            if (playNext) {
                val cur = st.currentTrack
                val insertAt = if (cur != null) {
                    val idx = list.indexOfFirst { it.id == cur.id && it.ytVideoId == cur.ytVideoId }
                    if (idx >= 0) idx + 1 else 0
                } else 0
                list.add(insertAt.coerceIn(0, list.size), track)
            } else {
                list.add(track)
            }
            st.copy(ytQueue = list)
        }
        showToast(if (playNext) "Playing next · ${track.title}" else "Added to queue · ${track.title}")
    }

    fun togglePinCollection(collection: YtCollection) {
        val updated = CadenceExtrasStore.togglePin(getApplication(), collection)
        _uiState.update { it.copy(pinnedCollections = updated) }
    }

    fun startMoodStation(mood: String) {
        val query = when (mood) {
            "Focus" -> "ambient instrumental focus music"
            "Late Night" -> "late night chill r&b lo-fi"
            "Workout" -> "high energy workout hits"
            "Acoustic" -> "acoustic unplugged sessions"
            else -> "$mood music mix"
        }
        viewModelScope.launch {
            val raw = runCatching { InnerTube.searchSongs(query) }.getOrDefault(emptyList()).map { it.toCadenceTrack() }
            val clean = CleanStudioGuard.filterIfEnabled(raw, _uiState.value.preferences.cleanStudioGuard)
            if (clean.isNotEmpty()) {
                _uiState.update { it.copy(ytQueue = clean) }
                playTrack(clean.first())
                enrichAppleArtInBackground(clean.take(20))
            } else {
                showToast("No tracks found for $mood")
            }
        }
    }

    fun startSongRadio(track: Track) {
        viewModelScope.launch {
            val q = "${AppleMusicMatcher.canonicalTitle(track.title)} ${track.artist} similar songs"
            val raw = runCatching { InnerTube.searchSongs(q) }.getOrDefault(emptyList()).map { it.toCadenceTrack() }
            val clean = CleanStudioGuard.filterIfEnabled(raw, _uiState.value.preferences.cleanStudioGuard)
            val queue = (listOf(track) + clean.filterNot { it.ytVideoId == track.ytVideoId }).distinctBy { it.ytVideoId ?: it.id }
            _uiState.update { it.copy(ytQueue = queue) }
            playTrack(track)
            enrichAppleArtInBackground(queue.take(20))
        }
    }

    fun importPlaylistFromUrl(rawUrl: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(importStatusMessage = "Parsing playlist link…") }
            val parsed = PlaylistImporter.parseUrl(rawUrl)
            if (parsed == null) {
                _uiState.update { it.copy(importStatusMessage = "Couldn't open that link. Check the URL and try again.") }
                return@launch
            }
            if (!parsed.ytBrowseId.isNullOrBlank()) {
                _uiState.update { it.copy(importStatusMessage = "Opened ${parsed.playlistName}") }
                openYtCollection(parsed.ytBrowseId)
                return@launch
            }
            if (parsed.trackQueries.isEmpty()) {
                _uiState.update { it.copy(importStatusMessage = "No public tracks found on that page") }
                return@launch
            }
            _uiState.update { it.copy(importStatusMessage = "Matching ${parsed.trackQueries.size} tracks…") }
            val matched = mutableListOf<Track>()
            for (q in parsed.trackQueries.take(20)) {
                val found = runCatching { InnerTube.searchSongs(q).firstOrNull()?.toCadenceTrack() }.getOrNull()
                if (found != null) matched.add(found)
            }
            if (matched.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        ytQueue = matched,
                        importStatusMessage = "Imported ${matched.size} tracks from ${parsed.playlistName}",
                    )
                }
                playTrack(matched.first())
                enrichAppleArtInBackground(matched)
            } else {
                _uiState.update { it.copy(importStatusMessage = "Could not match tracks from ${parsed.playlistName}") }
            }
        }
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
        _playbackPosition.value = PlaybackPosition(12_500L, 215_000L)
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
                _playbackPosition.value = _playbackPosition.value.copy(positionMs = handoff.positionMs)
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
    private fun peekNextTrack(state: PlayerUiState): Track? {
        val cur = state.currentTrack ?: return null
        if (cur.isAppleMusicTrack) return null
        val list = if (cur.ytVideoId != null && state.ytQueue.isNotEmpty()) state.ytQueue else state.tracks
        if (list.size <= 1) return null
        if (state.repeatMode == RepeatMode.ONE) return cur
        if (state.isShuffleEnabled) return list.filter { it.id != cur.id }.randomOrNull()
        val curIdx = list.indexOfFirst { it.id == cur.id }
        return list[(curIdx + 1).mod(list.size)]
    }

    fun setJioSaavnUpgrade(enabled: Boolean) {
        CadencePlaybackBridge.jioSaavnEnabled = enabled
        viewModelScope.launch { prefsRepo.setJioSaavnUpgrade(enabled) }
    }

    fun setTidalLosslessEnabled(enabled: Boolean) {
        CadencePlaybackBridge.tidalLosslessEnabled = enabled
        viewModelScope.launch { prefsRepo.setTidalLosslessEnabled(enabled) }
    }

    fun setQobuzLosslessEnabled(enabled: Boolean) {
        CadencePlaybackBridge.qobuzLosslessEnabled = enabled
        viewModelScope.launch { prefsRepo.setQobuzLosslessEnabled(enabled) }
    }

    fun setSkipSilence(enabled: Boolean) {
        CadencePlaybackBridge.skipSilenceEnabled = enabled
        CadencePlaybackBridge.onApplySkipSilence?.invoke(enabled)
        viewModelScope.launch { prefsRepo.setSkipSilence(enabled) }
    }

    fun setWifiAudioQuality(quality: String) {
        CadencePlaybackBridge.wifiAudioQuality = quality
        viewModelScope.launch { prefsRepo.setWifiAudioQuality(quality) }
    }

    fun setCellularAudioQuality(quality: String) {
        CadencePlaybackBridge.cellularAudioQuality = quality
        viewModelScope.launch { prefsRepo.setCellularAudioQuality(quality) }
    }

    fun setSeamlessQualityUpgrade(enabled: Boolean) {
        CadencePlaybackBridge.seamlessQualityUpgrade = enabled
        viewModelScope.launch { prefsRepo.setSeamlessQualityUpgrade(enabled) }
    }

    fun setReplayGainMode(mode: String) {
        CadencePlaybackBridge.replayGainMode = mode
        CadencePlaybackBridge.onApplyNormalization?.invoke()
        viewModelScope.launch { prefsRepo.setReplayGainMode(mode) }
    }

    fun setDisableNormalizationOnSpeaker(enabled: Boolean) {
        CadencePlaybackBridge.disableNormalizationOnSpeaker = enabled
        CadencePlaybackBridge.onApplyNormalization?.invoke()
        viewModelScope.launch { prefsRepo.setDisableNormalizationOnSpeaker(enabled) }
    }

    fun setFadeOnPlayPause(enabled: Boolean) {
        CadencePlaybackBridge.fadeOnPlayPause = enabled
        viewModelScope.launch { prefsRepo.setFadeOnPlayPause(enabled) }
    }

    fun setSleepTimerFadeOut(enabled: Boolean) {
        CadencePlaybackBridge.sleepTimerFadeOut = enabled
        viewModelScope.launch { prefsRepo.setSleepTimerFadeOut(enabled) }
    }

    fun setStopOnTaskRemoved(enabled: Boolean) {
        CadencePlaybackBridge.stopOnTaskRemoved = enabled
        viewModelScope.launch { prefsRepo.setStopOnTaskRemoved(enabled) }
    }

    fun setDontRepeatSessionSongs(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setDontRepeatSessionSongs(enabled) }
    }

    fun setPlayResetsShuffle(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setPlayResetsShuffle(enabled) }
    }

    fun setShowQueueHistory(enabled: Boolean) {
        CadencePlaybackBridge.showQueueHistory = enabled
        viewModelScope.launch { prefsRepo.setShowQueueHistory(enabled) }
    }

    fun setPlayNextOnSwipe(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setPlayNextOnSwipe(enabled) }
    }

    fun setHideStatusBarInPlayer(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setHideStatusBarInPlayer(enabled) }
    }

    fun setLyricsStyle(style: String) {
        CadencePlaybackBridge.lyricsStyle = style
        viewModelScope.launch { prefsRepo.setLyricsStyle(style) }
    }

    fun setFilterNonMusicAudio(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setFilterNonMusicAudio(enabled)
            if (_uiState.value.hasAudioPermission) refreshLocalLibrary()
        }
    }

    fun setMinLocalDurationSec(sec: Int) {
        viewModelScope.launch {
            prefsRepo.setMinLocalDurationSec(sec)
            if (_uiState.value.hasAudioPermission) refreshLocalLibrary()
        }
    }

    fun setSkipNomediaFolders(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.setSkipNomediaFolders(enabled)
            if (_uiState.value.hasAudioPermission) refreshLocalLibrary()
        }
    }

    fun setHideVideosFromHome(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setHideVideosFromHome(enabled) }
    }

    fun setContinueToNextAlbum(enabled: Boolean) {
        CadencePlaybackBridge.continueToNextAlbum = enabled
        viewModelScope.launch { prefsRepo.setContinueToNextAlbum(enabled) }
    }

    fun setHideSongStatus(enabled: Boolean) {
        CadencePlaybackBridge.hideSongStatus = enabled
        viewModelScope.launch { prefsRepo.setHideSongStatus(enabled) }
    }

    fun setPreferMusicOnlyVersion(enabled: Boolean) {
        CadencePlaybackBridge.preferMusicOnlyVersion = enabled
        viewModelScope.launch { prefsRepo.setPreferMusicOnlyVersion(enabled) }
    }

    fun setSquareVideoThumbnails(enabled: Boolean) {
        CadencePlaybackBridge.squareVideoThumbnails = enabled
        viewModelScope.launch { prefsRepo.setSquareVideoThumbnails(enabled) }
    }

    fun setSpotifyCookie(cookie: String) {
        com.cadence.music.catalog.SpotifySyncManager.updateCookie(cookie)
        viewModelScope.launch {
            prefsRepo.setSpotifySpdcCookie(cookie)
            if (cookie.isNotBlank()) {
                com.cadence.music.catalog.SpotifySyncManager.syncPlaylists()
            }
        }
    }

    fun openSpotifyPlaylist(playlist: com.cadence.music.catalog.SpotifySyncedPlaylist) {
        viewModelScope.launch {
            _uiState.update { it.copy(importStatusMessage = "Loading ${playlist.name} from Spotify…") }
            val spTracks = runCatching {
                com.cadence.music.catalog.SpotifySyncManager.fetchPlaylistTracks(playlist.id)
            }.getOrElse { err ->
                _uiState.update { it.copy(importStatusMessage = "Spotify: ${err.message ?: "Failed to load playlist"}") }
                return@launch
            }
            if (spTracks.isEmpty()) {
                _uiState.update { it.copy(importStatusMessage = "${playlist.name} has no playable tracks") }
                return@launch
            }
            val matched = withContext(Dispatchers.IO) {
                spTracks.take(40).mapNotNull { st ->
                    val q = "${st.title} ${st.artist}".trim()
                    runCatching { InnerTube.searchSongs(q).firstOrNull()?.toCadenceTrack() }.getOrNull()
                        ?.let { t -> if (t.artUri.isNullOrBlank() && !st.imageUrl.isNullOrBlank()) t.copy(artUri = st.imageUrl) else t }
                }
            }
            if (matched.isNotEmpty()) {
                _uiState.update {
                    it.copy(
                        ytQueue = matched,
                        importStatusMessage = "Queued ${matched.size} tracks from ${playlist.name}",
                    )
                }
                playTrack(matched.first())
            } else {
                _uiState.update { it.copy(importStatusMessage = "Could not match tracks from ${playlist.name}") }
            }
        }
    }

    fun setDacHardwareVolumeDb(db: Float) {
        viewModelScope.launch(Dispatchers.IO) {
            usbAudioController.setDacHardwareVolumeDb(db)
        }
    }

    fun playRecognizedSong(title: String, artist: String) {
        viewModelScope.launch {
            val query = "$title $artist".trim()
            val results = runCatching { withContext(Dispatchers.IO) { InnerTube.searchSongs(query) } }.getOrDefault(emptyList())
            val first = results.firstOrNull()?.toCadenceTrack()
            if (first != null) {
                playTrack(first)
            } else {
                showToast("Found: $title — $artist")
            }
        }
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
        artUri = AppleMusicMatcher.cachedArtworkUrl(title, artists.ifBlank { "YouTube Music" }, id)
            ?: thumbnailUrl?.let { hiResThumbnail(it, 544) },
        motionPosterUrl = AppleMusicMatcher.cachedMotionPosterUrl(title, artists.ifBlank { "YouTube Music" }, id),
        paletteKey = "cobalt",
        codecLabel = "YT Music",
        isLossless = false,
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
