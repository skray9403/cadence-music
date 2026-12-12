package com.cadence.music.applemusic

import android.app.Activity
import com.cadence.music.audio.dsp.CadenceDspStore
import com.cadence.music.audio.dsp.WebViewDspBridge
import com.cadence.music.model.Track
import com.druware.musickit.MusicAuthorizationStatus
import com.druware.musickit.MusicKitHost
import com.druware.musickit.MusicKitOptions
import com.druware.musickit.MusicPlaybackState
import com.druware.musickit.MusicPlaybackPosition
import com.druware.musickit.MusicPlaylist
import com.druware.musickit.MusicSong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

sealed interface AppleMusicDirectState {
    data object NotConfigured : AppleMusicDirectState
    data object Connecting : AppleMusicDirectState
    data object NeedsAuthorization : AppleMusicDirectState
    data object Authorizing : AppleMusicDirectState
    data class Connected(val storefront: String?) : AppleMusicDirectState
    data class Failed(val message: String) : AppleMusicDirectState
}

/**
 * Activity-owned bridge to MusicKit JS. The Music User Token stays inside
 * Apple's WebView origin; the native side receives only status and metadata.
 */
class AppleMusicDirectSessionManager(private val activity: Activity) {
    private val store = AppleMusicDeveloperKeyStore(activity)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow<AppleMusicDirectState>(AppleMusicDirectState.NotConfigured)
    private val mutableCurrentSong = MutableStateFlow<MusicSong?>(null)
    private val mutablePlaybackState = MutableStateFlow(MusicPlaybackState.None)
    private val mutablePlaybackError = MutableStateFlow<String?>(null)

    val state: StateFlow<AppleMusicDirectState> = mutableState.asStateFlow()
    val currentSong: StateFlow<MusicSong?> = mutableCurrentSong.asStateFlow()
    val playbackState: StateFlow<MusicPlaybackState> = mutablePlaybackState.asStateFlow()
    val playbackError: StateFlow<String?> = mutablePlaybackError.asStateFlow()

    private val mutableWidevineReport = MutableStateFlow(WidevineDiagnostics.probeDevice(activity))
    val widevineReport: StateFlow<WidevineDeviceReport> = mutableWidevineReport.asStateFlow()

    @Volatile private var host: MusicKitHost? = null
    private var dspConfigJob: kotlinx.coroutines.Job? = null
    private var mediaSyncJob: kotlinx.coroutines.Job? = null
    private var lastReportedPositionMs: Long = 0L
    private var lastReportedDurationMs: Long = 0L
    private var restoreAttempted = false
    private var currentSongJob: kotlinx.coroutines.Job? = null
    private var playbackStateJob: kotlinx.coroutines.Job? = null
    private var playbackErrorJob: kotlinx.coroutines.Job? = null

    val isReadyForCatalog: Boolean get() = host != null

    suspend fun restoreIfConfigured() {
        if (restoreAttempted) return
        restoreAttempted = true
        if (!store.hasCredentials()) {
            mutableState.value = AppleMusicDirectState.NotConfigured
            return
        }
        connectSavedCredentials()
    }

    suspend fun saveCredentialsAndConnect(teamId: String, keyId: String, privateKeyPem: String) {
        store.save(AppleMusicDeveloperCredentials(teamId.trim(), keyId.trim(), privateKeyPem.trim()))
        restoreAttempted = true
        connectSavedCredentials()
    }

