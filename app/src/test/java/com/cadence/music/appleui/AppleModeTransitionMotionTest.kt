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
        assertEquals(184f, mid.sizeDp, 0.001f)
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
        assertEquals(60f, end.sizeDp, 0.001f)
        assertEquals(8f, end.cornerRadiusDp, 0.001f)
        assertEquals(32f, end.offsetXDp, 0.001f)
        assertEquals(14f, end.offsetYDp, 0.001f)
    }

    @Test
    fun mainBodyAndCompactHeaderAlphaWindowsNeverOverlap() {
        // p = 0f: main fully visible, compact hidden
        assertEquals(1f, AppleModeTransitionMotion.computeMainBodyAlpha(0f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeCompactHeaderContentAlpha(0f), 0.001f)

        // Mid-fade gap [0.42f, 0.68f]: both completely hidden to prevent text/artwork collision
        assertEquals(0f, AppleModeTransitionMotion.computeMainBodyAlpha(0.42f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeCompactHeaderContentAlpha(0.42f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeMainBodyAlpha(0.68f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeCompactHeaderContentAlpha(0.68f), 0.001f)

        // After 0.68f: compact fades in cleanly while main stays at 0
        assertEquals(0f, AppleModeTransitionMotion.computeMainBodyAlpha(0.84f), 0.001f)
        assertEquals(0.5f, AppleModeTransitionMotion.computeCompactHeaderContentAlpha(0.84f), 0.001f)
        assertEquals(1f, AppleModeTransitionMotion.computeCompactHeaderContentAlpha(1f), 0.001f)
    }

    @Test
    fun secondaryBodyFadesAndSlidesFrom14DpTo0Dp() {
        assertEquals(0f, AppleModeTransitionMotion.computeSecondaryBodyAlpha(0f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeSecondaryBodyAlpha(0.52f), 0.001f)
        assertEquals(14f, AppleModeTransitionMotion.computeSecondaryBodyOffsetYDp(0.52f, reduceMotion = false), 0.001f)

        val alphaAt64 = AppleModeTransitionMotion.computeSecondaryBodyAlpha(0.64f)
        assertTrue("Expected secondaryBodyAlpha > 0 at p=0.64, got $alphaAt64", alphaAt64 > 0f && alphaAt64 < 1f)

        val midAlpha = AppleModeTransitionMotion.computeSecondaryBodyAlpha(0.76f)
        assertEquals(0.5f, midAlpha, 0.001f)
        assertEquals(7f, AppleModeTransitionMotion.computeSecondaryBodyOffsetYDp(0.76f, reduceMotion = false), 0.001f)

        assertEquals(1f, AppleModeTransitionMotion.computeSecondaryBodyAlpha(1f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeSecondaryBodyOffsetYDp(1f, reduceMotion = false), 0.001f)

        // reduceMotion suppresses slide offset
        assertEquals(0f, AppleModeTransitionMotion.computeSecondaryBodyOffsetYDp(0.70f, reduceMotion = true), 0.001f)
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
        assertEquals(235.5f, mid.widthDp, 0.01f)
        assertEquals(4f, mid.cornerRadiusDp, 0.01f)
        assertEquals(0.5f, mid.featherAlpha, 0.001f)

        val end = AppleModeTransitionMotion.computeFullBleedArtworkFrame(
            progress = 1f,
            fullWidthDp = 411f,
            fullHeightDp = 915f,
            compactX = 32f,
            compactY = 42f,
        )
        assertEquals(60f, end.widthDp, 0.01f)
        assertEquals(60f, end.heightDp, 0.01f)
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

    @Test
    fun lyricsControlsAutoHideOnlyRunsWhenPlayingInLyricsMode() {
        assertEquals(3_000L, AppleModeTransitionMotion.LYRICS_CONTROLS_AUTO_HIDE_MS)
        assertTrue(AppleModeTransitionMotion.shouldAutoHideLyricsControls(PlayerMode.LYRICS, isPlaying = true, lyricsControlsVisible = true))
        assertTrue(!AppleModeTransitionMotion.shouldAutoHideLyricsControls(PlayerMode.LYRICS, isPlaying = false, lyricsControlsVisible = true))
        assertTrue(!AppleModeTransitionMotion.shouldAutoHideLyricsControls(PlayerMode.LYRICS, isPlaying = true, lyricsControlsVisible = false))
        assertTrue(!AppleModeTransitionMotion.shouldAutoHideLyricsControls(PlayerMode.ARTWORK, isPlaying = true, lyricsControlsVisible = true))
        assertTrue(!AppleModeTransitionMotion.shouldAutoHideLyricsControls(PlayerMode.QUEUE, isPlaying = true, lyricsControlsVisible = true))
    }

    @Test
    fun portraitPosterTargetFrameAlignsWithCompactHeaderInLyricsAndQueue() {
        val lyricsProgress = AppleModeTransitionMotion.resolveTargetProgress(PlayerMode.LYRICS)
        val queueProgress = AppleModeTransitionMotion.resolveTargetProgress(PlayerMode.QUEUE)
        val compactX = AppleRuler.PlayerGutter.value
        val compactY = 38f

        val lyricsFrame = AppleModeTransitionMotion.computeFullBleedArtworkFrame(
            progress = lyricsProgress,
            fullWidthDp = 411f,
            fullHeightDp = 915f,
            compactX = compactX,
            compactY = compactY,
        )
        val queueFrame = AppleModeTransitionMotion.computeFullBleedArtworkFrame(
            progress = queueProgress,
            fullWidthDp = 411f,
            fullHeightDp = 915f,
            compactX = compactX,
            compactY = compactY,
        )
        assertEquals(60f, lyricsFrame.widthDp, 0.01f)
        assertEquals(60f, lyricsFrame.heightDp, 0.01f)
        assertEquals(8f, lyricsFrame.cornerRadiusDp, 0.01f)
        assertEquals(compactX, lyricsFrame.offsetXDp, 0.01f)
        assertEquals(compactY, lyricsFrame.offsetYDp, 0.01f)
        assertEquals(0f, lyricsFrame.featherAlpha, 0.001f)
        assertEquals(lyricsFrame, queueFrame)
    }

    @Test
    fun sequentialCrossfadeOverlapsSmoothlyWithoutDeadEmptyFrame() {
        val (outStart, inStart) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(0f)
        assertEquals(1f, outStart, 0.001f)
        assertEquals(0f, inStart, 0.001f)

        val (outMid, inMid) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(0.40f)
        assertTrue("Expected overlapping crossfade at p=0.40 (out=$outMid, in=$inMid)", outMid > 0.1f && inMid > 0.1f)

        val (outEnd, inEnd) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(1f)
        assertEquals(0f, outEnd, 0.001f)
        assertEquals(1f, inEnd, 0.001f)

        // Verify zero dead empty frames across entire sweep
        for (step in 0..20) {
            val p = step / 20f
            val (o, i) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(p)
            assertTrue("Expected visible continuity at p=$p (out=$o, in=$i)", o + i >= 0.33f)
        }
    }

    @Test
    fun lyricsDockAutoHideAndFadeFinishWithin4Seconds() {
        val totalMs = AppleModeTransitionMotion.LYRICS_CONTROLS_AUTO_HIDE_MS +
            AppleModeTransitionMotion.LYRICS_DOCK_FADE_DURATION_MS
        assertTrue(
            "Expected auto-hide + fade to finish before 4s CI capture, got ${totalMs}ms",
            totalMs < 4_000L,
        )
    }

    @Test
    fun sequentialCrossfadeClampsOutOfRangeProgressAndKeepsGapClear() {
        val (outNeg, inNeg) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(-0.5f)
        assertEquals(1f, outNeg, 0.001f)
        assertEquals(0f, inNeg, 0.001f)

        val (outOver, inOver) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(1.5f)
        assertEquals(0f, outOver, 0.001f)
        assertEquals(1f, inOver, 0.001f)

        val (outMidStart, inMidStart) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(0.25f)
        assertEquals(0.5f, outMidStart, 0.01f)
        assertEquals(0f, inMidStart, 0.001f)

        val (outMidEnd, inMidEnd) = AppleModeTransitionMotion.computeSequentialCrossfadeAlphas(0.50f)
        assertEquals(0f, outMidEnd, 0.001f)
        assertTrue("Expected incoming alpha > 0.3 at p=0.50, got $inMidEnd", inMidEnd > 0.3f)
    }

    @Test
    fun fullBleedArtworkHeightNeverShrinksBelowCompactSize() {
        val portraitTall = AppleModeTransitionMotion.computePortraitPosterFrame(
            progress = 0f,
            fullWidthDp = 411f,
            fullHeightDp = 915f,
            compactX = 24f,
            compactY = 38f,
        )
        assertEquals(411f, portraitTall.widthDp, 0.01f)
        assertEquals(411f * (4f / 3f), portraitTall.heightDp, 0.01f)
        assertEquals(1f, portraitTall.featherAlpha, 0.001f)

        val portraitShort = AppleModeTransitionMotion.computePortraitPosterFrame(
            progress = 0f,
            fullWidthDp = 411f,
            fullHeightDp = 600f,
            compactX = 24f,
            compactY = 38f,
        )
        assertEquals(600f * 0.72f, portraitShort.heightDp, 0.01f)

        val portraitCompact = AppleModeTransitionMotion.computePortraitPosterFrame(
            progress = 1f,
            fullWidthDp = 411f,
            fullHeightDp = 915f,
            compactX = 24f,
            compactY = 38f,
        )
        assertEquals(60f, portraitCompact.widthDp, 0.01f)
        assertEquals(60f, portraitCompact.heightDp, 0.01f)
        assertEquals(8f, portraitCompact.cornerRadiusDp, 0.01f)
        assertEquals(0f, portraitCompact.featherAlpha, 0.001f)

        val tiny = AppleModeTransitionMotion.computeFullBleedArtworkFrame(
            progress = 0f,
            fullWidthDp = 320f,
            fullHeightDp = 80f,
            compactX = 16f,
            compactY = 20f,
        )
        assertEquals(AppleModeTransitionMotion.COMPACT_ARTWORK_SIZE_DP, tiny.heightDp, 0.01f)
    }

    @Test
    fun heroArcOffsetPeaksAtMidpointAndZeroesAtEndpointsAndReduceMotion() {
        assertEquals(0f, AppleModeTransitionMotion.computeHeroArcOffsetDp(0f), 0.001f)
        assertEquals(-10f, AppleModeTransitionMotion.computeHeroArcOffsetDp(0.5f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeHeroArcOffsetDp(1f), 0.001f)
        assertEquals(0f, AppleModeTransitionMotion.computeHeroArcOffsetDp(0.5f, reduceMotion = true), 0.001f)
    }
}
