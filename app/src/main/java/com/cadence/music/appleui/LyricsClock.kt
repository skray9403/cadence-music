package com.cadence.music.appleui

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Pace-nudging lyrics frame clock:
 * - Smoothly absorbs ExoPlayer position-poll drift without jumping backward or stalling
 * - Clamps forward interpolation to MAX_INTERPOLATION_AHEAD_MS so stalls never drift ahead
 * - Hard-jumps only on explicit seeks (> SEEK_JUMP_THRESHOLD_MS) or pause
 */
object LyricsClock {
    const val SEEK_JUMP_THRESHOLD_MS: Long = 750L
    const val MAX_INTERPOLATION_AHEAD_MS: Long = 350L
    const val DRIFT_NUDGE_RATE: Float = 0.25f
    const val DEFAULT_FEATHER_WIDTH: Float = 0.42f
    const val ACTIVE_WORD_MAX_LIFT_DP: Float = 2.0f
    const val ACTIVE_WORD_GLOW_MAX_ALPHA: Float = 0.28f
    const val ACTIVE_WORD_GLOW_BLUR_RADIUS: Float = 10f

    data class FeatheredStops(
        val solidEnd: Float,
        val featherEnd: Float,
    )

    data class WordClusterTiming(
        val text: String,
        val startMs: Long,
        val endMs: Long,
    )

    fun stepPositionMs(
        displayedMs: Long,
        polledMs: Long,
        frameDeltaMs: Long,
        isPlaying: Boolean,
    ): Long {
        val safePolled = polledMs.coerceAtLeast(0L)
        if (!isPlaying) return safePolled
        val drift = safePolled - displayedMs
        if (abs(drift) > SEEK_JUMP_THRESHOLD_MS) {
            return safePolled
        }
        val clampedDelta = frameDeltaMs.coerceIn(0L, 100L)
        val nudge = (drift * DRIFT_NUDGE_RATE).toLong()
        val maxAllowed = safePolled + MAX_INTERPOLATION_AHEAD_MS
        val next = (displayedMs + clampedDelta + nudge).coerceAtMost(maxAllowed)
        // Never step backward during normal forward playback
        return next.coerceAtLeast(displayedMs.coerceAtMost(maxAllowed))
    }

    /**
     * Sub-millisecond Double-precision frame clock for 120Hz displays (8.333ms frames)
     * eliminating integer-division speed loss and sub-4ms drift deadbands.
     */
    fun stepPositionMsPrecise(
        displayedMs: Double,
        polledMs: Long,
        frameDeltaMs: Double,
        isPlaying: Boolean,
    ): Double {
        val safePolled = polledMs.coerceAtLeast(0L).toDouble()
        if (!isPlaying) return safePolled
        val drift = safePolled - displayedMs
        if (abs(drift) > SEEK_JUMP_THRESHOLD_MS) {
            return safePolled
        }
        val clampedDelta = frameDeltaMs.coerceIn(0.0, 100.0)
        // Deadband absorbs coarse ExoPlayer polling jitter so 120Hz shimmer never micro-judders
        val nudge = if (abs(drift) < 10.0) 0.0 else drift * 0.18
        val maxAllowed = safePolled + MAX_INTERPOLATION_AHEAD_MS.toDouble()
        val next = (displayedMs + clampedDelta + nudge).coerceAtMost(maxAllowed)
        return next.coerceAtLeast(displayedMs.coerceAtMost(maxAllowed))
    }

