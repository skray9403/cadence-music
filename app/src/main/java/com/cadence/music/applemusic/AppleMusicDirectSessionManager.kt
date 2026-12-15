package com.cadence.music.applemusic

import android.app.Activity
import android.webkit.CookieManager
import com.cadence.music.audio.dsp.CadenceDspStore
import com.cadence.music.audio.dsp.WebViewDspBridge
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.model.YtCollectionDetail
import com.cadence.music.model.YtShelf
import com.druware.musickit.DeveloperTokenProvider
import com.druware.musickit.MusicAuthorizationStatus
import com.druware.musickit.MusicKitHost
import com.druware.musickit.MusicKitOptions
import com.druware.musickit.MusicPlaybackPosition
import com.druware.musickit.MusicPlaybackState
import com.druware.musickit.MusicPlaylist
import com.druware.musickit.MusicSong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

sealed interface AppleMusicDirectState {
    data object NotConfigured : AppleMusicDirectState
    data object Connecting : AppleMusicDirectState
    data object NeedsAuthorization : AppleMusicDirectState
    data object Authorizing : AppleMusicDirectState
    data class Connected(
        val storefront: String?,
        val subscriptionActive: Boolean? = null,
        val playbackAuthorized: Boolean = false,
    ) : AppleMusicDirectState
    data class Failed(val message: String) : AppleMusicDirectState
}

/**
 * Apple Music no-key session:
 *
 * - media-user-token is captured from music.apple.com and encrypted with Android Keystore.
 * - Apple's current short-lived Bearer token is read from Apple's own web bundle
 *   (the same no-developer-key discovery used by musicdl).
 * - Catalog and personal-library API calls use those two values directly.
 * - Protected audio is still played by Apple's MusicKit JS/WebView player, not
 *   by extracting Widevine/FairPlay content keys.
 */
class AppleMusicDirectSessionManager(private val activity: Activity) {
    private val cookieStore = AppleMusicMediaUserTokenStore(activity)
    private val webTokenProvider = AppleMusicWebTokenProvider()
    private val api = AppleMusicMusicDlApiClient(webTokenProvider)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val mutableState = MutableStateFlow<AppleMusicDirectState>(AppleMusicDirectState.NotConfigured)
    private val mutableCurrentSong = MutableStateFlow<MusicSong?>(null)
    private val mutablePlaybackState = MutableStateFlow(MusicPlaybackState.None)
    private val mutablePlaybackPosition = MutableStateFlow(MusicPlaybackPosition(0.0, 0.0))
    private val mutablePlaybackError = MutableStateFlow<String?>(null)
    private val mutableWidevineReport = MutableStateFlow(WidevineDiagnostics.probeDevice(activity))

    val state: StateFlow<AppleMusicDirectState> = mutableState.asStateFlow()
    val currentSong: StateFlow<MusicSong?> = mutableCurrentSong.asStateFlow()
    val playbackState: StateFlow<MusicPlaybackState> = mutablePlaybackState.asStateFlow()
    val playbackPosition: StateFlow<MusicPlaybackPosition> = mutablePlaybackPosition.asStateFlow()
    val playbackError: StateFlow<String?> = mutablePlaybackError.asStateFlow()
    val widevineReport: StateFlow<WidevineDeviceReport> = mutableWidevineReport.asStateFlow()

    @Volatile private var host: MusicKitHost? = null
    @Volatile private var storefrontId: String? = null
    @Volatile private var subscriptionActive: Boolean? = null
    private var restoreAttempted = false
    private var currentSongJob: kotlinx.coroutines.Job? = null
    private var playbackStateJob: kotlinx.coroutines.Job? = null
    private var playbackPositionJob: kotlinx.coroutines.Job? = null
    private var playbackErrorJob: kotlinx.coroutines.Job? = null
    private var dspConfigJob: kotlinx.coroutines.Job? = null
    private var mediaSyncJob: kotlinx.coroutines.Job? = null
    private var lastReportedPositionMs: Long = 0L
    private var lastReportedDurationMs: Long = 0L

