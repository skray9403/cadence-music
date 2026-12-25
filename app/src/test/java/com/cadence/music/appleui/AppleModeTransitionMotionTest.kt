package com.cadence.music.appleui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleModeTransitionMotionTest {

    @Test
    fun artworkFrameInterpolatesSizeRadiusAndOffsetAcrossBounds() {
        val start = AppleModeTransitionMotion.computeArtworkFrame(
            progress = 0f,
            heroX = 51.5f,
            heroY = 80f,
            compactX = 32f,
            compactY = 14f,
        )
        assertEquals(308f, start.sizeDp, 0.001f)
        assertEquals(14f, start.cornerRadiusDp, 0.001f)
        assertEquals(51.5f, start.offsetXDp, 0.001f)
        assertEquals(80f, start.offsetYDp, 0.001f)

        val mid = AppleModeTransitionMotion.computeArtworkFrame(
            progress = 0.5f,
            heroX = 51.5f,
            heroY = 80f,
            compactX = 32f,
            compactY = 14f,
        )
        assertEquals(178f, mid.sizeDp, 0.001f)
        assertEquals(11f, mid.cornerRadiusDp, 0.001f)
        assertEquals(41.75f, mid.offsetXDp, 0.001f)
        assertEquals(47f, mid.offsetYDp, 0.001f)

        val end = AppleModeTransitionMotion.computeArtworkFrame(
            progress = 1f,
            heroX = 51.5f,
            heroY = 80f,
            compactX = 32f,
            compactY = 14f,
        )
        assertEquals(48f, end.sizeDp, 0.001f)
        assertEquals(8f, end.cornerRadiusDp, 0.001f)
        assertEquals(32f, end.offsetXDp, 0.001f)
        assertEquals(14f, end.offsetYDp, 0.001f)
    }

    @Test
    fun mainBodyAndCompactHeaderAlphaWindowsNeverOverlap() {
        // p = 0f: main fully visible, compact hidden
        assertEquals(1f, AppleModeTransitionMotion.computeMainBodyAlpha(0f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeCompactHeaderContentAlpha(0f), 0.001f)

        // Mid-fade gap [0.42f, 0.50f]: both completely hidden to prevent text/artwork collision
        assertEquals(0f, AppleModeTransitionMotion.computeMainBodyAlpha(0.42f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeCompactHeaderContentAlpha(0.42f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeMainBodyAlpha(0.50f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeCompactHeaderContentAlpha(0.50f), 0.001f)

        // After 0.50f: compact fades in cleanly while main stays at 0
        assertEquals(0f, AppleModeTransitionMotion.computeMainBodyAlpha(0.75f), 0.001f)
        assertEquals(0.5f, AppleModeTransitionMotion.computeCompactHeaderContentAlpha(0.75f), 0.001f)
        assertEquals(1f, AppleModeTransitionMotion.computeCompactHeaderContentAlpha(1f), 0.001f)
    }

    @Test
    fun secondaryBodyFadesAndSlidesFrom24DpTo0Dp() {
        assertEquals(0f, AppleModeTransitionMotion.computeSecondaryBodyAlpha(0f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeSecondaryBodyAlpha(0.50f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeSecondaryBodyAlpha(0.62f), 0.001f)
        assertEquals(24f, AppleModeTransitionMotion.computeSecondaryBodyOffsetYDp(0.62f, reduceMotion = false), 0.001f)

        val alphaAt75 = AppleModeTransitionMotion.computeSecondaryBodyAlpha(0.75f)
        assertTrue("Expected secondaryBodyAlpha > 0 at p=0.75, got $alphaAt75", alphaAt75 > 0f && alphaAt75 < 1f)

        val midAlpha = AppleModeTransitionMotion.computeSecondaryBodyAlpha(0.81f)
        assertEquals(0.5f, midAlpha, 0.001f)
        assertEquals(12f, AppleModeTransitionMotion.computeSecondaryBodyOffsetYDp(0.81f, reduceMotion = false), 0.001f)

        assertEquals(1f, AppleModeTransitionMotion.computeSecondaryBodyAlpha(1f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeSecondaryBodyOffsetYDp(1f, reduceMotion = false), 0.001f)

        // reduceMotion suppresses slide offset
        assertEquals(0f, AppleModeTransitionMotion.computeSecondaryBodyOffsetYDp(0.75f, reduceMotion = true), 0.001f)
    }

    @Test
    fun reduceMotionSnapsAndForcedProgressOverrides() {
        assertEquals(0f, AppleModeTransitionMotion.resolveTargetProgress(PlayerMode.ARTWORK), 0.001f)
        assertEquals(1f, AppleModeTransitionMotion.resolveTargetProgress(PlayerMode.LYRICS), 0.001f)
        assertEquals(1f, AppleModeTransitionMotion.resolveTargetProgress(PlayerMode.QUEUE), 0.001f)

        // reduceMotion snaps immediately to targetProgress
        assertEquals(
            1f,
            AppleModeTransitionMotion.resolveProgress(
                animatedProgress = 0.25f,
                targetProgress = 1f,
                reduceMotion = true,
            ),
            0.001f,
        )

        // forcedProgress overrides and clamps to 0f..1f
        assertEquals(
            0.5f,
            AppleModeTransitionMotion.resolveProgress(
                animatedProgress = 0.9f,
                targetProgress = 1f,
                reduceMotion = true,
                forcedProgress = 0.5f,
            ),
            0.001f,
        )
        assertTrue(
            AppleModeTransitionMotion.resolveProgress(0.2f, 0f, false, forcedProgress = 2.0f) == 1f
        )
    }

    @Test
    fun fullBleedArtworkMorphsEdgeToEdgeIntoCompactHeaderSlot() {
        val start = AppleModeTransitionMotion.computeFullBleedArtworkFrame(
            progress = 0f,
            fullWidthDp = 411f,
            fullHeightDp = 915f,
            compactX = 32f,
            compactY = 42f,
        )
        assertEquals(411f, start.widthDp, 0.01f)
        assertEquals(915f * 0.54f, start.heightDp, 0.01f)
        assertEquals(0f, start.cornerRadiusDp, 0.01f)
        assertEquals(0f, start.offsetXDp, 0.01f)
        assertEquals(0f, start.offsetYDp, 0.01f)
        assertEquals(1f, start.featherAlpha, 0.001f)

        val mid = AppleModeTransitionMotion.computeFullBleedArtworkFrame(
            progress = 0.5f,
            fullWidthDp = 411f,
            fullHeightDp = 915f,
            compactX = 32f,
            compactY = 42f,
        )
        assertEquals(229.5f, mid.widthDp, 0.01f)
        assertEquals(4f, mid.cornerRadiusDp, 0.01f)
        assertEquals(0.5f, mid.featherAlpha, 0.001f)

        val end = AppleModeTransitionMotion.computeFullBleedArtworkFrame(
            progress = 1f,
            fullWidthDp = 411f,
            fullHeightDp = 915f,
            compactX = 32f,
            compactY = 42f,
        )
        assertEquals(48f, end.widthDp, 0.01f)
        assertEquals(48f, end.heightDp, 0.01f)
        assertEquals(8f, end.cornerRadiusDp, 0.01f)
        assertEquals(32f, end.offsetXDp, 0.01f)
        assertEquals(42f, end.offsetYDp, 0.01f)
        assertEquals(0f, end.featherAlpha, 0.001f)
    }

    @Test
    fun fullBleedFeatherMaskIsOpaqueThrough60PctAndSmoothlyFadesToZero() {
        assertEquals(1f, AppleModeTransitionMotion.computeFullBleedFeatherStopAlpha(0f), 0.001f)
        assertEquals(1f, AppleModeTransitionMotion.computeFullBleedFeatherStopAlpha(0.60f), 0.001f)
        val midFade = AppleModeTransitionMotion.computeFullBleedFeatherStopAlpha(0.80f)
        assertEquals(0.5f, midFade, 0.01f)
        assertEquals(0f, AppleModeTransitionMotion.computeFullBleedFeatherStopAlpha(1f), 0.001f)
    }

    @Test
    fun immersiveLyricsDockVisibilityOnlyHidesInLyricsMode() {
        assertEquals(1f, AppleModeTransitionMotion.resolveLyricsDockVisibility(isLyricsMode = false, lyricsControlsVisible = false), 0.001f)
        assertEquals(1f, AppleModeTransitionMotion.resolveLyricsDockVisibility(isLyricsMode = true, lyricsControlsVisible = true), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.resolveLyricsDockVisibility(isLyricsMode = true, lyricsControlsVisible = false), 0.001f)
    }
}
