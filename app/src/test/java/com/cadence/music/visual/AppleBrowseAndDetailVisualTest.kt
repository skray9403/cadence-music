package com.cadence.music.visual

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import com.cadence.music.appleui.AppleAlbumDetailScreen
import com.cadence.music.appleui.AppleArtistDetailScreen
import com.cadence.music.appleui.AppleBrowseContent
import com.cadence.music.appleui.AppleCatalog
import com.cadence.music.appleui.AppleNavTab
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h915dp-xxhdpi")
class AppleBrowseAndDetailVisualTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleTracks = AppleCatalog.tracks
    private val sampleTrack = sampleTracks.first()

    @Test
    fun renderHomeTab() {
        composeRule.setContent {
            AppleBrowseContent(
                selectedTab = AppleNavTab.Home,
                isSearchActive = false,
                tracks = sampleTracks,
                currentTrack = sampleTrack,
                reduceMotion = true,
                backgroundMotionEnabled = false,
                onToggleBackgroundMotion = {},
                onSelectTrack = { _, _ -> },
                onOpenAlbum = {},
                onOpenArtist = {},
                onScrollCollapseSignal = { _, _ -> },
            )
        }
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithText("Top Picks for You").assertIsDisplayed()
        composeRule.onNodeWithText("Recently Played").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/apple_home_tab.png")
    }

    @Test
    fun renderNewTab() {
        composeRule.setContent {
            AppleBrowseContent(
                selectedTab = AppleNavTab.New,
                isSearchActive = false,
                tracks = sampleTracks,
                currentTrack = sampleTrack,
                reduceMotion = true,
                backgroundMotionEnabled = false,
                onToggleBackgroundMotion = {},
                onSelectTrack = { _, _ -> },
                onOpenAlbum = {},
                onOpenArtist = {},
                onScrollCollapseSignal = { _, _ -> },
            )
        }
        composeRule.onNodeWithText("New").assertIsDisplayed()
        composeRule.onNodeWithText("UPDATED PLAYLIST").assertIsDisplayed()
        composeRule.onNodeWithText("The Top Songs of 2026").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/apple_new_tab.png")
    }

    @Test
    fun renderRadioTab() {
        composeRule.setContent {
            AppleBrowseContent(
                selectedTab = AppleNavTab.Radio,
                isSearchActive = false,
                tracks = sampleTracks,
                currentTrack = sampleTrack,
                reduceMotion = true,
                backgroundMotionEnabled = false,
                onToggleBackgroundMotion = {},
                onSelectTrack = { _, _ -> },
                onOpenAlbum = {},
                onOpenArtist = {},
                onScrollCollapseSignal = { _, _ -> },
            )
        }
        composeRule.onNodeWithText("Radio").assertIsDisplayed()
        composeRule.onNodeWithText("On Air Now").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/apple_radio_tab.png")
    }

    @Test
    fun renderLibraryTab() {
        composeRule.setContent {
            AppleBrowseContent(
                selectedTab = AppleNavTab.Library,
                isSearchActive = false,
                tracks = sampleTracks,
                currentTrack = sampleTrack,
                reduceMotion = true,
                backgroundMotionEnabled = false,
                onToggleBackgroundMotion = {},
                onSelectTrack = { _, _ -> },
                onOpenAlbum = {},
                onOpenArtist = {},
                onScrollCollapseSignal = { _, _ -> },
            )
        }
        composeRule.onNodeWithText("Library").assertIsDisplayed()
        composeRule.onNodeWithText("Playlists").assertIsDisplayed()
        composeRule.onNodeWithText("Artists").assertIsDisplayed()
        composeRule.onNodeWithText("Albums").assertIsDisplayed()
        composeRule.onNodeWithText("Songs").assertIsDisplayed()
        composeRule.onNodeWithText("TV & Movies").assertIsDisplayed()
        composeRule.onNodeWithText("Recently Added").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/apple_library_tab.png")
    }

    @Test
    fun renderSearchLanding() {
        composeRule.setContent {
            AppleBrowseContent(
                selectedTab = AppleNavTab.Home,
                isSearchActive = true,
                tracks = sampleTracks,
                currentTrack = sampleTrack,
                reduceMotion = true,
                backgroundMotionEnabled = false,
                onToggleBackgroundMotion = {},
                onSelectTrack = { _, _ -> },
                onOpenAlbum = {},
                onOpenArtist = {},
                onScrollCollapseSignal = { _, _ -> },
                searchQuery = "",
                onSearchQueryChange = {},
            )
        }
        composeRule.onNodeWithText("Search").assertIsDisplayed()
        composeRule.onNodeWithText("Artists, Songs, Lyrics and more").assertIsDisplayed()
        composeRule.onNodeWithText("DJ Mixes").assertIsDisplayed()
        composeRule.onNodeWithText("Bollywood").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/apple_search_landing.png")
    }

    @Test
    fun renderSearchActive() {
        composeRule.setContent {
            AppleBrowseContent(
                selectedTab = AppleNavTab.Home,
                isSearchActive = true,
                tracks = sampleTracks,
                currentTrack = sampleTrack,
                reduceMotion = true,
                backgroundMotionEnabled = false,
                onToggleBackgroundMotion = {},
                onSelectTrack = { _, _ -> },
                onOpenAlbum = {},
                onOpenArtist = {},
                onScrollCollapseSignal = { _, _ -> },
                searchQuery = sampleTrack.primaryArtist.take(5),
                onSearchQueryChange = {},
            )
        }
        composeRule.onNodeWithText("Catalog").assertIsDisplayed()
        composeRule.onNodeWithText("Your Library").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/apple_search_active.png")
    }

    @Test
    fun renderArtistDetail() {
        composeRule.setContent {
            AppleArtistDetailScreen(
                artistName = sampleTrack.primaryArtist,
                allTracks = sampleTracks,
                currentTrack = sampleTrack,
                reduceMotion = true,
                onBack = {},
                onSelectTrack = { _, _ -> },
                onOpenAlbum = {},
                onScrollCollapseSignal = { _, _ -> },
            )
        }
        composeRule.onAllNodesWithText(sampleTrack.primaryArtist)[0].assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Play ${sampleTrack.primaryArtist}").assertIsDisplayed()
        composeRule.onNodeWithText("Top Songs").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/apple_artist_detail.png")
    }

    @Test
    fun renderAlbumDetail() {
        composeRule.setContent {
            AppleAlbumDetailScreen(
                track = sampleTrack,
                allTracks = sampleTracks,
                currentTrack = sampleTrack,
                reduceMotion = true,
                onBack = {},
                onSelectTrack = { _, _ -> },
                onOpenArtist = {},
                onScrollCollapseSignal = { _, _ -> },
            )
        }
        composeRule.onNodeWithText("Play").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Shuffle").assertIsDisplayed()
        composeRule.onNodeWithText("Lossless").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("build/outputs/roborazzi/apple_album_detail.png")
    }
}