    val isReadyForCatalog: Boolean
        get() = cookieStore.hasToken() && !storefrontId.isNullOrBlank()

    val isPlaybackAuthorized: Boolean
        get() = host?.authorizationStatus?.value == MusicAuthorizationStatus.Authorized

    suspend fun restoreIfConfigured() {
        if (restoreAttempted) return
        restoreAttempted = true
        val saved = runCatching { cookieStore.load() }.getOrNull()
        if (saved.isNullOrBlank()) {
            mutableState.value = AppleMusicDirectState.NotConfigured
            return
        }
        connectWithMediaUserToken(saved, persist = false)
    }

    fun exportSavedMediaUserToken(): String? =
        runCatching { cookieStore.load() }.getOrNull()?.takeIf { it.isNotBlank() }

    suspend fun connectWithMediaUserToken(token: String) =
        connectWithMediaUserToken(token, persist = true)

    private suspend fun connectWithMediaUserToken(token: String, persist: Boolean) {
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) {
            mutableState.value = AppleMusicDirectState.Failed("Apple Music did not provide a media-user-token cookie.")
            return
        }

        mutableState.value = AppleMusicDirectState.Connecting
        try {
            if (persist) cookieStore.save(cleanToken)

            // Make the web session available to the MusicKit authorization popup too.
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setCookie(
                MUSIC_HOME,
                "media-user-token=$cleanToken; Domain=.music.apple.com; Path=/; Secure; HttpOnly",
            )
            CookieManager.getInstance().flush()

            val account = api.getAccount(cleanToken)
            storefrontId = account.storefront
            subscriptionActive = account.subscriptionActive

            val activeHost = runCatching { ensureMusicKitHost() }.getOrNull()
            val playbackAuthorized = activeHost?.authorizationStatus?.value == MusicAuthorizationStatus.Authorized
            mutableState.value = AppleMusicDirectState.Connected(
                storefront = account.storefront,
                subscriptionActive = account.subscriptionActive,
                playbackAuthorized = playbackAuthorized,
            )
            if (activeHost == null) {
                mutablePlaybackError.value =
                    "Library access is connected. Protected playback could not initialize the Android System WebView MusicKit player."
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            if (persist) cookieStore.clear()
            mutableState.value = AppleMusicDirectState.Failed(
                error.message?.takeIf { it.isNotBlank() } ?: "Apple Music session could not be validated.",
            )
        }
    }

