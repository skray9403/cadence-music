package com.cadence.music.appleui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.dp
import org.junit.Test
import java.io.File

class AppleSheetMotionTest {

    @Test
    fun translationYMapsFullHeightAtCollapsedAndZeroAtExpanded() {
        assertEquals(2000f, AppleSheetMotion.computeSheetTranslationY(0f, 2000f, false), 1e-3f)
        assertEquals(1000f, AppleSheetMotion.computeSheetTranslationY(0.5f, 2000f, false), 1e-3f)
        assertEquals(0f, AppleSheetMotion.computeSheetTranslationY(1f, 2000f, false), 1e-3f)
        assertEquals(0f, AppleSheetMotion.computeSheetTranslationY(0.2f, 2000f, true), 1e-3f)
    }

    @Test
    fun horizontalSwipeSkipResolvesNextPreviousAndNone() {
        assertEquals(
            AppleSheetMotion.SwipeSkipDirection.NEXT,
            AppleSheetMotion.resolveHorizontalSwipeSkip(-150f, 0f, 120f),
        )
        assertEquals(
            AppleSheetMotion.SwipeSkipDirection.PREVIOUS,
            AppleSheetMotion.resolveHorizontalSwipeSkip(150f, 0f, 120f),
        )
        assertEquals(
            AppleSheetMotion.SwipeSkipDirection.NONE,
            AppleSheetMotion.resolveHorizontalSwipeSkip(30f, 100f, 120f),
        )
        assertEquals(
            AppleSheetMotion.SwipeSkipDirection.NEXT,
            AppleSheetMotion.resolveHorizontalSwipeSkip(-20f, -800f, 120f),
        )
    }

    @Test
    fun appleUiContainsZeroLiquidGlassReflectionOrRefractionShaders() {
        val appleUiDir = File("src/main/java/com/cadence/music/appleui")
        if (!appleUiDir.exists()) return
        val forbidden = listOf("RuntimeShader", "liquidGlass", "refractionShader", "specularReflection")
        appleUiDir.walkTopDown().filter { it.extension == "kt" }.forEach { file ->
            val content = file.readText()
            forbidden.forEach { token ->
                assertFalse(
                    "Forbidden Liquid Glass reflection/refraction token '$token' found in ${file.name}",
                    content.contains(token),
                )
            }
        }
    }

    @Test
    fun appleRulerMatchesCalibratedAppleMusicProportions() {
        assertEquals(4.5.dp, AppleRuler.ScrubberHeight)
        assertEquals(50.dp, AppleRuler.TransportPlaySize)
        assertEquals(44.dp, AppleRuler.TransportSkipWidth)
        assertEquals(25.dp, AppleRuler.TransportSkipHeight)
        assertEquals(32.dp, AppleRuler.ActionCircleSize)
        assertTrue("Title->Scrubber gap over-expanded", AppleRuler.TitleToScrubberGap in 0.dp..8.dp)
        assertTrue("Scrubber->Transport gap cramped", AppleRuler.DockScrubberToTransportGap >= 44.dp)
        assertTrue("Transport->Modes gap cramped", AppleRuler.DockTransportToModesGap >= 44.dp)
        assertTrue("Dock bottom padding cramped", AppleRuler.DockBottomPadding >= 22.dp)
        assertEquals(24.dp, AppleRuler.DockBottomPadding)
        assertEquals(50.dp, AppleRuler.DockScrubberToTransportGap)
        assertEquals(48.dp, AppleRuler.DockTransportToModesGap)
        assertEquals(2.dp, AppleRuler.TitleToScrubberGap)
    }

    @Test
    fun recedingBrowseCardAndMiniDissolveFollowAppleCurves() {
        assertEquals(1.0f, AppleSheetMotion.computeRecedingBrowseScale(0f, false), 1e-3f)
        assertEquals(0.92f, AppleSheetMotion.computeRecedingBrowseScale(1f, false), 1e-3f)
        assertEquals(1.0f, AppleSheetMotion.computeRecedingBrowseScale(1f, true), 1e-3f)

        assertEquals(0f, AppleSheetMotion.computeRecedingBrowseRadiusDp(0f, false), 1e-3f)
        assertEquals(18f, AppleSheetMotion.computeRecedingBrowseRadiusDp(1f, false), 1e-3f)
        assertEquals(0f, AppleSheetMotion.computeRecedingBrowseRadiusDp(1f, true), 1e-3f)

        assertEquals(340f, AppleSheetMotion.SLIDE_STIFFNESS, 1e-3f)
        assertEquals(0.84f, AppleSheetMotion.collapseDampingFor(0.5f, 800f), 1e-3f)
        assertEquals(1.0f, AppleSheetMotion.collapseDampingFor(0.5f, 100f), 1e-3f)

        assertEquals(1f, AppleSheetMotion.computeMiniPlayerDissolveAlpha(0f), 1e-3f)
        assertEquals(0.5f, AppleSheetMotion.computeMiniPlayerDissolveAlpha(0.14f), 1e-2f)
        assertEquals(0f, AppleSheetMotion.computeMiniPlayerDissolveAlpha(0.28f), 1e-3f)
    }

