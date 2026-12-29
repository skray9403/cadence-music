package com.cadence.music.appleui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.ui.geometry.Rect
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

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

data class FlyingArtworkTransform(
    val scale: Float,
    val translationX: Float,
    val translationY: Float,
    val cornerRadiusDp: Float,
)

/**
 * Clean-room Jetpack Compose port of ivanvorobei/SPStorkController (MIT, MotionBook)
 * paired with jtrivedi/Wave (MIT) spring retargeting:
 * - SPStorkController modal sheet presentation constants (translateForDismiss = 240dp,
 *   cornerRadius = 10dp, receding parent card scale, scroll-to-dismiss handoff)
 * - Critically damped GPU sheet physics (SLIDE_STIFFNESS = 340f) + velocity-adaptive collapse
 * - Shared-container clip morph, flying artwork handoff, and MiniPlayer dissolve helpers
 */
object AppleSheetMotion {
    const val SLIDE_STIFFNESS: Float = 340f
    const val SLIDE_SETTLED_PX: Float = 0.5f
    const val SWIPE_SKIP_THRESHOLD_DP: Float = 44f
    const val SWIPE_SKIP_VELOCITY_PX: Float = 650f
    const val FAST_FLICK_COLLAPSE_DAMPING: Float = 0.84f
    const val FLYING_ART_HANDOFF_PROGRESS: Float = 0.995f
    const val CONTAINER_FADE_IN_START_PROGRESS: Float = 0.08f
    const val CONTAINER_FADE_IN_END_PROGRESS: Float = 0.82f
    const val BOTTOM_CHROME_SLIDE_END_PROGRESS: Float = 0.35f
    /** SPStorkController default downward drag distance (dp) that commits dismiss. */
    const val STORK_TRANSLATE_FOR_DISMISS_DP: Float = 240f
    /** SPStorkController default modal sheet corner radius (dp). */
    const val STORK_CORNER_RADIUS_DP: Float = 10f
    /** SPStorkController receding background dim alpha at full expansion. */
    const val STORK_ALPHA_DIM: Float = 0.40f

    enum class SwipeSkipDirection { NONE, NEXT, PREVIOUS }

    /**
     * SPStorkController (MIT) + Wave (MIT) dismiss decision:
     * Dismisses (0f) if the user dragged down >= STORK_TRANSLATE_FOR_DISMISS_DP (240dp)
     * without an upward flick, OR if Wave's exponential momentum projection lands on 0f.
     */
    fun resolveStorkDismissTarget(
        currentProgress: Float,
        velocityPxPerSec: Float,
        fullTravelPx: Float,
        densityScale: Float,
    ): Float {
        val travel = fullTravelPx.coerceAtLeast(1f)
        val draggedDownPx = (1f - currentProgress.coerceIn(0f, 1f)) * travel
        val storkThresholdPx = STORK_TRANSLATE_FOR_DISMISS_DP * densityScale.coerceAtLeast(1f)
        if (draggedDownPx >= storkThresholdPx && velocityPxPerSec >= -100f) {
            return 0f
        }
        return AppleMotion.resolveSnapTargetPx(
            currentProgress = currentProgress,
            velocityPxPerSec = velocityPxPerSec,
            fullTravelPx = travel,
        )
    }

