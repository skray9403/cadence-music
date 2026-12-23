package com.cadence.music.appleui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleMotionTest {

    @Test
    fun projectMomentum_matchesAppleExponentialDecay() {
        val projected = AppleMotion.projectMomentum(
            current = 100f,
            velocityPxPerSec = 1000f,
            decelerationRate = 0.998f
        )
        assertEquals(599f, projected, 0.5f)
    }

    @Test
    fun rubberband_resistsProgressivelyAndPreservesSign() {
        val small = AppleMotion.rubberband(50f, 800f)
        val large = AppleMotion.rubberband(500f, 800f)
        assertTrue(small > 0f && small < 50f)
        assertTrue(large > small && large < 300f)
        assertEquals(-small, AppleMotion.rubberband(-50f, 800f), 0.01f)
    }

    @Test
    fun resolveSnapTarget_commitsFlickTowardProjectedEndpoint() {
        val target = AppleMotion.resolveSnapTarget(
            current = 0.25f,
            velocityPxPerSec = 1200f,
            anchors = floatArrayOf(0f, 1f)
        )
        assertEquals(1f, target, 0.001f)
    }

    @Test
    fun updateCollapseState_ignoresMicroJitterBelowThreshold() {
        assertFalse(AppleMotion.updateCollapseState(false, scrollDeltaPx = 10f, thresholdPx = 32f))
        assertTrue(AppleMotion.updateCollapseState(false, scrollDeltaPx = 40f, thresholdPx = 32f))
        assertTrue(AppleMotion.updateCollapseState(true, scrollDeltaPx = -10f, thresholdPx = 32f))
        assertFalse(AppleMotion.updateCollapseState(true, scrollDeltaPx = -40f, thresholdPx = 32f))
    }

    @Test
    fun defaultBackgroundMotionEnabled_respectsApiLevelAndReduceMotion() {
        assertTrue(AppleMotion.defaultBackgroundMotionEnabled(sdkInt = 35, animatorDurationScale = 1.0f))
        assertFalse(AppleMotion.defaultBackgroundMotionEnabled(sdkInt = 35, animatorDurationScale = 0f))
        assertFalse(AppleMotion.defaultBackgroundMotionEnabled(sdkInt = 30, animatorDurationScale = 1.0f))
    }
}
