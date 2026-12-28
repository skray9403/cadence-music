package com.cadence.music.visual

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.cadence.music.appleui.AppleBackdropUtils
import com.cadence.music.appleui.AppleCatalog
import com.cadence.music.appleui.AppleLyricLine
import com.cadence.music.appleui.AppleNowPlayingOverlay
import com.cadence.music.appleui.AppleRepeatMode
import com.cadence.music.appleui.PlayerMode
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi")
class AppleNowPlayingVisualTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun brightSnowTrack() = AppleCatalog.tracks.first().copy(
        id = "mariah-christmas",
        title = "All I Want for Christmas Is You",
        artist = "Mariah Carey",
        primaryArtist = "Mariah Carey",
        badgeLabel = "Lossless",
        durationSec = 241,
        motionPosterUrl = null,
        motionBgColorHex = "#FFFFFF",
        accentColor = Color(0xFF4F88B8),
        warmPillTint = Color(0xFFBDDDF5),
        lyrics = listOf(
            AppleLyricLine(
                timeSec = 10,
                words = listOf("I ", "don't ", "want ", "a ", "lot ", "for ", "Christ", "mas"),
                startMs = 10_000L,
                endMs = 14_000L,
                wordTimings = listOf(
                    10_000L to "I ",
                    10_400L to "don't ",
                    10_900L to "want ",
                    11_400L to "a ",
                    11_800L to "lot ",
                    12_200L to "for ",
                    12_700L to "Christ",
                    13_300L to "mas",
                ),
            ),
            AppleLyricLine(
                timeSec = 15,
                words = listOf("There", "is", "just", "one", "thing", "I", "need"),
                startMs = 15_000L,
                endMs = 19_000L,
            ),
            AppleLyricLine(
                timeSec = 20,
                words = listOf("I", "don't", "care", "about", "the", "presents"),
                startMs = 20_000L,
                endMs = 24_000L,
            ),
        ),
    )

    @Test
    fun brightWhiteMotionBgColorClampsForWhiteTextLegibility() {
        val clamped = Color(AppleBackdropUtils.clampBackdropForWhiteText(0xFFFFFFFF.toInt()))
        assertTrue("Expected clamped luminance <= 0.30, got ${clamped.luminance()}", clamped.luminance() <= 0.30f)
    }

    @Test
    fun renderNowPlayingFullBleedWhiteBackdrop() {
        val brightTrack = brightSnowTrack()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(1f),
                miniPillRect = Rect.Zero,
                miniArtRect = Rect.Zero,
                track = brightTrack,
                queue = AppleCatalog.tracks,
                isPlaying = true,
                progressFraction = 0.05f,
                mode = PlayerMode.ARTWORK,
                isFavorite = false,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 0.85f,
                backgroundMotionEnabled = false,
                fullBleedPosterEnabled = true,
                onTogglePlay = {},
                onSkipPrev = {},
                onSkipNext = {},
                onSeekFraction = {},
                onModeChange = {},
                onToggleFavorite = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onToggleAutoplay = {},
                onVocalLevelChange = {},
                onToggleBackgroundMotion = {},
                onToggleFullBleedPoster = {},
                onSelectTrack = {},
                onOpenArtist = {},
                reduceMotion = true,
            )
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.onNodeWithText("Lossless").assertIsDisplayed()
        val rootBounds = composeRule.onRoot().getUnclippedBoundsInRoot()
        val rootWidth = (rootBounds.right - rootBounds.left).value.coerceAtLeast(1f)
        val prevBounds = composeRule.onNodeWithContentDescription("Previous").getUnclippedBoundsInRoot()
        val pauseBounds = composeRule.onNodeWithContentDescription("Pause").getUnclippedBoundsInRoot()
        val nextBounds = composeRule.onNodeWithContentDescription("Next").getUnclippedBoundsInRoot()
        val losslessBounds = composeRule.onNodeWithText("Lossless").getUnclippedBoundsInRoot()
        val lyricsBtnBounds = composeRule.onNodeWithContentDescription("Lyrics").getUnclippedBoundsInRoot()

        val prevCenterPct = ((prevBounds.left + prevBounds.right).value * 0.5f) / rootWidth
        val pauseCenterPct = ((pauseBounds.left + pauseBounds.right).value * 0.5f) / rootWidth
        val nextCenterPct = ((nextBounds.left + nextBounds.right).value * 0.5f) / rootWidth
        assertTrue("Previous center drifted: $prevCenterPct", prevCenterPct in 0.18f..0.32f)
        assertTrue("Pause center drifted: $pauseCenterPct", pauseCenterPct in 0.46f..0.54f)
        assertTrue("Next center drifted: $nextCenterPct", nextCenterPct in 0.68f..0.82f)
        val scrubToTransportDp = (pauseBounds.top - losslessBounds.bottom).value
        val transportToModesDp = (lyricsBtnBounds.top - pauseBounds.bottom).value
        assertTrue("Scrubber->Transport cramped: ${scrubToTransportDp}dp", scrubToTransportDp >= 20f)
        assertTrue("Transport->Modes cramped: ${transportToModesDp}dp", transportToModesDp >= 28f)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_now_playing_white_backdrop.png")
    }

    @Test
    fun renderNowPlayingLyricsView() {
        val brightTrack = brightSnowTrack()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(1f),
                miniPillRect = Rect.Zero,
                miniArtRect = Rect.Zero,
                track = brightTrack,
                queue = AppleCatalog.tracks,
                isPlaying = false,
                progressFraction = 13.25f / 241f,
                mode = PlayerMode.LYRICS,
                isFavorite = true,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 0.85f,
                backgroundMotionEnabled = false,
                fullBleedPosterEnabled = false,
                onTogglePlay = {},
                onSkipPrev = {},
                onSkipNext = {},
                onSeekFraction = {},
                onModeChange = {},
                onToggleFavorite = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onToggleAutoplay = {},
                onVocalLevelChange = {},
                onToggleBackgroundMotion = {},
                onToggleFullBleedPoster = {},
                onSelectTrack = {},
                onOpenArtist = {},
                reduceMotion = false,
            )
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_now_playing_lyrics.png")
    }

    @Test
    fun renderNowPlayingQueueViewOnWhiteBackdrop() {
        val brightTrack = brightSnowTrack()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(1f),
                miniPillRect = Rect.Zero,
                miniArtRect = Rect.Zero,
                track = brightTrack,
                queue = AppleCatalog.tracks,
                isPlaying = true,
                progressFraction = 0.08f,
                mode = PlayerMode.QUEUE,
                isFavorite = false,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 0.85f,
                backgroundMotionEnabled = false,
                fullBleedPosterEnabled = false,
                onTogglePlay = {},
                onSkipPrev = {},
                onSkipNext = {},
                onSeekFraction = {},
                onModeChange = {},
                onToggleFavorite = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onToggleAutoplay = {},
                onVocalLevelChange = {},
                onToggleBackgroundMotion = {},
                onToggleFullBleedPoster = {},
                onSelectTrack = {},
                onOpenArtist = {},
                reduceMotion = true,
            )
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.onNodeWithText("Continue Playing").assertIsDisplayed()
        composeRule.onNodeWithText("From Mariah Carey").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_now_playing_queue.png")
    }

    @Test
    fun renderNowPlayingMidExpansionPillMorph() {
        val brightTrack = brightSnowTrack()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(0.32f),
                miniPillRect = Rect(left = 42f, top = 2220f, right = 1191f, bottom = 2388f),
                miniArtRect = Rect(left = 72f, top = 2244f, right = 192f, bottom = 2364f),
                track = brightTrack,
                queue = AppleCatalog.tracks,
                isPlaying = true,
                progressFraction = 0.08f,
                mode = PlayerMode.ARTWORK,
                isFavorite = false,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 0.85f,
                backgroundMotionEnabled = false,
                fullBleedPosterEnabled = false,
                onTogglePlay = {},
                onSkipPrev = {},
                onSkipNext = {},
                onSeekFraction = {},
                onModeChange = {},
                onToggleFavorite = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onToggleAutoplay = {},
                onVocalLevelChange = {},
                onToggleBackgroundMotion = {},
                onToggleFullBleedPoster = {},
                onSelectTrack = {},
                onOpenArtist = {},
                reduceMotion = false,
            )
        }
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_now_playing_mid_expansion.png")
    }

    @Test
    fun renderNowPlayingMidMorph35() {
        val brightTrack = brightSnowTrack()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(0.35f),
                miniPillRect = Rect(left = 42f, top = 2220f, right = 1191f, bottom = 2388f),
                miniArtRect = Rect(left = 72f, top = 2244f, right = 192f, bottom = 2364f),
                track = brightTrack,
                queue = AppleCatalog.tracks,
                isPlaying = true,
                progressFraction = 0.08f,
                mode = PlayerMode.ARTWORK,
                isFavorite = false,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 0.85f,
                backgroundMotionEnabled = false,
                fullBleedPosterEnabled = false,
                onTogglePlay = {},
                onSkipPrev = {},
                onSkipNext = {},
                onSeekFraction = {},
                onModeChange = {},
                onToggleFavorite = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onToggleAutoplay = {},
                onVocalLevelChange = {},
                onToggleBackgroundMotion = {},
                onToggleFullBleedPoster = {},
                onSelectTrack = {},
                onOpenArtist = {},
                reduceMotion = false,
            )
        }
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_now_playing_mid_morph_35.png")
    }

    @Test
    fun renderNowPlayingModeMorphMidTransition() {
        val brightTrack = brightSnowTrack()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(1f),
                miniPillRect = Rect.Zero,
                miniArtRect = Rect.Zero,
                track = brightTrack,
                queue = AppleCatalog.tracks,
                isPlaying = true,
                progressFraction = 13.25f / 241f,
                mode = PlayerMode.LYRICS,
                isFavorite = true,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 0.85f,
                backgroundMotionEnabled = false,
                fullBleedPosterEnabled = false,
                onTogglePlay = {},
                onSkipPrev = {},
                onSkipNext = {},
                onSeekFraction = {},
                onModeChange = {},
                onToggleFavorite = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onToggleAutoplay = {},
                onVocalLevelChange = {},
                onToggleBackgroundMotion = {},
                onToggleFullBleedPoster = {},
                onSelectTrack = {},
                onOpenArtist = {},
                reduceMotion = false,
                forcedModeHeaderProgress = 0.5f,
            )
        }
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_now_playing_mode_morph.png")
    }

    @Test
    fun renderNowPlayingFullBleedPoster() {
        val brightTrack = brightSnowTrack()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(1f),
                miniPillRect = Rect.Zero,
                miniArtRect = Rect.Zero,
                track = brightTrack,
                queue = AppleCatalog.tracks,
                isPlaying = true,
                progressFraction = 0.06f,
                mode = PlayerMode.ARTWORK,
                isFavorite = true,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 0.85f,
                backgroundMotionEnabled = false,
                fullBleedPosterEnabled = true,
                onTogglePlay = {},
                onSkipPrev = {},
                onSkipNext = {},
                onSeekFraction = {},
                onModeChange = {},
                onToggleFavorite = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onToggleAutoplay = {},
                onVocalLevelChange = {},
                onToggleBackgroundMotion = {},
                onToggleFullBleedPoster = {},
                onSelectTrack = {},
                onOpenArtist = {},
                reduceMotion = true,
                fullBleedPoster = true,
            )
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_now_playing_fullbleed.png")
    }

    @Test
    fun renderNowPlayingMidMorph20() {
        val brightTrack = brightSnowTrack()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(0.20f),
                miniPillRect = Rect(left = 42f, top = 2220f, right = 1191f, bottom = 2388f),
                miniArtRect = Rect(left = 72f, top = 2244f, right = 192f, bottom = 2364f),
                track = brightTrack,
                queue = AppleCatalog.tracks,
                isPlaying = true,
                progressFraction = 0.08f,
                mode = PlayerMode.ARTWORK,
                isFavorite = false,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 0.85f,
                backgroundMotionEnabled = false,
                fullBleedPosterEnabled = false,
                onTogglePlay = {},
                onSkipPrev = {},
                onSkipNext = {},
                onSeekFraction = {},
                onModeChange = {},
                onToggleFavorite = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onToggleAutoplay = {},
                onVocalLevelChange = {},
                onToggleBackgroundMotion = {},
                onToggleFullBleedPoster = {},
                onSelectTrack = {},
                onOpenArtist = {},
                reduceMotion = false,
            )
        }
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_now_playing_mid_morph_20.png")
    }

    @Test
    fun renderPortraitPosterLyricsCleanZeroPaused() {
        val portraitTrack = AppleCatalog.tracks.first { it.posterRes != null }
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(1f),
                miniPillRect = Rect.Zero,
                miniArtRect = Rect.Zero,
                track = portraitTrack,
                queue = AppleCatalog.tracks,
                isPlaying = false,
                progressFraction = 0f,
                positionMsProvider = { 0L },
                mode = PlayerMode.LYRICS,
                isFavorite = true,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 0.85f,
                backgroundMotionEnabled = false,
                fullBleedPosterEnabled = true,
                onTogglePlay = {},
                onSkipPrev = {},
                onSkipNext = {},
                onSeekFraction = {},
                onModeChange = {},
                onToggleFavorite = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onToggleAutoplay = {},
                onVocalLevelChange = {},
                onToggleBackgroundMotion = {},
                onToggleFullBleedPoster = {},
                onSelectTrack = {},
                onOpenArtist = {},
                reduceMotion = true,
            )
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_now_playing_portrait_lyrics_zero.png")
    }

    @Test
    fun renderPortraitPosterQueueCompactHeader() {
        val portraitTrack = AppleCatalog.tracks.first { it.posterRes != null }
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(1f),
                miniPillRect = Rect.Zero,
                miniArtRect = Rect.Zero,
                track = portraitTrack,
                queue = AppleCatalog.tracks,
                isPlaying = true,
                progressFraction = 0.12f,
                mode = PlayerMode.QUEUE,
                isFavorite = false,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 0.85f,
                backgroundMotionEnabled = false,
                fullBleedPosterEnabled = true,
                onTogglePlay = {},
                onSkipPrev = {},
                onSkipNext = {},
                onSeekFraction = {},
                onModeChange = {},
                onToggleFavorite = {},
                onToggleShuffle = {},
                onCycleRepeat = {},
                onToggleAutoplay = {},
                onVocalLevelChange = {},
                onToggleBackgroundMotion = {},
                onToggleFullBleedPoster = {},
                onSelectTrack = {},
                onOpenArtist = {},
                reduceMotion = true,
            )
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_now_playing_portrait_queue.png")
    }
}
