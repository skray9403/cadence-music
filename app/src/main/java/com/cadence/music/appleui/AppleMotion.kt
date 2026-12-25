package com.cadence.music.appleui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import kotlin.math.PI
import kotlin.math.abs

/**
 * Accumulated directional scroll state for hysteresis-gated 2-row <-> 3-pill bottom bar collapse.
 */
data class ScrollCollapseState(
    val isCollapsed: Boolean = false,
    val accumulatedPx: Float = 0f
)

/**
 * Clean-room Jetpack Compose port of jtrivedi/Wave (MIT, MotionBook):
 * designer-friendly (dampingRatio, response) spring presets, interruptible retargeting,
 * velocity momentum projection, and boundary rubber-banding.
 */
data class WaveSpring(
    val dampingRatio: Float,
    val response: Float,
) {
    val stiffness: Float
        get() = AppleMotion.stiffnessFromResponse(response)

    fun <T> toSpringSpec(visibilityThreshold: T? = null): SpringSpec<T> =
        AppleMotion.springSpec(
            dampingRatio = dampingRatio,
            responseSec = response,
            visibilityThreshold = visibilityThreshold,
        )

    companion object {
        /** Wave `Spring.defaultAnimated`: smooth non-interactive transitions. */
        val DefaultAnimated = WaveSpring(dampingRatio = 0.82f, response = 0.35f)
        /** Wave `Spring.defaultInteractive`: tight 1:1 gesture tracking & release handoff. */
        val DefaultInteractive = WaveSpring(dampingRatio = 0.80f, response = 0.20f)
        /** Wave `Spring.defaultNonAnimated`: instant critically damped settle (Reduce Motion). */
        val DefaultNonAnimated = WaveSpring(dampingRatio = 1.0f, response = 0.05f)
        /** Critically damped Apple Music sheet & header spring presets. */
        val Sheet = WaveSpring(dampingRatio = 1.0f, response = 0.44f)
        val HeaderMorph = WaveSpring(dampingRatio = 1.0f, response = 0.34f)
        val Press = WaveSpring(dampingRatio = 1.0f, response = 0.16f)
    }
}
/**
 * Classification for BrowseRouteHost transitions so cross-tab switches never
 * misfire a detail push/pop slide and interactive swipe-back never double-pops.
 */
enum class BrowseTransitionKind {
    PUSH,
    POP,
    SWIPE_POP_NONE,
    TAB_MICRO_LIFT,
    CROSSFADE
}

object AppleMotion {
    val SheetSpring: SpringSpec<Float> = WaveSpring.Sheet.toSpringSpec()
    val HeaderMorphSpring: SpringSpec<Float> = WaveSpring.HeaderMorph.toSpringSpec()
    val PressSpring: SpringSpec<Float> = WaveSpring.Press.toSpringSpec()
    val InteractiveSpring: SpringSpec<Float> = WaveSpring.DefaultInteractive.toSpringSpec()
    const val ModeFadeDurationMs: Int = 220

    /**
     * Converts Apple's designer-friendly response time (seconds) into Compose spring stiffness:
     * stiffness = (2 * pi / response)^2
     */
    fun stiffnessFromResponse(responseSec: Float): Float {
        val safeResponse = responseSec.coerceAtLeast(0.05f)
        val omega = (2.0 * PI / safeResponse).toFloat()
        return omega * omega
    }