    suspend fun authorize() {
        val previous = mutableState.value as? AppleMusicDirectState.Connected
        mutablePlaybackError.value = null
        mutableState.value = AppleMusicDirectState.Authorizing
        try {
            val activeHost = ensureMusicKitHost()
            val status = activeHost.requestAuthorization()
            mutableState.value = if (status == MusicAuthorizationStatus.Authorized) {
                AppleMusicDirectState.Connected(
                    storefront = storefrontId ?: previous?.storefront,
                    subscriptionActive = subscriptionActive,
                    playbackAuthorized = true,
                )
            } else {
                previous?.copy(playbackAuthorized = false) ?: AppleMusicDirectState.NeedsAuthorization
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            val message = error.message?.takeIf { it.isNotBlank() }
                ?: "Apple Music playback authorization failed."
            if (previous != null) {
                // Keep the already-validated library session intact instead of kicking the user out.
                mutablePlaybackError.value =
                    message
                mutableState.value = previous.copy(playbackAuthorized = false)
            } else {
                mutableState.value = AppleMusicDirectState.Failed(message)
            }
        }
    }

    suspend fun disconnect() {
        host?.let { active ->
            runCatching { active.player.stop() }
            runCatching { active.unauthorize() }
        }
        cookieStore.clear()
        CookieManager.getInstance().setCookie(
            MUSIC_HOME,
            "media-user-token=; Domain=.music.apple.com; Path=/; Max-Age=0; Secure; HttpOnly",
        )
        CookieManager.getInstance().flush()
        storefrontId = null
        subscriptionActive = null
        mutableCurrentSong.value = null
        mutablePlaybackState.value = MusicPlaybackState.None
        mutablePlaybackError.value = null
        WebViewDspBridge.setActive(false)
        AppleMusicMediaBridge.deactivate()
        mutableState.value = AppleMusicDirectState.NotConfigured
    }

    suspend fun searchCatalogSongs(query: String, limit: Int = 12): List<MusicSong> {
        require(query.isNotBlank()) { "Enter a search term." }
        val token = requireMediaUserToken()
        return api.searchCatalogSongs(token, storefrontId ?: "us", query.trim(), limit)
    }

    suspend fun searchLibrarySongs(query: String, limit: Int = 12): List<MusicSong> {
        require(query.isNotBlank()) { "Enter a search term." }
        return api.searchLibrarySongs(requireMediaUserToken(), query.trim(), limit)
    }

    suspend fun getLibraryPlaylists(): List<MusicPlaylist> =
        api.getLibraryPlaylists(requireMediaUserToken())

    suspend fun getLibraryPlaylistTracks(playlistId: String): List<MusicSong> =
        api.getLibraryPlaylistTracks(requireMediaUserToken(), playlistId)

    suspend fun getRecommendedSongs(limit: Int = 20): List<MusicSong> =
        api.getRecommendedSongs(requireMediaUserToken(), limit)

    suspend fun searchCatalogAll(query: String, limit: Int = 12): AppleCatalogSearchResult {
        require(query.isNotBlank()) { "Enter a search term." }
        val token = requireMediaUserToken()
        return api.searchCatalogAll(token, storefrontId ?: "us", query.trim(), limit)
    }

    suspend fun getHomeShelves(toTrack: (MusicSong) -> Track): List<YtShelf> =
        api.getHomeShelves(requireMediaUserToken(), storefrontId ?: "us", toTrack)

    suspend fun getCatalogCollectionDetail(
        browseId: String,
        fallbackCard: YtCollection?,
        toTrack: (MusicSong) -> Track,
    ): YtCollectionDetail =
        api.getCatalogCollectionDetail(requireMediaUserToken(), storefrontId ?: "us", browseId, fallbackCard, toTrack)

    suspend fun play(song: MusicSong) {
        val activeHost = requirePlaybackAuthorization()
        activeHost.player.setQueue(listOf(song))
        activeHost.player.play()
    }

    suspend fun play(track: Track) {
        val id = track.appleMusicLibraryId ?: track.appleMusicCatalogId
            ?: throw IllegalArgumentException("This track has no Apple Music identifier.")
        play(
            MusicSong(
                id = id,
                title = track.title,
                artistName = track.artist,
                albumName = track.album,
                duration = track.durationMs.takeIf { it > 0L }?.milliseconds,
                catalogId = track.appleMusicCatalogId,
                libraryId = track.appleMusicLibraryId,
                artworkUrlTemplate = track.artUri,
            ),
        )
    }

    suspend fun playQueue(songs: List<MusicSong>, startIndex: Int = 0) {
        require(songs.isNotEmpty() && startIndex in songs.indices) { "The Apple Music queue is empty." }
        val activeHost = requirePlaybackAuthorization()
        activeHost.player.setQueue(songs, startIndex)
        activeHost.player.play()
    }

    suspend fun playCadenceTracksQueue(tracks: List<Track>, startIndex: Int = 0) {
        require(tracks.isNotEmpty() && startIndex in tracks.indices) { "The Apple Music queue is empty." }
        val songs = tracks.map { track ->
            val id = track.appleMusicLibraryId ?: track.appleMusicCatalogId
                ?: throw IllegalArgumentException("An Apple Music queue item has no Apple identifier.")
            MusicSong(
                id = id,
                title = track.title,
                artistName = track.artist,
                albumName = track.album,
                duration = track.durationMs.takeIf { it > 0L }?.milliseconds,
                catalogId = track.appleMusicCatalogId,
                libraryId = track.appleMusicLibraryId,
                artworkUrlTemplate = track.artUri,
            )
        }
        playQueue(songs, startIndex)
    }

    suspend fun resume() {
        requirePlaybackAuthorization().player.play()
    }

    suspend fun pause() {
        host?.player?.pause()
    }

    suspend fun stop() {
        host?.setBackgroundPlaybackActive(false)
        host?.player?.stop()
        mutableCurrentSong.value = null
        WebViewDspBridge.setActive(false)
        AppleMusicMediaBridge.deactivate()
    }

    suspend fun skipToNext() {
        requirePlaybackAuthorization().player.skipToNext()
    }

    suspend fun skipToPrevious() {
        requirePlaybackAuthorization().player.skipToPrevious()
    }

    suspend fun seekTo(positionMs: Long) {
        requirePlaybackAuthorization().player.seekTo(positionMs.coerceAtLeast(0L) / 1000.0)
    }

    suspend fun playbackPosition(): MusicPlaybackPosition {
        val activeHost = host ?: return mutablePlaybackPosition.value
        return runCatching { activeHost.player.playbackPosition() }
            .onSuccess { mutablePlaybackPosition.value = it }
            .getOrDefault(mutablePlaybackPosition.value)
    }

    fun hasSavedCredentials(): Boolean = cookieStore.hasToken()

    suspend fun clearSavedCredentials() = disconnect()

    fun dispose() {
        scope.launch {
            host?.let { runCatching { it.close() } }
            host = null
            currentSongJob?.cancel()
            playbackStateJob?.cancel()
            playbackPositionJob?.cancel()
            playbackErrorJob?.cancel()
            dspConfigJob?.cancel()
            mediaSyncJob?.cancel()
            WebViewDspBridge.release()
            AppleMusicMediaBridge.deactivate()
            AppleMusicMediaBridge.commandHandler = null
            scope.cancel()
        }
    }

    private fun requireMediaUserToken(): String =
        cookieStore.load()?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Sign in to Apple Music first.")

    private suspend fun requirePlaybackAuthorization(): MusicKitHost {
        val activeHost = ensureMusicKitHost()
        if (activeHost.authorizationStatus.value != MusicAuthorizationStatus.Authorized) {
            val result = activeHost.requestAuthorization()
            if (result != MusicAuthorizationStatus.Authorized) {
                updatePlaybackAuthorization(false)
                throw IllegalStateException("Authorize Apple Music playback to start this track.")
            }
        }
        updatePlaybackAuthorization(true)
        return activeHost
    }

    private suspend fun ensureMusicKitHost(): MusicKitHost {
        host?.let { return it }
        val created = MusicKitHost.create(
            MusicKitOptions(
                developerTokenProvider = webTokenProvider,
                activity = activity,
                appName = "Cadence",
                appBuild = "1.0",
                    storefrontId = storefrontId,
            ),
        )
        host = created

        AppleMusicMediaBridge.commandHandler = object : AppleMusicCommandHandler {
            override fun onPlay() { scope.launch { runCatching { resume() } } }
            override fun onPause() { scope.launch { runCatching { pause() } } }
            override fun onNext() { scope.launch { runCatching { skipToNext() } } }
            override fun onPrevious() { scope.launch { runCatching { skipToPrevious() } } }
            override fun onSeekTo(positionMs: Long) { scope.launch { runCatching { seekTo(positionMs) } } }
            override fun onStop() { scope.launch { runCatching { stop() } } }
        }

        currentSongJob?.cancel()
        playbackStateJob?.cancel()
        playbackPositionJob?.cancel()
        playbackErrorJob?.cancel()
        currentSongJob = scope.launch {
            created.player.currentSong.collect { song ->
                mutableCurrentSong.value = song
                pushBridgeAndDspState(created)
            }
        }
        playbackStateJob = scope.launch {
            created.player.state.collect { state ->
                mutablePlaybackState.value = state
                pushBridgeAndDspState(created)
            }
        }
        playbackPositionJob = scope.launch {
            created.player.position.collect { pos ->
                mutablePlaybackPosition.value = pos
                lastReportedPositionMs = (pos.positionSeconds * 1000.0).toLong().coerceAtLeast(0L)
                val durMs = (pos.durationSeconds * 1000.0).toLong().coerceAtLeast(0L)
                if (durMs > 0L) lastReportedDurationMs = durMs
            }
        }
        playbackErrorJob = scope.launch {
            created.player.playbackError.collect { mutablePlaybackError.value = it }
        }
        dspConfigJob?.cancel()
        dspConfigJob = scope.launch {
            CadenceDspStore.config.collect { config ->
                WebViewDspBridge.onConfigUpdated(config)
            }
        }
        mediaSyncJob?.cancel()
        mediaSyncJob = scope.launch {
            while (isActive) {
                delay(1000L)
                if (mutablePlaybackState.value == MusicPlaybackState.Playing) {
                    val position = runCatching { created.player.playbackPosition() }.getOrNull()
                    if (position != null) {
                        lastReportedPositionMs = (position.positionSeconds * 1000.0).toLong().coerceAtLeast(0L)
                        lastReportedDurationMs = (position.durationSeconds * 1000.0).toLong().coerceAtLeast(0L)
                        pushBridgeAndDspState(created)
                    }
                }
            }
        }

        val widevineAvailable = runCatching { created.probeWidevine() }.getOrDefault(false)
        mutableWidevineReport.value = WidevineDiagnostics.probeDevice(activity, webViewEmeReady = widevineAvailable)
        if (!widevineAvailable) {
            mutablePlaybackError.value =
                "Android System WebView did not report Widevine support. Catalog and library access may work, but protected playback may not."
        }
        return created
    }

    private fun updatePlaybackAuthorization(authorized: Boolean) {
        val current = mutableState.value as? AppleMusicDirectState.Connected ?: return
        mutableState.value = current.copy(playbackAuthorized = authorized)
    }

    private fun pushBridgeAndDspState(activeHost: MusicKitHost) {
        val song = mutableCurrentSong.value
        val state = mutablePlaybackState.value
        val isPlaying = state == MusicPlaybackState.Playing
        val isBuffering = state == MusicPlaybackState.Loading ||
            state == MusicPlaybackState.Waiting ||
            state == MusicPlaybackState.Stalled
        val isActive = song != null && state != MusicPlaybackState.None && state != MusicPlaybackState.Stopped

        activeHost.setBackgroundPlaybackActive(isPlaying || isBuffering)
        WebViewDspBridge.setActive(isPlaying)

        if (!isActive) {
            AppleMusicMediaBridge.deactivate()
            return
        }

        val durationMs = lastReportedDurationMs.takeIf { it > 0L }
            ?: song?.duration?.inWholeMilliseconds?.coerceAtLeast(0L)
            ?: 0L
        AppleMusicMediaBridge.updateState(
            context = activity,
            next = AppleMusicBridgeSnapshot(
                active = true,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                mediaId = "apple:${song?.id ?: "current"}",
                title = song?.title.orEmpty(),
                artist = song?.artistName.orEmpty(),
                album = song?.albumName.orEmpty(),
                artworkUrl = song?.artworkUrlTemplate?.replace("{w}", "600")?.replace("{h}", "600"),
                positionMs = lastReportedPositionMs,
                durationMs = durationMs,
            ),
        )
    }

    private companion object {
        const val MUSIC_HOME = "https://music.apple.com"
    }
}
