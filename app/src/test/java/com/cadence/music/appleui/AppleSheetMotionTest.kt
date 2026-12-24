package com.cadence.music.appleui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(8.dp, AppleRuler.ScrubberHeight)
        assertEquals(44.dp, AppleRuler.TransportPlaySize)
        assertEquals(44.dp, AppleRuler.TransportSkipWidth)
        assertEquals(25.dp, AppleRuler.TransportSkipHeight)
        assertEquals(26.dp, AppleRuler.DockBottomPadding)
        assertEquals(32.dp, AppleRuler.DockScrubberToTransportGap)
        assertEquals(38.dp, AppleRuler.DockTransportToModesGap)
        assertEquals(4.dp, AppleRuler.TitleToScrubberGap)
    }
}
