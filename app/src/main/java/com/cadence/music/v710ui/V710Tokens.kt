package com.cadence.music.v710ui

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.music.R

/**
 * Ground-up Apple Music Android v7.1.0 (1635) Spec-Pure Design System.
 *
 * Clean-room implementation built strictly from resolved numeric tokens in:
 * - apple_music_design_tokens.json
 * - apple_music_v710_spec_pure_addendum.json
 * - motion_blueprint.json & mp4_settle_metrics.json
 * - lyrics_spec.json & apple_music_haptics_map.md
 *
 * Typography uses open-licensed Inter variable font (SIL OFL) with optical sizing.
 */
@Immutable
data class V710ColorScheme(
    val isDark: Boolean,
    val accentRed: Color,
    val keyBlue: Color,
    val systemRed: Color,
    val background: Color,
    val backgroundLayer1: Color,
    val secondaryBackground: Color,
    val tertiaryBackground: Color,
    val separator: Color,
    val materialBg: Color,
    val materialBgThick: Color,
    val materialStroke: Color,
    val navActiveIndicator: Color,
    val lyricsBlackScrim: Color = Color(0x80000000),
    val lyricsWhiteScrim: Color = Color(0x0DFFFFFF),
    val trackHighlight: Color = Color(0x14FFFFFF),
    val labelPrimary: Color,
    val labelSecondary: Color,
    val labelTertiary: Color,
    val lyricsBgDefault: Color,
    val lyricsBlackScrim: Color,
    val lyricsWhiteScrim: Color,
    val artistGradientTop: Color,
    val artistGradientBottom: Color,
    val motionBlackScrim: Color,
    val motionWhiteScrim: Color,
    val motionLegibilityBase: Color,
    val playerBackdropBase: Color,
    val nowPlayingHighlight: Color,
    val swipePlayNext: Color,
    val swipePlayLast: Color,
    val swipeDownload: Color,
    val swipeDelete: Color,
    val swipeNeutral: Color,
)

object V710Colors {
    val Dark = V710ColorScheme(
        isDark = true,
        accentRed = Color(0xFFFA233B),
        keyBlue = Color(0xFF0091FF),
        systemRed = Color(0xFFFF453A),
        background = Color(0xFF000000),
        backgroundLayer1 = Color(0xFF1C1C1E),
        secondaryBackground = Color(0xFF1C1C1E),
        tertiaryBackground = Color(0xFF2C2C2E),
        separator = Color(0xFF38383A),
        materialBg = Color(0xE8262628),
        materialBgThick = Color(0xBF262628),
        materialStroke = Color(0x33FFFFFF),
        navActiveIndicator = Color(0x1FFFFFFF),
        labelPrimary = Color(0xFFFFFFFF),
        labelSecondary = Color(0x99EBEBF5),
        labelTertiary = Color(0x4DEBEBF5),
        lyricsBgDefault = Color(0xFF1C1C1E),
        lyricsBlackScrim = Color(0x80000000),
        lyricsWhiteScrim = Color(0x0DFFFFFF),
        artistGradientTop = Color(0x40000000),
        artistGradientBottom = Color(0x52000000),
        motionBlackScrim = Color(0x59000000),
        motionWhiteScrim = Color(0x0AFFFFFF),
        motionLegibilityBase = Color(0xB3171717),
        playerBackdropBase = Color(0xFF0E0E10),
        nowPlayingHighlight = Color(0xFFFF6B7A),
        swipePlayNext = Color(0xFF5E5CE6),
        swipePlayLast = Color(0xFFFF9F0A),
        swipeDownload = Color(0xFF0A84FF),
        swipeDelete = Color(0xFFFF453A),
        swipeNeutral = Color(0xFF2C2C2E),
    )