    suspend fun connectSavedCredentials() {
        val existing = host
        if (existing != null) {
            updateAuthorizationState(existing)
            return
        }

        mutableState.value = AppleMusicDirectState.Connecting
        try {
            val credentials = store.load()
                ?: throw IllegalStateException("Add your Apple Music developer key first.")
            val provider = AppleMusicDeveloperTokenProvider(credentials)
            val created = MusicKitHost.create(
                MusicKitOptions(
                    developerTokenProvider = provider,
                    activity = activity,
                    appName = "Cadence",
                    appBuild = "1.0",
                ),
            )
            host = created
            currentSongJob?.cancel()
            playbackStateJob?.cancel()
            playbackErrorJob?.cancel()
            AppleMusicMediaBridge.commandHandler = object : AppleMusicCommandHandler {
                override fun onPlay() { scope.launch { runCatching { resume() } } }
                override fun onPause() { scope.launch { runCatching { pause() } } }
                override fun onNext() { scope.launch { runCatching { skipToNext() } } }
                override fun onPrevious() { scope.launch { runCatching { skipToPrevious() } } }
                override fun onSeekTo(positionMs: Long) { scope.launch { runCatching { seekTo(positionMs) } } }
                override fun onStop() { scope.launch { runCatching { stop() } } }
            }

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
            playbackErrorJob = scope.launch {
                created.player.playbackError.collect { mutablePlaybackError.value = it }
            }
            dspConfigJob?.cancel()
            dspConfigJob = scope.launch {
                CadenceDspStore.config.collect { cfg ->
                    WebViewDspBridge.onConfigUpdated(cfg)
                }
            }
            mediaSyncJob?.cancel()
            mediaSyncJob = scope.launch {
                while (isActive) {
                    delay(1000L)
                    if (mutablePlaybackState.value == MusicPlaybackState.Playing) {
                        val pos = runCatching { created.player.playbackPosition() }.getOrNull()
                        if (pos != null) {
                            lastReportedPositionMs = (pos.positionSeconds * 1000.0).toLong().coerceAtLeast(0L)
                            lastReportedDurationMs = (pos.durationSeconds * 1000.0).toLong().coerceAtLeast(0L)
                            pushBridgeAndDspState(created)
                        }
                    }
                }
            }

            val widevineAvailable = runCatching { created.probeWidevine() }.getOrDefault(false)
            mutableWidevineReport.value = WidevineDiagnostics.probeDevice(activity, webViewEmeReady = widevineAvailable)
            if (!widevineAvailable) {
                mutablePlaybackError.value =
                    "Android System WebView did not report Widevine support. Catalog search may work, but protected playback may not."
            }
            updateAuthorizationState(created)
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            mutableState.value = AppleMusicDirectState.Failed(
                error.message?.takeIf { it.isNotBlank() } ?: "Could not initialize Apple Music.",
            )
        }
    }

    suspend fun authorize() {
        val activeHost = host ?: run {
            connectSavedCredentials()
            host
        } ?: return
        mutableState.value = AppleMusicDirectState.Authorizing
        try {
            val status = activeHost.requestAuthorization()
            mutableState.value = if (status == MusicAuthorizationStatus.Authorized) {
                AppleMusicDirectState.Connected(activeHost.storefrontId)
            } else {
                AppleMusicDirectState.NeedsAuthorization
            }
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            mutableState.value = AppleMusicDirectState.Failed(
                error.message?.takeIf { it.isNotBlank() } ?: "Apple Music authorization failed.",
            )
        }
    }

    suspend fun disconnect() {
        val activeHost = host ?: return
        runCatching { activeHost.unauthorize() }
        mutableCurrentSong.value = null
        mutablePlaybackState.value = MusicPlaybackState.None
        mutableState.value = AppleMusicDirectState.NeedsAuthorization
    }

    suspend fun searchCatalogSongs(query: String, limit: Int = 12): List<MusicSong> {
        require(query.isNotBlank()) { "Enter a search term." }
        val activeHost = host ?: throw IllegalStateException("Configure Apple Music in Settings first.")
        return activeHost.searchCatalogSongs(query.trim(), limit.coerceIn(1, 25))
    }

    suspend fun searchLibrarySongs(query: String, limit: Int = 12): List<MusicSong> {
        require(query.isNotBlank()) { "Enter a search term." }
        val activeHost = host ?: throw IllegalStateException("Connect Apple Music first.")
        check(activeHost.authorizationStatus.value == MusicAuthorizationStatus.Authorized) {
            "Authorize Apple Music to search your personal library."
        }
        return activeHost.searchLibrarySongs(query.trim(), limit.coerceIn(1, 25))
    }

