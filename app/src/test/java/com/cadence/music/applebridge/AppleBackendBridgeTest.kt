package com.cadence.music.applebridge

import com.cadence.music.appleui.AppleRepeatMode
import com.cadence.music.audio.UsbAudioState
import com.cadence.music.model.CadencePreferences
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.RepeatMode
import com.cadence.music.model.Track
import com.cadence.music.playback.AudioStatsSnapshot
import com.cadence.music.playback.BitPerfectStatus
import org.junit.Assert.assertEquals
import com.cadence.music.appleui.AppleBackdropUtils
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleBackendBridgeTest {

    @Test
    fun mapsHonestPcmBitrateToLosslessBadge() {
        val cdLossless = AppleBackendMapper.formatAudioBadge(
            codecLabel = "FLAC",
            isLossless = true,
            bitDepth = 16,
            sampleRateHz = 44_100,
            bitrateKbps = 0,
        )
        val hiResLossless = AppleBackendMapper.formatAudioBadge(
            codecLabel = "FLAC",
            isLossless = true,
            bitDepth = 24,
            sampleRateHz = 96_000,
            bitrateKbps = 0,
        )

        assertEquals("Lossless · 1411 kbps", cdLossless)
        assertEquals("Hi-Res Lossless · 4608 kbps", hiResLossless)
    }

    @Test
    fun reflectsBitPerfectUsbStatusInUiState() {
        val track = Track(
            id = 42L,
            title = "Solar Drift",
            artist = "Kairo Solis",
            album = "Golden Archways",
            albumId = 1L,
            durationMs = 240_000L,
            contentUri = null,
            artUri = "https://example.com/art.jpg",
            codecLabel = "FLAC",
            isLossless = true,
        )
        val playerState = PlayerUiState(
            currentTrack = track,
            tracks = listOf(track),
            isPlaying = true,
            repeatMode = RepeatMode.ALL,
            usbAudio = UsbAudioState(connectedDeviceName = "Pixel USB DAC", isBitPerfectActive = true),
        )

        val mapped = AppleBackendMapper.mapUiState(
            player = playerState,
            positionMs = 60_000L,
            durationMs = 240_000L,
            waitForBestSource = true,
            preferOnlineLossless = true,
            sourceStatuses = emptyMap(),
            bitPerfectStatusOverride = BitPerfectStatus.ACTIVE,
            sdkInt = 34,
        )

        assertTrue(mapped.isBitPerfectActive)
        assertTrue(mapped.audioBadge.contains("USB Bit-Perfect"))
        assertEquals(AppleRepeatMode.ALL, mapped.repeatMode)
        assertEquals(0.25f, mapped.progressFraction, 0.001f)
        assertEquals("https://example.com/art.jpg", mapped.currentTrack?.artUrl)
    }

    @Test
    fun mapsLiveSearchQueryAndResultsToBridgeState() {
        val hit = Track(
            id = 99L,
            title = "Blinding Lights",
            artist = "The Weeknd",
            album = "After Hours",
            albumId = 2L,
            durationMs = 200_000L,
            contentUri = null,
            artUri = "https://example.com/weeknd.jpg",
            ytVideoId = "yt_blinding_lights",
            isLossless = true,
        )
        val playerState = PlayerUiState(
            searchQuery = "Blinding",
            ytSearchResults = listOf(hit),
            isSearchingYt = true,
        )

        val mapped = AppleBackendMapper.mapUiState(
            player = playerState,
            positionMs = 0L,
            durationMs = 0L,
            waitForBestSource = false,
            preferOnlineLossless = false,
            sourceStatuses = emptyMap(),
        )

        assertEquals("Blinding", mapped.searchQuery)
        assertTrue(mapped.isSearching)
        assertEquals(1, mapped.searchResults.size)
        assertEquals("yt_blinding_lights", mapped.searchResults.first().id)
    }

    @Test
    fun formatAudioBadgeNeverDisplaysMotionPosterLabel() {
        val nonLossless = AppleBackendMapper.formatAudioBadge(
            codecLabel = "Motion Poster",
            isLossless = false,
        )
        assertEquals("High Quality", nonLossless)

        val lossless = AppleBackendMapper.formatAudioBadge(
            codecLabel = "Motion Poster",
            isLossless = true,
            bitDepth = 16,
            sampleRateHz = 44_100,
        )
        assertTrue(lossless.startsWith("Lossless"))
    }

    @Test
    fun motionPosterBackdropUtilsPreventDoublePlaceholderAndParseBgColor() {
        assertTrue(AppleBackdropUtils.shouldShowFallbackPlaceholder(videoReady = false))
        assertFalse(AppleBackdropUtils.shouldShowFallbackPlaceholder(videoReady = true))
        assertFalse(com.cadence.music.catalog.AppleMusicMatcher.cachedMotionIsTall(null))
        assertFalse(com.cadence.music.catalog.AppleMusicMatcher.cachedMotionIsTall("https://cdn.apple.com/motion_square_1x1.m3u8"))
        assertTrue(com.cadence.music.catalog.AppleMusicMatcher.cachedMotionIsTall("https://cdn.apple.com/motion_tall_3x4.m3u8"))
        assertEquals(0xFF8F918E.toInt(), AppleBackdropUtils.parseHexColorOrNull("8F918E"))
        assertEquals(0xFF8F918E.toInt(), AppleBackdropUtils.parseHexColorOrNull("#8F918E"))
        assertNull(AppleBackdropUtils.parseHexColorOrNull("bad"))
        assertEquals("t1|https://a", AppleBackdropUtils.posterPlayerKey("t1", "https://a"))
    }

    @Test
    fun exactMillisecondPositionPropagatesWithoutDurationSecTruncation() {
        val track = Track(
            id = 77L,
            title = "Precise Sync",
            artist = "Cadence",
            album = "Wave 3A",
            albumId = 1L,
            durationMs = 239_950L,
            contentUri = null,
            artUri = null,
        )
        val playerState = PlayerUiState(
            currentTrack = track,
            tracks = listOf(track),
            isPlaying = true,
            durationMs = 239_950L,
        )
        val mapped = AppleBackendMapper.mapUiState(
            player = playerState,
            positionMs = 239_900L,
            durationMs = 239_950L,
            waitForBestSource = false,
            preferOnlineLossless = false,
            sourceStatuses = emptyMap(),
        )
        assertEquals(239_900L, mapped.positionMs)
        assertEquals(239_950L, mapped.durationMs)
        assertEquals(239_900L, mapped.positionMsProvider())
        assertEquals(239_950L, mapped.durationMsProvider())
        // Confirm integer-second truncation would have lost 900ms compared to exact ms provider
        assertEquals(239, mapped.currentTrack?.durationSec)
    }

    @Test
    fun mapsLiveAudioStatsAutoplayVocalLevelAndUpcomingQueueSlice() {
        val t1 = Track(id = 1L, title = "Track 1", artist = "A", album = "Al", albumId = 1L, durationMs = 180_000L, contentUri = null, artUri = null, ytVideoId = "v1", isLossless = true, codecLabel = "FLAC")
        val t2 = Track(id = 2L, title = "Track 2", artist = "A", album = "Al", albumId = 1L, durationMs = 180_000L, contentUri = null, artUri = null, ytVideoId = "v2")
        val t3 = Track(id = 3L, title = "Track 3", artist = "A", album = "Al", albumId = 1L, durationMs = 180_000L, contentUri = null, artUri = null, ytVideoId = "v3")
        val playerState = PlayerUiState(
            currentTrack = t2,
            ytQueue = listOf(t1, t2, t3),
            preferences = CadencePreferences(autoplayInfinity = false),
        )
        val mapped = AppleBackendMapper.mapUiState(
            player = playerState,
            positionMs = 10_000L,
            durationMs = 180_000L,
            waitForBestSource = false,
            preferOnlineLossless = false,
            sourceStatuses = emptyMap(),
            audioStats = AudioStatsSnapshot(codec = "FLAC", sampleRateHz = 96_000, bitDepth = 24, bitrateKbps = 2850),
            vocalReductionAmount = 0.65f,
        )
        assertFalse(mapped.autoplayEnabled)
        assertEquals(0.35f, mapped.vocalLevel, 0.001f)
        assertEquals(listOf("v3"), mapped.queue.map { it.id })

        val emptyMapped = AppleBackendMapper.mapUiState(
            player = PlayerUiState(currentTrack = null),
            positionMs = 0L,
            durationMs = 0L,
            waitForBestSource = false,
            preferOnlineLossless = false,
            sourceStatuses = emptyMap(),
        )
        assertFalse(emptyMapped.audioBadge.startsWith("Lossless"))
    }
}