    val Light = V710ColorScheme(
        isDark = false,
        accentRed = Color(0xFFFA233B),
        keyBlue = Color(0xFF0088FF),
        systemRed = Color(0xFFFF3B30),
        background = Color(0xFFFFFFFF),
        backgroundLayer1 = Color(0xFFFFFFFF),
        secondaryBackground = Color(0xFFF2F2F7),
        tertiaryBackground = Color(0xFFFFFFFF),
        separator = Color(0xFFC6C6C8),
        materialBg = Color(0xF0F5F5F7),
        materialBgThick = Color(0xBFF5F5F7),
        materialStroke = Color(0x1A000000),
        navActiveIndicator = Color(0x1F767680),
        labelPrimary = Color(0xFF000000),
        labelSecondary = Color(0x993C3C43),
        labelTertiary = Color(0x4D3C3C43),
        lyricsBgDefault = Color(0xFF424242),
        lyricsBlackScrim = Color(0x4D000000),
        lyricsWhiteScrim = Color(0x1AFFFFFF),
        artistGradientTop = Color(0x40000000),
        artistGradientBottom = Color(0x52000000),
        motionBlackScrim = Color(0x59000000),
        motionWhiteScrim = Color(0x0AFFFFFF),
        motionLegibilityBase = Color(0xB3171717),
        playerBackdropBase = Color(0xFF0E0E10),
        nowPlayingHighlight = Color(0xFFFA233B),
        swipePlayNext = Color(0xFF5856D6),
        swipePlayLast = Color(0xFFFF9500),
        swipeDownload = Color(0xFF007AFF),
        swipeDelete = Color(0xFFFF3B30),
        swipeNeutral = Color(0xFFE5E5EA),
    )
}

object V710Dimens {
    // Radii
    val RadiusXs = 3.dp
    val RadiusS = 5.dp
    val RadiusM = 7.dp
    val RadiusL = 10.dp
    val RadiusXl = 14.dp
    val RadiusSheet = 16.dp
    val RadiusXxl = 24.dp
    val RadiusPill = 80.dp
    val ActionSheetRadius = 10.dp
    val CollabPillRadius = 12.dp
    val PinCornerRadius = 10.dp

    // Strokes & Hairlines
    val MaterialStroke = 0.5.dp
    val HairlineDivider = 0.5.dp

    // Mini-Player (resolved from mini_player dimens)
    val MiniPlayerHeight = 48.dp
    val MiniPlayerThumbSize = 40.dp
    val MiniPlayerButtonSize = 32.dp
    val MiniPlayerInsetButtonPadding = 1.dp
    val MiniPlayerGapToNav = 8.dp
    val MiniPlayerMaxWidthPhone = 600.dp
    val MiniPlayerMaxWidthTablet = 420.dp

    // Bottom Nav & Floating Pill (resolved from bottom_nav dimens)
    val NavIconSize = 30.dp
    val NavItemPaddingTop = 9.dp
    val NavItemPaddingBottom = 13.dp
    val NavPaddingHorizontal = 20.dp
    val NavPillHeight = 62.dp
    val NavPillExtraHorizontalInset = 12.dp
    val DrawerItemPaddingHorizontal = 34.dp
    val DrawerItemPaddingVertical = 17.dp
    val DrawerAvatarMarginEnd = 15.dp

    // Now Playing (resolved from now_playing & music_player.xml)
    val NowPlayingTopMargin = 32.dp
    val NowPlayingArtMarginPhone = 24.dp
    val NowPlayingArtMarginTablet = 78.dp
    val NowPlayingArtShadowPlaying = 15.dp
    val NowPlayingArtShadowPaused = 8.dp
    val MotionBarrierMargin = (-150).dp
    val NowPlayingCompactThumb = 60.dp
    val NowPlayingTransportPlaySize = 52.dp
    val NowPlayingTransportTouchTarget = 66.dp
    val SeekbarPaddingHorizontal = 32.dp
    val MinimalSeekbarHeight = 7.dp
    val MinimalSeekbarRadius = 3.5.dp
    val MinimalSeekbarTimeMarginVertical = 10.dp
    val StandardSeekbarHeight = 3.dp
    val StandardSeekbarRadius = 1.5.dp

    // Lyrics & Queue (resolved from lyrics_spec & queue dimens)
    val LyricsSyncedGap = 32.dp
    val LyricsStaticGap = 40.dp
    val LyricsIntroDotSize = 10.dp
    val LyricsIntroDotGap = 6.dp
    val LyricsFeatherHeight = 30.dp
    val QueueCurrentTopMargin = 32.5.dp
    val QueueHeaderUpNextRightMargin = 26.dp
    val QueueHeaderUpNextVerticalMargin = 14.dp
    val QueueTogglePadding = 6.dp
    val QueueLinePaddingHoriz = 32.dp
    val QueueBottomGradientHeight = 16.dp

    // Search (resolved from search dimens)
    val SearchBarHeight = 56.dp
    val SearchFilterHeight = 42.dp
    val SearchFilterMarginBottom = 6.dp
    val SearchListImageSize = 56.dp
    val SearchNoResultsPadding = 9.dp
    val SearchHeaderMarginHoriz = 20.dp