    @Test
    fun sharedContainerTransformUsesUniformAspectLockedScaleAnchoredToMiniArtRect() {
        val miniArt = Rect(left = 72f, top = 2244f, right = 192f, bottom = 2364f)
        val fullW = 1080f
        val fullH = 2400f
        val expectedStartScale = miniArt.width / fullW

        val collapsed = AppleSheetMotion.computeSharedContainerTransform(
            progress = 0f,
            miniRect = miniArt,
            fullWidthPx = fullW,
            fullHeightPx = fullH,
            reduceMotion = false,
        )
        assertEquals(expectedStartScale, collapsed.scaleX, 1e-4f)
        assertEquals(collapsed.scaleX, collapsed.scaleY, 1e-5f)
        assertEquals(72f, collapsed.translationX, 1e-3f)
        assertEquals(2244f, collapsed.translationY, 1e-3f)
        assertEquals(28f, collapsed.cornerRadiusDp, 1e-3f)

        val mid = AppleSheetMotion.computeSharedContainerTransform(
            progress = 0.5f,
            miniRect = miniArt,
            fullWidthPx = fullW,
            fullHeightPx = fullH,
            reduceMotion = false,
        )
        val expectedMidScale = expectedStartScale + (1f - expectedStartScale) * 0.5f
        assertEquals(expectedMidScale, mid.scaleX, 1e-4f)
        assertEquals(mid.scaleX, mid.scaleY, 1e-5f)
        assertEquals(36f, mid.translationX, 1e-3f)
        assertEquals(1122f, mid.translationY, 1e-3f)
        assertEquals(14f, mid.cornerRadiusDp, 1e-3f)

        val expanded = AppleSheetMotion.computeSharedContainerTransform(
            progress = 1f,
            miniRect = miniArt,
            fullWidthPx = fullW,
            fullHeightPx = fullH,
            reduceMotion = false,
        )
        assertEquals(1f, expanded.scaleX, 1e-4f)
        assertEquals(1f, expanded.scaleY, 1e-4f)
        assertEquals(0f, expanded.translationX, 1e-3f)
        assertEquals(0f, expanded.translationY, 1e-3f)
        assertEquals(0f, expanded.cornerRadiusDp, 1e-3f)

        // Fallback when miniRect is Rect.Zero still animates 28dp -> 0dp without scaling
        val noAnchor = AppleSheetMotion.computeSharedContainerTransform(
            progress = 0f,
            miniRect = Rect.Zero,
            fullWidthPx = fullW,
            fullHeightPx = fullH,
            reduceMotion = false,
        )
        assertEquals(1f, noAnchor.scaleX, 1e-4f)
        assertEquals(1f, noAnchor.scaleY, 1e-4f)
        assertEquals(2400f, noAnchor.translationY, 1e-3f)
        assertEquals(28f, noAnchor.cornerRadiusDp, 1e-3f)

        // Reduce motion snaps flat immediately
        val reduced = AppleSheetMotion.computeSharedContainerTransform(
            progress = 0.25f,
            miniRect = miniArt,
            fullWidthPx = fullW,
            fullHeightPx = fullH,
            reduceMotion = true,
        )
        assertEquals(1f, reduced.scaleX, 1e-4f)
        assertEquals(1f, reduced.scaleY, 1e-4f)
        assertEquals(0f, reduced.translationX, 1e-3f)
        assertEquals(0f, reduced.translationY, 1e-3f)
        assertEquals(0f, reduced.cornerRadiusDp, 1e-3f)
    }