    /**
     * Critically damped by default (dampingRatio = 1.0f, response = 0.35s).
     * Use dampingRatio ~ 0.84f only when released with gesture momentum.
     */
    fun <T> springSpec(
        dampingRatio: Float = 1.0f,
        responseSec: Float = 0.35f,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = spring(
        dampingRatio = dampingRatio,
        stiffness = stiffnessFromResponse(responseSec),
        visibilityThreshold = visibilityThreshold
    )

    /**
     * Exact Apple exponential momentum projection from WWDC 2018 Fluid Interfaces:
     * projected = current + (velocity / 1000) * d / (1 - d)
     */
    fun projectMomentum(
        current: Float,
        velocityPxPerSec: Float,
        decelerationRate: Float = 0.998f
    ): Float {
        val d = decelerationRate.coerceIn(0.90f, 0.9995f)
        val delta = (velocityPxPerSec / 1000f) * d / (1f - d)
        return current + delta
    }

    /**
     * Progressive edge resistance (rubber-banding) so boundaries feel physical instead of frozen.
     */
    fun rubberband(
        overshoot: Float,
        dimension: Float,
        constant: Float = 0.55f
    ): Float {
        if (dimension <= 0f || overshoot == 0f) return 0f
        return (overshoot * dimension * constant) / (dimension + constant * abs(overshoot))
    }

    /**
     * Picks the nearest anchor to the velocity-projected endpoint.
     */
    fun resolveSnapTarget(
        current: Float,
        velocityPxPerSec: Float,
        anchors: FloatArray,
        decelerationRate: Float = 0.998f
    ): Float {
        require(anchors.isNotEmpty()) { "anchors must not be empty" }
        val projected = projectMomentum(current, velocityPxPerSec, decelerationRate)
        return anchors.minBy { abs(it - projected) }
    }

    /**
     * Pixel-space momentum projection for sheet expansion (0f = collapsed, 1f = expanded).
     * Positive velocityPxPerSec = finger moving downward (toward dismiss / 0f).
     * Negative velocityPxPerSec = finger moving upward (toward expand / 1f).
     */
    fun resolveSnapTargetPx(
        currentProgress: Float,
        velocityPxPerSec: Float,
        fullTravelPx: Float,
        decelerationRate: Float = 0.998f
    ): Float {
        val travel = fullTravelPx.coerceAtLeast(1f)
        val currentOffsetPx = (1f - currentProgress.coerceIn(0f, 1f)) * travel
        val projectedOffsetPx = projectMomentum(currentOffsetPx, velocityPxPerSec, decelerationRate)
        val snapOffsetPx = if (abs(projectedOffsetPx - travel) < abs(projectedOffsetPx)) travel else 0f
        return if (snapOffsetPx == 0f) 1f else 0f
    }

    /**
     * Legacy single-delta hysteresis helper (retained for compatibility).
     */
    fun updateCollapseState(
        currentCollapsed: Boolean,
        scrollDeltaPx: Float,
        thresholdPx: Float
    ): Boolean = when {
        !currentCollapsed && scrollDeltaPx >= thresholdPx -> true
        currentCollapsed && scrollDeltaPx <= -thresholdPx -> false
        else -> currentCollapsed
    }

    /**
     * Accumulated directional scroll collapse gate:
     * - Positive deltaDownPx = scrolling down (toward collapsed 3-pill strip).
     * - Negative deltaDownPx = scrolling up (toward expanded 2-row chrome).
     * - Direction reversal resets the accumulator so slow scrolls work reliably without flicker.
     * - Reaching list top (isAtTop = true) always expands the chrome.
     */
    fun accumulateScrollCollapse(
        state: ScrollCollapseState,
        deltaDownPx: Float,
        isAtTop: Boolean,
        collapseThresholdPx: Float,
        expandThresholdPx: Float
    ): ScrollCollapseState {
        if (isAtTop) return ScrollCollapseState(isCollapsed = false, accumulatedPx = 0f)
        if (deltaDownPx == 0f) return state

        val sameDirection = (state.accumulatedPx >= 0f && deltaDownPx > 0f) ||
            (state.accumulatedPx <= 0f && deltaDownPx < 0f)
        val nextAccum = if (sameDirection) state.accumulatedPx + deltaDownPx else deltaDownPx

        return when {
            !state.isCollapsed && nextAccum >= collapseThresholdPx ->
                ScrollCollapseState(isCollapsed = true, accumulatedPx = 0f)
            state.isCollapsed && nextAccum <= -expandThresholdPx ->
                ScrollCollapseState(isCollapsed = false, accumulatedPx = 0f)
            else ->
                state.copy(accumulatedPx = nextAccum)
        }
    }

    /**
     * Smart default for Option 3 background breathing motion:
     * Enabled on Android 12+ (API 31+) when system animator scale > 0; static on older APIs or Reduce Motion.
     */
    fun defaultBackgroundMotionEnabled(
        sdkInt: Int,
        animatorDurationScale: Float
    ): Boolean = sdkInt >= 31 && animatorDurationScale > 0f

    /**
     * Shared bidirectional rubber-banding for sheet expansion progress (< 0f or > 1f).
     */
    fun applySheetOvershootRubberband(
        rawProgress: Float,
        dimension: Float = 0.25f
    ): Float = when {
        rawProgress > 1f -> 1f + rubberband(rawProgress - 1f, dimension)
        rawProgress < 0f -> rubberband(rawProgress, dimension)
        else -> rawProgress
    }

    /**
     * Classifies browse container transitions:
     * - Cross-tab or Search toggle always uses vertical micro-lift (even if stack depths differ).
     * - Same-tab pop initiated by interactive left-edge swipe suppresses AnimatedContent slide.
     * - Same-tab depth changes use horizontal push/pop.
     */
    fun classifyBrowseTransition(
        prevTab: AppleNavTab,
        nextTab: AppleNavTab,
        prevSearch: Boolean,
        nextSearch: Boolean,
        prevDepth: Int,
        nextDepth: Int,
        poppedBySwipe: Boolean
    ): BrowseTransitionKind = when {
        prevTab != nextTab || prevSearch != nextSearch -> BrowseTransitionKind.TAB_MICRO_LIFT
        nextDepth > prevDepth -> BrowseTransitionKind.PUSH
        nextDepth < prevDepth && poppedBySwipe -> BrowseTransitionKind.SWIPE_POP_NONE
        nextDepth < prevDepth -> BrowseTransitionKind.POP
        else -> BrowseTransitionKind.CROSSFADE
    }

    /**
     * Intercepts system Back when the sheet is open OR actively animating open (within the first 16ms),
     * when a detail route is on the active tab stack, or when Search is active.
     */
    fun shouldInterceptBack(
        expansionValue: Float,
        expansionTarget: Float,
        stackDepth: Int,
        isSearchActive: Boolean
    ): Boolean = expansionValue > 0.05f || expansionTarget > 0.5f || stackDepth > 1 || isSearchActive

    /**
     * True when Android's global animator duration scale disables motion (Reduce Motion).
     */
    fun isReduceMotionEnabled(animatorDurationScale: Float): Boolean = animatorDurationScale <= 0f

    /**
     * Computes exact upward scroll consumption when reversing a pulled-down sheet back to 1f.
     * Returns Pair(nextProgress, consumedY) so overflow upward drag passes cleanly to inner lists.
     */
    fun consumePreScrollToFull(
        currentProgress: Float,
        availableY: Float,
        fullTravelPx: Float
    ): Pair<Float, Float> {
        if (availableY >= 0f || currentProgress >= 0.999f) return Pair(currentProgress, 0f)
        val travel = fullTravelPx.coerceAtLeast(1f)
        val remainingToFullPx = (1f - currentProgress).coerceAtLeast(0f) * travel
        val consumedY = availableY.coerceAtLeast(-remainingToFullPx)
        val nextProgress = (currentProgress - consumedY / travel).coerceAtMost(1f)
        return Pair(nextProgress, consumedY)
    }
}
