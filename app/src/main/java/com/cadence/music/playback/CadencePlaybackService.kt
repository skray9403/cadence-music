package com.cadence.music.playback

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.cadence.music.applemusic.AppleMusicBridgeSnapshot
import com.cadence.music.applemusic.AppleMusicMediaBridge
import com.cadence.music.audio.dsp.CadenceDspProcessor
import com.enes.innertube.InnerTube
import com.enes.innertube.models.StreamInfo
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class CadencePlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private var appleSessionPlayer: AppleMusicSessionPlayer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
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
        val mediaSourceFactory = DefaultMediaSourceFactory(baseDataSourceFactory)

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
        exoPlayer = player

        val applePlayer = AppleMusicSessionPlayer(Looper.getMainLooper())
        appleSessionPlayer = applePlayer

        mediaSession = MediaSession.Builder(this, player).build()

        // Switch MediaSession between ExoPlayer and AppleMusicSessionPlayer automatically
        // so lock-screen, notification, Bluetooth AVRCP, and foreground lifecycle work
        // seamlessly for both local/YouTube and MusicKit WebView audio.
        serviceScope.launch {
            AppleMusicMediaBridge.snapshot.collectLatest { snap ->
                val session = mediaSession ?: return@collectLatest
                if (snap.active) {
                    if (player.isPlaying) {
                        player.pause()
                    }
                    if (session.player !== applePlayer) {
                        session.setPlayer(applePlayer)
                    }
                    applePlayer.updateFromBridge(snap)
                } else {
                    if (session.player !== player) {
                        session.setPlayer(player)
                    }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_ACTIVATE_APPLE_MUSIC) {
            val session = mediaSession
            val applePlayer = appleSessionPlayer
            if (session != null && applePlayer != null && AppleMusicMediaBridge.snapshot.value.active) {
                exoPlayer?.pause()
                if (session.player !== applePlayer) {
                    session.setPlayer(applePlayer)
                }
                applePlayer.updateFromBridge(AppleMusicMediaBridge.snapshot.value)
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    @OptIn(UnstableApi::class)
    private fun resolveStream(spec: DataSpec): DataSpec {
        if (spec.uri.host != YT_PLACEHOLDER_HOST) return spec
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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val appleActive = AppleMusicMediaBridge.snapshot.value.let { it.active && it.isPlaying }
        if (appleActive) return
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaSession?.release()
        mediaSession = null
        exoPlayer?.release()
        exoPlayer = null
        appleSessionPlayer?.release()
        appleSessionPlayer = null
        super.onDestroy()
    }

    @OptIn(UnstableApi::class)
    private class AppleMusicSessionPlayer(looper: Looper) : SimpleBasePlayer(looper) {
        private var currentSnap: AppleMusicBridgeSnapshot = AppleMusicBridgeSnapshot()

        fun updateFromBridge(snapshot: AppleMusicBridgeSnapshot) {
            currentSnap = snapshot
            invalidateState()
        }

        override fun getState(): State {
            val snap = currentSnap
            val commands = Player.Commands.Builder()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_STOP,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_GET_METADATA,
                    Player.COMMAND_GET_TIMELINE,
                )
                .build()

            val playbackState = when {
                !snap.active -> Player.STATE_IDLE
                snap.isBuffering -> Player.STATE_BUFFERING
                else -> Player.STATE_READY
            }

            val builder = State.Builder()
                .setAvailableCommands(commands)
                .setPlayWhenReady(snap.isPlaying, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                .setPlaybackState(playbackState)

            if (snap.active && snap.title.isNotBlank()) {
                val metadata = MediaMetadata.Builder()
                    .setTitle(snap.title)
                    .setArtist(snap.artist)
                    .setAlbumTitle(snap.album)
                    .setArtworkUri(snap.artworkUrl?.takeIf { it.isNotBlank() }?.let(Uri::parse))
                    .build()
                val mediaItem = MediaItem.Builder()
                    .setMediaId(snap.mediaId.ifBlank { "apple:current" })
                    .setMediaMetadata(metadata)
                    .build()
                val durationUs = if (snap.durationMs > 0L) snap.durationMs * 1000L else C.TIME_UNSET
                val itemData = MediaItemData.Builder(mediaItem.mediaId)
                    .setMediaItem(mediaItem)
                    .setMediaMetadata(metadata)
                    .setDurationUs(durationUs)
                    .setIsSeekable(snap.durationMs > 0L)
                    .build()
                builder
                    .setPlaylist(listOf(itemData))
                    .setCurrentMediaItemIndex(0)
                    .setContentPositionMs {
                        val base = snap.positionMs.coerceAtLeast(0L)
                        if (snap.isPlaying && snap.positionElapsedRealtimeMs > 0L) {
                            val elapsed = (SystemClock.elapsedRealtime() - snap.positionElapsedRealtimeMs)
                                .coerceAtLeast(0L)
                            val est = base + elapsed
                            if (snap.durationMs > 0L) est.coerceAtMost(snap.durationMs) else est
                        } else {
                            base
                        }
                    }
            }
            return builder.build()
        }

        override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
            if (playWhenReady) {
                AppleMusicMediaBridge.commandHandler?.onPlay()
            } else {
                AppleMusicMediaBridge.commandHandler?.onPause()
            }
            return Futures.immediateVoidFuture()
        }

        override fun handleStop(): ListenableFuture<*> {
            AppleMusicMediaBridge.commandHandler?.onStop()
            return Futures.immediateVoidFuture()
        }

        override fun handleSeek(
            mediaItemIndex: Int,
            positionMs: Long,
            seekCommand: @Player.Command Int,
        ): ListenableFuture<*> {
            when (seekCommand) {
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> AppleMusicMediaBridge.commandHandler?.onNext()
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> AppleMusicMediaBridge.commandHandler?.onPrevious()
                else -> {
                    if (positionMs != C.TIME_UNSET) {
                        AppleMusicMediaBridge.commandHandler?.onSeekTo(positionMs.coerceAtLeast(0L))
                    }
                }
            }
            return Futures.immediateVoidFuture()
        }
    }

    companion object {
        private const val TAG = "CadencePlayback"
        const val ACTION_ACTIVATE_APPLE_MUSIC = "com.cadence.music.action.ACTIVATE_APPLE_MUSIC"
        const val YT_PLACEHOLDER_HOST = "music.youtube.com"
        fun ytPlaceholderUri(videoId: String): String = "https://$YT_PLACEHOLDER_HOST/watch?v=$videoId"
    }
}
