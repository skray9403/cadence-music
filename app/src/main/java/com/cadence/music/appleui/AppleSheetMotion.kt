package com.cadence.music.appleui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs

data class SharedContainerTransform(
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float,
    val cornerRadiusDp: Float,
)

data class SharedContainerClipRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val cornerRadiusDp: Float,
)

/**
 * Critically damped GPU sheet physics and swipe-to-skip thresholds:
 * - SLIDE_STIFFNESS = 195f (~0.45s critically damped response)
 * - Velocity/fraction-adaptive collapse damping
 * - Clean horizontal swipe-to-skip threshold for MiniPlayer & Now Playing header
 * - Pure shared-container morph, receding browse card, and MiniPlayer dissolve helpers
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

    fun computeRecedingBrowseScale(progress: Float, reduceMotion: Boolean): Float {
        if (reduceMotion) return 1f
        return 1f - 0.08f * progress.coerceIn(0f, 1f)
    }

    fun computeRecedingBrowseRadiusDp(progress: Float, reduceMotion: Boolean): Float {
        if (reduceMotion) return 0f
        return 18f * progress.coerceIn(0f, 1f)
    }

    fun computeMiniPlayerDissolveAlpha(progress: Float): Float {
        return (1f - progress.coerceIn(0f, 1f) / 0.18f).coerceIn(0f, 1f)
    }

    fun computeSharedContainerTransform(
        progress: Float,
        miniRect: Rect,
        fullWidthPx: Float,
        fullHeightPx: Float,
        reduceMotion: Boolean,
    ): SharedContainerTransform {
        val p = progress.coerceIn(0f, 1f)
        return SharedContainerTransform(
            scaleX = 1f,
            scaleY = 1f,
            translationX = 0f,
            translationY = computeSheetTranslationY(p, fullHeightPx, reduceMotion),
            cornerRadiusDp = if (reduceMotion) 0f else 32f * (1f - p),
        )
    }

    /**
     * Pure GPU rounded-rect clip bounds interpolating directly from the floating bottom MiniPlayer
     * pill ([miniRect], 28dp pill corners) into the full-screen viewport ([fullWidthPx] x [fullHeightPx],
     * 0dp corners) without scaling/squashing any child content.
     */
    fun computeSharedContainerClipRect(
        progress: Float,
        miniRect: Rect,
        fullWidthPx: Float,
        fullHeightPx: Float,
        reduceMotion: Boolean,
    ): SharedContainerClipRect {
        val p = progress.coerceIn(0f, 1f)
        val w = fullWidthPx.coerceAtLeast(1f)
        val h = fullHeightPx.coerceAtLeast(1f)
        if (reduceMotion || miniRect == Rect.Zero || miniRect.width <= 10f || miniRect.height <= 10f) {
            return SharedContainerClipRect(
                left = 0f,
                top = 0f,
                right = w,
                bottom = h,
                cornerRadiusDp = if (reduceMotion) 0f else 32f * (1f - p),
            )
        }
        return SharedContainerClipRect(
            left = miniRect.left * (1f - p),
            top = miniRect.top * (1f - p),
            right = miniRect.right + (w - miniRect.right) * p,
            bottom = miniRect.bottom + (h - miniRect.bottom) * p,
            cornerRadiusDp = 28f * (1f - p),
        )
    }

    /**
     * Delays full-screen player controls fade-in until the rising shared artwork has cleared the
     * lower title/scrubber band (p >= 0.46f), preventing text/artwork overlap mid-expansion.
     */
    fun computeExpandedControlsAlpha(progress: Float, reduceMotion: Boolean): Float {
        if (reduceMotion) return 1f
        val p = progress.coerceIn(0f, 1f)
        return ((p - 0.46f) / 0.40f).coerceIn(0f, 1f)
    }

    fun computeHeaderMorphProgress(isCompactMode: Boolean): Float = if (isCompactMode) 1f else 0f

    fun computeModeBodyReveal(morphProgress: Float, reduceMotion: Boolean): Pair<Float, Float> {
        val p = morphProgress.coerceIn(0f, 1f)
        val tyDp = if (reduceMotion) 0f else (1f - p) * 20f
        return Pair(p, tyDp)
    }
}
