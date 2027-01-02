package com.cadence.music.v710ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.cadence.music.applebridge.AppleBridgeActions
import com.cadence.music.applebridge.AppleBridgeUiState
import com.cadence.music.applebridge.AppleCollectionDetailState
import com.cadence.music.applebridge.AppleCollectionSummary
import com.cadence.music.appleui.AppleCatalog
import com.cadence.music.appleui.AppleLyricLine
import com.cadence.music.appleui.AppleTrack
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
@Config(sdk = [35], qualifiers = "w411dp-h915dp-night-xxhdpi")
class V710VisualParityTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun noOpActions() = object : AppleBridgeActions {
        override fun onPlayPause() {}
        override fun onSkipNext() {}
        override fun onSkipPrevious() {}
        override fun onSeekFraction(fraction: Float) {}
        override fun onSelectTrack(track: AppleTrack) {}
        override fun onToggleShuffle() {}
        override fun onCycleRepeat() {}
        override fun onToggleFavorite() {}
        override fun onSearchQueryChange(query: String) {}
        override fun onToggleWaitForBestSource(enabled: Boolean) {}
        override fun onTogglePreferOnlineLossless(enabled: Boolean) {}
        override fun onToggleUsbDirectAudio(enabled: Boolean) {}
        override fun onToggleTidal(enabled: Boolean) {}
        override fun onToggleQobuz(enabled: Boolean) {}
        override fun onToggleJioSaavn(enabled: Boolean) {}
        override fun onToggleSkipSilence(enabled: Boolean) {}
        override fun onSetSleepTimer(mode: String) {}
        override fun onSetSpeedPitch(speed: Float, pitch: Float) {}
        override fun onResetCircuitBreakers() {}
    }

    private fun sampleDivideTrack(): AppleTrack = AppleCatalog.tracks.first().copy(
        id = "shape-of-you",
        title = "Shape of You",
        artist = "Ed Sheeran",
        primaryArtist = "Ed Sheeran",
        album = "÷ (Deluxe)",
        artUrl = null,
        badgeLabel = "Lossless",
        durationSec = 233,
        accentColor = Color(0xFF1A7FA6),
        warmPillTint = Color(0xFF63B8D8),
        lyrics = listOf(
            AppleLyricLine(
                timeSec = 10,
                words = listOf("The ", "club ", "isn't ", "the ", "best ", "place ", "to ", "find ", "a ", "lover"),
                startMs = 10_000L,
                endMs = 14_000L,
            ),
            AppleLyricLine(
                timeSec = 15,
                words = listOf("So ", "the ", "bar ", "is ", "where ", "I ", "go"),
                startMs = 15_000L,
                endMs = 19_000L,
            ),
            AppleLyricLine(
                timeSec = 20,
                words = listOf("Me ", "and ", "my ", "friends ", "at ", "the ", "table ", "doing ", "shots"),
                startMs = 20_000L,
                endMs = 24_000L,
            ),
        ),
    )

    private fun sampleState(activeCollection: AppleCollectionDetailState? = null): AppleBridgeUiState {
        val main = sampleDivideTrack()
        val others = AppleCatalog.tracks.drop(1).take(5).map { it.copy(artUrl = null) }
        val queue = listOf(main) + others
        return AppleBridgeUiState(
            tracks = queue,
            currentTrack = main,
            queue = queue,
            isPlaying = true,
            progressFraction = 0.08f,
            positionMs = 12_000L,
            durationMs = 233_000L,
            audioBadge = "Lossless",
            recommendedTracks = queue,
            recentlyPlayedTracks = queue,
            libraryTracks = queue,
            activeCollection = activeCollection,
        )
    }

    @Test
    fun renderV710AllFiveRootTabsAndSlideMotion() {
        val state = sampleState()
        val actions = noOpActions()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            V710SpecPureRoot(bridgeState = state, bridgeActions = actions)
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onAllNodesWithText("Home").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("New").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("Radio").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("Library").onFirst().assertIsDisplayed()
        composeRule.onAllNodesWithText("Search").onFirst().assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_01_home.png")

        // New tab
        composeRule.onNodeWithContentDescription("New").performClick()
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_02_new.png")

        // Radio tab
        composeRule.onAllNodesWithText("Radio").onLast().performClick()
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_03_radio.png")

        // Library tab
        composeRule.onAllNodesWithText("Library").onLast().performClick()
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_04_library.png")

        // Deterministic tab slide mid-frame: Library -> Search
        composeRule.onAllNodesWithText("Search").onLast().performClick()
        composeRule.mainClock.advanceTimeBy(70L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_motion_tab_slide_t01.png")
        composeRule.mainClock.advanceTimeBy(380L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_05_search.png")
    }

    @Test
    fun renderV710ArtistAndAlbumDetailAndScrollCollapse() {
        val main = sampleDivideTrack()
        val tracks = listOf(main) + AppleCatalog.tracks.drop(1).take(4).map { it.copy(artUrl = null) }
        val artistDetail = AppleCollectionDetailState(
            browseId = "artist-ed-sheeran",
            title = "Ed Sheeran",
            subtitle = "Artist",
            meta = "Pop · Latest Release",
            type = "ARTIST",
            tracks = tracks,
            albums = listOf(
                AppleCollectionSummary(
                    id = "alb-divide",
                    browseId = "alb-divide",
                    title = "÷ (Deluxe)",
                    subtitle = "Latest Release",
                    type = "ALBUM",
                ),
                AppleCollectionSummary(
                    id = "alb-x",
                    browseId = "alb-x",
                    title = "x (Wembley Edition)",
                    subtitle = "2014",
                    type = "ALBUM",
                ),
            ),
        )
        val state = sampleState(activeCollection = artistDetail)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            V710SpecPureRoot(bridgeState = state, bridgeActions = noOpActions())
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onAllNodesWithText("Ed Sheeran").onFirst().assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_06_artist_detail.png")

        // Scroll up to verify sticky frosted top bar collapse
        composeRule.onRoot().performTouchInput { swipeUp(startY = bottom * 0.75f, endY = top + 120f, durationMillis = 300L) }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_motion_artist_scrolled.png")
    }

    @Test
    fun renderV710AlbumDetailAndSettingsParity() {
        val main = sampleDivideTrack()
        val tracks = listOf(main) + AppleCatalog.tracks.drop(1).take(4).map { it.copy(artUrl = null) }
        val albumDetail = AppleCollectionDetailState(
            browseId = "alb-divide",
            title = "÷ (Deluxe)",
            subtitle = "Ed Sheeran",
            meta = "Pop · 2017 · Lossless",
            type = "ALBUM",
            tracks = tracks,
            albums = emptyList(),
        )
        val state = sampleState(activeCollection = albumDetail)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            V710SpecPureRoot(bridgeState = state, bridgeActions = noOpActions())
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onAllNodesWithText("÷ (Deluxe)").onFirst().assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_07_album_detail.png")
    }

    @Test
    fun renderV710NewScreenDirectParity() {
        val state = sampleState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            V710NewScreen(
                state = state,
                actions = noOpActions(),
                colors = V710Colors.Dark,
                bottomPadding = androidx.compose.ui.unit.Dp(120f),
                onOpenSettings = {},
                onNavigate = {},
                onOpenTrackActions = {},
            )
        }
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_02_new_direct.png")
    }

    @Test
    fun renderV710SettingsSheetParity() {
        val state = sampleState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            V710SettingsSheet(
                state = state,
                actions = noOpActions(),
                colors = V710Colors.Dark,
                onDismiss = {},
            )
        }
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_08_settings.png")
    }

    @Test
    fun renderV710NowPlayingArtworkLyricsQueueAndActionSheet() {
        val state = sampleState()
        val actions = noOpActions()
        val sheetProgress = Animatable(1f)
        val isDragging = mutableStateOf(false)
        val dragProgress = mutableFloatStateOf(1f)
        val showActions = mutableStateOf(false)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            Box(modifier = Modifier.fillMaxSize()) {
                V710NowPlayingSheet(
                    state = state,
                    actions = actions,
                    colors = V710Colors.Dark,
                    sheetProgress = sheetProgress,
                    isSheetDragging = isDragging,
                    liveSheetDragProgress = dragProgress,
                    dynamicPrimary = Color(0xFF1A7FA6),
                    dynamicSecondary = Color(0xFF0E4B66),
                    isExpandedWidth = false,
                    isTabletop = false,
                    onDismiss = {},
                    onOpenAudioOutput = {},
                    onOpenSettings = {},
                    onOpenTrackActions = { showActions.value = true },
                )
                if (showActions.value) {
                    V710TrackActionSheet(
                        track = state.currentTrack!!,
                        isFavorite = false,
                        colors = V710Colors.Dark,
                        onDismiss = { showActions.value = false },
                        onPlayNext = {},
                        onToggleFavorite = {},
                        onOpenAlbum = {},
                        onOpenArtist = {},
                        onStartRadio = {},
                        onDownload = {},
                        onOpenSettings = {},
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(450L)

        // Landmark-Grid Gate assertions on Now Playing Artwork
        composeRule.onNodeWithText("Lossless").assertIsDisplayed()
        val rootBounds = composeRule.onRoot().getUnclippedBoundsInRoot()
        val rootW = (rootBounds.right - rootBounds.left).value.coerceAtLeast(1f)
        val prevBounds = composeRule.onNodeWithContentDescription("Previous").getUnclippedBoundsInRoot()
        val pauseBounds = composeRule.onNodeWithContentDescription("Pause").getUnclippedBoundsInRoot()
        val nextBounds = composeRule.onNodeWithContentDescription("Next").getUnclippedBoundsInRoot()
        val lyricsBounds = composeRule.onNodeWithContentDescription("Lyrics").getUnclippedBoundsInRoot()

        val prevX = ((prevBounds.left + prevBounds.right).value * 0.5f) / rootW
        val pauseX = ((pauseBounds.left + pauseBounds.right).value * 0.5f) / rootW
        val nextX = ((nextBounds.left + nextBounds.right).value * 0.5f) / rootW
        assertTrue("Previous X center drifted: $prevX", prevX in 0.16f..0.34f)
        assertTrue("Pause X center drifted: $pauseX", pauseX in 0.45f..0.55f)
        assertTrue("Next X center drifted: $nextX", nextX in 0.66f..0.84f)
        assertTrue("Lyrics touch target < 44dp", (lyricsBounds.right - lyricsBounds.left).value >= 44f)

        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_09_now_playing_artwork.png")

        // Switch to Lyrics mode
        composeRule.onNodeWithContentDescription("Lyrics").performClick()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.onNodeWithContentDescription("Pause").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_10_now_playing_lyrics.png")

        // Switch to Queue mode
        composeRule.onNodeWithContentDescription("Playing Next").performClick()
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.onNodeWithContentDescription("Pause").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_11_now_playing_queue.png")

        // Return to Artwork and overlay frosted Track Action Sheet
        composeRule.onNodeWithContentDescription("Playing Next").performClick()
        composeRule.mainClock.advanceTimeBy(300L)
        showActions.value = true
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.onNodeWithText("Add to Library").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_12_track_action_sheet.png")
    }

    @Test
    fun renderV710SharedElementMorphMidFlight() {
        val state = sampleState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            V710SpecPureRoot(
                bridgeState = state,
                bridgeActions = noOpActions(),
                dynamicPrimary = Color(0xFF1A7FA6),
                dynamicSecondary = Color(0xFF0E4B66),
            )
        }
        composeRule.mainClock.advanceTimeBy(300L)
        // Tap bottom mini-player (last "Shape of You" node) to trigger shared-element morph into Now Playing
        composeRule.onAllNodesWithText("Shape of You").onLast().performClick()
        composeRule.mainClock.advanceTimeBy(220L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_motion_morph_t45.png")
        composeRule.mainClock.advanceTimeBy(100L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_motion_morph_t80.png")
        composeRule.mainClock.advanceTimeBy(450L)
        composeRule.onNodeWithText("Lossless").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_motion_morph_t100.png")
    }

    @Test
    fun renderV710SwipeUpOneToOneDrag() {
        val state = sampleState()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            V710SpecPureRoot(
                bridgeState = state,
                bridgeActions = noOpActions(),
                dynamicPrimary = Color(0xFF1A7FA6),
                dynamicSecondary = Color(0xFF0E4B66),
            )
        }
        composeRule.mainClock.advanceTimeBy(300L)

        // Finger-held 1:1 upward drag on the bottom mini-player (zero lift between captures!)
        val miniNode = composeRule.onAllNodesWithText("Shape of You").onLast()
        miniNode.performTouchInput {
            down(center)
            moveBy(Offset(0f, -40f), delayMillis = 16L)
            repeat(12) {
                moveBy(Offset(0f, -62f), delayMillis = 16L)
            }
        }
        composeRule.mainClock.advanceTimeBy(48L)
        composeRule.onNodeWithText("Lossless").assertExists()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_motion_swipeup_35.png")

        // Continue dragging up with finger still held to ~70% (~1560px total)
        miniNode.performTouchInput {
            repeat(12) {
                moveBy(Offset(0f, -65f), delayMillis = 16L)
            }
        }
        composeRule.mainClock.advanceTimeBy(32L)
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_motion_swipeup_70.png")

        // Release finger -> velocity handoff settles cleanly at full-screen Now Playing
        miniNode.performTouchInput { up() }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.onNodeWithText("Lossless").assertIsDisplayed()
        composeRule.onRoot().captureRoboImage("src/test/snapshots/v710_motion_swipeup_settled.png")
    }
}
