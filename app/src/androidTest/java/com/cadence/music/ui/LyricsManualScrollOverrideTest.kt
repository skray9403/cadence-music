package com.cadence.music.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.cadence.music.model.PlaybackPosition
import com.cadence.music.model.PlayerUiState
import com.cadence.music.model.Track
import com.cadence.music.ui.screens.NowPlayingSheet
import com.cadence.music.ui.theme.CadenceTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LyricsManualScrollOverrideTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun manualScroll_suppressesAutoScroll_andLineTapSeeks() {
        val synced = List(40) { idx -> (idx * 3_000L) to "Lyric line $idx for synced scrolling verification" }
        val posFlow = MutableStateFlow(PlaybackPosition(0L, 120_000L))
        val seeks = mutableListOf<Float>()
        val track = Track(
            id = 2L,
            title = "Synced Lyrics Track",
            artist = "Cadence",
            album = "Test",
            albumId = 2L,
            durationMs = 120_000L,
            contentUri = null,
            artUri = null,
            syncedLyrics = synced,
        )

        composeRule.setContent {
            CadenceTheme {
                NowPlayingSheet(
                    uiState = PlayerUiState(
                        tracks = listOf(track),
                        currentTrack = track,
                        isPlaying = true,
                        positionMs = 0L,
                        durationMs = 120_000L,
                    ),
                    playbackPositionFlow = posFlow,
                    isTabletop = false,
                    onDismiss = {},
                    onTogglePlayPause = {},
                    onSkipNext = {},
                    onSkipPrevious = {},
                    onSeek = { seeks += it },
                    onToggleFavorite = {},
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onPlayTrack = {},
                )
            }
        }

        composeRule.onNodeWithTag("lyrics_tab_button").performClick()
        composeRule.onNodeWithTag("lyrics_list").assertIsDisplayed()

        composeRule.onNodeWithTag("lyrics_list").performTouchInput {
            swipeUp(startY = bottom * 0.8f, endY = top + 50f, durationMillis = 200L)
        }
        composeRule.waitForIdle()

        // Advance active line while user manually scrolled away
        posFlow.value = PlaybackPosition(3_100L, 120_000L)
        composeRule.waitForIdle()
        posFlow.value = PlaybackPosition(6_100L, 120_000L)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("lyric_line_0").assertDoesNotExist()
        composeRule.onNodeWithTag("lyric_line_15").performClick()
        composeRule.waitForIdle()

        assertTrue("Expected seek callback when tapping lyric_line_15", seeks.isNotEmpty())
    }
}
