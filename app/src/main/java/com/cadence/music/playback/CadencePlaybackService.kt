package com.cadence.music.playback

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.cadence.music.applemusic.AppleMusicDataSource
import com.cadence.music.applemusic.AppleMusicPlaybackRepository
import com.cadence.music.applemusic.AppleMusicPlaybackRuntime
import com.cadence.music.applemusic.AppleMusicWrapperClient
import com.cadence.music.applemusic.AppleMusicWrapperSettings
import com.cadence.music.audio.dsp.CadenceDspProcessor
import kotlinx.coroutines.Dispatchers
import com.cadence.music.model.Track
import com.cadence.music.widget.CadenceWidgetProvider
import com.enes.innertube.InnerTube
import com.enes.innertube.models.StreamInfo
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class CadencePlaybackService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private var appleWrapperClient: AppleMusicWrapperClient? = null
    private var applePlaybackRepository: AppleMusicPlaybackRepository? = null
    private var applePlaybackRuntime: AppleMusicPlaybackRuntime? = null
    private val streamCache = ConcurrentHashMap<String, StreamInfo>()

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)

        val resolvingHttpFactory = ResolvingDataSource.Factory(httpFactory) { spec ->
            resolveStream(spec)
        }

        val baseDataSourceFactory = DefaultDataSource.Factory(this, resolvingHttpFactory)
        val playbackRuntime = appleRuntime()
        val dataSourceFactory = AppleMusicDataSource.Factory(
            baseDataSourceFactory,
            playbackRuntime,
        )
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val dspProcessor = CadenceDspProcessor()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(dspProcessor))
                    .build()
            }
        }

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                PlaybackPerfTracer.onIsPlayingChanged(isPlaying)
                if (isPlaying) PlaybackPerfTracer.onAudioFirstFrameOrAdvance()
                val snap = CadencePlaybackBridge.snapshot.value
                CadenceWidgetProvider.updateAll(this@CadencePlaybackService, snap.track?.title, snap.track?.artist, isPlaying)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mediaItem?.mediaId?.startsWith("apple:") != true) {
                    playbackRuntime.clear()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                PlaybackPerfTracer.onBufferingChanged(playbackState == Player.STATE_BUFFERING)
            }
        })
        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioUnderrun(
                eventTime: AnalyticsListener.EventTime,
                bufferSize: Int,
                bufferSizeMs: Long,
                elapsedSinceLastFeedMs: Long,
            ) {
                PlaybackPerfTracer.onAudioUnderrun()
            }

            override fun onAudioPositionAdvancing(
                eventTime: AnalyticsListener.EventTime,
                playoutStartSystemTimeMs: Long,
            ) {
                PlaybackPerfTracer.onAudioFirstFrameOrAdvance()
            }
        })

        val favButton = CommandButton.Builder(CommandButton.ICON_HEART_UNFILLED)
            .setDisplayName("Favorite")
            .setSessionCommand(SessionCommand(CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
            .build()

        val callback = object : MediaLibrarySession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val base = super.onConnect(session, controller)
                val cmds = base.availableSessionCommands.buildUpon()
                    .add(SessionCommand(CMD_TOGGLE_FAVORITE, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(cmds)
                    .setCustomLayout(ImmutableList.of(favButton))
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                if (customCommand.customAction == CMD_TOGGLE_FAVORITE) {
                    CadencePlaybackBridge.onToggleFavorite?.invoke()
                    return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }

            // Android Auto & Wear OS MediaLibraryService browse tree
            override fun onGetLibraryRoot(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                params: LibraryParams?,
            ): ListenableFuture<LibraryResult<MediaItem>> {
                val root = MediaItem.Builder()
                    .setMediaId(AUTO_ROOT)
                    .setMediaMetadata(
                        MediaMetadata.Builder()
                            .setTitle("Cadence M3E")
                            .setIsBrowsable(true)
                            .setIsPlayable(false)
                            .build(),
                    )
                    .build()
                return Futures.immediateFuture(LibraryResult.ofItem(root, params))
            }

            override fun onGetChildren(
                session: MediaLibrarySession,
                browser: MediaSession.ControllerInfo,
                parentId: String,
                page: Int,
                pageSize: Int,
                params: LibraryParams?,
            ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
                val items = when (parentId) {
                    AUTO_ROOT -> listOf(
                        folderItem(AUTO_LIBRARY, "Library"),
                        folderItem(AUTO_FAVORITES, "Favorites"),
                        folderItem(AUTO_DOWNLOADS, "Offline Downloads"),
                    )
                    AUTO_LIBRARY -> CadencePlaybackBridge.librarySnapshot.take(40).map(::trackToMediaItem)
                    AUTO_FAVORITES -> CadencePlaybackBridge.favoritesSnapshot.take(40).map(::trackToMediaItem)
                    AUTO_DOWNLOADS -> CadencePlaybackBridge.downloadsSnapshot.take(40).map(::trackToMediaItem)
                    else -> emptyList()
                }
                return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
            }
        }

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, callback)
            .setCustomLayout(ImmutableList.of(favButton))
            .build()
    }

    private fun folderItem(id: String, title: String): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .build(),
        )
        .build()

    private fun trackToMediaItem(t: Track): MediaItem = MediaItem.Builder()
        .setMediaId(t.ytVideoId ?: t.id.toString())
        .setUri((t.contentUri ?: t.ytVideoId?.let { ytPlaceholderUri(it) }).orEmpty())
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(t.title)
                .setArtist(t.artist)
                .setAlbumTitle(t.album)
                .setArtworkUri(t.artUri?.toUri())
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .build(),
        )
        .build()

    private fun appleRuntime(): AppleMusicPlaybackRuntime {
        applePlaybackRuntime?.let { return it }
        val baseUrl = AppleMusicWrapperSettings.getBaseUrl(this)
        val client = AppleMusicWrapperClient(baseUrl)
        val repository = AppleMusicPlaybackRepository(client)
        return AppleMusicPlaybackRuntime(repository).also {
            appleWrapperClient = client
            applePlaybackRepository = repository
            applePlaybackRuntime = it
        }
    }

    @OptIn(UnstableApi::class)
    private fun resolveStream(spec: DataSpec): DataSpec {
        val appleId = AppleMusicPlaybackRepository.adamIdFromPlaceholder(spec.uri)
        if (appleId != null) {
            val playback = runBlocking(Dispatchers.IO) {
                applePlaybackRepository?.resolve(appleId)
                    ?: throw IOException("Apple Music Wrapper client is unavailable")
            }
            applePlaybackRuntime?.begin(appleId)
            Log.i(TAG, "Resolved Apple Music catalog item $appleId")
            return spec.withUri(playback.playlistUri)
        }

        if (spec.uri.host != YT_PLACEHOLDER_HOST) return spec
        applePlaybackRuntime?.clear()
        val videoId = spec.uri.getQueryParameter("v") ?: return spec
        val now = System.currentTimeMillis()
        val stream = streamCache[videoId]?.takeIf { it.expiresAtMs > now }
            ?: runBlocking(Dispatchers.IO) { InnerTube.resolveStream(videoId) }?.also {
                streamCache[videoId] = it
                Log.i(TAG, "Resolved YT Music $videoId via ${it.clientName}: ${it.mimeType} @ ${it.bitrate / 1000}kbps")
            }
            ?: throw IOException("Could not resolve YouTube Music stream for $videoId")

        return spec
            .withUri(stream.url.toUri())
            .withAdditionalHeaders(mapOf("User-Agent" to stream.userAgent))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaLibrarySession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        applePlaybackRuntime?.clear()
        appleWrapperClient?.close()
        applePlaybackRuntime = null
        applePlaybackRepository = null
        appleWrapperClient = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CadenceYT"
        const val YT_PLACEHOLDER_HOST = "music.youtube.com"
        const val CMD_TOGGLE_FAVORITE = "com.cadence.music.CMD_TOGGLE_FAVORITE"
        private const val AUTO_ROOT = "cadence_root"
        private const val AUTO_LIBRARY = "cadence_library"
        private const val AUTO_FAVORITES = "cadence_favorites"
        private const val AUTO_DOWNLOADS = "cadence_downloads"
        fun ytPlaceholderUri(videoId: String): String = "https://$YT_PLACEHOLDER_HOST/watch?v=$videoId"
    }
}