    suspend fun getLibraryPlaylists(): List<MusicPlaylist> {
        val activeHost = host ?: throw IllegalStateException("Connect Apple Music first.")
        check(activeHost.authorizationStatus.value == MusicAuthorizationStatus.Authorized) {
            "Authorize Apple Music to access your library."
        }
        return activeHost.getLibraryPlaylists()
    }

    suspend fun getLibraryPlaylistTracks(playlistId: String): List<MusicSong> {
        val activeHost = host ?: throw IllegalStateException("Connect Apple Music first.")
        check(activeHost.authorizationStatus.value == MusicAuthorizationStatus.Authorized) {
            "Authorize Apple Music to access your library."
        }
        return activeHost.getLibraryPlaylistTracks(playlistId)
    }

    suspend fun play(song: MusicSong) {
        val activeHost = host ?: throw IllegalStateException("Connect Apple Music in Settings first.")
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
        val activeHost = host ?: throw IllegalStateException("Connect Apple Music in Settings first.")
        require(songs.isNotEmpty() && startIndex in songs.indices) { "The Apple Music queue is empty." }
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
        host?.player?.play() ?: throw IllegalStateException("Apple Music is not connected.")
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
        val activeHost = host ?: throw IllegalStateException("Apple Music is not connected.")
        activeHost.player.skipToNext()
    }

    suspend fun skipToPrevious() {
        val activeHost = host ?: throw IllegalStateException("Apple Music is not connected.")
        activeHost.player.skipToPrevious()
    }

    suspend fun seekTo(positionMs: Long) {
        val activeHost = host ?: throw IllegalStateException("Apple Music is not connected.")
        activeHost.player.seekTo(positionMs.coerceAtLeast(0L) / 1000.0)
    }

    suspend fun playbackPosition(): MusicPlaybackPosition {
        val activeHost = host ?: throw IllegalStateException("Apple Music is not connected.")
        return activeHost.player.playbackPosition()
    }

    suspend fun restart(song: MusicSong) {
        play(song)
    }

    suspend fun clearSavedCredentials() {
        val activeHost = host
        host = null
        if (activeHost != null) {
            runCatching { activeHost.unauthorize() }
            runCatching { activeHost.close() }
        }
        currentSongJob?.cancel()
        playbackStateJob?.cancel()
        playbackErrorJob?.cancel()
        dspConfigJob?.cancel()
        mediaSyncJob?.cancel()
        WebViewDspBridge.release()
        AppleMusicMediaBridge.deactivate()
        mutableCurrentSong.value = null
        mutablePlaybackState.value = MusicPlaybackState.None
        mutablePlaybackError.value = null
        store.clear()
        restoreAttempted = false
        mutableState.value = AppleMusicDirectState.NotConfigured
    }

    fun hasSavedCredentials(): Boolean = store.hasCredentials()

    fun dispose() {
        scope.launch {
            host?.let { runCatching { it.close() } }
            host = null
            currentSongJob?.cancel()
            playbackStateJob?.cancel()
            playbackErrorJob?.cancel()
            dspConfigJob?.cancel()
            mediaSyncJob?.cancel()
            WebViewDspBridge.release()
            AppleMusicMediaBridge.deactivate()
            AppleMusicMediaBridge.commandHandler = null
            scope.cancel()
        }
    }

    private fun updateAuthorizationState(activeHost: MusicKitHost) {
        mutableState.value = when (activeHost.authorizationStatus.value) {
            MusicAuthorizationStatus.Authorized -> AppleMusicDirectState.Connected(activeHost.storefrontId)
            MusicAuthorizationStatus.NotDetermined,
            MusicAuthorizationStatus.NotAuthorized -> AppleMusicDirectState.NeedsAuthorization
        }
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
}
