package com.cadence.music.applebridge

import com.cadence.music.catalog.AppleMusicMatcher

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.graphics.Color
import com.cadence.music.appleui.AppleCatalog
import com.cadence.music.appleui.AppleLyricLine
import com.cadence.music.appleui.AppleRepeatMode
import com.cadence.music.appleui.AppleTrack
import com.cadence.music.data.CadenceFeaturePrefs
import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.RepeatMode
import com.cadence.music.model.Track
import com.cadence.music.audio.dsp.CadenceDspStore
import com.cadence.music.playback.AudioSourceModulePrefs
import com.cadence.music.playback.AudioSourceResolverRegistry
import com.cadence.music.playback.AudioStatsSnapshot
import com.cadence.music.playback.BitPerfectStatus
import com.cadence.music.playback.CadencePlaybackBridge
import com.cadence.music.playback.PlayerViewModel
import com.cadence.music.playback.SourceHealthStatus
import com.cadence.music.playback.SourceHealthTracker

object AppleBackendMapper {

    fun computeHonestPcmBitrateKbps(
        sampleRateHz: Int,
        bitDepth: Int,
        channels: Int = 2,
    ): Int {
        if (sampleRateHz <= 0 || bitDepth <= 0 || channels <= 0) return 0
        return ((sampleRateHz.toLong() * bitDepth.toLong() * channels.toLong()) / 1000L).toInt()
    }

    fun formatAudioBadge(
        codecLabel: String,
        isLossless: Boolean,
        bitDepth: Int = 16,
        sampleRateHz: Int = 44_100,
        bitrateKbps: Int = 0,
        isBitPerfectActive: Boolean = false,
    ): String {
        val sanitizedCodec = codecLabel
            .trim()
            .takeUnless { it.equals("Motion Poster", ignoreCase = true) || it.contains("Motion Poster", ignoreCase = true) }
            .orEmpty()
        val base = if (isLossless) {
            val effectiveKbps = if (bitrateKbps > 0) {
                bitrateKbps
            } else {
                computeHonestPcmBitrateKbps(sampleRateHz, bitDepth)
            }
            val tier = if (bitDepth >= 24 || sampleRateHz > 48_000) "Hi-Res Lossless" else "Lossless"
            if (effectiveKbps > 0) "$tier · $effectiveKbps kbps" else tier
        } else {
            sanitizedCodec.ifBlank { "High Quality" }
        }
        return if (isBitPerfectActive) "$base · USB Bit-Perfect" else base
    }

    fun mapRepeatMode(mode: RepeatMode): AppleRepeatMode = when (mode) {
        RepeatMode.OFF -> AppleRepeatMode.OFF
        RepeatMode.ALL -> AppleRepeatMode.ALL
        RepeatMode.ONE -> AppleRepeatMode.ONE
    }

