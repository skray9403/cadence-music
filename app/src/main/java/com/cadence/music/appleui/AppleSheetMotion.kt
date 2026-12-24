package com.cadence.music.appleui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import kotlin.math.abs

/**
 * Critically damped GPU sheet physics and swipe-to-skip thresholds:
 * - SLIDE_STIFFNESS = 195f (~0.45s critically damped response)
 * - Velocity/fraction-adaptive collapse damping
 * - Clean horizontal swipe-to-skip threshold for MiniPlayer & Now Playing header
 */
object AppleSheetMotion {
    const val SLIDE_STIFFNESS: Float = 195f
    const val SLIDE_SETTLED_PX: Float = 0.5f
    const val SWIPE_SKIP_THRESHOLD_DP: Float = 44f
    const val SWIPE_SKIP_VELOCITY_PX: Float = 650f

    enum class SwipeSkipDirection { NONE, NEXT, PREVIOUS }

    fun collapseDampingFor(progress: Float, velocityPxPerSec: Float): Float {
        val clamped = progress.coerceIn(0f, 1f)
        return if (abs(velocityPxPerSec) > 450f && clamped > 0.25f) {
            Spring.DampingRatioLowBouncy
        } else {
            Spring.DampingRatioNoBouncy
        }
    }

    fun sheetSpring(
        dampingRatio: Float = Spring.DampingRatioNoBouncy,
        stiffness: Float = SLIDE_STIFFNESS,
    ): SpringSpec<Float> = SpringSpec(
        dampingRatio = dampingRatio,
        stiffness = stiffness,
        visibilityThreshold = 0.0005f,
    )

    fun resolveHorizontalSwipeSkip(
        totalDragX: Float,
        velocityX: Float,
        thresholdPx: Float,
    ): SwipeSkipDirection = when {
        totalDragX <= -thresholdPx || velocityX <= -SWIPE_SKIP_VELOCITY_PX -> SwipeSkipDirection.NEXT
        totalDragX >= thresholdPx || velocityX >= SWIPE_SKIP_VELOCITY_PX -> SwipeSkipDirection.PREVIOUS
        else -> SwipeSkipDirection.NONE
    }

    fun computeSheetTranslationY(progress: Float, fullHeightPx: Float, reduceMotion: Boolean): Float {
        if (reduceMotion) return 0f
        return (1f - progress.coerceIn(0f, 1f)) * fullHeightPx.coerceAtLeast(0f)
    }
}
