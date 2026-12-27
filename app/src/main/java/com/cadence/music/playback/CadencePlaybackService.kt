package com.cadence.music.playback

import com.cadence.music.audio.OutputMediumAnalyzer
import com.cadence.music.audio.OutputMediumKind

import android.content.Context
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Metadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.Timeline
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.dash.DashMediaSource
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.CompositeMediaSource
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaPeriod
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.upstream.Allocator
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import androidx.media3.session.CommandButton
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.cadence.music.applemusic.AppleMusicBridgeSnapshot
import com.cadence.music.applemusic.AppleMusicMediaBridge
import com.cadence.music.audio.dsp.CadenceDspProcessor
import com.cadence.music.catalog.JioSaavnResolver
import com.cadence.music.catalog.LosslessAudioResolver
import com.cadence.music.model.Track
import com.cadence.music.widget.CadenceWidgetProvider
import com.enes.innertube.InnerTube
import com.enes.innertube.models.StreamInfo
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

class CadencePlaybackService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private var exoPlayer: ExoPlayer? = null
    private var standbyExoPlayer: ExoPlayer? = null
    private var crossfadeJob: Job? = null
    private var seamlessUpgradeJob: Job? = null
    private var playPauseFadeJob: Job? = null
    private var sharedMediaSourceFactory: MediaSource.Factory? = null
    private var sharedAudioAttributes: AudioAttributes? = null
    private var appleSessionPlayer: AppleMusicSessionPlayer? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private data class PinnedStream(
        val info: StreamInfo,
        val pinnedAtMs: Long,
    )

    private val streamCache = ConcurrentHashMap<String, StreamInfo>()
    private val inFlightResolutions = ConcurrentHashMap<String, Deferred<StreamInfo>>()
    private val pinnedStreams = ConcurrentHashMap<String, PinnedStream>()
    private val pinEvictionEpoch = java.util.concurrent.atomic.AtomicLong(0L)
    private var preResolveJob: kotlinx.coroutines.Job? = null
    @Volatile private var lastPreResolvedVideoId: String? = null

    // Automatic error fallback ladder state (Qobuz -> Tidal -> JioSaavn -> InnerTube)
    private val failedProvidersByVideoId = ConcurrentHashMap<String, MutableSet<String>>()
    private val fallbackAttemptsByVideoId = ConcurrentHashMap<String, Int>()
    private val activeProviderByVideoId = ConcurrentHashMap<String, String>()
    private val streamLoudnessDbByVideoId = ConcurrentHashMap<String, Float>()
    private val upgradedVideoIds = ConcurrentHashMap.newKeySet<String>()

    // Loudness normalization & micro-fade state
    @Volatile private var currentTrackGainDb: Float? = null
    @Volatile private var currentAlbumGainDb: Float? = null
    @Volatile private var currentStreamLoudnessDb: Float? = null
    @Volatile private var sleepFadeMultiplier: Float = 1.0f

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        com.cadence.music.data.CadenceFeaturePrefs.ensureLoaded(this)
        OutputMediumAnalyzer.start(this)
        CadencePlaybackBridge.onPreResolveNextTrack = { track -> preResolveNextTrack(track) }
        CadencePlaybackBridge.onEvictStreamCache = { vid ->
            pinEvictionEpoch.incrementAndGet()
            streamCache.keys.removeIf { it.endsWith(":$vid") }
            pinnedStreams.keys.removeIf { it.contains(":$vid:") }
        }
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Initialize LRU disk cache (wired to smartCacheCapGb preference)
        getOrCreateAudioCache(this, CadencePlaybackBridge.smartCacheCapGb)

        val baseDataSourceFactory = buildDataSourceFactory(this, userAgent = null)
        val fallbackMediaSourceFactory = DefaultMediaSourceFactory(baseDataSourceFactory)
        val mediaSourceFactory: MediaSource.Factory = ResolvingMediaSourceFactory(
            context = this,
            scope = serviceScope,
            fallbackFactory = fallbackMediaSourceFactory,
            dataSourceFactoryProvider = { ua -> buildDataSourceFactory(this, ua) },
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
                    .setAudioProcessors(arrayOf(HiResSampleRateCapAudioProcessor(), dspProcessor))
                    .build()
            }
        }

        sharedMediaSourceFactory = mediaSourceFactory
        sharedAudioAttributes = audioAttributes

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(30_000, 120_000, 1_000, 2_500)
            .setBackBuffer(30_000, true)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setLoadControl(loadControl)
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
                    .setAudioProcessors(arrayOf(HiResSampleRateCapAudioProcessor(), standbyDsp))
                    .build()
            }
        }
        val standby = ExoPlayer.Builder(this, standbyRenderers)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, false)
            .build()
        standbyExoPlayer = standby

        attachPlayerListeners(player)
        attachPlayerListeners(standby)

        player.skipSilenceEnabled = CadencePlaybackBridge.skipSilenceEnabled
        standby.skipSilenceEnabled = CadencePlaybackBridge.skipSilenceEnabled
        CadencePlaybackBridge.onApplySkipSilence = { enabled ->
            serviceScope.launch {
                exoPlayer?.skipSilenceEnabled = enabled
                standbyExoPlayer?.skipSilenceEnabled = enabled
            }
        }
        CadencePlaybackBridge.onApplyNormalization = {
            serviceScope.launch { applyEffectiveVolume() }
        }
        CadencePlaybackBridge.onSetSleepFadeMultiplier = { mult ->
            serviceScope.launch {
                sleepFadeMultiplier = mult.coerceIn(0f, 1f)
                applyEffectiveVolume()
            }
        }
        CadencePlaybackBridge.onSmoothPlayPause = { shouldPlay ->
            smoothTogglePlayPause(shouldPlay)
        }
        CadencePlaybackBridge.onCrossfadeToNext = { nextTrack, cfSec ->
            startDualPlayerCrossfade(nextTrack, cfSec)
        }
        val applePlayer = AppleMusicSessionPlayer(Looper.getMainLooper())
        appleSessionPlayer = applePlayer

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
                val activeExo = exoPlayer
                if (snap.active) {
                    if (activeExo?.isPlaying == true) activeExo.pause()
                    if (session.player !== applePlayer) session.setPlayer(applePlayer)
                    applePlayer.updateFromBridge(snap)
                    CadenceWidgetProvider.updateAll(this@CadencePlaybackService, snap.title, snap.artist, snap.isPlaying)
                } else {
                    if (activeExo != null && session.player !== activeExo) session.setPlayer(activeExo)
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun attachPlayerListeners(target: ExoPlayer) {
        target.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (target !== exoPlayer) return
                PlaybackPerfTracer.onIsPlayingChanged(isPlaying)
                if (isPlaying) {
                    PlaybackPerfTracer.onAudioFirstFrameOrAdvance()
                    extractVideoId(target.currentMediaItem)?.let { vid ->
                        fallbackAttemptsByVideoId.remove(vid)
                    }
                }
                val snap = CadencePlaybackBridge.snapshot.value
                CadenceWidgetProvider.updateAll(this@CadencePlaybackService, snap.track?.title, snap.track?.artist, isPlaying)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (target !== exoPlayer) return
                PlaybackPerfTracer.onBufferingChanged(playbackState == Player.STATE_BUFFERING)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (target !== exoPlayer) return
                seamlessUpgradeJob?.cancel()
                seamlessUpgradeJob = null
                currentTrackGainDb = null
                currentAlbumGainDb = null
                val vid = extractVideoId(mediaItem)
                currentStreamLoudnessDb = vid?.let { streamLoudnessDbByVideoId[it] }
                applyEffectiveVolume()
            }

            override fun onMetadata(metadata: Metadata) {
                if (target !== exoPlayer) return
                var updated = false
                for (i in 0 until metadata.length()) {
                    when (val entry = metadata.get(i)) {
                        is VorbisComment -> {
                            val k = entry.key.uppercase()
                            val v = entry.value
                            when (k) {
                                "REPLAYGAIN_TRACK_GAIN" -> parseGainDb(v)?.let { currentTrackGainDb = it; updated = true }
                                "REPLAYGAIN_ALBUM_GAIN" -> parseGainDb(v)?.let { currentAlbumGainDb = it; updated = true }
                                "R128_TRACK_GAIN" -> v.trim().toIntOrNull()?.let { currentTrackGainDb = it / 256f; updated = true }
                                "R128_ALBUM_GAIN" -> v.trim().toIntOrNull()?.let { currentAlbumGainDb = it / 256f; updated = true }
                            }
                        }
                        is TextInformationFrame -> {
                            if (entry.id.equals("TXXX", ignoreCase = true)) {
                                val desc = entry.description?.uppercase().orEmpty()
                                val raw = entry.values.firstOrNull().orEmpty()
                                when (desc) {
                                    "REPLAYGAIN_TRACK_GAIN" -> parseGainDb(raw)?.let { currentTrackGainDb = it; updated = true }
                                    "REPLAYGAIN_ALBUM_GAIN" -> parseGainDb(raw)?.let { currentAlbumGainDb = it; updated = true }
                                }
                            }
                        }
                    }
                }
                if (updated) applyEffectiveVolume()
            }

            override fun onPlayerError(error: PlaybackException) {
                if (target !== exoPlayer) return
                val item = target.currentMediaItem ?: return
                val videoId = extractVideoId(item) ?: return
                val attempts = fallbackAttemptsByVideoId.merge(videoId, 1, Int::plus) ?: 1
                if (attempts > MAX_FALLBACK_ATTEMPTS) {
                    Log.e(TAG, "Playback error on $videoId after $MAX_FALLBACK_ATTEMPTS fallbacks: ${error.errorCodeName}")
                    return
                }
                val failedProvider = activeProviderByVideoId[videoId]
                if (failedProvider != null) {
                    failedProvidersByVideoId
                        .computeIfAbsent(videoId) { ConcurrentHashMap.newKeySet() }
                        .add(failedProvider)
                    if (failedProvider == PROVIDER_QOBUZ || failedProvider == PROVIDER_TIDAL) {
                        LosslessAudioResolver.evict(videoId, failedProvider)
                    }
                }
                // Evict stale streamCache and pinned stream entries for this track
                val suffix = ":$videoId"
                streamCache.keys.removeIf { it.endsWith(suffix) }
                pinEvictionEpoch.incrementAndGet()
                pinnedStreams.keys.removeIf { it.contains(":$videoId:") }
                seamlessUpgradeJob?.cancel()
                seamlessUpgradeJob = null

                val resumePos = target.currentPosition.coerceAtLeast(0L)
                val wasPlaying = target.playWhenReady
                Log.w(
                    TAG,
                    "Playback error on $videoId (provider=$failedProvider, ${error.errorCodeName}) -> automatic fallback $attempts/$MAX_FALLBACK_ATTEMPTS at ${resumePos}ms",
                )
                serviceScope.launch {
                    runCatching {
                        target.setMediaItem(item, resumePos)
                        target.prepare()
                        target.playWhenReady = wasPlaying
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                if (target !== exoPlayer) return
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
                    val (_, normLabel) = computeNormalization()
                    val finalSampleRate = if (audioFmt.sampleRate > 0) audioFmt.sampleRate else prev.sampleRateHz
                    val finalBitDepth = if (bitDepth > 0) bitDepth else prev.bitDepth
                    val finalChannels = if (audioFmt.channelCount > 0) audioFmt.channelCount else prev.channels
                    val isLosslessFmt = codec.contains("FLAC", ignoreCase = true) ||
                        codec.contains("ALAC", ignoreCase = true) ||
                        codec.contains("WAV", ignoreCase = true) ||
                        codec.contains("PCM", ignoreCase = true) ||
                        mime.contains("flac", ignoreCase = true) ||
                        mime.contains("alac", ignoreCase = true) ||
                        mime.contains("wav", ignoreCase = true)
                    val decodedPcmKbps = if (isLosslessFmt && finalSampleRate > 0 && finalBitDepth > 0) {
                        ((finalSampleRate.toLong() * finalBitDepth.toLong() * finalChannels.coerceAtLeast(2).toLong()) / 1000L).toInt()
                    } else {
                        0
                    }
                    val reportedBitrateKbps = when {
                        decodedPcmKbps > 0 -> decodedPcmKbps
                        audioFmt.bitrate > 0 -> audioFmt.bitrate / 1000
                        else -> prev.bitrateKbps
                    }
                    CadencePlaybackBridge.publishAudioStats(
                        prev.copy(
                            codec = codec,
                            mimeType = mime,
                            sampleRateHz = finalSampleRate,
                            bitDepth = finalBitDepth,
                            bitrateKbps = reportedBitrateKbps,
                            channels = finalChannels,
                            normalizationLabel = normLabel,
                        ),
                    )
                }
            }
        })
        target.addAnalyticsListener(object : AnalyticsListener {
            override fun onAudioUnderrun(
                eventTime: AnalyticsListener.EventTime,
                bufferSize: Int,
                bufferSizeMs: Long,
                elapsedSinceLastFeedMs: Long,
            ) {
                if (target === exoPlayer) PlaybackPerfTracer.onAudioUnderrun()
            }

            override fun onAudioPositionAdvancing(
                eventTime: AnalyticsListener.EventTime,
                playoutStartSystemTimeMs: Long,
            ) {
                if (target === exoPlayer) PlaybackPerfTracer.onAudioFirstFrameOrAdvance()
            }
        })
    }

    private fun extractVideoId(item: MediaItem?): String? {
        if (item == null) return null
        val uri = item.localConfiguration?.uri
        if (uri?.host == YT_PLACEHOLDER_HOST) {
            return uri.getQueryParameter("v")?.takeIf { it.isNotBlank() }
        }
        return item.mediaId.takeIf { it.isNotBlank() && it.length == 11 && !it.contains(':') }
    }

    private fun parseGainDb(raw: String): Float? {
        val cleaned = raw.trim().removeSuffix("dB").removeSuffix("db").removeSuffix("DB").trim()
        return cleaned.toFloatOrNull()
    }

    private fun isOutputPhoneSpeaker(): Boolean {
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val outputs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val hasExternal = outputs.any { dev ->
            when (dev.type) {
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_USB_DEVICE,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_HDMI,
                AudioDeviceInfo.TYPE_LINE_ANALOG,
                AudioDeviceInfo.TYPE_LINE_DIGITAL,
                -> true
                else -> false
            }
        }
        return !hasExternal
    }

    private fun computeNormalization(): Pair<Float, String> {
        val mode = CadencePlaybackBridge.replayGainMode.uppercase()
        if (mode == "OFF") return 0f to "Off"
        if (CadencePlaybackBridge.isBitPerfectUsbActive) return 0f to "Bypassed (Bit-Perfect)"
        if (CadencePlaybackBridge.disableNormalizationOnSpeaker && isOutputPhoneSpeaker()) {
            return 0f to "Bypassed (Speaker)"
        }
        val trackDb = currentTrackGainDb ?: currentStreamLoudnessDb?.let { -it }
        val albumDb = currentAlbumGainDb
        val rawDb = when (mode) {
            "TRACK" -> trackDb ?: albumDb
            "ALBUM" -> albumDb ?: trackDb
            "SMART" -> if (!CadencePlaybackBridge.isShuffleEnabled && albumDb != null) albumDb else (trackDb ?: albumDb)
            else -> null
        } ?: return 0f to "Standby ($mode)"
        // Attenuation-only headroom protection (like Apple Sound Check / YouTube Music) to prevent clipping
        val clampedDb = rawDb.coerceIn(-12.0f, 0.0f)
        return clampedDb to "${"%+.1f".format(clampedDb)} dB ($mode)"
    }

    private fun baseTargetVolume(): Float {
        val (gainDb, _) = computeNormalization()
        val normLin = if (gainDb < -0.05f) {
            10.0.pow(gainDb / 20.0).toFloat().coerceIn(0.15f, 1.0f)
        } else {
            1.0f
        }
        return (normLin * sleepFadeMultiplier).coerceIn(0f, 1.0f)
    }

    private fun applyEffectiveVolume() {
        val (_, normLabel) = computeNormalization()
        val prev = CadencePlaybackBridge.audioStats.value
        if (prev.normalizationLabel != normLabel) {
            CadencePlaybackBridge.publishAudioStats(prev.copy(normalizationLabel = normLabel))
        }
        if (crossfadeJob?.isActive == true || playPauseFadeJob?.isActive == true) return
        exoPlayer?.volume = baseTargetVolume()
    }

    private fun smoothTogglePlayPause(shouldPlay: Boolean): Boolean {
        if (!CadencePlaybackBridge.fadeOnPlayPause || CadencePlaybackBridge.isBitPerfectUsbActive) {
            return false
        }
        val player = exoPlayer ?: return false
        playPauseFadeJob?.cancel()
        val targetVol = baseTargetVolume()
        playPauseFadeJob = serviceScope.launch {
            try {
                if (shouldPlay) {
                    player.volume = 0f
                    player.play()
                    val steps = 9
                    for (i in 1..steps) {
                        player.volume = targetVol * (i.toFloat() / steps)
                        delay(20L)
                    }
                    player.volume = targetVol
                } else {
                    val startVol = player.volume.coerceIn(0f, targetVol.coerceAtLeast(0.01f))
                    val steps = 9
                    for (i in 1..steps) {
                        player.volume = startVol * (1f - i.toFloat() / steps)
                        delay(20L)
                    }
                    player.pause()
                    player.volume = targetVol
                }
            } finally {
                if (playPauseFadeJob?.isActive != true) {
                    player.volume = baseTargetVolume()
                }
            }
        }
        return true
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
    private fun buildDataSourceFactory(context: Context, userAgent: String?): DataSource.Factory {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .apply {
                if (!userAgent.isNullOrBlank()) setUserAgent(userAgent)
            }
        val capGb = CadencePlaybackBridge.smartCacheCapGb
        val cache = if (capGb > 0) getOrCreateAudioCache(context, capGb) else null
        return if (cache != null) {
            val cacheFactory = CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(httpFactory)
                .setCacheWriteDataSinkFactory(
                    CacheDataSink.Factory()
                        .setCache(cache)
                        .setFragmentSize(2L * 1024L * 1024L),
                )
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
            DefaultDataSource.Factory(context, cacheFactory)
        } else {
            DefaultDataSource.Factory(context, httpFactory)
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun resolveStreamForVideoId(videoId: String): StreamInfo {
        val now = System.currentTimeMillis()
        val isWifi = isWifiNetwork()
        val networkLabel = if (isWifi) "Wi-Fi" else "Mobile Data"
        val baseCeiling = if (isWifi) CadencePlaybackBridge.wifiAudioQuality else CadencePlaybackBridge.cellularAudioQuality
        val medium = OutputMediumAnalyzer.refresh(this)
        val preferredSource = CadencePlaybackBridge.preferredSourceByVideoId[videoId]
        val qualityCeiling = when {
            preferredSource == "tidal" || preferredSource == "qobuz" -> "LOSSLESS"
            preferredSource == "jiosaavn" || preferredSource == "youtube" -> "HIGH"
            medium.kind == OutputMediumKind.USB_DAC || medium.kind == OutputMediumKind.WIRED_ANALOG -> "LOSSLESS"
            medium.kind == OutputMediumKind.BT_HI_RES -> if (baseCeiling == "NORMAL") "HIGH" else "LOSSLESS"
            medium.kind == OutputMediumKind.BT_SBC || medium.kind == OutputMediumKind.BT_AAC -> "HIGH"
            else -> baseCeiling
        }
        val failed = failedProvidersByVideoId[videoId].orEmpty()

        val qobuzAllowed = when (preferredSource) {
            "qobuz" -> PROVIDER_QOBUZ !in failed
            "tidal", "jiosaavn", "youtube" -> false
            else -> CadencePlaybackBridge.qobuzLosslessEnabled && PROVIDER_QOBUZ !in failed
        }
        val tidalAllowed = when (preferredSource) {
            "tidal" -> PROVIDER_TIDAL !in failed
            "qobuz", "jiosaavn", "youtube" -> false
            else -> CadencePlaybackBridge.tidalLosslessEnabled && PROVIDER_TIDAL !in failed
        }
        val allowLossless = qualityCeiling == "LOSSLESS" && (qobuzAllowed || tidalAllowed)
        val useJioSaavn = when (preferredSource) {
            "jiosaavn" -> PROVIDER_JIOSAAVN !in failed
            "youtube" -> false
            else -> CadencePlaybackBridge.jioSaavnEnabled && qualityCeiling != "NORMAL" && PROVIDER_JIOSAAVN !in failed
        }

        val meta = CadencePlaybackBridge.trackMetadataByVideoId[videoId]
            ?: CadencePlaybackBridge.snapshot.value.track?.takeIf { it.ytVideoId == videoId }

        val waitForBest = com.cadence.music.data.CadenceFeaturePrefs.waitForBestSource.value
        val seamlessFastStart = !waitForBest &&
            preferredSource == null &&
            allowLossless &&
            CadencePlaybackBridge.seamlessQualityUpgrade &&
            !CadencePlaybackBridge.isBitPerfectUsbActive &&
            medium.kind != OutputMediumKind.USB_DAC &&
            videoId !in upgradedVideoIds &&
            meta != null &&
            !LosslessAudioResolver.hasCached(videoId, qobuzAllowed, tidalAllowed)

        val cacheKey = "${preferredSource ?: "auto"}:${qualityCeiling}:${if (qobuzAllowed && !seamlessFastStart) 'q' else '-'}${if (tidalAllowed && !seamlessFastStart) 't' else '-'}${if (useJioSaavn) 'j' else '-'}:$videoId"
        val pinKey = "${preferredSource ?: "auto"}:$videoId:$qualityCeiling"

        // Return pinned stream for this track+ceiling if still valid (prevents mid-track container switching on cache miss)
        pinnedStreams[pinKey]?.takeIf {
            (now - it.pinnedAtMs) < 20L * 60L * 1000L && it.info.expiresAtMs > now
        }?.let { pinned ->
            return pinned.info
        }

        // Singleflight coalescing: share in-flight resolution for concurrent requests of the same cacheKey
        inFlightResolutions[cacheKey]?.let { existing ->
            return existing.await()
        }

        val deferred = serviceScope.async(Dispatchers.IO) {
            resolveStreamUncached(
                videoId = videoId,
                now = now,
                networkLabel = networkLabel,
                preferredSource = preferredSource,
                qualityCeiling = qualityCeiling,
                failed = failed,
                qobuzAllowed = qobuzAllowed,
                tidalAllowed = tidalAllowed,
                allowLossless = allowLossless,
                useJioSaavn = useJioSaavn,
                meta = meta,
                seamlessFastStart = seamlessFastStart,
                cacheKey = cacheKey,
                pinKey = pinKey,
            )
        }
        val winner = inFlightResolutions.putIfAbsent(cacheKey, deferred)
        if (winner != null) {
            deferred.cancel()
            return winner.await()
        }
        return try {
            deferred.await()
        } finally {
            inFlightResolutions.remove(cacheKey, deferred)
        }
    }

    @OptIn(UnstableApi::class)
    private suspend fun resolveStreamUncached(
        videoId: String,
        now: Long,
        networkLabel: String,
        preferredSource: String?,
        qualityCeiling: String,
        failed: Set<String>,
        qobuzAllowed: Boolean,
        tidalAllowed: Boolean,
        allowLossless: Boolean,
        useJioSaavn: Boolean,
        meta: Track?,
        seamlessFastStart: Boolean,
        cacheKey: String,
        pinKey: String,
    ): StreamInfo {
        val resolveEpoch = pinEvictionEpoch.get()
        var resolvedBitDepth = 0
        var resolvedSampleRate = 0
        var resolvedProvider = PROVIDER_INNERTUBE

        AudioSourceModulePrefs.ensureLoaded(this)
        val pluggableRequest = if (preferredSource == null && meta != null) {
            AudioSourceRequest(
                cacheKey = videoId,
                title = meta.title,
                artist = meta.artist,
                album = meta.album,
                durationMs = meta.durationMs,
                qualityCeiling = qualityCeiling,
                failedProviderIds = failed,
            )
        } else {
            null
        }

        val defaultMusicOrder = listOf(
            "Local Hi-Res",
            "OpenSubsonic",
            "Tidal Lossless",
            "Qobuz Hi-Res",
            "JioSaavn (320k)",
            "YouTube Music (Fallback)",
        )
        val savedMusicOrder = runCatching {
            getSharedPreferences("apple_ui_source_prefs", android.content.Context.MODE_PRIVATE)
                .getString("music_source_order", null)
                ?.split("|")
                ?.filter { it.isNotBlank() && it in defaultMusicOrder }
                ?.distinct()
        }.getOrNull().orEmpty()
        val effectiveMusicOrder = if (savedMusicOrder.isEmpty()) {
            defaultMusicOrder
        } else {
            val nonFallback = (savedMusicOrder + defaultMusicOrder.filter { it !in savedMusicOrder })
                .filter { it != "YouTube Music (Fallback)" }
            nonFallback + "YouTube Music (Fallback)"
        }

        val stream = streamCache[cacheKey]?.takeIf { it.expiresAtMs > now }
            ?: run {
                val qobuzReady = qobuzAllowed && (preferredSource == "qobuz" || !SourceHealthTracker.isInCooldown(PROVIDER_QOBUZ))
                val tidalReady = tidalAllowed && (preferredSource == "tidal" || !SourceHealthTracker.isInCooldown(PROVIDER_TIDAL))
                val saavnReady = useJioSaavn && (preferredSource == "jiosaavn" || !SourceHealthTracker.isInCooldown(PROVIDER_JIOSAAVN))

                var picked: StreamInfo? = null
                for (sourceLabel in effectiveMusicOrder) {
                    if (picked != null) break
                    when (sourceLabel) {
                        "Local Hi-Res" -> {
                            if (pluggableRequest != null) {
                                val localHit = AudioSourceResolverRegistry.resolveSingle(
                                    providerId = LocalHiResSourceResolver.id,
                                    request = pluggableRequest,
                                )
                                if (localHit != null) {
                                    resolvedBitDepth = localHit.bitDepth
                                    resolvedSampleRate = localHit.sampleRateHz
                                    resolvedProvider = localHit.providerId
                                    picked = localHit.stream
                                }
                            }
                        }
                        "OpenSubsonic" -> {
                            if (pluggableRequest != null) {
                                val subHit = AudioSourceResolverRegistry.resolveSingle(
                                    providerId = OpenSubsonicSourceResolver.id,
                                    request = pluggableRequest,
                                )
                                if (subHit != null) {
                                    resolvedBitDepth = subHit.bitDepth
                                    resolvedSampleRate = subHit.sampleRateHz
                                    resolvedProvider = subHit.providerId
                                    picked = subHit.stream
                                }
                            }
                        }
                        "Tidal Lossless" -> {
                            if (allowLossless && !seamlessFastStart && meta != null && tidalReady) {
                                val tStart = System.currentTimeMillis()
                                val tidalHit = kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                                    LosslessAudioResolver.resolve(
                                        cacheKey = videoId,
                                        title = meta.title,
                                        artist = meta.artist,
                                        durationMs = meta.durationMs,
                                        enableQobuz = false,
                                        enableTidal = true,
                                    )
                                }
                                val tElapsed = System.currentTimeMillis() - tStart
                                if (tidalHit != null) {
                                    resolvedBitDepth = tidalHit.second.bitDepth ?: 16
                                    resolvedSampleRate = tidalHit.second.sampleRateHz ?: 44_100
                                    resolvedProvider = PROVIDER_TIDAL
                                    SourceHealthTracker.recordSuccess(PROVIDER_TIDAL, "Tidal", tElapsed)
                                    picked = tidalHit.first
                                } else if (tElapsed >= 11_500L) {
                                    SourceHealthTracker.recordFailure(PROVIDER_TIDAL, "Tidal", tElapsed, "Timeout")
                                }
                            }
                        }
                        "Qobuz Hi-Res" -> {
                            if (allowLossless && !seamlessFastStart && meta != null && qobuzReady) {
                                val qStart = System.currentTimeMillis()
                                val qobuzHit = kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                                    LosslessAudioResolver.resolve(
                                        cacheKey = videoId,
                                        title = meta.title,
                                        artist = meta.artist,
                                        durationMs = meta.durationMs,
                                        enableQobuz = true,
                                        enableTidal = false,
                                    )
                                }
                                val qElapsed = System.currentTimeMillis() - qStart
                                if (qobuzHit != null) {
                                    resolvedBitDepth = qobuzHit.second.bitDepth ?: 16
                                    resolvedSampleRate = qobuzHit.second.sampleRateHz ?: 44_100
                                    resolvedProvider = PROVIDER_QOBUZ
                                    SourceHealthTracker.recordSuccess(PROVIDER_QOBUZ, "Qobuz", qElapsed)
                                    picked = qobuzHit.first
                                } else if (qElapsed >= 11_500L) {
                                    SourceHealthTracker.recordFailure(PROVIDER_QOBUZ, "Qobuz", qElapsed, "Timeout")
                                }
                            }
                        }
                        "JioSaavn (320k)" -> {
                            if (saavnReady && meta != null) {
                                val saavnStart = System.currentTimeMillis()
                                val saavn = JioSaavnResolver.resolve(
                                    cacheKey = videoId,
                                    title = meta.title,
                                    artist = meta.artist,
                                    durationMs = meta.durationMs,
                                )
                                if (saavn != null) {
                                    resolvedProvider = PROVIDER_JIOSAAVN
                                    SourceHealthTracker.recordSuccess(PROVIDER_JIOSAAVN, "JioSaavn", System.currentTimeMillis() - saavnStart)
                                    picked = saavn
                                }
                            }
                        }
                        "YouTube Music (Fallback)" -> {
                            val ytStart = System.currentTimeMillis()
                            resolvedProvider = PROVIDER_INNERTUBE
                            picked = InnerTube.resolveStream(videoId)?.also {
                                SourceHealthTracker.recordSuccess(PROVIDER_INNERTUBE, "YouTube Music", System.currentTimeMillis() - ytStart)
                            } ?: run {
                                SourceHealthTracker.recordFailure(PROVIDER_INNERTUBE, "YouTube Music", System.currentTimeMillis() - ytStart, "Resolve failed")
                                null
                            }
                        }
                    }
                }
                picked
            }?.also {
                streamCache[cacheKey] = it
                activeProviderByVideoId[videoId] = when {
                    it.clientName.startsWith("Qobuz", ignoreCase = true) -> PROVIDER_QOBUZ
                    it.clientName.startsWith("Tidal", ignoreCase = true) -> PROVIDER_TIDAL
                    it.clientName.startsWith("JioSaavn", ignoreCase = true) -> PROVIDER_JIOSAAVN
                    else -> resolvedProvider
                }
                it.loudnessDb?.let { ldb ->
                    streamLoudnessDbByVideoId[videoId] = ldb
                    currentStreamLoudnessDb = ldb
                }
                Log.i(TAG, "Resolved $videoId via ${it.clientName}: ${it.mimeType} @ ${it.bitrate / 1000}kbps")
            }
            ?: throw IOException("Could not resolve stream for $videoId")

        val initialCodec = when {
            stream.mimeType.equals(MimeTypes.APPLICATION_MPD, ignoreCase = true) -> "FLAC (DASH)"
            else -> stream.mimeType.substringAfter('/').substringBefore(';').uppercase()
        }
        val (_, normLabel) = computeNormalization()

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
                normalizationLabel = normLabel,
            ),
        )
        serviceScope.launch { applyEffectiveVolume() }

        if (seamlessFastStart && meta != null) {
            scheduleSeamlessLosslessUpgrade(
                videoId = videoId,
                meta = meta,
                qobuzAllowed = qobuzAllowed,
                tidalAllowed = tidalAllowed,
                networkLabel = networkLabel,
                qualityCeiling = qualityCeiling,
            )
        }

        if (!seamlessFastStart && pinEvictionEpoch.get() == resolveEpoch) {
            if (pinnedStreams.size >= 128) {
                val oldestKey = pinnedStreams.entries.minByOrNull { it.value.pinnedAtMs }?.key
                if (oldestKey != null) pinnedStreams.remove(oldestKey)
            }
            pinnedStreams[pinKey] = PinnedStream(info = stream, pinnedAtMs = System.currentTimeMillis())
        }

        return stream
    }

    /**
     * Resolves Qobuz/Tidal lossless in the background while the fast stream (JioSaavn/InnerTube)
     * plays immediately, then hands off seamlessly at the exact matching position via standbyExoPlayer.
     */
    @OptIn(UnstableApi::class)
    private fun scheduleSeamlessLosslessUpgrade(
        videoId: String,
        meta: Track,
        qobuzAllowed: Boolean,
        tidalAllowed: Boolean,
        networkLabel: String,
        qualityCeiling: String,
    ) {
        seamlessUpgradeJob?.cancel()
        seamlessUpgradeJob = serviceScope.launch(Dispatchers.IO) {
            val lossless = runCatching {
                LosslessAudioResolver.resolve(
                    cacheKey = videoId,
                    title = meta.title,
                    artist = meta.artist,
                    durationMs = meta.durationMs,
                    enableQobuz = qobuzAllowed,
                    enableTidal = tidalAllowed,
                )
            }.getOrNull() ?: return@launch

            val (losslessStream, losslessMeta) = lossless
            withContext(Dispatchers.Main.immediate) {
                val outgoing = exoPlayer ?: return@withContext
                val incoming = standbyExoPlayer ?: return@withContext
                val session = mediaLibrarySession ?: return@withContext
                if (session.player !== outgoing) return@withContext
                if (crossfadeJob?.isActive == true) return@withContext
                if (CadencePlaybackBridge.isBitPerfectUsbActive) return@withContext
                if (extractVideoId(outgoing.currentMediaItem) != videoId) return@withContext

                try {
                    val dataSourceFactory = buildDataSourceFactory(this@CadencePlaybackService, losslessStream.userAgent)
                    val isDash = losslessStream.mimeType.equals(MimeTypes.APPLICATION_MPD, ignoreCase = true) ||
                        losslessStream.url.endsWith(".mpd", ignoreCase = true)
                    val baseItem = outgoing.currentMediaItem ?: trackToMediaItem(meta)
                    val directItem = baseItem.buildUpon()
                        .setUri(losslessStream.url.toUri())
                        .apply {
                            if (isDash) {
                                setMimeType(MimeTypes.APPLICATION_MPD)
                            } else {
                                setCustomCacheKey("lossless:$videoId")
                            }
                        }
                        .build()
                    val directSource: MediaSource = if (isDash) {
                        DashMediaSource.Factory(dataSourceFactory).createMediaSource(directItem)
                    } else {
                        DefaultMediaSourceFactory(dataSourceFactory).createMediaSource(directItem)
                    }

                    val targetVol = baseTargetVolume()
                    val wasPlaying = outgoing.playWhenReady
                    val preSeekPos = (outgoing.currentPosition + 300L).coerceAtLeast(0L)

                    incoming.stop()
                    incoming.clearMediaItems()
                    incoming.setMediaSource(directSource, preSeekPos)
                    incoming.volume = 0f
                    incoming.prepare()

                    val waitStart = SystemClock.elapsedRealtime()
                    while (incoming.playbackState == Player.STATE_BUFFERING &&
                        SystemClock.elapsedRealtime() - waitStart < 4_500L
                    ) {
                        if (extractVideoId(outgoing.currentMediaItem) != videoId) {
                            incoming.stop()
                            incoming.clearMediaItems()
                            return@withContext
                        }
                        delay(40L)
                    }
                    if (incoming.playbackState != Player.STATE_READY ||
                        extractVideoId(outgoing.currentMediaItem) != videoId
                    ) {
                        incoming.stop()
                        incoming.clearMediaItems()
                        return@withContext
                    }

                    // Align playback moment and perform crisp 350ms equal-power handoff
                    incoming.seekTo(outgoing.currentPosition.coerceAtLeast(0L))
                    incoming.playWhenReady = wasPlaying
                    val steps = 10
                    val stepMs = 35L
                    for (i in 1..steps) {
                        val t = i.toDouble() / steps.toDouble()
                        outgoing.volume = (targetVol * cos(t * PI * 0.5).toFloat()).coerceIn(0f, 1f)
                        incoming.volume = (targetVol * sin(t * PI * 0.5).toFloat()).coerceIn(0f, 1f)
                        delay(stepMs)
                    }

                    incoming.volume = targetVol
                    outgoing.pause()
                    outgoing.stop()
                    outgoing.clearMediaItems()
                    outgoing.volume = targetVol

                    sharedAudioAttributes?.let { attrs ->
                        outgoing.setAudioAttributes(attrs, false)
                        incoming.setAudioAttributes(attrs, true)
                    }
                    exoPlayer = incoming
                    standbyExoPlayer = outgoing
                    session.setPlayer(incoming)
                    upgradedVideoIds.add(videoId)
                    activeProviderByVideoId[videoId] = if (losslessStream.clientName.startsWith("Qobuz", ignoreCase = true)) {
                        PROVIDER_QOBUZ
                    } else {
                        PROVIDER_TIDAL
                    }

                    val (_, normLabel) = computeNormalization()
                    CadencePlaybackBridge.publishAudioStats(
                        AudioStatsSnapshot(
                            sourceLabel = losslessStream.clientName,
                            codec = if (isDash) "FLAC (DASH)" else losslessStream.mimeType.substringAfter('/').uppercase(),
                            mimeType = losslessStream.mimeType,
                            sampleRateHz = losslessMeta.sampleRateHz ?: 44_100,
                            bitDepth = losslessMeta.bitDepth ?: 16,
                            bitrateKbps = losslessStream.bitrate / 1000,
                            channels = 2,
                            networkLabel = networkLabel,
                            qualityCeiling = qualityCeiling,
                            normalizationLabel = normLabel,
                        ),
                    )
                    Log.i(TAG, "Seamless quality upgrade completed for $videoId -> ${losslessStream.clientName}")
                } catch (t: Throwable) {
                    Log.w(TAG, "Seamless quality upgrade aborted for $videoId: ${t.message}")
                    runCatching {
                        outgoing.volume = baseTargetVolume()
                        incoming.stop()
                        incoming.clearMediaItems()
                        incoming.volume = baseTargetVolume()
                    }
                    if (t is CancellationException) throw t
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private class ResolvingMediaSourceFactory(
        private val context: Context,
        private val scope: CoroutineScope,
        private val fallbackFactory: MediaSource.Factory,
        private val dataSourceFactoryProvider: (String?) -> DataSource.Factory,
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
                ResolvingStreamMediaSource(
                    scope = scope,
                    originalItem = mediaItem,
                    videoId = videoId,
                    dataSourceFactoryProvider = dataSourceFactoryProvider,
                    resolveForVideoId = resolveForVideoId,
                )
            } else {
                fallbackFactory.createMediaSource(mediaItem)
            }
        }
    }

    @OptIn(UnstableApi::class)
    private class ResolvingStreamMediaSource(
        private val scope: CoroutineScope,
        private val originalItem: MediaItem,
        private val videoId: String,
        private val dataSourceFactoryProvider: (String?) -> DataSource.Factory,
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
                    val dataSourceFactory = dataSourceFactoryProvider(stream.userAgent)
                    val isDash = stream.mimeType.equals(MimeTypes.APPLICATION_MPD, ignoreCase = true) ||
                        stream.url.endsWith(".mpd", ignoreCase = true)
                    val providerTag = stream.clientName.substringBefore(' ').lowercase().ifBlank { "stream" }
                    val resolvedItem = originalItem.buildUpon()
                        .setUri(stream.url.toUri())
                        .apply {
                            if (isDash) {
                                setMimeType(MimeTypes.APPLICATION_MPD)
                            } else {
                                setCustomCacheKey("$providerTag:$videoId")
                            }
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
        ): MediaPeriod {
            val source = childSource
                ?: throw IllegalStateException("ResolvingStreamMediaSource not prepared or already released for $videoId")
            return source.createPeriod(id, allocator, startPositionUs)
        }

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

        seamlessUpgradeJob?.cancel()
        seamlessUpgradeJob = null
        nextTrack.ytVideoId?.let { CadencePlaybackBridge.trackMetadataByVideoId[it] = nextTrack }
        val durationMs = (crossfadeSeconds * 1000L).coerceIn(1000L, 12_000L)
        val outMaxVol = baseTargetVolume()

        crossfadeJob = serviceScope.launch {
            try {
                incoming.stop()
                incoming.clearMediaItems()
                incoming.setMediaItem(trackToMediaItem(nextTrack))
                incoming.volume = 0f
                incoming.prepare()
                incoming.playWhenReady = true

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
                    val outVol = (outMaxVol * cos(t * PI * 0.5).toFloat()).coerceIn(0f, 1f)
                    val inVol = (outMaxVol * sin(t * PI * 0.5).toFloat()).coerceIn(0f, 1f)
                    outgoing.volume = outVol
                    incoming.volume = inVol
                    delay(stepMs)
                }

                incoming.volume = outMaxVol
                outgoing.pause()
                outgoing.stop()
                outgoing.clearMediaItems()
                outgoing.volume = outMaxVol

                sharedAudioAttributes?.let { attrs ->
                    outgoing.setAudioAttributes(attrs, false)
                    incoming.setAudioAttributes(attrs, true)
                }
                exoPlayer = incoming
                standbyExoPlayer = outgoing
                session.setPlayer(incoming)
                CadencePlaybackBridge.onCrossfadeCompleted?.invoke(nextTrack)
                applyEffectiveVolume()
            } catch (t: Throwable) {
                Log.w(TAG, "Dual-player crossfade aborted: ${t.message}")
                runCatching {
                    outgoing.volume = baseTargetVolume()
                    incoming.stop()
                    incoming.clearMediaItems()
                    incoming.volume = baseTargetVolume()
                }
                if (t is CancellationException) throw t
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
        if (CadencePlaybackBridge.stopOnTaskRemoved) {
            crossfadeJob?.cancel()
            seamlessUpgradeJob?.cancel()
            playPauseFadeJob?.cancel()
            exoPlayer?.pause()
            exoPlayer?.stop()
            standbyExoPlayer?.stop()
            stopSelf()
            return
        }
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
        seamlessUpgradeJob?.cancel()
        seamlessUpgradeJob = null
        playPauseFadeJob?.cancel()
        playPauseFadeJob = null
        CadencePlaybackBridge.onCrossfadeToNext = null
        CadencePlaybackBridge.onApplyNormalization = null
        CadencePlaybackBridge.onSetSleepFadeMultiplier = null
        CadencePlaybackBridge.onSmoothPlayPause = null
        CadencePlaybackBridge.onPreResolveNextTrack = null
        preResolveJob?.cancel()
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
        private const val MAX_FALLBACK_ATTEMPTS = 3
        private const val PROVIDER_QOBUZ = "QOBUZ"
        private const val PROVIDER_TIDAL = "TIDAL"
        private const val PROVIDER_JIOSAAVN = "JIOSAAVN"
        private const val PROVIDER_INNERTUBE = "INNERTUBE"

        const val ACTION_ACTIVATE_APPLE_MUSIC = "com.cadence.music.action.ACTIVATE_APPLE_MUSIC"
        const val YT_PLACEHOLDER_HOST = "music.youtube.com"
        const val CMD_TOGGLE_FAVORITE = "com.cadence.music.CMD_TOGGLE_FAVORITE"
        private const val AUTO_ROOT = "cadence_root"
        private const val AUTO_LIBRARY = "cadence_library"
        private const val AUTO_FAVORITES = "cadence_favorites"
        private const val AUTO_DOWNLOADS = "cadence_downloads"

        @Volatile
        private var sharedAudioCache: SimpleCache? = null

        @OptIn(UnstableApi::class)
        @Synchronized
        private fun getOrCreateAudioCache(context: Context, capGb: Int): SimpleCache? {
            if (capGb <= 0) return null
            sharedAudioCache?.let { return it }
            return runCatching {
                val dir = File(context.applicationContext.cacheDir, "cadence_audio_cache").apply { mkdirs() }
                val maxBytes = capGb.coerceIn(1, 10).toLong() * 1024L * 1024L * 1024L
                val evictor = LeastRecentlyUsedCacheEvictor(maxBytes)
                val dbProvider = StandaloneDatabaseProvider(context.applicationContext)
                SimpleCache(dir, evictor, dbProvider).also { sharedAudioCache = it }
            }.onFailure {
                Log.w(TAG, "Failed to initialize ExoPlayer LRU audio cache: ${it.message}")
            }.getOrNull()
        }

        fun ytPlaceholderUri(videoId: String): String = "https://$YT_PLACEHOLDER_HOST/watch?v=$videoId"
    }

    private fun preResolveNextTrack(track: Track) {
        if (!com.cadence.music.data.CadenceFeaturePrefs.waitForBestSource.value) return
        val vid = track.ytVideoId?.takeIf { it.isNotBlank() } ?: return
        if (vid == lastPreResolvedVideoId) return
        lastPreResolvedVideoId = vid
        CadencePlaybackBridge.trackMetadataByVideoId[vid] = track
        preResolveJob?.cancel()
        preResolveJob = serviceScope.launch(Dispatchers.IO) {
            runCatching {
                resolveStreamForVideoId(vid)
                Log.i(TAG, "Pre-resolved next track $vid (${track.title})")
            }
        }
    }
}