    @Test
    fun modeBodyRevealGlidesUpwardAndRespectsReduceMotion() {
        assertEquals(0f, AppleSheetMotion.computeHeaderMorphProgress(false), 1e-3f)
        assertEquals(1f, AppleSheetMotion.computeHeaderMorphProgress(true), 1e-3f)

        val start = AppleSheetMotion.computeModeBodyReveal(0f, reduceMotion = false)
        assertEquals(0f, start.first, 1e-3f)
        assertEquals(20f, start.second, 1e-3f)

        val end = AppleSheetMotion.computeModeBodyReveal(1f, reduceMotion = false)
        assertEquals(1f, end.first, 1e-3f)
        assertEquals(0f, end.second, 1e-3f)

        val reduced = AppleSheetMotion.computeModeBodyReveal(0.5f, reduceMotion = true)
        assertEquals(0.5f, reduced.first, 1e-3f)
        assertEquals(0f, reduced.second, 1e-3f)
    }

    @Test
    fun sharedContainerClipRectMorphsFromMiniPillToFullScreenWithoutSquash() {
        val mini = Rect(left = 40f, top = 1800f, right = 1040f, bottom = 1950f)
        val start = AppleSheetMotion.computeSharedContainerClipRect(0f, mini, 1080f, 2400f, false)
        assertEquals(40f, start.left, 1e-3f)
        assertEquals(1800f, start.top, 1e-3f)
        assertEquals(1040f, start.right, 1e-3f)
        assertEquals(1950f, start.bottom, 1e-3f)
        assertEquals(28f, start.cornerRadiusDp, 1e-3f)

        val mid = AppleSheetMotion.computeSharedContainerClipRect(0.5f, mini, 1080f, 2400f, false)
        assertEquals(20f, mid.left, 1e-3f)
        assertEquals(900f, mid.top, 1e-3f)
        assertEquals(1060f, mid.right, 1e-3f)
        assertEquals(2175f, mid.bottom, 1e-3f)
        assertEquals(14f, mid.cornerRadiusDp, 1e-3f)

        val end = AppleSheetMotion.computeSharedContainerClipRect(1f, mini, 1080f, 2400f, false)
        assertEquals(0f, end.left, 1e-3f)
        assertEquals(0f, end.top, 1e-3f)
        assertEquals(1080f, end.right, 1e-3f)
        assertEquals(2400f, end.bottom, 1e-3f)
        assertEquals(0f, end.cornerRadiusDp, 1e-3f)
    }

    @Test
    fun expandedControlsOverlapMiniDissolveForContinuousMorph() {
        assertEquals(0f, AppleSheetMotion.computeExpandedControlsAlpha(0.0f, reduceMotion = false), 0.001f)
        assertEquals(0f, AppleSheetMotion.computeExpandedControlsAlpha(0.22f, reduceMotion = false), 0.001f)
        val miniAt25 = AppleSheetMotion.computeMiniPlayerDissolveAlpha(0.25f)
        val controlsAt25 = AppleSheetMotion.computeExpandedControlsAlpha(0.25f, reduceMotion = false)
        assertTrue("Expected mini dissolve + controls overlap > 0 at p=0.25", miniAt25 > 0f && controlsAt25 > 0f)
        assertTrue(AppleSheetMotion.computeExpandedControlsAlpha(0.45f, reduceMotion = false) in 0.45f..0.55f)
        assertEquals(1f, AppleSheetMotion.computeExpandedControlsAlpha(0.68f, reduceMotion = false), 0.001f)
        assertEquals(1f, AppleSheetMotion.computeExpandedControlsAlpha(1.0f, reduceMotion = false), 0.001f)
        assertEquals(1f, AppleSheetMotion.computeExpandedControlsAlpha(0.10f, reduceMotion = true), 0.001f)
    }

