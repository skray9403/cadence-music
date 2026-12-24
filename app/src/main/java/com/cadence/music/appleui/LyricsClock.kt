package com.cadence.music.appleui

import kotlin.math.abs

/**
 * Pace-nudging lyrics frame clock:
 * - Smoothly absorbs ExoPlayer position-poll drift without jumping backward or stalling
 * - Hard-jumps only on explicit seeks (> SEEK_JUMP_THRESHOLD_MS)
 */
object LyricsClock {
    const val SEEK_JUMP_THRESHOLD_MS: Long = 750L
    const val DRIFT_NUDGE_RATE: Float = 0.25f

    fun stepPositionMs(
        displayedMs: Long,
        polledMs: Long,
        frameDeltaMs: Long,
        isPlaying: Boolean,
    ): Long {
        if (!isPlaying) return polledMs.coerceAtLeast(0L)
        val drift = polledMs - displayedMs
        if (abs(drift) > SEEK_JUMP_THRESHOLD_MS) {
            return polledMs.coerceAtLeast(0L)
        }
        val clampedDelta = frameDeltaMs.coerceIn(0L, 100L)
        val nudge = (drift * DRIFT_NUDGE_RATE).toLong()
        val next = displayedMs + clampedDelta + nudge
        // Never step backward during normal forward playback
        return next.coerceAtLeast(displayedMs)
    }

    /**
     * Groups contiguous non-whitespace syllable tokens into non-breaking word clusters
     * so karaoke sweeps never wrap mid-word (e.g., "whis" + "per").
     */
    fun groupIntoWordClusters(tokens: List<String>): List<String> {
        if (tokens.isEmpty()) return emptyList()
        val out = mutableListOf<String>()
        val current = StringBuilder()
        for (raw in tokens) {
            if (raw.isEmpty()) continue
            val startsSpace = raw.first().isWhitespace()
            val endsSpace = raw.last().isWhitespace()
            if (startsSpace && current.isNotEmpty()) {
                out.add(current.toString().trim())
                current.clear()
            }
            current.append(raw)
            if (endsSpace && current.isNotEmpty()) {
                out.add(current.toString().trim())
                current.clear()
            }
        }
        if (current.isNotEmpty()) {
            val trimmed = current.toString().trim()
            if (trimmed.isNotEmpty()) out.add(trimmed)
        }
        return out
    }

    /**
     * Computes a continuous 0f..1f fill progress for word [wordIndex] in an active lyric line
     * at [displayedTimeMs]. Uses exact [wordTimings] when available; otherwise distributes
     * duration across words weighted by character count with soft overlap feathering so the
     * karaoke highlight glides smoothly instead of jumping word-to-word.
     */
    fun computeWordFillProgress(
        displayedTimeMs: Long,
        lineStartMs: Long,
        lineEndMs: Long,
        words: List<String>,
        wordIndex: Int,
        wordTimings: List<Pair<Long, String>> = emptyList(),
        featherMs: Long = 140L,
    ): Float {
        if (words.isEmpty() || wordIndex !in words.indices) return 0f
        val safeEnd = lineEndMs.coerceAtLeast(lineStartMs + 400L)
        if (displayedTimeMs <= lineStartMs) return 0f
        if (displayedTimeMs >= safeEnd) return 1f

        if (wordTimings.size == words.size) {
            val wStart = wordTimings[wordIndex].first
            val wNext = if (wordIndex + 1 < wordTimings.size) {
                wordTimings[wordIndex + 1].first
            } else {
                safeEnd
            }
            val wDur = (wNext - wStart).coerceAtLeast(120L)
            return ((displayedTimeMs - wStart).toFloat() / wDur.toFloat()).coerceIn(0f, 1f)
        }

        val weights = words.map { it.length.coerceAtLeast(2).toFloat() }
        val totalWeight = weights.sum().coerceAtLeast(1f)
        var prefix = 0f
        for (i in 0 until wordIndex) prefix += weights[i]
        val lineDur = (safeEnd - lineStartMs).toFloat()
        val wStart = lineStartMs + (prefix / totalWeight) * lineDur
        val wSpan = ((weights[wordIndex] / totalWeight) * lineDur).coerceAtLeast(120f)
        val effectiveStart = (wStart - featherMs * 0.35f).coerceAtLeast(lineStartMs.toFloat())
        val effectiveDur = (wSpan + featherMs * 0.7f).coerceAtLeast(140f)
        return ((displayedTimeMs.toFloat() - effectiveStart) / effectiveDur).coerceIn(0f, 1f)
    }
}
