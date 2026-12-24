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
}
