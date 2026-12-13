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
import androidx.media3.common.PlaybackParameters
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
import com.cadence.music.model.RecentSearchEntry
import com.cadence.music.model.RepeatMode
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.model.YtCollectionDetail
import com.cadence.music.model.HomeMoodChip
import com.cadence.music.model.ShelfStyle
import com.cadence.music.model.YtShelf
import com.cadence.music.nectar.IncomingHandoff
import com.cadence.music.nectar.NectarLinkManager
import com.cadence.music.nectar.NectarPeer
import com.cadence.music.nectar.RemotePlaybackState
import com.enes.innertube.InnerTube
import com.enes.innertube.hiResThumbnail
import com.enes.innertube.models.CollectionItem
import com.enes.innertube.models.SongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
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
    private var searchJob: Job? = null
    private var lyricsJob: Job? = null
    private var radioJob: Job? = null
    private var appleMatchJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var crossfadeTriggeredTrackKey: String? = null
    private var lastSeekTimestampMs: Long = 0L
    private var lastSeekTargetMs: Long = 0L
    private var localTracks: List<Track> = emptyList()
    private var lastAppliedCookie: String? = null
    private var dspRestored = false
    private var homeContinuationToken: String? = null
    private var activeHomeChipParams: String? = null
    private var homeLoadJob: Job? = null
    private var loadMoreHomeJob: Job? = null

    private val usbAudioController = UsbAudioController(application.applicationContext)

    private val nectarLinkManager = NectarLinkManager(
        context = application.applicationContext,
        scope = viewModelScope,
        onIncomingHandoff = ::handleIncomingNectarHandoff,
        onIncomingCommand = ::handleIncomingNectarCommand,
        getLocalPlaybackState = ::snapshotLocalPlaybackState,
        onRemoteStateSync = ::applyRemoteNectarState,
    )

    init {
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
            _uiState.update { st ->
                val combined = if (st.tracks.isEmpty()) downloaded else (st.tracks + downloaded).distinctBy { t -> t.ytVideoId ?: t.id }
                val cur = st.currentTrack ?: downloaded.firstOrNull()
                st.copy(
                    tracks = combined,
                    albums = if (st.tracks.isEmpty()) buildAlbums(combined) else st.albums,
                    currentTrack = cur,
                    durationMs = if (st.durationMs > 0L) st.durationMs else (cur?.durationMs ?: 0L),
                    downloadedTracks = downloaded,
                    pinnedCollections = pins,
                    listeningStats = stats,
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

        CadenceDownloadManager.onLibraryChanged = {
            viewModelScope.launch {
                val refreshed = withContext(Dispatchers.IO) {
                    CadenceDownloadManager.loadDownloadedTracks(appCtx)
                }
                _uiState.update { it.copy(downloadedTracks = refreshed) }
            }
        }
        viewModelScope.launch {
            CadenceDownloadManager.queueFlow.collect { queue ->
                _uiState.update { it.copy(downloadQueue = queue) }
            }
        }

        observePreferences()
        connectMediaController()
        startProgressTicker()
        // Deferred: NectarLink NSD starts on demand when user opens NectarLink (avoids Android 17 NsdPickerActivity on cold start)
        usbAudioController.start(enabled = true)
        viewModelScope.launch {
            nectarLinkManager.state.collect { nlState ->
                _uiState.update { it.copy(nectarLink = nlState) }
                CadencePlaybackBridge.publishCastPeers(nlState.peers)
                val pos = _playbackPosition.value
                CadencePlaybackBridge.publishRemoteCastState(
                    RemoteCastBridgeState(
                        active = nlState.activePeer != null,
                        peerId = nlState.activePeer?.deviceId,
                        peerName = nlState.activePeer?.displayName,
                        isPlaying = _uiState.value.isPlaying,
                        positionMs = pos.positionMs,
                        durationMs = pos.durationMs.coerceAtLeast(_uiState.value.durationMs),
                        volume = nlState.remoteVolume,
                    ),
                )
            }
        }
        viewModelScope.launch {
            usbAudioController.state.collect { usbState ->
                CadenceDspStore.setUsbBitPerfectActive(usbState.isBitPerfectActive)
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
        CadencePlaybackBridge.onRemoteSetPlaying = { playing ->
            if (_uiState.value.nectarLink.activePeer != null) {
                _uiState.update { it.copy(isPlaying = playing) }
                nectarLinkManager.sendRemoteCommand(if (playing) "play" else "pause")
                publishRemoteCastBridgeSnapshot()
            }
        }
        CadencePlaybackBridge.onRemoteSeekMs = { targetMs ->
            val dur = _playbackPosition.value.durationMs.coerceAtLeast(_uiState.value.durationMs).coerceAtLeast(1L)
            seekTo((targetMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f))
        }
        CadencePlaybackBridge.onRemoteSetVolume = { vol ->
            nectarLinkManager.sendRemoteVolume(vol)
            publishRemoteCastBridgeSnapshot(volumeOverride = vol)
        }
        CadencePlaybackBridge.onSelectCastPeerById = { peerId ->
            _uiState.value.nectarLink.peers.firstOrNull { it.deviceId == peerId }?.let(::nectarSelectPeer)
        }
        CadencePlaybackBridge.onReleaseCastPeer = { nectarReturnToPhone() }
        CadencePlaybackBridge.onNectarPairUri = { uri -> nectarLinkManager.pairFromUri(uri) }
        CadencePlaybackBridge.onNectarPairPeer = { peer -> nectarLinkManager.pairPeer(peer) }
        CadencePlaybackBridge.onNectarUnpairDevice = { id -> nectarLinkManager.unpairDevice(id) }
        CadencePlaybackBridge.onNectarSetMobileDataEnabled = { enabled -> nectarLinkManager.setMobileDataEnabled(enabled) }
        viewModelScope.launch {
            var lastWidgetKey: Triple<String?, String?, Boolean>? = null
            _uiState.collect { st ->
                val cur = st.currentTrack
                val pos = _playbackPosition.value
                CadencePlaybackBridge.librarySnapshot = st.tracks
                CadencePlaybackBridge.favoritesSnapshot = st.tracks.filter { it.id in st.favoriteIds }
                CadencePlaybackBridge.downloadsSnapshot = st.downloadedTracks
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

    fun refreshYouTubeHome() {
        loadYouTubeMusicHome(chipParams = activeHomeChipParams, chipTitle = _uiState.value.selectedHomeChip)
    }

    fun selectHomeChip(chip: HomeMoodChip?) {
        val current = _uiState.value.selectedHomeChip
        val nextChip = if (chip == null || chip.title == current) null else chip
        activeHomeChipParams = nextChip?.params
        _uiState.update { it.copy(selectedHomeChip = nextChip?.title) }
        loadYouTubeMusicHome(chipParams = nextChip?.params, chipTitle = nextChip?.title)
    }

    private fun inferShelfStyle(title: String, tracks: List<Track>, collections: List<YtCollection>): ShelfStyle {
        val lower = title.lowercase()
        return when {
            lower.contains("live") || lower.contains("session") || lower.contains("performance") || lower.contains("concert") ||
                lower.contains("music video") ->
                ShelfStyle.LIVE_WIDE
            lower.contains("listen again") ->
                ShelfStyle.LISTEN_AGAIN_GRID
            (lower.contains("quick pick") || lower.contains("trending song") || lower.contains("songs for you") || lower.contains("start radio")) && tracks.size >= 4 && collections.isEmpty() ->
                ShelfStyle.QUICK_PICKS_ROWS
            lower.contains("top pick") || lower.contains("made for you") || lower.contains("mixed for you") ->
                ShelfStyle.TOP_PICKS_HERO
            else -> ShelfStyle.STANDARD
        }
    }

    private fun mapFeedShelf(shelf: com.enes.innertube.models.FeedShelf): YtShelf? {
        val songs = shelf.items.filterIsInstance<SongItem>()
            .distinctBy { it.id }
            .take(20)
            .map { it.toCadenceTrack() }
        val cols = shelf.items.filterIsInstance<CollectionItem>()
            .distinctBy { it.browseId }
            .take(16)
            .map { it.toYtCollection() }
        if (songs.isEmpty() && cols.isEmpty()) return null
        val title = shelf.title.ifBlank { "Recommended" }
        return YtShelf(
            title = title,
            tracks = songs,
            collections = cols,
            style = inferShelfStyle(title, songs, cols),
        )
    }

    private fun loadYouTubeMusicHome(chipParams: String? = null, chipTitle: String? = null) {
        homeLoadJob?.cancel()
        loadMoreHomeJob?.cancel()
        homeLoadJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingYtHome = true, isLoadingMoreHome = false) }
            val result = withContext(Dispatchers.IO) {
                if (chipParams != null) {
                    val feed = runCatching { InnerTube.homeFeed(chipParams, maxPages = 4) }
                        .getOrDefault(com.enes.innertube.models.HomeFeed(emptyList(), emptyList(), null))
                    val mapped = feed.shelves
                        .filter { it.items.isNotEmpty() }
                        .distinctBy { it.title.lowercase() }
                        .mapNotNull(::mapFeedShelf)
                    val songsFlat = mapped.flatMap { it.tracks }.distinctBy { it.ytVideoId ?: it.id }
                    val colsFlat = mapped.flatMap { it.collections }.distinctBy { it.browseId }
                    val chips = feed.chips.map { HomeMoodChip(it.title, it.params) }
                    HomeLoadBundle(
                        shelves = mapped,
                        allSongs = songsFlat,
                        allCollections = colsFlat,
                        chips = chips,
                        continuation = feed.continuation,
                    )
                } else {
                    var homeFeed = com.enes.innertube.models.HomeFeed(emptyList(), emptyList(), null)
                    var exploreShelves: List<com.enes.innertube.models.FeedShelf> = emptyList()
                    var chartShelves: List<com.enes.innertube.models.FeedShelf> = emptyList()
                    var appleCharts: Pair<List<YtCollection>, List<YtCollection>> = emptyList<YtCollection>() to emptyList()
                    var historySongs: List<Track> = emptyList()
                    var likedPlaylists: List<YtCollection> = emptyList()
                    var likedAlbums: List<YtCollection> = emptyList()

                    coroutineScope {
                        val hDef = async {
                            runCatching { InnerTube.homeFeed(null, maxPages = 4) }
                                .getOrDefault(com.enes.innertube.models.HomeFeed(emptyList(), emptyList(), null))
                        }
                        val eDef = async { runCatching { InnerTube.explore() }.getOrDefault(emptyList()) }
                        val cDef = async { runCatching { InnerTube.charts() }.getOrDefault(emptyList()) }
                        val aDef = async { runCatching { AppleMusicMatcher.fetchCuratedHomeCharts() }.getOrDefault(emptyList<YtCollection>() to emptyList()) }
                        val histDef = async {
                            if (InnerTube.isLoggedIn) runCatching { InnerTube.history().take(20).map { it.toCadenceTrack() } }.getOrDefault(emptyList())
                            else emptyList()
                        }
                        val lpDef = async {
                            if (InnerTube.isLoggedIn) runCatching { InnerTube.library("FEmusic_liked_playlists").map { it.toYtCollection() } }.getOrDefault(emptyList())
                            else emptyList()
                        }
                        val laDef = async {
                            if (InnerTube.isLoggedIn) runCatching { InnerTube.library("FEmusic_liked_albums").map { it.toYtCollection() } }.getOrDefault(emptyList())
                            else emptyList()
                        }
                        homeFeed = hDef.await()
                        exploreShelves = eDef.await()
                        chartShelves = cDef.await()
                        appleCharts = aDef.await()
                        historySongs = histDef.await()
                        likedPlaylists = lpDef.await()
                        likedAlbums = laDef.await()
                    }

                    val merged = (homeFeed.shelves + exploreShelves + chartShelves)
                        .filter { it.items.isNotEmpty() }
                        .distinctBy { it.title.lowercase() }

                    val baseShelves = merged.mapNotNull(::mapFeedShelf)
                    val (appleTopAlbums, appleCuratedPlaylists) = appleCharts

                    // History-seeded artist discovery shelves ("Because you listened to..." & "New Releases for You")
                    val seedArtists = (historySongs + baseShelves.flatMap { it.tracks })
                        .map { it.artist.substringBefore(",").substringBefore("·").substringBefore("&").trim() }
                        .filter { it.length >= 2 && !it.equals("Unknown Artist", ignoreCase = true) }
                        .distinctBy { it.lowercase() }
                        .take(2)

                    val seededShelves = mutableListOf<YtShelf>()
                    val newReleasePool = mutableListOf<YtCollection>()
                    if (seedArtists.isNotEmpty()) {
                        coroutineScope {
                            val jobs = seedArtists.map { artist ->
                                async {
                                    val albums = runCatching { AppleMusicMatcher.searchCatalogAlbums(artist).take(8) }.getOrDefault(emptyList())
                                    val playlists = runCatching { AppleMusicMatcher.searchEditorialPlaylists(artist).take(4) }.getOrDefault(emptyList())
                                    Triple(artist, albums, playlists)
                                }
                            }
                            jobs.awaitAll().forEach { (artist, albums, playlists) ->
                                val combined = (albums + playlists).distinctBy { it.browseId }
                                if (combined.size >= 2) {
                                    seededShelves += YtShelf(
                                        title = "Because you listened to $artist",
                                        collections = combined,
                                        style = ShelfStyle.STANDARD,
                                    )
                                }
                                newReleasePool += albums.take(4)
                            }
                        }
                    }

                    // Build Apple Music–style Top Picks hero shelf from highest-priority personalized collections
                    val heroCollections = buildList {
                        addAll(
                            baseShelves
                                .filter { it.style == ShelfStyle.TOP_PICKS_HERO || it.title.contains("mix", ignoreCase = true) || it.title.contains("pick", ignoreCase = true) }
                                .flatMap { it.collections }
                        )
                        addAll(appleCuratedPlaylists.take(6))
                        addAll(likedAlbums.take(4))
                        addAll(baseShelves.flatMap { it.collections }.take(6))
                    }.distinctBy { it.browseId }.take(10)

                    val heroBrowseIds = if (heroCollections.size >= 3) heroCollections.map { it.browseId }.toSet() else emptySet()
                    val liveShelves = baseShelves.filter { it.style == ShelfStyle.LIVE_WIDE }
                    val nonLiveShelves = baseShelves
                        .filterNot { it.style == ShelfStyle.LIVE_WIDE }
                        .mapNotNull { shelf ->
                            if (heroBrowseIds.isNotEmpty() && shelf.style == ShelfStyle.TOP_PICKS_HERO) {
                                val remaining = shelf.collections.filterNot { it.browseId in heroBrowseIds }
                                if (remaining.isEmpty()) null else shelf.copy(collections = remaining)
                            } else {
                                shelf
                            }
                        }

                    val newReleasesCombined = (newReleasePool + appleTopAlbums)
                        .distinctBy { it.browseId }
                        .take(14)

                    val mappedShelves = buildList {
                        if (heroCollections.size >= 3) {
                            add(YtShelf(title = "Top Picks for You", collections = heroCollections, style = ShelfStyle.TOP_PICKS_HERO))
                        }
                        if (historySongs.isNotEmpty()) {
                            add(YtShelf(title = "Listen Again", tracks = historySongs, style = ShelfStyle.LISTEN_AGAIN_GRID))
                        }
                        addAll(nonLiveShelves.take(4))
                        addAll(seededShelves)
                        if (newReleasesCombined.isNotEmpty()) {
                            add(YtShelf(title = "New Releases for You", collections = newReleasesCombined, style = ShelfStyle.STANDARD))
                        }
                        if (likedPlaylists.isNotEmpty()) {
                            add(YtShelf(title = "Your Playlists", collections = likedPlaylists, style = ShelfStyle.STANDARD))
                        }
                        if (likedAlbums.isNotEmpty()) {
                            add(YtShelf(title = "Saved Albums", collections = likedAlbums, style = ShelfStyle.STANDARD))
                        }
                        if (appleCuratedPlaylists.isNotEmpty()) {
                            add(YtShelf(title = "Curated Playlists", collections = appleCuratedPlaylists, style = ShelfStyle.STANDARD))
                        }
                        if (liveShelves.isNotEmpty()) {
                            addAll(liveShelves)
                        }
                        addAll(nonLiveShelves.drop(4))
                    }.distinctBy { it.title.lowercase() }

                    val songsFlat = (historySongs + mappedShelves.flatMap { it.tracks }).distinctBy { it.ytVideoId ?: it.id }
                    val colsFlat = (likedAlbums + likedPlaylists + mappedShelves.flatMap { it.collections }).distinctBy { it.browseId }
                    val chips = homeFeed.chips.map { HomeMoodChip(it.title, it.params) }
                    HomeLoadBundle(
                        shelves = mappedShelves,
                        allSongs = songsFlat,
                        allCollections = colsFlat,
                        chips = chips,
                        continuation = homeFeed.continuation,
                    )
                }
            }

            homeContinuationToken = result.continuation
            _uiState.update { state ->
                val mergedLibrary = (localTracks + state.downloadedTracks + result.allSongs).distinctBy { it.ytVideoId ?: it.id }
                val nextCurrent = state.currentTrack ?: mergedLibrary.firstOrNull()
                val nextChips = if (result.chips.isNotEmpty()) result.chips else state.homeChips
                state.copy(
                    tracks = mergedLibrary,
                    albums = buildAlbums(mergedLibrary),
                    currentTrack = nextCurrent,
                    durationMs = nextCurrent?.durationMs ?: state.durationMs,
                    ytHomeTracks = CleanStudioGuard.filterIfEnabled(result.allSongs, state.preferences.cleanStudioGuard).take(36),
                    ytHomeShelves = result.shelves,
                    homeChips = nextChips,
                    selectedHomeChip = chipTitle,
                    canLoadMoreHome = result.continuation != null,
                    ytRecommendedTracks = if (chipParams == null) {
                        CleanStudioGuard.filterIfEnabled(result.allSongs, state.preferences.cleanStudioGuard).take(24)
                    } else state.ytRecommendedTracks,
                    ytAlbums = if (chipParams == null) result.allCollections else state.ytAlbums,
                    isLoadingYtHome = false,
                )
            }
            enrichAppleArtInBackground(result.allSongs.take(48))
            enrichCollectionsAppleArtInBackground(result.allCollections.take(36))
            if (chipParams == null) {
                val amToken = _uiState.value.preferences.appleMusicToken
                if (amToken.isNotBlank()) syncAppleMusicLibrary(amToken)
            }
        }
    }

    fun loadMoreHomeShelves() {
        val token = homeContinuationToken ?: return
        if (_uiState.value.isLoadingMoreHome || _uiState.value.isLoadingYtHome) return
        loadMoreHomeJob?.cancel()
        loadMoreHomeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoadingMoreHome = true) }
            val (moreRaw, nextToken) = withContext(Dispatchers.IO) {
                runCatching { InnerTube.homeContinuation(token) }
                    .getOrDefault(emptyList<com.enes.innertube.models.FeedShelf>() to null)
            }
            homeContinuationToken = nextToken
            val existingTitles = _uiState.value.ytHomeShelves.map { it.title.trim().lowercase() }.toSet()
            val mappedMore = moreRaw
                .filter { it.items.isNotEmpty() }
                .mapNotNull(::mapFeedShelf)
                .filterNot { it.title.trim().lowercase() in existingTitles }
                .distinctBy { it.title.trim().lowercase() }

            val newSongs = mappedMore.flatMap { it.tracks }
            val newCols = mappedMore.flatMap { it.collections }

            _uiState.update { state ->
                state.copy(
                    ytHomeShelves = state.ytHomeShelves + mappedMore,
                    isLoadingMoreHome = false,
                    canLoadMoreHome = nextToken != null,
                )
            }
            if (newSongs.isNotEmpty()) enrichAppleArtInBackground(newSongs.take(24))
            if (newCols.isNotEmpty()) enrichCollectionsAppleArtInBackground(newCols.take(24))
        }
    }

    private data class HomeLoadBundle(
        val shelves: List<YtShelf>,
        val allSongs: List<Track>,
        val allCollections: List<YtCollection>,
        val chips: List<HomeMoodChip>,
        val continuation: String?,
    )

    private fun enrichAppleArtInBackground(candidates: List<Track>) {
        val useApple = _uiState.value.preferences.appleMusicCrossMatch
        viewModelScope.launch(Dispatchers.IO) {
            val pending = candidates.filter { it.artUri.isNullOrBlank() || !it.artUri.contains("mzstatic.com") }
            if (pending.isEmpty()) return@launch
            pending.chunked(6).forEach { batch ->
                val resolved = coroutineScope {
                    batch.map { t ->
                        async {
                            val appleArt = if (useApple) {
                                AppleMusicMatcher.cachedArtworkUrl(t.title, t.artist, t.ytVideoId)
                                    ?: AppleMusicMatcher.resolveArtworkOnly(t)
                            } else null
                            val finalArt = appleArt ?: t.ytVideoId?.let { ytThumbFallbacks[it] }
                            t to finalArt
                        }
                    }.awaitAll()
                }.filter { it.second != null }
                if (resolved.isEmpty()) return@forEach
                val artByKey = resolved.associate { (t, art) -> (t.id to t.ytVideoId) to art!! }
                fun patch(item: Track): Track {
                    if (!item.artUri.isNullOrBlank() && item.artUri.contains("mzstatic.com")) return item
                    val resolvedArt = artByKey[item.id to item.ytVideoId] ?: return item
                    return item.copy(artUri = resolvedArt)
                }
                _uiState.update { state ->
                    state.copy(
                        tracks = state.tracks.map(::patch),
                        ytHomeTracks = state.ytHomeTracks.map(::patch),
                        ytRecommendedTracks = state.ytRecommendedTracks.map(::patch),
                        ytSearchResults = state.ytSearchResults.map(::patch),
                        ytHomeShelves = state.ytHomeShelves.map { sh -> sh.copy(tracks = sh.tracks.map(::patch)) },
                        currentTrack = state.currentTrack?.let(::patch),
                        activeYtCollection = state.activeYtCollection?.let { col ->
                            col.copy(tracks = col.tracks.map(::patch))
                        },
                    )
                }
            }
        }
    }

    private fun enrichCollectionsAppleArtInBackground(candidates: List<YtCollection>) {
        val appleEnabled = _uiState.value.preferences.appleMusicCrossMatch
        viewModelScope.launch {
            val pending = candidates.filter { it.artUri.isNullOrBlank() || !it.artUri.contains("mzstatic.com") }.distinctBy { it.browseId }
            for (batch in pending.chunked(6)) {
                val resolved = coroutineScope {
                    batch.map { c ->
                        async(Dispatchers.IO) {
                            val isArtist = c.type.equals("ARTIST", ignoreCase = true)
                            val appleArt = if (appleEnabled) {
                                AppleMusicMatcher.cachedCollectionArtworkUrl(c.title, c.subtitle, isArtist)
                                    ?: AppleMusicMatcher.resolveCollectionArtworkOnly(c.title, c.subtitle, isArtist)
                            } else null
                            c.browseId to (appleArt ?: ytCollectionThumbFallbacks[c.browseId])
                        }
                    }.awaitAll()
                }.filter { !it.second.isNullOrBlank() }.toMap()
                if (resolved.isEmpty()) continue
                fun patchCol(col: YtCollection): YtCollection {
                    val art = resolved[col.browseId] ?: return col
                    return if (col.artUri.isNullOrBlank()) col.copy(artUri = art) else col
                }
                _uiState.update { state ->
                    state.copy(
                        ytAlbums = state.ytAlbums.map(::patchCol),
                        ytSearchAlbums = state.ytSearchAlbums.map(::patchCol),
                        ytSearchArtists = state.ytSearchArtists.map(::patchCol),
                        ytHomeShelves = state.ytHomeShelves.map { sh -> sh.copy(collections = sh.collections.map(::patchCol)) },
                        activeYtCollection = state.activeYtCollection?.let { cur ->
                            cur.copy(albums = cur.albums.map(::patchCol))
                        },
                    )
                }
            }
        }
    }

    fun openYtCollection(browseId: String) {
        if (browseId.startsWith("APPLE_AL:")) {
            val albumId = browseId.removePrefix("APPLE_AL:")
            val cachedCard = (_uiState.value.ytAlbums + _uiState.value.ytSearchAlbums + _uiState.value.ytHomeShelves.flatMap { it.collections })
                .firstOrNull { it.browseId == browseId }
            viewModelScope.launch {
                _uiState.update {
                    it.copy(
                        isLoadingYtBrowse = true,
                        activeYtCollection = YtCollectionDetail(
                            browseId = browseId,
                            title = cachedCard?.title ?: "Loading…",
                            subtitle = cachedCard?.subtitle ?: "Apple Music",
                            meta = "Apple Music Album",
                            artUri = cachedCard?.artUri,
                            type = "ALBUM",
                        ),
                    )
                }
                val detail = withContext(Dispatchers.IO) {
                    val (queries, motionUrl) = AppleMusicMatcher.fetchCatalogAlbumDetails(albumId)
                    val resolved = mutableListOf<Track>()
                    val seenVid = HashSet<String>()
                    for (chunk in queries.take(40).chunked(8)) {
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
                        title = cachedCard?.title ?: "Apple Music Album",
                        subtitle = cachedCard?.subtitle ?: "Apple Music",
                        meta = "${resolved.size} songs · Apple Music",
                        artUri = cachedCard?.artUri,
                        motionPosterUrl = motionUrl,
                        type = "ALBUM",
                        tracks = resolved,
                    )
                }
                _uiState.update { it.copy(activeYtCollection = detail, isLoadingYtBrowse = false) }
                enrichAppleArtInBackground(detail.tracks.take(24))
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
            val cachedCard = (_uiState.value.appleSearchPlaylists + _uiState.value.ytAlbums + _uiState.value.ytHomeShelves.flatMap { it.collections }).firstOrNull { it.browseId == browseId }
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
                        .map { it.toYtCollection() }
                    val title = page.title.ifBlank { "Collection" }
                    val subtitle = page.strapline ?: page.subtitle ?: ""
                    val isArtist = page.type.name.equals("ARTIST", ignoreCase = true)
                    val isPlaylist = page.type.name.equals("PLAYLIST", ignoreCase = true)
                    // Resolve Apple Music portrait/artwork before emitting so Artist/Album pages never flash YT art first
                    val appleMatch = if (!isPlaylist && _uiState.value.preferences.appleMusicCrossMatch) {
                        runCatching {
                            AppleMusicMatcher.matchCollection(title = title, subtitle = subtitle, isArtist = isArtist)
                        }.getOrNull()
                    } else null
                    val enrichedMeta = page.meta ?: listOfNotNull(appleMatch?.genre, appleMatch?.releaseYear)
                        .takeIf { it.isNotEmpty() }?.joinToString(" · ")
                    YtCollectionDetail(
                        browseId = page.browseId,
                        title = title,
                        subtitle = subtitle,
                        meta = enrichedMeta,
                        artUri = appleMatch?.artworkUrl ?: page.thumbnailUrl ?: tracks.firstOrNull()?.artUri,
                        upgradedArtUri = null,
                        motionPosterUrl = appleMatch?.motionPosterUrl,
                        type = page.type.name,
                        tracks = tracks,
                        albums = subAlbums,
                    )
                }.getOrNull()
            }
            if (detail != null) {
                _uiState.update { it.copy(isLoadingYtBrowse = false, activeYtCollection = detail) }
                enrichAppleArtInBackground(detail.tracks.take(24))
                enrichCollectionsAppleArtInBackground(detail.albums.take(16))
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
                        viewModelScope.launch(Dispatchers.IO) {
                            kotlinx.coroutines.delay(5_000L)
                            YtPremiumResolver.warmUp(getApplication())
                        }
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
                    if (_uiState.value.nectarLink.activePeer != null) return
                    if (_uiState.value.currentTrack?.contentUri != null) {
                        _uiState.update { it.copy(isPlaying = isPlaying) }
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (_uiState.value.nectarLink.activePeer != null) return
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
                val prev = _playbackPosition.value
                var nextPos = prev.positionMs
                var nextDur = prev.durationMs.coerceAtLeast(track.durationMs)
                val isRemoteCast = state.nectarLink.activePeer != null
                if (isRemoteCast) {
                    if (state.isPlaying) {
                        nextDur = prev.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
                        nextPos = (prev.positionMs + 250L).coerceAtMost(nextDur)
                        _playbackPosition.value = PlaybackPosition(nextPos, nextDur)
                        publishRemoteCastBridgeSnapshot()
                    }
                    continue
                }
                if (track.contentUri != null && controller != null) {
                    if (!state.isPlaying && prev.durationMs > 0L) continue
                    val rawPos = (controller?.currentPosition ?: prev.positionMs).coerceAtLeast(0L)
                    val withinSeekHold = (System.currentTimeMillis() - lastSeekTimestampMs) < 1_200L &&
                        kotlin.math.abs(rawPos - lastSeekTargetMs) > 1_500L
                    nextPos = if (withinSeekHold) prev.positionMs else rawPos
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
                if (cfSec > 0 && state.isPlaying && nextDur > 20_000L && mediaCtrl != null) {
                    val remainingMs = nextDur - nextPos
                    val cfMs = cfSec * 1000L
                    val trackKey = track.ytVideoId ?: track.id.toString()
                    if (remainingMs in 1..cfMs) {
                        val frac = (remainingMs.toFloat() / cfMs.toFloat()).coerceIn(0.08f, 1f)
                        mediaCtrl.volume = frac
                        if (remainingMs <= 450L && crossfadeTriggeredTrackKey != trackKey) {
                            crossfadeTriggeredTrackKey = trackKey
                            skipNext()
                            mediaCtrl.volume = 1f
                        }
                    } else if (mediaCtrl.volume < 0.99f) {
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

    private var prefetchJob: Job? = null

    private fun prefetchNextPremiumTrack(current: Track) {
        val ctx = getApplication<Application>()
        val mc = controller
        val nextItem = if (mc != null && mc.mediaItemCount > 1) {
            val nextIdx = mc.currentMediaItemIndex + 1
            if (nextIdx in 0 until mc.mediaItemCount) mc.getMediaItemAt(nextIdx) else null
        } else null
        val list = _uiState.value.tracks
        val idx = list.indexOfFirst { it.id == current.id }
        val fallbackTrack = if (idx >= 0 && idx + 1 < list.size) list[idx + 1] else null

        val nextVid = nextItem?.mediaId?.takeIf { it.length == 11 && it != current.ytVideoId }
            ?: fallbackTrack?.ytVideoId?.takeIf { it != current.ytVideoId }
        val nextArt = nextItem?.mediaMetadata?.artworkUri?.toString()
            ?: fallbackTrack?.artUri

        if (!nextArt.isNullOrBlank()) {
            runCatching {
                val req = coil3.request.ImageRequest.Builder(ctx).data(nextArt).build()
                coil3.SingletonImageLoader.get(ctx).enqueue(req)
            }
        }
        if (!InnerTube.isLoggedIn || nextVid.isNullOrBlank()) return
        prefetchJob?.cancel()
        prefetchJob = viewModelScope.launch(Dispatchers.IO) {
            kotlinx.coroutines.delay(1_500L)
            val preferAac = com.cadence.music.audio.dsp.CadenceDspStore.current().preferAacOnBluetooth
            YtPremiumResolver.prefetch(ctx, nextVid, preferAac)
        }
    }

    fun playTrack(track: Track) {
        val ctx = getApplication<Application>()
        val offlineFile = track.ytVideoId?.let { vid ->
            val f = CadenceDownloadManager.localFileFor(ctx, vid)
            if (f != null && InnerTube.isLoggedIn) {
                val cachedEntry = _uiState.value.downloadedTracks.firstOrNull { it.ytVideoId == vid }
                val cachedKbps = cachedEntry?.codecLabel?.filter { it.isDigit() }?.toIntOrNull() ?: 0
                if (cachedKbps in 1..199) null else f
            } else {
                f
            }
        }
        val resolvedTrack = if (offlineFile != null) {
            track.copy(
                contentUri = Uri.fromFile(offlineFile).toString(),
                codecLabel = "Offline",
            )
        } else if (track.ytVideoId != null && (track.contentUri.isNullOrBlank() || track.contentUri.startsWith("file://"))) {
            track.copy(
                contentUri = CadencePlaybackService.ytPlaceholderUri(track.ytVideoId),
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
        val initialDisplayTrack = when {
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

        PlaybackPerfTracer.onPlayTapped()
        prefetchNextPremiumTrack(resolvedTrack)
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
        if (_uiState.value.sleepTimerMode == "End of track") {
            _uiState.update { it.copy(sleepTimerMode = "Off", sleepTimerRemainingMs = 0L) }
            controller?.pause()
        }
        resolveLyricsForTrack(resolvedTrack)
        if (_uiState.value.preferences.appleMusicCrossMatch) {
            crossMatchWithAppleMusic(resolvedTrack)
        }
        val videoId = resolvedTrack.ytVideoId
        if (videoId != null) {
            // Stream immediately and auto-download audio + Apple artwork + .lrc in parallel
            if (offlineFile == null && _uiState.value.preferences.autoDownloadOnPlay) {
                CadenceDownloadManager.enqueueTracks(
                    context = ctx,
                    tracks = listOf(resolvedTrack),
                    exportToMusicFolder = _uiState.value.preferences.exportDownloadsToMusicFolder,
                )
            }
            fetchYouTubeRadio(resolvedTrack, videoId)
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
            val quickAppleArt = withTimeoutOrNull(950L) {
                AppleMusicMatcher.resolveArtworkOnly(track)
            }
            if (!quickAppleArt.isNullOrBlank()) {
                _uiState.update { state ->
                    val isSame = state.currentTrack?.id == track.id && state.currentTrack.ytVideoId == track.ytVideoId
                    if (isSame && state.currentTrack?.artUri != quickAppleArt) {
                        state.copy(currentTrack = state.currentTrack?.copy(artUri = quickAppleArt))
                    } else state
                }
            }
            val matched = AppleMusicMatcher.match(track)
            if (matched == null) {
                // Only fall back to YouTube artwork when Apple Music returns no match
                val fallbackArt = quickAppleArt ?: track.artUri ?: track.ytVideoId?.let { ytThumbFallbacks[it] }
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
                matched.artworkUrl ?: quickAppleArt ?: track.artUri ?: track.ytVideoId?.let { ytThumbFallbacks[it] }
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
            val appleArt = matched.artworkUrl?.takeIf { it.isNotBlank() }
            fun applyAppleArt(t: Track): Track =
                if (appleArt != null && t.id == track.id && t.ytVideoId == track.ytVideoId) {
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

    fun downloadAllTracks(tracks: List<Track>, label: String = "Queue") {
        val ytTracks = tracks.filter { !it.ytVideoId.isNullOrBlank() }
        if (ytTracks.isEmpty()) return
        val ctx = getApplication<Application>()
        CadenceDownloadManager.enqueueTracks(
            context = ctx,
            tracks = ytTracks,
            exportToMusicFolder = _uiState.value.preferences.exportDownloadsToMusicFolder,
        )
        Toast.makeText(ctx, "musicdl: queued ${ytTracks.size} tracks ($label)", Toast.LENGTH_SHORT).show()
    }

    fun cancelQueuedDownload(videoId: String) {
        CadenceDownloadManager.cancelQueued(videoId)
    }

    fun retryQueuedDownload(videoId: String) {
        val ctx = getApplication<Application>()
        CadenceDownloadManager.retryQueued(
            context = ctx,
            videoId = videoId,
            exportToMusicFolder = _uiState.value.preferences.exportDownloadsToMusicFolder,
        )
    }

    fun clearCompletedDownloads() {
        CadenceDownloadManager.clearCompletedFromQueue()
    }

    fun setAutoDownloadOnPlay(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoDownloadOnPlay(enabled) }
    }

    fun setExportDownloadsToMusicFolder(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setExportDownloadsToMusicFolder(enabled) }
    }

    fun downloadFromUrl(rawUrl: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            _uiState.update { it.copy(importStatusMessage = "musicdl: resolving link…") }
            val parsed = PlaylistImporter.parseUrl(rawUrl)
            if (parsed == null) {
                _uiState.update { it.copy(importStatusMessage = "musicdl: invalid or unreachable URL") }
                return@launch
            }
            val tracksToQueue: List<Track> = when {
                !parsed.ytVideoId.isNullOrBlank() -> {
                    val found = withContext(Dispatchers.IO) {
                        runCatching { InnerTube.searchSongs(parsed.ytVideoId).firstOrNull()?.toCadenceTrack() }.getOrNull()
                    }
                    listOfNotNull(
                        found ?: Track(
                            id = parsed.ytVideoId.hashCode().toLong(),
                            title = "YouTube Track",
                            artist = "YouTube Music",
                            album = "",
                            albumId = 0L,
                            durationMs = 0L,
                            contentUri = CadencePlaybackService.ytPlaceholderUri(parsed.ytVideoId),
                            artUri = null,
                            paletteKey = "cobalt",
                            ytVideoId = parsed.ytVideoId,
                        )
                    )
                }
                !parsed.ytBrowseId.isNullOrBlank() -> {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val page = InnerTube.browse(parsed.ytBrowseId)
                            val directSongs = page.songs.map { it.toCadenceTrack() }
                            if (directSongs.isNotEmpty()) {
                                directSongs
                            } else {
                                page.shelves.flatMap { it.items.filterIsInstance<SongItem>() }
                                    .distinctBy { it.id }
                                    .map { it.toCadenceTrack() }
                            }
                        }.getOrDefault(emptyList())
                    }
                }
                parsed.trackQueries.isNotEmpty() -> {
                    _uiState.update { it.copy(importStatusMessage = "musicdl: matching ${parsed.trackQueries.size} tracks…") }
                    withContext(Dispatchers.IO) {
                        parsed.trackQueries.take(30).mapNotNull { q ->
                            runCatching { InnerTube.searchSongs(q).firstOrNull()?.toCadenceTrack() }.getOrNull()
                        }
                    }
                }
                else -> emptyList()
            }

            if (tracksToQueue.isEmpty()) {
                _uiState.update { it.copy(importStatusMessage = "musicdl: no downloadable tracks found") }
                return@launch
            }

            _uiState.update {
                it.copy(
                    ytQueue = tracksToQueue,
                    importStatusMessage = "musicdl: playing & downloading ${tracksToQueue.size} tracks",
                )
            }
            CadenceDownloadManager.enqueueTracks(
                context = ctx,
                tracks = tracksToQueue,
                exportToMusicFolder = _uiState.value.preferences.exportDownloadsToMusicFolder,
            )
            playTrack(tracksToQueue.first())
            enrichAppleArtInBackground(tracksToQueue)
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
        if (_uiState.value.currentTrack == null) {
            playTrack(current)
            return
        }
        val nextPlaying = !_uiState.value.isPlaying
        _uiState.update { it.copy(isPlaying = nextPlaying) }
        if (_uiState.value.nectarLink.activePeer != null) {
            nectarLinkManager.sendRemoteCommand(if (nextPlaying) "play" else "pause")
            publishRemoteCastBridgeSnapshot()
            return
        }
        if (current.contentUri != null) {
            if (nextPlaying) controller?.play() else controller?.pause()
        }
    }

    fun skipNext() {
        if (_uiState.value.nectarLink.activePeer != null) {
            nectarLinkManager.sendRemoteCommand("next")
            return
        }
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
        if (_uiState.value.nectarLink.activePeer != null) {
            nectarLinkManager.sendRemoteCommand("previous")
            return
        }
        val state = _uiState.value
        val cur = state.currentTrack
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
        val dur = _playbackPosition.value.durationMs.coerceAtLeast(_uiState.value.durationMs).coerceAtLeast(1L)
        val targetMs = (fraction.coerceIn(0f, 1f) * dur).toLong()
        lastSeekTimestampMs = System.currentTimeMillis()
        lastSeekTargetMs = targetMs
        _playbackPosition.value = PlaybackPosition(targetMs, dur)
        if (_uiState.value.nectarLink.activePeer != null) {
            nectarLinkManager.sendRemoteCommand("seek", targetMs)
            publishRemoteCastBridgeSnapshot()
            return
        }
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
            _uiState.update {
                it.copy(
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
            var bundle: Triple<List<Track>, List<YtCollection>, List<YtCollection>> = Triple(emptyList(), emptyList(), emptyList())
            var applePlaylists: List<YtCollection> = emptyList()
            var appleAlbums: List<YtCollection> = emptyList()
            withContext(Dispatchers.IO) {
                coroutineScope {
                    val ytDef = async {
                        runCatching {
                            val res = InnerTube.search(trimmed)
                            // Preserve YouTube Music's native relevance & popularity ranking!
                            val songs = buildList {
                                res.topSong?.let { add(it) }
                                addAll(res.songs)
                            }.distinctBy { it.id }
                                .map { it.toCadenceTrack() }
                                .take(20)

                            val artists = buildList {
                                res.topCollection?.takeIf { it.type.name == "ARTIST" }?.let { add(it) }
                                addAll(res.artists)
                            }.distinctBy { it.browseId }
                                .map { it.toYtCollection().copy(type = "ARTIST") }
                                .take(10)

                            val albums = buildList {
                                res.topCollection?.takeIf { it.type.name == "ALBUM" }?.let { add(it) }
                                addAll(res.albums)
                            }.distinctBy { it.browseId }
                                .map { it.toYtCollection().copy(type = "ALBUM") }
                                .take(12)
                            Triple(songs, artists, albums)
                        }.getOrElse {
                            val fallbackSongs = runCatching {
                                InnerTube.searchSongs(trimmed).distinctBy { it.id }
                                    .map { it.toCadenceTrack() }
                                    .take(20)
                            }.getOrDefault(emptyList())
                            Triple(fallbackSongs, emptyList(), emptyList())
                        }
                    }
                    val plDef = async {
                        runCatching { AppleMusicMatcher.searchEditorialPlaylists(trimmed) }.getOrDefault(emptyList())
                    }
                    val alDef = async {
                        runCatching { AppleMusicMatcher.searchCatalogAlbums(trimmed) }.getOrDefault(emptyList())
                    }
                    bundle = ytDef.await()
                    applePlaylists = plDef.await()
                    appleAlbums = alDef.await()
                }
            }
            // Keep YouTube's top albums first, append Apple catalog albums (deduped)
            val mergedAlbums = (bundle.third + appleAlbums)
                .distinctBy { it.title.lowercase().replace(Regex("[^a-z0-9]"), "") }
                .take(14)

            _uiState.update {
                it.copy(
                    ytSearchResults = bundle.first,
                    ytSearchArtists = bundle.second,
                    ytSearchAlbums = mergedAlbums,
                    appleSearchPlaylists = applePlaylists,
                    isSearchingYt = false,
                )
            }
            enrichAppleArtInBackground(bundle.first.take(14))
            enrichCollectionsAppleArtInBackground((mergedAlbums + bundle.second).take(14))
        }
    }

    fun recordRecentSearch(entry: RecentSearchEntry) {
        viewModelScope.launch { runCatching { prefsRepo.addRecentSearch(entry) } }
    }

    fun removeSearchHistory(query: String) {
        viewModelScope.launch { runCatching { prefsRepo.removeSearchHistory(query) } }
    }

    fun clearSearchHistory() {
        viewModelScope.launch { runCatching { prefsRepo.clearSearchHistory() } }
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
            positionMs = _playbackPosition.value.positionMs,
            isPlaying = state.isPlaying,
            queue = state.upNextTracks,
            onHandoffAccepted = {
                controller?.pause()
            },
        )
    }

    fun nectarReturnToPhone() {
        nectarLinkManager.returnToPhone { remoteState ->
            viewModelScope.launch {
                val remoteVid = remoteState?.activeVideoId
                val curVid = _uiState.value.currentTrack?.ytVideoId
                if (remoteVid != null && remoteVid != curVid) {
                    val match = _uiState.value.ytQueue.firstOrNull { it.ytVideoId == remoteVid }
                    if (match != null) {
                        playTrack(match)
                        if (remoteState.positionMs > 0L) {
                            awaitReadyAndSeek(remoteVid, remoteState.positionMs, playAfter = true)
                        }
                        return@launch
                    }
                }
                if (remoteState != null && remoteState.positionMs > 0L) {
                    controller?.seekTo(remoteState.positionMs)
                    _playbackPosition.value = _playbackPosition.value.copy(positionMs = remoteState.positionMs)
                }
                controller?.play()
                _uiState.update { it.copy(isPlaying = true) }
            }
        }
    }

    fun nectarRescan() {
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
                syncAppleMusicLibrary(cleaned, showToast = true)
            }
        }
    }

    private fun syncAppleMusicLibrary(token: String, showToast: Boolean = false) {
        if (token.isBlank()) return
        viewModelScope.launch {
            val playlists = AppleMusicMatcher.fetchLibraryPlaylists(token)
            if (playlists.isNotEmpty()) {
                _uiState.update { state ->
                    val merged = (playlists + state.ytAlbums.filterNot { it.browseId.startsWith("APPLE_LIB_PL:") || it.browseId.startsWith("APPLE_LIB_ALB:") })
                        .distinctBy { it.browseId }
                    state.copy(
                        ytAlbums = merged,
                        toastMessage = if (showToast) "Synced ${playlists.size} library items" else state.toastMessage,
                    )
                }
            } else if (showToast) {
                _uiState.update { it.copy(toastMessage = AppleMusicMatcher.lastAppleLibraryError ?: "No library playlists or albums found") }
            }
            if (showToast) {
                delay(2400L)
                _uiState.update { it.copy(toastMessage = null) }
            }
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
        viewModelScope.launch { prefsRepo.setSmartCacheCapGb(gb) }
    }

    fun setSleepTimer(mode: String) {
        sleepTimerJob?.cancel()
        when (mode) {
            "Off" -> _uiState.update { it.copy(sleepTimerMode = "Off", sleepTimerRemainingMs = 0L) }
            "End of track", "End of album" -> _uiState.update { it.copy(sleepTimerMode = mode, sleepTimerRemainingMs = 0L) }
            else -> {
                val mins = mode.removeSuffix("m").toIntOrNull() ?: 15
                val totalMs = mins * 60_000L
                _uiState.update { it.copy(sleepTimerMode = mode, sleepTimerRemainingMs = totalMs) }
                sleepTimerJob = viewModelScope.launch {
                    var left = totalMs
                    while (left > 0L) {
                        delay(1_000L)
                        left = (left - 1_000L).coerceAtLeast(0L)
                        _uiState.update { it.copy(sleepTimerRemainingMs = left) }
                    }
                    controller?.pause()
                    _uiState.update { it.copy(isPlaying = false, sleepTimerMode = "Off", sleepTimerRemainingMs = 0L) }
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
            }
            st
        }
    }

    fun removeFromQueue(track: Track) {
        _uiState.update { st ->
            st.copy(ytQueue = st.ytQueue.filterNot { it.id == track.id && it.ytVideoId == track.ytVideoId })
        }
    }

    fun playNextInQueue(track: Track) {
        showToast("Playing Next · ${track.title}")
        _uiState.update { st ->
            val list = st.ytQueue.filterNot { it.id == track.id && it.ytVideoId == track.ytVideoId }.toMutableList()
            val cur = st.currentTrack
            val insertAt = if (cur != null) {
                val idx = list.indexOfFirst { it.id == cur.id && it.ytVideoId == cur.ytVideoId }
                if (idx >= 0) idx + 1 else 0
            } else 0
            list.add(insertAt.coerceIn(0, list.size), track)
            st.copy(ytQueue = list)
        }
        Toast.makeText(getApplication(), "Playing next: ${track.title}", Toast.LENGTH_SHORT).show()
    }

    fun togglePinCollection(collection: YtCollection) {
        val updated = CadenceExtrasStore.togglePin(getApplication(), collection)
        _uiState.update { it.copy(pinnedCollections = updated) }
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
                _uiState.update { it.copy(importStatusMessage = "Invalid or unreachable URL") }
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
            if (handoff.positionMs > 0L || !handoff.isPlaying) {
                awaitReadyAndSeek(
                    expectedVideoId = handoff.activeVideoId,
                    positionMs = handoff.positionMs,
                    playAfter = handoff.isPlaying,
                )
            }
        }
    }

    private suspend fun awaitReadyAndSeek(
        expectedVideoId: String,
        positionMs: Long,
        playAfter: Boolean,
    ) {
        repeat(80) {
            if (_uiState.value.currentTrack?.ytVideoId != expectedVideoId) return
            val c = controller
            if (c != null && c.playbackState == Player.STATE_READY) {
                if (positionMs > 0L) {
                    c.seekTo(positionMs)
                    _playbackPosition.value = _playbackPosition.value.copy(positionMs = positionMs)
                }
                if (playAfter) {
                    c.play()
                    _uiState.update { it.copy(isPlaying = true) }
                } else {
                    c.pause()
                    _uiState.update { it.copy(isPlaying = false) }
                }
                return
            }
            delay(100L)
        }
    }

    private fun snapshotLocalPlaybackState(): RemotePlaybackState {
        val st = _uiState.value
        val pos = _playbackPosition.value
        val cur = st.currentTrack
        return RemotePlaybackState(
            activeVideoId = cur?.ytVideoId,
            positionMs = pos.positionMs.coerceAtLeast(0L),
            durationMs = pos.durationMs.coerceAtLeast(st.durationMs).coerceAtLeast(0L),
            isPlaying = st.isPlaying,
            title = cur?.title,
            artist = cur?.artist,
        )
    }

    private fun applyRemoteNectarState(remote: RemotePlaybackState) {
        if (_uiState.value.nectarLink.activePeer == null) return
        val dur = remote.durationMs.takeIf { it > 0L }
            ?: _playbackPosition.value.durationMs.coerceAtLeast(_uiState.value.durationMs)
        val withinSeekHold = (System.currentTimeMillis() - lastSeekTimestampMs) < 1_500L &&
            kotlin.math.abs(remote.positionMs - lastSeekTargetMs) > 2_000L
        if (!withinSeekHold) {
            _playbackPosition.value = PlaybackPosition(
                positionMs = remote.positionMs.coerceAtMost(dur.coerceAtLeast(remote.positionMs)),
                durationMs = dur,
            )
        }
        _uiState.update { st ->
            val matchedTrack = remote.activeVideoId?.let { vid ->
                if (st.currentTrack?.ytVideoId == vid) st.currentTrack
                else st.ytQueue.firstOrNull { it.ytVideoId == vid }
            }
            st.copy(
                currentTrack = matchedTrack ?: st.currentTrack,
                isPlaying = remote.isPlaying,
                durationMs = if (dur > 0L) dur else st.durationMs,
            )
        }
        publishRemoteCastBridgeSnapshot(volumeOverride = remote.volume)
    }

    private fun publishRemoteCastBridgeSnapshot(volumeOverride: Float? = null) {
        val st = _uiState.value
        val nl = st.nectarLink
        val pos = _playbackPosition.value
        CadencePlaybackBridge.publishRemoteCastState(
            RemoteCastBridgeState(
                active = nl.activePeer != null,
                peerId = nl.activePeer?.deviceId,
                peerName = nl.activePeer?.displayName,
                isPlaying = st.isPlaying,
                positionMs = pos.positionMs,
                durationMs = pos.durationMs.coerceAtLeast(st.durationMs),
                volume = volumeOverride ?: nl.remoteVolume,
            ),
        )
    }

    private fun handleIncomingNectarCommand(action: String, positionMs: Long?, volume: Float?) {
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
                "toggle" -> togglePlayPause()
                "next" -> skipNext()
                "previous" -> skipPrevious()
                "seek" -> positionMs?.let { pos ->
                    lastSeekTimestampMs = System.currentTimeMillis()
                    lastSeekTargetMs = pos
                    controller?.seekTo(pos)
                    _playbackPosition.value = _playbackPosition.value.copy(positionMs = pos)
                }
                "set_volume" -> volume?.let { vol ->
                    controller?.volume = vol.coerceIn(0f, 1f)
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

private val ytThumbFallbacks = java.util.concurrent.ConcurrentHashMap<String, String>()

private fun SongItem.toCadenceTrack(): Track {
    val durMs = parseDurationMs(durationText)
    val numericId = id.hashCode().toLong() and 0x7FFFFFFFL or 0x40000000L
    val ytFallback = thumbnailUrl?.let { hiResThumbnail(it, 544) }
    if (ytFallback != null) ytThumbFallbacks[id] = ytFallback
    return Track(
        id = numericId,
        title = title,
        artist = artists.ifBlank { "YouTube Music" },
        album = album ?: "YouTube Music",
        albumId = (albumId ?: id).hashCode().toLong(),
        durationMs = durMs,
        contentUri = CadencePlaybackService.ytPlaceholderUri(id),
        artUri = AppleMusicMatcher.cachedArtworkUrl(title, artists.ifBlank { "YouTube Music" }, id) ?: ytFallback,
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


private val ytCollectionThumbFallbacks = java.util.concurrent.ConcurrentHashMap<String, String>()

private fun CollectionItem.toYtCollection(): YtCollection {
    val ytFallback = thumbnailUrl?.let { hiResThumbnail(it, 544) }
    if (ytFallback != null) ytCollectionThumbFallbacks[browseId] = ytFallback
    val sub = subtitle.orEmpty().ifBlank { type.name.lowercase().replaceFirstChar { it.uppercase() } }
    val isArtist = type.name.equals("ARTIST", ignoreCase = true)
    val cachedApple = AppleMusicMatcher.cachedCollectionArtworkUrl(title, sub, isArtist)
    return YtCollection(
        browseId = browseId,
        title = title,
        subtitle = sub,
        artUri = cachedApple ?: ytFallback,
        type = type.name,
    )
}

