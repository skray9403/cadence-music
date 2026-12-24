package com.cadence.music.appleui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkMeshSamplerTest {

    @Test
    fun pureWhiteSnowCoverClampsCieLStarForWhiteTextContrast() {
        val whitePixels = IntArray(24 * 24) { 0xFFFFFFFF.toInt() }
        val mesh = ArtworkMeshSampler.sampleAndBlurMesh(whitePixels, 24, 24, outSize = 32)
        assertEquals(32 * 32, mesh.size)
        val sample = mesh[mesh.size / 2]
        val lStar = ArtworkMeshSampler.rgbToCieLStar(
            (sample ushr 16) and 0xFF,
            (sample ushr 8) and 0xFF,
            sample and 0xFF,
        )
        assertTrue("Expected CIE L* <= 50 for white cover legibility, got $lStar", lStar <= 50.0)
    }

    @Test
    fun pureBlackCoverLiftsAbovePitchZero() {
        val blackPixels = IntArray(12 * 12) { 0xFF000000.toInt() }
        val mesh = ArtworkMeshSampler.sampleAndBlurMesh(blackPixels, 12, 12, outSize = 16)
        val sample = mesh[0]
        val r = (sample ushr 16) and 0xFF
        assertTrue("Expected non-zero dark lift, got r=$r", r >= 15)
    }

    @Test
    fun advancePhaseFreezesWhenPausedAndAdvancesSmoothlyWhenPlaying() {
        val paused = ArtworkMeshSampler.advancePhase(
            currentPhaseRad = 1.25f,
            deltaNanos = 16_666_667L,
            speedRadPerSec = 0.25f,
            isActive = false,
        )
        assertEquals(1.25f, paused, 1e-6f)

        val playing = ArtworkMeshSampler.advancePhase(
            currentPhaseRad = 1.25f,
            deltaNanos = 100_000_000L, // 0.1s
            speedRadPerSec = 0.5f,
            isActive = true,
        )
        assertEquals(1.30f, playing, 1e-4f)
    }

    @Test
    fun antiBandingNoiseIsDeterministicAndSubtleAlpha() {
        val a = ArtworkMeshSampler.generateAntiBandingNoise(64, seed = 42L)
        val b = ArtworkMeshSampler.generateAntiBandingNoise(64, seed = 42L)
        assertEquals(64 * 64, a.size)
        assertEquals(a[0], b[0])
        val alpha = (a[0] ushr 24) and 0xFF
        assertTrue("Expected subtle alpha <= 12, got $alpha", alpha in 1..12)
    }
}
