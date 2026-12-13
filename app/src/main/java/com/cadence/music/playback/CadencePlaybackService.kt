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
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.DeviceInfo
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
import com.cadence.music.audio.dsp.CadenceDspProcessor
import com.cadence.music.audio.dsp.CadenceDspStore
import android.os.Handler
import android.os.Looper
import kotlin.math.pow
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
            resolveYouTubeStream(spec)
        }

        val dataSourceFactory = DefaultDataSource.Factory(this, resolvingHttpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        val dspProcessor = CadenceDspProcessor()
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(true)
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

        val sessionListeners = java.util.concurrent.CopyOnWriteArraySet<Player.Listener>()
        val mainHandler = Handler(Looper.getMainLooper())
        val remoteDeviceInfo = DeviceInfo.Builder(DeviceInfo.PLAYBACK_TYPE_REMOTE)
            .setMinVolume(0)
            .setMaxVolume(100)
            .build()

        val sessionPlayer = object : ForwardingPlayer(player) {
            private fun remoteState() = CadencePlaybackBridge.remoteCastState.value

            override fun addListener(listener: Player.Listener) {
                sessionListeners.add(listener)
                super.addListener(listener)
            }

            override fun removeListener(listener: Player.Listener) {
                sessionListeners.remove(listener)
                super.removeListener(listener)
            }

            override fun getAvailableCommands(): Player.Commands {
                val base = super.getAvailableCommands()
                val builder = base.buildUpon()
                if (CadencePlaybackBridge.onSkipNext != null) {
                    builder.add(Player.COMMAND_SEEK_TO_NEXT)
                    builder.add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                }
                if (CadencePlaybackBridge.onSkipPrevious != null) {
                    builder.add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    builder.add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                }
                if (remoteState().active) {
                    builder.add(Player.COMMAND_PLAY_PAUSE)
                    builder.add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
                    builder.add(Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS)
                    builder.add(Player.COMMAND_ADJUST_DEVICE_VOLUME_WITH_FLAGS)
                    builder.add(Player.COMMAND_GET_DEVICE_VOLUME)
                }
                return builder.build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                if (remoteState().active) {
                    when (command) {
                        Player.COMMAND_PLAY_PAUSE,
                        Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                        Player.COMMAND_SET_DEVICE_VOLUME_WITH_FLAGS,
                        Player.COMMAND_ADJUST_DEVICE_VOLUME_WITH_FLAGS,
                        Player.COMMAND_GET_DEVICE_VOLUME,
                        -> return true
                    }
                }
                return when (command) {
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    -> super.isCommandAvailable(command) || CadencePlaybackBridge.onSkipNext != null
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    -> super.isCommandAvailable(command) || CadencePlaybackBridge.onSkipPrevious != null
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun getPlaybackState(): Int =
                if (remoteState().active) Player.STATE_READY else super.getPlaybackState()

            override fun getPlayWhenReady(): Boolean =
                if (remoteState().active) remoteState().isPlaying else super.getPlayWhenReady()

            override fun isPlaying(): Boolean =
                if (remoteState().active) remoteState().isPlaying else super.isPlaying()

            override fun getCurrentPosition(): Long =
                if (remoteState().active) remoteState().positionMs else super.getCurrentPosition()

            override fun getDuration(): Long {
                val r = remoteState()
                return if (r.active && r.durationMs > 0L) r.durationMs else super.getDuration()
            }

            override fun getDeviceInfo(): DeviceInfo =
                if (remoteState().active) remoteDeviceInfo else super.getDeviceInfo()

            override fun getDeviceVolume(): Int =
                if (remoteState().active) (remoteState().volume * 100f).toInt().coerceIn(0, 100) else super.getDeviceVolume()

            override fun setDeviceVolume(volume: Int, flags: Int) {
                if (remoteState().active) {
                    CadencePlaybackBridge.onRemoteSetVolume?.invoke((volume.coerceIn(0, 100)) / 100f)
                } else {
                    super.setDeviceVolume(volume, flags)
                }
            }

            override fun increaseDeviceVolume(flags: Int) {
                if (remoteState().active) {
                    val next = (remoteState().volume + 0.08f).coerceIn(0f, 1f)
                    CadencePlaybackBridge.onRemoteSetVolume?.invoke(next)
                } else {
                    super.increaseDeviceVolume(flags)
                }
            }

            override fun decreaseDeviceVolume(flags: Int) {
                if (remoteState().active) {
                    val next = (remoteState().volume - 0.08f).coerceIn(0f, 1f)
                    CadencePlaybackBridge.onRemoteSetVolume?.invoke(next)
                } else {
                    super.decreaseDeviceVolume(flags)
                }
            }

            override fun play() {
                if (remoteState().active) {
                    CadencePlaybackBridge.onRemoteSetPlaying?.invoke(true)
                } else {
                    super.play()
                }
            }

            override fun pause() {
                if (remoteState().active) {
                    CadencePlaybackBridge.onRemoteSetPlaying?.invoke(false)
                } else {
                    super.pause()
                }
            }

            override fun setPlayWhenReady(playWhenReady: Boolean) {
                if (remoteState().active) {
                    CadencePlaybackBridge.onRemoteSetPlaying?.invoke(playWhenReady)
                } else {
                    super.setPlayWhenReady(playWhenReady)
                }
            }

            override fun seekTo(positionMs: Long) {
                if (remoteState().active) {
                    CadencePlaybackBridge.onRemoteSeekMs?.invoke(positionMs.coerceAtLeast(0L))
                } else {
                    super.seekTo(positionMs)
                }
            }

            override fun hasNextMediaItem(): Boolean =
                super.hasNextMediaItem() || CadencePlaybackBridge.onSkipNext != null

            override fun hasPreviousMediaItem(): Boolean =
                super.hasPreviousMediaItem() || CadencePlaybackBridge.onSkipPrevious != null

            override fun seekToNext() {
                CadencePlaybackBridge.onSkipNext?.invoke() ?: super.seekToNext()
            }

            override fun seekToNextMediaItem() {
                CadencePlaybackBridge.onSkipNext?.invoke() ?: super.seekToNextMediaItem()
            }

            override fun seekToPrevious() {
                if (currentPosition > 3_000L) {
                    seekTo(0L)
                } else {
                    CadencePlaybackBridge.onSkipPrevious?.invoke() ?: super.seekToPrevious()
                }
            }

            override fun seekToPreviousMediaItem() {
                CadencePlaybackBridge.onSkipPrevious?.invoke() ?: super.seekToPreviousMediaItem()
            }
        }

        var lastRemoteActive = false
        var lastRemotePlaying = false
        var lastRemoteVol = -1
        CadencePlaybackBridge.onRemoteCastStateChanged = { st ->
            mainHandler.post {
                val volInt = (st.volume * 100f).toInt().coerceIn(0, 100)
                if (st.active != lastRemoteActive) {
                    lastRemoteActive = st.active
                    val info = if (st.active) remoteDeviceInfo else player.deviceInfo
                    sessionListeners.forEach { l ->
                        l.onDeviceInfoChanged(info)
                        l.onAvailableCommandsChanged(sessionPlayer.availableCommands)
                        l.onPlaybackStateChanged(sessionPlayer.playbackState)
                        l.onPlayWhenReadyChanged(sessionPlayer.playWhenReady, Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE)
                        l.onIsPlayingChanged(sessionPlayer.isPlaying)
                    }
                } else if (st.active) {
                    if (st.isPlaying != lastRemotePlaying) {
                        sessionListeners.forEach { l ->
                            l.onPlayWhenReadyChanged(st.isPlaying, Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE)
                            l.onIsPlayingChanged(st.isPlaying)
                        }
                    }
                    if (volInt != lastRemoteVol) {
                        sessionListeners.forEach { l ->
                            l.onDeviceVolumeChanged(volInt, volInt == 0)
                        }
                    }
                }
                lastRemotePlaying = st.isPlaying
                lastRemoteVol = volInt
            }
        }

        mediaLibrarySession = MediaLibrarySession.Builder(this, sessionPlayer, callback)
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

    private val mainHandler = Handler(Looper.getMainLooper())

    private fun applyLoudnessGain(loudnessDb: Float?) {
        val enabled = CadenceDspStore.current().loudnessNormalizationEnabled
        val targetVolume = if (enabled && loudnessDb != null) {
            // YouTube loudnessDb is relative to -14 LUFS; target -16 LUFS to match Apple Sound Check
            val gainDb = (-2.0f - loudnessDb).coerceIn(-12.0f, 0.0f)
            10.0.pow(gainDb / 20.0).toFloat().coerceIn(0.15f, 1.0f)
        } else {
            1.0f
        }
        mainHandler.post {
            mediaLibrarySession?.player?.volume = targetVolume
        }
    }

    private fun formatStreamLabels(stream: com.enes.innertube.models.StreamInfo): Pair<String, String> {
        val kbps = (stream.bitrate / 1000).coerceAtLeast(1)
        val mime = stream.mimeType.lowercase()
        val isOpus = mime.contains("opus") || mime.contains("webm")
        val codec = if (isOpus) "Opus" else "AAC"
        val rate = if (isOpus) "48 kHz" else "44.1 kHz"
        val tier = if (stream.clientName.contains("Premium", ignoreCase = true)) " · Premium" else ""
        return "$codec ${kbps}k" to "$codec $kbps kbps ($rate$tier)"
    }

    @OptIn(UnstableApi::class)
    private fun resolveYouTubeStream(spec: DataSpec): DataSpec {
        if (spec.uri.host != YT_PLACEHOLDER_HOST) return spec
        val videoId = spec.uri.getQueryParameter("v") ?: return spec
        val now = System.currentTimeMillis()
        val preferAac = CadenceDspStore.current().preferAacOnBluetooth
        val cacheKey = "$videoId:$preferAac"
        val stream = streamCache[cacheKey]?.takeIf { it.expiresAtMs > now }
            ?: runBlocking {
                YtPremiumResolver.resolve(applicationContext, videoId, preferAac)
                    ?: InnerTube.resolveStream(videoId)
            }?.also {
                val cached = if (it.clientName.contains("Premium", ignoreCase = true)) {
                    it
                } else {
                    it.copy(expiresAtMs = minOf(it.expiresAtMs, now + 5 * 60_000L))
                }
                streamCache[cacheKey] = cached
                Log.i(TAG, "Resolved YT Music $videoId via ${it.clientName}: ${it.mimeType} @ ${it.bitrate / 1000}kbps (loudnessDb=${it.loudnessDb ?: YtPremiumResolver.loudnessCache[videoId]})")
            }
            ?: throw IOException("Could not resolve YouTube Music stream for $videoId")

        val loudnessDb = stream.loudnessDb ?: YtPremiumResolver.loudnessCache[videoId]
        val (shortLabel, detailLabel) = formatStreamLabels(stream)
        CadencePlaybackBridge.publishResolvedAudio(
            ResolvedAudioInfo(
                videoId = videoId,
                shortLabel = shortLabel,
                detailLabel = detailLabel,
                loudnessDb = loudnessDb,
            ),
        )
        applyLoudnessGain(loudnessDb)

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
        YtPremiumResolver.release()
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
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
