package com.cadence.music.v710ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contract tests locking v7.1.0 hybrid spec tokens, motion timings, typography, and formatting.
 */
class V710HybridContractTest {

    @Test
    fun colors_matchResolvedLightAndDarkTokens() {
        assertEquals(Color(0xFFFA233B), V710Colors.Dark.accentRed)
        assertEquals(Color(0xFFFA233B), V710Colors.Light.accentRed)
        assertEquals(Color(0x59000000), V710Colors.Dark.motionBlackScrim)
        assertEquals(Color(0x0AFFFFFF), V710Colors.Dark.motionWhiteScrim)
        assertEquals(Color(0xB3171717), V710Colors.Dark.motionLegibilityBase)
        assertEquals(Color(0xFF5856D6), V710Colors.Light.swipePlayNext)
        assertEquals(Color(0xFF5E5CE6), V710Colors.Dark.swipePlayNext)
        assertEquals(Color(0xFFFF3B30), V710Colors.Light.swipeDelete)
        assertEquals(Color(0xFFFF453A), V710Colors.Dark.swipeDelete)
    }

    @Test
    fun dimens_matchExtractedV710Specs() {
        assertEquals(48.dp, V710Dimens.MiniPlayerHeight)
        assertEquals(30.dp, V710Dimens.MiniPlayerThumbSize)
        assertEquals(32.dp, V710Dimens.MiniPlayerButtonSize)
        assertEquals(8.dp, V710Dimens.MiniPlayerGapToNav)
        assertEquals(80.dp, V710Dimens.RadiusPill)
        assertEquals(0.5.dp, V710Dimens.MaterialStroke)
        assertEquals(30.dp, V710Dimens.NavIconSize)
        assertEquals(9.dp, V710Dimens.NavItemPaddingTop)
        assertEquals(13.dp, V710Dimens.NavItemPaddingBottom)
        assertEquals(17.dp, V710Dimens.DrawerItemPaddingVertical)
        assertEquals(420.dp, V710Dimens.MiniPlayerMaxWidthTablet)
        assertEquals(24.dp, V710Dimens.NowPlayingArtMarginPhone)
        assertEquals(78.dp, V710Dimens.NowPlayingArtMarginTablet)
        assertEquals(52.dp, V710Dimens.NowPlayingTransportPlaySize)
        assertEquals(32.dp, V710Dimens.SeekbarPaddingHorizontal)
        assertEquals(7.dp, V710Dimens.MinimalSeekbarHeight)
        assertEquals(3.5.dp, V710Dimens.MinimalSeekbarRadius)
        assertEquals(10.dp, V710Dimens.MinimalSeekbarTimeMarginVertical)
        assertEquals(56.dp, V710Dimens.SearchListImageSize)
        assertEquals(10.dp, V710Dimens.ActionSheetRadius)
        assertEquals(150.dp, V710Dimens.ArtistGradientHeight)
        assertEquals((-150).dp, V710Dimens.MotionBarrierMargin)
    }

    @Test
    fun typography_matchesLyricsScaleAndTabularNumerals() {
        assertEquals(34.sp, V710Typography.LyricsActive.fontSize)
        assertEquals(24.sp, V710Typography.LyricsActiveTablet.fontSize)
        assertEquals(22.sp, V710Typography.LyricsInactive.fontSize)
        assertEquals("tnum", V710Typography.Timestamp.fontFeatureSettings)
    }

    @Test
    fun motion_matchesLiveMp4DurationsAndApkIntegers() {
        assertEquals(129, V710Motion.CardNavDurationMs)
        assertEquals(428, V710Motion.MiniExpandDurationMs)
        assertEquals(289, V710Motion.MiniBarSweepDurationMs)
        assertEquals(168, V710Motion.PlayToggleDurationMs)
        assertEquals(150, V710Motion.NextPressDurationMs)
        assertEquals(1000, V710Motion.PaletteCrossfadeMs)
        assertTrue(V710Motion.MeshPausedSlowdown > 2.0f)
    }

    @Test
    fun formatV710Time_formatsDeterministically() {
        assertEquals("0:00", formatV710Time(0L))
        assertEquals("0:00", formatV710Time(-5000L))
        assertEquals("3:05", formatV710Time(185_000L))
        assertEquals("12:34", formatV710Time(754_000L))
    }
}