    fun mapTrack(
        track: Track,
        fallbackIndex: Int = 0,
        lyricsDoc: LyricsDocument? = null,
        badgeOverride: String? = null,
    ): AppleTrack {
        val template = AppleCatalog.tracks[fallbackIndex.mod(AppleCatalog.tracks.size)]
        val parsedLyrics: List<AppleLyricLine> = when {
            lyricsDoc != null && lyricsDoc.lines.isNotEmpty() -> lyricsDoc.lines.map { line ->
                val adjustedStart = (line.startMs + lyricsDoc.offsetMs).coerceAtLeast(0L)
                val adjustedEnd = (line.endMs + lyricsDoc.offsetMs).coerceAtLeast(adjustedStart + 500L)
                val wordList = if (line.words.isNotEmpty()) {
                    line.words.map { it.text }.filter { it.isNotBlank() }
                } else {
                    line.text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
                }.ifEmpty { listOf("♪") }
                AppleLyricLine(
                    timeSec = (adjustedStart / 1000L).toInt(),
                    words = wordList,
                    startMs = adjustedStart,
                    endMs = adjustedEnd,
                    romanization = line.romanization,
                    wordTimings = line.words.map { ((it.startMs + lyricsDoc.offsetMs).coerceAtLeast(0L)) to it.text },
                )
            }
            track.syncedLyrics.isNotEmpty() -> track.syncedLyrics.mapIndexed { idx, (ms, line) ->
                val nextMs = track.syncedLyrics.getOrNull(idx + 1)?.first ?: (ms + 5000L)
                AppleLyricLine(
                    timeSec = (ms / 1000L).toInt().coerceAtLeast(0),
                    words = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.ifEmpty { listOf("♪") },
                    startMs = ms.coerceAtLeast(0L),
                    endMs = nextMs.coerceAtLeast(ms + 500L),
                )
            }
            track.lyrics.isNotEmpty() -> track.lyrics.mapIndexed { idx, line ->
                val startMs = idx * 6000L
                AppleLyricLine(
                    timeSec = idx * 6,
                    words = line.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.ifEmpty { listOf("♪") },
                    startMs = startMs,
                    endMs = startMs + 5500L,
                )
            }
            else -> emptyList()
        }
        val durationSec = (track.durationMs / 1000L).toInt().coerceAtLeast(1)
        val badge = formatAudioBadge(
            codecLabel = track.codecLabel,
            isLossless = track.isLossless,
        )
        return AppleTrack(
            id = track.ytVideoId ?: "cadence_${track.id}",
            title = track.title.ifBlank { template.title },
            artist = track.artist.ifBlank { template.artist },
            primaryArtist = track.artist.substringBefore(",").substringBefore("&").trim().ifBlank { template.primaryArtist },
            album = track.album.ifBlank { template.album },
            albumYear = template.albumYear,
            releaseDate = template.releaseDate,
            copyright = template.copyright,
            genre = if (track.isLossless) "Lossless Audio" else template.genre,
            badgeLabel = badgeOverride ?: badge,
            durationSec = durationSec,
            artRes = 0,
            blurBgRes = 0,
            posterRes = null,
            accentColor = paletteAccent(track.paletteKey, template.accentColor),
            warmPillTint = template.warmPillTint,
            editorialNote = template.editorialNote,
            artistBio = template.artistBio,
            lyrics = parsedLyrics,
            artUrl = track.artUri?.trim()?.takeIf { it.isNotEmpty() }
                ?: track.ytVideoId?.trim()?.takeIf { it.isNotEmpty() }
                    ?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" },
            motionPosterUrl = track.motionPosterUrl,
            motionPreviewUrl = AppleMusicMatcher.cachedMotionPreviewUrl(track.motionPosterUrl),
            motionBgColorHex = AppleMusicMatcher.cachedMotionBgColorHex(track.motionPosterUrl),
            motionIsTall = AppleMusicMatcher.cachedMotionIsTall(track.motionPosterUrl),
            backendTrackId = track.id,
        )
    }

    fun mapSourceHealth(
        statuses: Map<String, SourceHealthStatus>,
        nowMs: Long = System.currentTimeMillis(),
    ): List<SourceHealthUiRow> {
        return statuses.values
            .sortedBy { it.displayName }
            .map { status ->
                SourceHealthUiRow(
                    providerId = status.providerId,
                    displayName = status.displayName,
                    state = status.state,
                    lastLatencyMs = status.lastLatencyMs,
                    inCooldown = status.cooldownUntilMs > nowMs,
                    lastError = status.lastError,
                )
            }
    }

    fun bitPerfectLabel(active: Boolean, usbConnected: Boolean, sdkInt: Int): String = when {
        active -> "Bit-Perfect USB Active"
        sdkInt < 34 -> "Requires Android 14+ for Kotlin Bit-Perfect"
        usbConnected -> "USB DAC Connected (Standard)"
        else -> "No USB DAC Connected"
    }

