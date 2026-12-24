package com.cadence.music.lyrics

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure-Kotlin 6-second vocal-band envelope cross-correlation offset estimator for local .lrc files.
 * Compares 50ms vocal-band energy frames against expected lyric activity windows to recover +-3s drift.
 */
object LyricsAutoSyncEngine {
    const val FRAME_MS: Int = 50
    const val MAX_OFFSET_MS: Long = 3_000L

    fun estimateOffsetMs(
        vocalEnergyEnvelope: FloatArray,
        lyricStartTimesMs: List<Long>,
        windowStartMs: Long = 0L,
        frameMs: Int = FRAME_MS,
        maxOffsetMs: Long = MAX_OFFSET_MS,
    ): Long {
        if (vocalEnergyEnvelope.isEmpty() || lyricStartTimesMs.isEmpty()) return 0L
        val n = vocalEnergyEnvelope.size
        val lyricActivity = FloatArray(n)
        for (t in lyricStartTimesMs) {
            val rel = t - windowStartMs
            val startIdx = (rel / frameMs).toInt()
            // Each lyric onset expects vocal energy over the next ~1.2s (24 frames)
            for (k in 0 until 24) {
                val idx = startIdx + k
                if (idx in 0 until n) lyricActivity[idx] = 1f
            }
        }
        val maxLag = (maxOffsetMs / frameMs).toInt().coerceAtMost(n / 2)
        var bestLag = 0
        var bestCorr = Float.NEGATIVE_INFINITY
        for (lag in -maxLag..maxLag) {
            var corr = 0f
            for (i in 0 until n) {
                val j = i + lag
                if (j in 0 until n) {
                    corr += vocalEnergyEnvelope[j] * lyricActivity[i]
                }
            }
            if (corr > bestCorr || (corr == bestCorr && abs(lag) < abs(bestLag))) {
                bestCorr = corr
                bestLag = lag
            }
        }
        return bestLag.toLong() * frameMs
    }
}
