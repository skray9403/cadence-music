package com.cadence.music.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cadence.music.model.PlaybackPosition
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.ui.screens.NowPlayingSheet
import com.cadence.music.ui.theme.CadenceTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScrubberDecouplingTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun draggingScrubber_ignoresLivePlaybackTicks_andCommitsOnceOnRelease() {
        val durationMs = 200_000L
        val posFlow = MutableStateFlow(PlaybackPosition(20_000L, durationMs))
        val committedSeeks = mutableListOf<Float>()
        val track = Track(
            id = 1L,
            title = "Scrubber Track",
            artist = "Cadence",
            album = "Test",
            albumId = 1L,
            durationMs = durationMs,
            contentUri = null,
            artUri = null,
        )

        composeRule.setContent {
            CadenceTheme {
                NowPlayingSheet(
                    uiState = PlayerUiState(
                        tracks = listOf(track),
                        currentTrack = track,
                        isPlaying = true,
                        positionMs = 20_000L,
                        durationMs = durationMs,
                    ),
                    playbackPositionFlow = posFlow,
                    isTabletop = false,
                    onDismiss = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeek = { committedSeeks += it },
                    onToggleFavorite = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onPlayTrack = {},
                )
            }
        }

        val scrubber = composeRule.onNodeWithTag("playback_scrubber")
        scrubber.performTouchInput {
            down(Offset(left + width * 0.10f, centerY))
            advanceEventTime(16L)
            moveTo(Offset(left + width * 0.75f, centerY))
            advanceEventTime(16L)
        }

        val dragged = scrubber.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        assertTrue("Expected dragged in 0.60..0.85, got $dragged", dragged in 0.60f..0.85f)
        assertEquals("Seek must not commit while dragging", 0, committedSeeks.size)

        repeat(5) { tick ->
            posFlow.value = PlaybackPosition(21_000L + (tick * 1_000L), durationMs)
            composeRule.waitForIdle()
        }

        val afterTicks = scrubber.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current
        assertEquals("Live ticks overwrote drag position", dragged, afterTicks, 0.03f)

        scrubber.performTouchInput { up() }
        composeRule.waitForIdle()

        assertEquals(1, committedSeeks.size)
        assertTrue("Committed fraction out of range: ${committedSeeks.first()}", committedSeeks.first() in 0.60f..0.85f)
    }
}