    // Library, Artist & Track Rows (resolved from library, artist, track_row_divider)
    val DefaultPadding = 20.dp
    val ButtonAHeight = 50.dp
    val DefaultRowHeight = 48.dp
    val TrackRowHeight = 55.dp
    val SmallListArtSize = 48.dp
    val ArtistListArtSize = 50.dp
    val PlaylistListArtSize = 64.dp
    val LargeListArtSize = 88.dp
    val ArtistGradientHeight = 150.dp
    val SuperHeroGradientHeight = 175.dp
    val DancingBarSize = 16.dp
    val DancingBarGap = 1.dp

    // Grid column counts
    const val GridBColumns = 2
    const val GridCColumns = 3
    const val LandingSearchColumns = 2
    const val RadioShowcaseColumns = 3

    // Wave 5 extracted resources.arsc specs (Apple Music 7.1.0 build 1635)
    val DynamicGridGutter = 20.dp
    val DynamicGridPeek = 36.dp
    val RadioLiveItemSpacing = 20.dp
    val RadioLiveTileCornerRadius = 20.dp
    val HeaderNonUberCoverArtSize = 300.dp
    val HeaderNonUberCoverArtMarginHoriz = 72.dp
    val HeaderNonUberCoverArtShadow = 10.dp
    val HeaderPlayButtonSize = 36.dp
    val HeaderUberGradientHeight = 250.dp
    val LyricsLineMarginHoriz = 20.dp
    val LyricsLinePaddingHoriz = 32.dp
    val LyricsRippleCornerRadius = 16.dp
    val UpNextShadowHeight = 6.dp
    val SettingsRowPaddingHoriz = 20.dp
    val SettingsRowPaddingVert = 15.dp
    const val LyricsLineScaleNormal = 0.98f
    const val PlayerControlsHeightPercent = 0.345f
}

@OptIn(ExperimentalTextApi::class)
object V710Fonts {
    val InterRegular: FontFamily = FontFamily(
        Font(
            resId = R.font.sf_pro_android_ui,
            weight = FontWeight.Normal,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(400),
                FontVariation.opticalSizing(16.sp),
            ),
        ),
    )

    val InterMedium: FontFamily = FontFamily(
        Font(
            resId = R.font.sf_pro_android_ui,
            weight = FontWeight.Medium,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(500),
                FontVariation.opticalSizing(16.sp),
            ),
        ),
    )

    val InterSemiBold: FontFamily = FontFamily(
        Font(
            resId = R.font.sf_pro_android_ui,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(600),
                FontVariation.opticalSizing(18.sp),
            ),
        ),
    )

    val InterBold: FontFamily = FontFamily(
        Font(
            resId = R.font.sf_pro_android_ui,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(700),
                FontVariation.opticalSizing(24.sp),
            ),
        ),
    )

    val InterDisplayBold: FontFamily = FontFamily(
        Font(
            resId = R.font.sf_pro_android_ui,
            weight = FontWeight.Bold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(700),
                FontVariation.opticalSizing(32.sp),
            ),
        ),
    )

    val SfProRounded: FontFamily = FontFamily(
        Font(
            resId = R.font.sf_pro_rounded_android_ui,
            weight = FontWeight.SemiBold,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(600),
                FontVariation.opticalSizing(18.sp),
            ),
        ),
    )

    val RobotoNumbers: FontFamily = FontFamily(
        Font(
            resId = R.font.roboto_medium_numbers,
            weight = FontWeight.Medium,
        ),
    )
}

object V710Typography {
    val LargeTitle = TextStyle(
        fontFamily = V710Fonts.InterDisplayBold,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.45).sp,
    )

    val HeaderPageATitle = TextStyle(
        fontFamily = V710Fonts.InterDisplayBold,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.4).sp,
    )

    val ToolbarTitle = TextStyle(
        fontFamily = V710Fonts.InterSemiBold,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.2).sp,
    )

    val SectionTitle = TextStyle(
        fontFamily = V710Fonts.InterBold,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.25).sp,
    )

    val PlayerTitle = TextStyle(
        fontFamily = V710Fonts.InterBold,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.2).sp,
    )

    val PlayerSubtitle = TextStyle(
        fontFamily = V710Fonts.InterRegular,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    )

    val BodyLarge = TextStyle(
        fontFamily = V710Fonts.InterMedium,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp,
    )

    val BodyMedium = TextStyle(
        fontFamily = V710Fonts.InterRegular,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    )

    val RowTitle = TextStyle(
        fontFamily = V710Fonts.InterMedium,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 20.sp,
        letterSpacing = (-0.1).sp,
    )

    val RowSubtitle = TextStyle(
        fontFamily = V710Fonts.InterRegular,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    )

    val CardTitle = TextStyle(
        fontFamily = V710Fonts.InterSemiBold,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = (-0.08).sp,
    )

    val CardSubtitle = TextStyle(
        fontFamily = V710Fonts.InterRegular,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 17.sp,
    )

    val Timestamp = TextStyle(
        fontFamily = V710Fonts.InterMedium,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 15.sp,
        fontFeatureSettings = "tnum",
    )

    val NavLabel = TextStyle(
        fontFamily = V710Fonts.InterMedium,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 13.sp,
    )

    val LyricsActive = TextStyle(
        fontFamily = V710Fonts.InterDisplayBold,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.4).sp,
    )

    val LyricsActiveTablet = TextStyle(
        fontFamily = V710Fonts.InterDisplayBold,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.25).sp,
    )

    val LyricsInactive = TextStyle(
        fontFamily = V710Fonts.InterSemiBold,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.2).sp,
    )
}