    fun collapseDampingFor(progress: Float, velocityPxPerSec: Float): Float {
        val clamped = progress.coerceIn(0f, 1f)
        return if (abs(velocityPxPerSec) > 450f && clamped > 0.25f) {
            FAST_FLICK_COLLAPSE_DAMPING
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
        return (1f - progress.coerceIn(0f, 1f) / 0.28f).coerceIn(0f, 1f)
    }

    /**
     * Keeps the MiniPlayer pill opaque through p = 0.08f (while the sheet backdrop reaches full
     * opacity by p = 0.14f) then dissolves cleanly over p = 0.08f..0.20f so underlying list rows
     * never bleed through a semi-transparent pill during dismiss.
     */
    fun computeMiniPlayerHandoffAlpha(progress: Float): Float {
        val p = progress.coerceIn(0f, 1f)
        return (1f - p / 0.18f).coerceIn(0f, 1f)
    }

    /**
     * Reveals Now Playing controls after the MiniPlayer has dissolved and artwork is mid-flight
     * (p = 0.35f..0.82f), eliminating double-text overlap with the MiniPlayer pill.
     */
    fun computeSheetBodyRevealAlpha(progress: Float, reduceMotion: Boolean): Float {
        if (reduceMotion) return 1f
        val p = progress.coerceIn(0f, 1f)
        return ((p - 0.35f) / 0.47f).coerceIn(0f, 1f)
    }

    /**
     * Slides the bottom 4-tab pill and detached Search circle smoothly down off-screen
     * over p = 0.00f..0.35f during Now Playing expansion (matching Apple Music Android).
     */
    fun computeBottomChromeSlideDownPx(
        progress: Float,
        chromeSlideDistancePx: Float,
        reduceMotion: Boolean,
    ): Float {
        if (reduceMotion) return 0f
        val p = (progress.coerceIn(0f, 1f) / BOTTOM_CHROME_SLIDE_END_PROGRESS).coerceIn(0f, 1f)
        return p * chromeSlideDistancePx.coerceAtLeast(0f)
    }

    /**
     * Translates sheet content (3:4 portrait poster and header) in lockstep with the moving
     * rounded-card clipRect.top so dragging down slides the poster cleanly as one solid iOS
     * sheet instead of slicing off the top or clipping the poster out of view.
     */
    fun computeSheetContentTranslationY(
        progress: Float,
        miniRect: Rect,
        fullHeightPx: Float,
        reduceMotion: Boolean,
    ): Float {
        if (reduceMotion) return 0f
        val p = progress.coerceIn(0f, 1f)
        val hasAnchor = miniRect != Rect.Zero && miniRect.width > 10f && miniRect.height > 10f
        return if (hasAnchor) {
            miniRect.top * (1f - p)
        } else {
            (1f - p) * fullHeightPx.coerceAtLeast(0f)
        }
    }

    /**
     * Smoothly fades in the full-width tinted backdrop over p = 0.08f..0.82f behind the
     * detached flying artwork (zero narrow pill-box shutter clip).
     */
    fun computeContainerBackdropAlpha(progress: Float, reduceMotion: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        if (reduceMotion) return p
        return ((p - CONTAINER_FADE_IN_START_PROGRESS) / (CONTAINER_FADE_IN_END_PROGRESS - CONTAINER_FADE_IN_START_PROGRESS))
            .coerceIn(0f, 1f)
    }

    /**
     * Unified GPU card morph transform (TransformOrigin(0f, 0f)) that scales and translates the
     * entire Now Playing sheet as one solid rounded portrait card from [anchorRect] (bottom-left
     * MiniPlayer artwork slot) into the full-screen viewport with scale-compensated corner radius.
     */
    /**
     * Flush-top Apple Music expanding card clip bounds anchored to [anchorRect] (bottom-left
     * MiniPlayer artwork slot). Horizontal expansion leads vertical expansion (ease-out quad)
     * so the card widens cleanly without forming a narrow vertical tube, while cardTop starts
     * flush at anchorRect.top (zero floating box above the MiniPlayer) and corners round smoothly
     * from 8dp -> 28dp mid-flight -> 0dp at full screen.
     */
    /**
     * Normalized horizontal/scale expansion progress for the shared artwork (both Portrait Poster
     * and Square Artwork). Reaches 1.0 (full width / resting size) by p = 0.58 so the final 42%
     * of the transition is a rigid full-width rounded sheet glide upward, matching real Apple Music
     * (frames 1000148554 -> 1000148562).
     */
    fun computeArtworkExpandProgress(progress: Float): Float {
        val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        return (p / 0.58f).coerceIn(0f, 1f)
    }

    /**
     * Full-width rising sheet backdrop alpha: stays near 0 through p = 0.10 so only the crisp
     * expanding artwork rises from the mini-player slot, then ramps smoothly 0 -> 1 over
     * p = 0.10..0.55 behind the expanding artwork (matching real Apple Music frames 1000148556-59).
     */
    fun computeRisingSheetAlpha(progress: Float, reduceMotion: Boolean): Float {
        val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        if (reduceMotion) return p
        return ((p - 0.10f) / 0.45f).coerceIn(0f, 1f)
    }

    /**
     * Top corner radius (dp) of the full-width rising sheet: holds 28dp while gliding up through
     * p = 0.92 (visible below the dimmed Home header in frame 1000148562), then flattens cleanly
     * to 0dp as the sheet settles full-screen.
     */
    fun computeRisingSheetTopCornerDp(progress: Float, reduceMotion: Boolean): Float {
        val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        if (reduceMotion || p >= 0.999f) return 0f
        return if (p <= 0.92f) {
            28f
        } else {
            28f * ((1f - p) / 0.08f).coerceIn(0f, 1f)
        }
    }

    /**
     * Corner radius (dp) for the expanding portrait poster card: starts at 8dp (mini thumbnail),
     * rounds to 28dp to match the rising sheet top corners while expanding, then flattens to 0dp
     * at full-screen settle.
     */
    fun computePosterMorphCornerDp(progress: Float, reduceMotion: Boolean): Float {
        val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        if (reduceMotion || p >= 0.999f) return 0f
        val expandT = (p / 0.30f).coerceIn(0f, 1f)
        val baseCorner = 8f + (28f - 8f) * expandT
        return if (p <= 0.92f) {
            baseCorner
        } else {
            baseCorner * ((1f - p) / 0.08f).coerceIn(0f, 1f)
        }
    }

    fun computeAppleCardClipRect(
        progress: Float,
        anchorRect: Rect,
        fullWidthPx: Float,
        fullHeightPx: Float,
        reduceMotion: Boolean,
    ): SharedContainerClipRect {
        val p = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        val w = if (fullWidthPx.isFinite()) fullWidthPx.coerceAtLeast(1f) else 1f
        val h = if (fullHeightPx.isFinite()) fullHeightPx.coerceAtLeast(1f) else 1f
        if (reduceMotion || p >= 0.999f) {
            return SharedContainerClipRect(
                left = 0f,
                top = 0f,
                right = w,
                bottom = h,
                cornerRadiusDp = 0f,
            )
        }
        val hasAnchor = anchorRect != Rect.Zero &&
            anchorRect.left.isFinite() && anchorRect.top.isFinite() &&
            anchorRect.right.isFinite() && anchorRect.bottom.isFinite() &&
            anchorRect.width > 10f && anchorRect.height > 10f
        if (!hasAnchor) {
            return SharedContainerClipRect(
                left = 0f,
                top = computeSheetTranslationY(p, h, reduceMotion = false),
                right = w,
                bottom = h,
                cornerRadiusDp = 28f * (1f - p),
            )
        }
        val wP = 1f - (1f - p) * (1f - p)
        val safeTop = anchorRect.top.coerceIn(0f, (h - 1f).coerceAtLeast(0f))
        val safeBottom = anchorRect.bottom.coerceIn((safeTop + 1f).coerceAtMost(h), h)
        val safeLeft = anchorRect.left.coerceIn(0f, (w - 1f).coerceAtLeast(0f))
        val safeRight = anchorRect.right.coerceIn((safeLeft + 1f).coerceAtMost(w), w)
        val cornerDp = (8f * (1f - p) + 28f * sin(p * PI).toFloat()).coerceIn(0f, 28f)
        return SharedContainerClipRect(
            left = safeLeft * (1f - wP),
            top = safeTop * (1f - p),
            right = safeRight + (w - safeRight) * wP,
            bottom = safeBottom + (h - safeBottom) * wP,
            cornerRadiusDp = cornerDp,
        )
    }

    fun computeUnifiedCardMorphTransform(
        progress: Float,
        anchorRect: Rect,
        fullWidthPx: Float,
        fullHeightPx: Float,
        reduceMotion: Boolean,
    ): SharedContainerTransform {
        val p = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
        if (reduceMotion || p >= 0.999f) {
            return SharedContainerTransform(
                scaleX = 1f,
                scaleY = 1f,
                translationX = 0f,
                translationY = 0f,
                cornerRadiusDp = 0f,
            )
        }
        val safeW = fullWidthPx.coerceAtLeast(1f)
        val safeH = fullHeightPx.coerceAtLeast(1f)
        val hasAnchor = anchorRect != Rect.Zero && anchorRect.width > 10f && anchorRect.height > 10f
        if (!hasAnchor) {
            return SharedContainerTransform(
                scaleX = 1f,
                scaleY = 1f,
                translationX = 0f,
                translationY = computeSheetTranslationY(p, safeH, reduceMotion = false),
                cornerRadiusDp = 28f * (1f - p),
            )
        }
        val startScale = (anchorRect.width / safeW).coerceIn(0.10f, 0.50f)
        val currentScale = startScale + (1f - startScale) * p
        val startY = (anchorRect.bottom - safeH * startScale).coerceIn(0f, anchorRect.top.coerceAtLeast(0f))
        val visualCornerDp = (14f + 36f * p) * (1f - p)
        val compensatedCornerDp = (visualCornerDp / currentScale).coerceAtMost(160f)
        return SharedContainerTransform(
            scaleX = currentScale,
            scaleY = currentScale,
            translationX = anchorRect.left * (1f - p),
            translationY = startY * (1f - p),
            cornerRadiusDp = compensatedCornerDp,
        )
    }

    /**
     * Uniform aspect-locked scale (scaleX = scaleY) plus translation anchored to [miniRect]
     * (the bottom-left MiniPlayer thumbnail slot) using TransformOrigin(0f, 0f) and corner radius
     * animating smoothly from 28dp down to 0dp.
     */
    fun computeSharedContainerTransform(
        progress: Float,
        miniRect: Rect,
        fullWidthPx: Float,
        fullHeightPx: Float,
        reduceMotion: Boolean,
    ): SharedContainerTransform {
        val p = progress.coerceIn(0f, 1f)
        if (reduceMotion) {
            return SharedContainerTransform(
                scaleX = 1f,
                scaleY = 1f,
                translationX = 0f,
                translationY = 0f,
                cornerRadiusDp = 0f,
            )
        }
        val safeW = fullWidthPx.coerceAtLeast(1f)
        val hasAnchor = miniRect != Rect.Zero && miniRect.width > 10f && miniRect.height > 10f
        if (!hasAnchor) {
            return SharedContainerTransform(
                scaleX = 1f,
                scaleY = 1f,
                translationX = 0f,
                translationY = computeSheetTranslationY(p, fullHeightPx, reduceMotion = false),
                cornerRadiusDp = 28f * (1f - p),
            )
        }
        val startScale = (miniRect.width / safeW).coerceIn(0.05f, 1f)
        val uniformScale = startScale + (1f - startScale) * p
        return SharedContainerTransform(
            scaleX = uniformScale,
            scaleY = uniformScale,
            translationX = miniRect.left * (1f - p),
            translationY = miniRect.top * (1f - p),
            cornerRadiusDp = 28f * (1f - p),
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
     * Portrait-card clip bounds interpolating cleanly from [anchorRect] (bottom-left MiniPlayer
     * artwork slot, or miniPillRect fallback) into the full-screen viewport with smooth X/Y
     * corner rounding so the sheet expands/collapses as a cohesive portrait card in all modes.
     */
    fun computePortraitCardClipRect(
        progress: Float,
        anchorRect: Rect,
        fullWidthPx: Float,
        fullHeightPx: Float,
        reduceMotion: Boolean,
    ): SharedContainerClipRect {
        val p = progress.coerceIn(0f, 1f)
        val w = fullWidthPx.coerceAtLeast(1f)
        val h = fullHeightPx.coerceAtLeast(1f)
        if (reduceMotion || anchorRect == Rect.Zero || anchorRect.width <= 10f || anchorRect.height <= 10f) {
            return SharedContainerClipRect(
                left = 0f,
                top = 0f,
                right = w,
                bottom = h,
                cornerRadiusDp = if (reduceMotion) 0f else 28f * (1f - p),
            )
        }
        val cardP = 1f - (1f - p) * (1f - p)
        return SharedContainerClipRect(
            left = anchorRect.left * (1f - cardP),
            top = anchorRect.top * (1f - p),
            right = anchorRect.right + (w - anchorRect.right) * cardP,
            bottom = anchorRect.bottom + (h - anchorRect.bottom) * cardP,
            cornerRadiusDp = (STORK_CORNER_RADIUS_DP + (28f - STORK_CORNER_RADIUS_DP) * (1f - p)) * (1f - p),
        )
    }

    /**
     * Returns true while the shared-geometry flying artwork overlay should own rendering in place
     * of the resting hero artwork so both layers swap atomically with zero double-art flicker.
     */
    fun shouldUseFlyingArtHandoff(
        progress: Float,
        hasMeasuredMiniArt: Boolean,
        hasFullBleedOrPoster: Boolean,
        isArtworkMode: Boolean,
        reduceMotion: Boolean,
    ): Boolean {
        if (reduceMotion) return false
        if (!hasMeasuredMiniArt) return false
        if (hasFullBleedOrPoster) return false
        if (!isArtworkMode) return false
        return progress < FLYING_ART_HANDOFF_PROGRESS
    }

    /**
     * GPU-only transform for the flying artwork overlay (TransformOrigin(0f, 0f)) interpolating
     * [miniArtRect] -> [targetArtRect] with play/pause [targetEndScale] centering and visual
     * corner-radius interpolation.
     */
    fun computeFlyingArtworkTransform(
        progress: Float,
        miniArtRect: Rect,
        targetArtRect: Rect,
        targetEndScale: Float = 1f,
        startCornerRadiusDp: Float = 8f,
        endCornerRadiusDp: Float = 12f,
        reduceMotion: Boolean = false,
    ): FlyingArtworkTransform {
        val p = progress.coerceIn(0f, 1f)
        val endScale = targetEndScale.coerceIn(0.5f, 1.2f)
        val targetSize = targetArtRect.width.coerceAtLeast(1f)
        val centeredTargetLeft = targetArtRect.left + (targetSize * (1f - endScale)) / 2f
        val centeredTargetTop = targetArtRect.top + (targetSize * (1f - endScale)) / 2f
        if (reduceMotion) {
            return FlyingArtworkTransform(
                scale = endScale,
                translationX = centeredTargetLeft,
                translationY = centeredTargetTop,
                cornerRadiusDp = endCornerRadiusDp,
            )
        }
        val startScale = (miniArtRect.width / targetSize).coerceIn(0.05f, 1f)
        val currentScale = startScale + (endScale - startScale) * p
        val cornerRadiusDp = startCornerRadiusDp + (endCornerRadiusDp - startCornerRadiusDp) * p
        return FlyingArtworkTransform(
            scale = currentScale,
            translationX = miniArtRect.left + (centeredTargetLeft - miniArtRect.left) * p,
            translationY = miniArtRect.top + (centeredTargetTop - miniArtRect.top) * p,
            cornerRadiusDp = cornerRadiusDp,
        )
    }

    /**
     * Fades full-screen player controls in over p = 0.22f..0.68f so they overlap smoothly with
     * the dissolving MiniPlayer pill (0.00f..0.28f) with zero dead content gap.
     */
    fun computeExpandedControlsAlpha(progress: Float, reduceMotion: Boolean): Float {
        if (reduceMotion) return 1f
        val p = progress.coerceIn(0f, 1f)
        return ((p - 0.22f) / 0.46f).coerceIn(0f, 1f)
    }

    fun computeHeaderMorphProgress(isCompactMode: Boolean): Float = if (isCompactMode) 1f else 0f

    fun computeModeBodyReveal(morphProgress: Float, reduceMotion: Boolean): Pair<Float, Float> {
        val p = morphProgress.coerceIn(0f, 1f)
        val tyDp = if (reduceMotion) 0f else (1f - p) * 20f
        return Pair(p, tyDp)
    }

    /**
     * Slice 11: Non-ARTWORK (Lyrics / Queue) collapse & expand alpha.
     * Keeps the sliding card solid and legible while traveling down into the MiniPlayer,
     * fading smoothly only near the bottom (p = 0.04..0.28) to match Apple Music Android.
     */
    fun computeNonArtworkCardAlpha(progress: Float, reduceMotion: Boolean): Float {
        if (reduceMotion) return if (progress > 0.01f) 1f else 0f
        val p = progress.coerceIn(0f, 1f)
        return ((p - 0.02f) / 0.12f).coerceIn(0f, 1f)
    }

    /**
     * Slice 11: Non-ARTWORK (Lyrics / Queue) sliding card top corner radius in dp.
     * Rounds smoothly from 0dp (full screen) to 28dp as the card slides down.
     */
    fun computeNonArtworkCardCornerDp(progress: Float, reduceMotion: Boolean): Float {
        val p = progress.coerceIn(0f, 1f)
        if (reduceMotion || p >= 0.999f) return 0f
        return (1f - p) * 28f
    }

    /**
     * Slice 12: Apple Music progressive vertical-drag fine-scrubbing multiplier.
     * Dragging finger vertically away from the scrubber track slows scrubbing speed:
     * < 40dp -> 1.0x (Hi-Speed), 40..96dp -> 0.5x (Half-Speed),
     * 96..152dp -> 0.25x (Quarter-Speed), >= 152dp -> 0.10x (Fine).
     */
    fun computeFineScrubMultiplier(verticalDistanceDp: Float): Float {
        val dist = kotlin.math.abs(verticalDistanceDp)
        return when {
            dist < 40f -> 1.0f
            dist < 96f -> 0.5f
            dist < 152f -> 0.25f
            else -> 0.10f
        }
    }
}
