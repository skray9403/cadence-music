package com.cadence.music.visual

import androidx.compose.animation.core.Animatable
import androidx.compose.ui.geometry.Rect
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
import com.cadence.music.appleui.AppleGenreHubScreen
import com.cadence.music.appleui.AppleMusicFluidRoot
import com.cadence.music.appleui.AppleNavTab
import com.cadence.music.appleui.AppleNowPlayingOverlay
import com.cadence.music.appleui.AppleRepeatMode
import com.cadence.music.appleui.PlayerMode
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w915dp-h412dp-xxhdpi")
class AppleLandscapeVisualTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val sampleTracks = AppleCatalog.tracks
    private val sampleTrack = sampleTracks.first()

    @Test
    fun renderLandscapeFullShell() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleMusicFluidRoot()
        }
        composeRule.mainClock.advanceTimeBy(250L)
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Search").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_landscape_shell.png")
    }

    @Test
    fun renderLandscapeHomeTab() {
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
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_landscape_home.png")
    }

    @Test
    fun renderLandscapeRadioTab() {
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
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_landscape_radio.png")
    }

    @Test
    fun renderLandscapeSearchLanding() {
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
        composeRule.onNodeWithText("Bollywood").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_landscape_search.png")
    }

    @Test
    fun renderLandscapeLibraryTab() {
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
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_landscape_library.png")
    }

    @Test
    fun renderLandscapeArtistDetail() {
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
        composeRule.onNodeWithText("Top Songs").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_landscape_artist_detail.png")
    }

    @Test
    fun renderLandscapeAlbumDetail() {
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
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_landscape_album_detail.png")
    }

    @Test
    fun renderLandscapeGenreHub() {
        composeRule.setContent {
            AppleGenreHubScreen(
                genreName = "Bollywood",
                startColorArgb = 0xFFA276FFL,
                endColorArgb = 0xFF5E35B8L,
                allTracks = sampleTracks,
                currentTrack = sampleTrack,
                reduceMotion = true,
                onBack = {},
                onSelectTrack = {},
                onOpenAlbum = {},
            )
        }
        composeRule.onAllNodesWithText("Bollywood")[0].assertIsDisplayed()
        composeRule.onNodeWithText("Top Songs").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_landscape_genre_hub.png")
    }

    @Test
    fun renderLandscapeNowPlayingArtwork() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(1f),
                miniPillRect = Rect.Zero,
                miniArtRect = Rect.Zero,
                track = sampleTrack,
                queue = sampleTracks,
                isPlaying = true,
                progressFraction = 0.25f,
                mode = PlayerMode.ARTWORK,
                isFavorite = false,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 1.0f,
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
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithContentDescription("Lyrics").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Up Next").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_landscape_now_playing_artwork.png")
    }

    @Test
    fun renderLandscapeNowPlayingLyrics() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppleNowPlayingOverlay(
                expansion = Animatable(1f),
                miniPillRect = Rect.Zero,
                miniArtRect = Rect.Zero,
                track = sampleTrack,
                queue = sampleTracks,
                isPlaying = true,
                progressFraction = 0.25f,
                mode = PlayerMode.LYRICS,
                isFavorite = false,
                shuffleEnabled = false,
                repeatMode = AppleRepeatMode.OFF,
                autoplayEnabled = true,
                vocalLevel = 1.0f,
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
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onNodeWithContentDescription("Lyrics").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/apple_landscape_now_playing_lyrics.png")
    }
}
