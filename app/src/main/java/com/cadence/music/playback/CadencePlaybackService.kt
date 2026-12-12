package com.cadence.music.playback

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.cadence.music.applemusic.AppleMusicDataSource
import com.cadence.music.applemusic.AppleMusicPlaybackRepository
import com.cadence.music.applemusic.AppleMusicPlaybackRuntime
import com.cadence.music.applemusic.AppleMusicWrapperClient
import com.cadence.music.applemusic.AppleMusicWrapperSettings
import com.cadence.music.audio.dsp.CadenceDspProcessor
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.enes.innertube.InnerTube
import com.enes.innertube.models.StreamInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

class CadencePlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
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
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mediaItem?.mediaId?.startsWith("apple:") != true) {
                    playbackRuntime.clear()
                }
            }
        })

        mediaSession = MediaSession.Builder(this, player).build()
    }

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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        applePlaybackRuntime?.clear()
        appleWrapperClient?.close()
        applePlaybackRuntime = null
        applePlaybackRepository = null
        appleWrapperClient = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CadencePlayback"
        const val YT_PLACEHOLDER_HOST = "music.youtube.com"
        fun ytPlaceholderUri(videoId: String): String = "https://$YT_PLACEHOLDER_HOST/watch?v=$videoId"
    }
}
