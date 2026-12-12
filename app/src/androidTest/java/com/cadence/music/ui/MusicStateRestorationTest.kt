package com.cadence.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MusicStateRestorationTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Composable
    private fun SaveableMusicHarness() {
        val listState = rememberLazyListState()
        var sheetExpanded by rememberSaveable { mutableStateOf(false) }
        var showLyrics by rememberSaveable { mutableStateOf(false) }

        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f).testTag("playlist_tracks"),
                ) {
                    items(100, key = { it }) { idx ->
                        Text(
                            text = "Track $idx",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .testTag("track_item_$idx"),
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .testTag("mini_player")
                        .clickable { sheetExpanded = true },
                )
            }
            if (sheetExpanded) {
                Column(Modifier.fillMaxSize().testTag("now_playing_sheet")) {
                    Text(
                        text = "Collapse",
                        modifier = Modifier.testTag("collapse_sheet_button").clickable { sheetExpanded = false },
                    )
                    Text(
                        text = "Lyrics",
                        modifier = Modifier.testTag("lyrics_tab_button").clickable { showLyrics = true },
                    )
                    if (showLyrics) {
                        LazyColumn(Modifier.fillMaxSize().testTag("lyrics_list")) {
                            items(20) { i -> Text("Line $i", Modifier.testTag("lyric_line_$i")) }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun playlistScroll_andExpandedNowPlayingSheet_surviveProcessDeath() {
        val restorationTester = StateRestorationTester(composeRule)
        restorationTester.setContent { SaveableMusicHarness() }

        composeRule.onNodeWithTag("playlist_tracks").performScrollToIndex(35)
        composeRule.onNodeWithTag("track_item_35").assertIsDisplayed()

        composeRule.onNodeWithTag("mini_player").performClick()
        composeRule.onNodeWithTag("lyrics_tab_button").performClick()
        composeRule.onNodeWithTag("lyrics_list").assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        composeRule.onNodeWithTag("now_playing_sheet").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_list").assertIsDisplayed()

        composeRule.onNodeWithTag("collapse_sheet_button").performClick()
        composeRule.onNodeWithTag("track_item_35").assertIsDisplayed()
    }
}
