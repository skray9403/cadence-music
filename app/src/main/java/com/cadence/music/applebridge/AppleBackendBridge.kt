package com.cadence.music.applebridge

import android.content.Context
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cadence.music.appleui.AppleCatalog
import com.cadence.music.appleui.AppleLyricLine
import com.cadence.music.appleui.AppleRepeatMode
import com.cadence.music.appleui.AppleTrack
import com.cadence.music.audio.dsp.CadenceDspStore
import com.cadence.music.catalog.AppleMusicMatcher
import com.cadence.music.data.CadenceFeaturePrefs
import com.cadence.music.lyrics.LyricsDocument
import com.cadence.music.model.Album
import com.cadence.music.model.AppleMusicLibraryPlaylist
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.RepeatMode
import com.cadence.music.model.Track
import com.cadence.music.model.YtCollection
import com.cadence.music.model.YtShelf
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

    fun mapCollection(collection: YtCollection): AppleCollectionSummary = AppleCollectionSummary(
        id = collection.browseId,
        browseId = collection.browseId,
        title = collection.title,
        subtitle = collection.subtitle,
        artUrl = collection.artUri?.trim()?.takeIf { it.isNotEmpty() },
        type = collection.type.ifBlank { "ALBUM" },
        isApplePlaylist = false,
    )

    fun mapApplePlaylist(playlist: AppleMusicLibraryPlaylist): AppleCollectionSummary = AppleCollectionSummary(
        id = "am_pl_${playlist.id}",
        browseId = playlist.id,
        title = playlist.name,
        subtitle = playlist.trackCount?.let { "$it songs" } ?: "Playlist",
        artUrl = playlist.artworkUrl?.trim()?.takeIf { it.isNotEmpty() },
        type = "PLAYLIST",
        isApplePlaylist = true,
    )

    fun mapLocalAlbum(album: Album): AppleCollectionSummary = AppleCollectionSummary(
        id = "local_album_${album.id}",
        browseId = "local_album_${album.id}",
        title = album.title,
        subtitle = "${album.artist} · ${album.trackCount} songs",
        artUrl = album.artUri?.trim()?.takeIf { it.isNotEmpty() },
        type = "ALBUM",
        isApplePlaylist = false,
    )

    fun mapShelf(shelf: YtShelf, startIndex: Int = 0): AppleShelf = AppleShelf(
        title = shelf.title,
        tracks = shelf.tracks.mapIndexed { idx, t -> mapTrack(t, startIndex + idx) },
        collections = shelf.collections.map(::mapCollection),
    )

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
            album = track.album.trim(),
            albumYear = "",
            releaseDate = "",
            copyright = "",
            genre = "",
            badgeLabel = badgeOverride ?: badge,
            durationSec = durationSec,
            artRes = 0,
            blurBgRes = 0,
            posterRes = null,
            accentColor = paletteAccent(track.paletteKey, template.accentColor),
            warmPillTint = template.warmPillTint,
            editorialNote = "",
            artistBio = "",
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
        val rawCatalog = (player.ytHomeTracks + player.tracks + player.appleMusicRecommendedTracks + player.ytRecommendedTracks)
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
        val currentMapped = currentTrackModelPre?.let { mapTrack(it, 0, lyricsDoc = player.lyricsDoc, badgeOverride = liveBadge) }
            ?: mappedCatalog.firstOrNull()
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
        val mappedSearch = (player.appleSearchResults + player.ytSearchResults)
            .distinctBy { t ->
                val normTitle = t.title.trim().lowercase()
                val normArtist = t.artist.substringBefore(",").substringBefore("&").trim().lowercase()
                if (normTitle.isNotEmpty() && normArtist.isNotEmpty()) {
                    "$normTitle|$normArtist"
                } else {
                    t.ytVideoId ?: t.id.toString()
                }
            }
            .mapIndexed { idx, t -> mapTrack(t, idx) }

        val mappedSearchArtists = (player.appleSearchArtists + player.ytSearchArtists)
            .distinctBy { it.browseId }
            .map(::mapCollection)
        val mappedSearchAlbums = (player.appleSearchAlbums + player.ytSearchAlbums)
            .distinctBy { it.browseId }
            .map(::mapCollection)
        val mappedSearchPlaylists = (player.appleDirectSearchPlaylists + player.appleSearchPlaylists)
            .distinctBy { it.browseId }
            .map(::mapCollection)

        val qLower = player.searchQuery.trim().lowercase()
        val localLibraryMatches = if (qLower.isNotEmpty()) {
            (player.tracks + player.downloadedTracks)
                .distinctBy { it.ytVideoId ?: it.id.toString() }
                .filter {
                    it.title.lowercase().contains(qLower) ||
                        it.artist.lowercase().contains(qLower) ||
                        it.album.lowercase().contains(qLower)
                }
        } else {
            emptyList()
        }
        val mappedLibrarySearch = (player.appleLibrarySearchResults + localLibraryMatches)
            .distinctBy { it.ytVideoId ?: it.id.toString() }
            .mapIndexed { idx, t -> mapTrack(t, idx) }

        val mappedShelves = (player.appleHomeShelves + player.ytHomeShelves)
            .filter { it.tracks.isNotEmpty() || it.collections.isNotEmpty() }
            .mapIndexed { idx, shelf -> mapShelf(shelf, idx * 4) }

        val mappedRecommended = (player.appleMusicRecommendedTracks + player.ytRecommendedTracks)
            .distinctBy { it.ytVideoId ?: it.id.toString() }
            .mapIndexed { idx, t -> mapTrack(t, idx) }

        val mappedRecentlyPlayed = (player.queueHistory.reversed() + player.ytHomeTracks)
            .distinctBy { it.ytVideoId ?: it.id.toString() }
            .mapIndexed { idx, t -> mapTrack(t, idx) }

        val mappedLibraryTracks = (player.tracks + player.downloadedTracks)
            .distinctBy { it.ytVideoId ?: it.id.toString() }
            .mapIndexed { idx, t -> mapTrack(t, idx) }

        val mappedLibraryPlaylists = (
            player.appleMusicPlaylists.map(::mapApplePlaylist) +
                player.pinnedCollections.filter { it.type.equals("PLAYLIST", ignoreCase = true) }.map(::mapCollection)
            ).distinctBy { it.browseId }

        val mappedLibraryAlbums = (
            player.albums.map(::mapLocalAlbum) +
                player.ytAlbums.map(::mapCollection) +
                player.pinnedCollections.filterNot { it.type.equals("PLAYLIST", ignoreCase = true) }.map(::mapCollection)
            ).distinctBy { it.browseId }

        val activeCollectionState: AppleCollectionDetailState? = when {
            player.activeYtCollection != null -> {
                val c = player.activeYtCollection
                AppleCollectionDetailState(
                    browseId = c.browseId,
                    title = c.title,
                    subtitle = c.subtitle,
                    meta = c.meta,
                    artUrl = (c.upgradedArtUri ?: c.artUri)?.trim()?.takeIf { it.isNotEmpty() },
                    type = c.type,
                    tracks = c.tracks.mapIndexed { idx, t -> mapTrack(t, idx) },
                    albums = c.albums.map(::mapCollection),
                    isLoading = player.isLoadingYtBrowse,
                )
            }
            player.activeAppleMusicPlaylistId != null -> {
                val pl = player.appleMusicPlaylists.firstOrNull { it.id == player.activeAppleMusicPlaylistId }
                AppleCollectionDetailState(
                    browseId = player.activeAppleMusicPlaylistId,
                    title = pl?.name ?: "Playlist",
                    subtitle = "Apple Music",
                    meta = pl?.trackCount?.let { "$it songs" },
                    artUrl = pl?.artworkUrl?.trim()?.takeIf { it.isNotEmpty() },
                    type = "PLAYLIST",
                    tracks = player.appleMusicPlaylistTracks.mapIndexed { idx, t -> mapTrack(t, idx) },
                    albums = emptyList(),
                    isLoading = player.isLoadingAppleMusicLibrary,
                )
            }
            else -> null
        }

        val favTrackIds = (rawCatalog + player.downloadedTracks + player.ytQueue)
            .filter { it.id in player.favoriteIds }
            .map { it.ytVideoId ?: "cadence_${it.id}" }
            .toSet()

        val pinnedIds = player.pinnedCollections.map { it.browseId }.toSet()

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
            searchArtists = mappedSearchArtists,
            searchAlbums = mappedSearchAlbums,
            searchPlaylists = mappedSearchPlaylists,
            librarySearchResults = mappedLibrarySearch,
            isSearching = player.isSearchingYt || player.isSearchingAppleMusic,
            homeShelves = mappedShelves,
            recommendedTracks = mappedRecommended,
            recentlyPlayedTracks = mappedRecentlyPlayed,
            libraryTracks = mappedLibraryTracks,
            libraryPlaylists = mappedLibraryPlaylists,
            libraryAlbums = mappedLibraryAlbums,
            favoriteTrackIds = favTrackIds,
            pinnedBrowseIds = pinnedIds,
            activeCollection = activeCollectionState,
            isLoadingCollection = player.isLoadingYtBrowse || player.isLoadingAppleMusicLibrary,
            isLoadingHome = player.isLoadingYtHome,
            isLoadingLyrics = player.isLoadingLyrics,
            toastMessage = player.toastMessage,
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
        playerState.ytRecommendedTracks,
        playerState.appleMusicRecommendedTracks,
        playerState.ytSearchResults,
        playerState.appleSearchResults,
        playerState.appleLibrarySearchResults,
        playerState.ytQueue,
        playerState.queueHistory,
        playerState.downloadedTracks,
        playerState.activeYtCollection,
        playerState.appleMusicPlaylistTracks,
        playerState.ytHomeShelves,
        playerState.appleHomeShelves,
    ) {
        val shelfTracks = (playerState.ytHomeShelves + playerState.appleHomeShelves).flatMap { it.tracks }
        val activeColTracks = playerState.activeYtCollection?.tracks.orEmpty()
        (
            playerState.ytHomeTracks +
                playerState.tracks +
                playerState.ytRecommendedTracks +
                playerState.appleMusicRecommendedTracks +
                playerState.ytSearchResults +
                playerState.appleSearchResults +
                playerState.appleLibrarySearchResults +
                playerState.ytQueue +
                playerState.queueHistory +
                playerState.downloadedTracks +
                activeColTracks +
                playerState.appleMusicPlaylistTracks +
                shelfTracks
            ).associateBy { it.ytVideoId ?: "cadence_${it.id}" }
    }

    val recentPrefs = remember(context) {
        context.applicationContext.getSharedPreferences("cadence_apple_recent_searches", Context.MODE_PRIVATE)
    }
    var recentSearches by remember(recentPrefs) {
        val saved = recentPrefs.getString("queries", "")
            ?.split("\u001F")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            .orEmpty()
        mutableStateOf(saved)
    }

    val bridgeState = remember(
        playerState,
        waitForBest,
        preferOnlineLossless,
        sourceStatuses,
        audioStats,
        dspConfig.vocalReductionAmount,
        recentSearches,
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
            recentSearches = recentSearches,
            positionMsProvider = { playbackPosState.value.positionMs.coerceAtLeast(0L) },
            durationMsProvider = {
                playbackPosState.value.durationMs.takeIf { it > 0L } ?: base.durationMs
            },
        )
    }

    val actions = remember(viewModel, context, rawTrackIndex, playerState.currentTrack, playerState.isShuffleEnabled) {
        object : AppleBridgeActions {
            override fun onPlayPause() = viewModel.togglePlayPause()
            override fun onSkipNext() = viewModel.skipNext()
            override fun onSkipPrevious() = viewModel.skipPrevious()
            override fun onSeekFraction(fraction: Float) = viewModel.seekTo(fraction)
            override fun onSelectTrack(track: AppleTrack) {
                val real = rawTrackIndex[track.id]
                if (real != null) {
                    if (real.isAppleMusicTrack && real.ytVideoId.isNullOrBlank()) {
                        viewModel.playAppleMusicLibraryTrack(real)
                    } else {
                        viewModel.playTrack(real)
                    }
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

            override fun onOpenCollection(browseId: String, isApplePlaylist: Boolean) {
                if (browseId.isBlank()) return
                if (isApplePlaylist) {
                    viewModel.openAppleMusicPlaylist(browseId)
                } else if (!browseId.startsWith("local_album_")) {
                    viewModel.openYtCollection(browseId)
                }
            }

            override fun onOpenArtistByTrack(track: AppleTrack) {
                val real = rawTrackIndex[track.id]
                if (real != null) {
                    viewModel.openArtistForTrack(real)
                }
            }

            override fun onOpenAlbumByTrack(track: AppleTrack) {
                val real = rawTrackIndex[track.id]
                if (real != null) {
                    viewModel.openAlbumForTrack(real)
                }
            }

            override fun onCloseCollection() {
                viewModel.closeYtCollection()
                viewModel.closeAppleMusicPlaylist()
            }

            override fun onPlayCollectionTracks(
                tracks: List<AppleTrack>,
                startTrack: AppleTrack,
                shuffle: Boolean,
            ) {
                val realTracks = tracks.mapNotNull { rawTrackIndex[it.id] }
                val startReal = rawTrackIndex[startTrack.id] ?: realTracks.firstOrNull()
                if (realTracks.isNotEmpty() && startReal != null) {
                    val ordered = if (shuffle) {
                        (listOf(startReal) + realTracks.filterNot { it == startReal }.shuffled())
                    } else {
                        realTracks
                    }
                    viewModel.playFromYtCollection(ordered, startReal)
                } else {
                    onSelectTrack(startTrack)
                }
            }

            override fun onStartMoodStation(mood: String) {
                viewModel.showToast("Starting $mood radio…")
                viewModel.startMoodStation(mood)
            }

            override fun onStartSongRadio(track: AppleTrack) {
                val real = rawTrackIndex[track.id]
                if (real != null) {
                    viewModel.showToast("Starting ${track.title} station…")
                    viewModel.startSongRadio(real)
                } else {
                    onSelectTrack(track)
                }
            }

            override fun onToggleFavoriteTrack(track: AppleTrack) {
                val real = rawTrackIndex[track.id]
                if (real != null) {
                    viewModel.toggleFavorite(real.id)
                } else {
                    viewModel.showToast("Saved ${track.title}")
                }
            }

            override fun onTogglePinCollection(collection: AppleCollectionSummary) {
                viewModel.togglePinCollection(
                    YtCollection(
                        browseId = collection.browseId,
                        title = collection.title,
                        subtitle = collection.subtitle,
                        artUri = collection.artUrl,
                        type = collection.type,
                    )
                )
            }

            override fun onPlayNextInQueue(track: AppleTrack) {
                val real = rawTrackIndex[track.id]
                if (real != null) {
                    viewModel.playNextInQueue(real)
                    viewModel.showToast("Playing \"${track.title}\" next")
                }
            }

            override fun onDownloadTrack(track: AppleTrack) {
                val real = rawTrackIndex[track.id]
                if (real != null) {
                    viewModel.downloadTrack(real)
                }
            }

            override fun onShuffleAllLibrary() {
                viewModel.shuffleAll()
            }

            override fun onRefreshHome() {
                viewModel.refreshYouTubeHome()
            }
            override fun onAddRecentSearch(query: String) {
                val clean = query.trim()
                if (clean.length < 2) return
                val updated = (listOf(clean) + recentSearches.filterNot { it.equals(clean, ignoreCase = true) }).take(12)
                recentSearches = updated
                recentPrefs.edit().putString("queries", updated.joinToString("\u001F")).apply()
            }
            override fun onClearRecentSearches() {
                recentSearches = emptyList()
                recentPrefs.edit().remove("queries").apply()
            }
        }
    }

    return bridgeState to actions
}
