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
 * Apple WWDC "Designing Fluid Interfaces" spring, pixel-space momentum projection,
 * rubber-banding, and accumulated scroll-collapse helpers.
 */
object AppleMotion {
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
}