    fun mapUiState(
        player: PlayerUiState,
        positionMs: Long,
        durationMs: Long,
        waitForBestSource: Boolean,
        preferOnlineLossless: Boolean,
        sourceStatuses: Map<String, SourceHealthStatus>,
        openSubsonicEnabled: Boolean = false,
        bitPerfectStatusOverride: BitPerfectStatus? = null,
        sdkInt: Int = Build.VERSION.SDK_INT,
        audioStats: AudioStatsSnapshot = AudioStatsSnapshot(),
        vocalReductionAmount: Float = 0f,
    ): AppleBridgeUiState {
        val rawCatalog = (player.ytHomeTracks + player.tracks + player.appleMusicRecommendedTracks)
            .distinctBy { it.ytVideoId ?: it.id.toString() }
        val mappedCatalog = if (rawCatalog.isNotEmpty()) {
            rawCatalog.mapIndexed { idx, t -> mapTrack(t, idx) }
        } else {
            AppleCatalog.tracks
        }
        val currentTrackModelPre = player.currentTrack
        val preBitPerfect = when (bitPerfectStatusOverride) {
            BitPerfectStatus.ACTIVE -> true
            BitPerfectStatus.DISABLED, BitPerfectStatus.UNSUPPORTED_OS,
            BitPerfectStatus.NO_USB_DAC, BitPerfectStatus.FALLBACK_STANDARD -> false
            null -> player.usbAudio.isBitPerfectActive
        }
        val effectiveBitDepth = audioStats.bitDepth.takeIf { it > 0 } ?: 16
        val effectiveSampleRate = audioStats.sampleRateHz.takeIf { it > 0 } ?: 44_100
        val effectiveBitrate = audioStats.bitrateKbps.coerceAtLeast(0)
        val liveBadge = formatAudioBadge(
            codecLabel = currentTrackModelPre?.codecLabel ?: audioStats.codec.takeIf { it.isNotBlank() && it != "—" } ?: "High Quality",
            isLossless = currentTrackModelPre?.isLossless ?: false,
            bitDepth = effectiveBitDepth,
            sampleRateHz = effectiveSampleRate,
            bitrateKbps = effectiveBitrate,
            isBitPerfectActive = preBitPerfect,
        )
        val currentMapped = currentTrackModelPre?.let { mapTrack(it, 0, lyricsDoc = player.lyricsDoc, badgeOverride = liveBadge) } ?: mappedCatalog.firstOrNull()
        val mappedQueue = if (player.ytQueue.isNotEmpty()) {
            val curVideoId = currentTrackModelPre?.ytVideoId
            val curIdx = if (curVideoId != null) {
                player.ytQueue.indexOfFirst { it.ytVideoId == curVideoId }
            } else {
                -1
            }
            val upcoming = if (curIdx >= 0 && curIdx + 1 < player.ytQueue.size) {
                player.ytQueue.subList(curIdx + 1, player.ytQueue.size)
            } else if (curIdx >= 0) {
                emptyList()
            } else {
                player.ytQueue
            }
            upcoming.mapIndexed { idx, t -> mapTrack(t, idx + 1) }
        } else {
            mappedCatalog.filter { it.id != currentMapped?.id }
        }
        val mappedSearch = (player.ytSearchResults + player.appleSearchResults)
            .distinctBy { it.ytVideoId ?: it.id.toString() }
            .mapIndexed { idx, t -> mapTrack(t, idx) }

        val effectiveDuration = durationMs.takeIf { it > 0L } ?: player.durationMs
        val effectivePos = positionMs.coerceAtLeast(0L)
        val fraction = if (effectiveDuration > 0L) {
            (effectivePos.toFloat() / effectiveDuration.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }

        val bitPerfectActive = when (bitPerfectStatusOverride) {
            BitPerfectStatus.ACTIVE -> true
            BitPerfectStatus.DISABLED, BitPerfectStatus.UNSUPPORTED_OS,
            BitPerfectStatus.NO_USB_DAC, BitPerfectStatus.FALLBACK_STANDARD -> false
            null -> player.usbAudio.isBitPerfectActive
        }
        val currentTrackModel = player.currentTrack
        val badge = formatAudioBadge(
            codecLabel = currentTrackModel?.codecLabel ?: audioStats.codec.takeIf { it.isNotBlank() && it != "—" } ?: currentMapped?.badgeLabel ?: "High Quality",
            isLossless = currentTrackModel?.isLossless ?: false,
            bitDepth = effectiveBitDepth,
            sampleRateHz = effectiveSampleRate,
            bitrateKbps = effectiveBitrate,
            isBitPerfectActive = bitPerfectActive,
        )

        val settings = AppleSettingsSnapshot(
            waitForBestSource = waitForBestSource,
            preferOnlineLosslessOverDownloads = preferOnlineLossless,
            usbDirectAudio = player.preferences.usbDirectAudio,
            bitPerfectActive = bitPerfectActive,
            bitPerfectStatusLabel = bitPerfectLabel(
                active = bitPerfectActive,
                usbConnected = (player.usbAudio.connectedDeviceName != null || player.usbAudio.uacDeviceDetected),
                sdkInt = sdkInt,
            ),
            openSubsonicEnabled = openSubsonicEnabled,
            tidalLosslessEnabled = player.preferences.tidalLosslessEnabled,
            qobuzLosslessEnabled = player.preferences.qobuzLosslessEnabled,
            jioSaavnUpgrade = player.preferences.jioSaavnUpgrade,
            skipSilence = player.preferences.skipSilence,
            sleepTimerMode = player.sleepTimerMode,
            playbackSpeed = player.playbackSpeed,
            playbackPitch = player.playbackPitch,
            wifiAudioQuality = player.preferences.wifiAudioQuality,
            cellularAudioQuality = player.preferences.cellularAudioQuality,
            seamlessQualityUpgrade = player.preferences.seamlessQualityUpgrade,
            appleMusicCrossMatch = player.preferences.appleMusicCrossMatch,
            showPlayerCodecLine = player.preferences.showPlayerCodecLine,
            activeLyricsSource = player.lyricsDoc?.source.orEmpty(),
        )

        val isFav = currentTrackModel != null && currentTrackModel.id in player.favoriteIds
        return AppleBridgeUiState(
            tracks = mappedCatalog,
            currentTrack = currentMapped,
            queue = mappedQueue,
            isPlaying = player.isPlaying,
            progressFraction = fraction,
            positionMs = effectivePos,
            durationMs = effectiveDuration,
            shuffleEnabled = player.isShuffleEnabled,
            repeatMode = mapRepeatMode(player.repeatMode),
            autoplayEnabled = player.preferences.autoplayInfinity,
            vocalLevel = (1f - vocalReductionAmount).coerceIn(0f, 1f),
            audioBadge = badge,
            isBitPerfectActive = bitPerfectActive,
            isFavorite = isFav,
            sourceHealthRows = mapSourceHealth(sourceStatuses),
            settings = settings,
            searchQuery = player.searchQuery,
            searchResults = mappedSearch,
            isSearching = player.isSearchingYt || player.isSearchingAppleMusic,
        )
    }

    private fun paletteAccent(key: String, fallback: Color): Color = when (key.lowercase()) {
        "terracotta" -> Color(0xFFE09145)
        "cobalt" -> Color(0xFF4F8FF7)
        "emerald" -> Color(0xFF28B485)
        "crimson" -> Color(0xFFFA2D48)
        "violet" -> Color(0xFF9B6BFF)
        else -> fallback
    }
}

@Composable
fun rememberAppleBackendBridge(
    viewModel: PlayerViewModel,
    context: Context,
): Pair<AppleBridgeUiState, AppleBridgeActions> {
    val playerState by viewModel.uiState.collectAsStateWithLifecycle()
    val playbackPosState = viewModel.playbackPosition.collectAsStateWithLifecycle()
    val waitForBest by CadenceFeaturePrefs.waitForBestSource.collectAsStateWithLifecycle()
    val preferOnlineLossless by CadenceFeaturePrefs.preferOnlineLosslessOverDownloads.collectAsStateWithLifecycle()
    val sourceStatuses by SourceHealthTracker.statuses.collectAsStateWithLifecycle()
    val audioStats by CadencePlaybackBridge.audioStats.collectAsStateWithLifecycle()
    val dspConfig by CadenceDspStore.config.collectAsStateWithLifecycle()

    val rawTrackIndex = remember(
        playerState.tracks,
        playerState.ytHomeTracks,
        playerState.appleMusicRecommendedTracks,
        playerState.ytSearchResults,
        playerState.appleSearchResults,
        playerState.ytQueue,
    ) {
        (playerState.ytHomeTracks + playerState.tracks + playerState.appleMusicRecommendedTracks +
            playerState.ytSearchResults + playerState.appleSearchResults + playerState.ytQueue)
            .associateBy { it.ytVideoId ?: "cadence_${it.id}" }
    }

    val bridgeState = remember(
        playerState,
        waitForBest,
        preferOnlineLossless,
        sourceStatuses,
        audioStats,
        dspConfig.vocalReductionAmount,
    ) {
        val base = AppleBackendMapper.mapUiState(
            player = playerState,
            positionMs = 0L,
            durationMs = playerState.durationMs,
            waitForBestSource = waitForBest,
            preferOnlineLossless = preferOnlineLossless,
            sourceStatuses = sourceStatuses,
            openSubsonicEnabled = AudioSourceModulePrefs.openSubsonicEnabled,
            audioStats = audioStats,
            vocalReductionAmount = dspConfig.vocalReductionAmount,
        )
        base.copy(
            positionMsProvider = { playbackPosState.value.positionMs.coerceAtLeast(0L) },
            durationMsProvider = {
                playbackPosState.value.durationMs.takeIf { it > 0L } ?: base.durationMs
            },
        )
    }

    val actions = remember(viewModel, context, rawTrackIndex, playerState.currentTrack) {
        object : AppleBridgeActions {
            override fun onPlayPause() = viewModel.togglePlayPause()
            override fun onSkipNext() = viewModel.skipNext()
            override fun onSkipPrevious() = viewModel.skipPrevious()
            override fun onSeekFraction(fraction: Float) = viewModel.seekTo(fraction)
            override fun onSelectTrack(track: AppleTrack) {
                val real = rawTrackIndex[track.id]
                if (real != null) {
                    viewModel.playTrack(real)
                } else {
                    viewModel.setSearchQuery("${track.title} ${track.primaryArtist}")
                }
            }
            override fun onToggleShuffle() = viewModel.toggleShuffle()
            override fun onCycleRepeat() = viewModel.cycleRepeatMode()
            override fun onToggleFavorite() {
                playerState.currentTrack?.let { viewModel.toggleFavorite(it.id) }
            }
            override fun onSearchQueryChange(query: String) = viewModel.setSearchQuery(query)
            override fun onToggleWaitForBestSource(enabled: Boolean) =
                CadenceFeaturePrefs.setWaitForBestSource(context, enabled)
            override fun onTogglePreferOnlineLossless(enabled: Boolean) =
                CadenceFeaturePrefs.setPreferOnlineLosslessOverDownloads(context, enabled)
            override fun onToggleUsbDirectAudio(enabled: Boolean) =
                viewModel.setUsbDirectAudio(enabled)
            override fun onToggleTidal(enabled: Boolean) =
                viewModel.setTidalLosslessEnabled(enabled)
            override fun onToggleQobuz(enabled: Boolean) =
                viewModel.setQobuzLosslessEnabled(enabled)
            override fun onToggleJioSaavn(enabled: Boolean) =
                viewModel.setJioSaavnUpgrade(enabled)
            override fun onToggleSkipSilence(enabled: Boolean) =
                viewModel.setSkipSilence(enabled)
            override fun onSetSleepTimer(mode: String) =
                viewModel.setSleepTimer(mode)
            override fun onSetSpeedPitch(speed: Float, pitch: Float) =
                viewModel.setPlaybackSpeedPitch(speed, pitch)
            override fun onResetCircuitBreakers() {
                SourceHealthTracker.resetAll()
                AudioSourceResolverRegistry.clearCache()
            }
            override fun onSetWifiAudioQuality(quality: String) =
                viewModel.setWifiAudioQuality(quality)
            override fun onSetCellularAudioQuality(quality: String) =
                viewModel.setCellularAudioQuality(quality)
            override fun onToggleSeamlessQualityUpgrade(enabled: Boolean) =
                viewModel.setSeamlessQualityUpgrade(enabled)
            override fun onToggleAppleMusicCrossMatch(enabled: Boolean) =
                viewModel.setAppleMusicCrossMatch(enabled)
            override fun onSelectLyricsProviderForTrack(provider: String?) =
                viewModel.reloadLyricsFromProvider(provider)
            override fun onToggleAutoplay(enabled: Boolean) =
                viewModel.setAutoplayInfinity(enabled)
            override fun onSetVocalLevel(level: Float) =
                viewModel.setVocalReduction((1f - level).coerceIn(0f, 1f))
            override fun onReorderUpcoming(fromIndex: Int, toIndex: Int) =
                viewModel.moveQueueItem(fromIndex, toIndex)
        }
    }

    return bridgeState to actions
}
