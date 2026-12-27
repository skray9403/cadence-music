package com.cadence.music.appleui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsClockR2Test {

    @Test
    fun wordClustersGroupSyllablesWithoutSplittingWords() {
        val words = listOf("I ", "don't ", "want ", "a ", "lot ", "for ", "Christ", "mas")
        val timings = listOf(
            10_000L to "I ",
            10_400L to "don't ",
            10_900L to "want ",
            11_400L to "a ",
            11_800L to "lot ",
            12_200L to "for ",
            12_700L to "Christ",
            13_300L to "mas",
        )
        val clusters = LyricsClock.groupIntoWordClustersWithTimings(
            words = words,
            wordTimings = timings,
            lineStartMs = 10_000L,
            lineEndMs = 14_000L,
        )
        assertEquals(7, clusters.size)
        val last = clusters.last()
        assertEquals("Christmas", last.text)
        assertEquals(12_700L, last.startMs)
        assertEquals(14_000L, last.endMs)
    }

    @Test
    fun clusterWordProgressInterpolatesContinuouslyMidWord() {
        val cluster = LyricsClock.WordClusterTiming(
            text = "Christmas",
            startMs = 12_700L,
            endMs = 14_000L,
        )
        assertEquals(0f, LyricsClock.computeClusterWordProgress(12_600L, cluster), 0.001f)
        assertEquals(0f, LyricsClock.computeClusterWordProgress(12_700L, cluster), 0.001f)
        val mid = LyricsClock.computeClusterWordProgress(13_250L, cluster)
        assertTrue("Expected partial mid-word progress in (0, 1), got $mid", mid > 0.35f && mid < 0.50f)
        assertEquals(1f, LyricsClock.computeClusterWordProgress(14_000L, cluster), 0.001f)
        assertEquals(1f, LyricsClock.computeClusterWordProgress(15_000L, cluster), 0.001f)
    }

    @Test
    fun featheredStopsClampCleanlyAroundMidWord() {
        val start = LyricsClock.computeFeatheredStops(-0.2f)
        assertEquals(0f, start.solidEnd, 0.001f)
        assertEquals(0f, start.featherEnd, 0.001f)

        val mid = LyricsClock.computeFeatheredStops(0.50f)
        assertEquals(0.29f, mid.solidEnd, 0.001f)
        assertEquals(0.71f, mid.featherEnd, 0.001f)
        assertEquals(0.42f, mid.featherEnd - mid.solidEnd, 0.001f)

        val edge = LyricsClock.computeFeatheredStops(0.04f)
        assertEquals(0f, edge.solidEnd, 0.001f)
        assertEquals(0.25f, edge.featherEnd, 0.001f)

        val end = LyricsClock.computeFeatheredStops(1.3f)
        assertEquals(1f, end.solidEnd, 0.001f)
        assertEquals(1f, end.featherEnd, 0.001f)
    }

    @Test
    fun activeWordLiftAndGlowRespectReduceMotion() {
        assertEquals(0f, LyricsClock.computeActiveWordLiftDp(0f, reduceMotion = false), 0.001f)
        assertEquals(-2.0f, LyricsClock.computeActiveWordLiftDp(0.5f, reduceMotion = false), 0.01f)
        assertEquals(-2.0f, LyricsClock.computeActiveWordLiftDp(0.8f, reduceMotion = false), 0.01f)
        assertEquals(-2.0f, LyricsClock.computeActiveWordLiftDp(1f, reduceMotion = false), 0.01f)
        assertEquals(0f, LyricsClock.computeActiveWordLiftDp(0.5f, reduceMotion = true), 0.001f)

        assertEquals(0f, LyricsClock.computeActiveWordGlowAlpha(0f), 0.001f)
        assertEquals(0.28f, LyricsClock.computeActiveWordGlowAlpha(0.5f), 0.01f)
        assertEquals(0f, LyricsClock.computeActiveWordGlowAlpha(1f), 0.001f)
    }

    @Test
    fun syntheticLrcClustersDistributeCharWeightedTimingsWhenWordTimingsEmpty() {
        val clusters = LyricsClock.groupIntoWordClustersWithTimings(
            words = listOf("Soft", "lights", "glow"),
            wordTimings = emptyList(),
            lineStartMs = 20_000L,
            lineEndMs = 24_000L,
        )
        assertEquals(3, clusters.size)
        assertEquals("Soft", clusters[0].text)
        assertEquals(20_000L, clusters[0].startMs)
        assertEquals("glow", clusters[2].text)
        assertEquals(24_000L, clusters[2].endMs)
        assertTrue(clusters[1].endMs - clusters[1].startMs > clusters[0].endMs - clusters[0].startMs)
    }

    @Test
    fun stepPositionMsClampsForwardDriftAndSnapsOnSeekOrPause() {
        // Stalled poll at 10_000ms must never drift past 10_350ms
        val clamped = LyricsClock.stepPositionMs(
            displayedMs = 10_350L,
            polledMs = 10_000L,
            frameDeltaMs = 100L,
            isPlaying = true,
        )
        assertEquals(10_350L, clamped)
        val approaching = LyricsClock.stepPositionMs(
            displayedMs = 10_340L,
            polledMs = 10_000L,
            frameDeltaMs = 50L,
            isPlaying = true,
        )
        assertTrue("Expected <= 10350, got $approaching", approaching <= 10_350L)

        // Pause snaps immediately to polled position
        val paused = LyricsClock.stepPositionMs(
            displayedMs = 10_280L,
            polledMs = 10_000L,
            frameDeltaMs = 16L,
            isPlaying = false,
        )
        assertEquals(10_000L, paused)

        // Large seek snaps immediately
        val sought = LyricsClock.stepPositionMs(
            displayedMs = 10_000L,
            polledMs = 45_000L,
            frameDeltaMs = 16L,
            isPlaying = true,
        )
        assertEquals(45_000L, sought)
    }

    @Test
    fun resolveActiveLineIndexNeverHighlightsAtZeroPausedOrJumpsToLine3() {
        // Catalog-style lyrics starting at 0L: paused at 0:00 must return -1
        val catalogStarts = listOf(0L, 12_000L, 24_000L, 36_000L)
        assertEquals(-1, LyricsClock.resolveActiveLineIndex(catalogStarts, polledTimeMs = 0L, isPlaying = false))
        assertEquals(0, LyricsClock.resolveActiveLineIndex(catalogStarts, polledTimeMs = 0L, isPlaying = true))
        assertEquals(1, LyricsClock.resolveActiveLineIndex(catalogStarts, polledTimeMs = 12_500L, isPlaying = true))

        // Duplicate 0L startMs (e.g., lines 0, 1, 2 uninitialized at 0L): never jump to index 2 (line 3)
        val duplicateZeros = listOf(0L, 0L, 0L, 15_000L)
        assertEquals(-1, LyricsClock.resolveActiveLineIndex(duplicateZeros, polledTimeMs = 0L, isPlaying = false))
        assertEquals(0, LyricsClock.resolveActiveLineIndex(duplicateZeros, polledTimeMs = 0L, isPlaying = true))

        // Instrumental intro before first line
        val introStarts = listOf(8_000L, 16_000L, 24_000L)
        assertEquals(-1, LyricsClock.resolveActiveLineIndex(introStarts, polledTimeMs = 3_000L, isPlaying = true))
        assertEquals(0, LyricsClock.resolveActiveLineIndex(introStarts, polledTimeMs = 8_000L, isPlaying = false))
    }
    @Test
    fun precise120HzClockPreservesSubMillisecondProgressAndContinuousSweepLeadsSmoothly() {
        var pos = 10_000.0
        repeat(12) {
            pos = LyricsClock.stepPositionMsPrecise(
                displayedMs = pos,
                polledMs = 10_100L,
                frameDeltaMs = 8.333,
                isPlaying = true,
            )
        }
        // At 120Hz (8.333ms frames) with DRIFT_NUDGE_RATE=0.25, steady-state lead is ~33.3ms (10129.1ms after 12 frames)
        assertTrue("Expected smooth advance near 10100..10135ms, got $pos", pos >= 10_095.0 && pos <= 10_135.0)

        val cluster = LyricsClock.WordClusterTiming(text = "lifeline", startMs = 12_000L, endMs = 13_000L)
        val leadIn = LyricsClock.computeContinuousWordProgress(11_980.0, cluster, overlapMs = 90.0)
        assertTrue("Expected soft look-ahead lead-in > 0 before word start, got $leadIn", leadIn > 0f && leadIn < 0.2f)
        assertEquals(0f, LyricsClock.computeContinuousWordProgress(11_900.0, cluster, overlapMs = 90.0), 0.001f)
        assertEquals(1f, LyricsClock.computeContinuousWordProgress(13_100.0, cluster, overlapMs = 90.0), 0.001f)
    }
}