    @Test
    fun slice10DecoupledHandoffCurvesBackdropFadeAndBottomChromeSlide() {
        assertEquals(1f, AppleSheetMotion.computeMiniPlayerHandoffAlpha(0f), 0.001f)
        assertEquals(0.5f, AppleSheetMotion.computeMiniPlayerHandoffAlpha(0.09f), 0.01f)
        assertEquals(0f, AppleSheetMotion.computeMiniPlayerHandoffAlpha(0.18f), 0.001f)

        assertEquals(0f, AppleSheetMotion.computeSheetBodyRevealAlpha(0.35f, reduceMotion = false), 0.001f)
        assertEquals(0.5f, AppleSheetMotion.computeSheetBodyRevealAlpha(0.585f, reduceMotion = false), 0.01f)
        assertEquals(1f, AppleSheetMotion.computeSheetBodyRevealAlpha(0.82f, reduceMotion = false), 0.001f)
        assertEquals(1f, AppleSheetMotion.computeSheetBodyRevealAlpha(0.0f, reduceMotion = true), 0.001f)

        assertEquals(0f, AppleSheetMotion.computeContainerBackdropAlpha(0.08f, reduceMotion = false), 0.001f)
        assertEquals(0.5f, AppleSheetMotion.computeContainerBackdropAlpha(0.45f, reduceMotion = false), 0.01f)
        assertEquals(1f, AppleSheetMotion.computeContainerBackdropAlpha(0.82f, reduceMotion = false), 0.001f)

        assertEquals(0f, AppleSheetMotion.computeBottomChromeSlideDownPx(0f, 200f, reduceMotion = false), 0.01f)
        assertEquals(100f, AppleSheetMotion.computeBottomChromeSlideDownPx(0.175f, 200f, reduceMotion = false), 0.5f)
        assertEquals(200f, AppleSheetMotion.computeBottomChromeSlideDownPx(0.35f, 200f, reduceMotion = false), 0.01f)
        assertEquals(0f, AppleSheetMotion.computeBottomChromeSlideDownPx(0.35f, 200f, reduceMotion = true), 0.01f)

        val mini = Rect(40f, 1800f, 1040f, 1950f)
        assertEquals(1800f, AppleSheetMotion.computeSheetContentTranslationY(0f, mini, 2400f, false), 0.01f)
        assertEquals(900f, AppleSheetMotion.computeSheetContentTranslationY(0.5f, mini, 2400f, false), 0.01f)
        assertEquals(0f, AppleSheetMotion.computeSheetContentTranslationY(1f, mini, 2400f, false), 0.01f)
        assertEquals(1200f, AppleSheetMotion.computeSheetContentTranslationY(0.5f, Rect.Zero, 2400f, false), 0.01f)
        assertEquals(0f, AppleSheetMotion.computeSheetContentTranslationY(0.5f, mini, 2400f, true), 0.01f)
    }

    @Test
    fun storkDismissTargetCommitsAt240DpAndCancelsOnUpwardFlick() {
        // Dragged down 250dp on 915dp@2.625x viewport with zero velocity -> dismiss (0f)
        val slowDismiss = AppleSheetMotion.resolveStorkDismissTarget(
            currentProgress = 0.727f,
            velocityPxPerSec = 0f,
            fullTravelPx = 2400f,
            densityScale = 2.625f,
        )
        assertEquals(0f, slowDismiss, 0.001f)

        // Same drag distance but user flicks back UP -> stays open (1f)
        val upwardCancel = AppleSheetMotion.resolveStorkDismissTarget(
            currentProgress = 0.727f,
            velocityPxPerSec = -400f,
            fullTravelPx = 2400f,
            densityScale = 2.625f,
        )
        assertEquals(1f, upwardCancel, 0.001f)
    }

    @Test
    fun nonArtworkSlidingCard_staysSolidMidTravelAndRoundsTopCorners() {
        assertEquals(0f, AppleSheetMotion.computeNonArtworkCardAlpha(0.02f, reduceMotion = false), 0.001f)
        assertEquals(0.5f, AppleSheetMotion.computeNonArtworkCardAlpha(0.08f, reduceMotion = false), 0.001f)
        assertEquals(1f, AppleSheetMotion.computeNonArtworkCardAlpha(0.14f, reduceMotion = false), 0.001f)
        assertEquals(1f, AppleSheetMotion.computeNonArtworkCardAlpha(0.50f, reduceMotion = false), 0.001f)
        assertEquals(1f, AppleSheetMotion.computeNonArtworkCardAlpha(0.50f, reduceMotion = true), 0.001f)
        assertEquals(0f, AppleSheetMotion.computeNonArtworkCardCornerDp(1.0f, reduceMotion = false), 0.001f)
        assertEquals(14f, AppleSheetMotion.computeNonArtworkCardCornerDp(0.5f, reduceMotion = false), 0.001f)
        assertEquals(0f, AppleSheetMotion.computeNonArtworkCardCornerDp(0.5f, reduceMotion = true), 0.001f)
    }

    @Test
    fun fineScrubMultiplier_stepsDownSmoothlyWithVerticalDistance() {
        assertEquals(1.0f, AppleSheetMotion.computeFineScrubMultiplier(0f), 0.001f)
        assertEquals(1.0f, AppleSheetMotion.computeFineScrubMultiplier(39f), 0.001f)
        assertEquals(0.5f, AppleSheetMotion.computeFineScrubMultiplier(40f), 0.001f)
        assertEquals(0.5f, AppleSheetMotion.computeFineScrubMultiplier(-60f), 0.001f)
        assertEquals(0.25f, AppleSheetMotion.computeFineScrubMultiplier(100f), 0.001f)
        assertEquals(0.10f, AppleSheetMotion.computeFineScrubMultiplier(160f), 0.001f)
    }
}
