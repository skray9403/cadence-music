package com.cadence.music.applebridge

import com.cadence.music.appleui.AppleRepeatMode
import com.cadence.music.audio.UsbAudioState
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.RepeatMode
import com.cadence.music.model.Track
import com.cadence.music.playback.BitPerfectStatus
import org.junit.Assert.assertEquals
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
}
