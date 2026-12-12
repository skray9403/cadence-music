package com.cadence.music.applemusic

import android.app.Activity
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

    @Volatile private var host: MusicKitHost? = null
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
            currentSongJob = scope.launch {
                created.player.currentSong.collect { mutableCurrentSong.value = it }
            }
            playbackStateJob = scope.launch {
                created.player.state.collect { mutablePlaybackState.value = it }
            }
            playbackErrorJob = scope.launch {
                created.player.playbackError.collect { mutablePlaybackError.value = it }
            }

            val widevineAvailable = runCatching { created.probeWidevine() }.getOrDefault(false)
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
        host?.player?.stop()
        mutableCurrentSong.value = null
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
}
