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

    @Test
    fun chromaWeightedPaletteIgnoresWhiteStudioBackgroundForVibrantSubject() {
        val w = 24
        val h = 24
        val pixels = IntArray(w * h) { 0xFFF5F5F5.toInt() }
        // Place a vibrant crimson/coral subject in the middle 40%
        for (y in 7..16) {
            for (x in 7..16) {
                pixels[y * w + x] = 0xFFE63946.toInt()
            }
        }
        val palette = ArtworkMeshSampler.extractChromaWeightedPalette(pixels, w, h)
        val r = (palette.midArgb ushr 16) and 0xFF
        val g = (palette.midArgb ushr 8) and 0xFF
        val b = palette.midArgb and 0xFF
        assertTrue("Expected red channel to dominate over green/blue (got r=$r g=$g b=$b)", r > g + 35 && r > b + 35)
    }

    @Test
    fun chromaWeightedPaletteKeepsWhiteCoverLegibleForWhiteTypography() {
        val pixels = IntArray(24 * 24) { 0xFFFFFFFF.toInt() }
        val palette = ArtworkMeshSampler.extractChromaWeightedPalette(pixels, 24, 24)
        val lStar = ArtworkMeshSampler.rgbToCieLStar(
            (palette.bottomArgb ushr 16) and 0xFF,
            (palette.bottomArgb ushr 8) and 0xFF,
            palette.bottomArgb and 0xFF,
        )
        assertTrue("Expected bottom CIE L* <= 60 for white typography contrast, got $lStar", lStar <= 60.0)
    }
}
