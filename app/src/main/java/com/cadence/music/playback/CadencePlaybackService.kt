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
import android.os.Handler
import androidx.media3.common.MimeTypes
import androidx.media3.common.Timeline
import androidx.media3.datasource.TransferListener
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.CompositeMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import kotlinx.coroutines.CancellationException
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import android.net.Uri
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.SimpleBasePlayer
import com.cadence.music.applemusic.AppleMusicBridgeSnapshot
import com.cadence.music.applemusic.AppleMusicMediaBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import com.cadence.music.audio.dsp.CadenceDspProcessor
import kotlinx.coroutines.Dispatchers
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.media3.common.Tracks
import com.cadence.music.catalog.JioSaavnResolver
import com.cadence.music.catalog.LosslessAudioResolver
import com.cadence.music.model.Track
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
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
    private var exoPlayer: ExoPlayer? = null
    private var standbyExoPlayer: ExoPlayer? = null
    private var crossfadeJob: Job? = null
    private var sharedMediaSourceFactory: MediaSource.Factory? = null
    private var sharedAudioAttributes: AudioAttributes? = null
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

        val baseDataSourceFactory = DefaultDataSource.Factory(this, httpFactory)
        val fallbackMediaSourceFactory = DefaultMediaSourceFactory(baseDataSourceFactory)
        val mediaSourceFactory: MediaSource.Factory = ResolvingMediaSourceFactory(
            context = this,
            scope = serviceScope,
            fallbackFactory = fallbackMediaSourceFactory,
            resolveForVideoId = { videoId -> resolveStreamForVideoId(videoId) },
        )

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

        sharedMediaSourceFactory = mediaSourceFactory
        sharedAudioAttributes = audioAttributes

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exoPlayer = player

        val standbyDsp = CadenceDspProcessor()
        val standbyRenderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(standbyDsp))
                    .build()
            }
        }
        standbyExoPlayer = ExoPlayer.Builder(this, standbyRenderers)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, false)
            .build()

        player.skipSilenceEnabled = CadencePlaybackBridge.skipSilenceEnabled
        standbyExoPlayer?.skipSilenceEnabled = CadencePlaybackBridge.skipSilenceEnabled
        CadencePlaybackBridge.onApplySkipSilence = { enabled ->
            serviceScope.launch {
                exoPlayer?.skipSilenceEnabled = enabled
                standbyExoPlayer?.skipSilenceEnabled = enabled
            }
        }
        CadencePlaybackBridge.onCrossfadeToNext = { nextTrack, cfSec ->
            startDualPlayerCrossfade(nextTrack, cfSec)
        }
        val applePlayer = AppleMusicSessionPlayer(Looper.getMainLooper())
        appleSessionPlayer = applePlayer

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

            override fun onTracksChanged(tracks: Tracks) {
                val audioFmt = tracks.groups
                    .firstOrNull { it.type == C.TRACK_TYPE_AUDIO && it.isSelected }
                    ?.let { grp -> (0 until grp.length).firstOrNull { grp.isTrackSelected(it) }?.let { grp.getTrackFormat(it) } }
                if (audioFmt != null) {
                    val prev = CadencePlaybackBridge.audioStats.value
                    val bitDepth = when (audioFmt.pcmEncoding) {
                        C.ENCODING_PCM_8BIT -> 8
                        C.ENCODING_PCM_16BIT -> 16
                        C.ENCODING_PCM_24BIT -> 24
                        C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 32
                        else -> prev.bitDepth
                    }
                    val mime = audioFmt.sampleMimeType ?: prev.mimeType
                    val codec = audioFmt.codecs?.takeIf { it.isNotBlank() }
                        ?: mime.substringAfter('/').uppercase().ifBlank { prev.codec }
                    CadencePlaybackBridge.publishAudioStats(
                        prev.copy(
                            codec = codec,
                            mimeType = mime,
                            sampleRateHz = if (audioFmt.sampleRate > 0) audioFmt.sampleRate else prev.sampleRateHz,
                            bitDepth = if (bitDepth > 0) bitDepth else prev.bitDepth,
                            bitrateKbps = if (audioFmt.bitrate > 0) audioFmt.bitrate / 1000 else prev.bitrateKbps,
                            channels = if (audioFmt.channelCount > 0) audioFmt.channelCount else prev.channels,
                        ),
                    )
                }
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

        serviceScope.launch {
            AppleMusicMediaBridge.snapshot.collectLatest { snap ->
                val session = mediaLibrarySession ?: return@collectLatest
                if (snap.active) {
                    if (player.isPlaying) player.pause()
                    if (session.player !== applePlayer) session.setPlayer(applePlayer)
                    applePlayer.updateFromBridge(snap)
                    CadenceWidgetProvider.updateAll(this@CadencePlaybackService, snap.title, snap.artist, snap.isPlaying)
                } else {
                    if (session.player !== player) session.setPlayer(player)
                }
            }
        }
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

    private fun isWifiNetwork(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return true
        val net = cm.activeNetwork ?: return true
        val caps = cm.getNetworkCapabilities(net) ?: return true
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    @OptIn(UnstableApi::class)
    private suspend fun resolveStreamForVideoId(videoId: String): StreamInfo {
        val now = System.currentTimeMillis()
        val isWifi = isWifiNetwork()
        val networkLabel = if (isWifi) "Wi-Fi" else "Mobile Data"
        val qualityCeiling = if (isWifi) CadencePlaybackBridge.wifiAudioQuality else CadencePlaybackBridge.cellularAudioQuality
        val allowLossless = qualityCeiling == "LOSSLESS" && (CadencePlaybackBridge.qobuzLosslessEnabled || CadencePlaybackBridge.tidalLosslessEnabled)
        val useJioSaavn = CadencePlaybackBridge.jioSaavnEnabled && qualityCeiling != "NORMAL"
        val cacheKey = "${qualityCeiling}:${if (CadencePlaybackBridge.qobuzLosslessEnabled) 'q' else '-'}${if (CadencePlaybackBridge.tidalLosslessEnabled) 't' else '-'}${if (useJioSaavn) 'j' else '-'}:$videoId"
        val meta = CadencePlaybackBridge.trackMetadataByVideoId[videoId]
            ?: CadencePlaybackBridge.snapshot.value.track?.takeIf { it.ytVideoId == videoId }

        var resolvedBitDepth = 0
        var resolvedSampleRate = 0
        val stream = streamCache[cacheKey]?.takeIf { it.expiresAtMs > now }
            ?: run {
                val lossless = if (allowLossless && meta != null) {
                    LosslessAudioResolver.resolve(
                        cacheKey = videoId,
                        title = meta.title,
                        artist = meta.artist,
                        durationMs = meta.durationMs,
                        enableQobuz = CadencePlaybackBridge.qobuzLosslessEnabled,
                        enableTidal = CadencePlaybackBridge.tidalLosslessEnabled,
                    )
                } else {
                    null
                }
                if (lossless != null) {
                    resolvedBitDepth = lossless.second.bitDepth ?: 16
                    resolvedSampleRate = lossless.second.sampleRateHz ?: 44_100
                    lossless.first
                } else {
                    val saavn = if (useJioSaavn && meta != null) {
                        JioSaavnResolver.resolve(
                            cacheKey = videoId,
                            title = meta.title,
                            artist = meta.artist,
                            durationMs = meta.durationMs,
                        )
                    } else {
                        null
                    }
                    saavn ?: InnerTube.resolveStream(videoId)
                }
            }?.also {
                streamCache[cacheKey] = it
                Log.i(TAG, "Resolved $videoId via ${it.clientName}: ${it.mimeType} @ ${it.bitrate / 1000}kbps")
            }
            ?: throw IOException("Could not resolve stream for $videoId")

        val initialCodec = when {
            stream.mimeType.equals(MimeTypes.APPLICATION_MPD, ignoreCase = true) -> "FLAC (DASH)"
            else -> stream.mimeType.substringAfter('/').substringBefore(';').uppercase()
        }

        CadencePlaybackBridge.publishAudioStats(
            AudioStatsSnapshot(
                sourceLabel = stream.clientName,
                codec = initialCodec,
                mimeType = stream.mimeType,
                sampleRateHz = resolvedSampleRate,
                bitDepth = resolvedBitDepth,
                bitrateKbps = stream.bitrate / 1000,
                channels = 2,
                networkLabel = networkLabel,
                qualityCeiling = qualityCeiling,
            ),
        )

        return stream
    }

    @OptIn(UnstableApi::class)
    private class ResolvingMediaSourceFactory(
        private val context: Context,
        private val scope: CoroutineScope,
        private val fallbackFactory: MediaSource.Factory,
        private val resolveForVideoId: suspend (String) -> StreamInfo,
    ) : MediaSource.Factory {
        override fun setDrmSessionManagerProvider(
            drmSessionManagerProvider: DrmSessionManagerProvider,
        ): MediaSource.Factory {
            fallbackFactory.setDrmSessionManagerProvider(drmSessionManagerProvider)
            return this
        }

        override fun setLoadErrorHandlingPolicy(
            loadErrorHandlingPolicy: LoadErrorHandlingPolicy,
        ): MediaSource.Factory {
            fallbackFactory.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
            return this
        }

        override fun getSupportedTypes(): IntArray = fallbackFactory.supportedTypes

        override fun createMediaSource(mediaItem: MediaItem): MediaSource {
            val uri = mediaItem.localConfiguration?.uri
            val videoId = if (uri?.host == YT_PLACEHOLDER_HOST) uri.getQueryParameter("v") else null
            return if (videoId != null) {
                ResolvingStreamMediaSource(context, scope, mediaItem, videoId, resolveForVideoId)
            } else {
                fallbackFactory.createMediaSource(mediaItem)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private class ResolvingStreamMediaSource(
        private val context: Context,
        private val scope: CoroutineScope,
        private val originalItem: MediaItem,
        private val videoId: String,
        private val resolveForVideoId: suspend (String) -> StreamInfo,
    ) : CompositeMediaSource<Int>() {
        @Volatile private var childSource: MediaSource? = null
        @Volatile private var resolveError: IOException? = null
        @Volatile private var released: Boolean = false
        private var resolveJob: Job? = null

        override fun getMediaItem(): MediaItem = originalItem

        override fun prepareSourceInternal(mediaTransferListener: TransferListener?) {
            super.prepareSourceInternal(mediaTransferListener)
            released = false
            resolveError = null
            val playbackHandler = Handler(Looper.myLooper() ?: Looper.getMainLooper())
            resolveJob?.cancel()
            resolveJob = scope.launch(Dispatchers.IO) {
                try {
                    val stream = resolveForVideoId(videoId)
                    val httpFactory = DefaultHttpDataSource.Factory()
                        .setAllowCrossProtocolRedirects(true)
                        .setConnectTimeoutMs(15_000)
                        .setReadTimeoutMs(20_000)
                        .setUserAgent(stream.userAgent)
                    val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
                    val isDash = stream.mimeType.equals(MimeTypes.APPLICATION_MPD, ignoreCase = true) ||
                        stream.url.endsWith(".mpd", ignoreCase = true)
                    val resolvedItem = originalItem.buildUpon()
                        .setUri(stream.url.toUri())
                        .apply {
                            if (isDash) setMimeType(MimeTypes.APPLICATION_MPD)
                        }
                        .build()
                    val child: MediaSource = if (isDash) {
                        DashMediaSource.Factory(dataSourceFactory).createMediaSource(resolvedItem)
                    } else {
                        DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(resolvedItem)
                    }
                    playbackHandler.post {
                        if (!released) {
                            childSource = child
                            prepareChildSource(0, child)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    resolveError = (t as? IOException) ?: IOException(t.message ?: "Stream resolution failed", t)
                }
            }
        }

        override fun maybeThrowSourceInfoRefreshError() {
            resolveError?.let { throw it }
            super.maybeThrowSourceInfoRefreshError()
        }

        override fun onChildSourceInfoRefreshed(
            childSourceId: Int,
            mediaSource: MediaSource,
            newTimeline: Timeline,
        ) {
            refreshSourceInfo(newTimeline)
        }

        override fun createPeriod(
            id: MediaSource.MediaPeriodId,
            allocator: Allocator,
            startPositionUs: Long,
        ): MediaPeriod = requireNotNull(childSource).createPeriod(id, allocator, startPositionUs)

        override fun releasePeriod(mediaPeriod: MediaPeriod) {
            childSource?.releasePeriod(mediaPeriod)
        }

        override fun releaseSourceInternal() {
            released = true
            resolveJob?.cancel()
            resolveJob = null
            childSource = null
            super.releaseSourceInternal()
        }
    }

    /**
     * True dual-ExoPlayer overlap crossfade: pre-rolls [standbyExoPlayer] on [nextTrack],
     * applies an equal-power (cos/sin) volume ramp while both decoders play simultaneously,
     * then swaps [mediaLibrarySession] to the incoming player without a silence gap.
     */
    @OptIn(UnstableApi::class)
    private fun startDualPlayerCrossfade(nextTrack: Track, crossfadeSeconds: Int): Boolean {
        if (crossfadeSeconds <= 0) return false
        if (CadencePlaybackBridge.isBitPerfectUsbActive) return false
        if (nextTrack.isAppleMusicTrack) return false
        val outgoing = exoPlayer ?: return false
        val incoming = standbyExoPlayer ?: return false
        val session = mediaLibrarySession ?: return false
        if (session.player !== outgoing) return false
        if (crossfadeJob?.isActive == true) return false

        nextTrack.ytVideoId?.let { CadencePlaybackBridge.trackMetadataByVideoId[it] = nextTrack }
        val durationMs = (crossfadeSeconds * 1000L).coerceIn(1000L, 12_000L)

        crossfadeJob = serviceScope.launch {
            try {
                incoming.stop()
                incoming.clearMediaItems()
                incoming.setMediaItem(trackToMediaItem(nextTrack))
                incoming.volume = 0f
                incoming.prepare()
                incoming.playWhenReady = true

                // Wait briefly for incoming decoder to start buffering/playing before ramping
                val waitStart = SystemClock.elapsedRealtime()
                while (incoming.playbackState == Player.STATE_BUFFERING &&
                    SystemClock.elapsedRealtime() - waitStart < 2_500L
                ) {
                    delay(40L)
                }

                val steps = (durationMs / 50L).toInt().coerceAtLeast(10)
                val stepMs = durationMs / steps
                for (i in 1..steps) {
                    val t = i.toDouble() / steps.toDouble()
                    val outVol = cos(t * PI * 0.5).toFloat().coerceIn(0f, 1f)
                    val inVol = sin(t * PI * 0.5).toFloat().coerceIn(0f, 1f)
                    outgoing.volume = outVol
                    incoming.volume = inVol
                    delay(stepMs)
                }

                incoming.volume = 1f
                outgoing.pause()
                outgoing.stop()
                outgoing.clearMediaItems()
                outgoing.volume = 1f

                // Swap active & standby roles cleanly
                exoPlayer = incoming
                standbyExoPlayer = outgoing
                session.setPlayer(incoming)
                CadencePlaybackBridge.onCrossfadeCompleted?.invoke(nextTrack)
            } catch (t: Throwable) {
                Log.w(TAG, "Dual-player crossfade aborted: ${t.message}")
                runCatching {
                    outgoing.volume = 1f
                    incoming.stop()
                    incoming.clearMediaItems()
                    incoming.volume = 1f
                }
            }
        }
        return true
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    @OptIn(UnstableApi::class)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_ACTIVATE_APPLE_MUSIC) {
            val session = mediaLibrarySession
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

    override fun onTaskRemoved(rootIntent: Intent?) {
        val appleActive = AppleMusicMediaBridge.snapshot.value.let { it.active && it.isPlaying }
        if (appleActive) return
        val player = mediaLibrarySession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        mediaLibrarySession?.release()
        mediaLibrarySession = null
        crossfadeJob?.cancel()
        crossfadeJob = null
        CadencePlaybackBridge.onCrossfadeToNext = null
        exoPlayer?.release()
        exoPlayer = null
        standbyExoPlayer?.release()
        standbyExoPlayer = null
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
            if (playWhenReady) AppleMusicMediaBridge.commandHandler?.onPlay()
            else AppleMusicMediaBridge.commandHandler?.onPause()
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
                else -> if (positionMs != C.TIME_UNSET) {
                    AppleMusicMediaBridge.commandHandler?.onSeekTo(positionMs.coerceAtLeast(0L))
                }
            }
            return Futures.immediateVoidFuture()
        }
    }

    companion object {
        private const val TAG = "CadenceYT"
        const val ACTION_ACTIVATE_APPLE_MUSIC = "com.cadence.music.action.ACTIVATE_APPLE_MUSIC"
        const val YT_PLACEHOLDER_HOST = "music.youtube.com"
        const val CMD_TOGGLE_FAVORITE = "com.cadence.music.CMD_TOGGLE_FAVORITE"
        private const val AUTO_ROOT = "cadence_root"
        private const val AUTO_LIBRARY = "cadence_library"
        private const val AUTO_FAVORITES = "cadence_favorites"
        private const val AUTO_DOWNLOADS = "cadence_downloads"
        fun ytPlaceholderUri(videoId: String): String = "https://$YT_PLACEHOLDER_HOST/watch?v=$videoId"
    }
}
