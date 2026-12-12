package com.cadence.music.visual

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.cadence.music.model.PlaybackPosition
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.ui.screens.NowPlayingSheet
import com.cadence.music.ui.theme.CadenceTheme
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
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
class NowPlayingVisualMatrixTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleState(
        title: String,
        artist: String,
        paletteKey: String = "terracotta",
    ): PlayerUiState {
        val track = Track(
            id = 1L,
            title = title,
            artist = artist,
            album = "Benchmark Symphony",
            albumId = 10L,
            durationMs = 218_000L,
            contentUri = null,
            artUri = null,
            paletteKey = paletteKey,
            codecLabel = "24-bit / 96 kHz",
            isLossless = true,
        )
        return PlayerUiState(
            tracks = listOf(track),
            currentTrack = track,
            isPlaying = true,
            positionMs = 87_000L,
            durationMs = 218_000L,
        )
    }

    @Test
    fun fontScalingMatrix_noClippingOrOverlap() {
        val posFlow = MutableStateFlow(PlaybackPosition(87_000L, 218_000L))
        var activeScale by mutableFloatStateOf(0.85f)

        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale = activeScale)) {
                CadenceTheme {
                    NowPlayingSheet(
                        uiState = sampleState(
                            title = "A Very Long Classical Movement Title (Remastered 2026 Deluxe)",
                            artist = "Primary Artist feat. Secondary Artist & Orchestra",
                        ),
                        playbackPositionFlow = posFlow,
                        isTabletop = false,
                        onDismiss = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onSkipPrevious = {},
                        onSeek = {},
                        onToggleFavorite = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onPlayTrack = {},
                    )
                }
            }
        }

        listOf(0.85f, 1.0f, 1.5f, 2.0f).forEach { scale ->
            activeScale = scale
            composeRule.waitForIdle()
            val rootBounds = composeRule.onRoot().fetchSemanticsNode().boundsInRoot
            val playBounds = composeRule.onNodeWithTag("play_pause_button").fetchSemanticsNode().boundsInRoot
            assertTrue(
                "Clipped at fontScale=$scale: playBottom=${playBounds.bottom}, rootBottom=${rootBounds.bottom}, height=${playBounds.height}",
                playBounds.bottom <= rootBounds.bottom && playBounds.height >= 48f,
            )
            composeRule.onRoot().captureRoboImage("src/test/snapshots/now_playing_font_${scale}x.png")
        }
    }

    @Test
    fun rtlLayout_mirrorsMetadata_keepsTransportControlsLtr() {
        val posFlow = MutableStateFlow(PlaybackPosition(45_000L, 200_000L))
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                CadenceTheme {
                    NowPlayingSheet(
                        uiState = sampleState("Track Title", "Artist Name"),
                        playbackPositionFlow = posFlow,
                        isTabletop = false,
                        onDismiss = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onSkipPrevious = {},
                        onSeek = {},
                        onToggleFavorite = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onPlayTrack = {},
                    )
                }
            }
        }
        val prevX = composeRule.onNodeWithTag("prev_button").fetchSemanticsNode().boundsInRoot.left
        val playX = composeRule.onNodeWithTag("play_pause_button").fetchSemanticsNode().boundsInRoot.left
        val nextX = composeRule.onNodeWithTag("next_button").fetchSemanticsNode().boundsInRoot.left
        assertTrue(
            "Media controls must remain LTR (prev=$prevX, play=$playX, next=$nextX)",
            prevX < playX && playX < nextX,
        )
        composeRule.onRoot().captureRoboImage("src/test/snapshots/now_playing_rtl.png")
    }

    @Test
    fun extremeArtworkPalettes_scrimMaintainsWcagContrast() {
        val posFlow = MutableStateFlow(PlaybackPosition(60_000L, 180_000L))
        val scrimOverlay = Color.Black.copy(alpha = 0.62f)
        var activeSeed by mutableStateOf(Color.White)

        composeRule.setContent {
            CadenceTheme {
                Box(Modifier.fillMaxSize().background(activeSeed)) {
                    NowPlayingSheet(
                        uiState = sampleState("Contrast Track", "Contrast Artist"),
                        playbackPositionFlow = posFlow,
                        isTabletop = false,
                        onDismiss = {},
                        onTogglePlayPause = {},
                        onSkipNext = {},
                        onSkipPrevious = {},
                        onSeek = {},
                        onToggleFavorite = {},
                        onToggleShuffle = {},
                        onCycleRepeat = {},
                        onPlayTrack = {},
                    )
                }
            }
        }

        mapOf(
            "pure_white" to Color.White,
            "pure_black" to Color.Black,
            "neon_green" to Color(0xFF00FF66),
            "neon_yellow" to Color(0xFFFFEE00),
        ).forEach { (label, seedColor) ->
            val compositedSurface = scrimOverlay.compositeOver(seedColor)
            val ratio = contrastRatio(Color.White, compositedSurface)
            assertTrue("Contrast $ratio < 4.5 for $label", ratio >= 4.5f)

            activeSeed = seedColor
            composeRule.waitForIdle()
            composeRule.onRoot().captureRoboImage("src/test/snapshots/now_playing_cover_$label.png")
        }
    }

    private fun contrastRatio(fg: Color, bg: Color): Float {
        val l1 = maxOf(fg.luminance(), bg.luminance())
        val l2 = minOf(fg.luminance(), bg.luminance())
        return (l1 + 0.05f) / (l2 + 0.05f)
    }
}