    /**
     * Continuous 0f..1f word sweep progress with gentle look-ahead overlap so the luminous
     * highlight glides seamlessly across word boundaries like Apple Music.
     */
    fun computeContinuousWordProgress(
        displayedTimeMs: Double,
        cluster: WordClusterTiming,
        overlapMs: Double = 90.0,
    ): Float {
        val effectiveStart = (cluster.startMs.toDouble() - overlapMs * 0.45).coerceAtLeast(0.0)
        val effectiveEnd = cluster.endMs.toDouble() + overlapMs * 0.35
        if (displayedTimeMs <= effectiveStart) return 0f
        if (displayedTimeMs >= effectiveEnd) return 1f
        val duration = (effectiveEnd - effectiveStart).coerceAtLeast(140.0)
        return ((displayedTimeMs - effectiveStart) / duration).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Resolves the active lyric line index for [polledTimeMs].
     * - Returns -1 when paused at 0:00 so no mid-song or intro line is stuck highlighted.
     * - Returns -1 during instrumental intros before the first line starts.
     * - If multiple lines share startMs <= 0L at 0:00 while playing, returns the first matching
     *   line instead of jumping ahead to a later line via indexOfLast.
     */
    fun resolveActiveLineIndex(
        lineStartTimesMs: List<Long>,
        polledTimeMs: Long,
        isPlaying: Boolean = true,
    ): Int {
        if (lineStartTimesMs.isEmpty()) return -1
        val safeTime = polledTimeMs.coerceAtLeast(0L)
        if (!isPlaying && safeTime == 0L) return -1
        if (safeTime < lineStartTimesMs.first()) return -1
        if (safeTime == 0L) {
            return lineStartTimesMs.indexOfFirst { it <= 0L }
        }
        return lineStartTimesMs.indexOfLast { safeTime >= it }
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

    /**
     * Computes a continuous 0f..1f horizontal sweep fraction across an active lyric line
     * for Brush.horizontalGradient sub-word liquid karaoke fill (zero chunky word-to-word jumps).
     * Anchors precisely to [wordTimings] when present, interpolating smoothly between word timestamps.
     */
    fun computeLineSweepFraction(
        displayedTimeMs: Long,
        lineStartMs: Long,
        lineEndMs: Long,
        words: List<String>,
        wordTimings: List<Pair<Long, String>> = emptyList(),
    ): Float {
        if (words.isEmpty()) return 0f
        val safeEnd = lineEndMs.coerceAtLeast(lineStartMs + 400L)
        if (displayedTimeMs <= lineStartMs) return 0f
        if (displayedTimeMs >= safeEnd) return 1f

        if (wordTimings.size == words.size && wordTimings.isNotEmpty()) {
            val charCounts = words.map { (it.length + 1).coerceAtLeast(2).toFloat() }
            val totalChars = charCounts.sum().coerceAtLeast(1f)
            var prefixChars = 0f
            for (i in wordTimings.indices) {
                val wStart = wordTimings[i].first
                val wEnd = if (i + 1 < wordTimings.size) wordTimings[i + 1].first else safeEnd
                val span = (wEnd - wStart).coerceAtLeast(80L)
                if (displayedTimeMs < wStart) {
                    return (prefixChars / totalChars).coerceIn(0f, 1f)
                }
                if (displayedTimeMs <= wEnd || i == wordTimings.lastIndex) {
                    val within = ((displayedTimeMs - wStart).toFloat() / span.toFloat()).coerceIn(0f, 1f)
                    return ((prefixChars + charCounts[i] * within) / totalChars).coerceIn(0f, 1f)
                }
                prefixChars += charCounts[i]
            }
            return 1f
        }

        return ((displayedTimeMs - lineStartMs).toFloat() / (safeEnd - lineStartMs).toFloat()).coerceIn(0f, 1f)
    }

    /**
     * Groups contiguous non-whitespace syllable tokens and their timestamps into whole-word
     * clusters so karaoke sweeps never split a word across lines (e.g., "Christ" + "mas" -> "Christmas").
     */
    fun groupIntoWordClustersWithTimings(
        words: List<String>,
        wordTimings: List<Pair<Long, String>>,
        lineStartMs: Long,
        lineEndMs: Long,
    ): List<WordClusterTiming> {
        if (words.isEmpty()) return emptyList()
        val safeEnd = lineEndMs.coerceAtLeast(lineStartMs + 400L)
        if (wordTimings.size != words.size || wordTimings.isEmpty()) {
            val hasWhitespaceBoundaries = words.any { it.isNotEmpty() && (it.first().isWhitespace() || it.last().isWhitespace()) }
            val grouped = if (hasWhitespaceBoundaries) {
                groupIntoWordClusters(words)
            } else {
                words.map { it.trim() }.filter { it.isNotEmpty() }
            }
            if (grouped.isEmpty()) return emptyList()
            val weights = grouped.map { it.length.coerceAtLeast(2).toFloat() }
            val totalWeight = weights.sum().coerceAtLeast(1f)
            val lineDur = (safeEnd - lineStartMs).coerceAtLeast(400L).toFloat()
            var cursor = lineStartMs.toFloat()
            return grouped.mapIndexed { idx, word ->
                val span = (weights[idx] / totalWeight) * lineDur
                val start = cursor.toLong()
                val end = if (idx == grouped.lastIndex) safeEnd else (cursor + span).toLong().coerceAtLeast(start + 80L)
                cursor += span
                WordClusterTiming(
                    text = word,
                    startMs = start,
                    endMs = end,
                )
            }
        }
        val clusters = mutableListOf<WordClusterTiming>()
        val textBuilder = StringBuilder()
        var clusterStart = wordTimings.first().first
        var clusterEnd = safeEnd

        fun flush() {
            val word = textBuilder.toString().trim()
            if (word.isNotEmpty()) {
                clusters.add(
                    WordClusterTiming(
                        text = word,
                        startMs = clusterStart,
                        endMs = clusterEnd.coerceAtLeast(clusterStart + 120L),
                    )
                )
            }
            textBuilder.clear()
        }

        for (i in words.indices) {
            val raw = words[i]
            if (raw.isEmpty()) continue
            val tokenStart = wordTimings[i].first
            val tokenEnd = if (i + 1 < wordTimings.size) wordTimings[i + 1].first else safeEnd
            val startsSpace = raw.first().isWhitespace()
            val endsSpace = raw.last().isWhitespace()
            if (startsSpace && textBuilder.isNotEmpty()) {
                flush()
            }
            if (textBuilder.isEmpty()) {
                clusterStart = tokenStart
            }
            textBuilder.append(raw)
            clusterEnd = tokenEnd
            if (endsSpace && textBuilder.isNotEmpty()) {
                flush()
            }
        }
        if (textBuilder.isNotEmpty()) {
            flush()
        }
        return clusters
    }

    /**
     * Continuous 0f..1f progress across a whole-word cluster [cluster] at [displayedTimeMs].
     */
    fun computeClusterWordProgress(
        displayedTimeMs: Long,
        cluster: WordClusterTiming,
    ): Float {
        if (displayedTimeMs <= cluster.startMs) return 0f
        if (displayedTimeMs >= cluster.endMs) return 1f
        val duration = (cluster.endMs - cluster.startMs).coerceAtLeast(120L).toFloat()
        return ((displayedTimeMs - cluster.startMs).toFloat() / duration).coerceIn(0f, 1f)
    }

    /**
     * Computes clamped left-to-right gradient stops with a soft ~18% feathered transition edge
     * from White(1.0f) to White(0.38f).
     */
    fun computeFeatheredStops(
        wordProgress: Float,
        featherWidth: Float = DEFAULT_FEATHER_WIDTH,
    ): FeatheredStops {
        val p = wordProgress.coerceIn(0f, 1f)
        if (p <= 0f) return FeatheredStops(0f, 0f)
        if (p >= 1f) return FeatheredStops(1f, 1f)
        val half = featherWidth.coerceIn(0f, 1f) * 0.5f
        val solidEnd = (p - half).coerceIn(0f, 1f)
        val featherEnd = (p + half).coerceIn(solidEnd, 1f)
        return FeatheredStops(solidEnd = solidEnd, featherEnd = featherEnd)
    }

    /**
     * Subtle upward lift (0dp to -2dp) with smooth cubic ease-out that gently holds through
     * the active word instead of bouncing down mid-word. Suppressed to 0dp when [reduceMotion] is true.
     */
    fun computeActiveWordLiftDp(
        wordProgress: Float,
        reduceMotion: Boolean,
    ): Float {
        if (reduceMotion) return 0f
        val p = wordProgress.coerceIn(0f, 1f)
        if (p <= 0f) return 0f
        val t = (p / 0.45f).coerceIn(0f, 1f)
        val inv = 1f - t
        val eased = 1f - inv * inv * inv
        return -ACTIVE_WORD_MAX_LIFT_DP * eased
    }

    /**
     * Gentle white text shadow glow alpha (peaks at 0.28f mid-word).
     */
    fun computeActiveWordGlowAlpha(wordProgress: Float): Float {
        val p = wordProgress.coerceIn(0f, 1f)
        if (p <= 0f || p >= 1f) return 0f
        return ACTIVE_WORD_GLOW_MAX_ALPHA * sin(p * PI).toFloat()
    }

    /**
     * Progressive Apple Music depth-of-field blur radius (dp) for inactive lyric lines.
     */
    fun computeInactiveLineBlurDp(distanceFromActive: Int, reduceMotion: Boolean): Float {
        if (reduceMotion || distanceFromActive <= 0) return 0f
        return when (distanceFromActive) {
            1 -> 0.8f
            2 -> 1.6f
            else -> 2.8f
        }
    }
}
