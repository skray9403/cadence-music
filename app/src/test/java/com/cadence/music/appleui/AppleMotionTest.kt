package com.cadence.music.appleui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppleMotionTest {

    @Test
    fun stiffnessFromResponse_scalesInverselyWithResponseSquared() {
        val fast = AppleMotion.stiffnessFromResponse(0.25f)
        val slow = AppleMotion.stiffnessFromResponse(0.50f)
        assertEquals(4f, fast / slow, 0.01f)
    }

    @Test
    fun projectMomentum_matchesAppleExponentialDecayFormula() {
        val projected = AppleMotion.projectMomentum(current = 100f, velocityPxPerSec = 1000f, decelerationRate = 0.998f)
        assertEquals(599f, projected, 1.0f)
    }

    @Test
    fun rubberband_providesProgressiveResistanceLessThanOvershoot() {
        val small = AppleMotion.rubberband(overshoot = 20f, dimension = 400f)
        val large = AppleMotion.rubberband(overshoot = 400f, dimension = 400f)
        assertTrue(small > 0f && small < 20f)
        assertTrue(large > small && large < 200f)
    }

    @Test
    fun resolveSnapTargetPx_flickDownDismissesAcrossViewportHeights() {
        // Fast downward flick from near-expanded (0.88) should dismiss on both 2000px and 2800px viewports
        val phoneDismiss = AppleMotion.resolveSnapTargetPx(
            currentProgress = 0.88f,
            velocityPxPerSec = 2600f,
            fullTravelPx = 2000f
        )
        val tallDismiss = AppleMotion.resolveSnapTargetPx(
            currentProgress = 0.88f,
            velocityPxPerSec = 2600f,
            fullTravelPx = 2800f
        )
        assertEquals(0f, phoneDismiss, 0.001f)
        assertEquals(0f, tallDismiss, 0.001f)

        // Gentle downward release near expanded should snap back to expanded (1f)
        val snapBack = AppleMotion.resolveSnapTargetPx(
            currentProgress = 0.88f,
            velocityPxPerSec = 50f,
            fullTravelPx = 2400f
        )
        assertEquals(1f, snapBack, 0.001f)
    }

    @Test
    fun accumulateScrollCollapse_slowContinuousScrollCollapses() {
        var state = ScrollCollapseState()
        repeat(9) {
            state = AppleMotion.accumulateScrollCollapse(
                state = state,
                deltaDownPx = 3f,
                isAtTop = false,
                collapseThresholdPx = 28f,
                expandThresholdPx = 20f
            )
            assertFalse(state.isCollapsed)
        }
        state = AppleMotion.accumulateScrollCollapse(
            state = state,
            deltaDownPx = 3f,
            isAtTop = false,
            collapseThresholdPx = 28f,
            expandThresholdPx = 20f
        )
        assertTrue(state.isCollapsed)
        assertEquals(0f, state.accumulatedPx, 0.001f)
    }

    @Test
    fun accumulateScrollCollapse_directionReversalResetsAccumulator() {
        val afterDown = AppleMotion.accumulateScrollCollapse(
            state = ScrollCollapseState(),
            deltaDownPx = 20f,
            isAtTop = false,
            collapseThresholdPx = 28f,
            expandThresholdPx = 20f
        )
        assertEquals(20f, afterDown.accumulatedPx, 0.001f)
        val afterReverse = AppleMotion.accumulateScrollCollapse(
            state = afterDown,
            deltaDownPx = -10f,
            isAtTop = false,
            collapseThresholdPx = 28f,
            expandThresholdPx = 20f
        )
        assertFalse(afterReverse.isCollapsed)
        assertEquals(-10f, afterReverse.accumulatedPx, 0.001f)
    }

    @Test
    fun accumulateScrollCollapse_atTopAlwaysExpands() {
        val collapsed = ScrollCollapseState(isCollapsed = true, accumulatedPx = 15f)
        val expanded = AppleMotion.accumulateScrollCollapse(
            state = collapsed,
            deltaDownPx = 5f,
            isAtTop = true,
            collapseThresholdPx = 28f,
            expandThresholdPx = 20f
        )
        assertFalse(expanded.isCollapsed)
        assertEquals(0f, expanded.accumulatedPx, 0.001f)
    }

    @Test
    fun defaultBackgroundMotionEnabled_respectsAndroidVersionAndReduceMotion() {
        assertTrue(AppleMotion.defaultBackgroundMotionEnabled(sdkInt = 35, animatorDurationScale = 1.0f))
        assertFalse(AppleMotion.defaultBackgroundMotionEnabled(sdkInt = 35, animatorDurationScale = 0.0f))
        assertFalse(AppleMotion.defaultBackgroundMotionEnabled(sdkInt = 30, animatorDurationScale = 1.0f))
    }

    @Test
    fun applySheetOvershootRubberband_preservesInRangeAndResistsBothEnds() {
        assertEquals(0.5f, AppleMotion.applySheetOvershootRubberband(0.5f), 0.0001f)
        val overTop = AppleMotion.applySheetOvershootRubberband(1.2f)
        val underBottom = AppleMotion.applySheetOvershootRubberband(-0.2f)
        assertTrue(overTop > 1.0f && overTop < 1.15f)
        assertTrue(underBottom < 0.0f && underBottom > -0.15f)
    }

    @Test
    fun classifyBrowseTransition_crossTabNeverSlidesEvenWhenDepthChanges() {
        val tabSwitchFromDetail = AppleMotion.classifyBrowseTransition(
            prevTab = AppleNavTab.Home,
            nextTab = AppleNavTab.Library,
            prevSearch = false,
            nextSearch = false,
            prevDepth = 2,
            nextDepth = 1,
            poppedBySwipe = false
        )
        assertEquals(BrowseTransitionKind.TAB_MICRO_LIFT, tabSwitchFromDetail)

        val tabSwitchBackToDetail = AppleMotion.classifyBrowseTransition(
            prevTab = AppleNavTab.Library,
            nextTab = AppleNavTab.Home,
            prevSearch = false,
            nextSearch = false,
            prevDepth = 1,
            nextDepth = 2,
            poppedBySwipe = false
        )
        assertEquals(BrowseTransitionKind.TAB_MICRO_LIFT, tabSwitchBackToDetail)

        val searchToggle = AppleMotion.classifyBrowseTransition(
            prevTab = AppleNavTab.Home,
            nextTab = AppleNavTab.Home,
            prevSearch = false,
            nextSearch = true,
            prevDepth = 2,
            nextDepth = 1,
            poppedBySwipe = false
        )
        assertEquals(BrowseTransitionKind.TAB_MICRO_LIFT, searchToggle)
    }

    @Test
    fun classifyBrowseTransition_sameTabPushPopAndSwipeSuppression() {
        assertEquals(
            BrowseTransitionKind.PUSH,
            AppleMotion.classifyBrowseTransition(
                prevTab = AppleNavTab.Home,
                nextTab = AppleNavTab.Home,
                prevSearch = false,
                nextSearch = false,
                prevDepth = 1,
                nextDepth = 2,
                poppedBySwipe = false
            )
        )
        assertEquals(
            BrowseTransitionKind.POP,
            AppleMotion.classifyBrowseTransition(
                prevTab = AppleNavTab.Home,
                nextTab = AppleNavTab.Home,
                prevSearch = false,
                nextSearch = false,
                prevDepth = 2,
                nextDepth = 1,
                poppedBySwipe = false
            )
        )
        assertEquals(
            BrowseTransitionKind.SWIPE_POP_NONE,
            AppleMotion.classifyBrowseTransition(
                prevTab = AppleNavTab.Home,
                nextTab = AppleNavTab.Home,
                prevSearch = false,
                nextSearch = false,
                prevDepth = 2,
                nextDepth = 1,
                poppedBySwipe = true
            )
        )
    }

    @Test
    fun shouldInterceptBack_catchesInFlightOpeningSheet() {
        assertTrue(
            AppleMotion.shouldInterceptBack(
                expansionValue = 0.01f,
                expansionTarget = 1.0f,
                stackDepth = 1,
                isSearchActive = false
            )
        )
        assertFalse(
            AppleMotion.shouldInterceptBack(
                expansionValue = 0.0f,
                expansionTarget = 0.0f,
                stackDepth = 1,
                isSearchActive = false
            )
        )
    }

    @Test
    fun isReduceMotionEnabled_trueOnlyWhenScaleZeroOrNegative() {
        assertTrue(AppleMotion.isReduceMotionEnabled(0f))
        assertTrue(AppleMotion.isReduceMotionEnabled(-1f))
        assertFalse(AppleMotion.isReduceMotionEnabled(1f))
        assertFalse(AppleMotion.isReduceMotionEnabled(0.5f))
    }

    @Test
    fun consumePreScrollToFull_consumesOnlyRemainingTravelAndPassesOverflow() {
        // At 0.98 progress on 2000px viewport, only 40px remains to reach 1.0f.
        // An upward drag of -100px should consume exactly -40px and reach 1.0f.
        val (next, consumedY) = AppleMotion.consumePreScrollToFull(
            currentProgress = 0.98f,
            availableY = -100f,
            fullTravelPx = 2000f
        )
        assertEquals(1.0f, next, 0.0001f)
        assertEquals(-40f, consumedY, 0.01f)

        // When already expanded (1.0f), consume nothing
        val (unchanged, zero) = AppleMotion.consumePreScrollToFull(
            currentProgress = 1.0f,
            availableY = -50f,
            fullTravelPx = 2000f
        )
        assertEquals(1.0f, unchanged, 0.0001f)
        assertEquals(0f, zero, 0.0001f)
    }
}
