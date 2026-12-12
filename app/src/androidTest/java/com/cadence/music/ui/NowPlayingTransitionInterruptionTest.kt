package com.cadence.music.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.launch
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.abs
import kotlin.math.roundToInt

@RunWith(AndroidJUnit4::class)
class NowPlayingTransitionInterruptionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Composable
    private fun InterruptibleSheetHarness() {
        val scope = rememberCoroutineScope()
        val maxOffsetPx = with(LocalDensity.current) { 700.dp.toPx() }
        val offsetY = remember { Animatable(maxOffsetPx) }

        Box(Modifier.fillMaxSize()) {
            Box(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(64.dp)
                    .testTag("mini_player")
                    .clickable {
                        scope.launch {
                            offsetY.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            )
                        }
                    },
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .offset { IntOffset(0, offsetY.value.roundToInt()) }
                    .testTag("now_playing_sheet")
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { _, dragAmount ->
                                scope.launch {
                                    offsetY.snapTo((offsetY.value + dragAmount).coerceIn(0f, maxOffsetPx))
                                }
                            },
                            onDragEnd = {
                                scope.launch {
                                    val target = if (offsetY.value > maxOffsetPx * 0.35f) maxOffsetPx else 0f
                                    offsetY.animateTo(
                                        targetValue = target,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
                                }
                            },
                        )
                    },
            )
        }
    }

    @Test
    fun expandingSheet_interruptedMidFlight_reversesSmoothlyWithoutSnapping() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { InterruptibleSheetHarness() }

        val collapsedTopY = composeRule
            .onNodeWithTag("now_playing_sheet", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.top

        composeRule.onNodeWithTag("mini_player").performClick()
        composeRule.mainClock.advanceTimeBy(96L)

        val midFlightTopY = composeRule
            .onNodeWithTag("now_playing_sheet", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Expected mid-flight sheet (mid=$midFlightTopY, collapsed=$collapsedTopY)",
            midFlightTopY < collapsedTopY - 40f && midFlightTopY > 40f,
        )

        composeRule.onNodeWithTag("now_playing_sheet").performTouchInput {
            down(Offset(centerX, midFlightTopY + 50f))
            advanceEventTime(16L)
            moveBy(Offset(0f, 120f))
            advanceEventTime(16L)
        }

        val afterFirstMoveY = composeRule
            .onNodeWithTag("now_playing_sheet", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Sheet snapped instead of reversing (after=$afterFirstMoveY, mid=$midFlightTopY, collapsed=$collapsedTopY)",
            afterFirstMoveY > midFlightTopY && afterFirstMoveY < collapsedTopY,
        )

        composeRule.onNodeWithTag("now_playing_sheet").performTouchInput {
            moveBy(Offset(0f, 350f))
            advanceEventTime(16L)
            up()
        }
        composeRule.mainClock.advanceTimeBy(800L)

        val settledTopY = composeRule
            .onNodeWithTag("now_playing_sheet", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue(
            "Did not settle to collapsed anchor (settled=$settledTopY, collapsed=$collapsedTopY)",
            abs(settledTopY - collapsedTopY) < 4f,
        )
    }
}