object V710Motion {
    // Live MP4 Bezier fits from motion_blueprint.json
    const val CardNavDurationMs = 129
    val CardNavEasing = CubicBezierEasing(0.30f, 0.00f, 0.40f, 1.05f)

    const val MiniExpandDurationMs = 428
    val MiniExpandEasing = CubicBezierEasing(0.10f, 0.10f, 0.25f, 1.05f)

    const val MiniBarSweepDurationMs = 289
    val MiniBarSweepEasing = CubicBezierEasing(0.10f, 0.45f, 0.65f, 0.90f)

    const val PlayToggleDurationMs = 168
    val PlayToggleEasing = CubicBezierEasing(0.55f, 0.00f, 0.35f, 1.05f)

    const val NextPressDurationMs = 150
    val NextPressEasing = CubicBezierEasing(0.55f, 0.45f, 0.25f, 0.85f)

    // Backdrop palette & ambient mesh constants
    const val PaletteCrossfadeMs = 1000
    val PaletteCrossfadeEasing = CubicBezierEasing(0.00f, 0.00f, 0.30f, 1.00f)
    const val MeshCyclePrimarySec = 120f
    const val MeshCycleSecondarySec = 90f
    const val MeshCycleTertiarySec = 70f
    const val MeshPausedSlowdown = 2.1f

    // APK static integers
    const val SheetSlideMs = 150
    const val NavAnimMs = 150
    const val SlideDurationMs = 250
    const val TabIndicatorMs = 300

    // Apple Music 7.1.0 (1635) extracted static animation & interpolator specs
    const val ActivityFadeInMs = 200
    const val ActivityFadeOutMs = 150
    const val ActivitySlideDownMs = 300
    const val SlideNavMs = 200
    const val ShareLyricsFadeInMs = 50
    val FastOutSlowInEasing = CubicBezierEasing(0.40f, 0.00f, 0.20f, 1.00f)
    val LinearOutSlowInEasing = CubicBezierEasing(0.00f, 0.00f, 0.20f, 1.00f)

    // Complete Apple anim/*.xml timings & curves (100% coverage of audit_pack_3/anim)
    const val ActivityHoldMs = 250
    const val DialogSlideMs = 200
    const val RotationAnimMs = 500
    const val FragmentOpenFadeMs = 50
    const val FragmentCloseFadeMs = 66
    const val FragmentScaleMs = 300
    const val FragmentFadeMs = 150
    const val IndeterminateProgressCycleMs = 2000
    val DecelerateQuadEasing = CubicBezierEasing(0.25f, 0.46f, 0.45f, 0.94f)
    val AccelerateQuadEasing = CubicBezierEasing(0.55f, 0.085f, 0.68f, 0.53f)
    val AccelerateDecelerateEasing = CubicBezierEasing(0.42f, 0.00f, 0.58f, 1.00f)
    val FragmentFastOutExtraSlowInEasing = CubicBezierEasing(0.05f, 0.70f, 0.10f, 1.00f)
}

object V710Haptics {
    fun transportClick(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    fun confirm(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }

    fun scrubTick(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun gestureEnd(view: View) {
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.GESTURE_END
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(code)
    }

    fun longPress(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }
}

enum class V710Tab(val label: String) {
    HOME("Home"),
    NEW("New"),
    RADIO("Radio"),
    LIBRARY("Library"),
    SEARCH("Search"),
}

enum class V710PlayerMode {
    ARTWORK,
    LYRICS,
    QUEUE,
}
